package com.placement.model;

import java.io.Serializable;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class InterviewSession implements Serializable, Comparable<InterviewSession> {
    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private int sessionId;
    private int applicationId;
    private int studentId;
    private int driveId;
    private String companyName;
    private String panelName;
    private String roomResource;
    private LocalDateTime startTime;
    private LocalDateTime endTime;

    public InterviewSession(int sessionId, int applicationId, int studentId, int driveId,
                            String companyName, String panelName, String roomResource,
                            LocalDateTime startTime, LocalDateTime endTime) {
        if (endTime.isBefore(startTime) || endTime.isEqual(startTime)) {
            throw new IllegalArgumentException("End time must be strictly after start time.");
        }
        this.sessionId = sessionId;
        this.applicationId = applicationId;
        this.studentId = studentId;
        this.driveId = driveId;
        this.companyName = companyName;
        this.panelName = panelName;
        this.roomResource = roomResource;
        this.startTime = startTime;
        this.endTime = endTime;
    }

      public boolean overlapsWith(InterviewSession other) {
        return this.startTime.isBefore(other.endTime) && other.startTime.isBefore(this.endTime);
    }

    public long getDurationMinutes() {
        return Duration.between(startTime, endTime).toMinutes();
    }

    @Override
    public int compareTo(InterviewSession other) {
        int cmp = this.startTime.compareTo(other.startTime);
        return (cmp != 0) ? cmp : Integer.compare(this.sessionId, other.sessionId);
    }

    public int getSessionId() { return sessionId; }
    public void setSessionId(int sessionId) { this.sessionId = sessionId; }

    public int getApplicationId() { return applicationId; }
    public int getStudentId() { return studentId; }
    public int getDriveId() { return driveId; }
    public String getCompanyName() { return companyName; }

    public String getPanelName() { return panelName; }
    public void setPanelName(String panelName) { this.panelName = panelName; }

    public String getRoomResource() { return roomResource; }
    public void setRoomResource(String roomResource) { this.roomResource = roomResource; }

    public LocalDateTime getStartTime() { return startTime; }
    public void setStartTime(LocalDateTime startTime) { this.startTime = startTime; }

    public LocalDateTime getEndTime() { return endTime; }
    public void setEndTime(LocalDateTime endTime) { this.endTime = endTime; }

    @Override
    public String toString() {
        return String.format("Session #%d | App #%d | Student ID: %d | %s | %s -> %s | Panel: %s | Room: %s",
                sessionId, applicationId, studentId, companyName,
                startTime.format(FMT), endTime.format(DateTimeFormatter.ofPattern("HH:mm")),
                panelName, roomResource);
    }
}