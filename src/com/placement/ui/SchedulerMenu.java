package com.placement.ui;

import com.placement.exception.ScheduleConflictException;
import com.placement.model.InterviewSession;
import com.placement.service.InterviewSchedulerService;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Scanner;

public class SchedulerMenu {
    public Scanner scanner;
    private final InterviewSchedulerService service;
    private final DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    public SchedulerMenu(Scanner scanner, InterviewSchedulerService service) {
        this.scanner = scanner;
        this.service = service;
    }

    public void show() {
        int ch = -1;
        while (ch != 0) {
            System.out.println("\n1. Schedule Interview  2. View Timetable  0. Back");
            System.out.print("Choice: ");
            ch = Integer.parseInt(scanner.nextLine().trim());

            if (ch == 1) bookFlow();
            else if (ch == 2) service.getAllSessions().forEach(System.out::println);
        }
    }

    private void bookFlow() {
        try {
            System.out.print("App ID, Student ID, Drive ID: ");
            int appId = scanner.nextInt(), stuId = scanner.nextInt(), drvId = scanner.nextInt();
            scanner.nextLine();

            System.out.print("Company, Panel, Room: ");
            String comp = scanner.nextLine(), panel = scanner.nextLine(), room = scanner.nextLine();

            System.out.print("Start (yyyy-MM-dd HH:mm) & Duration (mins): ");
            LocalDateTime start = LocalDateTime.parse(scanner.nextLine().trim(), fmt);
            long mins = Long.parseLong(scanner.nextLine().trim());

            InterviewSession req = new InterviewSession(0, appId, stuId, drvId, comp, panel, room, start, start.plusMinutes(mins));
            try {
                System.out.println("Booked: " + service.book(req));
            } catch (ScheduleConflictException clash) {
                System.out.println("Conflict: " + clash.getMessage());
                InterviewSession alt = service.findNextFreeSlot(req, mins);
                System.out.print("Book free slot " + alt.getStartTime() + "? (y/n): ");
                if (scanner.nextLine().trim().equalsIgnoreCase("y")) {
                    System.out.println("Booked: " + service.book(alt));
                }
            }
        } catch (Exception e) {
            System.out.println("Error: " + e.getMessage());
        }
    }
}