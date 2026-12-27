package com.hrms.dao.jdbc;

import com.hrms.dao.VaccinationDao;
import com.hrms.exception.AppException;
import com.hrms.model.Vaccination;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.logging.Level;
import java.util.logging.Logger;

public class JdbcVaccinationDao implements VaccinationDao {

    private static final Logger LOG = Logger.getLogger(JdbcVaccinationDao.class.getName());

    @Override
    public int insert(Connection conn, Vaccination vaccination) {
        String sql = "INSERT INTO vaccinations (patient_id, vaccine_name, dose_number, "
                + "date_given, next_due_date, administered_by) VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, vaccination.getPatientId());
            ps.setString(2, vaccination.getVaccineName());
            ps.setInt(3, vaccination.getDoseNumber());
            ps.setDate(4, Date.valueOf(vaccination.getDateGiven()));
            JdbcUtil.setNullableDate(ps, 5, vaccination.getNextDueDate());
            ps.setInt(6, vaccination.getAdministeredBy());
            ps.executeUpdate();
            int id = JdbcUtil.generatedKey(ps);
            vaccination.setVaccinationId(id);
            return id;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error inserting vaccination", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }
}
