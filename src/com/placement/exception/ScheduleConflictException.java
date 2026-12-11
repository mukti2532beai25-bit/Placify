package com.placement.exception;

public class ScheduleConflictException extends Exception {
    private static final long serialVersionUID = 1L;

    private final String conflictType; 
    public ScheduleConflictException(String conflictType, String message) {
        super(message);
        this.conflictType = conflictType;
    }

    public String getConflictType() {
        return conflictType;
    }

    @Override
    public String toString() {
        return "[" + conflictType + "] " + getMessage();
    }
}