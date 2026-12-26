package com.hrms.service.fake;

import com.hrms.dao.ConsentDao;
import com.hrms.model.AccessGrant;
import com.hrms.model.Patient;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class FakeConsentDao implements ConsentDao {

    public final List<AccessGrant> grants = new ArrayList<>();
    private int seq = 1;

    @Override
    public int countActive(int doctorId, int patientId) {
        LocalDateTime now = LocalDateTime.now();
        return (int) grants.stream()
                .filter(g -> g.getDoctorId() == doctorId && g.getPatientId() == patientId)
                .filter(g -> g.isActiveAt(now))
                .count();
    }

    @Override
    public Optional<AccessGrant> findById(int grantId) {
        return grants.stream().filter(g -> g.getGrantId() == grantId).findFirst();
    }

    @Override
    public int insert(AccessGrant grant) {
        grant.setGrantId(seq++);
        grant.setGrantedAt(LocalDateTime.now());
        grants.add(grant);
        return grant.getGrantId();
    }

    @Override
    public int insert(Connection conn, AccessGrant grant) {
        return insert(grant);
    }

    @Override
    public void revoke(int grantId, LocalDateTime revokedAt) {
        findById(grantId).ifPresent(g -> g.setRevokedAt(revokedAt));
    }

    @Override
    public void revoke(Connection conn, int grantId, LocalDateTime revokedAt) {
        revoke(grantId, revokedAt);
    }

    @Override
    public List<AccessGrant> findByPatient(int patientId) {
        return grants.stream().filter(g -> g.getPatientId() == patientId).toList();
    }

    @Override
    public List<Patient> findActivePatientsForDoctor(int doctorId) {
        return List.of();
    }
}
