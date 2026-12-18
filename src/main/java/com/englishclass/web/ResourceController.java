package com.englishclass.web;

import com.englishclass.attendance.AttendanceService;
import com.englishclass.billing.BillingService;
import com.englishclass.config.AppProperties;
import com.englishclass.identity.UserAdminService;
import com.englishclass.reporting.ReportService;
import com.englishclass.scheduling.SchedulingService;
import com.englishclass.shared.error.ApiExceptions;
import com.englishclass.shared.mail.LocalMailbox;
import com.englishclass.shared.page.PageResponse;
import com.englishclass.shared.security.CurrentUser;
import com.englishclass.teaching.TeachingService;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
public class ResourceController {

    private final UserAdminService users;
    private final TeachingService teaching;
    private final SchedulingService scheduling;
    private final AttendanceService attendance;
    private final BillingService billing;
    private final ReportService reports;
    private final CurrentUser currentUser;
    private final LocalMailbox mailbox;
    private final AppProperties properties;

    public ResourceController(UserAdminService users, TeachingService teaching, SchedulingService scheduling,
                              AttendanceService attendance, BillingService billing, ReportService reports,
                              CurrentUser currentUser, LocalMailbox mailbox, AppProperties properties) {
        this.users = users;
        this.teaching = teaching;
        this.scheduling = scheduling;
        this.attendance = attendance;
        this.billing = billing;
        this.reports = reports;
        this.currentUser = currentUser;
        this.mailbox = mailbox;
        this.properties = properties;
    }

    @GetMapping("/users")
    PageResponse<Map<String, Object>> users(@RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return users.list(page(page), size(size));
    }

    @GetMapping("/users/{id}")
    Map<String, Object> user(@PathVariable UUID id) { return users.get(id); }

    @GetMapping("/roles")
    List<Map<String, Object>> roles() { return users.roleCatalog(); }

    @GetMapping("/permissions")
    List<Map<String, Object>> permissions() { return users.permissionCatalog(); }

    @PostMapping("/users/invitations")
    Map<String, Object> invite(@RequestBody InviteRequest request) {
        return users.invite(request.email(), request.displayName(), request.timezone(), request.role(), request.studentId());
    }

    @PostMapping("/students/{id}/invite")
    Map<String, Object> inviteStudent(@PathVariable UUID id, @RequestBody InviteStudentRequest request) {
        var student = teaching.getStudent(id);
        String email = request.email() == null ? String.valueOf(student.get("contactEmail")) : request.email();
        return users.invite(email, String.valueOf(student.get("fullName")), String.valueOf(student.get("timezone")), "STUDENT", id);
    }

    @PostMapping("/users/{id}/resend-invitation")
    Map<String, Object> resend(@PathVariable UUID id) { return users.resend(id); }

    @PutMapping("/users/{id}/roles")
    Map<String, Object> roles(@PathVariable UUID id, @RequestBody RolesRequest request) {
        return users.replaceRoles(id, request.version(), request.roles());
    }

    @PatchMapping("/users/{id}/status")
    Map<String, Object> status(@PathVariable UUID id, @RequestBody StatusRequest request) {
        return users.updateStatus(id, request.version(), request.status());
    }

    @GetMapping("/students")
    PageResponse<Map<String, Object>> students(@RequestParam(required = false) String q, @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "20") int size, @RequestParam(required = false) String sort) {
        return teaching.listStudents(q, page(page), size(size), sort);
    }

    @PostMapping("/students")
    Map<String, Object> createStudent(@RequestBody StudentRequest request) {
        return teaching.createStudent(request.fullName(), request.contactEmail(), request.phone(), request.timezone());
    }

    @GetMapping("/students/{id}")
    Map<String, Object> student(@PathVariable UUID id) { return teaching.getStudent(id); }

    @PatchMapping("/students/{id}")
    Map<String, Object> patchStudent(@PathVariable UUID id, @RequestBody StudentPatch request) {
        return teaching.patchStudent(id, request.version(), request.fullName(), request.contactEmail(), request.phone(), request.timezone(), request.active());
    }

    @GetMapping("/groups")
    List<Map<String, Object>> groups() { return teaching.listGroups(); }

    @PostMapping("/groups")
    Map<String, Object> createGroup(@RequestBody GroupRequest request) {
        return teaching.createGroup(request.name(), request.modality(), request.capacity(), request.timezone(), request.meetingUrl(), request.sharedNotice(), request.privateNotes());
    }

    @GetMapping("/groups/{id}")
    Map<String, Object> group(@PathVariable UUID id) { return teaching.getGroup(id); }

    @PatchMapping("/groups/{id}")
    Map<String, Object> patchGroup(@PathVariable UUID id, @RequestBody GroupPatch request) {
        return teaching.patchGroup(id, request.version(), request.name(), request.capacity(), request.timezone(), request.meetingUrl(), request.sharedNotice(), request.privateNotes(), request.active());
    }

    @GetMapping("/groups/{id}/enrollments")
    List<Map<String, Object>> enrollments(@PathVariable UUID id) { return teaching.listEnrollments(id); }

    @PostMapping("/groups/{id}/enrollments")
    Map<String, Object> enroll(@PathVariable UUID id, @RequestBody EnrollmentRequest request) {
        return teaching.enroll(id, request.studentId(), request.validFrom(), request.validTo(), request.hourlyRate(), request.currency());
    }

    @PatchMapping("/enrollments/{id}")
    Map<String, Object> patchEnrollment(@PathVariable UUID id, @RequestBody EnrollmentPatch request) {
        return teaching.patchEnrollment(id, request.version(), request.status(), request.validTo(), request.privateNotes());
    }

    @GetMapping("/enrollments/{id}/rates")
    List<Map<String, Object>> rates(@PathVariable UUID id) { return teaching.listRates(id); }

    @PostMapping("/enrollments/{id}/rates")
    Map<String, Object> addRate(@PathVariable UUID id, @RequestBody RateRequest request) {
        return teaching.addRate(id, request.version(), request.validFrom(), request.hourlyRate(), request.currency());
    }

    @GetMapping("/students/{id}/billing-settings")
    List<Map<String, Object>> billingSettings(@PathVariable UUID id) { return teaching.listBillingSettings(id); }

    @PostMapping("/students/{id}/billing-settings")
    Map<String, Object> addBilling(@PathVariable UUID id, @RequestBody BillingSettingRequest request) {
        return teaching.addBillingSetting(id, request.currency(), request.validFrom(), request.paymentMethod(), request.monthlyFee());
    }

    @GetMapping("/groups/{id}/schedule-versions")
    List<Map<String, Object>> schedules(@PathVariable UUID id) { return scheduling.listSchedules(id); }

    @PostMapping("/groups/{id}/schedule-versions")
    Map<String, Object> createSchedule(@PathVariable UUID id, @RequestBody ScheduleRequest request) {
        var rules = request.rules().stream().map(rule -> new SchedulingService.RuleCommand(rule.weekday(), rule.localStartTime(), rule.durationMinutes())).toList();
        return scheduling.createSchedule(id, request.validFrom(), request.timezone(), request.cancellationNoticeHours(), rules);
    }

    @GetMapping("/groups/{id}/schedule-impact")
    List<Map<String, Object>> impact(@PathVariable UUID id, @RequestParam LocalDate from, @RequestParam LocalDate to) {
        return scheduling.scheduleImpact(id, from, to);
    }

    @GetMapping("/teacher-blocks")
    List<Map<String, Object>> blocks() { return scheduling.listBlocks(); }

    @PostMapping("/teacher-blocks")
    Map<String, Object> createBlock(@RequestBody BlockRequest request) {
        return scheduling.createBlock(request.startsAt(), request.endsAt(), request.reason());
    }

    @DeleteMapping("/teacher-blocks/{id}")
    ResponseEntity<Void> deleteBlock(@PathVariable UUID id) {
        scheduling.deleteBlock(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/groups/{id}/generation-preview")
    Map<String, Object> preview(@PathVariable UUID id, @RequestBody PeriodRequest request) {
        return scheduling.preview(id, YearMonth.parse(request.period()));
    }

    @PostMapping("/groups/{id}/generate")
    Map<String, Object> generate(@PathVariable UUID id, @RequestBody GenerateRequest request, @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return scheduling.generate(id, YearMonth.parse(request.period()), request.fingerprint(), key);
    }

    @GetMapping("/sessions")
    PageResponse<Map<String, Object>> sessions(@RequestParam Instant from, @RequestParam Instant to,
                                              @RequestParam(required = false) UUID groupId, @RequestParam(required = false) UUID studentId,
                                              @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return scheduling.agenda(from, to, groupId, studentId, page(page), size(size));
    }

    @PostMapping("/sessions")
    Map<String, Object> createSession(@RequestBody ManualSessionRequest request, @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return scheduling.createManual(request.groupId(), request.startsAt(), request.durationMinutes(), request.enrollmentIds(), request.reason(), key);
    }

    @GetMapping("/sessions/{id}")
    Map<String, Object> session(@PathVariable UUID id) { return scheduling.getSession(id); }

    @PostMapping("/sessions/{id}/participants/preview")
    Map<String, Object> participantPreview(@PathVariable UUID id, @RequestBody ParticipantsRequest request) {
        return scheduling.participantPreview(id, request.enrollmentIds());
    }

    @PostMapping("/sessions/{id}/participants")
    Map<String, Object> addParticipants(@PathVariable UUID id, @RequestBody ParticipantsConfirm request, @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return scheduling.addParticipants(id, request.version(), request.fingerprint(), request.enrollmentIds(), key);
    }

    @PostMapping("/sessions/{id}/reschedule")
    Map<String, Object> reschedule(@PathVariable UUID id, @RequestBody RescheduleRequest request) {
        return scheduling.reschedule(id, request.version(), request.startsAt(), request.reason());
    }

    @PostMapping("/sessions/{id}/cancel")
    Map<String, Object> cancelSession(@PathVariable UUID id, @RequestBody VersionReason request) {
        return attendance.cancelSession(id, request.version(), request.reason());
    }

    @PostMapping("/sessions/{id}/complete")
    Map<String, Object> complete(@PathVariable UUID id, @RequestBody CompleteRequest request) {
        return attendance.complete(id, request.version(), request.results().stream()
                .map(result -> new AttendanceService.ResultCommand(result.participationId(), result.attendance())).toList());
    }

    @PostMapping("/sessions/{id}/correct-attendance")
    Map<String, Object> correct(@PathVariable UUID id, @RequestBody CorrectRequest request) {
        return attendance.correct(id, request.version(), request.reason(), request.corrections().stream()
                .map(item -> new AttendanceService.CorrectionCommand(item.participationId(), item.attendance(), item.grantMakeup(), item.makeupEffect())).toList());
    }

    @PostMapping("/participations/{id}/cancel")
    Map<String, Object> cancelParticipation(@PathVariable UUID id, @RequestBody CancelParticipation request) {
        return attendance.cancelParticipation(id, request.version(), request.reason(), request.classification());
    }

    @GetMapping("/participations/{id}/change-requests")
    List<Map<String, Object>> requests(@PathVariable UUID id) { return attendance.listRequests(id); }

    @PostMapping("/participations/{id}/change-requests")
    Map<String, Object> requestChange(@PathVariable UUID id, @RequestBody ChangeRequestBody request) {
        return attendance.requestChange(id, request.type(), request.proposedStartsAt(), request.reason());
    }

    @PostMapping("/change-requests/{id}/resolve")
    Map<String, Object> resolve(@PathVariable UUID id, @RequestBody ResolveRequest request) {
        return attendance.resolve(id, request.version(), request.decision(), request.effect(), request.reason());
    }

    @GetMapping("/makeup-entitlements")
    List<Map<String, Object>> makeups(@RequestParam(required = false) UUID studentId, @RequestParam(required = false) String status) {
        return attendance.listMakeups(studentId, status);
    }

    @PostMapping("/makeup-entitlements/{id}/assign")
    Map<String, Object> assign(@PathVariable UUID id, @RequestBody AssignRequest request, @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return attendance.assign(id, request.entitlementVersion(), request.sessionId(), request.sessionVersion(), key);
    }

    @PostMapping("/makeup-entitlements/{id}/release")
    Map<String, Object> release(@PathVariable UUID id, @RequestBody VersionReason request) {
        return attendance.release(id, request.version(), request.reason());
    }

    @PostMapping("/statements/preview")
    Map<String, Object> statementPreview(@RequestBody StatementQuery request) {
        return billing.preview(request.studentId(), YearMonth.parse(request.period()), request.currency());
    }

    @PostMapping("/statements/draft")
    Map<String, Object> draft(@RequestBody DraftRequest request, @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return billing.draft(request.studentId(), YearMonth.parse(request.period()), request.currency(), request.dueDate(), key);
    }

    @GetMapping("/statements")
    List<Map<String, Object>> statements(@RequestParam(required = false) UUID studentId, @RequestParam(required = false) String period,
                                        @RequestParam(required = false) String paymentStatus) {
        return billing.listStatements(studentId, period == null ? null : YearMonth.parse(period), paymentStatus);
    }

    @GetMapping("/statements/{id}")
    Map<String, Object> statement(@PathVariable UUID id) { return billing.getStatement(id); }

    @PatchMapping("/statements/{id}/draft")
    Map<String, Object> patchDraft(@PathVariable UUID id, @RequestBody DraftPatch request) {
        return billing.patchDraft(id, request.version(), request.dueDate(), request.adjustments() == null ? List.of() : request.adjustments().stream()
                .map(item -> new BillingService.DraftAdjustment(item.amount(), item.reason())).toList());
    }

    @PostMapping("/statements/{id}/issue")
    Map<String, Object> issue(@PathVariable UUID id, @RequestBody VersionRequest request, @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return billing.issue(id, request.version(), key);
    }

    @PostMapping("/statements/{id}/adjustments")
    Map<String, Object> adjust(@PathVariable UUID id, @RequestBody AdjustmentRequest request, @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return billing.adjust(id, request.version(), request.amount(), request.reason(), request.classChargeId(), key);
    }

    @PostMapping("/statements/{id}/void")
    Map<String, Object> voidStatement(@PathVariable UUID id, @RequestBody VersionReason request) {
        return billing.voidStatement(id, request.version(), request.reason());
    }

    @GetMapping("/payments")
    List<Map<String, Object>> payments(@RequestParam(required = false) UUID studentId) { return billing.listPayments(studentId); }

    @PostMapping("/payments")
    Map<String, Object> pay(@RequestBody PaymentRequest request, @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return billing.recordPayment(request.studentId(), request.amount(), request.currency(), request.paidAt(), request.method(),
                request.externalReference(), request.originalAmount(), request.originalCurrency(), request.exchangeRate(), key);
    }

    @GetMapping("/payments/{id}")
    Map<String, Object> payment(@PathVariable UUID id) { return billing.getPayment(id); }

    @PostMapping("/payments/{id}/allocations")
    Map<String, Object> allocate(@PathVariable UUID id, @RequestBody AllocateRequest request, @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return billing.allocate(id, request.version(), request.allocations().stream()
                .map(item -> new BillingService.AllocationCommand(item.statementId(), item.amount())).toList(), key);
    }

    @PostMapping("/payment-allocations/{id}/reverse")
    Map<String, Object> reverse(@PathVariable UUID id, @RequestBody ReasonRequest request) {
        return billing.reverseAllocation(id, request.reason());
    }

    @PostMapping("/payments/{id}/void")
    Map<String, Object> voidPayment(@PathVariable UUID id, @RequestBody VersionReason request, @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return billing.voidPayment(id, request.version(), request.reason(), key);
    }

    @GetMapping("/students/{id}/account-summary")
    Map<String, Object> summary(@PathVariable UUID id, @RequestParam(required = false) LocalDate from, @RequestParam(required = false) LocalDate to) {
        return billing.accountSummary(id, from, to);
    }

    @GetMapping("/reports/monthly")
    Map<String, Object> monthly(@RequestParam String period) { return reports.monthly(YearMonth.parse(period)); }

    @GetMapping("/reports/annual")
    Map<String, Object> annual(@RequestParam int year) { return reports.annual(year); }

    @GetMapping("/me/sessions")
    PageResponse<Map<String, Object>> mySessions(@RequestParam Instant from, @RequestParam Instant to,
                                                @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return scheduling.agenda(from, to, null, currentUser.require().studentId(), page(page), size(size));
    }

    @GetMapping("/me/statements")
    List<Map<String, Object>> myStatements() {
        var access = currentUser.require();
        return billing.ownStatements(access);
    }

    @GetMapping("/me/payments")
    List<Map<String, Object>> myPayments() {
        var access = currentUser.require();
        return billing.ownPayments(access);
    }

    @GetMapping("/me/makeup-entitlements")
    List<Map<String, Object>> myMakeups() { return attendance.listMakeups(null, null); }

    @GetMapping("/me/account-summary")
    Map<String, Object> mySummary() { return reports.portalSummary(); }

    @GetMapping("/dev/mailbox")
    List<LocalMailbox.Message> mailbox(HttpServletRequest request) {
        if (!properties.getMail().isExposeMailbox() || !currentUser.require().admin()) {
            throw ApiExceptions.notFound();
        }
        return mailbox.all();
    }

    private int page(int page) {
        if (page < 0) {
            throw ApiExceptions.bad("INVALID_PAGE", "La página empieza en 0.");
        }
        return page;
    }

    private int size(int size) {
        if (size < 1 || size > 100) {
            throw ApiExceptions.bad("INVALID_PAGE", "El tamaño de página debe estar entre 1 y 100.");
        }
        return size;
    }

    public record InviteRequest(String email, String displayName, String timezone, String role, UUID studentId) {}
    public record InviteStudentRequest(String email) {}
    public record RolesRequest(long version, List<String> roles) {}
    public record StatusRequest(long version, String status) {}
    public record StudentRequest(String fullName, String contactEmail, String phone, String timezone) {}
    public record StudentPatch(long version, String fullName, String contactEmail, String phone, String timezone, Boolean active) {}
    public record GroupRequest(String name, String modality, int capacity, String timezone, String meetingUrl, String sharedNotice, String privateNotes) {}
    public record GroupPatch(long version, String name, Integer capacity, String timezone, String meetingUrl, String sharedNotice, String privateNotes, Boolean active) {}
    public record EnrollmentRequest(UUID studentId, LocalDate validFrom, LocalDate validTo, String hourlyRate, String currency) {}
    public record EnrollmentPatch(long version, String status, LocalDate validTo, String privateNotes) {}
    public record RateRequest(long version, LocalDate validFrom, String hourlyRate, String currency) {}
    public record BillingSettingRequest(String currency, LocalDate validFrom, String paymentMethod, String monthlyFee) {}
    public record ScheduleRequest(LocalDate validFrom, String timezone, int cancellationNoticeHours, List<RuleBody> rules) {}
    public record RuleBody(int weekday, LocalTime localStartTime, int durationMinutes) {}
    public record BlockRequest(Instant startsAt, Instant endsAt, String reason) {}
    public record PeriodRequest(String period) {}
    public record GenerateRequest(String period, String fingerprint) {}
    public record ManualSessionRequest(UUID groupId, Instant startsAt, int durationMinutes, List<UUID> enrollmentIds, String reason) {}
    public record ParticipantsRequest(List<UUID> enrollmentIds) {}
    public record ParticipantsConfirm(long version, String fingerprint, List<UUID> enrollmentIds) {}
    public record RescheduleRequest(long version, Instant startsAt, String reason) {}
    public record VersionReason(long version, String reason) {}
    public record VersionRequest(long version) {}
    public record CompleteRequest(long version, List<ResultBody> results) {}
    public record ResultBody(UUID participationId, String attendance) {}
    public record CorrectRequest(long version, String reason, List<CorrectionBody> corrections) {}
    public record CorrectionBody(UUID participationId, String attendance, Boolean grantMakeup, String makeupEffect) {}
    public record CancelParticipation(long version, String reason, String classification) {}
    public record ChangeRequestBody(String type, Instant proposedStartsAt, String reason) {}
    public record ResolveRequest(long version, String decision, String effect, String reason) {}
    public record AssignRequest(long entitlementVersion, UUID sessionId, long sessionVersion) {}
    public record StatementQuery(UUID studentId, String period, String currency) {}
    public record DraftRequest(UUID studentId, String period, String currency, LocalDate dueDate) {}
    public record DraftPatch(long version, LocalDate dueDate, List<AdjustmentBody> adjustments) {}
    public record AdjustmentBody(String amount, String reason) {}
    public record AdjustmentRequest(long version, String amount, String reason, UUID classChargeId) {}
    public record PaymentRequest(UUID studentId, String amount, String currency, Instant paidAt, String method, String externalReference,
                                 String originalAmount, String originalCurrency, String exchangeRate) {}
    public record AllocateRequest(long version, List<AllocationBody> allocations) {}
    public record AllocationBody(UUID statementId, String amount) {}
    public record ReasonRequest(String reason) {}
}
