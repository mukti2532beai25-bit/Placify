package com.placement.model;

import java.io.Serializable;
import java.time.LocalDateTime;

public class StudentNotification implements Serializable {
    private static final long serialVersionUID = 1L;

    private int studentId;
    private int notificationId;
    private boolean readStatus;
    private LocalDateTime dateReceived;

    public StudentNotification(int studentId, int notificationId) {
        this.studentId = studentId;
        this.notificationId = notificationId;
        this.readStatus = false;
        this.dateReceived = LocalDateTime.now();
    }

    public int getStudentId() {
        return studentId;
    }

    public int getNotificationId() {
        return notificationId;
    }

    public boolean isReadStatus() {
        return readStatus;
    }

    public void setReadStatus(boolean readStatus) {
        this.readStatus = readStatus;
    }

    public LocalDateTime getDateReceived() {
        return dateReceived;
    }
}