package com.englishclass.web;

import com.englishclass.billing.BillingService;
import com.englishclass.teaching.TeachingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Cobros")
@SecurityRequirement(name = "bearer")
public class BillingController {

    private final BillingService billing;
    private final TeachingService teaching;

    public BillingController(BillingService billing, TeachingService teaching) {
        this.billing = billing;
        this.teaching = teaching;
    }

    @GetMapping("/students/{id}/billing-settings")
    @Operation(summary = "Ver la configuración de cobro del alumno")
    List<Map<String, Object>> billingSettings(@PathVariable UUID id) {
        return teaching.listBillingSettings(id);
    }

    @PostMapping("/students/{id}/billing-settings")
    @Operation(summary = "Nueva vigencia de comisión y medio de pago", description = "No reescribe liquidaciones ya emitidas.")
    Map<String, Object> addBilling(@PathVariable UUID id, @RequestBody ApiRequests.BillingSettingRequest request) {
        return teaching.addBillingSetting(id, request.currency(), request.validFrom(), request.paymentMethod(), request.monthlyFee());
    }

    @PostMapping("/statements/preview")
    @Operation(summary = "Previsualizar una liquidación", description = "Una liquidación por profesora, alumno, mes y moneda. La comisión solo entra si hay cargos de clase.")
    Map<String, Object> statementPreview(@RequestBody ApiRequests.StatementQuery request) {
        return billing.preview(request.studentId(), YearMonth.parse(request.period()), request.currency());
    }

    @PostMapping("/statements/draft")
    @Operation(summary = "Crear o reconstruir el borrador")
    Map<String, Object> draft(@RequestBody ApiRequests.DraftRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return billing.draft(request.studentId(), YearMonth.parse(request.period()), request.currency(), request.dueDate(), key);
    }

    @GetMapping("/statements")
    @Operation(summary = "Listar liquidaciones")
    List<Map<String, Object>> statements(
            @RequestParam(required = false) UUID studentId,
            @Parameter(description = "Mes, por ejemplo 2026-02.") @RequestParam(required = false) String period,
            @Parameter(description = "UNPAID, PARTIALLY_PAID, PAID o VOID.") @RequestParam(required = false) String paymentStatus) {
        return billing.listStatements(studentId, period == null ? null : YearMonth.parse(period), paymentStatus);
    }

    @GetMapping("/statements/{id}")
    @Operation(summary = "Ver una liquidación", description = "La deuda y el atraso se calculan. El día 5 todavía no está vencida.")
    Map<String, Object> statement(@PathVariable UUID id) {
        return billing.getStatement(id);
    }

    @PatchMapping("/statements/{id}/draft")
    @Operation(summary = "Editar el borrador", description = "Los ajustes de borrador son líneas. Después de emitir, los ajustes son otro recurso.")
    Map<String, Object> patchDraft(@PathVariable UUID id, @RequestBody ApiRequests.DraftPatch request) {
        return billing.patchDraft(id, request.version(), request.dueDate(), request.adjustments() == null ? List.of() : request.adjustments().stream()
                .map(item -> new BillingService.DraftAdjustment(item.amount(), item.reason())).toList());
    }

    @PostMapping("/statements/{id}/issue")
    @Operation(summary = "Emitir la liquidación", description = "A partir de aquí los cargos documentados no se reconstruyen.")
    Map<String, Object> issue(@PathVariable UUID id, @RequestBody ApiRequests.VersionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return billing.issue(id, request.version(), key);
    }

    @PostMapping("/statements/{id}/adjustments")
    @Operation(summary = "Ajustar una liquidación emitida", description = "Si el ajuste baja una deuda ya pagada, se reaplican los pagos.")
    Map<String, Object> adjust(@PathVariable UUID id, @RequestBody ApiRequests.AdjustmentRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return billing.adjust(id, request.version(), request.amount(), request.reason(), request.classChargeId(), key);
    }

    @PostMapping("/statements/{id}/void")
    @Operation(summary = "Anular una liquidación", description = "Solo si no tiene ajustes ni pagos netos. No se vuelve a crear.")
    Map<String, Object> voidStatement(@PathVariable UUID id, @RequestBody ApiRequests.VersionReason request) {
        return billing.voidStatement(id, request.version(), request.reason());
    }

    @GetMapping("/payments")
    @Operation(summary = "Listar pagos")
    List<Map<String, Object>> payments(@RequestParam(required = false) UUID studentId) {
        return billing.listPayments(studentId);
    }

    @PostMapping("/payments")
    @Operation(summary = "Registrar un pago", description = "EUR, USD y UYU no se mezclan. La conversión exige importe original, moneda original y tasa.")
    Map<String, Object> pay(@RequestBody ApiRequests.PaymentRequest request,
                           @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return billing.recordPayment(request.studentId(), request.amount(), request.currency(), request.paidAt(), request.method(),
                request.externalReference(), request.originalAmount(), request.originalCurrency(), request.exchangeRate(), key);
    }

    @GetMapping("/payments/{id}")
    @Operation(summary = "Ver un pago", description = "available es el dinero todavía no imputado. No es una clase por recuperar.")
    Map<String, Object> payment(@PathVariable UUID id) {
        return billing.getPayment(id);
    }

    @PostMapping("/payments/{id}/allocations")
    @Operation(summary = "Imputar un pago a liquidaciones", description = "No puede superar el disponible, la deuda ni cruzar de moneda.")
    Map<String, Object> allocate(@PathVariable UUID id, @RequestBody ApiRequests.AllocateRequest request,
                                @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return billing.allocate(id, request.version(), request.allocations().stream()
                .map(item -> new BillingService.AllocationCommand(item.statementId(), item.amount())).toList(), key);
    }

    @PostMapping("/payment-allocations/{id}/reverse")
    @Operation(summary = "Revertir una imputación completa")
    Map<String, Object> reverse(@PathVariable UUID id, @RequestBody ApiRequests.ReasonRequest request) {
        return billing.reverseAllocation(id, request.reason());
    }

    @PostMapping("/payments/{id}/void")
    @Operation(summary = "Anular un pago", description = "Primero revierte sus imputaciones.")
    Map<String, Object> voidPayment(@PathVariable UUID id, @RequestBody ApiRequests.VersionReason request,
                                   @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return billing.voidPayment(id, request.version(), request.reason(), key);
    }

    @GetMapping("/students/{id}/account-summary")
    @Operation(summary = "Resumen de cuenta por moneda")
    Map<String, Object> summary(@PathVariable UUID id,
                               @Parameter(description = "Inicio inclusive.") @RequestParam(required = false) LocalDate from,
                               @Parameter(description = "Fin exclusive.") @RequestParam(required = false) LocalDate to) {
        return billing.accountSummary(id, from, to);
    }
}
