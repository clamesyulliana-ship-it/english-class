package com.englishclass.web;

import com.englishclass.reporting.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.YearMonth;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
@Tag(name = "Reports")
@SecurityRequirement(name = "bearer")
public class ReportController {

    private final ReportService reports;

    public ReportController(ReportService reports) {
        this.reports = reports;
    }

    @GetMapping("/reports/monthly")
    @Operation(summary = "Monthly report", description = "Counts each COMPLETED class once. Money is separated by currency.")
    Map<String, Object> monthly(@Parameter(description = "Month, for example 2026-02.", example = "2026-02") @RequestParam String period) {
        return reports.monthly(YearMonth.parse(period));
    }

    @GetMapping("/reports/annual")
    @Operation(summary = "Annual report", description = "Twelve months, each using the same rules as the monthly report.")
    Map<String, Object> annual(@Parameter(example = "2026") @RequestParam int year) {
        return reports.annual(year);
    }
}
