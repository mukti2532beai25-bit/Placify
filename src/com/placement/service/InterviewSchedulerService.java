package com.placement.service;

import com.placement.exception.ScheduleConflictException;
import com.placement.model.InterviewSession;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class InterviewSchedulerService {
    private final List<InterviewSession> sessions = new ArrayList<>();
    private int nextId = 1;

  
    public void checkConflict(InterviewSession s) throws ScheduleConflictException {
        for (InterviewSession old : sessions) {
            boolean overlap = s.getStartTime().isBefore(old.getEndTime())
                           && old.getStartTime().isBefore(s.getEndTime());
            if (!overlap) continue;

            if (old.getStudentId() == s.getStudentId())
                throw new ScheduleConflictException("STUDENT_CLASH", "Student already has an interview at this time.");
            if (old.getPanelName().equalsIgnoreCase(s.getPanelName()))
                throw new ScheduleConflictException("PANEL_CLASH", "Panel " + s.getPanelName() + " is busy.");
            if (old.getRoomResource().equalsIgnoreCase(s.getRoomResource()))
                throw new ScheduleConflictException("ROOM_CLASH", "Room " + s.getRoomResource() + " is occupied.");
        }
    }

  
    public synchronized InterviewSession book(InterviewSession s) throws ScheduleConflictException {
        checkConflict(s);
        s.setSessionId(nextId++);
        sessions.add(s);
        Collections.sort(sessions);
        return s;
    }

   
    public InterviewSession findNextFreeSlot(InterviewSession req, long mins) {
        LocalDateTime time = req.getStartTime();
        while (true) {
            InterviewSession test = new InterviewSession(
                    0, req.getApplicationId(), req.getStudentId(), req.getDriveId(),
                    req.getCompanyName(), req.getPanelName(), req.getRoomResource(),
                    time, time.plusMinutes(mins));
            try {
                checkConflict(test);
                return test;
            } catch (ScheduleConflictException e) {
                time = time.plusMinutes(30);
            }
        }
    }

    public List<InterviewSession> getAllSessions() {
        return sessions;
    }
}