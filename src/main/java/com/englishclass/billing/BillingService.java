package com.englishclass.billing;

import com.englishclass.shared.Texts;
import com.englishclass.shared.audit.AuditService;
import com.englishclass.shared.error.ApiExceptions;
import com.englishclass.shared.idempotency.IdempotencyService;
import com.englishclass.shared.money.MoneyMath;
import com.englishclass.shared.persistence.ResourceLock;
import com.englishclass.shared.security.Access;
import com.englishclass.shared.security.CurrentUser;
import com.englishclass.shared.time.ClockHolder;
import com.englishclass.students.StudentProfile;
import com.englishclass.teaching.Enrollment;
import com.englishclass.teaching.TeachingAccess;
import com.englishclass.teaching.TeacherProfile;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BillingService {

    private final CurrentUser currentUser;
    private final TeachingAccess teaching;
    private final ChargeRepository charges;
    private final StatementRepository statements;
    private final ItemRepository items;
    private final AdjustmentRepository adjustments;
    private final PaymentRepository payments;
    private final AllocationRepository allocations;
    private final ResourceLock locks;
    private final AuditService audit;
    private final IdempotencyService idempotency;

    public BillingService(CurrentUser currentUser, TeachingAccess teaching, ChargeRepository charges,
                          StatementRepository statements, ItemRepository items, AdjustmentRepository adjustments,
                          PaymentRepository payments, AllocationRepository allocations, ResourceLock locks,
                          AuditService audit, IdempotencyService idempotency) {
        this.currentUser = currentUser;
        this.teaching = teaching;
        this.charges = charges;
        this.statements = statements;
        this.items = items;
        this.adjustments = adjustments;
        this.payments = payments;
        this.allocations = allocations;
        this.locks = locks;
        this.audit = audit;
        this.idempotency = idempotency;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> preview(UUID studentId, YearMonth period, String currency) {
        Access access = actor();
        StudentProfile student = teaching.requireStudent(studentId, access);
        TeacherProfile teacher = teaching.requireActingTeacher(access);
        return proposal(teacher, student, period, MoneyMath.currency(currency), null);
    }

    @Transactional
    public Map<String, Object> draft(UUID studentId, YearMonth period, String currency, LocalDate dueDate, String idempotencyKey) {
        Access access = actor();
        String code = MoneyMath.currency(currency);
        return idempotency.execute(access.userId(), "POST /api/v1/statements/draft", idempotencyKey,
                Map.of("studentId", studentId, "period", period.toString(), "currency", code, "dueDate", String.valueOf(dueDate)),
                Map.class, () -> rebuild(access, studentId, period, code, dueDate));
    }

    @Transactional
    public Map<String, Object> patchDraft(UUID id, long version, LocalDate dueDate, List<DraftAdjustment> draftAdjustments) {
        Access access = actor();
        MonthlyStatement statement = lockStatement(id, access);
        expectDraft(statement);
        expectVersion(statement.getVersion(), version);
        if (dueDate != null) {
            statement.setDueDate(dueDate);
        }
        items.findByStatementId(id).stream().filter(item -> "ADJUSTMENT".equals(item.getKind())).forEach(items::delete);
        items.flush();
        BigDecimal total = items.findByStatementId(id).stream().map(StatementItem::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (draftAdjustments != null) {
            for (DraftAdjustment adjustment : draftAdjustments) {
                BigDecimal amount = MoneyMath.money(adjustment.amount(), true);
                total = total.add(amount);
                StatementItem item = new StatementItem();
                item.setId(UUID.randomUUID());
                item.setStatementId(id);
                item.setKind("ADJUSTMENT");
                item.setDescription(Texts.reason(adjustment.reason()));
                item.setAmount(amount);
                item.setCreatedAt(ClockHolder.instant());
                items.save(item);
            }
        }
        if (total.signum() < 0) {
            throw ApiExceptions.conflict("NEGATIVE_TOTAL", "La liquidación no puede quedar con total negativo.");
        }
        return detail(statement);
    }

    @Transactional
    public Map<String, Object> issue(UUID id, long version, String idempotencyKey) {
        Access access = actor();
        return idempotency.execute(access.userId(), "POST /api/v1/statements/{id}/issue", idempotencyKey,
                Map.of("id", id, "version", version), Map.class, () -> {
                    MonthlyStatement statement = lockStatement(id, access);
                    expectVersion(statement.getVersion(), version);
                    expectDraft(statement);
                    statement.setStatus("ISSUED");
                    statement.setIssuedAt(ClockHolder.instant());
                    audit.record(access.userId(), "STATEMENT_ISSUED", "statement", id, null, null);
                    return detail(statement);
                });
    }

    @Transactional
    public Map<String, Object> adjust(UUID id, long version, String amount, String reason, UUID classChargeId, String idempotencyKey) {
        Access access = actor();
        return idempotency.execute(access.userId(), "POST /api/v1/statements/{id}/adjustments", idempotencyKey,
                Map.of("id", id, "version", version, "amount", String.valueOf(amount), "reason", reason, "classChargeId", String.valueOf(classChargeId)),
                Map.class, () -> {
                    MonthlyStatement statement = lockStatement(id, access);
                    expectVersion(statement.getVersion(), version);
                    if (!"ISSUED".equals(statement.getStatus())) {
                        throw ApiExceptions.conflict("STATEMENT_NOT_ISSUED", "Los ajustes posteriores exigen una liquidación emitida.");
                    }
                    locks.lock(ResourceLock.LockKey.statement(id), ResourceLock.LockKey.student(statement.getStudentId()));
                    BigDecimal value;
                    if (classChargeId != null) {
                        ClassCharge charge = charges.findById(classChargeId).orElseThrow(ApiExceptions::notFound);
                        if (!charge.getStudentId().equals(statement.getStudentId()) || !charge.getCurrency().equals(statement.getCurrency())
                                || !charge.getBillingPeriod().equals(statement.getBillingPeriod()) || !charge.getTeacherId().equals(statement.getTeacherId())) {
                            throw ApiExceptions.conflict("CHARGE_SCOPE", "El cargo no pertenece a esta liquidación.");
                        }
                        value = charge.getAmount();
                    } else {
                        value = MoneyMath.money(amount, true);
                    }
                    StatementAdjustment adjustment = new StatementAdjustment();
                    adjustment.setId(UUID.randomUUID());
                    adjustment.setStatementId(id);
                    adjustment.setClassChargeId(classChargeId);
                    adjustment.setAmount(value);
                    adjustment.setReason(Texts.reason(reason));
                    adjustment.setCreatedBy(access.userId());
                    adjustment.setCreatedAt(ClockHolder.instant());
                    adjustments.saveAndFlush(adjustment);
                    BigDecimal adjusted = adjustedTotal(statement);
                    if (adjusted.signum() < 0) {
                        throw ApiExceptions.conflict("NEGATIVE_TOTAL", "La liquidación no puede quedar con total negativo.");
                    }
                    List<Map<String, Object>> redistributions = rebalance(statement, adjusted, access);
                    audit.record(access.userId(), "STATEMENT_ADJUSTED", "statement", id, value.toPlainString(), reason);
                    Map<String, Object> body = detail(statement);
                    body.put("redistributions", redistributions);
                    return body;
                });
    }

    @Transactional
    public Map<String, Object> voidStatement(UUID id, long version, String reason) {
        Access access = actor();
        MonthlyStatement statement = lockStatement(id, access);
        expectVersion(statement.getVersion(), version);
        if (!adjustments.findByStatementId(id).isEmpty() || netPaid(statement).signum() != 0) {
            throw ApiExceptions.conflict("STATEMENT_NOT_VOIDABLE", "Solo se anula una liquidación sin ajustes ni pagos netos.");
        }
        statement.setStatus("VOID");
        audit.record(access.userId(), "STATEMENT_VOIDED", "statement", id, null, Texts.reason(reason));
        return detail(statement);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getStatement(UUID id) {
        Access access = actor();
        return detail(lockless(id, access));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listStatements(UUID studentId, YearMonth period, String paymentStatus) {
        Access access = actor();
        TeacherProfile teacher = teaching.requireActingTeacher(access);
        if (studentId != null) {
            teaching.requireStudent(studentId, access);
        }
        return statements.findByTeacherId(teacher.getId()).stream()
                .filter(statement -> studentId == null || statement.getStudentId().equals(studentId))
                .filter(statement -> period == null || statement.getBillingPeriod().equals(period.atDay(1)))
                .map(this::detail)
                .filter(view -> paymentStatus == null || paymentStatus.isBlank() || paymentStatus.equals(view.get("paymentStatus")))
                .toList();
    }

    @Transactional
    public Map<String, Object> recordPayment(UUID studentId, String amount, String currency, Instant paidAt, String method,
                                            String externalReference, String originalAmount, String originalCurrency, String exchangeRate,
                                            String idempotencyKey) {
        Access access = actor();
        StudentProfile student = teaching.requireStudent(studentId, access);
        TeacherProfile teacher = teaching.requireActingTeacher(access);
        return idempotency.execute(access.userId(), "POST /api/v1/payments", idempotencyKey, Map.of(
                "studentId", studentId, "amount", String.valueOf(amount), "currency", String.valueOf(currency),
                "paidAt", paidAt.toString(), "method", method, "externalReference", String.valueOf(externalReference),
                "originalAmount", String.valueOf(originalAmount), "originalCurrency", String.valueOf(originalCurrency),
                "exchangeRate", String.valueOf(exchangeRate)), Map.class, () -> {
            boolean conversion = originalAmount != null || originalCurrency != null || exchangeRate != null;
            BigDecimal storedAmount;
            String storedCurrency;
            BigDecimal original = null;
            String originalCode = null;
            BigDecimal rate = null;
            if (conversion) {
                if (originalAmount == null || originalCurrency == null || exchangeRate == null) {
                    throw ApiExceptions.bad("INCOMPLETE_CONVERSION", "La conversión exige importe original, moneda original y tasa.");
                }
                original = MoneyMath.money(originalAmount, false);
                originalCode = MoneyMath.currency(originalCurrency);
                rate = MoneyMath.rate(exchangeRate);
                if (rate.signum() == 0) {
                    throw ApiExceptions.bad("INVALID_RATE", "La tasa debe ser mayor que cero.");
                }
                storedAmount = MoneyMath.convert(original, rate);
                storedCurrency = MoneyMath.currency(currency);
                if (amount != null && MoneyMath.money(amount, false).compareTo(storedAmount) != 0) {
                    throw ApiExceptions.bad("AMOUNT_MISMATCH", "El importe no coincide con la conversión confirmada.");
                }
            } else {
                storedAmount = MoneyMath.money(amount, false);
                if (storedAmount.signum() <= 0) {
                    throw ApiExceptions.bad("INVALID_AMOUNT", "El pago debe ser mayor que cero.");
                }
                storedCurrency = MoneyMath.currency(currency);
            }
            Payment payment = new Payment();
            payment.setTeacherId(teacher.getId());
            payment.setStudentId(student.getId());
            payment.setAmount(storedAmount);
            payment.setCurrency(storedCurrency);
            payment.setPaidAt(paidAt);
            payment.setMethod(method == null || method.isBlank() ? "TRANSFER" : method.trim());
            payment.setExternalReference(externalReference == null || externalReference.isBlank() ? null : externalReference.trim());
            payment.setOriginalAmount(original);
            payment.setOriginalCurrency(originalCode);
            payment.setExchangeRate(rate);
            payment.setStatus("RECORDED");
            payment.setCreatedBy(access.userId());
            payments.save(payment);
            boolean hint = payment.getExternalReference() == null && payments.findByStudentIdOrderByPaidAtAsc(student.getId()).stream()
                    .anyMatch(other -> !other.getId().equals(payment.getId()) && "RECORDED".equals(other.getStatus())
                            && other.getAmount().compareTo(storedAmount) == 0 && other.getCurrency().equals(storedCurrency)
                            && other.getPaidAt().atZone(ZoneId.of(teacher.getTimezone())).toLocalDate()
                            .equals(paidAt.atZone(ZoneId.of(teacher.getTimezone())).toLocalDate()));
            audit.record(access.userId(), "PAYMENT_RECORDED", "payment", payment.getId(), storedAmount.toPlainString() + " " + storedCurrency, null);
            Map<String, Object> body = paymentView(payment);
            body.put("duplicateHint", hint);
            return body;
        });
    }

    @Transactional
    public Map<String, Object> allocate(UUID paymentId, long version, List<AllocationCommand> commands, String idempotencyKey) {
        Access access = actor();
        return idempotency.execute(access.userId(), "POST /api/v1/payments/{id}/allocations", idempotencyKey,
                Map.of("paymentId", paymentId, "version", version, "allocations", commands), Map.class, () -> {
                    Payment payment = lockPayment(paymentId, access);
                    expectVersion(payment.getVersion(), version);
                    if (!"RECORDED".equals(payment.getStatus())) {
                        throw ApiExceptions.conflict("PAYMENT_VOID", "El pago está anulado.");
                    }
                    List<UUID> statementIds = commands.stream().map(AllocationCommand::statementId).sorted().toList();
                    locks.lock(ResourceLock.LockKey.payment(paymentId));
                    statementIds.forEach(id -> locks.lock(ResourceLock.LockKey.statement(id)));
                    for (AllocationCommand command : commands) {
                        MonthlyStatement statement = lockStatement(command.statementId(), access);
                        if (!statement.getStudentId().equals(payment.getStudentId()) || !statement.getTeacherId().equals(payment.getTeacherId())) {
                            throw ApiExceptions.notFound();
                        }
                        if (!statement.getCurrency().equals(payment.getCurrency())) {
                            throw ApiExceptions.conflict("CURRENCY_MISMATCH", "No se puede imputar un pago a una liquidación de otra moneda.");
                        }
                        if (!"ISSUED".equals(statement.getStatus())) {
                            throw ApiExceptions.conflict("STATEMENT_NOT_ISSUED", "Solo se imputa a una liquidación emitida.");
                        }
                        BigDecimal amount = MoneyMath.money(command.amount(), false);
                        if (amount.signum() <= 0) {
                            throw ApiExceptions.bad("INVALID_AMOUNT", "La imputación debe ser positiva.");
                        }
                        if (amount.compareTo(available(payment)) > 0) {
                            throw ApiExceptions.conflict("PAYMENT_EXHAUSTED", "El pago no tiene saldo suficiente.");
                        }
                        if (amount.compareTo(debt(statement)) > 0) {
                            throw ApiExceptions.conflict("STATEMENT_OVERPAY", "La imputación supera la deuda.");
                        }
                        saveAllocation(payment.getId(), statement.getId(), "APPLY", amount, null, access.userId(), null);
                    }
                    audit.record(access.userId(), "PAYMENT_ALLOCATED", "payment", paymentId, null, null);
                    return paymentView(payment);
                });
    }

    @Transactional
    public Map<String, Object> reverseAllocation(UUID allocationId, String reason) {
        Access access = actor();
        PaymentAllocation allocation = allocations.findById(allocationId).orElseThrow(ApiExceptions::notFound);
        if (!"APPLY".equals(allocation.getKind()) || allocations.findByReversesAllocationId(allocationId).isPresent()) {
            throw ApiExceptions.conflict("ALLOCATION_ALREADY_REVERSED", "La imputación ya fue revertida.");
        }
        Payment payment = lockPayment(allocation.getPaymentId(), access);
        lockStatement(allocation.getStatementId(), access);
        saveAllocation(payment.getId(), allocation.getStatementId(), "REVERSE", allocation.getAmount().negate(), allocation.getId(),
                access.userId(), Texts.reason(reason));
        audit.record(access.userId(), "ALLOCATION_REVERSED", "payment_allocation", allocationId, null, reason);
        return paymentView(payment);
    }

    @Transactional
    public Map<String, Object> voidPayment(UUID id, long version, String reason, String idempotencyKey) {
        Access access = actor();
        return idempotency.execute(access.userId(), "POST /api/v1/payments/{id}/void", idempotencyKey,
                Map.of("id", id, "version", version, "reason", reason), Map.class, () -> {
                    Payment payment = lockPayment(id, access);
                    expectVersion(payment.getVersion(), version);
                    for (PaymentAllocation allocation : allocations.findByPaymentId(id)) {
                        if ("APPLY".equals(allocation.getKind()) && allocations.findByReversesAllocationId(allocation.getId()).isEmpty()) {
                            saveAllocation(payment.getId(), allocation.getStatementId(), "REVERSE", allocation.getAmount().negate(),
                                    allocation.getId(), access.userId(), Texts.reason(reason));
                        }
                    }
                    payment.setStatus("VOID");
                    payment.setVoidReason(Texts.reason(reason));
                    audit.record(access.userId(), "PAYMENT_VOIDED", "payment", id, null, reason);
                    return paymentView(payment);
                });
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> ownStatements(Access access) {
        if (!access.has("portal.read")) {
            throw ApiExceptions.forbidden();
        }
        if (access.studentId() == null) {
            return List.of();
        }
        return statements.findByStudentId(access.studentId()).stream().map(this::detail).toList();
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> ownPayments(Access access) {
        if (!access.has("portal.read")) {
            throw ApiExceptions.forbidden();
        }
        if (access.studentId() == null) {
            return List.of();
        }
        return payments.findByStudentIdOrderByPaidAtAsc(access.studentId()).stream().map(this::paymentView).toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getPayment(UUID id) {
        Access access = actor();
        Payment payment = payments.findById(id).orElseThrow(ApiExceptions::notFound);
        teaching.requireStudent(payment.getStudentId(), access);
        if (!access.admin() && (access.teacherId() == null || !access.teacherId().equals(payment.getTeacherId()))) {
            throw ApiExceptions.notFound();
        }
        return paymentView(payment);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> listPayments(UUID studentId) {
        Access access = actor();
        TeacherProfile teacher = teaching.requireActingTeacher(access);
        if (studentId != null) {
            teaching.requireStudent(studentId, access);
        }
        return payments.findByTeacherIdOrderByPaidAtAsc(teacher.getId()).stream()
                .filter(payment -> studentId == null || payment.getStudentId().equals(studentId))
                .map(this::paymentView).toList();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> accountSummary(UUID studentId, LocalDate from, LocalDate to) {
        Access access = currentUser.require();
        UUID target = access.studentId() != null && !access.has("billing.manage") ? access.studentId() : studentId;
        if (target == null) {
            throw ApiExceptions.bad("STUDENT_REQUIRED", "Indica el alumno.");
        }
        if (access.has("billing.manage") || access.admin()) {
            teaching.requireStudent(target, access);
        } else if (access.studentId() == null || !access.studentId().equals(target)) {
            throw ApiExceptions.notFound();
        }
        TeacherProfile teacher = teaching.requireActingTeacher(access.admin() || access.teacherId() != null
                ? access : new Access(access.userId(), access.email(), access.securityVersion(), access.accountVersion(),
                java.util.Set.of("ADMIN"), access.permissions(), null, access.studentId()));
        List<Map<String, Object>> currencies = new ArrayList<>();
        for (String currency : List.of("EUR", "USD", "UYU")) {
            BigDecimal debt = statements.findByTeacherIdAndStudentId(teacher.getId(), target).stream()
                    .filter(statement -> currency.equals(statement.getCurrency()) && "ISSUED".equals(statement.getStatus()))
                    .map(this::debt).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal credit = payments.findByStudentIdOrderByPaidAtAsc(target).stream()
                    .filter(payment -> currency.equals(payment.getCurrency()) && "RECORDED".equals(payment.getStatus()))
                    .map(this::available).reduce(BigDecimal.ZERO, BigDecimal::add);
            if (debt.signum() == 0 && credit.signum() == 0) {
                continue;
            }
            currencies.add(Map.of("currency", currency, "debt", MoneyMath.plain(debt), "unallocated", MoneyMath.plain(credit)));
        }
        return Map.of("studentId", target, "from", String.valueOf(from), "to", String.valueOf(to), "currencies", currencies);
    }

    public List<Map<String, Object>> currencyRows(UUID teacherId, YearMonth period, ZoneId zone) {
        List<Map<String, Object>> rows = new ArrayList<>();
        for (String currency : List.of("EUR", "USD", "UYU")) {
            List<ClassCharge> periodCharges = charges.findByTeacherIdAndBillingPeriod(teacherId, period.atDay(1)).stream()
                    .filter(charge -> currency.equals(charge.getCurrency())).toList();
            List<Payment> currencyPayments = payments.findByTeacherIdOrderByPaidAtAsc(teacherId).stream()
                    .filter(payment -> currency.equals(payment.getCurrency())).toList();
            if (periodCharges.isEmpty() && currencyPayments.isEmpty()) {
                continue;
            }
            BigDecimal undocumented = periodCharges.stream()
                    .filter(charge -> items.findByClassChargeId(charge.getId()).isEmpty() && adjustments.findByClassChargeId(charge.getId()).isEmpty())
                    .map(ClassCharge::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal openDebt = statements.findByTeacherId(teacherId).stream()
                    .filter(statement -> currency.equals(statement.getCurrency()) && statement.getBillingPeriod().equals(period.atDay(1)))
                    .filter(statement -> "ISSUED".equals(statement.getStatus()))
                    .map(this::debt).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal paid = currencyPayments.stream()
                    .filter(payment -> "RECORDED".equals(payment.getStatus()))
                    .filter(payment -> YearMonth.from(payment.getPaidAt().atZone(zone)).equals(period))
                    .map(Payment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
            BigDecimal credit = currencyPayments.stream().map(this::available).reduce(BigDecimal.ZERO, BigDecimal::add);
            rows.add(Map.of(
                    "currency", currency,
                    "charged", MoneyMath.plain(periodCharges.stream().map(ClassCharge::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add)),
                    "undocumented", MoneyMath.plain(undocumented),
                    "debt", MoneyMath.plain(openDebt),
                    "payments", MoneyMath.plain(paid),
                    "unallocated", MoneyMath.plain(credit)));
        }
        return rows;
    }

    private Map<String, Object> rebuild(Access access, UUID studentId, YearMonth period, String currency, LocalDate requestedDue) {
        StudentProfile student = teaching.requireStudent(studentId, access);
        TeacherProfile teacher = teaching.requireActingTeacher(access);
        locks.lock(ResourceLock.LockKey.teacher(teacher.getId()), ResourceLock.LockKey.student(studentId));
        MonthlyStatement statement = statements.findByTeacherIdAndStudentIdAndBillingPeriodAndCurrency(
                teacher.getId(), studentId, period.atDay(1), currency).orElse(null);
        if (statement != null && !"DRAFT".equals(statement.getStatus())) {
            throw ApiExceptions.conflict("STATEMENT_NOT_DRAFT", "La liquidación ya fue emitida o anulada y no se reconstruye.");
        }
        Map<String, Object> proposal = proposal(teacher, student, period, currency, requestedDue);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> chargeLines = (List<Map<String, Object>>) proposal.get("charges");
        if (chargeLines.isEmpty()) {
            throw ApiExceptions.conflict("NO_CHARGES", "No hay cargos de clase para documentar en esa moneda.");
        }
        if (statement == null) {
            statement = new MonthlyStatement();
            statement.setTeacherId(teacher.getId());
            statement.setStudentId(studentId);
            statement.setBillingPeriod(period.atDay(1));
            statement.setCurrency(currency);
            statement.setStatus("DRAFT");
            statement.setDueDate((LocalDate) proposal.get("dueDate"));
            statements.saveAndFlush(statement);
        } else {
            statement.setDueDate((LocalDate) proposal.get("dueDate"));
            items.findByStatementId(statement.getId()).stream()
                    .filter(item -> "CLASS".equals(item.getKind()) || "FEE".equals(item.getKind()))
                    .forEach(items::delete);
            items.flush();
        }
        for (Map<String, Object> line : chargeLines) {
            StatementItem item = new StatementItem();
            item.setId(UUID.randomUUID());
            item.setStatementId(statement.getId());
            item.setKind("CLASS");
            item.setClassChargeId((UUID) line.get("chargeId"));
            item.setDescription("Clase " + line.get("description"));
            item.setAmount(new BigDecimal(line.get("amount").toString()));
            item.setSnapshotData(line.get("hourlyRate") + " x " + line.get("minutes"));
            item.setCreatedAt(ClockHolder.instant());
            items.save(item);
        }
        BigDecimal fee = new BigDecimal(proposal.get("fee").toString());
        if (fee.signum() > 0) {
            StatementItem item = new StatementItem();
            item.setId(UUID.randomUUID());
            item.setStatementId(statement.getId());
            item.setKind("FEE");
            item.setDescription("Comisión mensual");
            item.setAmount(fee);
            item.setCreatedAt(ClockHolder.instant());
            items.save(item);
        }
        return detail(statement);
    }

    private Map<String, Object> proposal(TeacherProfile teacher, StudentProfile student, YearMonth period, String currency, LocalDate requestedDue) {
        List<ClassCharge> periodCharges = charges.findByTeacherIdAndStudentIdAndBillingPeriod(teacher.getId(), student.getId(), period.atDay(1)).stream()
                .filter(charge -> currency.equals(charge.getCurrency())).toList();
        List<Enrollment> enrollments = teaching.enrollmentsOfStudentWithTeacher(teacher.getId(), student.getId());
        LocalDate anchor = period.atDay(1);
        LocalDate earliest = enrollments.stream().map(Enrollment::getValidFrom)
                .filter(date -> !date.isAfter(period.atEndOfMonth()))
                .min(Comparator.naturalOrder()).orElse(anchor);
        if (earliest.isAfter(anchor)) {
            anchor = earliest;
        }
        BigDecimal fee = periodCharges.isEmpty()
                ? BigDecimal.ZERO.setScale(2)
                : teaching.monthlyFee(teacher.getId(), student.getId(), currency, anchor);
        LocalDate due = requestedDue;
        if (due == null) {
            if (anchor.isAfter(period.atDay(5))) {
                throw ApiExceptions.bad("DUE_DATE_REQUIRED", "El alta es posterior al día 5. Indica el vencimiento acordado.");
            }
            due = period.atDay(5);
        }
        List<Map<String, Object>> lines = periodCharges.stream().map(charge -> Map.<String, Object>of(
                "chargeId", charge.getId(),
                "amount", MoneyMath.plain(charge.getAmount()),
                "hourlyRate", charge.getHourlyRateSnapshot().toPlainString(),
                "minutes", charge.getDurationMinutesSnapshot(),
                "description", charge.getBillingPeriod() + " " + charge.getDurationMinutesSnapshot() + " min"
        )).toList();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("studentId", student.getId());
        body.put("period", period.toString());
        body.put("currency", currency);
        body.put("charges", lines);
        body.put("fee", MoneyMath.plain(fee));
        body.put("dueDate", due);
        body.put("total", MoneyMath.plain(periodCharges.stream().map(ClassCharge::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add).add(fee)));
        return body;
    }

    private List<Map<String, Object>> rebalance(MonthlyStatement statement, BigDecimal adjusted, Access access) {
        BigDecimal paid = netPaid(statement);
        if (paid.compareTo(adjusted) <= 0) {
            return List.of();
        }
        List<PaymentAllocation> openApplies = allocations.findByStatementId(statement.getId()).stream()
                .filter(allocation -> "APPLY".equals(allocation.getKind()))
                .filter(allocation -> allocations.findByReversesAllocationId(allocation.getId()).isEmpty())
                .toList();
        List<UUID> paymentIds = new ArrayList<>();
        for (PaymentAllocation allocation : openApplies) {
            saveAllocation(allocation.getPaymentId(), statement.getId(), "REVERSE", allocation.getAmount().negate(), allocation.getId(),
                    access.userId(), "Rebalanceo por ajuste");
            if (!paymentIds.contains(allocation.getPaymentId())) {
                paymentIds.add(allocation.getPaymentId());
            }
        }
        allocations.flush();
        List<Payment> ordered = paymentIds.stream().map(id -> payments.findById(id).orElseThrow())
                .sorted(Comparator.comparing(Payment::getPaidAt).thenComparing(Payment::getId)).toList();
        BigDecimal remaining = adjusted;
        List<Map<String, Object>> rows = new ArrayList<>();
        for (Payment payment : ordered) {
            BigDecimal room = available(payment);
            BigDecimal apply = room.min(remaining);
            if (apply.signum() > 0) {
                saveAllocation(payment.getId(), statement.getId(), "APPLY", apply, null, access.userId(), "Reaplicación por ajuste");
                remaining = remaining.subtract(apply);
            }
            rows.add(Map.of("paymentId", payment.getId(), "reapplied", MoneyMath.plain(apply.max(BigDecimal.ZERO)),
                    "unallocated", MoneyMath.plain(room.subtract(apply.max(BigDecimal.ZERO)))));
        }
        return rows;
    }

    private void saveAllocation(UUID paymentId, UUID statementId, String kind, BigDecimal amount, UUID reverses, UUID actor, String reason) {
        PaymentAllocation allocation = new PaymentAllocation();
        allocation.setId(UUID.randomUUID());
        allocation.setPaymentId(paymentId);
        allocation.setStatementId(statementId);
        allocation.setKind(kind);
        allocation.setAmount(amount);
        allocation.setReversesAllocationId(reverses);
        allocation.setCreatedBy(actor);
        allocation.setCreatedAt(ClockHolder.instant());
        allocation.setReason(reason);
        allocations.saveAndFlush(allocation);
    }

    private Map<String, Object> detail(MonthlyStatement statement) {
        BigDecimal issued = items.findByStatementId(statement.getId()).stream().map(StatementItem::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal adjustment = adjustments.findByStatementId(statement.getId()).stream().map(StatementAdjustment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal adjusted = Ledger.money(issued.add(adjustment));
        BigDecimal paid = netPaid(statement);
        BigDecimal due = Ledger.debt(adjusted, paid);
        TeacherProfile teacher = teaching.teacher(statement.getTeacherId());
        LocalDate today = LocalDate.now(ClockHolder.instant().atZone(ZoneId.of(teacher.getTimezone())).getZone());
        today = ClockHolder.instant().atZone(ZoneId.of(teacher.getTimezone())).toLocalDate();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", statement.getId());
        body.put("studentId", statement.getStudentId());
        body.put("teacherId", statement.getTeacherId());
        body.put("period", YearMonth.from(statement.getBillingPeriod()).toString());
        body.put("currency", statement.getCurrency());
        body.put("status", statement.getStatus());
        body.put("dueDate", statement.getDueDate());
        body.put("issuedTotal", MoneyMath.plain(issued));
        body.put("adjustedTotal", MoneyMath.plain(adjusted));
        body.put("paid", MoneyMath.plain(paid));
        body.put("debt", MoneyMath.plain(due));
        body.put("paymentStatus", "VOID".equals(statement.getStatus()) ? "VOID" : Ledger.paymentStatus(adjusted, paid));
        body.put("overdue", Ledger.overdue(today, statement.getDueDate(), due, statement.getStatus()));
        body.put("version", statement.getVersion());
        body.put("items", items.findByStatementId(statement.getId()).stream().map(item -> Map.of(
                "id", item.getId(), "kind", item.getKind(), "amount", MoneyMath.plain(item.getAmount()), "description", item.getDescription())).toList());
        body.put("adjustments", adjustments.findByStatementId(statement.getId()).stream().map(item -> Map.of(
                "id", item.getId(), "amount", MoneyMath.plain(item.getAmount()), "reason", item.getReason(),
                "classChargeId", String.valueOf(item.getClassChargeId()))).toList());
        return body;
    }

    private Map<String, Object> paymentView(Payment payment) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("id", payment.getId());
        body.put("studentId", payment.getStudentId());
        body.put("amount", MoneyMath.plain(payment.getAmount()));
        body.put("currency", payment.getCurrency());
        body.put("paidAt", payment.getPaidAt());
        body.put("method", payment.getMethod());
        body.put("externalReference", payment.getExternalReference());
        body.put("originalAmount", payment.getOriginalAmount() == null ? null : MoneyMath.plain(payment.getOriginalAmount()));
        body.put("originalCurrency", payment.getOriginalCurrency());
        body.put("exchangeRate", payment.getExchangeRate() == null ? null : payment.getExchangeRate().toPlainString());
        body.put("status", payment.getStatus());
        body.put("available", MoneyMath.plain(available(payment)));
        body.put("version", payment.getVersion());
        return body;
    }

    private BigDecimal adjustedTotal(MonthlyStatement statement) {
        BigDecimal issued = items.findByStatementId(statement.getId()).stream().map(StatementItem::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal adjustment = adjustments.findByStatementId(statement.getId()).stream().map(StatementAdjustment::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        return Ledger.money(issued.add(adjustment));
    }

    private BigDecimal netPaid(MonthlyStatement statement) {
        return allocations.findByStatementId(statement.getId()).stream()
                .filter(allocation -> payments.findById(allocation.getPaymentId()).map(payment -> "RECORDED".equals(payment.getStatus())).orElse(false))
                .map(PaymentAllocation::getAmount)
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
    }

    private BigDecimal debt(MonthlyStatement statement) {
        return Ledger.debt(adjustedTotal(statement), netPaid(statement));
    }

    private BigDecimal available(Payment payment) {
        if (!"RECORDED".equals(payment.getStatus())) {
            return BigDecimal.ZERO.setScale(2);
        }
        BigDecimal used = allocations.findByPaymentId(payment.getId()).stream().map(PaymentAllocation::getAmount)
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
        return Ledger.money(payment.getAmount().subtract(used));
    }

    private MonthlyStatement lockStatement(UUID id, Access access) {
        MonthlyStatement statement = statements.lock(id).orElseThrow(ApiExceptions::notFound);
        teaching.requireStudent(statement.getStudentId(), access);
        if (!access.admin() && (access.teacherId() == null || !access.teacherId().equals(statement.getTeacherId()))) {
            throw ApiExceptions.notFound();
        }
        return statement;
    }

    private MonthlyStatement lockless(UUID id, Access access) {
        MonthlyStatement statement = statements.findById(id).orElseThrow(ApiExceptions::notFound);
        teaching.requireStudent(statement.getStudentId(), access);
        return statement;
    }

    private Payment lockPayment(UUID id, Access access) {
        Payment payment = payments.lock(id).orElseThrow(ApiExceptions::notFound);
        teaching.requireStudent(payment.getStudentId(), access);
        if (!access.admin() && (access.teacherId() == null || !access.teacherId().equals(payment.getTeacherId()))) {
            throw ApiExceptions.notFound();
        }
        return payment;
    }

    private void expectDraft(MonthlyStatement statement) {
        if (!"DRAFT".equals(statement.getStatus())) {
            throw ApiExceptions.conflict("STATEMENT_NOT_DRAFT", "La liquidación no está en borrador.");
        }
    }

    private void expectVersion(long actual, long expected) {
        if (actual != expected) {
            throw ApiExceptions.conflict("VERSION_CONFLICT", "El recurso cambió. Vuelve a cargarlo e inténtalo de nuevo.");
        }
    }

    private Access actor() {
        Access access = currentUser.require();
        teaching.requirePermission(access, "billing.manage");
        return access;
    }

    public record DraftAdjustment(String amount, String reason) {
    }

    public record AllocationCommand(UUID statementId, String amount) {
    }
}

interface StatementRepository extends JpaRepository<MonthlyStatement, UUID> {
    java.util.Optional<MonthlyStatement> findByTeacherIdAndStudentIdAndBillingPeriodAndCurrency(UUID teacherId, UUID studentId, LocalDate period, String currency);
    List<MonthlyStatement> findByTeacherId(UUID teacherId);
    List<MonthlyStatement> findByTeacherIdAndStudentId(UUID teacherId, UUID studentId);
    List<MonthlyStatement> findByStudentId(UUID studentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from MonthlyStatement s where s.id = :id")
    java.util.Optional<MonthlyStatement> lock(UUID id);
}

interface ItemRepository extends JpaRepository<StatementItem, UUID> {
    List<StatementItem> findByStatementId(UUID statementId);
    java.util.Optional<StatementItem> findByClassChargeId(UUID classChargeId);
    void flush();
}

interface AdjustmentRepository extends JpaRepository<StatementAdjustment, UUID> {
    List<StatementAdjustment> findByStatementId(UUID statementId);
    java.util.Optional<StatementAdjustment> findByClassChargeId(UUID classChargeId);
}

interface PaymentRepository extends JpaRepository<Payment, UUID> {
    List<Payment> findByStudentIdOrderByPaidAtAsc(UUID studentId);
    List<Payment> findByTeacherIdOrderByPaidAtAsc(UUID teacherId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.id = :id")
    java.util.Optional<Payment> lock(UUID id);
}

interface AllocationRepository extends JpaRepository<PaymentAllocation, UUID> {
    List<PaymentAllocation> findByStatementId(UUID statementId);
    List<PaymentAllocation> findByPaymentId(UUID paymentId);
    java.util.Optional<PaymentAllocation> findByReversesAllocationId(UUID allocationId);
    void flush();
}
