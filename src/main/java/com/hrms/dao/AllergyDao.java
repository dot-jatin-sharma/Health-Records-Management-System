package com.hrms.dao;

import com.hrms.model.Allergy;
import java.sql.Connection;
import java.util.Optional;

public interface AllergyDao {
    Optional<Allergy> findById(int allergyId);
    int insert(Connection conn, Allergy allergy);
    void update(Connection conn, Allergy allergy);
}
