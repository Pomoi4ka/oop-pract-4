package impl.schedule;

import java.util.List;
import java.util.Collections;

public class DaySchedule {
    private List<Lesson> lessons;

    public List<Lesson> getLessons() {
        return Collections.unmodifiableList(lessons);
    }

    public DaySchedule(List<Lesson> lessons) {
        this.lessons = lessons;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        for (Lesson lesson : lessons) {
            sb.append(lesson + "\n");
        }

        return sb.toString();
    }
}
