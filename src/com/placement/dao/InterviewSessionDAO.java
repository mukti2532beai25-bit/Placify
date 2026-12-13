package com.placement.dao;

import com.placement.db.DBConnection;
import com.placement.exception.DataAccessException;
import com.placement.model.InterviewSession;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class InterviewSessionDAO {

    public InterviewSession save(InterviewSession session)
            throws DataAccessException {

        String sql = "INSERT INTO INTERVIEW_SESSION "
                + "(ApplicationID, PanelName, RoomResource, StartTime, EndTime) "
                + "VALUES (?, ?, ?, ?, ?)";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(
                     sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setInt(1, session.getApplicationId());
            ps.setString(2, session.getPanelName());
            ps.setString(3, session.getRoomResource());
            ps.setTimestamp(4, Timestamp.valueOf(session.getStartTime()));
            ps.setTimestamp(5, Timestamp.valueOf(session.getEndTime()));

            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    session.setSessionId(keys.getInt(1));
                }
            }

            return session;

        } catch (SQLException e) {
            throw new DataAccessException(
                    "Could not save interview session.", e);
        }
    }

    public List<InterviewSession> findAll()
            throws DataAccessException {

        String sql = """
                SELECT i.SessionID, i.ApplicationID,
                       a.StudentID, a.DriveID,
                       c.Name AS CompanyName,
                       i.PanelName, i.RoomResource,
                       i.StartTime, i.EndTime
                FROM INTERVIEW_SESSION i
                JOIN APPLICATION a
                    ON i.ApplicationID = a.ApplicationID
                JOIN DRIVE d
                    ON a.DriveID = d.DriveID
                JOIN COMPANY c
                    ON d.CompanyID = c.CompanyID
                ORDER BY i.StartTime
                """;

        List<InterviewSession> sessions = new ArrayList<>();

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                InterviewSession session = new InterviewSession(
                        rs.getInt("SessionID"),
                        rs.getInt("ApplicationID"),
                        rs.getInt("StudentID"),
                        rs.getInt("DriveID"),
                        rs.getString("CompanyName"),
                        rs.getString("PanelName"),
                        rs.getString("RoomResource"),
                        rs.getTimestamp("StartTime").toLocalDateTime(),
                        rs.getTimestamp("EndTime").toLocalDateTime()
                );

                sessions.add(session);
            }

            return sessions;

        } catch (SQLException e) {
            throw new DataAccessException(
                    "Could not retrieve interview sessions.", e);
        }
    }

    public List<InterviewSession> findByStudent(int studentId)
            throws DataAccessException {

        List<InterviewSession> result = new ArrayList<>();

        for (InterviewSession session : findAll()) {
            if (session.getStudentId() == studentId) {
                result.add(session);
            }
        }

        return result;
    }

    public List<InterviewSession> findByApplication(int applicationId)
            throws DataAccessException {

        List<InterviewSession> result = new ArrayList<>();

        for (InterviewSession session : findAll()) {
            if (session.getApplicationId() == applicationId) {
                result.add(session);
            }
        }

        return result;
    }
}
