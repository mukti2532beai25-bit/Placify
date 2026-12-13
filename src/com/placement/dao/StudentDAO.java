
package com.placement.dao;

import com.placement.db.DBConnection;
import com.placement.exception.DataAccessException;
import com.placement.exception.RecordNotFoundException;
import com.placement.model.Branch;
import com.placement.model.Student;
import com.placement.model.User;
import com.placement.model.PlacementAdmin;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class StudentDAO {

    // Add a student and their account and phone numbers.
    public void addStudent(Student student) throws DataAccessException {

        String userSql =
                "INSERT INTO USER_ACCOUNT "
                + "(Email, PasswordHash, UserType) "
                + "VALUES (?, ?, 'Student')";

        String studentSql =
                "INSERT INTO STUDENT "
                + "(StudentID, FirstName, LastName, CGPA, Backlogs, "
                + "DateOfBirth, GraduationBatch, BranchID) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";

        String phoneSql =
                "INSERT INTO STUDENT_PHONE (StudentID, Phone) "
                + "VALUES (?, ?)";

        try (Connection conn = DBConnection.getConnection()) {

            conn.setAutoCommit(false);

            try {
                int userId;

                try (PreparedStatement ps = conn.prepareStatement(
                        userSql, Statement.RETURN_GENERATED_KEYS)) {

                    ps.setString(1, student.getEmail());
                    ps.setString(2, student.getPassword());
                    ps.executeUpdate();

                    try (ResultSet keys = ps.getGeneratedKeys()) {
                        if (!keys.next()) {
                            throw new SQLException(
                                    "Could not generate user ID.");
                        }

                        userId = keys.getInt(1);
                        student.setId(userId);
                    }
                }

                try (PreparedStatement ps =
                             conn.prepareStatement(studentSql)) {

                    ps.setInt(1, userId);
                    ps.setString(2, student.getFirstName());
                    ps.setString(3, student.getLastName());
                    ps.setDouble(4, student.getCgpa());
                    ps.setInt(5, student.getBacklogs());
                    ps.setDate(6, Date.valueOf(student.getDateOfBirth()));
                    ps.setInt(7, student.getGraduationBatch());
                    ps.setInt(8, student.getBranch().getBranchId());

                    ps.executeUpdate();
                }

                try (PreparedStatement ps =
                             conn.prepareStatement(phoneSql)) {

                    for (String phone : student.getPhones()) {
                        ps.setInt(1, userId);
                        ps.setString(2, phone);
                        ps.executeUpdate();
                    }
                }

                conn.commit();

            } catch (SQLException | RuntimeException e) {
                conn.rollback();
                throw e;
            }

        } catch (SQLException e) {
            throw new DataAccessException(
                    "Could not save student to database.", e);
        }
    }

    // Retrieve one student by ID.
    public Student getStudentById(int studentId)
            throws DataAccessException, RecordNotFoundException {

        String sql =
                "SELECT s.StudentID, u.Email, u.PasswordHash, "
                + "s.FirstName, s.LastName, s.CGPA, s.Backlogs, "
                + "s.DateOfBirth, s.GraduationBatch, "
                + "b.BranchID, b.BranchName, b.Department "
                + "FROM STUDENT s "
                + "JOIN USER_ACCOUNT u ON u.UserID = s.StudentID "
                + "JOIN BRANCH b ON b.BranchID = s.BranchID "
                + "WHERE s.StudentID = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, studentId);

            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new RecordNotFoundException(
                            "Student", studentId);
                }

                return buildStudentFromRow(conn, rs);
            }

        } catch (SQLException e) {
            throw new DataAccessException(
                    "Error reading student ID " + studentId, e);
        }
    }

    // Retrieve all students.
    public List<Student> getAllStudents() throws DataAccessException {

        String sql =
                "SELECT s.StudentID, u.Email, u.PasswordHash, "
                + "s.FirstName, s.LastName, s.CGPA, s.Backlogs, "
                + "s.DateOfBirth, s.GraduationBatch, "
                + "b.BranchID, b.BranchName, b.Department "
                + "FROM STUDENT s "
                + "JOIN USER_ACCOUNT u ON u.UserID = s.StudentID "
                + "JOIN BRANCH b ON b.BranchID = s.BranchID";

        List<Student> students = new ArrayList<>();

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                students.add(buildStudentFromRow(conn, rs));
            }

            return students;

        } catch (SQLException e) {
            throw new DataAccessException(
                    "Error fetching all students.", e);
        }
    }


public User findUserByEmail(String email)
        throws DataAccessException {

    String sql =
            "SELECT UserID, Email, PasswordHash, UserType "
            + "FROM USER_ACCOUNT "
            + "WHERE LOWER(Email) = LOWER(?)";

    try (Connection conn = DBConnection.getConnection();
         PreparedStatement ps = conn.prepareStatement(sql)) {

        ps.setString(1, email.trim());

        try (ResultSet rs = ps.executeQuery()) {

            if (!rs.next()) {
                return null;
            }

            int userId = rs.getInt("UserID");
            String userType = rs.getString("UserType");
            String userEmail = rs.getString("Email");
            String passwordHash = rs.getString("PasswordHash");

            if ("Student".equalsIgnoreCase(userType)) {

                try {
    return getStudentById(userId);
} catch (RecordNotFoundException e) {
    throw new DataAccessException(
            "Student account exists but student record was not found.", e);
}
            }

            if ("Admin".equalsIgnoreCase(userType)) {

                String adminSql =
                        "SELECT Name, Designation, Phone, Extension "
                        + "FROM PLACEMENT_ADMIN WHERE AdminID = ?";

                try (PreparedStatement adminPs =
                             conn.prepareStatement(adminSql)) {

                    adminPs.setInt(1, userId);

                    try (ResultSet adminRs =
                                 adminPs.executeQuery()) {

                        if (!adminRs.next()) {
                            throw new SQLException(
                                    "Administrator record not found.");
                        }

                        return new PlacementAdmin(
                                userId,
                                userEmail,
                                passwordHash,
                                adminRs.getString("Name"),
                                adminRs.getString("Designation"),
                                adminRs.getString("Phone"),
                                adminRs.getString("Extension"));
                    }
                }
            }

            return null;
        }

    } catch (SQLException e) {
        throw new DataAccessException(
                "Error finding user by email.", e);
    }
}


    // Retrieve a branch by ID.
    public Branch getBranchById(int branchId)
            throws DataAccessException, RecordNotFoundException {

        String sql =
                "SELECT BranchID, BranchName, Department "
                + "FROM BRANCH WHERE BranchID = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, branchId);

            try (ResultSet rs = ps.executeQuery()) {

                if (!rs.next()) {
                    throw new RecordNotFoundException(
                            "Branch", branchId);
                }

                return new Branch(
                        rs.getInt("BranchID"),
                        rs.getString("BranchName"),
                        rs.getString("Department"));
            }

        } catch (SQLException e) {
            throw new DataAccessException(
                    "Error retrieving branch.", e);
        }
    }

    // Retrieve all branches.
    public List<Branch> getAllBranches() throws DataAccessException {

        String sql =
                "SELECT BranchID, BranchName, Department FROM BRANCH";

        List<Branch> branches = new ArrayList<>();

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                branches.add(new Branch(
                        rs.getInt("BranchID"),
                        rs.getString("BranchName"),
                        rs.getString("Department")));
            }

            return branches;

        } catch (SQLException e) {
            throw new DataAccessException(
                    "Error fetching branches.", e);
        }
    }

    // Update student academic information.
    public void updateAcademicProfile(
            int studentId, double cgpa, int backlogs)
            throws DataAccessException, RecordNotFoundException {

        String sql =
                "UPDATE STUDENT SET CGPA = ?, Backlogs = ? "
                + "WHERE StudentID = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setDouble(1, cgpa);
            ps.setInt(2, backlogs);
            ps.setInt(3, studentId);

            if (ps.executeUpdate() == 0) {
                throw new RecordNotFoundException(
                        "Student", studentId);
            }

        } catch (SQLException e) {
            throw new DataAccessException(
                    "Error updating student profile.", e);
        }
    }

    // Delete a student account.
    public void deleteStudent(int studentId)
            throws DataAccessException, RecordNotFoundException {

        String sql =
                "DELETE FROM USER_ACCOUNT "
                + "WHERE UserID = ? AND UserType = 'Student'";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, studentId);

            if (ps.executeUpdate() == 0) {
                throw new RecordNotFoundException(
                        "Student", studentId);
            }

        } catch (SQLException e) {
            throw new DataAccessException(
                    "Error deleting student.", e);
        }
    }

    // Build a Student object from a database row.
    private Student buildStudentFromRow(
            Connection conn, ResultSet rs) throws SQLException {

        int id = rs.getInt("StudentID");

        Branch branch = new Branch(
                rs.getInt("BranchID"),
                rs.getString("BranchName"),
                rs.getString("Department"));

        String[] phones = getStudentPhones(conn, id);

        return new Student(
                id,
                rs.getString("Email"),
                rs.getString("PasswordHash"),
                rs.getString("FirstName"),
                rs.getString("LastName"),
                rs.getDouble("CGPA"),
                rs.getInt("Backlogs"),
                rs.getDate("DateOfBirth").toLocalDate(),
                rs.getInt("GraduationBatch"),
                branch,
                phones);
    }

    // Retrieve phone numbers belonging to a student.
    private String[] getStudentPhones(
            Connection conn, int studentId) throws SQLException {

        List<String> phones = new ArrayList<>();

        String sql =
                "SELECT Phone FROM STUDENT_PHONE WHERE StudentID = ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, studentId);

            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    phones.add(rs.getString("Phone"));
                }
            }
        }

        return phones.toArray(new String[0]);
    }
}
