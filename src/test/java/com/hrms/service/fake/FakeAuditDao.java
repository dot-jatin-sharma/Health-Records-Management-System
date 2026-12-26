package com.hrms.service.fake;

import com.hrms.dao.AuditDao;
import com.hrms.model.AuditCounts;
import com.hrms.model.AuditEntry;
import com.hrms.model.Page;
import java.sql.Connection;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class FakeAuditDao implements AuditDao {

    public final List<AuditEntry> entries = new ArrayList<>();
    private long seq = 1;

    @Override
    public void insert(AuditEntry entry) {
        entry.setLogId(seq++);
        entry.setCreatedAt(LocalDateTime.now());
        entries.add(entry);
    }

    @Override
    public void insert(Connection conn, AuditEntry entry) {
        insert(entry);
    }

    @Override
    public Page<AuditEntry> filter(Integer userId, String action, LocalDate from, LocalDate to,
                                   int page, int pageSize) {
        List<AuditEntry> filtered = entries.stream()
                .filter(e -> userId == null || userId.equals(e.getUserId()))
                .filter(e -> action == null || action.isBlank() || action.equals(e.getAction()))
                .toList();
        return paginate(filtered, page, pageSize);
    }

    @Override
    public Page<AuditEntry> accessLogForPatient(int patientId, int page, int pageSize) {
        List<AuditEntry> filtered = entries.stream()
                .filter(e -> Integer.valueOf(patientId).equals(e.getPatientId()))
                .toList();
        return paginate(filtered, page, pageSize);
    }

    @Override
    public AuditCounts counts() {
        return new AuditCounts();
    }

    private Page<AuditEntry> paginate(List<AuditEntry> all, int page, int pageSize) {
        int from = Math.max(0, (page - 1) * pageSize);
        if (from >= all.size()) {
            return new Page<>(List.of(), false);
        }
        int to = Math.min(all.size(), from + pageSize);
        return new Page<>(all.subList(from, to), all.size() > to);
    }
}
