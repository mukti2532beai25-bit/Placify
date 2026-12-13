
package com.placement.service;

import com.placement.dao.DriveDAO;
import com.placement.enums.DriveStatus;
import com.placement.exception.DataAccessException;
import com.placement.exception.InvalidInputException;
import com.placement.exception.NotEligibleException;
import com.placement.exception.RecordNotFoundException;
import com.placement.model.Company;
import com.placement.model.Drive;
import com.placement.model.EligibilityCriteria;
import com.placement.model.Student;
import com.placement.util.DriveDeadlineComparator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.SortedSet;
import java.util.TreeSet;

public class DriveService {

    private final DriveDAO driveDAO = new DriveDAO();

    public Company addCompany(
            String name,
            String industry,
            String website,
            String headquartersLocation)
            throws InvalidInputException {

        if (name == null || name.isBlank()) {
            throw new InvalidInputException("Company name is required.");
        }

        if (industry == null || industry.isBlank()) {
            throw new InvalidInputException("Company industry is required.");
        }

        Company company = new Company(
                0,
                name.trim(),
                industry.trim(),
                website == null ? null : website.trim(),
                headquartersLocation == null ? null : headquartersLocation.trim()
        );

        try {
            driveDAO.addCompany(company);
            return company;

        } catch (DataAccessException e) {
            throw new InvalidInputException(
                    "Could not save company: " + e.getMessage(), e);
        }
    }

    public Company findCompany(int companyId)
            throws RecordNotFoundException {

        try {
            Company company = driveDAO.getCompanyById(companyId);

            if (company == null) {
                throw new RecordNotFoundException("Company", companyId);
            }

            return company;

        } catch (DataAccessException e) {
            throw new IllegalStateException(
                    "Database error while finding company.", e);
        }
    }

    public List<Company> getAllCompanies() {

        try {
            return driveDAO.getAllCompanies();

        } catch (DataAccessException e) {
            throw new IllegalStateException(
                    "Database error while loading companies.", e);
        }
    }

    public Drive createDrive(
            int companyId,
            int adminId,
            String role,
            double packageOffered,
            java.time.LocalDate deadline,
            int numberOfRounds)
            throws RecordNotFoundException, InvalidInputException {

        return createDrive(
                companyId,
                adminId,
                role,
                packageOffered,
                deadline,
                numberOfRounds,
                Collections.emptyList()
        );
    }

    public Drive createDrive(
            int companyId,
            int adminId,
            String role,
            double packageOffered,
            java.time.LocalDate deadline,
            int numberOfRounds,
            List<EligibilityCriteria> criteria)
            throws RecordNotFoundException, InvalidInputException {

        Company company = findCompany(companyId);

        if (role == null || role.isBlank()) {
            throw new InvalidInputException("Role is required.");
        }

        if (!Double.isFinite(packageOffered) || packageOffered <= 0) {
            throw new InvalidInputException("Package must be positive.");
        }

        if (numberOfRounds < 1) {
            throw new InvalidInputException(
                    "A drive needs at least one round.");
        }

        if (deadline == null ||
                deadline.isBefore(java.time.LocalDate.now())) {

            throw new InvalidInputException(
                    "Deadline must be today or a future date.");
        }

        Drive drive = new Drive(
                0,
                company,
                adminId,
                role.trim(),
                packageOffered,
                deadline,
                numberOfRounds,
                DriveStatus.UPCOMING,
                com.placement.enums.DriveType.FULL_TIME
        );

        try {
            driveDAO.addDrive(drive, criteria);
            return drive;

        } catch (DataAccessException e) {
            throw new InvalidInputException(
                    "Could not save placement drive: " + e.getMessage(), e);
        }
    }

    public Drive findDrive(int driveId)
            throws RecordNotFoundException {

        try {
            Drive drive = driveDAO.getDriveById(driveId);

            if (drive == null) {
                throw new RecordNotFoundException("Drive", driveId);
            }

            return drive;

        } catch (DataAccessException e) {
            throw new IllegalStateException(
                    "Database error while finding drive.", e);
        }
    }

    public EligibilityCriteria addEligibility(
            int driveId,
            int branchId,
            double minCgpa,
            int maxBacklogs)
            throws RecordNotFoundException, InvalidInputException {

        if (minCgpa < 0 || minCgpa > 10 || !Double.isFinite(minCgpa)) {
            throw new InvalidInputException(
                    "Minimum CGPA must be between 0 and 10.");
        }

        if (maxBacklogs < 0) {
            throw new InvalidInputException(
                    "Max backlogs cannot be negative.");
        }

        findDrive(driveId);

        EligibilityCriteria criteria = new EligibilityCriteria(
                driveId,
                branchId,
                minCgpa,
                maxBacklogs
        );

        try {
            driveDAO.saveEligibility(criteria);
            return criteria;

        } catch (DataAccessException e) {
            throw new InvalidInputException(
                    "Could not save eligibility criteria.", e);
        }
    }

    public Optional<EligibilityCriteria> getCriteria(
            int driveId,
            int branchId) {

        return getCriteriaFor(driveId)
                .stream()
                .filter(c -> c.getBranchId() == branchId)
                .findFirst();
    }

    public List<EligibilityCriteria> getCriteriaFor(int driveId) {

        try {
            return driveDAO.getEligibilityForDrive(driveId);

        } catch (DataAccessException e) {
            throw new IllegalStateException(
                    "Database error while loading eligibility criteria.", e);
        }
    }

    public void checkEligibility(
            Student student,
            Drive drive)
            throws NotEligibleException {

        if (student == null || student.getBranch() == null) {
            throw new NotEligibleException(
                    "Student has no branch assigned.");
        }

        Optional<EligibilityCriteria> rule = getCriteria(
                drive.getDriveId(),
                student.getBranch().getBranchId()
        );

        if (rule.isEmpty()) {
            throw new NotEligibleException(
                    "Branch " + student.getBranch().getBranchName()
                    + " is not eligible for drive #"
                    + drive.getDriveId() + ".");
        }

        EligibilityCriteria ec = rule.get();

        if (student.getCgpa() < ec.getMinCGPA()) {
            throw new NotEligibleException(
                    String.format(
                            "CGPA %.2f is below the required %.2f.",
                            student.getCgpa(),
                            ec.getMinCGPA()
                    )
            );
        }

        if (student.getBacklogs() > ec.getMaxBacklogs()) {
            throw new NotEligibleException(
                    "Backlogs " + student.getBacklogs()
                    + " exceed the allowed "
                    + ec.getMaxBacklogs() + ".");
        }
    }

    public boolean isEligible(Student student, Drive drive) {

        try {
            checkEligibility(student, drive);
            return true;

        } catch (NotEligibleException e) {
            return false;
        }
    }

    public List<Drive> getEligibleDrives(Student student) {

        if (student == null || student.getBranch() == null) {
            return new ArrayList<>();
        }

        try {
            return driveDAO.getEligibleDrives(
                    student.getBranch().getBranchId(),
                    student.getCgpa(),
                    student.getBacklogs()
            );

        } catch (DataAccessException e) {
            throw new IllegalStateException(
                    "Database error while loading eligible drives.", e);
        }
    }

    public SortedSet<Drive> getUpcomingDrives() {

        try {
            SortedSet<Drive> result =
                    new TreeSet<>(new DriveDeadlineComparator());

            result.addAll(
                    driveDAO.getDrivesByStatus(DriveStatus.UPCOMING)
            );

            return Collections.unmodifiableSortedSet(result);

        } catch (DataAccessException e) {
            throw new IllegalStateException(
                    "Database error while loading upcoming drives.", e);
        }
    }

    public List<Drive> getAllDrives(Comparator<Drive> order) {

        try {
            List<Drive> result = driveDAO.getAllDrives();
            result.sort(order);
            return result;

        } catch (DataAccessException e) {
            throw new IllegalStateException(
                    "Database error while loading drives.", e);
        }
    }

    public void refreshStatuses() {
        // Status and deadline filtering are performed by database queries.
    }

    public void closeDrive(int driveId)
            throws RecordNotFoundException {

        findDrive(driveId);

        try {
            driveDAO.updateDriveStatus(
                    driveId,
                    DriveStatus.CLOSED
            );

        } catch (DataAccessException e) {
            throw new IllegalStateException(
                    "Could not close drive.", e);
        }
    }
}
