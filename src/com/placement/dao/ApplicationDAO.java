package com.placement.dao;

import com.placement.db.DBConnection;
import com.placement.enums.ApplicationStage;
import com.placement.enums.ResultStatus;
import com.placement.exception.DataAccessException;
import com.placement.model.Application;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Member 2 - DAO for the APPLICATION table (database/schema.sql).
 *
 * The table's CHECK constraints are respected by design:
 *   - Result is 'Pending' until the stage is 'Result Declared' (so declareResult() sets both together)
 *   - OfferType is required for an 'Offer'; OfferAccepted/OfferType stay NULL otherwise
 *   - UNIQUE (StudentID, DriveID) blocks duplicate applications at database level
 *
 * Java enums are UPPER_CASE; the database stores 'Interview Scheduled', 'Offer' etc.,
 * so toDbWords / fromDbWords convert both ways. DB OfferType is 'Regular' or 'PPO'.
 *
 * Builds Application with its 4-argument constructor (id, studentId, driveId, appliedDate)
 * and then sets stage, result, offerAccepted and offerType - no other DAO is needed.
 */
public class ApplicationDAO {

    private static final String SELECT =
        "SELECT ApplicationID, StudentID, DriveID, AppliedDate, CurrentStage, Result, OfferAccepted, OfferType "
      + "FROM APPLICATION ";

    // ------------------------------------------------------------------ write

    /** Saves a new application (stage Applied, result Pending) and returns its generated id. */
    public int insert(int studentId, int driveId, LocalDate appliedDate) throws DataAccessException {
        if (exists(studentId, driveId)) {
            throw new DataAccessException("Student " + studentId + " has already applied to drive " + driveId + ".");
        }
        String sql = "INSERT INTO APPLICATION (StudentID, DriveID, AppliedDate) VALUES (?, ?, ?)";
        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, studentId);
            ps.setInt(2, driveId);
            ps.setTimestamp(3, Timestamp.valueOf(appliedDate.atTime(LocalTime.now())));
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) return keys.getInt(1);
            }
            throw new DataAccessException("Application saved but no id was returned.");
        } catch (SQLException e) {
            throw new DataAccessException("Could not save application for student " + studentId
                    + " and drive " + driveId, e);
        }
    }

    /** Moves an application to a pending stage. Use declareResult() for RESULT_DECLARED. */
    public void updateStage(int applicationId, ApplicationStage stage) throws DataAccessException {
        if (stage == ApplicationStage.RESULT_DECLARED) {
            throw new DataAccessException("Use declareResult() to move an application to Result Declared.");
        }
        String sql = "UPDATE APPLICATION SET CurrentStage = ? WHERE ApplicationID = ?";
        try (Connection c = DBConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, toDbWords(stage.name()));
            ps.setInt(2, applicationId);
            if (ps.executeUpdate() == 0) {
                throw new DataAccessException("No application with ID " + applicationId);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not update stage of application " + applicationId, e);
        }
    }

    /** Sets stage = Result Declared and the result together (needed by the CHECK constraint). */
    public void declareResult(int applicationId, ResultStatus result, String offerType) throws DataAccessException {
        if (result == ResultStatus.PENDING) {
            throw new DataAccessException("A declared result must be OFFER or REJECT.");
        }
        String sql = "UPDATE APPLICATION SET CurrentStage = 'Result Declared', Result = ?, "
                   + "OfferType = ?, OfferAccepted = NULL WHERE ApplicationID = ?";
        try (Connection c = DBConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, toDbWords(result.name()));
            if (result == ResultStatus.OFFER) {
                ps.setString(2, toDbOfferType(offerType));
            } else {
                ps.setNull(2, Types.VARCHAR);
            }
            ps.setInt(3, applicationId);
            if (ps.executeUpdate() == 0) {
                throw new DataAccessException("No application with ID " + applicationId);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not declare result of application " + applicationId, e);
        }
    }

    /** Records the student's accept/decline decision. Only valid when the result is Offer. */
    public void setOfferAccepted(int applicationId, boolean accepted) throws DataAccessException {
        String sql = "UPDATE APPLICATION SET OfferAccepted = ? WHERE ApplicationID = ? AND Result = 'Offer'";
        try (Connection c = DBConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setBoolean(1, accepted);
            ps.setInt(2, applicationId);
            if (ps.executeUpdate() == 0) {
                throw new DataAccessException("Application " + applicationId + " has no offer to accept or decline.");
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not record offer decision for application " + applicationId, e);
        }
    }

    // ------------------------------------------------------------------- read

    public boolean exists(int studentId, int driveId) throws DataAccessException {
        String sql = "SELECT 1 FROM APPLICATION WHERE StudentID = ? AND DriveID = ?";
        try (Connection c = DBConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            ps.setInt(2, driveId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not check existing applications.", e);
        }
    }

    public Optional<Application> findById(int id) throws DataAccessException {
        List<Application> list = query(SELECT + "WHERE ApplicationID = ?", id);
        return list.isEmpty() ? Optional.empty() : Optional.of(list.get(0));
    }

    public List<Application> findByStudent(int studentId) throws DataAccessException {
        return query(SELECT + "WHERE StudentID = ? ORDER BY ApplicationID", studentId);
    }

    public List<Application> findByDrive(int driveId) throws DataAccessException {
        return query(SELECT + "WHERE DriveID = ? ORDER BY ApplicationID", driveId);
    }

    public List<Application> findAll() throws DataAccessException {
        return query(SELECT + "ORDER BY ApplicationID", null);
    }

    // ---------------------------------------------------------------- helpers

    /** Plain copy of one row, read before the connection closes. */
    private static final class Row {
        int id, studentId, driveId;
        LocalDate appliedDate;
        ApplicationStage stage;
        ResultStatus result;
        boolean offerAccepted;
        String offerType;
    }

    private List<Application> query(String sql, Integer param) throws DataAccessException {
        List<Row> rows = new ArrayList<>();
        try (Connection c = DBConnection.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            if (param != null) ps.setInt(1, param);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Row r = new Row();
                    r.id = rs.getInt("ApplicationID");
                    r.studentId = rs.getInt("StudentID");
                    r.driveId = rs.getInt("DriveID");
                    r.appliedDate = rs.getTimestamp("AppliedDate").toLocalDateTime().toLocalDate();
                    r.stage = fromDbStage(rs.getString("CurrentStage"));
                    r.result = fromDbResult(rs.getString("Result"));
                    r.offerAccepted = rs.getBoolean("OfferAccepted");   // NULL reads as false
                    r.offerType = rs.getString("OfferType");
                    rows.add(r);
                }
            }
        } catch (SQLException e) {
            throw new DataAccessException("Could not load applications.", e);
        }

        List<Application> out = new ArrayList<>();
        for (Row r : rows) {
            Application app = new Application(r.id, r.studentId, r.driveId, r.appliedDate);
            app.setStage(r.stage);
            app.setResult(r.result);
            app.setOfferAccepted(r.offerAccepted);
            app.setOfferType(r.offerType);
            out.add(app);
        }
        return out;
    }

    // Java enum <-> database text ('INTERVIEW_SCHEDULED' <-> 'Interview Scheduled', 'OFFER' <-> 'Offer')

    private static String toDbWords(String enumName) {
        StringBuilder sb = new StringBuilder();
        for (String word : enumName.toLowerCase().split("_")) {
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return sb.toString();
    }

    private static String fromDbWords(String db) {
        return db.trim().toUpperCase().replace(' ', '_');
    }

    private static ApplicationStage fromDbStage(String db) {
        return ApplicationStage.valueOf(fromDbWords(db));
    }

    private static ResultStatus fromDbResult(String db) {
        return ResultStatus.valueOf(fromDbWords(db));
    }

    /** The database only allows 'Regular' or 'PPO'; any other text (FTE, Internship...) is stored as 'Regular'. */
    private static String toDbOfferType(String javaOfferType) {
        return (javaOfferType != null && javaOfferType.trim().equalsIgnoreCase("PPO")) ? "PPO" : "Regular";
    }
}
