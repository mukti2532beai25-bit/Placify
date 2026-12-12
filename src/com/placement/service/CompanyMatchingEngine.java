package com.placement.service;

import com.placement.enums.DriveStatus;
import com.placement.enums.ResultStatus;
import com.placement.model.Application;
import com.placement.model.Drive;
import com.placement.model.EligibilityCriteria;
import com.placement.model.MatchResult;
import com.placement.model.Student;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * filters, scores and ranks students for drives, finds students eligible for
 * several drives, flags interview clashes and applies the One-Job Policy.
 * The data is passed in, so the same class works with DataStore or with the DAOs.
 */
public class CompanyMatchingEngine {

    /** A new offer of the same drive type must pay at least this many times the one already held. */
    private static final double UPGRADE_FACTOR = 1.5;

    /** Branches that get the full 25 alignment points. Names must match your Branch records. */
    private static final Set<String> CORE_BRANCHES = Set.of("CSE", "IT");

    /** One interview slot of a student, built from Member 1's scheduler sessions. */
    public static class InterviewSlot {
        private final int driveId;
        private final LocalDateTime start;
        private final LocalDateTime end;

        public InterviewSlot(int driveId, LocalDateTime start, LocalDateTime end) {
            this.driveId = driveId;
            this.start = start;
            this.end = end;
        }

        boolean overlaps(InterviewSlot other) {
            return start.isBefore(other.end) && other.start.isBefore(end);
        }
    }

    private final List<EligibilityCriteria> criteria;
    private final List<Application> applications;
    private final Function<Integer, List<InterviewSlot>> slotsByStudent;   // null = not connected yet

    public CompanyMatchingEngine(List<EligibilityCriteria> criteria, List<Application> applications,
                                 Function<Integer, List<InterviewSlot>> slotsByStudent) {
        this.criteria = criteria;
        this.applications = applications;
        this.slotsByStudent = slotsByStudent;
    }

    public boolean isClashCheckAvailable() {
        return slotsByStudent != null;
    }

    /** Drives that are not closed and whose deadline has not passed. */
    public List<Drive> activeDrives(List<Drive> drives) {
        LocalDate today = LocalDate.now();
        return drives.stream()
                .filter(d -> d.getDriveStatus() != DriveStatus.CLOSED)
                .filter(d -> !d.getApplicationDeadline().isBefore(today))
                .collect(Collectors.toList());
    }

    // ---------------- step 1: eligibility

    private Optional<EligibilityCriteria> ruleFor(Student s, Drive d) {
        if (s.getBranch() == null) {
            return Optional.empty();
        }
        return criteria.stream()
                .filter(c -> c.getDriveId() == d.getDriveId())
                .filter(c -> c.getBranchId() == s.getBranch().getBranchId())
                .findFirst();
    }

    public boolean isEligible(Student s, Drive d) {
        return ruleFor(s, d)
                .map(c -> s.getCgpa() >= c.getMinCGPA() && s.getBacklogs() <= c.getMaxBacklogs())
                .orElse(false);
    }

    // ---------------- step 2: score

    /** Only call for an eligible pair. */
    private MatchResult score(Student s, Drive d) {
        EligibilityCriteria rule = ruleFor(s, d).orElseThrow(IllegalStateException::new);

        double room = 10.0 - rule.getMinCGPA();
        double cgpaPoints = room <= 0 ? 50.0
                : Math.min(50.0, 50.0 * (s.getCgpa() - rule.getMinCGPA()) / room);
        double backlogPoints = 25.0 * (1.0 - (double) s.getBacklogs() / (rule.getMaxBacklogs() + 1));
        double branchPoints =
                CORE_BRANCHES.contains(s.getBranch().getBranchName().toUpperCase()) ? 25.0 : 15.0;

        double total = Math.round((cgpaPoints + backlogPoints + branchPoints) * 100.0) / 100.0;
        String breakdown = String.format("CGPA margin %.2f/50 + backlogs %.2f/25 + branch %.0f/25",
                cgpaPoints, backlogPoints, branchPoints);
        return new MatchResult(s, d, total, breakdown);
    }

    // ---------------- step 3: rank

    public List<MatchResult> rankStudentsForDrive(Drive drive, List<Student> students, List<Drive> allDrives) {
        List<MatchResult> results = students.stream()
                .filter(s -> isEligible(s, drive))
                .map(s -> score(s, drive))
                .sorted()
                .collect(Collectors.toList());

        for (int i = 0; i < results.size(); i++) {
            MatchResult r = results.get(i);
            r.setRank(i + 1);
            r.setScheduleConflictFlag(hasScheduleConflict(r.getStudent(), drive, allDrives));
            r.setOneJobBlockedFlag(!canAcceptOffer(r.getStudent().getId(), drive, allDrives));
        }
        return results;
    }

    // ---------------- step 4: multi-drive detector

    public Map<Student, List<Drive>> findMultiDriveEligibleStudents(List<Student> students, List<Drive> drives) {
        Map<Student, List<Drive>> grouped = students.stream()
                .flatMap(s -> drives.stream()
                        .filter(d -> isEligible(s, d))
                        .map(d -> new AbstractMap.SimpleEntry<>(s, d)))
                .collect(Collectors.groupingBy(Map.Entry::getKey, LinkedHashMap::new,
                        Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
        grouped.values().removeIf(list -> list.size() < 2);
        return grouped;
    }

    // ---------------- step 5: clashes and One-Job Policy

    /** True if this drive's interview overlaps an interview of another drive the student is eligible for. */
    public boolean hasScheduleConflict(Student s, Drive drive, List<Drive> allDrives) {
        if (slotsByStudent == null) {
            return false;
        }
        List<InterviewSlot> slots = Optional.ofNullable(slotsByStudent.apply(s.getId()))
                .orElse(Collections.emptyList());
        Set<Integer> otherIds = allDrives.stream()
                .filter(d -> d.getDriveId() != drive.getDriveId() && isEligible(s, d))
                .map(Drive::getDriveId)
                .collect(Collectors.toSet());

        return slots.stream()
                .filter(a -> a.driveId == drive.getDriveId())
                .anyMatch(a -> slots.stream()
                        .anyMatch(b -> otherIds.contains(b.driveId) && a.overlaps(b)));
    }

    /**
     * False if the student holds an offer of the same drive type and this package is below 1.5x of it.
     * Every declared OFFER counts as held, because acceptance is not recorded anywhere yet.
     */
    public boolean canAcceptOffer(int studentId, Drive newDrive, List<Drive> allDrives) {
        return applications.stream()
                .filter(a -> a.getStudentId() == studentId && a.getResult() == ResultStatus.OFFER)
                .filter(a -> a.getDriveId() != newDrive.getDriveId())
                .flatMap(a -> allDrives.stream().filter(d -> d.getDriveId() == a.getDriveId()))
                .filter(held -> held.getDriveType() == newDrive.getDriveType())
                .allMatch(held -> newDrive.getPackageOffered() >= UPGRADE_FACTOR * held.getPackageOffered());
    }
}