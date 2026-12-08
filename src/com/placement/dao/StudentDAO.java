package com.placement.dao;

import com.placement.db.DBConnection;
import com.placement.exception.DataAccessException;
import com.placement.exception.RecordNotFoundException;
import com.placement.model.Branch;
import com.placement.model.Student;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class StudentDAO {

    // 1. CREATE: Insert into USER_ACCOUNT, STUDENT, and STUDENT_PHONE
    public void addStudent(Student student) throws DataAccessException {
        String userSql = "INSERT INTO USER_ACCOUNT (Email, PasswordHash, UserType) VALUES (?, ?, 'Student')";
        String studentSql = "INSERT INTO STUDENT (StudentID, FirstName, LastName, CGPA, Backlogs, DateOfBirth, GraduationBatch, BranchID) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        String phoneSql = "INSERT INTO STUDENT_PHONE (StudentID, Phone) VALUES (?, ?)";

        try (Connection conn = DBConnection.getConnection()) {
            conn.setAutoCommit(false); // start transaction

            // Step A: Insert into USER_ACCOUNT and get generated ID
            int userId = 0;
            try (PreparedStatement ps1 = conn.prepareStatement(userSql, Statement.RETURN_GENERATED_KEYS)) {
                ps1.setString(1, student.getEmail());
                ps1.setString(2, student.getPassword());
                ps1.executeUpdate();

                ResultSet keys = ps1.getGeneratedKeys();
                if (keys.next()) {
                    userId = keys.getInt(1);
                    student.setId(userId);
                }
            }

            // Step B: Insert into STUDENT
            try (PreparedStatement ps2 = conn.prepareStatement(studentSql)) {
                ps2.setInt(1, userId);
                ps2.setString(2, student.getFirstName());
                ps2.setString(3, student.getLastName());
                ps2.setDouble(4, student.getCgpa());
                ps2.setInt(5, student.getBacklogs());
                ps2.setDate(6, Date.valueOf(student.getDateOfBirth()));
                ps2.setInt(7, student.getGraduationBatch());
                psStudentSetBranch(ps2, student);
                ps2.executeUpdate();
            }

            // Step C: Insert phones into STUDENT_PHONE
            try (PreparedStatement ps3 = conn.prepareStatement(phoneSql)) {
                for (String phone : student.getPhones()) {
                    ps3.setInt(1, userId);
                    ps3.setString(2, phone);
                    ps3.executeUpdate();
                }
            }

            conn.commit(); // save all 3 inserts together
        } catch (SQLException e) {
            throw new DataAccessException("Could not save student to database.", e);
        }
    }

    // 2. READ BY ID: Fetch one student using JOIN
    public Student getStudentById(int studentId) throws DataAccessException, RecordNotFoundException {
        String sql = "SELECT s.StudentID, u.Email, u.PasswordHash, s.FirstName, s.LastName, "
                   + "s.CGPA, s.Backlogs, s.DateOfBirth, s.GraduationBatch, "
                   + "b.BranchID, b.BranchName, b.Department "
                   + "FROM STUDENT s "
                   + "JOIN USER_ACCOUNT u ON u.UserID = s.StudentID "
                   + "JOIN BRANCH b ON b.BranchID = s.BranchID "
                   + "WHERE s.StudentID = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, studentId);
            ResultSet rs = ps.executeQuery();

            if (!rs.next()) {
                throw new RecordNotFoundException("Student", studentId);
            }
            return buildStudentFromRow(conn, rs);

        } catch (SQLException e) {
            throw new DataAccessException("Error reading student ID " + studentId, e);
        }
    }

    // 3. READ ALL: Fetch all students
    public List<Student> getAllStudents() throws DataAccessException {
        String sql = "SELECT s.StudentID, u.Email, u.PasswordHash, s.FirstName, s.LastName, "
                   + "s.CGPA, s.Backlogs, s.DateOfBirth, s.GraduationBatch, "
                   + "b.BranchID, b.BranchName, b.Department "
                   + "FROM STUDENT s "
                   + "JOIN USER_ACCOUNT u ON u.UserID = s.StudentID "
                   + "JOIN BRANCH b ON b.BranchID = s.BranchID";

        List<Student> list = new ArrayList<>();
        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                list.add(buildStudentFromRow(conn, rs));
            }
            return list;

        } catch (SQLException e) {
            throw new DataAccessException("Error fetching all students.", e);
        }
    }

    // 4. UPDATE: Update student CGPA and backlogs
    public void updateAcademicProfile(int studentId, double cgpa, int backlogs)
            throws DataAccessException, RecordNotFoundException {
        String sql = "UPDATE STUDENT SET CGPA = ?, Backlogs = ? WHERE StudentID = ?";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setDouble(1, cgpa);
            ps.setInt(2, backlogs);
            ps.setInt(3, studentId);

            int rowsUpdated = ps.executeUpdate();
            if (rowsUpdated == 0) {
                throw new RecordNotFoundException("Student", studentId);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error updating student profile.", e);
        }
    }

    // 5. DELETE: Delete student account
    public void deleteStudent(int studentId) throws DataAccessException, RecordNotFoundException {
        String sql = "DELETE FROM USER_ACCOUNT WHERE UserID = ? AND UserType = 'Student'";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, studentId);
            int rowsDeleted = ps.executeUpdate();
            if (rowsDeleted == 0) {
                throw new RecordNotFoundException("Student", studentId);
            }
        } catch (SQLException e) {
            throw new DataAccessException("Error deleting student.", e);
        }
    }

    // Helper: Convert one ResultSet row into a Student object
    private Student buildStudentFromRow(Connection conn, ResultSet rs) throws SQLException {
        int id = rs.getInt("StudentID");
        Branch branch = new Branch(
                rs.getInt("BranchID"),
                rs.getString("BranchName"),
                rs.getString("Department")
        );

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
                phones
        );
    }

    // Helper: Fetch phone numbers from STUDENT_PHONE
    private String[] getStudentPhones(Connection conn, int studentId) throws SQLException {
        List<String> phoneList = new ArrayList<>();
        String sql = "SELECT Phone FROM STUDENT_PHONE WHERE StudentID = ?";

        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, studentId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                phoneList.add(rs.getString("Phone"));
            }
        }
        return phoneList.toArray(new String[0]);
    }

    private void psStudentSetBranch(PreparedStatement ps, Student student) throws SQLException {
        ps.setInt(8, student.getBranch().getBranchId());
    }
}