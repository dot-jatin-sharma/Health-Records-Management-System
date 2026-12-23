package com.hrms.model;

import java.time.LocalDateTime;

public class DoctorNote {
    private int noteId;
    private int patientId;
    private int doctorId;
    private Integer visitId;
    private String noteText;
    private boolean sharedWithPatient;
    private LocalDateTime createdAt;

    public int getNoteId() { return noteId; }
    public void setNoteId(int noteId) { this.noteId = noteId; }

    public int getPatientId() { return patientId; }
    public void setPatientId(int patientId) { this.patientId = patientId; }

    public int getDoctorId() { return doctorId; }
    public void setDoctorId(int doctorId) { this.doctorId = doctorId; }

    public Integer getVisitId() { return visitId; }
    public void setVisitId(Integer visitId) { this.visitId = visitId; }

    public String getNoteText() { return noteText; }
    public void setNoteText(String noteText) { this.noteText = noteText; }

    public boolean isSharedWithPatient() { return sharedWithPatient; }
    public void setSharedWithPatient(boolean sharedWithPatient) { this.sharedWithPatient = sharedWithPatient; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
