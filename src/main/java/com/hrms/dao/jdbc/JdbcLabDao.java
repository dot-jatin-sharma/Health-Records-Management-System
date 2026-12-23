package com.hrms.dao.jdbc;

import com.hrms.dao.LabDao;
import com.hrms.exception.AppException;
import com.hrms.model.LabResult;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.logging.Level;
import java.util.logging.Logger;

public class JdbcLabDao implements LabDao {

    private static final Logger LOG = Logger.getLogger(JdbcLabDao.class.getName());

    @Override
    public int insert(Connection conn, LabResult labResult) {
        String sql = "INSERT INTO lab_results (patient_id, ordered_by, test_name, result_value, "
                + "unit, ref_low, ref_high, test_date) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, labResult.getPatientId());
            ps.setInt(2, labResult.getOrderedBy());
            ps.setString(3, labResult.getTestName());
            ps.setString(4, labResult.getResultValue());
            ps.setString(5, labResult.getUnit());
            ps.setBigDecimal(6, labResult.getRefLow());
            ps.setBigDecimal(7, labResult.getRefHigh());
            ps.setDate(8, Date.valueOf(labResult.getTestDate()));
            ps.executeUpdate();
            int id = JdbcUtil.generatedKey(ps);
            labResult.setLabId(id);
            return id;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error inserting lab result", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }
}
