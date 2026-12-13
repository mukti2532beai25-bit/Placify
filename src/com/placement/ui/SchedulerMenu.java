
package com.placement.ui;

import com.placement.exception.ScheduleConflictException;
import com.placement.model.InterviewSession;
import com.placement.service.InterviewSchedulerService;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Scanner;

public class SchedulerMenu {

    private final Scanner scanner;
    private final InterviewSchedulerService service;

    private final DateTimeFormatter fmt =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public SchedulerMenu(
            Scanner scanner,
            InterviewSchedulerService service) {

        this.scanner = scanner;
        this.service = service;
    }

    public void show() {

        int choice = -1;

        while (choice != 0) {

            System.out.println("\n========== INTERVIEW SCHEDULER ==========");
            System.out.println("1. Schedule Interview");
            System.out.println("2. View Timetable");
            System.out.println("0. Back");

            choice = readInt("Enter your choice: ");

            switch (choice) {

                case 1:
                    bookFlow();
                    break;

                case 2:
                    viewTimetable();
                    break;

                case 0:
                    System.out.println("Returning to Admin Menu...");
                    break;

                default:
                    System.out.println("Invalid choice. Try again.");
            }
        }
    }

    private void viewTimetable() {

        System.out.println("\n========== INTERVIEW TIMETABLE ==========");

        try {

            List<InterviewSession> sessions =
                    service.getAllSessions();

            if (sessions.isEmpty()) {

                System.out.println(
                        "No interview sessions found in MySQL."
                );

                return;
            }

            System.out.println(
                    "Total scheduled interviews: " + sessions.size()
            );

            for (InterviewSession session : sessions) {
                System.out.println("----------------------------------------");
                System.out.println(session);
            }

            System.out.println("----------------------------------------");

        } catch (IllegalStateException e) {

            System.out.println(
                    "Could not load timetable: " + e.getMessage()
            );
        }
    }

    private void bookFlow() {

        try {

            System.out.println("\n========== SCHEDULE INTERVIEW ==========");

            System.out.print(
                    "Enter Application ID, Student ID and Drive ID: "
            );

            int appId = readInt("");
            int studentId = readInt("");
            int driveId = readInt("");

            System.out.print("Enter company name: ");
            String company = scanner.nextLine().trim();

            System.out.print("Enter panel name: ");
            String panel = scanner.nextLine().trim();

            System.out.print("Enter room/resource: ");
            String room = scanner.nextLine().trim();

            if (company.isBlank()
                    || panel.isBlank()
                    || room.isBlank()) {

                System.out.println("These details cannot be empty.");
                return;
            }

            System.out.print(
                    "Enter start date and time (yyyy-MM-dd HH:mm): "
            );

            LocalDateTime start = LocalDateTime.parse(
                    scanner.nextLine().trim(), fmt
            );

            long minutes = readInt(
                    "Enter interview duration in minutes: "
            );

            if (minutes <= 0) {
                System.out.println(
                        "Interview duration must be greater than zero."
                );
                return;
            }

            InterviewSession request = new InterviewSession(
                    0,
                    appId,
                    studentId,
                    driveId,
                    company,
                    panel,
                    room,
                    start,
                    start.plusMinutes(minutes)
            );

            try {

                InterviewSession booked = service.book(request);

                System.out.println("\nInterview booked successfully!");
                System.out.println(booked);

            } catch (ScheduleConflictException clash) {

                System.out.println(
                        "\nScheduling conflict: " + clash.getMessage()
                );

                InterviewSession alternative =
                        service.findNextFreeSlot(request, minutes);

                System.out.println(
                        "Next available slot: " + alternative.getStartTime()
                );

                System.out.print(
                        "Do you want to book this slot? (y/n): "
                );

                String answer = scanner.nextLine().trim();

                if (answer.equalsIgnoreCase("y")) {

                    InterviewSession booked =
                            service.book(alternative);

                    System.out.println("\nInterview booked successfully!");
                    System.out.println(booked);

                } else {

                    System.out.println("Booking cancelled.");
                }
            }

        } catch (ScheduleConflictException e) {

            System.out.println("Scheduling conflict: " + e.getMessage());

        } catch (IllegalStateException e) {

            System.out.println("Database error: " + e.getMessage());

        } catch (Exception e) {

            System.out.println(
                    "Invalid input or booking error: " + e.getMessage()
            );
        }
    }


    private int readInt(String message) {

        while (true) {

            System.out.print(message);

            try {

                return Integer.parseInt(
                        scanner.nextLine().trim()
                );

            } catch (NumberFormatException e) {

                System.out.println(
                        "Please enter a valid whole number."
                );
            }
        }
    }
}
