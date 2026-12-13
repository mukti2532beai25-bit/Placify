import com.placement.enums.*;
import com.placement.model.*;
import com.placement.service.ExperienceService;
import com.placement.repository.DataStore;
import java.time.LocalDate;
import java.util.*;

public class TestExperienceService {
    public static void main(String[] args) {
        Application app = new Application(
            5, 3, 2, LocalDate.of(2026, 8, 26)
        );
        app.setStage(ApplicationStage.RESULT_DECLARED);
        app.setResult(ResultStatus.REJECT);

        TopicTag tag = new TopicTag(0, "SQL");

        RoundDetail round = new RoundDetail(
            1,
            RoundType.CODING,
            "Online",
            60,
            "SQL joins and query-writing questions",
            Difficulty.MEDIUM,
            new ArrayList<>(List.of(tag))
        );

        InterviewExperience experience = new InterviewExperience(
            0,
            Difficulty.MEDIUM,
            "Practise SQL joins and aggregate queries.",
            true,
            LocalDate.now(),
            new ArrayList<>(List.of(round))
        );

        ExperienceService service = new ExperienceService();

        boolean saved = service.logExperience(app, experience);

        System.out.println("Service result: " + saved);
        System.out.println("Generated Experience ID: "
                + experience.getExperienceId());
        System.out.println("DataStore contains experience: "
                + DataStore.experiences.contains(experience));
    }
}
