package com.englishclass.shared.time;

import com.englishclass.shared.error.ApiExceptions;
import java.net.URI;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

public final class TimeSupport {

    private TimeSupport() {
    }

    public static ZoneId zone(String value) {
        try {
            return ZoneId.of(value);
        } catch (DateTimeException | NullPointerException ex) {
            throw ApiExceptions.bad("INVALID_TIMEZONE", "La zona horaria IANA no es válida.");
        }
    }

    public static void requireHttps(String url) {
        if (url == null || url.isBlank()) {
            return;
        }
        URI uri;
        try {
            uri = URI.create(url);
        } catch (IllegalArgumentException ex) {
            throw ApiExceptions.bad("INVALID_MEETING_URL", "El enlace del aula debe ser una URL https.");
        }
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getUserInfo() != null) {
            throw ApiExceptions.bad("INVALID_MEETING_URL", "El enlace del aula debe ser https, sin credenciales en la URL.");
        }
    }

    public static String timing(Instant now, Instant startsAt, int noticeHours) {
        Instant threshold = startsAt.minus(Duration.ofHours(noticeHours));
        return now.isAfter(threshold) ? "LATE" : "EARLY";
    }

    public static boolean past(Instant now, Instant startsAt) {
        return !now.isBefore(startsAt);
    }
}
