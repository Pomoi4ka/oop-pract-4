package impl.schedule;

import java.io.IOException;
import java.time.LocalDateTime;

public interface ScheduleProvider {
    public default GroupSchedule getGroupSchedule(String group) throws ScheduleException, IOException {
        return getGroupSchedule(Integer.parseInt(group));
    }

    public LocalDateTime getCurrentSemesterStart() throws ScheduleException, IOException;
    public GroupSchedule getGroupSchedule(int group) throws ScheduleException, IOException;
}
