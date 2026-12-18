package com.englishclass.billing;

import com.englishclass.shared.persistence.MutableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "class_charges")
class ClassCharge {
    @Id
    private UUID id;
    @Column(nullable = false, unique = true)
    private UUID participationId;
    @Column(nullable = false)
    private UUID teacherId;
    @Column(nullable = false)
    private UUID studentId;
    @Column(nullable = false)
    private LocalDate billingPeriod;
    @Column(nullable = false, precision = 18, scale = 6)
    private BigDecimal hourlyRateSnapshot;
    @Column(nullable = false)
    private int durationMinutesSnapshot;
    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;
    @Column(nullable = false)
    private String currency;
    @Column(nullable = false)
    private Instant createdAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getParticipationId() { return participationId; }
    public void setParticipationId(UUID participationId) { this.participationId = participationId; }
    public UUID getTeacherId() { return teacherId; }
    public void setTeacherId(UUID teacherId) { this.teacherId = teacherId; }
    public UUID getStudentId() { return studentId; }
    public void setStudentId(UUID studentId) { this.studentId = studentId; }
    public LocalDate getBillingPeriod() { return billingPeriod; }
    public void setBillingPeriod(LocalDate billingPeriod) { this.billingPeriod = billingPeriod; }
    public BigDecimal getHourlyRateSnapshot() { return hourlyRateSnapshot; }
    public void setHourlyRateSnapshot(BigDecimal hourlyRateSnapshot) { this.hourlyRateSnapshot = hourlyRateSnapshot; }
    public int getDurationMinutesSnapshot() { return durationMinutesSnapshot; }
    public void setDurationMinutesSnapshot(int durationMinutesSnapshot) { this.durationMinutesSnapshot = durationMinutesSnapshot; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}

@Entity
@Table(name = "monthly_statements")
class MonthlyStatement extends MutableEntity {
    @Column(nullable = false)
    private UUID teacherId;
    @Column(nullable = false)
    private UUID studentId;
    @Column(nullable = false)
    private LocalDate billingPeriod;
    @Column(nullable = false)
    private String currency;
    @Column(nullable = false)
    private String status;
    @Column(nullable = false)
    private LocalDate dueDate;
    private Instant issuedAt;

    public UUID getTeacherId() { return teacherId; }
    public void setTeacherId(UUID teacherId) { this.teacherId = teacherId; }
    public UUID getStudentId() { return studentId; }
    public void setStudentId(UUID studentId) { this.studentId = studentId; }
    public LocalDate getBillingPeriod() { return billingPeriod; }
    public void setBillingPeriod(LocalDate billingPeriod) { this.billingPeriod = billingPeriod; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public LocalDate getDueDate() { return dueDate; }
    public void setDueDate(LocalDate dueDate) { this.dueDate = dueDate; }
    public Instant getIssuedAt() { return issuedAt; }
    public void setIssuedAt(Instant issuedAt) { this.issuedAt = issuedAt; }
}

@Entity
@Table(name = "statement_items")
class StatementItem {
    @Id
    private UUID id;
    @Column(nullable = false)
    private UUID statementId;
    @Column(nullable = false)
    private String kind;
    private UUID classChargeId;
    @Column(nullable = false)
    private String description;
    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;
    @Column(columnDefinition = "text")
    private String snapshotData;
    @Column(nullable = false)
    private Instant createdAt;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getStatementId() { return statementId; }
    public void setStatementId(UUID statementId) { this.statementId = statementId; }
    public String getKind() { return kind; }
    public void setKind(String kind) { this.kind = kind; }
    public UUID getClassChargeId() { return classChargeId; }
    public void setClassChargeId(UUID classChargeId) { this.classChargeId = classChargeId; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getSnapshotData() { return snapshotData; }
    public void setSnapshotData(String snapshotData) { this.snapshotData = snapshotData; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}

@Entity
@Table(name = "statement_adjustments")
class StatementAdjustment {
    @Id
    private UUID id;
    @Column(nullable = false)
    private UUID statementId;
    private UUID classChargeId;
    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;
    @Column(nullable = false)
    private String reason;
    @Column(nullable = false)
    private UUID createdBy;
    @Column(nullable = false)
    private Instant createdAt;
    private UUID reversesAdjustmentId;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getStatementId() { return statementId; }
    public void setStatementId(UUID statementId) { this.statementId = statementId; }
    public UUID getClassChargeId() { return classChargeId; }
    public void setClassChargeId(UUID classChargeId) { this.classChargeId = classChargeId; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public UUID getReversesAdjustmentId() { return reversesAdjustmentId; }
    public void setReversesAdjustmentId(UUID reversesAdjustmentId) { this.reversesAdjustmentId = reversesAdjustmentId; }
}

@Entity
@Table(name = "payments")
class Payment extends MutableEntity {
    @Column(nullable = false)
    private UUID teacherId;
    @Column(nullable = false)
    private UUID studentId;
    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;
    @Column(nullable = false)
    private String currency;
    @Column(nullable = false)
    private Instant paidAt;
    @Column(nullable = false)
    private String method;
    private String externalReference;
    @Column(precision = 14, scale = 2)
    private BigDecimal originalAmount;
    private String originalCurrency;
    @Column(precision = 18, scale = 6)
    private BigDecimal exchangeRate;
    @Column(nullable = false)
    private String status;
    private String voidReason;
    @Column(nullable = false)
    private UUID createdBy;

    public UUID getTeacherId() { return teacherId; }
    public void setTeacherId(UUID teacherId) { this.teacherId = teacherId; }
    public UUID getStudentId() { return studentId; }
    public void setStudentId(UUID studentId) { this.studentId = studentId; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }
    public Instant getPaidAt() { return paidAt; }
    public void setPaidAt(Instant paidAt) { this.paidAt = paidAt; }
    public String getMethod() { return method; }
    public void setMethod(String method) { this.method = method; }
    public String getExternalReference() { return externalReference; }
    public void setExternalReference(String externalReference) { this.externalReference = externalReference; }
    public BigDecimal getOriginalAmount() { return originalAmount; }
    public void setOriginalAmount(BigDecimal originalAmount) { this.originalAmount = originalAmount; }
    public String getOriginalCurrency() { return originalCurrency; }
    public void setOriginalCurrency(String originalCurrency) { this.originalCurrency = originalCurrency; }
    public BigDecimal getExchangeRate() { return exchangeRate; }
    public void setExchangeRate(BigDecimal exchangeRate) { this.exchangeRate = exchangeRate; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getVoidReason() { return voidReason; }
    public void setVoidReason(String voidReason) { this.voidReason = voidReason; }
    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }
}

@Entity
@Table(name = "payment_allocations")
class PaymentAllocation {
    @Id
    private UUID id;
    @Column(nullable = false)
    private UUID paymentId;
    @Column(nullable = false)
    private UUID statementId;
    @Column(nullable = false)
    private String kind;
    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;
    private UUID reversesAllocationId;
    @Column(nullable = false)
    private UUID createdBy;
    @Column(nullable = false)
    private Instant createdAt;
    private String reason;

    public UUID getId() { return id; }
    public void setId(UUID id) { this.id = id; }
    public UUID getPaymentId() { return paymentId; }
    public void setPaymentId(UUID paymentId) { this.paymentId = paymentId; }
    public UUID getStatementId() { return statementId; }
    public void setStatementId(UUID statementId) { this.statementId = statementId; }
    public String getKind() { return kind; }
    public void setKind(String kind) { this.kind = kind; }
    public BigDecimal getAmount() { return amount; }
    public void setAmount(BigDecimal amount) { this.amount = amount; }
    public UUID getReversesAllocationId() { return reversesAllocationId; }
    public void setReversesAllocationId(UUID reversesAllocationId) { this.reversesAllocationId = reversesAllocationId; }
    public UUID getCreatedBy() { return createdBy; }
    public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }
}
