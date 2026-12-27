package com.hrms.model;

public class Diagnosis {
    private int diagnosisId;
    private int visitId;
    private String description;
    private String icdCode;
    private DiagnosisStatus status = DiagnosisStatus.ACTIVE;

    public int getDiagnosisId() { return diagnosisId; }
    public void setDiagnosisId(int diagnosisId) { this.diagnosisId = diagnosisId; }

    public int getVisitId() { return visitId; }
    public void setVisitId(int visitId) { this.visitId = visitId; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getIcdCode() { return icdCode; }
    public void setIcdCode(String icdCode) { this.icdCode = icdCode; }

    public DiagnosisStatus getStatus() { return status; }
    public void setStatus(DiagnosisStatus status) { this.status = status; }
}
