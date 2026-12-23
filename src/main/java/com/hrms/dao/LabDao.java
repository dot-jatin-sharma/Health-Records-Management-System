package com.hrms.dao;

import com.hrms.model.LabResult;
import java.sql.Connection;

public interface LabDao {
    int insert(Connection conn, LabResult labResult);
}
