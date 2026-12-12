package com.placement.model;

/** One eligible (student, drive) pair with its score, rank and warning flags. */
public class MatchResult implements Comparable<MatchResult> {

    private final Student student;
    private final Drive drive;
    private final double compatibilityScore;   // 0 - 100
    private final String scoreBreakdown;
    private int rank;
    private boolean scheduleConflictFlag;
    private boolean oneJobBlockedFlag;

    public MatchResult(Student student, Drive drive, double compatibilityScore, String scoreBreakdown) {
        this.student = student;
        this.drive = drive;
        this.compatibilityScore = compatibilityScore;
        this.scoreBreakdown = scoreBreakdown;
    }

    public Student getStudent() { return student; }
    public Drive getDrive() { return drive; }
    public double getCompatibilityScore() { return compatibilityScore; }
    public String getScoreBreakdown() { return scoreBreakdown; }
    public int getRank() { return rank; }
    public boolean isScheduleConflictFlag() { return scheduleConflictFlag; }
    public boolean isOneJobBlockedFlag() { return oneJobBlockedFlag; }

    public void setRank(int rank) { this.rank = rank; }
    public void setScheduleConflictFlag(boolean flag) { this.scheduleConflictFlag = flag; }
    public void setOneJobBlockedFlag(boolean flag) { this.oneJobBlockedFlag = flag; }

    /** Highest score first; equal scores are ordered by student id. */
    @Override
    public int compareTo(MatchResult other) {
        int byScore = Double.compare(other.compatibilityScore, compatibilityScore);
        return byScore != 0 ? byScore : Integer.compare(student.getId(), other.student.getId());
    }
}