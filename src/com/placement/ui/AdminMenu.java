
package com.placement.ui;

import com.placement.analytics.FunnelMatrix;
import com.placement.analytics.SimulationConfig;
import com.placement.analytics.SimulationReport;
import com.placement.analytics.WhatIfSimulatorService;
import com.placement.dao.DriveDAO;
import com.placement.dao.ExperienceDAO;
import com.placement.dao.StudentDAO;
import com.placement.enums.ApplicationStage;
import com.placement.enums.DriveStatus;
import com.placement.enums.DriveType;
import com.placement.enums.ResultStatus;
import com.placement.exception.DataAccessException;
import com.placement.exception.InvalidInputException;
import com.placement.exception.InvalidStageTransitionException;
import com.placement.exception.RecordNotFoundException;
import com.placement.model.Application;
import com.placement.model.Branch;
import com.placement.model.Company;
import com.placement.model.Drive;
import com.placement.model.EligibilityCriteria;
import com.placement.model.InterviewExperience;
import com.placement.model.MatchResult;
import com.placement.model.PlacementAdmin;
import com.placement.model.Student;
import com.placement.service.ApplicationService;
import com.placement.service.CompanyMatchingEngine;
import com.placement.service.DriveService;
import com.placement.service.InterviewSchedulerService;
import com.placement.util.FileHandler;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Scanner;
import java.util.Set;

public class AdminMenu {

    private final PlacementAdmin loggedInAdmin;
    private final Scanner scanner;

    private final DriveDAO driveDAO = new DriveDAO();
    private final StudentDAO studentDAO = new StudentDAO();

    private final ApplicationService applicationService;
    private final InterviewSchedulerService schedulerService;

    public AdminMenu(PlacementAdmin admin, Scanner scanner) {

        this.loggedInAdmin = admin;
        this.scanner = scanner;

        this.applicationService = new ApplicationService(
                new DriveService(),
                id -> null
        );

        this.schedulerService = new InterviewSchedulerService();
    }

    public void show() {

        int choice;

        do {

            System.out.println("\n========== PLACIFY ADMIN MENU ==========");

            System.out.println("1. Create Company");
            System.out.println("2. Create Placement Drive");
            System.out.println("3. Advance Application Stage");
            System.out.println("4. Declare Application Result");
            System.out.println("5. View Placement Funnel");
            System.out.println("6. Export Experiences to CSV");
            System.out.println("7. Backup Experiences");
            System.out.println("8. Placement What-If Policy Simulator");
            System.out.println("9. View Intelligent Company Matches & Rankings");
            System.out.println("10. Manage Interview Schedule");
            System.out.println("0. Logout");

            choice = readInt("Enter your choice: ");

            switch (choice) {

                case 1:
                    createCompany();
                    break;

                case 2:
                    createDrive();
                    break;

                case 3:
                    advanceApplicationStage();
                    break;

                case 4:
                    declareResult();
                    break;

                case 5:
                    viewPlacementFunnel();
                    break;

                case 6:
                    exportExperiences();
                    break;

                case 7:
                    backupExperiences();
                    break;

                case 8:
                    runWhatIfSimulator();
                    break;

                case 9:
                    viewCompanyMatches();
                    break;

                case 10:
                    new SchedulerMenu(scanner, schedulerService).show();
                    break;

                case 0:
                    System.out.println("Admin logged out successfully.");
                    break;

                default:
                    System.out.println("Invalid choice. Try again.");
            }

        } while (choice != 0);
    }

    // CREATE COMPANY

    private void createCompany() {

        System.out.println("\n========== CREATE COMPANY ==========");

        String name = readText("Enter company name: ");
        String industry = readText("Enter industry: ");
        String website = readText("Enter website: ");
        String location = readText("Enter headquarters location: ");

        if (name.isBlank() || industry.isBlank()) {
            System.out.println("Company name and industry are required.");
            return;
        }

        try {

            Company company = new Company(
                    0, name, industry, website, location
            );

            int id = driveDAO.addCompany(company);

            System.out.println("Company saved successfully in MySQL.");
            System.out.println("Company ID: " + id);

        } catch (DataAccessException e) {
            System.out.println("Could not save company: " + e.getMessage());
        }
    }

    // CREATE PLACEMENT DRIVE

    private void createDrive() {

        System.out.println("\n========== CREATE PLACEMENT DRIVE ==========");

        try {

            List<Company> companies = driveDAO.getAllCompanies();

            if (companies.isEmpty()) {
                System.out.println("Create a company before creating a drive.");
                return;
            }

            System.out.println("\nAvailable Companies:");

            for (Company company : companies) {
                System.out.println(company.getCompanyId() + ". " + company.getName());
            }

            int companyId = readInt("Enter company ID: ");

            Company company = driveDAO.getCompanyById(companyId);

            if (company == null) {
                System.out.println("Company not found.");
                return;
            }

            String role = readText("Enter job role: ");
            double packageOffered = readDouble("Enter package offered (in LPA): ");

            LocalDate deadline;

            try {
                deadline = LocalDate.parse(
                        readText("Enter application deadline (YYYY-MM-DD): ")
                );
            } catch (Exception e) {
                System.out.println("Invalid date format.");
                return;
            }

            int rounds = readInt("Enter number of rounds: ");

            System.out.println("Drive type:");
            System.out.println("1. Full-time");
            System.out.println("2. Internship");

            int typeChoice = readInt("Enter drive type: ");

            DriveType driveType;

            if (typeChoice == 1) {
                driveType = DriveType.FULL_TIME;
            } else if (typeChoice == 2) {
                driveType = DriveType.INTERNSHIP;
            } else {
                System.out.println("Invalid drive type.");
                return;
            }

            List<Branch> branches = studentDAO.getAllBranches();

            if (branches.isEmpty()) {
                System.out.println("No branches are configured in the database.");
                return;
            }

            System.out.println("\nAvailable Branches:");

            for (Branch branch : branches) {
                System.out.println(branch.getBranchId() + ". " + branch.getBranchName());
            }

            String branchInput = readText(
                    "Enter eligible branch IDs separated by commas (0 for all): "
            );

            Set<Integer> branchIds = new LinkedHashSet<>();

            try {

                if (branchInput.equals("0")) {

                    for (Branch branch : branches) {
                        branchIds.add(branch.getBranchId());
                    }

                } else {

                    for (String part : branchInput.split(",")) {
                        branchIds.add(Integer.parseInt(part.trim()));
                    }
                }

            } catch (NumberFormatException e) {
                System.out.println("Invalid branch selection. Drive creation cancelled.");
                return;
            }

            Set<Integer> validIds = new HashSet<>();

            for (Branch branch : branches) {
                validIds.add(branch.getBranchId());
            }

            if (branchIds.isEmpty() || !validIds.containsAll(branchIds)) {
                System.out.println("One or more branch IDs are invalid.");
                return;
            }

            double minCgpa = readDouble("Enter minimum CGPA: ");
            int maxBacklogs = readInt("Enter maximum allowed backlogs: ");

            if (role.isBlank()
                    || packageOffered <= 0
                    || rounds < 1
                    || deadline.isBefore(LocalDate.now())
                    || !Double.isFinite(minCgpa)
                    || minCgpa < 0
                    || minCgpa > 10
                    || maxBacklogs < 0) {

                System.out.println("Invalid drive or eligibility details.");
                return;
            }

            Drive drive = new Drive(
                    0,
                    company,
                    loggedInAdmin.getId(),
                    role,
                    packageOffered,
                    deadline,
                    rounds,
                    DriveStatus.UPCOMING,
                    driveType
            );

            List<EligibilityCriteria> criteria = new ArrayList<>();

            for (int branchId : branchIds) {
                criteria.add(
                        new EligibilityCriteria(
                                0, branchId, minCgpa, maxBacklogs
                        )
                );
            }

            int driveId = driveDAO.addDrive(drive, criteria);

            System.out.println(
                    "\nPlacement drive and eligibility criteria saved in MySQL."
            );

            System.out.println(
                    "Drive ID: " + driveId + " | Company: " + company.getName()
            );

        } catch (DataAccessException e) {
            System.out.println("Could not create placement drive: " + e.getMessage());
        }
    }

    // ADVANCE APPLICATION STAGE

    private void advanceApplicationStage() {

        System.out.println("\n========== ADVANCE APPLICATION STAGE ==========");

        int applicationId = readInt("Enter application ID: ");

        try {

            Application application =
                    applicationService.findApplication(applicationId);

            System.out.println("Current stage: " + application.getStage());

            if (application.getStage() == ApplicationStage.RESULT_DECLARED) {
                System.out.println("This application has already reached its final stage.");
                return;
            }

            if (application.getStage() == ApplicationStage.INTERVIEW_COMPLETED) {
                System.out.println("Interview completed. Use Declare Application Result.");
                return;
            }

            Application updated =
                    applicationService.advanceStage(applicationId);

            System.out.println("Application stage updated successfully in MySQL.");
            System.out.println("New stage: " + updated.getStage());

        } catch (RecordNotFoundException
                | InvalidStageTransitionException e) {

            System.out.println("Error: " + e.getMessage());

        } catch (IllegalStateException e) {
            System.out.println("Database error: " + e.getMessage());
        }
    }

    // DECLARE APPLICATION RESULT

    private void declareResult() {

        System.out.println("\n========== DECLARE RESULT ==========");

        int applicationId = readInt("Enter application ID: ");

        try {

            Application application =
                    applicationService.findApplication(applicationId);

            if (application.getStage() != ApplicationStage.INTERVIEW_COMPLETED) {
                System.out.println(
                        "A result can only be declared after INTERVIEW_COMPLETED."
                );
                System.out.println("Current stage: " + application.getStage());
                return;
            }

            System.out.println("1. OFFER");
            System.out.println("2. REJECT");

            int choice = readInt("Enter result: ");

            ResultStatus result;
            String offerType = null;

            if (choice == 1) {

                result = ResultStatus.OFFER;

                System.out.println("1. Regular");
                System.out.println("2. PPO");

                int offerChoice = readInt("Enter offer type: ");

                if (offerChoice == 1) {
                    offerType = "Regular";
                } else if (offerChoice == 2) {
                    offerType = "PPO";
                } else {
                    System.out.println("Invalid offer type.");
                    return;
                }

            } else if (choice == 2) {

                result = ResultStatus.REJECT;

            } else {

                System.out.println("Invalid result choice.");
                return;
            }

            Application updated = applicationService.declareResult(
                    applicationId, result, offerType
            );

            System.out.println("Application result saved successfully in MySQL.");
            System.out.println("Final stage: " + updated.getStage());
            System.out.println("Result: " + updated.getResult());

        } catch (RecordNotFoundException
                | InvalidStageTransitionException
                | InvalidInputException e) {

            System.out.println("Error: " + e.getMessage());

        } catch (IllegalStateException e) {
            System.out.println("Database error: " + e.getMessage());
        }
    }

    // VIEW PLACEMENT FUNNEL

    private void viewPlacementFunnel() {

        System.out.println("\n========== PLACEMENT FUNNEL ==========");

        try {

            List<Drive> drives = driveDAO.getAllDrives();
            List<Application> applications = applicationService.getAllApplications();

            if (drives.isEmpty()) {
                System.out.println("No placement drives available.");
                return;
            }

            FunnelMatrix funnel = new FunnelMatrix(drives.size());

            for (int i = 0; i < drives.size(); i++) {

                Drive drive = drives.get(i);

                for (Application application : applications) {

                    if (application.getDriveId() == drive.getDriveId()) {

                        int stageIndex = application.getStage().ordinal();

                        int currentCount = funnel.getCount(i, stageIndex);

                        funnel.setCount(i, stageIndex, currentCount + 1);
                    }
                }
            }

            funnel.displayMatrix();

        } catch (DataAccessException e) {
            System.out.println("Could not retrieve drives: " + e.getMessage());

        } catch (IllegalStateException e) {
            System.out.println("Could not retrieve applications: " + e.getMessage());
        }
    }

    // EXPORT EXPERIENCES

    private void exportExperiences() {

        System.out.println("\n========== EXPORT EXPERIENCES TO CSV ==========");

        String fileName = readText(
                "Enter CSV file name (example: experiences.csv): "
        );

        if (fileName.isBlank()) {
            System.out.println("File name cannot be empty.");
            return;
        }

        try {

            List<InterviewExperience> experiences =
                    new ExperienceDAO().findAll();

            if (experiences.isEmpty()) {
                System.out.println("No interview experiences found in MySQL.");
                return;
            }

            FileHandler.exportToCSV(experiences, fileName);

            System.out.println(
                    experiences.size() + " interview experience(s) exported successfully."
            );

            System.out.println("File: " + fileName);

        } catch (DataAccessException e) {
            System.out.println("Database error: " + e.getMessage());

        } catch (IOException e) {
            System.out.println("CSV export failed: " + e.getMessage());
        }
    }

    // BACKUP EXPERIENCES

    private void backupExperiences() {

        System.out.println("\n========== BACKUP EXPERIENCES ==========");

        String fileName = readText(
                "Enter backup file name (example: experiences.dat): "
        );

        if (fileName.isBlank()) {
            System.out.println("File name cannot be empty.");
            return;
        }

        try {

            List<InterviewExperience> experiences =
                    new ExperienceDAO().findAll();

            if (experiences.isEmpty()) {
                System.out.println("No interview experiences found in MySQL.");
                return;
            }

            FileHandler.backupData(experiences, fileName);

            System.out.println(
                    experiences.size() + " interview experience(s) backed up successfully."
            );

            System.out.println("Backup file: " + fileName);

        } catch (DataAccessException e) {
            System.out.println(
                    "Database error while retrieving experiences: " + e.getMessage()
            );

        } catch (IOException e) {
            System.out.println("Could not create backup: " + e.getMessage());
        }
    }

    // COMPANY MATCHES AND RANKINGS - MYSQL + INTERVIEW CLASHES

    private void viewCompanyMatches() {

        System.out.println("\n========== COMPANY MATCHES & RANKINGS ==========");

        try {

            List<Drive> allDrives = driveDAO.getAllDrives();
            List<Student> students = studentDAO.getAllStudents();
            List<Application> applications =
                    applicationService.getAllApplications();

            if (allDrives.isEmpty() || students.isEmpty()) {
                System.out.println("Need at least one drive and one student.");
                return;
            }

            List<EligibilityCriteria> eligibilityList = new ArrayList<>();

            for (Drive drive : allDrives) {
                eligibilityList.addAll(
                        driveDAO.getEligibilityForDrive(drive.getDriveId())
                );
            }

            CompanyMatchingEngine engine = new CompanyMatchingEngine(
                    eligibilityList,
                    applications,
                    schedulerService::getInterviewSlotsForStudent
            );

            List<Drive> drives = engine.activeDrives(allDrives);

            if (drives.isEmpty()) {
                System.out.println("No active placement drives available.");
                return;
            }

            System.out.println("Interview clash detection: ENABLED (MySQL)");

            for (Drive drive : drives) {

                System.out.println(
                        "\n" + drive.getCompany().getName()
                        + " - " + drive.getRole()
                        + " (Drive #" + drive.getDriveId() + ")"
                );

                List<MatchResult> results =
                        engine.rankStudentsForDrive(drive, students, allDrives);

                if (results.isEmpty()) {
                    System.out.println("  No eligible students.");
                }

                for (MatchResult r : results) {

                    System.out.printf(
                            "  %d. %s (ID %d) score %.2f%s%s%n     %s%n",
                            r.getRank(),
                            r.getStudent().getFullName(),
                            r.getStudent().getId(),
                            r.getCompatibilityScore(),
                            r.isScheduleConflictFlag()
                                    ? " [INTERVIEW CLASH]" : "",
                            r.isOneJobBlockedFlag()
                                    ? " [BLOCKED BY ONE-JOB POLICY]" : "",
                            r.getScoreBreakdown()
                    );
                }
            }

            System.out.println(
                    "\n--- Students eligible for more than one drive ---"
            );

            Map<Student, List<Drive>> multi =
                    engine.findMultiDriveEligibleStudents(students, drives);

            if (multi.isEmpty()) {

                System.out.println("None.");

            } else {

                multi.forEach((student, list) -> {

                    StringBuilder names = new StringBuilder();

                    for (Drive d : list) {
                        names.append(names.length() == 0 ? "" : ", ")
                                .append(d.getCompany().getName());
                    }

                    System.out.println(student.getFullName() + ": " + names);
                });
            }

        } catch (DataAccessException e) {

            System.out.println(
                    "Database error while loading matching data: " + e.getMessage()
            );

        } catch (IllegalStateException e) {

            System.out.println(
                    "Could not retrieve matching data: " + e.getMessage()
            );
        }
    }

    // INPUT HELPERS

    private int readInt(String message) {

        while (true) {

            System.out.print(message);

            try {
                return Integer.parseInt(scanner.nextLine().trim());

            } catch (NumberFormatException e) {
                System.out.println("Please enter a valid whole number.");
            }
        }
    }

    private double readDouble(String message) {

        while (true) {

            System.out.print(message);

            try {
                return Double.parseDouble(scanner.nextLine().trim());

            } catch (NumberFormatException e) {
                System.out.println("Please enter a valid number.");
            }
        }
    }

    private String readText(String message) {
        System.out.print(message);
        return scanner.nextLine().trim();
    }

    // WHAT-IF SIMULATOR

    private void runWhatIfSimulator() {

        System.out.println(
                "\n========== PLACEMENT WHAT-IF POLICY SIMULATOR =========="
        );

        try {

            List<Branch> branches = studentDAO.getAllBranches();

            if (branches.isEmpty()) {
                System.out.println("No branches are available in the database.");
                return;
            }

            System.out.println("\n--- Existing Eligibility Rules ---");

            double baselineMinCgpa =
                    readDouble("Enter existing minimum CGPA: ");

            int baselineMaxBacklogs =
                    readInt("Enter existing maximum backlogs: ");

            System.out.println("\n--- Hypothetical Eligibility Rules ---");

            double simMinCgpa =
                    readDouble("Enter hypothetical minimum CGPA: ");

            int simMaxBacklogs =
                    readInt("Enter hypothetical maximum backlogs: ");

            int openPositions =
                    readInt("Enter number of open positions: ");

            System.out.println("\n--- Available Branches ---");

            for (Branch branch : branches) {
                System.out.println(branch.getBranchId() + ". " + branch.getBranchName());
            }

            System.out.println(
                    "\nEnter 0 to include ALL branches, or branch IDs separated by commas."
            );

            String branchInput = readText("Enter branch selection: ");

            if (branchInput.isEmpty()) {
                System.out.println("Please enter 0 or at least one branch ID.");
                return;
            }

            Set<String> allowedBranches = new HashSet<>();

            if (!branchInput.equals("0")) {

                Set<Integer> validIds = new HashSet<>();

                for (Branch branch : branches) {
                    validIds.add(branch.getBranchId());
                }

                for (String id : branchInput.split(",")) {

                    int branchId = Integer.parseInt(id.trim());

                    if (!validIds.contains(branchId)) {
                        System.out.println("Invalid branch ID: " + branchId);
                        return;
                    }

                    for (Branch branch : branches) {

                        if (branch.getBranchId() == branchId) {
                            allowedBranches.add(branch.getBranchName());
                        }
                    }
                }
            }

            SimulationConfig config = new SimulationConfig(
                    baselineMinCgpa,
                    baselineMaxBacklogs,
                    simMinCgpa,
                    simMaxBacklogs,
                    allowedBranches,
                    openPositions
            );

            System.out.println(
                    "\nRunning simulation using student records from MySQL..."
            );

            SimulationReport report =
                    new WhatIfSimulatorService().runSimulation(config);

            report.displayReport();

        } catch (NumberFormatException e) {

            System.out.println(
                    "Invalid branch selection. Enter valid numeric branch IDs."
            );

        } catch (IllegalArgumentException e) {

            System.out.println(
                    "Invalid simulation settings: " + e.getMessage()
            );

        } catch (DataAccessException e) {

            System.out.println(
                    "Database error while loading branches: " + e.getMessage()
            );
        }
    }
}
