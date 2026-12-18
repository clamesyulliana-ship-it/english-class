package com.englishclass.billing;

import com.englishclass.shared.money.MoneyMath;
import com.englishclass.shared.time.ClockHolder;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class ChargeWriter {

    private final ChargeRepository charges;

    public ChargeWriter(ChargeRepository charges) {
        this.charges = charges;
    }

    public UUID createRegular(UUID participationId, UUID teacherId, UUID studentId, LocalDate period,
                              BigDecimal hourly, int minutes, String currency) {
        ClassCharge charge = new ClassCharge();
        charge.setId(UUID.randomUUID());
        charge.setParticipationId(participationId);
        charge.setTeacherId(teacherId);
        charge.setStudentId(studentId);
        charge.setBillingPeriod(period.withDayOfMonth(1));
        charge.setHourlyRateSnapshot(hourly);
        charge.setDurationMinutesSnapshot(minutes);
        charge.setAmount(MoneyMath.classAmount(hourly, minutes));
        charge.setCurrency(currency);
        charge.setCreatedAt(ClockHolder.instant());
        charges.save(charge);
        return charge.getId();
    }
}

interface ChargeRepository extends org.springframework.data.jpa.repository.JpaRepository<ClassCharge, UUID> {
    java.util.Optional<ClassCharge> findByParticipationId(UUID participationId);
    java.util.List<ClassCharge> findByTeacherIdAndStudentIdAndBillingPeriod(UUID teacherId, UUID studentId, LocalDate period);
    java.util.List<ClassCharge> findByTeacherIdAndBillingPeriod(UUID teacherId, LocalDate period);
    java.util.List<ClassCharge> findByStudentId(UUID studentId);
}
