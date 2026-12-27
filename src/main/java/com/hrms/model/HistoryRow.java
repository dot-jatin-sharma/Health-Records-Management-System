package com.hrms.model;

import java.time.LocalDate;

/**
 * Unified row for filtered history view (FR-7.3).
 */
public class HistoryRow {
    private final RecordType recordType;
    private final int entityId;
    private final int authorDoctorId;
    private final LocalDate recordDate;
    private final String summary;

    public HistoryRow(RecordType recordType, int entityId, int authorDoctorId, LocalDate recordDate, String summary) {
        this.recordType = recordType;
        this.entityId = entityId;
        this.authorDoctorId = authorDoctorId;
        this.recordDate = recordDate;
        this.summary = summary;
    }

    public RecordType getRecordType() { return recordType; }
    public int getEntityId() { return entityId; }
    public int getAuthorDoctorId() { return authorDoctorId; }
    public LocalDate getRecordDate() { return recordDate; }
    public String getSummary() { return summary; }
}
