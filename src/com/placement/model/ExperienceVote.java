package com.placement.model;

import java.io.Serializable;
import java.time.LocalDateTime;

public class ExperienceVote implements Serializable {
    private static final long serialVersionUID = 1L;

    private int studentId;
    private int experienceId;
    private LocalDateTime votedAt;

    public ExperienceVote(int studentId, int experienceId) {
        this(studentId, experienceId, LocalDateTime.now());
    }

    public ExperienceVote(int studentId, int experienceId,
                          LocalDateTime votedAt) {
        this.studentId = studentId;
        this.experienceId = experienceId;
        this.votedAt = votedAt;
    }

    public int getStudentId() {
        return studentId;
    }

    public int getExperienceId() {
        return experienceId;
    }

    public LocalDateTime getVotedAt() {
        return votedAt;
    }
}