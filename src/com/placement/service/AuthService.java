
package com.placement.service;

import com.placement.dao.StudentDAO;
import com.placement.exception.DataAccessException;
import com.placement.exception.InvalidInputException;
import com.placement.exception.RecordNotFoundException;
import com.placement.model.*;
import com.placement.repository.DataStore;
import com.placement.util.ValidationUtils;

public class AuthService {

    private final StudentDAO studentDAO = new StudentDAO();

    public Student registerStudent(String email, String password, String firstName, String lastName,
                                   double cgpa, int backlogs, int branchId, String phone)
            throws InvalidInputException, RecordNotFoundException {

        ValidationUtils.validateEmail(email);
        ValidationUtils.validatePassword(password);
        ValidationUtils.validateCgpa(cgpa);
        ValidationUtils.validateBacklogs(backlogs);
        ValidationUtils.validatePhone(phone);

        String normalizedEmail = email.trim().toLowerCase();

        try {
            for (Student existing : studentDAO.getAllStudents()) {
                if (existing.getEmail().equalsIgnoreCase(normalizedEmail)) {
                    throw new InvalidInputException(
                            "An account with email '" + normalizedEmail + "' already exists.");
                }
            }

            User existingUser = DataStore.usersByEmail.get(normalizedEmail);
            if (existingUser instanceof PlacementAdmin) {
                throw new InvalidInputException(
                        "An account with email '" + normalizedEmail + "' already exists.");
            }

            Branch branch = DataStore.branches.get(branchId);
            if (branch == null) {
                throw new RecordNotFoundException("Branch ID " + branchId + " does not exist.");
            }

            Student student = new Student(0, normalizedEmail, password,
                    firstName.trim(), lastName.trim(), cgpa, backlogs, branch, phone.trim());

            studentDAO.addStudent(student);

            return student;

        } catch (DataAccessException e) {
            throw new InvalidInputException("Database error during student registration.", e);
        }
    }

    public User login(String email, String password)
            throws InvalidInputException, RecordNotFoundException {

        if (email == null || password == null) {
            throw new InvalidInputException("Email and password are required.");
        }

        String normalizedEmail = email.trim().toLowerCase();

        User user = DataStore.usersByEmail.get(normalizedEmail);

        if (user instanceof PlacementAdmin) {
            if (!user.verifyPassword(password)) {
                throw new InvalidInputException("Incorrect password.");
            }
            return user;
        }

        try {
            Student student = null;

            for (Student existing : studentDAO.getAllStudents()) {
                if (existing.getEmail().equalsIgnoreCase(normalizedEmail)) {
                    student = existing;
                    break;
                }
            }

            if (student == null) {
                throw new RecordNotFoundException(
                        "No account found for email: " + normalizedEmail);
            }

            if (!student.verifyPassword(password)) {
                throw new InvalidInputException("Incorrect password.");
            }

            return student;

        } catch (DataAccessException e) {
            throw new InvalidInputException("Database error during login.", e);
        }
    }
}
