package com.hrms.dao;

import com.hrms.model.Vaccination;
import java.sql.Connection;

public interface VaccinationDao {
    int insert(Connection conn, Vaccination vaccination);
}
