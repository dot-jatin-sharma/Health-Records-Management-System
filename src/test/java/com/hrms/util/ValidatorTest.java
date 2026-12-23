package com.hrms.util;

import com.hrms.exception.ValidationException;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ValidatorTest {

    @Test
    void validUsernameAccepted() {
        assertEquals("dr_rao_1", Validator.validateUsername(" dr_rao_1 "));
    }

    @Test
    void invalidUsernameRejected() {
        assertThrows(ValidationException.class, () -> Validator.validateUsername("ab"));
        assertThrows(ValidationException.class, () -> Validator.validateUsername("bad-user"));
    }

    @Test
    void validEmailAccepted() {
        assertEquals("user@example.com", Validator.validateEmail("user@example.com"));
    }

    @Test
    void invalidEmailRejected() {
        assertThrows(ValidationException.class, () -> Validator.validateEmail("not-an-email"));
        assertThrows(ValidationException.class, () -> Validator.validateEmail(""));
    }

    @Test
    void phoneValidationRespectsRequiredAndOptional() {
        assertEquals("+919800001001", Validator.validatePhone("+919800001001", true));
        assertNull(Validator.validatePhone("", false));
        assertThrows(ValidationException.class, () -> Validator.validatePhone("", true));
        assertThrows(ValidationException.class, () -> Validator.validatePhone("12345", true));
    }

    @Test
    void passwordRequiresEightCharsLetterAndDigit() {
        assertDoesNotThrow(() -> Validator.validatePassword("Demo@1234".toCharArray()));
        assertThrows(ValidationException.class, () -> Validator.validatePassword("Short1a".toCharArray()));
        assertThrows(ValidationException.class, () -> Validator.validatePassword("onlyletters".toCharArray()));
        assertThrows(ValidationException.class, () -> Validator.validatePassword("12345678".toCharArray()));
    }

    @Test
    void emergencyReasonRequiresTenCharacters() {
        assertEquals("Patient unconscious", Validator.validateEmergencyReason(" Patient unconscious "));
        assertThrows(ValidationException.class, () -> Validator.validateEmergencyReason("Urgent"));
    }

    @Test
    void futureDateRejected() {
        assertDoesNotThrow(() -> Validator.validateNotFutureDate(LocalDate.now(), "Visit date"));
        assertThrows(ValidationException.class,
                () -> Validator.validateNotFutureDate(LocalDate.now().plusDays(1), "Visit date"));
    }

    @Test
    void prescriptionEndDateBeforeStartDateRejected() {
        LocalDate start = LocalDate.of(2026, 10, 20);
        assertDoesNotThrow(() -> Validator.validatePrescriptionDates(start, start.plusDays(5)));
        assertDoesNotThrow(() -> Validator.validatePrescriptionDates(start, null));
        assertThrows(ValidationException.class,
                () -> Validator.validatePrescriptionDates(start, start.minusDays(1)));
    }

    @Test
    void vitalsWithinRangeAcceptedAndOutOfRangeRejected() {
        assertDoesNotThrow(() -> Validator.validateVitals(
                new BigDecimal("37.0"), 120, 80, 72, new BigDecimal("65.0"), new BigDecimal("170.0")));
        assertThrows(ValidationException.class, () -> Validator.validateVitals(
                new BigDecimal("49.0"), null, null, null, null, null));
        assertThrows(ValidationException.class, () -> Validator.validateVitals(
                null, 300, null, null, null, null));
    }
}
