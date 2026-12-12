
package com.placement.analytics;

import com.placement.model.Student;
import java.util.List;
import java.util.Map;

public class SimulationReport {

    private int baselineEligibleCount;
    private int simulatedEligibleCount;

    private List<Student> newlyEligible;
    private List<Student> newlyIneligible;

    private Map<String, Long> branchWiseCounts;

    private int openPositions;

    public SimulationReport(
            int baselineEligibleCount,
            int simulatedEligibleCount,
            List<Student> newlyEligible,
            List<Student> newlyIneligible,
            Map<String, Long> branchWiseCounts,
            int openPositions) {

        this.baselineEligibleCount = baselineEligibleCount;
        this.simulatedEligibleCount = simulatedEligibleCount;

        this.newlyEligible = List.copyOf(newlyEligible);
        this.newlyIneligible = List.copyOf(newlyIneligible);

        this.branchWiseCounts = Map.copyOf(branchWiseCounts);

        this.openPositions = openPositions;
    }

    public int getBaselineEligibleCount() {
        return baselineEligibleCount;
    }

    public int getSimulatedEligibleCount() {
        return simulatedEligibleCount;
    }

    public List<Student> getNewlyEligible() {
        return newlyEligible;
    }

    public List<Student> getNewlyIneligible() {
        return newlyIneligible;
    }

    public Map<String, Long> getBranchWiseCounts() {
        return branchWiseCounts;
    }

    public int getOpenPositions() {
        return openPositions;
    }

    // Difference between simulated and baseline eligibility
    public int getEligibilityDifference() {
        return simulatedEligibleCount - baselineEligibleCount;
    }

    // Calculate percentage of positions filled
    public double getSeatFillPercentage() {

        if (openPositions == 0) {
            return 0.0;
        }

        return (simulatedEligibleCount * 100.0) / openPositions;
    }

    // Calculate how many positions remain unfilled
    public int getUnfilledPositions() {

        return Math.max(0, openPositions - simulatedEligibleCount);
    }

    // Calculate how many eligible students exceed available positions
    public int getStudentsBeyondPositions() {

        return Math.max(0, simulatedEligibleCount - openPositions);
    }

    private void displayStudentDetails(Student student) {
        String branchName = student.getBranch() != null
                ? student.getBranch().getBranchName()
                : "Not Assigned";

        System.out.printf(
                "ID: %d | %s | Branch: %s | CGPA: %.2f | Backlogs: %d%n",
                student.getId(),
                student.getFullName(),
                branchName,
                student.getCgpa(),
                student.getBacklogs());
    }

    public void displayReport() {

        System.out.println("\n========== WHAT-IF SIMULATION REPORT ==========");

        System.out.println("\n--- Overall Eligibility ---");

        System.out.println("Baseline Eligible Students : "
                + baselineEligibleCount);

        System.out.println("Simulated Eligible Students: "
                + simulatedEligibleCount);

        System.out.println("Eligibility Difference    : "
                + getEligibilityDifference());

        System.out.println("Newly Eligible Students   : "
                + newlyEligible.size());

        System.out.println("Newly Ineligible Students : "
                + newlyIneligible.size());

        System.out.println("\n--- Hiring Capacity ---");

        System.out.println("Open Positions            : "
                + openPositions);

        System.out.printf("Seat Fill Percentage      : %.2f%%%n",
                getSeatFillPercentage());

        System.out.println("Unfilled Positions        : "
                + getUnfilledPositions());

        System.out.println("Students Beyond Positions : "
                + getStudentsBeyondPositions());

        System.out.println("\n--- Branch-wise Eligible Students ---");

        if (branchWiseCounts.isEmpty()) {
            System.out.println("No eligible students found.");
        } else {
            System.out.printf("%-20s | %s%n",
                    "BRANCH", "ELIGIBLE COUNT");

            System.out.println("---------------------+---------------");

            branchWiseCounts.forEach((branch, count) -> System.out.printf("%-20s | %d%n",
                    branch, count));
        }

        System.out.println("\n--- Newly Eligible Students (+) ---");

        if (newlyEligible.isEmpty()) {
            System.out.println("No newly eligible students.");
        } else {
            newlyEligible.forEach(this::displayStudentDetails);
        }

        System.out.println("\n--- Newly Ineligible Students (-) ---");

        if (newlyIneligible.isEmpty()) {
            System.out.println("No newly ineligible students.");
        } else {
            newlyIneligible.forEach(this::displayStudentDetails);
        }

        System.out.println("\n===============================================");
    }
}
