package impl.schedule;

import java.time.LocalDateTime;

public interface ScheduleProvider {
    public default GroupSchedule getGroupSchedule(String group) throws ScheduleException {
        return getGroupSchedule(Integer.parseInt(group));
    }

    public default LocalDateTime getCurrentSemesterStartWeekAligned() throws ScheduleException {
        LocalDateTime start = getCurrentSemesterStart();
        return start.minusSeconds((start.getDayOfWeek().getValue() - 1)*86400);
    }

    public LocalDateTime getCurrentSemesterStart() throws ScheduleException;
    public GroupSchedule getGroupSchedule(int group) throws ScheduleException;
}
