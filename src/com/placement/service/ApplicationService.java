
package com.placement.service;

import com.placement.dao.ApplicationDAO;
import com.placement.enums.ApplicationStage;
import com.placement.enums.DriveStatus;
import com.placement.enums.ResultStatus;
import com.placement.exception.DataAccessException;
import com.placement.exception.DuplicateApplicationException;
import com.placement.exception.InvalidInputException;
import com.placement.exception.InvalidStageTransitionException;
import com.placement.exception.NotEligibleException;
import com.placement.exception.RecordNotFoundException;
import com.placement.model.Application;
import com.placement.model.Drive;
import com.placement.model.Student;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

public class ApplicationService implements IApplicationService {

    private final DriveService driveService;
    private final Function<Integer, Student> studentFinder;
    private final ApplicationDAO applicationDAO;

    public ApplicationService(
            DriveService driveService,
            Function<Integer, Student> studentFinder) {

        this.driveService = driveService;
        this.studentFinder = studentFinder;
        this.applicationDAO = new ApplicationDAO();
    }

    // ------------------------------------------------------------
    // APPLY FOR A DRIVE
    // ------------------------------------------------------------

    @Override
    public Application apply(int studentId, int driveId)
            throws RecordNotFoundException,
            NotEligibleException,
            DuplicateApplicationException,
            InvalidInputException {

        Student student = studentFinder.apply(studentId);

        if (student == null) {
            throw new RecordNotFoundException(
                    "Student with ID " + studentId + " was not found.");
        }

        Drive drive = driveService.findDrive(driveId);

        if (drive.getDriveStatus() == DriveStatus.CLOSED
                || LocalDate.now().isAfter(drive.getApplicationDeadline())) {

            throw new NotEligibleException(
                    "Applications for drive #" + driveId
                    + " closed on " + drive.getApplicationDeadline() + ".");
        }

        try {
            if (applicationDAO.exists(studentId, driveId)) {
                throw new DuplicateApplicationException(
                        "Student " + studentId
                        + " has already applied to drive #" + driveId + ".");
            }

            driveService.checkEligibility(student, drive);

            int applicationId = applicationDAO.insert(
                    studentId,
                    driveId,
                    LocalDate.now());

            return findApplication(applicationId);

        } catch (DataAccessException e) {
            throw new IllegalStateException(
                    "Database error while applying for the drive.", e);
        }
    }

    // ------------------------------------------------------------
    // ADVANCE APPLICATION STAGE
    // ------------------------------------------------------------

    @Override
    public Application advanceStage(int appId)
            throws RecordNotFoundException,
            InvalidStageTransitionException {

        Application app = findApplication(appId);

        ApplicationStage current = app.getStage();

        if (current == ApplicationStage.RESULT_DECLARED) {
            throw new InvalidStageTransitionException(
                    "Application #" + appId
                    + " already has a declared result.");
        }

        if (current == ApplicationStage.INTERVIEW_COMPLETED) {
            throw new InvalidStageTransitionException(
                    "Application #" + appId
                    + " is at INTERVIEW_COMPLETED. Use declareResult().");
        }

        ApplicationStage next =
                ApplicationStage.values()[current.ordinal() + 1];

        return moveToStage(appId, next);
    }

    // ------------------------------------------------------------
    // MOVE TO A SPECIFIC STAGE
    // ------------------------------------------------------------

    @Override
    public Application moveToStage(
            int appId,
            ApplicationStage target)
            throws RecordNotFoundException,
            InvalidStageTransitionException {

        Application app = findApplication(appId);

        requireNextStage(app, target);

        try {
            applicationDAO.updateStage(appId, target);
            return findApplication(appId);

        } catch (DataAccessException e) {
            throw new IllegalStateException(
                    "Could not save application stage to database.", e);
        }
    }

    private void requireNextStage(
            Application app,
            ApplicationStage target)
            throws InvalidStageTransitionException {

        ApplicationStage current = app.getStage();

        if (target == null) {
            throw new InvalidStageTransitionException(
                    "Target stage is required.");
        }

        if (target == ApplicationStage.RESULT_DECLARED) {
            throw new InvalidStageTransitionException(
                    "Use declareResult() to declare the final result.");
        }

        if (target.ordinal() != current.ordinal() + 1) {
            throw new InvalidStageTransitionException(
                    "Cannot move from " + current + " to " + target
                    + ". Application stages must be sequential.");
        }
    }

    // ------------------------------------------------------------
    // DECLARE FINAL RESULT
    // ------------------------------------------------------------

    @Override
    public Application declareResult(
            int appId,
            ResultStatus result,
            String offerType)
            throws RecordNotFoundException,
            InvalidStageTransitionException,
            InvalidInputException {

        Application app = findApplication(appId);

        if (result == null || result == ResultStatus.PENDING) {
            throw new InvalidInputException(
                    "Result must be OFFER or REJECT.");
        }

        if (app.getStage() != ApplicationStage.INTERVIEW_COMPLETED) {
            throw new InvalidStageTransitionException(
                    "A result can only be declared after INTERVIEW_COMPLETED.");
        }

        if (result == ResultStatus.OFFER) {

            if (offerType == null
                    || (!offerType.equalsIgnoreCase("Regular")
                    && !offerType.equalsIgnoreCase("PPO"))) {

                throw new InvalidInputException(
                        "Offer type must be Regular or PPO.");
            }

            offerType = offerType.trim();

        } else {
            offerType = null;
        }

        try {
            applicationDAO.declareResult(appId, result, offerType);
            return findApplication(appId);

        } catch (DataAccessException e) {
            throw new IllegalStateException(
                    "Could not declare application result in database.", e);
        }
    }

    // ------------------------------------------------------------
    // OFFER ACCEPTANCE
    // ------------------------------------------------------------

    public void setOfferAccepted(int appId, boolean accepted) {

        try {
            applicationDAO.setOfferAccepted(appId, accepted);

        } catch (DataAccessException e) {
            throw new IllegalStateException(
                    "Could not update offer acceptance.", e);
        }
    }

    // ------------------------------------------------------------
    // DATABASE LOOKUPS
    // ------------------------------------------------------------

    public Application findApplication(int appId)
            throws RecordNotFoundException {

        try {
            Optional<Application> result =
                    applicationDAO.findById(appId);

            if (result.isEmpty()) {
                throw new RecordNotFoundException(
                        "Application with ID " + appId + " was not found.");
            }

            return result.get();

        } catch (DataAccessException e) {
            throw new IllegalStateException(
                    "Database error while finding application.", e);
        }
    }

    public List<Application> getApplicationsForStudent(int studentId) {

        try {
            return applicationDAO.findByStudent(studentId);

        } catch (DataAccessException e) {
            throw new IllegalStateException(
                    "Could not retrieve student applications.", e);
        }
    }

    public List<Application> getApplicationsForDrive(int driveId) {

        try {
            return applicationDAO.findByDrive(driveId);

        } catch (DataAccessException e) {
            throw new IllegalStateException(
                    "Could not retrieve drive applications.", e);
        }
    }

    public List<Application> getAllApplications() {

        try {
            return applicationDAO.findAll();

        } catch (DataAccessException e) {
            throw new IllegalStateException(
                    "Could not retrieve applications.", e);
        }
    }

    // ------------------------------------------------------------
    // DATABASE-BACKED PENDING APPLICATION QUEUE
    // ------------------------------------------------------------

    public List<Application> getPendingQueue() {

        List<Application> pending = new ArrayList<>();

        for (Application app : getAllApplications()) {
            if (app.getResult() == ResultStatus.PENDING) {
                pending.add(app);
            }
        }

        return pending;
    }

    public int getQueueSize() {
        return getPendingQueue().size();
    }

    public Application processNextApplication() {

        List<Application> pending = getPendingQueue();

        if (pending.isEmpty()) {
            return null;
        }

        return pending.get(0);
    }
}
