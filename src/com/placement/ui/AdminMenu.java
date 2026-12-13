package com.placement.ui;

import com.placement.analytics.FunnelMatrix;
import com.placement.analytics.SimulationConfig;
import com.placement.analytics.SimulationReport;
import com.placement.analytics.WhatIfSimulatorService;
import com.placement.enums.ApplicationStage;
import com.placement.enums.DriveStatus;
import com.placement.enums.DriveType;
import com.placement.enums.ResultStatus;
import com.placement.model.Application;
import com.placement.model.Branch;
import com.placement.model.Company;
import com.placement.model.Drive;
import com.placement.model.EligibilityCriteria;
import com.placement.model.PlacementAdmin;
import com.placement.model.MatchResult;
import com.placement.model.Student;
import com.placement.repository.DataStore;
import com.placement.service.CompanyMatchingEngine;
import com.placement.util.FileHandler;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Scanner;
import java.util.Set;
import com.placement.service.AnalyticsService;
import com.placement.exception.DataAccessException;

public class AdminMenu {

    private final PlacementAdmin loggedInAdmin;
    private final Scanner scanner;

    public AdminMenu(PlacementAdmin admin, Scanner scanner) {
        this.loggedInAdmin = admin;
        this.scanner = scanner;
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
                case 0:
                    System.out.println("Admin logged out successfully.");
                    break;

                default:
                    System.out.println("Invalid choice. Try again.");
            }

        } while (choice != 0);
    }

    // Create a new company.
    private void createCompany() {

        System.out.println("\n========== CREATE COMPANY ==========");

        String name = readText("Enter company name: ");
        String industry = readText("Enter industry: ");
        String website = readText("Enter website: ");
        String location = readText("Enter headquarters location: ");

        if (name.isEmpty()) {
            System.out.println("Company name is required.");
            return;
        }

        for (Company existing : DataStore.companies.values()) {
            if (existing.getName().equalsIgnoreCase(name)) {
                System.out.println("Company '" + name + "' already exists.");
                return;
            }
        }

        int companyId = DataStore.nextCompanyId();

        Company company = new Company(
                companyId,
                name,
                industry,
                website,
                location);

        DataStore.companies.put(companyId, company);

        System.out.println("Company created successfully.");
        System.out.println("Company ID: " + companyId);
    }

    // Create a placement drive and its eligibility criteria.
    private void createDrive() {

        System.out.println("\n========== CREATE PLACEMENT DRIVE ==========");

        if (DataStore.companies.isEmpty()) {
            System.out.println("Create a company before creating a drive.");
            return;
        }

        System.out.println("\nAvailable Companies:");

        for (Company company : DataStore.companies.values()) {
            System.out.println(
                    company.getCompanyId() + ". " + company.getName());
        }

        int companyId = readInt("Enter company ID: ");

        Company company = DataStore.companies.get(companyId);

        if (company == null) {
            System.out.println("Company not found.");
            return;
        }

        String role = readText("Enter job role: ");

        if (role.isEmpty()) {
            System.out.println("Role is required.");
            return;
        }

        double packageOffered = readDouble(
                "Enter package offered (in LPA): ");

        LocalDate deadline;

        try {
            deadline = LocalDate.parse(
                    readText("Enter application deadline (YYYY-MM-DD): "));
        } catch (Exception e) {
            System.out.println("Invalid date format.");
            return;
        }

        if (deadline.isBefore(LocalDate.now())) {
            System.out.println("Deadline cannot be in the past.");
            return;
        }

        int numberOfRounds = readInt("Enter number of rounds: ");

        if (numberOfRounds <= 0 || packageOffered <= 0) {
            System.out.println("Invalid package or number of rounds.");
            return;
        }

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

        int driveId = DataStore.nextDriveId();

        Drive drive = new Drive(
                driveId,
                company,
                loggedInAdmin.getId(),
                role,
                packageOffered,
                deadline,
                numberOfRounds,
                DriveStatus.UPCOMING,
                driveType);

        System.out.println("\nAvailable Branches:");

        for (Branch branch : DataStore.branches.values()) {
            System.out.println(
                    branch.getBranchId() + ". " + branch.getBranchName());
        }

        String branchInput = readText(
                "Enter eligible branch IDs separated by commas (0 for all): ");

        Set<Integer> branchIds = new LinkedHashSet<>();

        try {
            if (branchInput.equals("0")) {
                for (Branch branch : DataStore.branches.values()) {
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

        for (int branchId : branchIds) {
            if (!DataStore.branches.containsKey(branchId)) {
                System.out.println("Invalid branch ID " + branchId + ". Drive creation cancelled.");
                return;
            }
        }

        double minCGPA = readDouble("Enter minimum CGPA: ");
        int maxBacklogs = readInt("Enter maximum allowed backlogs: ");

        if (branchIds.isEmpty() || minCGPA < 0 || minCGPA > 10 || maxBacklogs < 0) {
            System.out.println("Invalid eligibility criteria.");
            return;
        }

        DataStore.drives.add(drive);

        for (int branchId : branchIds) {
            DataStore.eligibilityList.add(new EligibilityCriteria(
                    driveId,
                    branchId,
                    minCGPA,
                    maxBacklogs));
        }

        System.out.println("\nPlacement drive created successfully.");
        System.out.println("Drive ID: " + driveId);
        System.out.println("Company: " + company.getName());
    }

    // Move an application to its next stage.
    private void advanceApplicationStage() {

        System.out.println("\n========== ADVANCE APPLICATION STAGE ==========");

        int applicationId = readInt("Enter application ID: ");

        Application application = findApplication(applicationId);

        if (application == null) {
            System.out.println("Application not found.");
            return;
        }

        ApplicationStage currentStage = application.getStage();

        if (currentStage == ApplicationStage.RESULT_DECLARED) {
            System.out.println("This application has already reached its final stage.");
            return;
        }

        if (currentStage == ApplicationStage.INTERVIEW_COMPLETED) {
            System.out.println("Interview completed. Use 'Declare Application Result' to finish it.");
            return;
        }

        ApplicationStage[] stages = ApplicationStage.values();

        int nextIndex = currentStage.ordinal() + 1;

        application.setStage(stages[nextIndex]);

        System.out.println("Application stage updated successfully.");
        System.out.println("New stage: " + application.getStage());
    }

    // Declare whether an application resulted in an offer or rejection.
    private void declareResult() {

        System.out.println("\n========== DECLARE RESULT ==========");

        int applicationId = readInt("Enter application ID: ");

        Application application = findApplication(applicationId);

        if (application == null) {
            System.out.println("Application not found.");
            return;
        }

        if (application.getStage() != ApplicationStage.INTERVIEW_COMPLETED) {
            System.out.println(
                    "A result can only be declared at INTERVIEW_COMPLETED. Current stage: "
                            + application.getStage());
            return;
        }

        System.out.println("1. OFFER");
        System.out.println("2. REJECT");

        int choice = readInt("Enter result: ");

        if (choice == 1) {
            String offerType = readText("Enter offer type (e.g. FTE, Internship): ");

            if (offerType.isEmpty()) {
                System.out.println("An offer type is required for an OFFER.");
                return;
            }

            application.setStage(ApplicationStage.RESULT_DECLARED);
            application.setResult(ResultStatus.OFFER);
            application.setOfferType(offerType);
            System.out.println("Offer declared successfully.");

        } else if (choice == 2) {
            application.setStage(ApplicationStage.RESULT_DECLARED);
            application.setResult(ResultStatus.REJECT);
            System.out.println("Rejection declared successfully.");

        } else {
            System.out.println("Invalid result choice.");
        }
    }

    // Find an application using its ID.
    private Application findApplication(int applicationId) {

        for (Application application : DataStore.applications) {
            if (application.getApplicationId() == applicationId) {
                return application;
            }
        }

        return null;
    }

    // Display application counts for every drive and stage.
    private void viewPlacementFunnel() {

        System.out.println("\n========== PLACEMENT FUNNEL ==========");

        if (DataStore.drives.isEmpty()) {
            System.out.println("No placement drives available.");
            return;
        }

        FunnelMatrix funnel = new FunnelMatrix(DataStore.drives.size());

        for (int i = 0; i < DataStore.drives.size(); i++) {

            Drive drive = DataStore.drives.get(i);

            for (Application application : DataStore.applications) {

                if (application.getDriveId() == drive.getDriveId()) {

                    int stageIndex = application.getStage().ordinal();

                    int currentCount = funnel.getCount(i, stageIndex);

                    funnel.setCount(i, stageIndex, currentCount + 1);
                }
            }
        }

        funnel.displayMatrix();
    }

    // Export interview experiences to a CSV file.
    private void exportExperiences() {

        String fileName = readText(
                "Enter CSV file name (example: experiences.csv): ");

        try {
            FileHandler.exportToCSV(
                    DataStore.experiences,
                    fileName);

            System.out.println("Experiences exported successfully.");

        } catch (IOException e) {
            System.out.println("Could not export experiences: "
                    + e.getMessage());
        }
    }

    // Create a binary backup of interview experiences.
    private void backupExperiences() {

        String fileName = readText(
                "Enter backup file name (example: experiences.dat): ");

        try {
            FileHandler.backupData(
                    DataStore.experiences,
                    fileName);

            System.out.println("Backup created successfully.");

        } catch (IOException e) {
            System.out.println("Could not create backup: "
                    + e.getMessage());
        }
    }

    // Rank eligible students for every active drive.
    private void viewCompanyMatches() {

        System.out.println("\n========== COMPANY MATCHES & RANKINGS ==========");

        // null: interview clash check is not connected to the scheduler yet
        CompanyMatchingEngine engine = new CompanyMatchingEngine(
                DataStore.eligibilityList, DataStore.applications, null);

        List<Drive> drives = engine.activeDrives(DataStore.drives);
        List<Student> students = allStudents();

        if (drives.isEmpty() || students.isEmpty()) {
            System.out.println("Need at least one active drive and one student.");
            return;
        }

        if (!engine.isClashCheckAvailable()) {
            System.out.println("Note: interview clashes are NOT being checked yet.");
        }

        for (Drive drive : drives) {
            System.out.println("\n" + drive.getCompany().getName() + " - " + drive.getRole()
                    + " (Drive #" + drive.getDriveId() + ")");

            List<MatchResult> results = engine.rankStudentsForDrive(drive, students, drives);

            if (results.isEmpty()) {
                System.out.println("  No eligible students.");
            }

            for (MatchResult r : results) {
                System.out.printf("  %d. %s (ID %d)  score %.2f%s%s%n     %s%n",
                        r.getRank(), r.getStudent().getFullName(), r.getStudent().getId(),
                        r.getCompatibilityScore(),
                        r.isScheduleConflictFlag() ? "  [INTERVIEW CLASH]" : "",
                        r.isOneJobBlockedFlag() ? "  [BLOCKED BY ONE-JOB POLICY]" : "",
                        r.getScoreBreakdown());
            }
        }

        System.out.println("\n--- Students eligible for more than one drive ---");

        Map<Student, List<Drive>> multi = engine.findMultiDriveEligibleStudents(students, drives);

        if (multi.isEmpty()) {
            System.out.println("None.");
        }

        multi.forEach((student, list) -> {
            StringBuilder names = new StringBuilder();
            for (Drive d : list) {
                names.append(names.length() == 0 ? "" : ", ").append(d.getCompany().getName());
            }
            System.out.println(student.getFullName() + ": " + names);
        });
    }

    // Works whether DataStore.students is a List or a Map.
    private List<Student> allStudents() {
        Object source = DataStore.students;
        Collection<?> values = source instanceof Map
                ? ((Map<?, ?>) source).values()
                : (Collection<?>) source;
        List<Student> students = new ArrayList<>();
        for (Object o : values) {
            students.add((Student) o);
        }
        return students;
    }

    // Read an integer without leaving a newline in the Scanner.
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

    // Read a decimal number.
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

    // Read text input.
    private String readText(String message) {

        System.out.print(message);
        return scanner.nextLine().trim();
    }

    // Run the Placement What-If Policy Simulator.
    private void runWhatIfSimulator() {

        System.out.println("\n========== PLACEMENT WHAT-IF POLICY SIMULATOR ==========");

        if (DataStore.students.isEmpty()) {
            System.out.println("No student records available for simulation.");
            return;
        }

        if (DataStore.branches.isEmpty()) {
            System.out.println("No branches available.");
            return;
        }

        System.out.println("\n--- Existing Eligibility Rules ---");

        double baselineMinCgpa = readDouble("Enter existing minimum CGPA: ");

        int baselineMaxBacklogs = readInt("Enter existing maximum backlogs: ");

        System.out.println("\n--- Hypothetical Eligibility Rules ---");

        double simMinCgpa = readDouble("Enter hypothetical minimum CGPA: ");

        int simMaxBacklogs = readInt("Enter hypothetical maximum backlogs: ");

        int openPositions = readInt("Enter number of open positions: ");

        System.out.println("\n--- Available Branches ---");

        for (Branch branch : DataStore.branches.values()) {
            System.out.println(
                    branch.getBranchId() + ". "
                            + branch.getBranchName());
        }

        System.out.println("\nEnter 0 to include ALL branches.");
        System.out.println("Otherwise, enter branch IDs separated by commas.");

        String branchInput = readText("Enter branch selection: ");

        if (branchInput.isEmpty()) {
            System.out.println("Please enter 0 or at least one branch ID.");
            return;
        }
        Set<String> allowedBranches = new HashSet<>();

        try {

            if (!branchInput.equals("0")) {

                String[] selectedIds = branchInput.split(",");

                for (String id : selectedIds) {

                    int branchId = Integer.parseInt(id.trim());

                    Branch branch = DataStore.branches.get(branchId);

                    if (branch == null) {
                        System.out.println("Invalid branch ID: " + branchId);
                        return;
                    }

                    allowedBranches.add(branch.getBranchName());
                }
            }

            SimulationConfig config = new SimulationConfig(
                    baselineMinCgpa,
                    baselineMaxBacklogs,
                    simMinCgpa,
                    simMaxBacklogs,
                    allowedBranches,
                    openPositions);

            WhatIfSimulatorService simulator = new WhatIfSimulatorService();

            System.out.println("\nRunning simulation...");

            SimulationReport report = simulator.runSimulation(config);

            report.displayReport();

        } catch (NumberFormatException e) {

            System.out.println(
                    "Invalid branch selection. Please enter valid branch IDs.");

        } catch (IllegalArgumentException e) {

            System.out.println(
                    "Invalid simulation settings: " + e.getMessage());
        }
    }
}