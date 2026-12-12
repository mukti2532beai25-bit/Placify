
package com.placement.analytics;

import java.util.HashSet;
import java.util.Set;

public class SimulationConfig {

    // Existing placement eligibility rules
    private double baselineMinCgpa;
    private int baselineMaxBacklogs;

    // New hypothetical eligibility rules
    private double simMinCgpa;
    private int simMaxBacklogs;

    // Branches allowed in the simulation
    private Set<String> allowedBranches;

    // Number of available job positions
    private int openPositions;

    // Constructor
    public SimulationConfig(
            double baselineMinCgpa,
            int baselineMaxBacklogs,
            double simMinCgpa,
            int simMaxBacklogs,
            Set<String> allowedBranches,
            int openPositions) {

        setBaselineMinCgpa(baselineMinCgpa);
        setBaselineMaxBacklogs(baselineMaxBacklogs);
        setSimMinCgpa(simMinCgpa);
        setSimMaxBacklogs(simMaxBacklogs);

        this.allowedBranches = new HashSet<>();

        if (allowedBranches != null) {
            this.allowedBranches.addAll(allowedBranches);
        }

        setOpenPositions(openPositions);
    }

    // Check whether a branch is allowed.
    // An empty set means all branches are allowed.
    public boolean isBranchAllowed(String branchName) {

        if (branchName == null) {
            return false;
        }

        if (allowedBranches.isEmpty()) {
            return true;
        }

        return allowedBranches.stream()
                .anyMatch(branch -> branch.equalsIgnoreCase(branchName));
    }

    // Getters and setters

    public double getBaselineMinCgpa() {
        return baselineMinCgpa;
    }

    public void setBaselineMinCgpa(double baselineMinCgpa) {
    if (!Double.isFinite(baselineMinCgpa)
            || baselineMinCgpa < 0
            || baselineMinCgpa > 10) {
        throw new IllegalArgumentException(
                "Baseline CGPA must be a finite number between 0 and 10.");
    }

    this.baselineMinCgpa = baselineMinCgpa;
}

    public int getBaselineMaxBacklogs() {
        return baselineMaxBacklogs;
    }

    public void setBaselineMaxBacklogs(int baselineMaxBacklogs) {
        if (baselineMaxBacklogs < 0) {
            throw new IllegalArgumentException(
                    "Baseline backlogs cannot be negative.");
        }
        this.baselineMaxBacklogs = baselineMaxBacklogs;
    }

    public double getSimMinCgpa() {
        return simMinCgpa;
    }

    public void setSimMinCgpa(double simMinCgpa) {
        if (!Double.isFinite(simMinCgpa)
                || simMinCgpa < 0
                || simMinCgpa > 10) {
            throw new IllegalArgumentException(
                    "Simulated CGPA must be a finite number between 0 and 10.");
        }
        this.simMinCgpa = simMinCgpa;
    }

    public int getSimMaxBacklogs() {
        return simMaxBacklogs;
    }

    public void setSimMaxBacklogs(int simMaxBacklogs) {
        if (simMaxBacklogs < 0) {
            throw new IllegalArgumentException(
                    "Simulated backlogs cannot be negative.");
        }
        this.simMaxBacklogs = simMaxBacklogs;
    }

    public Set<String> getAllowedBranches() {
        return new HashSet<>(allowedBranches);
    }

    public void setAllowedBranches(Set<String> allowedBranches) {
        this.allowedBranches = new HashSet<>();

        if (allowedBranches != null) {
            this.allowedBranches.addAll(allowedBranches);
        }
    }

    public int getOpenPositions() {
        return openPositions;
    }

    public void setOpenPositions(int openPositions) {
        if (openPositions < 0) {
            throw new IllegalArgumentException(
                    "Open positions cannot be negative.");
        }
        this.openPositions = openPositions;
    }
}
