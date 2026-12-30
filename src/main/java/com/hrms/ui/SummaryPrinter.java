package com.hrms.ui;

import com.hrms.model.Allergy;
import com.hrms.model.ChronicCondition;
import com.hrms.model.DoctorNote;
import com.hrms.model.LabResult;
import com.hrms.model.Patient;
import com.hrms.model.PatientSummary;
import com.hrms.model.Prescription;
import com.hrms.model.Vaccination;
import com.hrms.model.Visit;
import com.hrms.util.DateUtil;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Formats patient summaries according to Section 7.3 (BR-11, no clinical analysis).
 */
public final class SummaryPrinter {

    private SummaryPrinter() {}

    public static void printFullSummary(ConsoleIO io, PatientSummary summary, boolean includeSharedNotes) {
        Patient p = summary.getPatient();
        io.println("");
        io.println("=========== PATIENT HISTORY ===========");
        io.println("Patient: " + p.getFullName()
                + "   Age: " + DateUtil.calculateAge(p.getDateOfBirth())
                + "   Gender: " + p.getGender()
                + "   Blood Group: " + p.getBloodGroup());
        if (summary.getTreatingDoctor() != null) {
            io.println("FULL SUMMARY: records by " + summary.getTreatingDoctor().getFullName());
        } else {
            io.println("FULL SUMMARY: all treating doctors combined");
        }

        printAllergiesAndConditions(io, summary);
        printCurrentMedications(io, summary.getCurrentMedications());
        printRecentVisits(io, summary.getRecentVisits());
        printRecentLabs(io, summary.getRecentLabs());
        printVaccinations(io, summary.getVaccinations());
        if (includeSharedNotes) {
            printSharedNotes(io, summary.getSharedNotes());
        }
        io.println("=======================================");
    }

    public static void printAllergiesAndConditions(ConsoleIO io, PatientSummary summary) {
        io.println("--- ALLERGIES AND CONDITIONS ---");
        if (summary.getAllergies().isEmpty()) {
            io.println("Allergies: None recorded");
        } else {
            String text = summary.getAllergies().stream()
                    .map(a -> a.getSubstance() + " (" + a.getSeverity() + ")")
                    .collect(Collectors.joining(", "));
            io.println("Allergies: " + text);
        }
        if (summary.getConditions().isEmpty()) {
            io.println("Conditions: None recorded");
        } else {
            String text = summary.getConditions().stream()
                    .map(SummaryPrinter::formatCondition)
                    .collect(Collectors.joining(", "));
            io.println("Conditions: " + text);
        }
    }

    public static void printCurrentMedications(ConsoleIO io, List<Prescription> meds) {
        io.println("--- CURRENT MEDICATIONS ---");
        if (meds.isEmpty()) {
            io.println("(None)");
            return;
        }
        for (Prescription rx : meds) {
            String until = rx.getEndDate() != null ? ", until " + DateUtil.formatDate(rx.getEndDate()) : "";
            io.println(rx.getDrugName() + " " + rx.getDosage() + ", " + rx.getFrequency() + until);
        }
    }

    public static void printRecentVisits(ConsoleIO io, List<Visit> visits) {
        if (visits.isEmpty()) {
            io.println("--- RECENT VISITS ---");
            io.println("(None)");
            return;
        }
        io.println(visits.size() == 1 ? "--- LAST 1 VISIT ---" : "--- LAST " + visits.size() + " VISITS ---");
        for (Visit v : visits) {
            String dx = v.getDiagnosesSummary() != null && !v.getDiagnosesSummary().isBlank()
                    ? v.getDiagnosesSummary()
                    : "-";
            io.println(DateUtil.formatDate(v.getVisitDate())
                    + " | " + v.getChiefComplaint()
                    + " | Dx: " + dx);
        }
    }

    public static void printRecentLabs(ConsoleIO io, List<LabResult> labs) {
        io.println("--- RECENT LAB RESULTS ---");
        if (labs.isEmpty()) {
            io.println("(None)");
            return;
        }
        for (LabResult l : labs) {
            String unit = l.getUnit() != null ? " " + l.getUnit() : "";
            io.println(DateUtil.formatDate(l.getTestDate())
                    + " | " + l.getTestName()
                    + " | " + l.getResultValue() + unit);
        }
    }

    public static void printVaccinations(ConsoleIO io, List<Vaccination> vaccs) {
        io.println("--- VACCINATIONS ---");
        if (vaccs.isEmpty()) {
            io.println("(None)");
            return;
        }
        for (Vaccination v : vaccs) {
            io.println(v.getVaccineName() + " (" + DateUtil.formatDate(v.getDateGiven()) + ")");
        }
    }

    public static void printSharedNotes(ConsoleIO io, List<DoctorNote> notes) {
        io.println("--- SHARED DOCTOR NOTES ---");
        if (notes.isEmpty()) {
            io.println("(None)");
            return;
        }
        for (DoctorNote n : notes) {
            io.println(DateUtil.formatDateTime(n.getCreatedAt()) + " | " + n.getNoteText());
        }
    }

    private static String formatCondition(ChronicCondition c) {
        if (c.getDiagnosedDate() == null) {
            return c.getConditionName();
        }
        return c.getConditionName() + " (" + c.getDiagnosedDate().getYear() + ")";
    }
}
