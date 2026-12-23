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
@Tag(name = "Billing")
@SecurityRequirement(name = "bearer")
public class BillingController {

    private final BillingService billing;
    private final TeachingService teaching;

    public BillingController(BillingService billing, TeachingService teaching) {
        this.billing = billing;
        this.teaching = teaching;
    }

    @GetMapping("/students/{id}/billing-settings")
    @Operation(summary = "View the student billing settings")
    List<Map<String, Object>> billingSettings(@PathVariable UUID id) {
        return teaching.listBillingSettings(id);
    }

    @PostMapping("/students/{id}/billing-settings")
    @Operation(summary = "New fee and payment-method period", description = "Does not rewrite statements that were already issued.")
    Map<String, Object> addBilling(@PathVariable UUID id, @RequestBody ApiRequests.BillingSettingRequest request) {
        return teaching.addBillingSetting(id, request.currency(), request.validFrom(), request.paymentMethod(), request.monthlyFee());
    }

    @PostMapping("/statements/preview")
    @Operation(summary = "Preview a statement", description = "One statement per teacher, student, month, and currency. The fee is included only when there are class charges.")
    Map<String, Object> statementPreview(@RequestBody ApiRequests.StatementQuery request) {
        return billing.preview(request.studentId(), YearMonth.parse(request.period()), request.currency());
    }

    @PostMapping("/statements/draft")
    @Operation(summary = "Create or rebuild the draft")
    Map<String, Object> draft(@RequestBody ApiRequests.DraftRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return billing.draft(request.studentId(), YearMonth.parse(request.period()), request.currency(), request.dueDate(), key);
    }

    @GetMapping("/statements")
    @Operation(summary = "List statements")
    List<Map<String, Object>> statements(
            @RequestParam(required = false) UUID studentId,
            @Parameter(description = "Month, for example 2026-02.") @RequestParam(required = false) String period,
            @Parameter(description = "UNPAID, PARTIALLY_PAID, PAID, or VOID.") @RequestParam(required = false) String paymentStatus) {
        return billing.listStatements(studentId, period == null ? null : YearMonth.parse(period), paymentStatus);
    }

    @GetMapping("/statements/{id}")
    @Operation(summary = "View a statement", description = "Debt and overdue status are calculated. On day 5 the statement is not overdue yet.")
    Map<String, Object> statement(@PathVariable UUID id) {
        return billing.getStatement(id);
    }

    @PatchMapping("/statements/{id}/draft")
    @Operation(summary = "Edit the draft", description = "Draft adjustments are line items. After issue, adjustments are a separate resource.")
    Map<String, Object> patchDraft(@PathVariable UUID id, @RequestBody ApiRequests.DraftPatch request) {
        return billing.patchDraft(id, request.version(), request.dueDate(), request.adjustments() == null ? List.of() : request.adjustments().stream()
                .map(item -> new BillingService.DraftAdjustment(item.amount(), item.reason())).toList());
    }

    @PostMapping("/statements/{id}/issue")
    @Operation(summary = "Issue the statement", description = "From this point, documented charges are not rebuilt.")
    Map<String, Object> issue(@PathVariable UUID id, @RequestBody ApiRequests.VersionRequest request,
                             @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return billing.issue(id, request.version(), key);
    }

    @PostMapping("/statements/{id}/adjustments")
    @Operation(summary = "Adjust an issued statement", description = "If the adjustment lowers a debt that was already paid, payments are applied again.")
    Map<String, Object> adjust(@PathVariable UUID id, @RequestBody ApiRequests.AdjustmentRequest request,
                              @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return billing.adjust(id, request.version(), request.amount(), request.reason(), request.classChargeId(), key);
    }

    @PostMapping("/statements/{id}/void")
    @Operation(summary = "Void a statement", description = "Only when it has no adjustments and no net payments. It is not created again.")
    Map<String, Object> voidStatement(@PathVariable UUID id, @RequestBody ApiRequests.VersionReason request) {
        return billing.voidStatement(id, request.version(), request.reason());
    }

    @GetMapping("/payments")
    @Operation(summary = "List payments")
    List<Map<String, Object>> payments(@RequestParam(required = false) UUID studentId) {
        return billing.listPayments(studentId);
    }

    @PostMapping("/payments")
    @Operation(summary = "Record a payment", description = "EUR, USD, and UYU are not mixed. A conversion requires the original amount, original currency, and rate.")
    Map<String, Object> pay(@RequestBody ApiRequests.PaymentRequest request,
                           @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return billing.recordPayment(request.studentId(), request.amount(), request.currency(), request.paidAt(), request.method(),
                request.externalReference(), request.originalAmount(), request.originalCurrency(), request.exchangeRate(), key);
    }

    @GetMapping("/payments/{id}")
    @Operation(summary = "View a payment", description = "available is money that has not been allocated yet. It is not a class to recover.")
    Map<String, Object> payment(@PathVariable UUID id) {
        return billing.getPayment(id);
    }

    @PostMapping("/payments/{id}/allocations")
    @Operation(summary = "Allocate a payment to statements", description = "It cannot exceed the available amount or the debt, and it cannot cross currencies.")
    Map<String, Object> allocate(@PathVariable UUID id, @RequestBody ApiRequests.AllocateRequest request,
                                @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return billing.allocate(id, request.version(), request.allocations().stream()
                .map(item -> new BillingService.AllocationCommand(item.statementId(), item.amount())).toList(), key);
    }

    @PostMapping("/payment-allocations/{id}/reverse")
    @Operation(summary = "Reverse a full allocation")
    Map<String, Object> reverse(@PathVariable UUID id, @RequestBody ApiRequests.ReasonRequest request) {
        return billing.reverseAllocation(id, request.reason());
    }

    @PostMapping("/payments/{id}/void")
    @Operation(summary = "Void a payment", description = "Its allocations are reversed first.")
    Map<String, Object> voidPayment(@PathVariable UUID id, @RequestBody ApiRequests.VersionReason request,
                                   @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return billing.voidPayment(id, request.version(), request.reason(), key);
    }

    @GetMapping("/students/{id}/account-summary")
    @Operation(summary = "Account summary by currency")
    Map<String, Object> summary(@PathVariable UUID id,
                               @Parameter(description = "Inclusive start.") @RequestParam(required = false) LocalDate from,
                               @Parameter(description = "Exclusive end.") @RequestParam(required = false) LocalDate to) {
        return billing.accountSummary(id, from, to);
    }
}
