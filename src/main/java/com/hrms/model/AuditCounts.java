package com.hrms.model;

import java.util.EnumMap;
import java.util.Map;

public class AuditCounts {
    private final Map<Role, Integer> usersByRole = new EnumMap<>(Role.class);
    private int visitsThisMonth;
    private int emergencyAccessesThisMonth;

    public Map<Role, Integer> getUsersByRole() { return usersByRole; }

    public int getVisitsThisMonth() { return visitsThisMonth; }
    public void setVisitsThisMonth(int visitsThisMonth) { this.visitsThisMonth = visitsThisMonth; }

    public int getEmergencyAccessesThisMonth() { return emergencyAccessesThisMonth; }
    public void setEmergencyAccessesThisMonth(int emergencyAccessesThisMonth) {
        this.emergencyAccessesThisMonth = emergencyAccessesThisMonth;
    }
}
