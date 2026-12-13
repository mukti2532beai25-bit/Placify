CREATE DATABASE IF NOT EXISTS placement_portal;
USE placement_portal;

-- 1. USER_ACCOUNT (Supertype of STUDENT and PLACEMENT_ADMIN)
CREATE TABLE USER_ACCOUNT (
    UserID INT AUTO_INCREMENT PRIMARY KEY,
    Email VARCHAR(150) NOT NULL UNIQUE,
    PasswordHash VARCHAR(255) NOT NULL,
    UserType ENUM('Student', 'Admin') NOT NULL,
    CreatedAt DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 2. BRANCH
CREATE TABLE BRANCH (
    BranchID INT AUTO_INCREMENT PRIMARY KEY,
    BranchName VARCHAR(100) NOT NULL UNIQUE,
    Department VARCHAR(100) NOT NULL
);

-- 3. STUDENT
CREATE TABLE STUDENT (
    StudentID INT PRIMARY KEY,
    FirstName VARCHAR(50) NOT NULL,
    LastName VARCHAR(50) NOT NULL,
    CGPA DECIMAL(4,2) NOT NULL,
    Backlogs INT NOT NULL DEFAULT 0,
    DateOfBirth DATE NOT NULL,
    GraduationBatch YEAR NOT NULL,
    BranchID INT NOT NULL,
    CONSTRAINT chk_student_cgpa CHECK (CGPA BETWEEN 0 AND 10),
    CONSTRAINT chk_student_backlogs CHECK (Backlogs >= 0),
    CONSTRAINT fk_student_user FOREIGN KEY (StudentID)
        REFERENCES USER_ACCOUNT(UserID)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT fk_student_branch FOREIGN KEY (BranchID)
        REFERENCES BRANCH(BranchID)
        ON UPDATE CASCADE ON DELETE RESTRICT
);
CREATE TABLE IF NOT EXISTS INTERVIEW_SESSION (
    SessionID INT NOT NULL AUTO_INCREMENT,
    ApplicationID INT NOT NULL,
    PanelName VARCHAR(100) NOT NULL,
    RoomResource VARCHAR(100) NOT NULL,
    StartTime DATETIME NOT NULL,
    EndTime DATETIME NOT NULL,

    PRIMARY KEY (SessionID),

    KEY idx_interview_application (ApplicationID),
    KEY idx_interview_time (StartTime, EndTime),
    KEY idx_interview_panel (PanelName),
    KEY idx_interview_room (RoomResource),

    CONSTRAINT fk_interview_application
        FOREIGN KEY (ApplicationID)
        REFERENCES APPLICATION(ApplicationID)
        ON DELETE RESTRICT
        ON UPDATE CASCADE,

    CONSTRAINT chk_interview_time
        CHECK (EndTime > StartTime)
) ENGINE=InnoDB;

-- 4. STUDENT_PHONE (Multivalued phones)
CREATE TABLE STUDENT_PHONE (
    StudentID INT NOT NULL,
    Phone VARCHAR(20) NOT NULL,
    PRIMARY KEY (StudentID, Phone),
    FOREIGN KEY (StudentID) REFERENCES STUDENT(StudentID)
        ON UPDATE CASCADE ON DELETE CASCADE
);

-- 5. COMPANY
CREATE TABLE COMPANY (
    CompanyID INT AUTO_INCREMENT PRIMARY KEY,
    Name VARCHAR(150) NOT NULL UNIQUE,
    Industry VARCHAR(100) NOT NULL,
    Website VARCHAR(255),
    HeadquartersLocation VARCHAR(150)
);

-- 6. PLACEMENT_ADMIN
CREATE TABLE PLACEMENT_ADMIN (
    AdminID INT PRIMARY KEY,
    Name VARCHAR(100) NOT NULL,
    Designation VARCHAR(100) NOT NULL,
    Phone VARCHAR(20) NOT NULL,
    Extension VARCHAR(10),
    CONSTRAINT fk_admin_user FOREIGN KEY (AdminID)
        REFERENCES USER_ACCOUNT(UserID)
        ON UPDATE CASCADE ON DELETE CASCADE
);

-- 7. DRIVE
CREATE TABLE DRIVE (
    DriveID INT AUTO_INCREMENT PRIMARY KEY,
    CompanyID INT NOT NULL,
    AdminID INT NOT NULL,
    Role VARCHAR(120) NOT NULL,
    PackageOffered DECIMAL(10,2) NOT NULL,
    ApplicationDeadline DATETIME NOT NULL,
    NumberOfRounds INT NOT NULL,
    DriveType ENUM('Full-time', 'Internship') NOT NULL,
    DriveYear YEAR NOT NULL,
    HiringCycle ENUM('Pre-Placement', 'Main', 'Late') NOT NULL DEFAULT 'Main',
    Location VARCHAR(150),
    JoiningDate DATE,
    Status ENUM('Upcoming', 'Ongoing', 'Closed') NOT NULL DEFAULT 'Upcoming',
    CONSTRAINT chk_drive_package CHECK (PackageOffered >= 0),
    CONSTRAINT chk_drive_rounds CHECK (NumberOfRounds >= 1),
    FOREIGN KEY (CompanyID) REFERENCES COMPANY(CompanyID)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    FOREIGN KEY (AdminID) REFERENCES PLACEMENT_ADMIN(AdminID)
        ON UPDATE CASCADE ON DELETE RESTRICT
);

-- 8. ELIGIBILITY_CRITERIA (Weak entity)
CREATE TABLE ELIGIBILITY_CRITERIA (
    DriveID INT NOT NULL,
    BranchID INT NOT NULL,
    MinCGPA DECIMAL(4,2) NOT NULL,
    MaxBacklogs INT NOT NULL DEFAULT 0,
    PRIMARY KEY (DriveID, BranchID),
    CONSTRAINT chk_eligibility_cgpa CHECK (MinCGPA BETWEEN 0 AND 10),
    CONSTRAINT chk_eligibility_backlogs CHECK (MaxBacklogs >= 0),
    FOREIGN KEY (DriveID) REFERENCES DRIVE(DriveID)
        ON UPDATE CASCADE ON DELETE CASCADE,
    CONSTRAINT fk_eligibility_branch FOREIGN KEY (BranchID)
        REFERENCES BRANCH(BranchID)
        ON UPDATE CASCADE ON DELETE RESTRICT
);

-- 9. APPLICATION (Associative entity)
CREATE TABLE APPLICATION (
    ApplicationID INT AUTO_INCREMENT PRIMARY KEY,
    StudentID INT NOT NULL,
    DriveID INT NOT NULL,
    AppliedDate DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CurrentStage ENUM(
        'Applied', 'Shortlisted', 'Interview Scheduled',
        'Interview Completed', 'Result Declared'
    ) NOT NULL DEFAULT 'Applied',
    Result ENUM('Pending', 'Offer', 'Reject') NOT NULL DEFAULT 'Pending',
    OfferAccepted BOOLEAN NULL,
    OfferType ENUM('Regular', 'PPO') NULL,
    CONSTRAINT uq_student_drive UNIQUE (StudentID, DriveID),
    CONSTRAINT chk_result_stage CHECK (
        (CurrentStage = 'Result Declared' AND Result <> 'Pending')
        OR (CurrentStage <> 'Result Declared' AND Result = 'Pending')
    ),
    CONSTRAINT chk_offer_fields CHECK (
        (Result = 'Offer' AND OfferType IS NOT NULL)
        OR (Result <> 'Offer' AND OfferAccepted IS NULL AND OfferType IS NULL)
    ),
    FOREIGN KEY (StudentID) REFERENCES STUDENT(StudentID)
        ON UPDATE CASCADE ON DELETE RESTRICT,
    FOREIGN KEY (DriveID) REFERENCES DRIVE(DriveID)
        ON UPDATE CASCADE ON DELETE RESTRICT
);

-- 10. INTERVIEW_EXPERIENCE
CREATE TABLE INTERVIEW_EXPERIENCE (
    ExperienceID INT AUTO_INCREMENT PRIMARY KEY,
    StudentID INT NOT NULL,
    DriveID INT NOT NULL,
    OverallDifficulty ENUM('Easy', 'Medium', 'Hard') NOT NULL,
    Tips TEXT,
    IsAnonymous BOOLEAN NOT NULL DEFAULT FALSE,
    ModerationStatus ENUM('Pending', 'Approved', 'Rejected') NOT NULL DEFAULT 'Pending',
    DatePosted DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_experience_drive (DriveID),
    CONSTRAINT fk_experience_application FOREIGN KEY (StudentID, DriveID)
        REFERENCES APPLICATION(StudentID, DriveID)
        ON UPDATE CASCADE ON DELETE RESTRICT
);

-- 11. ROUND_DETAIL (Weak entity)
CREATE TABLE ROUND_DETAIL (
    ExperienceID INT NOT NULL,
    RoundNumber INT NOT NULL,
    RoundType ENUM('Technical', 'HR', 'Coding', 'Group Discussion', 'Aptitude') NOT NULL,
    RoundMode ENUM('Online', 'Offline') NOT NULL DEFAULT 'Online',
    DurationMinutes INT NULL,
    QuestionsAsked TEXT NOT NULL,
    RoundDifficulty ENUM('Easy', 'Medium', 'Hard') NOT NULL,
    PRIMARY KEY (ExperienceID, RoundNumber),
    CONSTRAINT chk_round_number CHECK (RoundNumber >= 1),
    CONSTRAINT chk_round_duration CHECK (DurationMinutes IS NULL OR DurationMinutes > 0),
    FOREIGN KEY (ExperienceID) REFERENCES INTERVIEW_EXPERIENCE(ExperienceID)
        ON UPDATE CASCADE ON DELETE CASCADE
);

-- 12. TOPIC_TAG
CREATE TABLE TOPIC_TAG (
    TagID INT AUTO_INCREMENT PRIMARY KEY,
    TagName VARCHAR(100) NOT NULL UNIQUE
);

-- 13. ROUND_TOPIC (Junction table)
CREATE TABLE ROUND_TOPIC (
    ExperienceID INT NOT NULL,
    RoundNumber INT NOT NULL,
    TagID INT NOT NULL,
    PRIMARY KEY (ExperienceID, RoundNumber, TagID),
    FOREIGN KEY (ExperienceID, RoundNumber)
        REFERENCES ROUND_DETAIL(ExperienceID, RoundNumber)
        ON UPDATE CASCADE ON DELETE CASCADE,
    FOREIGN KEY (TagID) REFERENCES TOPIC_TAG(TagID)
        ON UPDATE CASCADE ON DELETE RESTRICT
);

-- 14. NOTIFICATION
CREATE TABLE NOTIFICATION (
    NotificationID INT AUTO_INCREMENT PRIMARY KEY,
    DriveID INT NOT NULL,
    Message TEXT NOT NULL,
    DateSent DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    Type ENUM('NewDrive', 'DeadlineReminder', 'StageUpdate') NOT NULL,
    FOREIGN KEY (DriveID) REFERENCES DRIVE(DriveID)
        ON UPDATE CASCADE ON DELETE RESTRICT
);

-- 15. STUDENT_NOTIFICATION (Junction table)
CREATE TABLE STUDENT_NOTIFICATION (
    StudentID INT NOT NULL,
    NotificationID INT NOT NULL,
    ReadStatus BOOLEAN NOT NULL DEFAULT FALSE,
    DateReceived DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (StudentID, NotificationID),
    FOREIGN KEY (StudentID) REFERENCES STUDENT(StudentID)
        ON UPDATE CASCADE ON DELETE CASCADE,
    FOREIGN KEY (NotificationID) REFERENCES NOTIFICATION(NotificationID)
        ON UPDATE CASCADE ON DELETE CASCADE
);

-- 16. EXPERIENCE_VOTE (Helpful votes)
CREATE TABLE EXPERIENCE_VOTE (
    StudentID INT NOT NULL,
    ExperienceID INT NOT NULL,
    VotedAt DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (StudentID, ExperienceID),
    FOREIGN KEY (StudentID) REFERENCES STUDENT(StudentID)
        ON UPDATE CASCADE ON DELETE CASCADE,
    FOREIGN KEY (ExperienceID) REFERENCES INTERVIEW_EXPERIENCE(ExperienceID)
        ON UPDATE CASCADE ON DELETE CASCADE
);

-- =====================================================================
-- SAMPLE DATA INSERTS (Matches DataStore seed records)
-- =====================================================================

INSERT INTO USER_ACCOUNT (UserID, Email, PasswordHash, UserType, CreatedAt) VALUES
(1, 'aarav.singh@college.edu', 'pass123', 'Student', '2026-07-01 09:00:00'),
(2, 'simran.kaur@college.edu', 'pass123', 'Student', '2026-07-01 09:05:00'),
(3, 'harpreet.gill@college.edu', 'pass123', 'Student', '2026-07-01 09:10:00'),
(4, 'priya.nair@college.edu', 'pass123', 'Student', '2026-07-01 09:15:00'),
(5, 'rahul.verma@college.edu', 'pass123', 'Student', '2026-07-01 09:20:00'),
(6, 'kavita.malhotra@college.edu', 'admin123', 'Admin', '2026-06-20 10:00:00'),
(7, 'rohit.sharma@college.edu', 'admin123', 'Admin', '2026-06-20 10:05:00');

INSERT INTO BRANCH (BranchID, BranchName, Department) VALUES
(1, 'CSE', 'Computer Science'),
(2, 'IT', 'Computer Science'),
(3, 'ECE', 'Electronics'),
(4, 'ME', 'Mechanical');

INSERT INTO STUDENT (StudentID, FirstName, LastName, CGPA, Backlogs, DateOfBirth, GraduationBatch, BranchID) VALUES
(1, 'Aarav', 'Singh', 8.70, 0, '2005-03-14', 2027, 1),
(2, 'Simran', 'Kaur', 8.20, 0, '2004-09-18', 2027, 2),
(3, 'Harpreet', 'Gill', 7.40, 1, '2005-07-21', 2027, 1),
(4, 'Priya', 'Nair', 7.90, 0, '2004-11-02', 2027, 3),
(5, 'Rahul', 'Verma', 6.80, 2, '2005-01-30', 2027, 4);

INSERT INTO STUDENT_PHONE (StudentID, Phone) VALUES
(1, '9812300001'),
(1, '9812300011'),
(2, '9812300002'),
(3, '9812300003'),
(4, '9812300004'),
(5, '9812300005');

INSERT INTO COMPANY (CompanyID, Name, Industry, Website, HeadquartersLocation) VALUES
(1, 'TechNova Solutions', 'Information Technology', 'https://www.technova.example.com', 'Bengaluru'),
(2, 'DataBridge Systems', 'Data Analytics', 'https://www.databridge.example.com', 'Hyderabad'),
(3, 'CloudPeak Technologies', 'Cloud Services', 'https://www.cloudpeak.example.com', 'Pune');

INSERT INTO PLACEMENT_ADMIN (AdminID, Name, Designation, Phone, Extension) VALUES
(6, 'Dr. Kavita Malhotra', 'Placement Head', '9876500011', '101'),
(7, 'Rohit Sharma', 'Placement Officer', '9876500012', NULL);

INSERT INTO DRIVE (DriveID, CompanyID, AdminID, Role, PackageOffered, ApplicationDeadline, NumberOfRounds, DriveType, DriveYear, HiringCycle, Location, JoiningDate, Status) VALUES
(1, 1, 6, 'Software Engineer', 900000.00, '2026-08-25 17:00:00', 3, 'Full-time', 2026, 'Main', 'Bengaluru', '2027-07-01', 'Closed'),
(2, 2, 7, 'Data Analyst', 700000.00, '2026-09-02 17:00:00', 2, 'Full-time', 2026, 'Main', 'Hyderabad', '2027-07-15', 'Closed'),
(3, 3, 6, 'Cloud Support Intern', 30000.00, '2026-11-10 17:00:00', 3, 'Internship', 2026, 'Late', 'Pune', NULL, 'Upcoming');

INSERT INTO ELIGIBILITY_CRITERIA (DriveID, BranchID, MinCGPA, MaxBacklogs) VALUES
(1, 1, 7.50, 0),
(1, 2, 7.50, 0),
(1, 3, 7.50, 0),
(2, 1, 7.00, 1),
(2, 2, 7.00, 1),
(3, 1, 6.50, 2),
(3, 2, 6.50, 2),
(3, 3, 6.50, 2),
(3, 4, 6.50, 2);

INSERT INTO APPLICATION (ApplicationID, StudentID, DriveID, AppliedDate, CurrentStage, Result, OfferAccepted, OfferType) VALUES
(1, 1, 1, '2026-08-12 10:15:00', 'Result Declared', 'Offer', TRUE, 'Regular'),
(2, 2, 1, '2026-08-13 11:40:00', 'Result Declared', 'Reject', NULL, NULL),
(3, 4, 1, '2026-08-14 09:05:00', 'Result Declared', 'Reject', NULL, NULL),
(4, 2, 2, '2026-08-25 14:20:00', 'Result Declared', 'Offer', TRUE, 'Regular'),
(5, 3, 2, '2026-08-26 16:10:00', 'Result Declared', 'Reject', NULL, NULL),
(6, 1, 3, '2026-10-08 12:00:00', 'Applied', 'Pending', NULL, NULL),
(7, 4, 3, '2026-10-09 10:30:00', 'Shortlisted', 'Pending', NULL, NULL),
(8, 5, 3, '2026-10-10 15:45:00', 'Applied', 'Pending', NULL, NULL);

INSERT INTO INTERVIEW_EXPERIENCE (ExperienceID, StudentID, DriveID, OverallDifficulty, Tips, IsAnonymous, ModerationStatus, DatePosted) VALUES
(1, 1, 1, 'Hard', 'Practise linked list and SQL problems.', FALSE, 'Approved', '2026-09-10 18:00:00'),
(2, 2, 2, 'Medium', 'Revise joins and aggregate functions.', TRUE, 'Approved', '2026-09-18 12:30:00'),
(3, 2, 1, 'Hard', 'The online test is time-bound; practise under a timer.', FALSE, 'Pending', '2026-09-12 20:00:00'),
(4, 3, 2, 'Medium', 'Keep answers short and clear.', FALSE, 'Approved', '2026-09-20 09:45:00');

INSERT INTO ROUND_DETAIL (ExperienceID, RoundNumber, RoundType, RoundMode, DurationMinutes, QuestionsAsked, RoundDifficulty) VALUES
(1, 1, 'Aptitude', 'Online', 90, 'Quantitative and logical reasoning plus two coding problems', 'Medium'),
(1, 2, 'Technical', 'Online', 60, 'Reverse a linked list; primary key versus unique key', 'Hard'),
(1, 3, 'HR', 'Offline', 30, 'Team conflict and salary expectations', 'Easy'),
(2, 1, 'Technical', 'Online', 45, 'Second highest salary query; library database design', 'Medium'),
(2, 2, 'HR', 'Online', 25, 'Career goals and teamwork', 'Easy'),
(3, 1, 'Coding', 'Online', 90, 'Two hard graph problems under a time limit', 'Hard'),
(3, 2, 'Technical', 'Online', 50, 'Deadlock and its prevention; SQL joins', 'Hard'),
(4, 1, 'Technical', 'Online', 40, 'Normalization up to BCNF; indexing', 'Medium');

INSERT INTO TOPIC_TAG (TagID, TagName) VALUES
(1, 'DSA'),
(2, 'DBMS'),
(3, 'SQL'),
(4, 'Operating Systems'),
(5, 'HR and Behavioural');

INSERT INTO ROUND_TOPIC (ExperienceID, RoundNumber, TagID) VALUES
(1, 1, 1),
(1, 2, 1),
(1, 2, 2),
(1, 3, 5),
(2, 1, 3),
(2, 1, 2),
(2, 2, 5),
(3, 1, 1),
(3, 2, 4),
(3, 2, 3),
(4, 1, 2);

INSERT INTO NOTIFICATION (NotificationID, DriveID, Message, DateSent, Type) VALUES
(1, 1, 'New drive: TechNova Solutions, Software Engineer', '2026-08-10 09:00:00', 'NewDrive'),
(2, 1, 'Application deadline for the TechNova drive is approaching', '2026-08-24 09:00:00', 'DeadlineReminder'),
(3, 3, 'New drive: CloudPeak Technologies, Cloud Support Intern', '2026-10-05 09:00:00', 'NewDrive'),
(4, 3, 'Shortlist declared for the CloudPeak drive', '2026-10-25 11:00:00', 'StageUpdate');

INSERT INTO STUDENT_NOTIFICATION (StudentID, NotificationID, ReadStatus, DateReceived) VALUES
(1, 1, TRUE, '2026-08-10 09:01:00'),
(2, 1, TRUE, '2026-08-10 09:01:00'),
(4, 1, FALSE, '2026-08-10 09:01:00'),
(1, 2, TRUE, '2026-08-24 09:01:00'),
(1, 3, TRUE, '2026-10-05 09:01:00'),
(4, 3, TRUE, '2026-10-05 09:01:00'),
(5, 3, FALSE, '2026-10-05 09:01:00'),
(4, 4, FALSE, '2026-10-25 11:01:00');

INSERT INTO EXPERIENCE_VOTE (StudentID, ExperienceID, VotedAt) VALUES
(2, 1, '2026-09-11 10:00:00'),
(3, 1, '2026-09-11 11:30:00'),
(4, 1, '2026-09-12 09:15:00'),
(1, 2, '2026-09-19 08:45:00'),
(3, 2, '2026-09-19 14:20:00'),
(1, 4, '2026-09-21 16:10:00');

