package com.hrms.model;

import java.time.LocalDate;

public class Vaccination {
    private int vaccinationId;
    private int patientId;
    private String vaccineName;
    private int doseNumber = 1;
    private LocalDate dateGiven;
    private LocalDate nextDueDate;
    private int administeredBy;

    public int getVaccinationId() { return vaccinationId; }
    public void setVaccinationId(int vaccinationId) { this.vaccinationId = vaccinationId; }

    public int getPatientId() { return patientId; }
    public void setPatientId(int patientId) { this.patientId = patientId; }

    public String getVaccineName() { return vaccineName; }
    public void setVaccineName(String vaccineName) { this.vaccineName = vaccineName; }

    public int getDoseNumber() { return doseNumber; }
    public void setDoseNumber(int doseNumber) { this.doseNumber = doseNumber; }

    public LocalDate getDateGiven() { return dateGiven; }
    public void setDateGiven(LocalDate dateGiven) { this.dateGiven = dateGiven; }

    public LocalDate getNextDueDate() { return nextDueDate; }
    public void setNextDueDate(LocalDate nextDueDate) { this.nextDueDate = nextDueDate; }

    public int getAdministeredBy() { return administeredBy; }
    public void setAdministeredBy(int administeredBy) { this.administeredBy = administeredBy; }
}
