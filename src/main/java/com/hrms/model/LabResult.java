package com.hrms.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public class LabResult {
    private int labId;
    private int patientId;
    private int orderedBy;
    private String testName;
    private String resultValue;
    private String unit;
    private BigDecimal refLow;
    private BigDecimal refHigh;
    private LocalDate testDate;

    public int getLabId() { return labId; }
    public void setLabId(int labId) { this.labId = labId; }

    public int getPatientId() { return patientId; }
    public void setPatientId(int patientId) { this.patientId = patientId; }

    public int getOrderedBy() { return orderedBy; }
    public void setOrderedBy(int orderedBy) { this.orderedBy = orderedBy; }

    public String getTestName() { return testName; }
    public void setTestName(String testName) { this.testName = testName; }

    public String getResultValue() { return resultValue; }
    public void setResultValue(String resultValue) { this.resultValue = resultValue; }

    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }

    public BigDecimal getRefLow() { return refLow; }
    public void setRefLow(BigDecimal refLow) { this.refLow = refLow; }

    public BigDecimal getRefHigh() { return refHigh; }
    public void setRefHigh(BigDecimal refHigh) { this.refHigh = refHigh; }

    public LocalDate getTestDate() { return testDate; }
    public void setTestDate(LocalDate testDate) { this.testDate = testDate; }
}
