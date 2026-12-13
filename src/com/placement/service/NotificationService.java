
package com.placement.service;

import com.placement.db.DBConnection;
import com.placement.exception.DataAccessException;
import com.placement.model.Drive;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.LinkedHashSet;
import java.util.Set;

public class NotificationService {

    // Notify students who satisfy a new drive's eligibility criteria.
    public int notifyEligibleStudentsOnNewDrive(
            Drive drive, String message) {

        if (drive == null || message == null
                || message.trim().isEmpty()) {
            return 0;
        }

        Set<Integer> eligibleStudentIds = new LinkedHashSet<>();

        String sql =
                "SELECT DISTINCT s.StudentID "
                + "FROM ELIGIBILITY_CRITERIA ec "
                + "JOIN STUDENT s ON s.BranchID = ec.BranchID "
                + "WHERE ec.DriveID = ? "
                + "AND s.CGPA >= ec.MinCGPA "
                + "AND s.Backlogs <= ec.MaxBacklogs";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, drive.getDriveId());

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    eligibleStudentIds.add(rs.getInt("StudentID"));
                }
            }

        } catch (SQLException | DataAccessException e) {
            System.out.println(
                    "Could not find eligible students: "
                    + e.getMessage());
            return 0;
        }

        return dispatchNotification(
                drive.getDriveId(),
                message,
                "NewDrive",
                eligibleStudentIds);
    }

    // Notify students who have applied to a drive.
    public int notifyApplicantsOnStageUpdate(
            int driveId, String message) {

        if (message == null || message.trim().isEmpty()) {
            return 0;
        }

        Set<Integer> applicantIds = new LinkedHashSet<>();

        String sql =
                "SELECT DISTINCT StudentID "
                + "FROM APPLICATION WHERE DriveID = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, driveId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    applicantIds.add(rs.getInt("StudentID"));
                }
            }

        } catch (SQLException | DataAccessException e) {
            System.out.println(
                    "Could not find applicants: " + e.getMessage());
            return 0;
        }

        return dispatchNotification(
                driveId,
                message,
                "StageUpdate",
                applicantIds);
    }

    // Save a notification and link it to all intended students.
    private int dispatchNotification(
            int driveId,
            String message,
            String type,
            Set<Integer> studentIds) {

        if (studentIds == null || studentIds.isEmpty()) {
            return 0;
        }

        String notificationSql =
                "INSERT INTO NOTIFICATION (DriveID, Message, Type) "
                + "VALUES (?, ?, ?)";

        String studentNotificationSql =
                "INSERT INTO STUDENT_NOTIFICATION "
                + "(StudentID, NotificationID) VALUES (?, ?)";

        try (Connection conn = DBConnection.getConnection()) {

            conn.setAutoCommit(false);

            try {
                int notificationId;

                // Insert the main notification.
                try (PreparedStatement ps = conn.prepareStatement(
                        notificationSql,
                        Statement.RETURN_GENERATED_KEYS)) {

                    ps.setInt(1, driveId);
                    ps.setString(2, message);
                    ps.setString(3, type);

                    ps.executeUpdate();

                    try (ResultSet keys = ps.getGeneratedKeys()) {

                        if (!keys.next()) {
                            throw new SQLException(
                                    "Could not generate notification ID.");
                        }

                        notificationId = keys.getInt(1);
                    }
                }

                // Link the notification to each recipient.
                try (PreparedStatement ps =
                             conn.prepareStatement(
                                     studentNotificationSql)) {

                    for (int studentId : studentIds) {
                        ps.setInt(1, studentId);
                        ps.setInt(2, notificationId);
                        ps.addBatch();
                    }

                    ps.executeBatch();
                }

                conn.commit();
                return studentIds.size();

            } catch (SQLException e) {
                conn.rollback();
                throw e;
            }

        } catch (SQLException | DataAccessException e) {
            System.out.println(
                    "Could not dispatch notification: "
                    + e.getMessage());
            return 0;
        }
    }

    // Prevent students from voting on their own experiences.
    // MySQL's composite primary key prevents duplicate votes.
    public boolean voteForExperience(
            int studentId, int experienceId) {

        String ownerSql =
                "SELECT StudentID FROM INTERVIEW_EXPERIENCE "
                + "WHERE ExperienceID = ?";

        String voteSql =
                "INSERT INTO EXPERIENCE_VOTE "
                + "(StudentID, ExperienceID) VALUES (?, ?)";

        try (Connection conn = DBConnection.getConnection()) {

            int ownerStudentId;

            // Check whether the experience exists and find its owner.
            try (PreparedStatement ps =
                         conn.prepareStatement(ownerSql)) {

                ps.setInt(1, experienceId);

                try (ResultSet rs = ps.executeQuery()) {

                    if (!rs.next()) {
                        return false;
                    }

                    ownerStudentId = rs.getInt("StudentID");
                }
            }

            // A student cannot vote for their own experience.
            if (ownerStudentId == studentId) {
                return false;
            }

            // Insert the vote.
            try (PreparedStatement ps =
                         conn.prepareStatement(voteSql)) {

                ps.setInt(1, studentId);
                ps.setInt(2, experienceId);

                return ps.executeUpdate() == 1;
            }

        } catch (SQLException | DataAccessException e) {
            System.out.println(
                    "Could not save experience vote: "
                    + e.getMessage());
            return false;
        }
    }

    // Count helpful votes received by an experience.
    public int getVoteCount(int experienceId) {

        String sql =
                "SELECT COUNT(*) AS VoteCount "
                + "FROM EXPERIENCE_VOTE "
                + "WHERE ExperienceID = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, experienceId);

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    return rs.getInt("VoteCount");
                }
            }

        } catch (SQLException | DataAccessException e) {
            System.out.println(
                    "Could not count experience votes: "
                    + e.getMessage());
        }

        return 0;
    }
}
