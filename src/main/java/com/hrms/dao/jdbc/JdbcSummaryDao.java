package com.hrms.dao.jdbc;

import com.hrms.dao.SummaryDao;
import com.hrms.model.Allergy;
import com.hrms.model.ChronicCondition;
import com.hrms.model.DoctorNote;
import com.hrms.model.DoctorSummary;
import com.hrms.model.HistoryRow;
import com.hrms.model.LabResult;
import com.hrms.model.Page;
import com.hrms.model.Prescription;
import com.hrms.model.RecordType;
import com.hrms.model.Vaccination;
import com.hrms.model.Visit;
import java.time.LocalDate;
import java.util.List;

/**
 * Facade delegating summary queries to focused treating-doctor, current-summary, and history DAOs.
 */
public class JdbcSummaryDao implements SummaryDao {

    private final JdbcTreatingDoctorSummaryDao treatingDoctorDao = new JdbcTreatingDoctorSummaryDao();
    private final JdbcCurrentSummaryDao currentSummaryDao = new JdbcCurrentSummaryDao();
    private final JdbcHistorySummaryDao historyDao = new JdbcHistorySummaryDao();

    @Override
    public List<DoctorSummary> findTreatingDoctors(int patientId) {
        return treatingDoctorDao.findTreatingDoctors(patientId);
    }

    @Override
    public List<Allergy> findActiveAllergies(int patientId, Integer doctorId) {
        return currentSummaryDao.findActiveAllergies(patientId, doctorId);
    }

    @Override
    public List<ChronicCondition> findActiveConditions(int patientId, Integer doctorId) {
        return currentSummaryDao.findActiveConditions(patientId, doctorId);
    }

    @Override
    public List<Prescription> findCurrentMedications(int patientId, Integer doctorId) {
        return currentSummaryDao.findCurrentMedications(patientId, doctorId);
    }

    @Override
    public List<Visit> findRecentVisits(int patientId, Integer doctorId, int limit) {
        return currentSummaryDao.findRecentVisits(patientId, doctorId, limit);
    }

    @Override
    public List<LabResult> findRecentLabs(int patientId, Integer doctorId, int limit) {
        return currentSummaryDao.findRecentLabs(patientId, doctorId, limit);
    }

    @Override
    public List<Vaccination> findVaccinations(int patientId, Integer doctorId) {
        return currentSummaryDao.findVaccinations(patientId, doctorId);
    }

    @Override
    public List<DoctorNote> findSharedNotes(int patientId) {
        return currentSummaryDao.findSharedNotes(patientId);
    }

    @Override
    public Page<HistoryRow> findHistory(int patientId, Integer doctorId, RecordType type,
                                        LocalDate from, LocalDate to, int page, int pageSize) {
        return historyDao.findHistory(patientId, doctorId, type, from, to, page, pageSize);
    }
}
