package com.hrms.ui;

import com.hrms.exception.AppException;
import com.hrms.model.Allergy;
import com.hrms.model.ChronicCondition;
import com.hrms.model.Diagnosis;
import com.hrms.model.DiagnosisStatus;
import com.hrms.model.DoctorNote;
import com.hrms.model.LabResult;
import com.hrms.model.Patient;
import com.hrms.model.Prescription;
import com.hrms.model.Severity;
import com.hrms.model.Vaccination;
import com.hrms.model.Visit;
import com.hrms.service.ClinicalService;
import com.hrms.util.DateUtil;
import com.hrms.util.Session;
import com.hrms.util.Validator;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.IntFunction;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Clinical workspace for a selected patient and treating doctor (Section 7.2).
 */
public class PatientWorkspaceMenu {

    private static final Logger LOG = Logger.getLogger(PatientWorkspaceMenu.class.getName());

    private final ConsoleIO io;
    private final ClinicalService clinicalService;
    private BiConsumer<Patient, Integer> summaryHandler;
    private BiConsumer<Patient, Integer> historyHandler;
    private IntFunction<Integer> treatingDoctorSelector;

    public PatientWorkspaceMenu(ConsoleIO io, ClinicalService clinicalService) {
        this.io = io;
        this.clinicalService = clinicalService;
    }

    public void setSummaryHandlers(BiConsumer<Patient, Integer> summaryHandler,
                                   BiConsumer<Patient, Integer> historyHandler,
                                   IntFunction<Integer> treatingDoctorSelector) {
        this.summaryHandler = Objects.requireNonNull(summaryHandler, "summaryHandler must not be null");
        this.historyHandler = Objects.requireNonNull(historyHandler, "historyHandler must not be null");
        this.treatingDoctorSelector = Objects.requireNonNull(
                treatingDoctorSelector, "treatingDoctorSelector must not be null");
    }

    public void open(Patient patient) {
        Objects.requireNonNull(summaryHandler, "Workspace handlers must be wired before opening.");
        Objects.requireNonNull(historyHandler, "Workspace handlers must be wired before opening.");
        Objects.requireNonNull(treatingDoctorSelector, "Workspace handlers must be wired before opening.");
        int doctorId = Session.currentDoctorId();
        Integer treatingDoctorId = treatingDoctorSelector.apply(patient.getPatientId());
        if (treatingDoctorId == null) {
            return; // user chose Back during doctor selection
        }

        while (true) {
            io.printHeader("PATIENT WORKSPACE: " + patient.getFullName() + " (" + patient.getPatientCode() + ")");
            io.println("1.  Full Patient Summary");
            io.println("2.  Add Visit");
            io.println("3.  Add Diagnosis");
            io.println("4.  Add Prescription");
            io.println("5.  Add / Update Allergy");
            io.println("6.  Add / Update Condition");
            io.println("7.  Add Lab Result");
            io.println("8.  Add Vaccination");
            io.println("9.  Add / View Notes");
            io.println("10. Full History & Edit Own Entries");
            io.println("11. Change Treating Doctor");
            io.println("0.  Back");
            int choice = io.readChoice("Choice: ", 0, 11);
            try {
                switch (choice) {
                    case 1 -> summaryHandler.accept(patient, treatingDoctorId);
                    case 2 -> addVisit(patient, doctorId);
                    case 3 -> addDiagnosis(patient, doctorId);
                    case 4 -> addPrescription(patient, doctorId);
                    case 5 -> saveAllergy(patient, doctorId);
                    case 6 -> saveCondition(patient, doctorId);
                    case 7 -> addLab(patient, doctorId);
                    case 8 -> addVaccination(patient, doctorId);
                    case 9 -> notesMenu(patient, doctorId, treatingDoctorId);
                    case 10 -> historyHandler.accept(patient, treatingDoctorId);
                    case 11 -> {
                        Integer next = treatingDoctorSelector.apply(patient.getPatientId());
                        if (next != null) {
                            treatingDoctorId = next;
                        }
                    }
                    case 0 -> { return; }
                }
            } catch (AppException e) {
                io.println("Error: " + e.getMessage());
            } catch (Exception e) {
                LOG.log(Level.SEVERE, "Unexpected error in PatientWorkspaceMenu", e);
                io.println("Operation failed, please try again");
            }
        }
    }

    private void addVisit(Patient patient, int doctorId) {
        io.printHeader("ADD VISIT");
        Visit v = new Visit();
        v.setPatientId(patient.getPatientId());
        v.setVisitDate(io.readDate("Visit Date", true, false));
        v.setChiefComplaint(io.readString("Chief Complaint", true, 255));
        v.setTemperatureC(io.readDecimal("Temperature (C)", Validator.MIN_TEMP_C, Validator.MAX_TEMP_C, false));
        v.setBpSystolic(io.readInt("BP Systolic", Validator.MIN_SYSTOLIC, Validator.MAX_SYSTOLIC, false));
        v.setBpDiastolic(io.readInt("BP Diastolic", Validator.MIN_DIASTOLIC, Validator.MAX_DIASTOLIC, false));
        v.setPulse(io.readInt("Pulse", Validator.MIN_PULSE, Validator.MAX_PULSE, false));
        v.setWeightKg(io.readDecimal("Weight (kg)", Validator.MIN_WEIGHT_KG, Validator.MAX_WEIGHT_KG, false));
        v.setHeightCm(io.readDecimal("Height (cm)", Validator.MIN_HEIGHT_CM, Validator.MAX_HEIGHT_CM, false));
        v.setObservations(io.readString("Observations (optional)", false, 2000));
        int id = clinicalService.addVisit(Session.currentUser(), doctorId, v);
        io.println("Visit recorded (ID: " + id + ").");
    }

    private void addDiagnosis(Patient patient, int doctorId) {
        Visit visit = pickOwnVisit(patient, doctorId);
        if (visit == null) {
            return;
        }
        io.printHeader("ADD DIAGNOSIS");
        Diagnosis d = new Diagnosis();
        d.setVisitId(visit.getVisitId());
        d.setDescription(io.readString("Diagnosis Description", true, 255));
        d.setIcdCode(io.readString("ICD Code (optional)", false, 10));
        io.println("Status: 1. ACTIVE | 2. RESOLVED");
        int s = io.readChoice("Choice: ", 1, 2);
        d.setStatus(DiagnosisStatus.values()[s - 1]);
        int id = clinicalService.addDiagnosis(Session.currentUser(), doctorId, patient.getPatientId(), d);
        io.println("Diagnosis recorded (ID: " + id + ").");
    }

    private void addPrescription(Patient patient, int doctorId) {
        Visit visit = pickOwnVisit(patient, doctorId);
        if (visit == null) {
            return;
        }
        io.printHeader("ADD PRESCRIPTION");
        Prescription rx = new Prescription();
        rx.setVisitId(visit.getVisitId());
        rx.setDrugName(io.readString("Drug Name", true, 100));
        rx.setDosage(io.readString("Dosage", true, 50));
        rx.setFrequency(io.readString("Frequency", true, 50));
        rx.setStartDate(io.readDate("Start Date", true, true));
        rx.setEndDate(io.readDate("End Date", false, true));
        rx.setInstructions(io.readString("Instructions (optional)", false, 255));
        int id = clinicalService.addPrescription(Session.currentUser(), doctorId, patient.getPatientId(), rx);
        io.println("Prescription recorded (ID: " + id + ").");
    }

    private void saveAllergy(Patient patient, int doctorId) {
        io.printHeader("ADD / UPDATE ALLERGY");
        Integer existingId = io.readInt("Existing Allergy ID to update (blank to add new)", 1, Integer.MAX_VALUE, false);
        Allergy a = new Allergy();
        if (existingId != null) {
            a.setAllergyId(existingId);
        }
        a.setPatientId(patient.getPatientId());
        a.setSubstance(io.readString("Substance", true, 100));
        a.setReaction(io.readString("Reaction (optional)", false, 255));
        io.println("Severity: 1. MILD | 2. MODERATE | 3. SEVERE");
        int sev = io.readChoice("Choice: ", 1, 3);
        a.setSeverity(Severity.values()[sev - 1]);
        a.setActive(existingId == null || io.confirm("Active?"));
        int id = clinicalService.saveAllergy(Session.currentUser(), doctorId, a);
        io.println("Allergy saved (ID: " + id + ").");
    }

    private void saveCondition(Patient patient, int doctorId) {
        io.printHeader("ADD / UPDATE CHRONIC CONDITION");
        Integer existingId = io.readInt("Existing Condition ID to update (blank to add new)", 1, Integer.MAX_VALUE, false);
        ChronicCondition c = new ChronicCondition();
        if (existingId != null) {
            c.setConditionId(existingId);
        }
        c.setPatientId(patient.getPatientId());
        c.setConditionName(io.readString("Condition Name", true, 100));
        c.setDiagnosedDate(io.readDate("Diagnosed Date", false, false));
        c.setRemarks(io.readString("Remarks (optional)", false, 255));
        c.setActive(existingId == null || io.confirm("Active?"));
        int id = clinicalService.saveCondition(Session.currentUser(), doctorId, c);
        io.println("Condition saved (ID: " + id + ").");
    }

    private void addLab(Patient patient, int doctorId) {
        io.printHeader("ADD LAB RESULT");
        LabResult lab = new LabResult();
        lab.setPatientId(patient.getPatientId());
        lab.setTestName(io.readString("Test Name", true, 100));
        lab.setResultValue(io.readString("Result Value", true, 50));
        lab.setUnit(io.readString("Unit (optional)", false, 20));
        lab.setRefLow(io.readDecimal("Reference Low", null, null, false));
        lab.setRefHigh(io.readDecimal("Reference High", null, null, false));
        lab.setTestDate(io.readDate("Test Date", true, false));
        int id = clinicalService.addLab(Session.currentUser(), doctorId, lab);
        io.println("Lab result recorded (ID: " + id + ").");
    }

    private void addVaccination(Patient patient, int doctorId) {
        io.printHeader("ADD VACCINATION");
        Vaccination v = new Vaccination();
        v.setPatientId(patient.getPatientId());
        v.setVaccineName(io.readString("Vaccine Name", true, 100));
        v.setDoseNumber(io.readInt("Dose Number", 1, 20, true));
        v.setDateGiven(io.readDate("Date Given", true, false));
        v.setNextDueDate(io.readDate("Next Due Date", false, true));
        int id = clinicalService.addVaccination(Session.currentUser(), doctorId, v);
        io.println("Vaccination recorded (ID: " + id + ").");
    }

    private void notesMenu(Patient patient, int doctorId, int treatingDoctorId) {
        io.printHeader("DOCTOR NOTES");
        io.println("1. View Notes of Selected Doctor");
        io.println("2. Add Note");
        io.println("0. Back");
        int choice = io.readChoice("Choice: ", 0, 2);
        if (choice == 1) {
            List<DoctorNote> notes = clinicalService.listNotesByDoctor(
                    Session.currentUser(), doctorId, patient.getPatientId(), treatingDoctorId);
            List<String[]> rows = new ArrayList<>();
            for (DoctorNote n : notes) {
                rows.add(new String[]{
                        String.valueOf(n.getNoteId()),
                        DateUtil.formatDateTime(n.getCreatedAt()),
                        n.isSharedWithPatient() ? "YES" : "NO",
                        n.getNoteText()
                });
            }
            TablePrinter.print(io, new String[]{"ID", "Created", "Shared", "Note"}, rows);
        } else if (choice == 2) {
            DoctorNote n = new DoctorNote();
            n.setPatientId(patient.getPatientId());
            if (io.confirm("Link this note to one of your visits?")) {
                Visit linkedVisit = pickOwnVisit(patient, doctorId);
                if (linkedVisit != null) {
                    n.setVisitId(linkedVisit.getVisitId());
                }
            }
            n.setNoteText(io.readString("Note Text", true, 4000));
            n.setSharedWithPatient(io.confirm("Share with patient?"));
            int id = clinicalService.addNote(Session.currentUser(), doctorId, n);
            io.println("Note recorded (ID: " + id + ").");
        }
    }

    private Visit pickOwnVisit(Patient patient, int doctorId) {
        List<Visit> visits = clinicalService.listOwnVisits(Session.currentUser(), doctorId, patient.getPatientId());
        if (visits.isEmpty()) {
            io.println("You have no visits for this patient yet. Add a visit first.");
            return null;
        }
        List<String[]> rows = new ArrayList<>();
        for (int i = 0; i < visits.size(); i++) {
            Visit v = visits.get(i);
            rows.add(new String[]{String.valueOf(i + 1), DateUtil.formatDate(v.getVisitDate()), v.getChiefComplaint()});
        }
        TablePrinter.print(io, new String[]{"#", "Date", "Chief Complaint"}, rows);
        int idx = io.readChoice("Select visit (0 to cancel): ", 0, visits.size());
        return idx == 0 ? null : visits.get(idx - 1);
    }

    public void editOwnEntry(int doctorId) {
        io.printHeader("EDIT OWN ENTRY");
        io.println("1. Visit | 2. Diagnosis | 3. Prescription | 4. Note | 0. Cancel");
        int type = io.readChoice("Choice: ", 0, 4);
        if (type == 0) {
            return;
        }
        int id = io.readInt("Entry ID", 1, Integer.MAX_VALUE, true);
        switch (type) {
            case 1 -> {
                Visit current = clinicalService.getOwnVisitForEdit(Session.currentUser(), doctorId, id);
                io.println("Current Chief Complaint: " + current.getChiefComplaint());
                io.println("Observations [current: "
                        + (current.getObservations() != null ? current.getObservations() : "-") + "]");
                String complaint = io.readString("Chief Complaint", true, 255);
                String obs = io.readString("Observations (leave blank to keep current)", false, 2000);
                clinicalService.editVisit(Session.currentUser(), doctorId, id, complaint, obs);
            }
            case 2 -> {
                String desc = io.readString("Description", true, 255);
                io.println("Status: 1. ACTIVE | 2. RESOLVED");
                int s = io.readChoice("Choice: ", 1, 2);
                clinicalService.editDiagnosis(Session.currentUser(), doctorId, id, desc, DiagnosisStatus.values()[s - 1]);
            }
            case 3 -> {
                Prescription current = clinicalService.getOwnPrescriptionForEdit(Session.currentUser(), doctorId, id);
                io.println("Current: " + current.getDrugName() + " | Dosage: " + current.getDosage()
                        + " | Frequency: " + current.getFrequency()
                        + " | End Date: " + (current.getEndDate() != null ? DateUtil.formatDate(current.getEndDate()) : "-")
                        + " | Instructions: " + (current.getInstructions() != null ? current.getInstructions() : "-"));
                String dosage = io.readString("Dosage", true, 50);
                String freq = io.readString("Frequency", true, 50);
                LocalDate end = io.readDate("End Date (leave blank to keep current)", false, true);
                String instr = io.readString("Instructions (leave blank to keep current)", false, 255);
                clinicalService.editPrescription(Session.currentUser(), doctorId, id, dosage, freq, end, instr);
            }
            case 4 -> {
                String text = io.readString("Note Text", true, 4000);
                boolean shared = io.confirm("Share with patient?");
                clinicalService.editNote(Session.currentUser(), doctorId, id, text, shared);
            }
        }
        io.println("Entry updated.");
    }
}
