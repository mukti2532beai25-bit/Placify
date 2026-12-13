
package com.placement.service;

import com.placement.dao.InterviewSessionDAO;
import com.placement.exception.DataAccessException;
import com.placement.exception.ScheduleConflictException;
import com.placement.model.InterviewSession;
import java.time.LocalDateTime;
import java.util.List;

public class InterviewSchedulerService {

    private final InterviewSessionDAO sessionDAO;

    public InterviewSchedulerService() {
        this.sessionDAO = new InterviewSessionDAO();
    }

    public void checkConflict(InterviewSession session)
            throws ScheduleConflictException {

        List<InterviewSession> sessions;

        try {
            sessions = sessionDAO.findAll();
        } catch (DataAccessException e) {
            throw new IllegalStateException(
                    "Could not check interview conflicts: " + e.getMessage(), e);
        }

        for (InterviewSession old : sessions) {

            if (old.getSessionId() == session.getSessionId()
                    && session.getSessionId() != 0) {
                continue;
            }

            boolean overlap = session.overlapsWith(old);

            if (!overlap) {
                continue;
            }

            if (old.getStudentId() == session.getStudentId()) {
                throw new ScheduleConflictException(
                        "STUDENT_CLASH",
                        "Student already has an interview at this time."
                );
            }

            if (old.getPanelName().equalsIgnoreCase(session.getPanelName())) {
                throw new ScheduleConflictException(
                        "PANEL_CLASH",
                        "Panel " + session.getPanelName() + " is busy."
                );
            }

            if (old.getRoomResource().equalsIgnoreCase(session.getRoomResource())) {
                throw new ScheduleConflictException(
                        "ROOM_CLASH",
                        "Room " + session.getRoomResource() + " is occupied."
                );
            }
        }
    }

    public synchronized InterviewSession book(InterviewSession session)
            throws ScheduleConflictException {

        checkConflict(session);

        try {
            return sessionDAO.save(session);
        } catch (DataAccessException e) {
            throw new IllegalStateException(
                    "Could not save interview session: " + e.getMessage(), e);
        }
    }

    public InterviewSession findNextFreeSlot(
            InterviewSession request, long minutes) {

        if (minutes <= 0) {
            throw new IllegalArgumentException(
                    "Interview duration must be greater than zero.");
        }

        LocalDateTime time = request.getStartTime();

        while (true) {

            InterviewSession test = new InterviewSession(
                    0,
                    request.getApplicationId(),
                    request.getStudentId(),
                    request.getDriveId(),
                    request.getCompanyName(),
                    request.getPanelName(),
                    request.getRoomResource(),
                    time,
                    time.plusMinutes(minutes)
            );

            try {
                checkConflict(test);
                return test;

            } catch (ScheduleConflictException e) {
                time = time.plusMinutes(30);
            }
        }
    }

    public List<InterviewSession> getAllSessions() {

        try {
            return sessionDAO.findAll();
        } catch (DataAccessException e) {
            throw new IllegalStateException(
                    "Could not retrieve interview timetable: " + e.getMessage(), e);
        }
    }

public List<CompanyMatchingEngine.InterviewSlot> getInterviewSlotsForStudent(
        int studentId) {

    List<InterviewSession> sessions = getAllSessions();

    List<CompanyMatchingEngine.InterviewSlot> slots = new java.util.ArrayList<>();

    for (InterviewSession session : sessions) {

        if (session.getStudentId() == studentId) {

            slots.add(new CompanyMatchingEngine.InterviewSlot(
                    session.getDriveId(),
                    session.getStartTime(),
                    session.getEndTime()
            ));
        }
    }

    return slots;
}

}
