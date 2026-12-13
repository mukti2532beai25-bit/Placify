
package com.placement.service;

import com.placement.dao.ApplicationDAO;
import com.placement.dao.DriveDAO;
import com.placement.dao.ExperienceDAO;
import com.placement.enums.Difficulty;
import com.placement.enums.ResultStatus;
import com.placement.exception.DataAccessException;
import com.placement.model.Application;
import com.placement.model.Drive;
import com.placement.model.InterviewExperience;
import com.placement.model.RoundDetail;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class AnalyticsService {

    private final ApplicationDAO applicationDAO;
    private final DriveDAO driveDAO;
    private final ExperienceDAO experienceDAO;

    public AnalyticsService() {
        this.applicationDAO = new ApplicationDAO();
        this.driveDAO = new DriveDAO();
        this.experienceDAO = new ExperienceDAO();
    }

    // Calculate the percentage of applications resulting in offers
    // for each company using database records.
    public Map<String, Double> getCompanyOfferRates()
            throws DataAccessException {

        Map<Integer, String> driveCompanies = new LinkedHashMap<>();

        List<Drive> drives = driveDAO.getAllDrives();

        for (Drive drive : drives) {
            if (drive.getCompany() != null) {
                driveCompanies.put(
                        drive.getDriveId(),
                        drive.getCompany().getName()
                );
            }
        }

        List<Application> applications = applicationDAO.findAll();

        Map<String, Integer> totalApplications = new LinkedHashMap<>();
        Map<String, Integer> totalOffers = new LinkedHashMap<>();

        for (Application application : applications) {

            String companyName =
                    driveCompanies.get(application.getDriveId());

            if (companyName == null) {
                continue;
            }

            totalApplications.put(
                    companyName,
                    totalApplications.getOrDefault(companyName, 0) + 1
            );

            if (application.getResult() == ResultStatus.OFFER) {
                totalOffers.put(
                        companyName,
                        totalOffers.getOrDefault(companyName, 0) + 1
                );
            }
        }

        Map<String, Double> offerRates = new LinkedHashMap<>();

        for (String company : totalApplications.keySet()) {
            int total = totalApplications.get(company);
            int offers = totalOffers.getOrDefault(company, 0);

            double rate = total == 0 ? 0.0
                    : (offers * 100.0) / total;

            offerRates.put(company, rate);
        }

        return offerRates;
    }

    // Count HARD interview rounds by round type using database records.
    public Map<String, Integer> getToughestRounds()
            throws DataAccessException {

        Map<String, Integer> hardRoundCounts = new LinkedHashMap<>();

        List<InterviewExperience> experiences =
                experienceDAO.findAll();

        for (InterviewExperience experience : experiences) {

            if (experience.getRounds() == null) {
                continue;
            }

            for (RoundDetail round : experience.getRounds()) {

                if (round.getDifficulty() == Difficulty.HARD
                        && round.getRoundType() != null) {

                    String roundType = round.getRoundType().name();

                    hardRoundCounts.put(
                            roundType,
                            hardRoundCounts.getOrDefault(roundType, 0) + 1
                    );
                }
            }
        }

        return hardRoundCounts;
    }

    // Generate overall placement statistics from database records.
    public String getOverallPlacementStatistics()
            throws DataAccessException {

        List<Application> applications = applicationDAO.findAll();

        int totalApplications = applications.size();
        int totalOffers = 0;
        int totalRejections = 0;
        int pendingApplications = 0;

        for (Application application : applications) {

            if (application.getResult() == ResultStatus.OFFER) {
                totalOffers++;
            } else if (application.getResult() == ResultStatus.REJECT) {
                totalRejections++;
            } else {
                pendingApplications++;
            }
        }

        double offerRate = totalApplications == 0 ? 0.0
                : (totalOffers * 100.0) / totalApplications;

        return String.format(
                "OVERALL PLACEMENT STATISTICS%n"
                + "Total Applications: %d%n"
                + "Total Offers: %d%n"
                + "Total Rejections: %d%n"
                + "Pending Applications: %d%n"
                + "Overall Offer Rate: %.2f%%",
                totalApplications,
                totalOffers,
                totalRejections,
                pendingApplications,
                offerRate
        );
    }
}
