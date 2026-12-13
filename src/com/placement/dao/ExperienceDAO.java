
package com.placement.dao;

import com.placement.db.DBConnection;
import com.placement.enums.Difficulty;
import com.placement.enums.ResultStatus;
import com.placement.enums.RoundType;
import com.placement.exception.DataAccessException;
import com.placement.model.Application;
import com.placement.model.ExperienceVote;
import com.placement.model.InterviewExperience;
import com.placement.model.RoundDetail;
import com.placement.model.TopicTag;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ExperienceDAO {

    // Retrieve all experiences, rounds and topic tags.
    public List<InterviewExperience> findAll()
            throws DataAccessException {

        List<InterviewExperience> experiences = new ArrayList<>();

        String sql =
                "SELECT ie.ExperienceID, ie.StudentID, ie.DriveID, "
                + "ie.DatePosted, ie.OverallDifficulty, ie.Tips, "
                + "ie.IsAnonymous, a.ApplicationID "
                + "FROM INTERVIEW_EXPERIENCE ie "
                + "JOIN APPLICATION a "
                + "ON a.StudentID = ie.StudentID "
                + "AND a.DriveID = ie.DriveID "
                + "ORDER BY ie.ExperienceID";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {

                int experienceId = rs.getInt("ExperienceID");

                Difficulty difficulty =
                        fromDatabaseDifficulty(
                                rs.getString("OverallDifficulty"));

                java.sql.Date postedDate =
                        rs.getDate("DatePosted");

                LocalDate date = postedDate == null
                        ? null
                        : postedDate.toLocalDate();

                InterviewExperience experience =
                        new InterviewExperience(
                                experienceId,
                                difficulty,
                                rs.getString("Tips"),
                                rs.getBoolean("IsAnonymous"),
                                date,
                                findRounds(con, experienceId));

                experience.setApplicationId(
                        rs.getInt("ApplicationID"));

                experiences.add(experience);
            }

            return experiences;

        } catch (SQLException | RuntimeException e) {
            throw new DataAccessException(
                    "Could not retrieve interview experiences.", e);
        }
    }

    // Save an experience and all its rounds in one transaction.
    public int saveExperience(
            InterviewExperience experience,
            Application application)
            throws DataAccessException {

        if (experience == null || application == null) {
            throw new IllegalArgumentException(
                    "Experience and application cannot be null.");
        }

        if (experience.getApplicationId() <= 0
                || experience.getApplicationId()
                != application.getApplicationId()) {
            throw new IllegalArgumentException(
                    "Experience and application IDs do not match.");
        }

        Connection con = null;

        try {
            con = DBConnection.getConnection();
            con.setAutoCommit(false);

            // Verify the application against the actual database.
            String applicationSql =
                    "SELECT StudentID, DriveID, Result "
                    + "FROM APPLICATION WHERE ApplicationID = ?";

            try (PreparedStatement ps =
                         con.prepareStatement(applicationSql)) {

                ps.setInt(1, application.getApplicationId());

                try (ResultSet rs = ps.executeQuery()) {

                    if (!rs.next()) {
                        throw new SQLException(
                                "Application does not exist.");
                    }

                    if (rs.getInt("StudentID")
                            != application.getStudentId()
                            || rs.getInt("DriveID")
                            != application.getDriveId()) {
                        throw new SQLException(
                                "Application details do not match.");
                    }

                    String databaseResult =
                            rs.getString("Result");

                    String expectedResult;

                    if (application.getResult()
                            == ResultStatus.OFFER) {
                        expectedResult = "Offer";
                    } else if (application.getResult()
                            == ResultStatus.REJECT) {
                        expectedResult = "Reject";
                    } else {
                        throw new SQLException(
                                "Application result must be declared "
                                + "before submitting an experience.");
                    }

                    if (!expectedResult.equals(databaseResult)) {
                        throw new SQLException(
                                "Java and database results do not match.");
                    }
                }
            }

            // Insert experience using actual schema columns.
            String experienceSql =
                    "INSERT INTO INTERVIEW_EXPERIENCE "
                    + "(StudentID, DriveID, OverallDifficulty, "
                    + "Tips, IsAnonymous) "
                    + "VALUES (?, ?, ?, ?, ?)";

            int experienceId;

            try (PreparedStatement ps =
                         con.prepareStatement(
                                 experienceSql,
                                 Statement.RETURN_GENERATED_KEYS)) {

                ps.setInt(1, application.getStudentId());
                ps.setInt(2, application.getDriveId());

                ps.setString(
                        3,
                        toDatabaseDifficulty(
                                experience.getDifficulty()));

                ps.setString(4, experience.getTips());
                ps.setBoolean(5, experience.isAnonymous());

                ps.executeUpdate();

                try (ResultSet keys = ps.getGeneratedKeys()) {

                    if (!keys.next()) {
                        throw new SQLException(
                                "Could not generate experience ID.");
                    }

                    experienceId = keys.getInt(1);
                }
            }

            // Save rounds and their topic tags.
            if (experience.getRounds() != null) {

                for (int i = 0;
                     i < experience.getRounds().size(); i++) {

                    RoundDetail round =
                            experience.getRounds().get(i);

                    if (round == null
                            || round.getRoundNumber() != i + 1) {
                        throw new SQLException(
                                "Round numbers must be sequential.");
                    }

                    saveRound(con, experienceId, round);
                }
            }

            con.commit();

            experience.setExperienceId(experienceId);

            return experienceId;

        } catch (SQLException | RuntimeException e) {

            if (con != null) {
                try {
                    con.rollback();
                } catch (SQLException rollbackError) {
                    e.addSuppressed(rollbackError);
                }
            }

            throw new DataAccessException(
                    "Could not save interview experience.", e);

        } finally {

            if (con != null) {
                try {
                    con.setAutoCommit(true);
                    con.close();
                } catch (SQLException ignored) {
                    // Connection cleanup.
                }
            }
        }
    }

    // Save a round.
    private void saveRound(
            Connection con,
            int experienceId,
            RoundDetail round)
            throws SQLException {

        String sql =
                "INSERT INTO ROUND_DETAIL "
                + "(ExperienceID, RoundNumber, RoundType, "
                + "RoundMode, DurationMinutes, QuestionsAsked, "
                + "RoundDifficulty) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?)";

        try (PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, experienceId);
            ps.setInt(2, round.getRoundNumber());

            ps.setString(
                    3,
                    toDatabaseRoundType(round.getRoundType()));

            ps.setString(
                    4,
                    toDatabaseMode(round.getMode()));

            if (round.getDurationMinutes() > 0) {
                ps.setInt(5, round.getDurationMinutes());
            } else {
                ps.setNull(5, java.sql.Types.INTEGER);
            }

            ps.setString(6, round.getQuestionsAsked());

            ps.setString(
                    7,
                    toDatabaseDifficulty(round.getDifficulty()));

            ps.executeUpdate();
        }

        if (round.getTopicTags() != null) {

            for (TopicTag tag : round.getTopicTags()) {

                if (tag == null || tag.getTagName() == null
                        || tag.getTagName().trim().isEmpty()) {
                    continue;
                }

                int tagId = getOrCreateTag(con, tag);

                saveRoundTopic(
                        con,
                        experienceId,
                        round.getRoundNumber(),
                        tagId);
            }
        }
    }

    // Find an existing topic tag or create it.
    private int getOrCreateTag(
            Connection con,
            TopicTag tag)
            throws SQLException {

        String selectSql =
                "SELECT TagID FROM TOPIC_TAG WHERE TagName = ?";

        try (PreparedStatement ps =
                     con.prepareStatement(selectSql)) {

            ps.setString(1, tag.getTagName().trim());

            try (ResultSet rs = ps.executeQuery()) {

                if (rs.next()) {
                    int tagId = rs.getInt("TagID");
                    tag.setTagId(tagId);
                    return tagId;
                }
            }
        }

        String insertSql =
                "INSERT INTO TOPIC_TAG (TagName) VALUES (?)";

        try (PreparedStatement ps =
                     con.prepareStatement(
                             insertSql,
                             Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, tag.getTagName().trim());
            ps.executeUpdate();

            try (ResultSet keys = ps.getGeneratedKeys()) {

                if (!keys.next()) {
                    throw new SQLException(
                            "Could not generate topic tag ID.");
                }

                int tagId = keys.getInt(1);
                tag.setTagId(tagId);

                return tagId;
            }
        }
    }

    // Link a tag to a round.
    private void saveRoundTopic(
            Connection con,
            int experienceId,
            int roundNumber,
            int tagId)
            throws SQLException {

        String sql =
                "INSERT INTO ROUND_TOPIC "
                + "(ExperienceID, RoundNumber, TagID) "
                + "VALUES (?, ?, ?)";

        try (PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, experienceId);
            ps.setInt(2, roundNumber);
            ps.setInt(3, tagId);

            ps.executeUpdate();
        }
    }

    // Retrieve rounds and their tags.
    private List<RoundDetail> findRounds(
            Connection con,
            int experienceId)
            throws SQLException {

        Map<Integer, RoundDetail> rounds =
                new LinkedHashMap<>();

        String sql =
                "SELECT rd.RoundNumber, rd.RoundType, "
                + "rd.RoundMode, rd.DurationMinutes, "
                + "rd.QuestionsAsked, rd.RoundDifficulty, "
                + "tt.TagID, tt.TagName "
                + "FROM ROUND_DETAIL rd "
                + "LEFT JOIN ROUND_TOPIC rt "
                + "ON rd.ExperienceID = rt.ExperienceID "
                + "AND rd.RoundNumber = rt.RoundNumber "
                + "LEFT JOIN TOPIC_TAG tt "
                + "ON rt.TagID = tt.TagID "
                + "WHERE rd.ExperienceID = ? "
                + "ORDER BY rd.RoundNumber, tt.TagID";

        try (PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, experienceId);

            try (ResultSet rs = ps.executeQuery()) {

                while (rs.next()) {

                    int number = rs.getInt("RoundNumber");

                    RoundDetail round = rounds.get(number);

                    if (round == null) {

                        int duration =
                                rs.getInt("DurationMinutes");

                        if (rs.wasNull()) {
                            duration = 0;
                        }

                        round = new RoundDetail(
                                number,
                                fromDatabaseRoundType(
                                        rs.getString("RoundType")),
                                rs.getString("RoundMode"),
                                duration,
                                rs.getString("QuestionsAsked"),
                                fromDatabaseDifficulty(
                                        rs.getString("RoundDifficulty")),
                                new ArrayList<>());

                        rounds.put(number, round);
                    }

                    int tagId = rs.getInt("TagID");

                    if (!rs.wasNull()) {
                        round.getTopicTags().add(
                                new TopicTag(
                                        tagId,
                                        rs.getString("TagName")));
                    }
                }
            }
        }

        return new ArrayList<>(rounds.values());
    }

    // Save a helpful vote.
    public void saveVote(ExperienceVote vote)
            throws DataAccessException {

        if (vote == null) {
            throw new IllegalArgumentException(
                    "Vote cannot be null.");
        }

        String sql =
                "INSERT INTO EXPERIENCE_VOTE "
                + "(StudentID, ExperienceID, VotedAt) "
                + "VALUES (?, ?, ?)";

        try (Connection con = DBConnection.getConnection();
             PreparedStatement ps = con.prepareStatement(sql)) {

            ps.setInt(1, vote.getStudentId());
            ps.setInt(2, vote.getExperienceId());

            LocalDateTime votedAt = vote.getVotedAt();

            if (votedAt == null) {
                ps.setTimestamp(3, Timestamp.valueOf(
                        LocalDateTime.now()));
            } else {
                ps.setTimestamp(3, Timestamp.valueOf(votedAt));
            }

            ps.executeUpdate();

        } catch (SQLException e) {
            throw new DataAccessException(
                    "Could not save experience vote. "
                    + "The student may have already voted.", e);
        }
    }

    // Java difficulty to database text.
    private String toDatabaseDifficulty(Difficulty difficulty) {

        if (difficulty == null) {
            throw new IllegalArgumentException(
                    "Difficulty cannot be null.");
        }

        switch (difficulty) {
            case EASY:
                return "Easy";
            case MEDIUM:
                return "Medium";
            case HARD:
                return "Hard";
            default:
                throw new IllegalArgumentException(
                        "Unknown difficulty: " + difficulty);
        }
    }

    // Database text to Java difficulty.
    private Difficulty fromDatabaseDifficulty(String difficulty) {

        if (difficulty == null) {
            return null;
        }

        switch (difficulty.trim().toLowerCase()) {
            case "easy":
                return Difficulty.EASY;
            case "medium":
                return Difficulty.MEDIUM;
            case "hard":
                return Difficulty.HARD;
            default:
                throw new IllegalArgumentException(
                        "Unknown database difficulty: " + difficulty);
        }
    }

    // Database round type to Java enum.
    private RoundType fromDatabaseRoundType(String value) {

        if (value == null) {
            return null;
        }

        switch (value.trim().toLowerCase()) {
            case "technical":
                return RoundType.TECHNICAL;
            case "hr":
                return RoundType.HR;
            case "coding":
                return RoundType.CODING;
            case "group discussion":
                return RoundType.GD;
            case "aptitude":
                return RoundType.APTITUDE;
            default:
                throw new IllegalArgumentException(
                        "Unsupported database round type: " + value);
        }
    }

    // Java round type to database enum.
    private String toDatabaseRoundType(RoundType type) {

        if (type == null) {
            throw new IllegalArgumentException(
                    "Round type cannot be null.");
        }

        switch (type) {
            case TECHNICAL:
                return "Technical";
            case HR:
                return "HR";
            case CODING:
                return "Coding";
            case GD:
                return "Group Discussion";
            case APTITUDE:
                return "Aptitude";
            default:
                throw new IllegalArgumentException(
                        "This round type is not supported by the database: "
                        + type);
        }
    }

    // Validate round mode.
    private String toDatabaseMode(String mode)
            throws SQLException {

        if (mode == null || mode.equalsIgnoreCase("Online")) {
            return "Online";
        }

        if (mode.equalsIgnoreCase("Offline")) {
            return "Offline";
        }

        throw new SQLException(
                "Invalid round mode: " + mode);
    }
}
