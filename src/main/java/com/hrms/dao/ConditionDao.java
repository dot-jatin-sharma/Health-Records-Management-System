package com.hrms.dao;

import com.hrms.model.ChronicCondition;
import java.sql.Connection;
import java.util.Optional;

public interface ConditionDao {
    Optional<ChronicCondition> findById(int conditionId);
    int insert(Connection conn, ChronicCondition condition);
    void update(Connection conn, ChronicCondition condition);
}
