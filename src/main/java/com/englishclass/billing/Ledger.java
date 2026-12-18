package com.englishclass.billing;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

public final class Ledger {

    private Ledger() {
    }

    public static BigDecimal money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    public static BigDecimal debt(BigDecimal adjusted, BigDecimal paid) {
        BigDecimal value = money(adjusted).subtract(money(paid));
        return value.signum() < 0 ? money(BigDecimal.ZERO) : value;
    }

    public static String paymentStatus(BigDecimal adjusted, BigDecimal paid) {
        BigDecimal due = debt(adjusted, paid);
        if (paid.signum() == 0) {
            return due.signum() == 0 ? "PAID" : "UNPAID";
        }
        return due.signum() == 0 ? "PAID" : "PARTIALLY_PAID";
    }

    public static boolean overdue(LocalDate today, LocalDate dueDate, BigDecimal openDebt, String status) {
        return "ISSUED".equals(status) && openDebt.signum() > 0 && today.isAfter(dueDate);
    }
}
