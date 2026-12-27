package com.hrms.util;

import com.hrms.exception.ValidationException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

/**
 * Strict YYYY-MM-DD date parsing and age calculation (Section 9.3, 10.1).
 */
public final class DateUtil {

    private static final DateTimeFormatter DATE_FMT =
            DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter DT_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private DateUtil() {}

    public static LocalDate parseDate(String text) {
        if (text == null || text.isBlank()) {
            throw new ValidationException("Date must be YYYY-MM-DD.");
        }
        try {
            return LocalDate.parse(text.trim(), DATE_FMT);
        } catch (DateTimeParseException e) {
            throw new ValidationException("Date must be YYYY-MM-DD.");
        }
    }

    public static LocalDate parseOptionalDate(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return parseDate(text);
    }

    public static String formatDate(LocalDate date) {
        return date == null ? "" : DATE_FMT.format(date);
    }

    public static String formatDateTime(LocalDateTime dt) {
        return dt == null ? "" : DT_FMT.format(dt);
    }

    public static int calculateAge(LocalDate dob) {
        if (dob == null) {
            return 0;
        }
        return Period.between(dob, LocalDate.now()).getYears();
    }
}
