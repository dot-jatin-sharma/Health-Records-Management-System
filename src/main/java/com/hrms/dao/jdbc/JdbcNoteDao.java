package com.hrms.dao.jdbc;

import com.hrms.dao.NoteDao;
import com.hrms.exception.AppException;
import com.hrms.model.DoctorNote;
import com.hrms.util.Database;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

public class JdbcNoteDao implements NoteDao {

    private static final Logger LOG = Logger.getLogger(JdbcNoteDao.class.getName());

    @Override
    public Optional<DoctorNote> findById(int noteId) {
        String sql = "SELECT * FROM doctor_notes WHERE note_id = ?";
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, noteId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRow(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error finding doctor note", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public int insert(Connection conn, DoctorNote note) {
        String sql = "INSERT INTO doctor_notes (patient_id, doctor_id, visit_id, note_text, shared_with_patient) "
                + "VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, note.getPatientId());
            ps.setInt(2, note.getDoctorId());
            JdbcUtil.setNullableInt(ps, 3, note.getVisitId());
            ps.setString(4, note.getNoteText());
            ps.setBoolean(5, note.isSharedWithPatient());
            ps.executeUpdate();
            int id = JdbcUtil.generatedKey(ps);
            note.setNoteId(id);
            return id;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error inserting doctor note", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public void update(Connection conn, int noteId, String noteText, boolean sharedWithPatient) {
        String sql = "UPDATE doctor_notes SET note_text = ?, shared_with_patient = ? WHERE note_id = ?";
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, noteText);
            ps.setBoolean(2, sharedWithPatient);
            ps.setInt(3, noteId);
            ps.executeUpdate();
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error updating doctor note", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public List<DoctorNote> findByPatientAndDoctor(int patientId, int doctorId) {
        String sql = "SELECT * FROM doctor_notes WHERE patient_id = ? AND doctor_id = ? ORDER BY created_at DESC";
        List<DoctorNote> list = new ArrayList<>();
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
            LOG.log(Level.SEVERE, "Error listing doctor notes", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    @Override
    public List<DoctorNote> findSharedByPatient(int patientId) {
        String sql = "SELECT * FROM doctor_notes WHERE patient_id = ? AND shared_with_patient = TRUE "
                + "ORDER BY created_at DESC";
        List<DoctorNote> list = new ArrayList<>();
        try (Connection conn = Database.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, patientId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(mapRow(rs));
                }
            }
            return list;
        } catch (SQLException e) {
            LOG.log(Level.SEVERE, "Error listing shared doctor notes", e);
            throw new AppException("Operation failed, please try again", e);
        }
    }

    private DoctorNote mapRow(ResultSet rs) throws SQLException {
        DoctorNote n = new DoctorNote();
        n.setNoteId(rs.getInt("note_id"));
        n.setPatientId(rs.getInt("patient_id"));
        n.setDoctorId(rs.getInt("doctor_id"));
        n.setVisitId(JdbcUtil.getNullableInt(rs, "visit_id"));
        n.setNoteText(rs.getString("note_text"));
        n.setSharedWithPatient(rs.getBoolean("shared_with_patient"));
        n.setCreatedAt(JdbcUtil.getLocalDateTime(rs, "created_at"));
        return n;
    }
}
