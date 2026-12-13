
package com.placement.service;

import com.placement.dao.ExperienceDAO;
import com.placement.enums.ApplicationStage;
import com.placement.exception.DataAccessException;
import com.placement.model.Application;
import com.placement.model.Drive;
import com.placement.model.InterviewExperience;
import com.placement.model.RoundDetail;
import com.placement.model.TopicTag;

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

public class ExperienceService {

    private final ExperienceDAO experienceDAO = new ExperienceDAO();

    public boolean canSubmitExperience(Application application) {
        return application != null
                && application.getStage() == ApplicationStage.RESULT_DECLARED;
    }

    public boolean validateRounds(List<RoundDetail> rounds) {

        if (rounds == null || rounds.isEmpty()) {
            return false;
        }

        for (int i = 0; i < rounds.size(); i++) {
            RoundDetail round = rounds.get(i);

            if (round == null || round.getRoundNumber() != i + 1) {
                return false;
            }
        }

        return true;
    }

    // Save an interview experience directly to MySQL.
    public boolean logExperience(
            Application application,
            InterviewExperience experience) {

        if (!canSubmitExperience(application)) {
            System.out.println(
                    "You can submit an experience only after results are declared.");
            return false;
        }

        if (experience == null || !validateRounds(experience.getRounds())) {
            System.out.println(
                    "Invalid interview experience or round details.");
            return false;
        }

        experience.setApplicationId(application.getApplicationId());

        try {
            int generatedId =
                    experienceDAO.saveExperience(experience, application);

            System.out.println(
                    "Interview experience saved successfully to MySQL.");

            System.out.println("Experience ID: " + generatedId);

            return true;

        } catch (DataAccessException e) {
            System.out.println(
                    "Could not save interview experience: " + e.getMessage());
            return false;
        }
    }

    // Retrieve all interview experiences from MySQL.
    public List<InterviewExperience> getAllExperiences() {

        try {
            return experienceDAO.findAll();

        } catch (DataAccessException e) {
            throw new IllegalStateException(
                    "Database error while retrieving interview experiences.",
                    e);
        }
    }

    public String searchArchive(
            List<InterviewExperience> experiences,
            String keyword) {

        if (experiences == null || keyword == null
                || keyword.trim().isEmpty()) {
            return "No matching experiences found.";
        }

        StringBuilder result = new StringBuilder();

        for (InterviewExperience experience : experiences) {

            if (experience == null || experience.getTips() == null) {
                continue;
            }

            if (experience.getTips().toLowerCase()
                    .contains(keyword.trim().toLowerCase())) {

                result.append("Experience ID: ")
                        .append(experience.getExperienceId())
                        .append("\nTips: ")
                        .append(experience.getTips())
                        .append("\nDifficulty: ")
                        .append(experience.getDifficulty())
                        .append("\n\n");
            }
        }

        return result.length() == 0
                ? "No matching experiences found."
                : result.toString();
    }

    public TreeMap<String, Integer> countTopicFrequencies(
            List<InterviewExperience> experiences) {

        TreeMap<String, Integer> topicCounts = new TreeMap<>();

        if (experiences == null) {
            return topicCounts;
        }

        for (InterviewExperience experience : experiences) {

            if (experience == null || experience.getRounds() == null) {
                continue;
            }

            for (RoundDetail round : experience.getRounds()) {

                if (round == null || round.getTopicTags() == null) {
                    continue;
                }

                for (TopicTag tag : round.getTopicTags()) {

                    if (tag == null || tag.getTagName() == null) {
                        continue;
                    }

                    String topic = tag.getTagName();

                    topicCounts.put(
                            topic,
                            topicCounts.getOrDefault(topic, 0) + 1
                    );
                }
            }
        }

        return topicCounts;
    }

    public String searchByCompany(
            List<InterviewExperience> experiences,
            List<Application> applications,
            List<Drive> drives,
            String companyName) {

        if (experiences == null || applications == null
                || drives == null || companyName == null) {
            return "No matching experiences found.";
        }

        StringBuilder result = new StringBuilder();

        for (InterviewExperience experience : experiences) {

            if (experience == null) {
                continue;
            }

            for (Application application : applications) {

                if (application == null
                        || application.getApplicationId()
                        != experience.getApplicationId()) {
                    continue;
                }

                for (Drive drive : drives) {

                    if (drive == null
                            || drive.getDriveId() != application.getDriveId()
                            || drive.getCompany() == null) {
                        continue;
                    }

                    if (drive.getCompany().getName()
                            .equalsIgnoreCase(companyName.trim())) {

                        result.append("Experience ID: ")
                                .append(experience.getExperienceId())
                                .append("\nCompany: ")
                                .append(drive.getCompany().getName())
                                .append("\nTips: ")
                                .append(experience.getTips())
                                .append("\n\n");
                    }
                }
            }
        }

        return result.length() == 0
                ? "No matching experiences found."
                : result.toString();
    }

    public String searchByTopic(
            List<InterviewExperience> experiences,
            String topicName) {

        if (experiences == null || topicName == null
                || topicName.trim().isEmpty()) {
            return "No matching experiences found.";
        }

        StringBuilder result = new StringBuilder();

        for (InterviewExperience experience : experiences) {

            if (experience == null || experience.getRounds() == null) {
                continue;
            }

            boolean matched = false;

            for (RoundDetail round : experience.getRounds()) {

                if (round == null || round.getTopicTags() == null) {
                    continue;
                }

                for (TopicTag tag : round.getTopicTags()) {

                    if (tag != null && tag.getTagName() != null
                            && tag.getTagName().equalsIgnoreCase(
                                    topicName.trim())) {
                        matched = true;
                        break;
                    }
                }

                if (matched) {
                    break;
                }
            }

            if (matched) {
                result.append("Experience ID: ")
                        .append(experience.getExperienceId())
                        .append("\nTopic: ")
                        .append(topicName)
                        .append("\nDifficulty: ")
                        .append(experience.getDifficulty())
                        .append("\n\n");
            }
        }

        return result.length() == 0
                ? "No matching experiences found."
                : result.toString();
    }
}
