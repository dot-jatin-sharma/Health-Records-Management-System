package com.hrms.service;

import com.hrms.dao.jdbc.JdbcAllergyDao;
import com.hrms.dao.jdbc.JdbcAuditDao;
import com.hrms.dao.jdbc.JdbcConditionDao;
import com.hrms.dao.jdbc.JdbcConsentDao;
import com.hrms.dao.jdbc.JdbcDiagnosisDao;
import com.hrms.dao.jdbc.JdbcDoctorDao;
import com.hrms.dao.jdbc.JdbcLabDao;
import com.hrms.dao.jdbc.JdbcNoteDao;
import com.hrms.dao.jdbc.JdbcPatientDao;
import com.hrms.dao.jdbc.JdbcPrescriptionDao;
import com.hrms.dao.jdbc.JdbcVaccinationDao;
import com.hrms.dao.jdbc.JdbcVisitDao;
import com.hrms.exception.AppException;
import com.hrms.model.AuditEntry;
import com.hrms.model.Role;
import com.hrms.model.User;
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
 * Integration test verifying transaction rollback on mid-operation failure through ClinicalService (T8).
 * Run with: mvn test -Dhrms.it=true
 */
@EnabledIfSystemProperty(named = "hrms.it", matches = "true")
class TxIntegrationTest {

    @Test
    void clinicalServiceVisitSaveRollsBackWhenAuditInsertFails_T8() throws Exception {
        Database.loadConfig();

        int[] grantPair = resolveActiveGrantPair();
        int doctorId = grantPair[0];
        int doctorUserId = grantPair[1];
        int patientId = grantPair[2];

        User doctorUser = new User();
        doctorUser.setUserId(doctorUserId);
        doctorUser.setRole(Role.DOCTOR);

        JdbcAuditDao failingAuditDao = new JdbcAuditDao() {
            @Override
            public void insert(Connection conn, AuditEntry entry) {
                throw new RuntimeException("Simulated audit failure inside Tx");
            }
        };

        JdbcDoctorDao doctorDao = new JdbcDoctorDao();
        AuditService auditService = new AuditService(failingAuditDao, new JdbcPatientDao());
        AccessPolicy policy = new AccessPolicy(new JdbcConsentDao(), doctorDao, auditService);
        ClinicalService clinicalService = new ClinicalService(
                new JdbcVisitDao(), new JdbcDiagnosisDao(), new JdbcPrescriptionDao(),
                new JdbcAllergyDao(), new JdbcConditionDao(), new JdbcLabDao(),
                new JdbcVaccinationDao(), new JdbcNoteDao(), doctorDao,
                auditService, policy, Tx::run);

        int visitsBefore = countTable("visits");
        int auditBefore = countTable("audit_log");

        Visit visit = new Visit();
        visit.setPatientId(patientId);
        visit.setVisitDate(LocalDate.now());
        visit.setChiefComplaint("Rollback test visit");

        assertThrows(AppException.class, () -> clinicalService.addVisit(doctorUser, doctorId, visit));

        assertEquals(visitsBefore, countTable("visits"));
        assertEquals(auditBefore, countTable("audit_log"));
    }

    private int[] resolveActiveGrantPair() throws Exception {
        String sql = "SELECT g.doctor_id, d.user_id, g.patient_id "
                + "FROM access_grants g JOIN doctors d ON d.doctor_id = g.doctor_id "
                + "WHERE g.revoked_at IS NULL AND (g.expires_at IS NULL OR g.expires_at > NOW()) LIMIT 1";
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) {
                throw new IllegalStateException("No active grant found in seed data for TxIntegrationTest.");
            }
            return new int[]{rs.getInt("doctor_id"), rs.getInt("user_id"), rs.getInt("patient_id")};
        }
    }

    private int countTable(String table) throws Exception {
        String sql = "SELECT COUNT(*) FROM " + table;
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }
}
