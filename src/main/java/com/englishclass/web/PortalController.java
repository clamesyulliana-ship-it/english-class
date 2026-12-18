package com.englishclass.web;

import com.englishclass.attendance.AttendanceService;
import com.englishclass.billing.BillingService;
import com.englishclass.reporting.ReportService;
import com.englishclass.scheduling.SchedulingService;
import com.englishclass.shared.page.PageResponse;
import com.englishclass.shared.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Portal")
@SecurityRequirement(name = "bearer")
public class PortalController {

    private final SchedulingService scheduling;
    private final BillingService billing;
    private final AttendanceService attendance;
    private final ReportService reports;
    private final CurrentUser currentUser;

    public PortalController(SchedulingService scheduling, BillingService billing, AttendanceService attendance,
                            ReportService reports, CurrentUser currentUser) {
        this.scheduling = scheduling;
        this.billing = billing;
        this.attendance = attendance;
        this.reports = reports;
        this.currentUser = currentUser;
    }

    @GetMapping("/me/sessions")
    @Operation(summary = "Mis clases", description = "Solo las sesiones del alumno autenticado. No incluye compañeros, tarifas ni notas privadas.")
    PageResponse<Map<String, Object>> mySessions(
            @Parameter(description = "Inicio inclusive, en UTC.") @RequestParam Instant from,
            @Parameter(description = "Fin exclusive, en UTC.") @RequestParam Instant to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return scheduling.agenda(from, to, null, currentUser.require().studentId(), ApiPages.page(page), ApiPages.size(size));
    }

    @GetMapping("/me/statements")
    @Operation(summary = "Mis liquidaciones")
    List<Map<String, Object>> myStatements() {
        return billing.ownStatements(currentUser.require());
    }

    @GetMapping("/me/payments")
    @Operation(summary = "Mis pagos")
    List<Map<String, Object>> myPayments() {
        return billing.ownPayments(currentUser.require());
    }

    @GetMapping("/me/makeup-entitlements")
    @Operation(summary = "Mis recuperaciones")
    List<Map<String, Object>> myMakeups() {
        return attendance.listMakeups(null, null);
    }

    @GetMapping("/me/account-summary")
    @Operation(summary = "Mi resumen", description = "Deuda por moneda y clases por recuperar, por separado.")
    Map<String, Object> mySummary() {
        return reports.portalSummary();
    }
}
