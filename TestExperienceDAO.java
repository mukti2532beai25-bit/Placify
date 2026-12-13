import com.placement.dao.ExperienceDAO;
import com.placement.enums.*;
import com.placement.model.*;
import java.time.LocalDate;
import java.util.*;

public class TestExperienceDAO {
    public static void main(String[] args) {
        try {
            Application app = new Application(
                3, 4, 1, LocalDate.of(2026, 8, 14)
            );
            app.setStage(ApplicationStage.RESULT_DECLARED);
            app.setResult(ResultStatus.REJECT);

            TopicTag tag = new TopicTag(0, "Java");

            RoundDetail round = new RoundDetail(
                1,
                RoundType.TECHNICAL,
                "Offline",
                45,
                "Java OOP concepts and coding questions",
                Difficulty.MEDIUM,
                new ArrayList<>(List.of(tag))
            );

            InterviewExperience experience = new InterviewExperience(
                0,
                Difficulty.MEDIUM,
                "Revise Java fundamentals and practise coding.",
                false,
                LocalDate.now(),
                new ArrayList<>(List.of(round))
            );

            experience.setApplicationId(3);

            ExperienceDAO dao = new ExperienceDAO();
            int id = dao.saveExperience(experience, app);

            System.out.println("SUCCESS: Experience saved!");
            System.out.println("Generated Experience ID: " + id);
            System.out.println("Topic Tag ID: " + tag.getTagId());

        } catch (Exception e) {
            System.out.println("TEST FAILED: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
