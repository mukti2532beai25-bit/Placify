
package com.placement.model;

import com.placement.enums.DriveStatus;
import com.placement.enums.DriveType;

import java.io.Serializable;
import java.time.LocalDate;

public class Drive implements Serializable {

    private static final long serialVersionUID = 1L;

    private int driveId;
    private Company company;
    private int adminId;
    private String role;
    private double packageOffered;

    private LocalDate driveAnnouncedDate;
    private LocalDate applicationDeadline;
    private LocalDate joiningDate;

    private int numberOfRounds;
    private DriveStatus driveStatus;
    private DriveType driveType;

    // Fields matching the MySQL DRIVE table.
    private int driveYear;
    private String hiringCycle;
    private String location;

    // Existing constructor: defaults to full-time.
    public Drive(int driveId, Company company, int adminId,
                 String role, double packageOffered,
                 LocalDate applicationDeadline,
                 int numberOfRounds, DriveStatus driveStatus) {

        this(driveId, company, adminId, role, packageOffered,
                LocalDate.now(), applicationDeadline, null,
                numberOfRounds, driveStatus, DriveType.FULL_TIME,
                LocalDate.now().getYear(), null, null);
    }

    // Existing constructor with drive type.
    public Drive(int driveId, Company company, int adminId,
                 String role, double packageOffered,
                 LocalDate applicationDeadline,
                 int numberOfRounds, DriveStatus driveStatus,
                 DriveType driveType) {

        this(driveId, company, adminId, role, packageOffered,
                LocalDate.now(), applicationDeadline, null,
                numberOfRounds, driveStatus, driveType,
                LocalDate.now().getYear(), null, null);
    }

    // Existing full constructor retained for compatibility.
    public Drive(int driveId, Company company, int adminId,
                 String role, double packageOffered,
                 LocalDate driveAnnouncedDate,
                 LocalDate applicationDeadline,
                 LocalDate driveDate,
                 int numberOfRounds,
                 DriveStatus driveStatus,
                 DriveType driveType) {

        this(driveId, company, adminId, role, packageOffered,
                driveAnnouncedDate, applicationDeadline, driveDate,
                numberOfRounds, driveStatus, driveType,
                LocalDate.now().getYear(), null, null);
    }

    // Full constructor matching the database-backed model.
    public Drive(int driveId, Company company, int adminId,
                 String role, double packageOffered,
                 LocalDate driveAnnouncedDate,
                 LocalDate applicationDeadline,
                 LocalDate joiningDate,
                 int numberOfRounds,
                 DriveStatus driveStatus,
                 DriveType driveType,
                 int driveYear,
                 String hiringCycle,
                 String location) {

        this.driveId = driveId;
        this.company = company;
        this.adminId = adminId;
        this.role = role;
        this.packageOffered = packageOffered;
        this.driveAnnouncedDate = driveAnnouncedDate;
        this.applicationDeadline = applicationDeadline;
        this.joiningDate = joiningDate;
        this.numberOfRounds = numberOfRounds;
        this.driveStatus = driveStatus;
        this.driveType = driveType;
        this.driveYear = driveYear;
        this.hiringCycle = hiringCycle;
        this.location = location;
    }

    // Getters

    public int getDriveId() {
        return driveId;
    }

    public Company getCompany() {
        return company;
    }

    public int getAdminId() {
        return adminId;
    }

    public String getRole() {
        return role;
    }

    public double getPackageOffered() {
        return packageOffered;
    }

    public LocalDate getDriveAnnouncedDate() {
        return driveAnnouncedDate;
    }

    public LocalDate getApplicationDeadline() {
        return applicationDeadline;
    }

    public LocalDate getJoiningDate() {
        return joiningDate;
    }

    // Compatibility getter for older code.
    public LocalDate getDriveDate() {
        return joiningDate;
    }

    public int getNumberOfRounds() {
        return numberOfRounds;
    }

    public DriveStatus getDriveStatus() {
        return driveStatus;
    }

    public DriveType getDriveType() {
        return driveType;
    }

    public int getDriveYear() {
        return driveYear;
    }

    public String getHiringCycle() {
        return hiringCycle;
    }

    public String getLocation() {
        return location;
    }

    // Setters

    public void setDriveId(int driveId) {
        this.driveId = driveId;
    }

    public void setCompany(Company company) {
        this.company = company;
    }

    public void setAdminId(int adminId) {
        this.adminId = adminId;
    }

    public void setRole(String role) {
        this.role = role;
    }

    public void setPackageOffered(double packageOffered) {
        this.packageOffered = packageOffered;
    }

    public void setDriveAnnouncedDate(LocalDate driveAnnouncedDate) {
        this.driveAnnouncedDate = driveAnnouncedDate;
    }

    public void setApplicationDeadline(LocalDate applicationDeadline) {
        this.applicationDeadline = applicationDeadline;
    }

    public void setJoiningDate(LocalDate joiningDate) {
        this.joiningDate = joiningDate;
    }

    // Compatibility setter for older code.
    public void setDriveDate(LocalDate driveDate) {
        this.joiningDate = driveDate;
    }

    public void setNumberOfRounds(int numberOfRounds) {
        this.numberOfRounds = numberOfRounds;
    }

    public void setDriveStatus(DriveStatus driveStatus) {
        this.driveStatus = driveStatus;
    }

    public void setDriveType(DriveType driveType) {
        this.driveType = driveType;
    }

    public void setDriveYear(int driveYear) {
        this.driveYear = driveYear;
    }

    public void setHiringCycle(String hiringCycle) {
        this.hiringCycle = hiringCycle;
    }

    public void setLocation(String location) {
        this.location = location;
    }

    @Override
    public String toString() {
        return String.format(
                "Drive #%d | %s | %s | %.1f LPA | Deadline %s | %d rounds | %s | %s",
                driveId,
                company == null ? "Unknown Company" : company.getName(),
                role,
                packageOffered,
                applicationDeadline,
                numberOfRounds,
                driveType,
                driveStatus
        );
    }
}
