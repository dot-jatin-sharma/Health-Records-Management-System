package com.hrms.service;

import com.hrms.dao.AllergyDao;
import com.hrms.dao.ConditionDao;
import com.hrms.dao.DiagnosisDao;
import com.hrms.dao.DoctorDao;
import com.hrms.dao.LabDao;
import com.hrms.dao.NoteDao;
import com.hrms.dao.PrescriptionDao;
import com.hrms.dao.VaccinationDao;
import com.hrms.dao.VisitDao;
import com.hrms.exception.AccessDeniedException;
import com.hrms.exception.NotFoundException;
import com.hrms.exception.ValidationException;
import com.hrms.model.Allergy;
import com.hrms.model.AuditAction;
import com.hrms.model.ChronicCondition;
import com.hrms.model.Diagnosis;
import com.hrms.model.DiagnosisStatus;
import com.hrms.model.Doctor;
import com.hrms.model.DoctorNote;
import com.hrms.model.LabResult;
import com.hrms.model.Prescription;
import com.hrms.model.Role;
import com.hrms.model.User;
import com.hrms.model.Vaccination;
import com.hrms.model.Visit;
import com.hrms.util.TxRunner;
import com.hrms.util.Validator;
import java.time.LocalDate;
import java.util.List;

/**
 * Clinical record creation and own-entry editing for doctors (M5, M6).
 * Stores and retrieves data only; performs zero clinical analysis (Section 0 rule 4).
 */
public class ClinicalService {

    private final VisitDao visitDao;
    private final DiagnosisDao diagnosisDao;
    private final PrescriptionDao prescriptionDao;
    private final AllergyDao allergyDao;
    private final ConditionDao conditionDao;
    private final LabDao labDao;
    private final VaccinationDao vaccinationDao;
    private final NoteDao noteDao;
    private final DoctorDao doctorDao;
    private final AuditService auditService;
    private final AccessPolicy accessPolicy;
    private final TxRunner txRunner;

    public ClinicalService(VisitDao visitDao, DiagnosisDao diagnosisDao, PrescriptionDao prescriptionDao,
                           AllergyDao allergyDao, ConditionDao conditionDao, LabDao labDao,
                           VaccinationDao vaccinationDao, NoteDao noteDao, DoctorDao doctorDao,
                           AuditService auditService, AccessPolicy accessPolicy, TxRunner txRunner) {
        this.visitDao = visitDao;
        this.diagnosisDao = diagnosisDao;
        this.prescriptionDao = prescriptionDao;
        this.allergyDao = allergyDao;
        this.conditionDao = conditionDao;
        this.labDao = labDao;
        this.vaccinationDao = vaccinationDao;
        this.noteDao = noteDao;
        this.doctorDao = doctorDao;
        this.auditService = auditService;
        this.accessPolicy = accessPolicy;
        this.txRunner = txRunner;
    }

    /**
     * Records a new patient visit authored by the logged-in doctor (FR-5.1, BR-10).
     */
    public int addVisit(User actingUser, int doctorId, Visit visit) {
        requireOwnDoctor(actingUser, doctorId);
        accessPolicy.requireDoctorAccess(doctorId, visit.getPatientId());

        Validator.validateNotFutureDate(visit.getVisitDate(), "Visit date");
        visit.setChiefComplaint(Validator.validateRequiredText(visit.getChiefComplaint(), "Chief complaint", 255));
        visit.setObservations(Validator.validateOptionalText(visit.getObservations(), "Observations", 2000));
        Validator.validateVitals(visit.getTemperatureC(), visit.getBpSystolic(), visit.getBpDiastolic(),
                visit.getPulse(), visit.getWeightKg(), visit.getHeightCm());
        visit.setDoctorId(doctorId);

        return txRunner.run(conn -> {
            int id = visitDao.insert(conn, visit);
            auditService.recordInTx(conn, actingUser.getUserId(), visit.getPatientId(),
                    AuditAction.CREATE_VISIT, "visit", id, "id=" + id);
            return id;
        });
    }

    /**
     * Adds a diagnosis to a visit authored by this doctor for this patient (FR-5.2, BR-09, A9).
     */
    public int addDiagnosis(User actingUser, int doctorId, int patientId, Diagnosis diagnosis) {
        requireOwnDoctor(actingUser, doctorId);
        accessPolicy.requireDoctorAccess(doctorId, patientId);

        Visit visit = requireOwnVisit(doctorId, patientId, diagnosis.getVisitId());
        diagnosis.setDescription(Validator.validateRequiredText(diagnosis.getDescription(), "Description", 255));
        diagnosis.setIcdCode(Validator.validateOptionalText(diagnosis.getIcdCode(), "ICD code", 10));
        if (diagnosis.getStatus() == null) {
            diagnosis.setStatus(DiagnosisStatus.ACTIVE);
        }

        return txRunner.run(conn -> {
            int id = diagnosisDao.insert(conn, diagnosis);
            auditService.recordInTx(conn, actingUser.getUserId(), visit.getPatientId(),
                    AuditAction.CREATE_DIAGNOSIS, "diagnosis", id, "id=" + id);
            return id;
        });
    }

    /**
     * Adds a prescription to a visit authored by this doctor (FR-5.2, BR-09, BR-10).
     */
    public int addPrescription(User actingUser, int doctorId, int patientId, Prescription rx) {
        requireOwnDoctor(actingUser, doctorId);
        accessPolicy.requireDoctorAccess(doctorId, patientId);

        Visit visit = requireOwnVisit(doctorId, patientId, rx.getVisitId());
        rx.setDrugName(Validator.validateRequiredText(rx.getDrugName(), "Drug name", 100));
        rx.setDosage(Validator.validateRequiredText(rx.getDosage(), "Dosage", 50));
        rx.setFrequency(Validator.validateRequiredText(rx.getFrequency(), "Frequency", 50));
        Validator.validatePrescriptionDates(rx.getStartDate(), rx.getEndDate());
        rx.setInstructions(Validator.validateOptionalText(rx.getInstructions(), "Instructions", 255));

        return txRunner.run(conn -> {
            int id = prescriptionDao.insert(conn, rx);
            auditService.recordInTx(conn, actingUser.getUserId(), visit.getPatientId(),
                    AuditAction.CREATE_PRESCRIPTION, "prescription", id, "id=" + id);
            return id;
        });
    }

    /**
     * Inserts or updates an allergy; updates allowed only for own entries (FR-5.3, BR-08).
     */
    public int saveAllergy(User actingUser, int doctorId, Allergy allergy) {
        requireOwnDoctor(actingUser, doctorId);
        accessPolicy.requireDoctorAccess(doctorId, allergy.getPatientId());

        allergy.setSubstance(Validator.validateRequiredText(allergy.getSubstance(), "Substance", 100));
        allergy.setReaction(Validator.validateOptionalText(allergy.getReaction(), "Reaction", 255));
        if (allergy.getSeverity() == null) {
            throw new ValidationException("Severity is required.");
        }

        if (allergy.getAllergyId() > 0) {
            Allergy existing = allergyDao.findById(allergy.getAllergyId())
                    .orElseThrow(() -> new NotFoundException("Allergy not found."));
            if (existing.getPatientId() != allergy.getPatientId()) {
                throw new AccessDeniedException("Allergy does not belong to the selected patient.");
            }
            accessPolicy.requireOwnEntry(doctorId, existing.getRecordedBy());
            return txRunner.run(conn -> {
                allergyDao.update(conn, allergy);
                auditService.recordInTx(conn, actingUser.getUserId(), existing.getPatientId(),
                        AuditAction.SAVE_ALLERGY, "allergy", allergy.getAllergyId(),
                        "updated id=" + allergy.getAllergyId());
                return allergy.getAllergyId();
            });
        }

        allergy.setRecordedBy(doctorId);
        return txRunner.run(conn -> {
            int id = allergyDao.insert(conn, allergy);
            auditService.recordInTx(conn, actingUser.getUserId(), allergy.getPatientId(),
                    AuditAction.SAVE_ALLERGY, "allergy", id, "id=" + id);
            return id;
        });
    }

    /**
     * Inserts or updates a chronic condition; updates allowed only for own entries (FR-5.3, BR-08).
     */
    public int saveCondition(User actingUser, int doctorId, ChronicCondition condition) {
        requireOwnDoctor(actingUser, doctorId);
        accessPolicy.requireDoctorAccess(doctorId, condition.getPatientId());

        condition.setConditionName(Validator.validateRequiredText(condition.getConditionName(), "Condition name", 100));
        if (condition.getDiagnosedDate() != null) {
            Validator.validateNotFutureDate(condition.getDiagnosedDate(), "Diagnosed date");
        }
        condition.setRemarks(Validator.validateOptionalText(condition.getRemarks(), "Remarks", 255));

        if (condition.getConditionId() > 0) {
            ChronicCondition existing = conditionDao.findById(condition.getConditionId())
                    .orElseThrow(() -> new NotFoundException("Condition not found."));
            if (existing.getPatientId() != condition.getPatientId()) {
                throw new AccessDeniedException("Condition does not belong to the selected patient.");
            }
            accessPolicy.requireOwnEntry(doctorId, existing.getRecordedBy());
            return txRunner.run(conn -> {
                conditionDao.update(conn, condition);
                auditService.recordInTx(conn, actingUser.getUserId(), existing.getPatientId(),
                        AuditAction.SAVE_CONDITION, "condition", condition.getConditionId(),
                        "updated id=" + condition.getConditionId());
                return condition.getConditionId();
            });
        }

        condition.setRecordedBy(doctorId);
        return txRunner.run(conn -> {
            int id = conditionDao.insert(conn, condition);
            auditService.recordInTx(conn, actingUser.getUserId(), condition.getPatientId(),
                    AuditAction.SAVE_CONDITION, "condition", id, "id=" + id);
            return id;
        });
    }

    /**
     * Records a lab result as entered without any abnormal flag (FR-6.1, Section 0 rule 4).
     */
    public int addLab(User actingUser, int doctorId, LabResult lab) {
        requireOwnDoctor(actingUser, doctorId);
        accessPolicy.requireDoctorAccess(doctorId, lab.getPatientId());

        lab.setTestName(Validator.validateRequiredText(lab.getTestName(), "Test name", 100));
        lab.setResultValue(Validator.validateRequiredText(lab.getResultValue(), "Result value", 50));
        lab.setUnit(Validator.validateOptionalText(lab.getUnit(), "Unit", 20));
        if (lab.getRefLow() != null && lab.getRefHigh() != null
                && lab.getRefLow().compareTo(lab.getRefHigh()) > 0) {
            throw new ValidationException("Reference low cannot exceed reference high.");
        }
        Validator.validateNotFutureDate(lab.getTestDate(), "Test date");
        lab.setOrderedBy(doctorId);

        return txRunner.run(conn -> {
            int id = labDao.insert(conn, lab);
            auditService.recordInTx(conn, actingUser.getUserId(), lab.getPatientId(),
                    AuditAction.CREATE_LAB, "lab", id, "id=" + id);
            return id;
        });
    }

    /**
     * Records a vaccination entry (FR-6.2, BR-10).
     */
    public int addVaccination(User actingUser, int doctorId, Vaccination vacc) {
        requireOwnDoctor(actingUser, doctorId);
        accessPolicy.requireDoctorAccess(doctorId, vacc.getPatientId());

        vacc.setVaccineName(Validator.validateRequiredText(vacc.getVaccineName(), "Vaccine name", 100));
        if (vacc.getDoseNumber() < 1) {
            throw new ValidationException("Dose number must be at least 1.");
        }
        Validator.validateNotFutureDate(vacc.getDateGiven(), "Date given");
        if (vacc.getNextDueDate() != null && vacc.getNextDueDate().isBefore(vacc.getDateGiven())) {
            throw new ValidationException("Next due date cannot be before date given.");
        }
        vacc.setAdministeredBy(doctorId);

        return txRunner.run(conn -> {
            int id = vaccinationDao.insert(conn, vacc);
            auditService.recordInTx(conn, actingUser.getUserId(), vacc.getPatientId(),
                    AuditAction.CREATE_VACCINATION, "vaccination", id, "id=" + id);
            return id;
        });
    }

    /**
     * Records a doctor note, private by default (FR-5.4, BR-13).
     */
    public int addNote(User actingUser, int doctorId, DoctorNote note) {
        requireOwnDoctor(actingUser, doctorId);
        accessPolicy.requireDoctorAccess(doctorId, note.getPatientId());

        note.setNoteText(Validator.validateRequiredText(note.getNoteText(), "Note text", 4000));
        if (note.getVisitId() != null) {
            requireOwnVisit(doctorId, note.getPatientId(), note.getVisitId());
        }
        note.setDoctorId(doctorId);

        return txRunner.run(conn -> {
            int id = noteDao.insert(conn, note);
            auditService.recordInTx(conn, actingUser.getUserId(), note.getPatientId(),
                    AuditAction.CREATE_NOTE, "note", id, "id=" + id);
            return id;
        });
    }

    /**
     * Lists visits authored by the logged-in doctor for a patient (Workspace options 3, 4).
     */
    public List<Visit> listOwnVisits(User actingUser, int doctorId, int patientId) {
        requireOwnDoctor(actingUser, doctorId);
        accessPolicy.requireDoctorAccess(doctorId, patientId);
        return visitDao.findByPatientAndDoctor(patientId, doctorId);
    }

    /**
     * Lists notes of the selected treating doctor; private notes are visible only to their author
     * (Workspace option 9, BR-13).
     */
    public List<DoctorNote> listNotesByDoctor(User actingUser, int doctorId, int patientId, int treatingDoctorId) {
        requireOwnDoctor(actingUser, doctorId);
        accessPolicy.requireDoctorAccess(doctorId, patientId);
        auditService.record(actingUser.getUserId(), patientId, AuditAction.VIEW_NOTES,
                "doctor", treatingDoctorId, "treatingDoctorId=" + treatingDoctorId);
        List<DoctorNote> notes = noteDao.findByPatientAndDoctor(patientId, treatingDoctorId);
        if (doctorId != treatingDoctorId) {
            return notes.stream().filter(DoctorNote::isSharedWithPatient).toList();
        }
        return notes;
    }

    /**
     * Loads an own visit for editing in the UI (FR-5.5, BR-08).
     */
    public Visit getOwnVisitForEdit(User actingUser, int doctorId, int visitId) {
        requireOwnDoctor(actingUser, doctorId);
        Visit existing = visitDao.findById(visitId).orElseThrow(() -> new NotFoundException("Visit not found."));
        accessPolicy.requireDoctorAccess(doctorId, existing.getPatientId());
        accessPolicy.requireOwnEntry(doctorId, existing.getDoctorId());
        return existing;
    }

    /**
     * Loads an own prescription for editing in the UI (FR-5.5, BR-08).
     */
    public Prescription getOwnPrescriptionForEdit(User actingUser, int doctorId, int prescriptionId) {
        requireOwnDoctor(actingUser, doctorId);
        Prescription existing = prescriptionDao.findById(prescriptionId)
                .orElseThrow(() -> new NotFoundException("Prescription not found."));
        int authorId = prescriptionDao.findAuthorDoctorId(prescriptionId)
                .orElseThrow(() -> new NotFoundException("Prescription not found."));
        int patientId = prescriptionDao.findPatientId(prescriptionId)
                .orElseThrow(() -> new NotFoundException("Prescription not found."));
        accessPolicy.requireDoctorAccess(doctorId, patientId);
        accessPolicy.requireOwnEntry(doctorId, authorId);
        return existing;
    }

    /**
     * Edits an existing visit authored by this doctor, preserving existing observations if blank (FR-5.5, BR-08, T7).
     */
    public void editVisit(User actingUser, int doctorId, int visitId, String complaint, String observations) {
        requireOwnDoctor(actingUser, doctorId);
        Visit existing = visitDao.findById(visitId).orElseThrow(() -> new NotFoundException("Visit not found."));
        accessPolicy.requireDoctorAccess(doctorId, existing.getPatientId());
        accessPolicy.requireOwnEntry(doctorId, existing.getDoctorId());

        String cleanComplaint = Validator.validateRequiredText(complaint, "Chief complaint", 255);
        String validatedObs = Validator.validateOptionalText(observations, "Observations", 2000);
        String effectiveObs = validatedObs != null ? validatedObs : existing.getObservations();
        txRunner.run(conn -> {
            visitDao.update(conn, visitId, cleanComplaint, effectiveObs);
            auditService.recordInTx(conn, actingUser.getUserId(), existing.getPatientId(),
                    AuditAction.UPDATE_ENTRY, "VISIT", visitId, "VISIT#" + visitId + ":chief_complaint,observations");
            return null;
        });
    }

    /**
     * Edits an existing diagnosis authored by this doctor (FR-5.5, BR-08, T7).
     */
    public void editDiagnosis(User actingUser, int doctorId, int diagnosisId,
                              String description, DiagnosisStatus status) {
        requireOwnDoctor(actingUser, doctorId);
        int authorId = diagnosisDao.findAuthorDoctorId(diagnosisId)
                .orElseThrow(() -> new NotFoundException("Diagnosis not found."));
        int patientId = diagnosisDao.findPatientId(diagnosisId)
                .orElseThrow(() -> new NotFoundException("Diagnosis not found."));
        accessPolicy.requireDoctorAccess(doctorId, patientId);
        accessPolicy.requireOwnEntry(doctorId, authorId);

        String cleanDesc = Validator.validateRequiredText(description, "Description", 255);
        DiagnosisStatus newStatus = status == null ? DiagnosisStatus.ACTIVE : status;
        txRunner.run(conn -> {
            diagnosisDao.update(conn, diagnosisId, cleanDesc, newStatus);
            auditService.recordInTx(conn, actingUser.getUserId(), patientId,
                    AuditAction.UPDATE_ENTRY, "DIAGNOSIS", diagnosisId,
                    "DIAGNOSIS#" + diagnosisId + ":description,status");
            return null;
        });
    }

    /**
     * Edits an existing prescription authored by this doctor (FR-5.5, BR-08, T7).
     */
    public void editPrescription(User actingUser, int doctorId, int prescriptionId,
                                 String dosage, String frequency, LocalDate endDate, String instructions) {
        requireOwnDoctor(actingUser, doctorId);
        Prescription existing = prescriptionDao.findById(prescriptionId)
                .orElseThrow(() -> new NotFoundException("Prescription not found."));
        int authorId = prescriptionDao.findAuthorDoctorId(prescriptionId)
                .orElseThrow(() -> new NotFoundException("Prescription not found."));
        int patientId = prescriptionDao.findPatientId(prescriptionId)
                .orElseThrow(() -> new NotFoundException("Prescription not found."));
        accessPolicy.requireDoctorAccess(doctorId, patientId);
        accessPolicy.requireOwnEntry(doctorId, authorId);

        String cleanDosage = Validator.validateRequiredText(dosage, "Dosage", 50);
        String cleanFreq = Validator.validateRequiredText(frequency, "Frequency", 50);
        LocalDate effectiveEndDate = endDate != null ? endDate : existing.getEndDate();
        Validator.validatePrescriptionDates(existing.getStartDate(), effectiveEndDate);
        String validatedInstr = Validator.validateOptionalText(instructions, "Instructions", 255);
        String effectiveInstr = validatedInstr != null ? validatedInstr : existing.getInstructions();

        txRunner.run(conn -> {
            prescriptionDao.update(conn, prescriptionId, cleanDosage, cleanFreq, effectiveEndDate, effectiveInstr);
            auditService.recordInTx(conn, actingUser.getUserId(), patientId,
                    AuditAction.UPDATE_ENTRY, "PRESCRIPTION", prescriptionId,
                    "PRESCRIPTION#" + prescriptionId + ":dosage,frequency,end_date,instructions");
            return null;
        });
    }

    /**
     * Edits an existing doctor note authored by this doctor (FR-5.5, BR-08, BR-13, T7).
     */
    public void editNote(User actingUser, int doctorId, int noteId, String noteText, boolean shared) {
        requireOwnDoctor(actingUser, doctorId);
        DoctorNote existing = noteDao.findById(noteId).orElseThrow(() -> new NotFoundException("Note not found."));
        accessPolicy.requireDoctorAccess(doctorId, existing.getPatientId());
        accessPolicy.requireOwnEntry(doctorId, existing.getDoctorId());

        String cleanText = Validator.validateRequiredText(noteText, "Note text", 4000);
        txRunner.run(conn -> {
            noteDao.update(conn, noteId, cleanText, shared);
            auditService.recordInTx(conn, actingUser.getUserId(), existing.getPatientId(),
                    AuditAction.UPDATE_ENTRY, "NOTE", noteId,
                    "NOTE#" + noteId + ":note_text,shared_with_patient");
            return null;
        });
    }

    private void requireOwnDoctor(User actingUser, int doctorId) {
        accessPolicy.requireRole(actingUser, Role.DOCTOR);
        Doctor ownDoctor = doctorDao.findByUserId(actingUser.getUserId())
                .orElseThrow(() -> new AccessDeniedException("Doctor profile not found."));
        if (ownDoctor.getDoctorId() != doctorId) {
            throw new AccessDeniedException("Doctor ID does not match the logged-in user.");
        }
    }

    private Visit requireOwnVisit(int doctorId, int patientId, int visitId) {
        Visit visit = visitDao.findById(visitId)
                .orElseThrow(() -> new NotFoundException("Visit not found."));
        if (visit.getPatientId() != patientId) {
            throw new AccessDeniedException("Visit does not belong to the selected patient.");
        }
        accessPolicy.requireOwnEntry(doctorId, visit.getDoctorId());
        return visit;
    }
}
