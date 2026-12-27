package com.hrms.dao.jdbc;

import com.hrms.dao.VisitDao;
import com.hrms.exception.AppException;
import com.hrms.model.Visit;
import com.hrms.util.Database;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

public class JdbcVisitDao implements VisitDao {

    private static final Logger LOG = Logger.getLogger(JdbcVisitDao.class.getName());

    @Override
    public Optional<Visit> findById(int visitId) {
        String sql = "SELECT * FROM visits WHERE visit_id = ?";
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, visitId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error finding visit", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public int insert(Connection conn, Visit visit) {
        String sql = "INSERT INTO visits (patient_id, doctor_id, visit_date, chief_complaint, "
                + "temperature_c, bp_systolic, bp_diastolic, pulse, weight_kg, height_cm, observations) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, visit.getPatientId());
            ps.setInt(2, visit.getDoctorId());
            ps.setDate(3, Date.valueOf(visit.getVisitDate()));
            ps.setString(4, visit.getChiefComplaint());
            ps.setBigDecimal(5, visit.getTemperatureC());
            JdbcUtil.setNullableInt(ps, 6, visit.getBpSystolic());
            JdbcUtil.setNullableInt(ps, 7, visit.getBpDiastolic());
            JdbcUtil.setNullableInt(ps, 8, visit.getPulse());
            ps.setBigDecimal(9, visit.getWeightKg());
            ps.setBigDecimal(10, visit.getHeightCm());
            ps.setString(11, visit.getObservations());
            ps.executeUpdate();
            int id = JdbcUtil.generatedKey(ps);
            visit.setVisitId(id);
            return id;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error inserting visit", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public void update(Connection conn, int visitId, String chiefComplaint, String observations) {
        String sql = "UPDATE visits SET chief_complaint = ?, observations = ? WHERE visit_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, chiefComplaint);
            ps.setString(2, observations);
            ps.setInt(3, visitId);
            ps.executeUpdate();
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error updating visit", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public List<Visit> findByPatientAndDoctor(int patientId, int doctorId) {
        String sql = "SELECT * FROM visits WHERE patient_id = ? AND doctor_id = ? "
                + "ORDER BY visit_date DESC, visit_id DESC";
        List<Visit> list = new ArrayList<>();
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, patientId);
            ps.setInt(2, doctorId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error listing visits", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    private Visit mapRow(ResultSet rs) throws SQLException {
        Visit v = new Visit();
        v.setVisitId(rs.getInt("visit_id"));
        v.setPatientId(rs.getInt("patient_id"));
        v.setDoctorId(rs.getInt("doctor_id"));
        v.setVisitDate(JdbcUtil.getLocalDate(rs, "visit_date"));
        v.setChiefComplaint(rs.getString("chief_complaint"));
        v.setTemperatureC(rs.getBigDecimal("temperature_c"));
        v.setBpSystolic(JdbcUtil.getNullableInt(rs, "bp_systolic"));
        v.setBpDiastolic(JdbcUtil.getNullableInt(rs, "bp_diastolic"));
        v.setPulse(JdbcUtil.getNullableInt(rs, "pulse"));
        v.setWeightKg(rs.getBigDecimal("weight_kg"));
        v.setHeightCm(rs.getBigDecimal("height_cm"));
        v.setObservations(rs.getString("observations"));
        v.setCreatedAt(JdbcUtil.getLocalDateTime(rs, "created_at"));
        return v;
    }
}
