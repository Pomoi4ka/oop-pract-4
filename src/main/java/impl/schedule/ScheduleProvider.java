package impl.schedule;

import java.io.IOException;
import java.time.LocalDateTime;

public interface ScheduleProvider {
    public default GroupSchedule getGroupSchedule(String group) throws ScheduleException, IOException {
        return getGroupSchedule(Integer.parseInt(group));
    }

    public default LocalDateTime getCurrentSemesterStartWeekAligned() throws ScheduleException, IOException {
        LocalDateTime start = getCurrentSemesterStart();
        return start.minusSeconds((start.getDayOfWeek().ordinal() - 1)*86400);
    }

    public LocalDateTime getCurrentSemesterStart() throws ScheduleException, IOException;
    public GroupSchedule getGroupSchedule(int group) throws ScheduleException, IOException;
}
