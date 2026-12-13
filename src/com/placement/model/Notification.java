package com.placement.model;

import java.io.Serializable;
import java.time.LocalDateTime;

public class Notification implements Serializable {
    private static final long serialVersionUID = 1L;

    private int notificationId;
    private int driveId;
    private String message;
    private LocalDateTime dateSent;
    private String type;

    public Notification(int notificationId, int driveId,
                        String message, String type) {
        this.notificationId = notificationId;
        this.driveId = driveId;
        this.message = message;
        this.type = type;
        this.dateSent = LocalDateTime.now();
    }

    public int getNotificationId() {
        return notificationId;
    }

    public int getDriveId() {
        return driveId;
    }

    public String getMessage() {
        return message;
    }

    public LocalDateTime getDateSent() {
        return dateSent;
    }

    public String getType() {
        return type;
    }
}