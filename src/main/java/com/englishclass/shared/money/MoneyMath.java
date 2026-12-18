package com.englishclass.shared.money;

import com.englishclass.shared.error.ApiExceptions;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Set;

public final class MoneyMath {

    public static final Set<String> CURRENCIES = Set.of("EUR", "USD", "UYU");

    private MoneyMath() {
    }

    public static BigDecimal classAmount(BigDecimal hourlyRate, int durationMinutes) {
        return hourlyRate.multiply(BigDecimal.valueOf(durationMinutes))
                .divide(BigDecimal.valueOf(60), 2, RoundingMode.HALF_UP);
    }

    public static BigDecimal convert(BigDecimal originalAmount, BigDecimal exchangeRate) {
        return originalAmount.multiply(exchangeRate).setScale(2, RoundingMode.HALF_UP);
    }

    public static String currency(String raw) {
        if (raw == null || !CURRENCIES.contains(raw)) {
            throw ApiExceptions.bad("INVALID_CURRENCY", "La moneda debe ser EUR, USD o UYU.");
        }
        return raw;
    }

    public static BigDecimal money(String raw, boolean allowNegative) {
        if (raw == null || !raw.matches(allowNegative ? "-?\\d+(\\.\\d{1,2})?" : "\\d+(\\.\\d{1,2})?")) {
            throw ApiExceptions.bad("INVALID_AMOUNT", "El importe debe ser un decimal con hasta dos lugares.");
        }
        return new BigDecimal(raw).setScale(2);
    }

    public static BigDecimal rate(String raw) {
        if (raw == null || !raw.matches("\\d+(\\.\\d{1,6})?")) {
            throw ApiExceptions.bad("INVALID_RATE", "La tarifa o la tasa debe ser un decimal positivo de hasta seis lugares.");
        }
        BigDecimal value = new BigDecimal(raw);
        if (value.signum() < 0) {
            throw ApiExceptions.bad("INVALID_RATE", "La tarifa no puede ser negativa.");
        }
        return value;
    }

    public static String plain(BigDecimal value) {
        return value.setScale(2, RoundingMode.UNNECESSARY).toPlainString();
    }

    public static String plainRate(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }
}
