package com.hrms.dao;

import com.hrms.model.AuditCounts;
import com.hrms.model.AuditEntry;
import java.sql.Connection;
import java.time.LocalDate;
import java.util.List;

/**
 * Append-only audit log DAO (Section 3.1, 6.3). No update or delete methods exist.
 */
public interface AuditDao {
    void insert(AuditEntry entry);
    void insert(Connection conn, AuditEntry entry);
    List<AuditEntry> filter(Integer userId, String action, LocalDate from, LocalDate to, int page, int pageSize);
    List<AuditEntry> accessLogForPatient(int patientId, int page, int pageSize);
    AuditCounts counts();
}
