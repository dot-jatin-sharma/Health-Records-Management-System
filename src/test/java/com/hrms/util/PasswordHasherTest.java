package com.hrms.util;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PasswordHasherTest {

    @Test
    void hashAndVerifySucceeds() {
        String stored = PasswordHasher.hash("Admin@1234".toCharArray());
        assertTrue(PasswordHasher.verify("Admin@1234".toCharArray(), stored));
    }

    @Test
    void wrongPasswordFailsVerification() {
        String stored = PasswordHasher.hash("Demo@1234".toCharArray());
        assertFalse(PasswordHasher.verify("Wrong@1234".toCharArray(), stored));
    }

    @Test
    void twoHashesOfSamePasswordDifferDueToRandomSalt() {
        String h1 = PasswordHasher.hash("Demo@1234".toCharArray());
        String h2 = PasswordHasher.hash("Demo@1234".toCharArray());
        assertNotEquals(h1, h2);
        assertTrue(PasswordHasher.verify("Demo@1234".toCharArray(), h1));
        assertTrue(PasswordHasher.verify("Demo@1234".toCharArray(), h2));
    }

    @Test
    void storedFormatMatchesPbkdf2Specification() {
        String stored = PasswordHasher.hash("Demo@1234".toCharArray());
        String[] parts = stored.split("\\$");
        assertEquals(4, parts.length);
        assertEquals("pbkdf2", parts[0]);
        assertEquals("210000", parts[1]);
    }

    @Test
    void generateTempPasswordMeetsComplexity() {
        String temp = PasswordHasher.generateTempPassword();
        assertEquals(12, temp.length());
        Validator.validatePassword(temp.toCharArray());
    }
}
