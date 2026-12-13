
package com.placement.analytics;

import com.placement.dao.StudentDAO;
import com.placement.exception.DataAccessException;
import com.placement.model.Student;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Collectors;

public class WhatIfSimulatorService {

    private final StudentDAO studentDAO = new StudentDAO();

    public SimulationReport runSimulation(SimulationConfig cfg) {

        try {
            // Step 1: Retrieve student records from MySQL.
            List<Student> snapshot = Collections.unmodifiableList(
                    studentDAO.getAllStudents()
            );

            // Step 2: Define the existing eligibility policy.
            Predicate<Student> baselineRule = student ->
                    student.getBranch() != null
                    && student.getCgpa() >= cfg.getBaselineMinCgpa()
                    && student.getBacklogs() <= cfg.getBaselineMaxBacklogs()
                    && cfg.isBranchAllowed(
                            student.getBranch().getBranchName()
                    );

            // Step 3: Define the hypothetical eligibility policy.
            Predicate<Student> simulatedRule = student ->
                    student.getBranch() != null
                    && student.getCgpa() >= cfg.getSimMinCgpa()
                    && student.getBacklogs() <= cfg.getSimMaxBacklogs()
                    && cfg.isBranchAllowed(
                            student.getBranch().getBranchName()
                    );

            // Step 4: Find students eligible under existing rules.
            List<Student> baselineEligible = snapshot.stream()
                    .filter(baselineRule)
                    .collect(Collectors.toList());

            // Step 5: Find students eligible under hypothetical rules.
            List<Student> simulatedEligible = snapshot.stream()
                    .filter(simulatedRule)
                    .collect(Collectors.toList());

            // Step 6: Find newly eligible students.
            List<Student> newlyEligible = snapshot.stream()
                    .filter(simulatedRule.and(baselineRule.negate()))
                    .collect(Collectors.toList());

            // Step 7: Find newly ineligible students.
            List<Student> newlyIneligible = snapshot.stream()
                    .filter(baselineRule.and(simulatedRule.negate()))
                    .collect(Collectors.toList());

            // Step 8: Count simulated eligible students branch-wise.
            Map<String, Long> branchBreakdown = simulatedEligible.stream()
                    .collect(Collectors.groupingBy(
                            student -> student.getBranch().getBranchName(),
                            Collectors.counting()
                    ));

            // Step 9: Create and return the final report.
            return new SimulationReport(
                    baselineEligible.size(),
                    simulatedEligible.size(),
                    newlyEligible,
                    newlyIneligible,
                    branchBreakdown,
                    cfg.getOpenPositions()
            );

        } catch (DataAccessException e) {
            throw new IllegalStateException(
                    "Database error while retrieving students for simulation.",
                    e
            );
        }
    }
}
