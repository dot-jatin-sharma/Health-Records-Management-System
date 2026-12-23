package com.hrms.service;

import com.hrms.dao.jdbc.JdbcDiagnosisDao;
import com.hrms.dao.jdbc.JdbcVisitDao;
import com.hrms.exception.AppException;
import com.hrms.model.Diagnosis;
import com.hrms.model.DiagnosisStatus;
import com.hrms.model.Visit;
import com.hrms.util.Database;
import com.hrms.util.Tx;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Integration test verifying transaction rollback on mid-operation failure (T8).
 * Run with: mvn test -Dhrms.it=true
 */
@EnabledIfSystemProperty(named = "hrms.it", matches = "true")
class TxIntegrationTest {

    @Test
    void visitSaveRollsBackWhenDiagnosisInsertFails_T8() throws Exception {
        Database.loadConfig();
        JdbcVisitDao visitDao = new JdbcVisitDao();
        JdbcDiagnosisDao diagnosisDao = new JdbcDiagnosisDao();

        int beforeCount = countVisits();

        Visit visit = new Visit();
        visit.setPatientId(1);
        visit.setDoctorId(1);
        visit.setVisitDate(LocalDate.now());
        visit.setChiefComplaint("Rollback test visit");

        Diagnosis badDx = new Diagnosis();
        badDx.setVisitId(-999999); // non-existent visit_id triggers FK failure
        badDx.setDescription("Should roll back");
        badDx.setStatus(DiagnosisStatus.ACTIVE);

        assertThrows(AppException.class, () -> Tx.run(conn -> {
            visitDao.insert(conn, visit);
            diagnosisDao.insert(conn, badDx);
            return null;
        }));

        assertEquals(beforeCount, countVisits());
    }

    private int countVisits() throws Exception {
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement("SELECT COUNT(*) FROM visits");
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }
}
