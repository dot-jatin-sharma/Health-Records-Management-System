package com.hrms.service.fake;

import com.hrms.dao.AllergyDao;
import com.hrms.dao.ConditionDao;
import com.hrms.dao.DiagnosisDao;
import com.hrms.dao.LabDao;
import com.hrms.dao.NoteDao;
import com.hrms.dao.PrescriptionDao;
import com.hrms.dao.VaccinationDao;
import com.hrms.dao.VisitDao;
import com.hrms.model.Allergy;
import com.hrms.model.ChronicCondition;
import com.hrms.model.Diagnosis;
import com.hrms.model.DiagnosisStatus;
import com.hrms.model.DoctorNote;
import com.hrms.model.LabResult;
import com.hrms.model.Prescription;
import com.hrms.model.Vaccination;
import com.hrms.model.Visit;
import java.sql.Connection;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class FakeClinicalDaos {

    public static class FakeVisitDao implements VisitDao {
        public final List<Visit> visits = new ArrayList<>();
        private int seq = 1;

        @Override public Optional<Visit> findById(int visitId) {
            return visits.stream().filter(v -> v.getVisitId() == visitId).findFirst();
        }
        @Override public int insert(Connection conn, Visit visit) {
            visit.setVisitId(seq++);
            visits.add(visit);
            return visit.getVisitId();
        }
        @Override public void update(Connection conn, int visitId, String chiefComplaint, String observations) {
            findById(visitId).ifPresent(v -> {
                v.setChiefComplaint(chiefComplaint);
                v.setObservations(observations);
            });
        }
        @Override public List<Visit> findByPatientAndDoctor(int patientId, int doctorId) {
            return visits.stream().filter(v -> v.getPatientId() == patientId && v.getDoctorId() == doctorId).toList();
        }
    }

    public static class FakeDiagnosisDao implements DiagnosisDao {
        public final List<Diagnosis> diagnoses = new ArrayList<>();
        private final FakeVisitDao visitDao;
        private int seq = 1;

        public FakeDiagnosisDao(FakeVisitDao visitDao) { this.visitDao = visitDao; }

        @Override public Optional<Diagnosis> findById(int diagnosisId) {
            return diagnoses.stream().filter(d -> d.getDiagnosisId() == diagnosisId).findFirst();
        }
        @Override public Optional<Integer> findAuthorDoctorId(int diagnosisId) {
            return findById(diagnosisId).flatMap(d -> visitDao.findById(d.getVisitId())).map(Visit::getDoctorId);
        }
        @Override public Optional<Integer> findPatientId(int diagnosisId) {
            return findById(diagnosisId).flatMap(d -> visitDao.findById(d.getVisitId())).map(Visit::getPatientId);
        }
        @Override public int insert(Connection conn, Diagnosis diagnosis) {
            diagnosis.setDiagnosisId(seq++);
            diagnoses.add(diagnosis);
            return diagnosis.getDiagnosisId();
        }
        @Override public void update(Connection conn, int diagnosisId, String description, DiagnosisStatus status) {
            findById(diagnosisId).ifPresent(d -> {
                d.setDescription(description);
                d.setStatus(status);
            });
        }
    }

    public static class FakePrescriptionDao implements PrescriptionDao {
        public final List<Prescription> prescriptions = new ArrayList<>();
        private final FakeVisitDao visitDao;
        private int seq = 1;

        public FakePrescriptionDao(FakeVisitDao visitDao) { this.visitDao = visitDao; }

        @Override public Optional<Prescription> findById(int id) {
            return prescriptions.stream().filter(p -> p.getPrescriptionId() == id).findFirst();
        }
        @Override public Optional<Integer> findAuthorDoctorId(int id) {
            return findById(id).flatMap(p -> visitDao.findById(p.getVisitId())).map(Visit::getDoctorId);
        }
        @Override public Optional<Integer> findPatientId(int id) {
            return findById(id).flatMap(p -> visitDao.findById(p.getVisitId())).map(Visit::getPatientId);
        }
        @Override public int insert(Connection conn, Prescription rx) {
            rx.setPrescriptionId(seq++);
            prescriptions.add(rx);
            return rx.getPrescriptionId();
        }
        @Override public void update(Connection conn, int id, String dosage, String frequency,
                                     LocalDate endDate, String instructions) {
            findById(id).ifPresent(p -> {
                p.setDosage(dosage);
                p.setFrequency(frequency);
                p.setEndDate(endDate);
                p.setInstructions(instructions);
            });
        }
    }

    public static class FakeAllergyDao implements AllergyDao {
        public final List<Allergy> allergies = new ArrayList<>();
        private int seq = 1;
        @Override public Optional<Allergy> findById(int id) {
            return allergies.stream().filter(a -> a.getAllergyId() == id).findFirst();
        }
        @Override public int insert(Connection conn, Allergy a) {
            a.setAllergyId(seq++);
            allergies.add(a);
            return a.getAllergyId();
        }
        @Override public void update(Connection conn, Allergy a) {
            findById(a.getAllergyId()).ifPresent(existing -> {
                existing.setSubstance(a.getSubstance());
                existing.setReaction(a.getReaction());
                existing.setSeverity(a.getSeverity());
                existing.setActive(a.isActive());
            });
        }
    }

    public static class FakeConditionDao implements ConditionDao {
        public final List<ChronicCondition> conditions = new ArrayList<>();
        private int seq = 1;
        @Override public Optional<ChronicCondition> findById(int id) {
            return conditions.stream().filter(c -> c.getConditionId() == id).findFirst();
        }
        @Override public int insert(Connection conn, ChronicCondition c) {
            c.setConditionId(seq++);
            conditions.add(c);
            return c.getConditionId();
        }
        @Override public void update(Connection conn, ChronicCondition c) {
            findById(c.getConditionId()).ifPresent(existing -> {
                existing.setConditionName(c.getConditionName());
                existing.setDiagnosedDate(c.getDiagnosedDate());
                existing.setActive(c.isActive());
                existing.setRemarks(c.getRemarks());
            });
        }
    }

    public static class FakeLabDao implements LabDao {
        private int seq = 1;
        @Override public int insert(Connection conn, LabResult l) {
            l.setLabId(seq++);
            return l.getLabId();
        }
    }

    public static class FakeVaccinationDao implements VaccinationDao {
        private int seq = 1;
        @Override public int insert(Connection conn, Vaccination v) {
            v.setVaccinationId(seq++);
            return v.getVaccinationId();
        }
    }

    public static class FakeNoteDao implements NoteDao {
        public final List<DoctorNote> notes = new ArrayList<>();
        private int seq = 1;
        @Override public Optional<DoctorNote> findById(int id) {
            return notes.stream().filter(n -> n.getNoteId() == id).findFirst();
        }
        @Override public int insert(Connection conn, DoctorNote n) {
            n.setNoteId(seq++);
            notes.add(n);
            return n.getNoteId();
        }
        @Override public void update(Connection conn, int id, String text, boolean shared) {
            findById(id).ifPresent(n -> { n.setNoteText(text); n.setSharedWithPatient(shared); });
        }
        @Override public List<DoctorNote> findByPatientAndDoctor(int patientId, int doctorId) {
            return notes.stream().filter(n -> n.getPatientId() == patientId && n.getDoctorId() == doctorId).toList();
        }
        @Override public List<DoctorNote> findSharedByPatient(int patientId) {
            return notes.stream().filter(n -> n.getPatientId() == patientId && n.isSharedWithPatient()).toList();
        }
    }
}
