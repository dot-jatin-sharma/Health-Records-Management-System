package com.hrms.model;

import java.time.LocalDateTime;

public class AccessGrant {
    private int grantId;
    private int patientId;
    private int doctorId;
    private String doctorName;
    private String doctorSpecialization;
    private GrantType grantType;
    private String reason;
    private LocalDateTime grantedAt;
    private LocalDateTime expiresAt;
    private LocalDateTime revokedAt;

    public int getGrantId() { return grantId; }
    public void setGrantId(int grantId) { this.grantId = grantId; }

    public int getPatientId() { return patientId; }
    public void setPatientId(int patientId) { this.patientId = patientId; }

    public int getDoctorId() { return doctorId; }
    public void setDoctorId(int doctorId) { this.doctorId = doctorId; }

    public String getDoctorName() { return doctorName; }
    public void setDoctorName(String doctorName) { this.doctorName = doctorName; }

    public String getDoctorSpecialization() { return doctorSpecialization; }
    public void setDoctorSpecialization(String doctorSpecialization) { this.doctorSpecialization = doctorSpecialization; }

    public GrantType getGrantType() { return grantType; }
    public void setGrantType(GrantType grantType) { this.grantType = grantType; }

    public String getReason() { return reason; }
    public void setReason(String reason) { this.reason = reason; }

    public LocalDateTime getGrantedAt() { return grantedAt; }
    public void setGrantedAt(LocalDateTime grantedAt) { this.grantedAt = grantedAt; }

    public LocalDateTime getExpiresAt() { return expiresAt; }
    public void setExpiresAt(LocalDateTime expiresAt) { this.expiresAt = expiresAt; }

    public LocalDateTime getRevokedAt() { return revokedAt; }
    public void setRevokedAt(LocalDateTime revokedAt) { this.revokedAt = revokedAt; }

    public boolean isActiveAt(LocalDateTime now) {
        return revokedAt == null && (expiresAt == null || expiresAt.isAfter(now));
    }

    public String getStatusLabel(LocalDateTime now) {
        if (revokedAt != null) {
            return "REVOKED";
        }
        if (expiresAt != null && !expiresAt.isAfter(now)) {
            return "EXPIRED";
        }
        return "ACTIVE";
    }
}
