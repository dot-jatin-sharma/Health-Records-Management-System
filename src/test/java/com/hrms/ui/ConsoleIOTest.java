package com.hrms.ui;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConsoleIOTest {

    @Test
    void nonNumericInputInMenuRepromptsWithoutCrashing_T9() {
        String input = "abc\n99\n2\n";
        ByteArrayInputStream in = new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8));
        ByteArrayOutputStream outBytes = new ByteArrayOutputStream();
        PrintStream out = new PrintStream(outBytes, true, StandardCharsets.UTF_8);

        ConsoleIO io = new ConsoleIO(in, out);
        int choice = io.readChoice("Choice: ", 0, 3);

        assertEquals(2, choice);
        String output = outBytes.toString(StandardCharsets.UTF_8);
        assertTrue(output.contains("Please enter a number between 0 and 3."));
    }
}
