package com.hrms.model;

import java.util.ArrayList;
import java.util.List;

public class PatientSummary {
    private Patient patient;
    private Doctor treatingDoctor; // null when combined for patient's own summary
    private List<Allergy> allergies = new ArrayList<>();
    private List<ChronicCondition> conditions = new ArrayList<>();
    private List<Prescription> currentMedications = new ArrayList<>();
    private List<Visit> recentVisits = new ArrayList<>();
    private List<LabResult> recentLabs = new ArrayList<>();
    private List<Vaccination> vaccinations = new ArrayList<>();
    private List<DoctorNote> sharedNotes = new ArrayList<>();

    public Patient getPatient() { return patient; }
    public void setPatient(Patient patient) { this.patient = patient; }

    public Doctor getTreatingDoctor() { return treatingDoctor; }
    public void setTreatingDoctor(Doctor treatingDoctor) { this.treatingDoctor = treatingDoctor; }

    public List<Allergy> getAllergies() { return allergies; }
    public void setAllergies(List<Allergy> allergies) { this.allergies = allergies; }

    public List<ChronicCondition> getConditions() { return conditions; }
    public void setConditions(List<ChronicCondition> conditions) { this.conditions = conditions; }

    public List<Prescription> getCurrentMedications() { return currentMedications; }
    public void setCurrentMedications(List<Prescription> currentMedications) { this.currentMedications = currentMedications; }

    public List<Visit> getRecentVisits() { return recentVisits; }
    public void setRecentVisits(List<Visit> recentVisits) { this.recentVisits = recentVisits; }

    public List<LabResult> getRecentLabs() { return recentLabs; }
    public void setRecentLabs(List<LabResult> recentLabs) { this.recentLabs = recentLabs; }

    public List<Vaccination> getVaccinations() { return vaccinations; }
    public void setVaccinations(List<Vaccination> vaccinations) { this.vaccinations = vaccinations; }

    public List<DoctorNote> getSharedNotes() { return sharedNotes; }
    public void setSharedNotes(List<DoctorNote> sharedNotes) { this.sharedNotes = sharedNotes; }
}
