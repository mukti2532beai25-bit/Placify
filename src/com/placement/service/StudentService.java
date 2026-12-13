
package com.placement.service;

import com.placement.dao.StudentDAO;
import com.placement.db.DBConnection;
import com.placement.exception.DataAccessException;
import com.placement.exception.InvalidInputException;
import com.placement.exception.RecordNotFoundException;
import com.placement.model.Student;
import com.placement.util.StudentCgpaComparator;
import com.placement.util.ValidationUtils;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;

public class StudentService {

    private final StudentDAO studentDAO = new StudentDAO();

    public Student getStudentById(int studentId) throws RecordNotFoundException {
        try {
            return studentDAO.getStudentById(studentId);
        } catch (DataAccessException e) {
            throw new IllegalStateException("Database error while retrieving student.", e);
        }
    }

    public void updateAcademicProfile(int studentId, double newCgpa, int newBacklogs)
            throws RecordNotFoundException, InvalidInputException {

        ValidationUtils.validateCgpa(newCgpa);
        ValidationUtils.validateBacklogs(newBacklogs);

        try {
            studentDAO.updateAcademicProfile(studentId, newCgpa, newBacklogs);
        } catch (DataAccessException e) {
            throw new InvalidInputException("Database error while updating student profile.", e);
        }
    }

    public void addStudentPhone(int studentId, String newPhone)
            throws RecordNotFoundException, InvalidInputException {

        ValidationUtils.validatePhone(newPhone);

        Student student = getStudentById(studentId);
        String phone = newPhone.trim();

        for (String existing : student.getPhones()) {
            if (existing.equals(phone)) {
                throw new InvalidInputException(
                        "Phone number already registered for this student.");
            }
        }

        String sql = "INSERT INTO STUDENT_PHONE (StudentID, Phone) VALUES (?, ?)";

        try (Connection conn = DBConnection.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, studentId);
            ps.setString(2, phone);
            ps.executeUpdate();

        } catch (DataAccessException | SQLException e) {
            throw new InvalidInputException("Database error while adding phone number.", e);
        }
    }

    public List<Student> getStudentsSortedByCgpa() {
        try {
            List<Student> sorted = studentDAO.getAllStudents();
            Collections.sort(sorted, new StudentCgpaComparator());
            return sorted;
        } catch (DataAccessException e) {
            throw new IllegalStateException("Database error while sorting students.", e);
        }
    }

    public List<Student> filterEligibleStudents(String branchName, double minCgpa, int maxBacklogs) {
        try {
            List<Student> result = studentDAO.getAllStudents();

            Iterator<Student> it = result.iterator();

            while (it.hasNext()) {
                Student s = it.next();

                boolean branchMatch =
                        s.getBranch().getBranchName().equalsIgnoreCase(branchName);

                if (!branchMatch || s.getCgpa() < minCgpa || s.getBacklogs() > maxBacklogs) {
                    it.remove();
                }
            }

            return result;

        } catch (DataAccessException e) {
            throw new IllegalStateException("Database error while filtering students.", e);
        }
    }
}
