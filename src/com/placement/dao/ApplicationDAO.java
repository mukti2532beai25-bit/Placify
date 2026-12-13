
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
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ApplicationDAO {

    private static final String SELECT =
            "SELECT ApplicationID, StudentID, DriveID, AppliedDate, "
            + "CurrentStage, Result, OfferAccepted, OfferType "
            + "FROM APPLICATION ";

    // ------------------------------------------------------------
    // INSERT APPLICATION
    // ------------------------------------------------------------

    public int insert(
            int studentId,
            int driveId,
            LocalDate appliedDate)
            throws DataAccessException {

        if (exists(studentId, driveId)) {
            throw new DataAccessException(
                    "Student " + studentId
                    + " has already applied to drive " + driveId + ".");
        }

        String sql =
                "INSERT INTO APPLICATION "
                + "(StudentID, DriveID, AppliedDate) "
                + "VALUES (?, ?, ?)";

        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setInt(1, studentId);
            ps.setInt(2, driveId);

            ps.setTimestamp(
                    3,
                    Timestamp.valueOf(
                            appliedDate.atTime(LocalTime.now())));

            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getInt(1);
                }
            }

            throw new DataAccessException(
                    "Application saved but no ID was returned.");

        } catch (SQLException | DataAccessException e) {
            throw new DataAccessException(
                    "Could not save application.", e);
        }
    }

    // ------------------------------------------------------------
    // UPDATE APPLICATION STAGE
    // ------------------------------------------------------------

    public void updateStage(
            int applicationId,
            ApplicationStage stage)
            throws DataAccessException {

        if (stage == null
                || stage == ApplicationStage.RESULT_DECLARED) {
            throw new DataAccessException(
                    "Use declareResult() to declare the final result.");
        }

        String sql =
                "UPDATE APPLICATION SET CurrentStage = ? "
                + "WHERE ApplicationID = ? AND Result = 'Pending'";

        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setString(1, toDbWords(stage.name()));
            ps.setInt(2, applicationId);

            if (ps.executeUpdate() == 0) {
                throw new DataAccessException(
                        "Application not found or its result "
                        + "has already been declared. ID: "
                        + applicationId);
            }

        } catch (SQLException | DataAccessException e) {
            throw new DataAccessException(
                    "Could not update application stage.", e);
        }
    }

    // ------------------------------------------------------------
    // DECLARE FINAL RESULT
    // ------------------------------------------------------------

    public void declareResult(
            int applicationId,
            ResultStatus result,
            String offerType)
            throws DataAccessException {

        if (result == null || result == ResultStatus.PENDING) {
            throw new DataAccessException(
                    "A declared result must be OFFER or REJECT.");
        }

        String databaseResult;
        String databaseOfferType;

        if (result == ResultStatus.OFFER) {

            if (offerType == null
                    || (!offerType.equalsIgnoreCase("Regular")
                    && !offerType.equalsIgnoreCase("PPO"))) {

                throw new DataAccessException(
                        "Offer type must be Regular or PPO.");
            }

            databaseResult = "Offer";
            databaseOfferType =
                    offerType.equalsIgnoreCase("Regular")
                    ? "Regular" : "PPO";

        } else if (result == ResultStatus.REJECT) {

            databaseResult = "Reject";
            databaseOfferType = null;

        } else {
            throw new DataAccessException(
                    "Unsupported application result.");
        }

        String sql =
                "UPDATE APPLICATION SET "
                + "CurrentStage = 'Result Declared', "
                + "Result = ?, "
                + "OfferAccepted = NULL, "
                + "OfferType = ? "
                + "WHERE ApplicationID = ? AND Result = 'Pending'";

        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setString(1, databaseResult);
            ps.setString(2, databaseOfferType);
            ps.setInt(3, applicationId);

            if (ps.executeUpdate() == 0) {
                throw new DataAccessException(
                        "Application not found or result "
                        + "has already been declared. ID: "
                        + applicationId);
            }

        } catch (SQLException | DataAccessException e) {
            throw new DataAccessException(
                    "Could not declare application result.", e);
        }
    }

    // ------------------------------------------------------------
    // OFFER ACCEPTANCE
    // ------------------------------------------------------------

    public void setOfferAccepted(
            int applicationId,
            boolean accepted)
            throws DataAccessException {

        String sql =
                "UPDATE APPLICATION SET OfferAccepted = ? "
                + "WHERE ApplicationID = ? AND Result = 'Offer'";

        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setBoolean(1, accepted);
            ps.setInt(2, applicationId);

            if (ps.executeUpdate() == 0) {
                throw new DataAccessException(
                        "Application not found or no offer "
                        + "has been declared. ID: "
                        + applicationId);
            }

        } catch (SQLException | DataAccessException e) {
            throw new DataAccessException(
                    "Could not update offer acceptance.", e);
        }
    }

    // ------------------------------------------------------------
    // CHECK EXISTING APPLICATION
    // ------------------------------------------------------------

    public boolean exists(
            int studentId,
            int driveId)
            throws DataAccessException {

        String sql =
                "SELECT 1 FROM APPLICATION "
                + "WHERE StudentID = ? AND DriveID = ?";

        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {

            ps.setInt(1, studentId);
            ps.setInt(2, driveId);

            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }

        } catch (SQLException | DataAccessException e) {
            throw new DataAccessException(
                    "Could not check existing applications.", e);
        }
    }

    // ------------------------------------------------------------
    // FIND APPLICATIONS
    // ------------------------------------------------------------

    public Optional<Application> findById(int id)
            throws DataAccessException {

        List<Application> list =
                query(SELECT + "WHERE ApplicationID = ?", id);

        return list.isEmpty()
                ? Optional.empty()
                : Optional.of(list.get(0));
    }

    public List<Application> findByStudent(int studentId)
            throws DataAccessException {

        return query(
                SELECT + "WHERE StudentID = ? ORDER BY ApplicationID",
                studentId);
    }

    public List<Application> findByDrive(int driveId)
            throws DataAccessException {

        return query(
                SELECT + "WHERE DriveID = ? ORDER BY ApplicationID",
                driveId);
    }

    public List<Application> findAll()
            throws DataAccessException {

        return query(SELECT + "ORDER BY ApplicationID", null);
    }

    // ------------------------------------------------------------
    // RESULT SET MAPPING
    // ------------------------------------------------------------

    private List<Application> query(
            String sql,
            Integer param)
            throws DataAccessException {

        List<Application> applications = new ArrayList<>();

        try (Connection c = DBConnection.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {

            if (param != null) {
                ps.setInt(1, param);
            }

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    Timestamp timestamp =
                            rs.getTimestamp("AppliedDate");

                    LocalDate appliedDate =
                            timestamp.toLocalDateTime().toLocalDate();

                    Application app = new Application(
                            rs.getInt("ApplicationID"),
                            rs.getInt("StudentID"),
                            rs.getInt("DriveID"),
                            appliedDate);

                    app.setStage(
                            fromDbStage(
                                    rs.getString("CurrentStage")));

                    app.setResult(
                            fromDbResult(
                                    rs.getString("Result")));

                    app.setOfferAccepted(
                            rs.getBoolean("OfferAccepted"));

                    if (rs.wasNull()) {
                        app.setOfferAccepted(false);
                    }

                    app.setOfferType(
                            rs.getString("OfferType"));

                    applications.add(app);
                }
            }

        } catch (SQLException | DataAccessException e) {
            throw new DataAccessException(
                    "Could not load applications.", e);
        }

        return applications;
    }

    // ------------------------------------------------------------
    // ENUM CONVERSION
    // ------------------------------------------------------------

    private static String toDbWords(String enumName) {

        StringBuilder sb = new StringBuilder();

        for (String word : enumName.toLowerCase().split("_")) {

            if (sb.length() > 0) {
                sb.append(' ');
            }

            sb.append(Character.toUpperCase(word.charAt(0)))
                    .append(word.substring(1));
        }

        return sb.toString();
    }

    // ------------------------------------------------------------
    // DATABASE STAGE TO JAVA ENUM
    // ------------------------------------------------------------

    private static ApplicationStage fromDbStage(String db) {

        switch (db.trim().toLowerCase()) {

            case "applied":
                return ApplicationStage.APPLIED;

            case "shortlisted":
                return ApplicationStage.SHORTLISTED;

            case "result declared":
                return ApplicationStage.RESULT_DECLARED;

            case "interview scheduled":
                return ApplicationStage.INTERVIEW_SCHEDULED;

            case "interview completed":
                return ApplicationStage.INTERVIEW_COMPLETED;

            default:
                throw new IllegalArgumentException(
                        "Unknown database application stage: " + db);
        }
    }

    // ------------------------------------------------------------
    // DATABASE RESULT TO JAVA ENUM
    // ------------------------------------------------------------

    private static ResultStatus fromDbResult(String db) {

        switch (db.trim().toLowerCase()) {

            case "pending":
                return ResultStatus.PENDING;

            case "offer":
                return ResultStatus.OFFER;

            case "reject":
                return ResultStatus.REJECT;

            default:
                throw new IllegalArgumentException(
                        "Unknown database application result: " + db);
        }
    }
}
