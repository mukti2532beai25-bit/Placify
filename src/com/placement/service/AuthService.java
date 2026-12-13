
package com.placement.service;

import com.placement.dao.StudentDAO;
import com.placement.exception.DataAccessException;
import com.placement.exception.InvalidInputException;
import com.placement.exception.RecordNotFoundException;
import com.placement.model.Branch;
import com.placement.model.Student;
import com.placement.model.User;
import com.placement.util.ValidationUtils;

public class AuthService {

    private final StudentDAO studentDAO = new StudentDAO();

    public Student registerStudent(
            String email,
            String password,
            String firstName,
            String lastName,
            double cgpa,
            int backlogs,
            int branchId,
            String phone)
            throws InvalidInputException, RecordNotFoundException {

        ValidationUtils.validateEmail(email);
        ValidationUtils.validatePassword(password);
        ValidationUtils.validateCgpa(cgpa);
        ValidationUtils.validateBacklogs(backlogs);
        ValidationUtils.validatePhone(phone);

        String normalizedEmail = email.trim().toLowerCase();

        try {
            User existingUser =
                    studentDAO.findUserByEmail(normalizedEmail);

            if (existingUser != null) {
                throw new InvalidInputException(
                        "An account with this email already exists.");
            }

            Branch branch = studentDAO.getBranchById(branchId);

            Student student = new Student(
                    0,
                    normalizedEmail,
                    password,
                    firstName.trim(),
                    lastName.trim(),
                    cgpa,
                    backlogs,
                    branch,
                    phone.trim());

            studentDAO.addStudent(student);

            return student;

        } catch (DataAccessException e) {
            throw new InvalidInputException(
                    "Database error during student registration.", e);
        }
    }

    public User login(String email, String password)
            throws InvalidInputException, RecordNotFoundException {

        if (email == null || email.trim().isEmpty()
                || password == null || password.isEmpty()) {
            throw new InvalidInputException(
                    "Email and password are required.");
        }

        String normalizedEmail =
                email.trim().toLowerCase();

        try {
            User user =
                    studentDAO.findUserByEmail(normalizedEmail);

            if (user == null) {
                throw new RecordNotFoundException(
                        "No account found for email: "
                                + normalizedEmail);
            }

            if (!user.verifyPassword(password)) {
                throw new InvalidInputException(
                        "Incorrect password.");
            }

            return user;

        } catch (DataAccessException e) {
            throw new InvalidInputException(
                    "Database error during login.", e);
        }
    }
}
