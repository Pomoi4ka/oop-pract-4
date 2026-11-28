package impl.schedule;

import java.util.EnumMap;
import java.util.Map;
import java.util.List;
import java.util.ArrayList;
import java.util.Optional;
import java.time.LocalDateTime;
import java.time.Duration;

import impl.schedule.ScheduleException;

public class GroupSchedule {
    private WeekSchedule evenWeekDays;
    private WeekSchedule oddWeekDays;

    public GroupSchedule(EnumMap<Day, DaySchedule> days) {
        EnumMap<Day, DaySchedule> evenMap = new EnumMap<>(Day.class);
        EnumMap<Day, DaySchedule> oddMap = new EnumMap<>(Day.class);

        for (Map.Entry<Day, DaySchedule> entry : days.entrySet()) {
            Day day = entry.getKey();
            List<Lesson> odd = new ArrayList<>();
            List<Lesson> even = new ArrayList<>();
            for (Lesson lesson : entry.getValue().getLessons()) {
                switch (lesson.getWeek()) {
                case 1: odd.add(lesson); break;
                case 2: even.add(lesson); break;
                }
            }
            evenMap.put(day, new DaySchedule(even));
            oddMap.put(day, new DaySchedule(odd));
        }

        evenWeekDays = new WeekSchedule(evenMap);
        oddWeekDays = new WeekSchedule(oddMap);
    }

    public WeekSchedule getWeek(String week) throws ScheduleException {
        try {
            return getWeek(Integer.parseInt(week));
        } catch (NumberFormatException e) {
            throw new ScheduleException("invalid week number " + week);
        }
    }

    public WeekSchedule getWeek(int week) throws ScheduleException {
        if (week == 2) return evenWeekDays;
        if (week == 1) return oddWeekDays;
        throw new ScheduleException("invalid week number " + week);
    }

    private int getWeekNumber(LocalDateTime semesterStart) {
        return getWeekNumber(semesterStart, LocalDateTime.now());
    }

    private int getWeekNumber(LocalDateTime semesterStart, LocalDateTime at) {
        return 1 + (int)((Duration.between(semesterStart, at).toDays()/7)&1);
    }

    public WeekSchedule getWeek(LocalDateTime semesterStart) throws ScheduleException {
        return getWeek(semesterStart, LocalDateTime.now());
    }

    public WeekSchedule getWeek(LocalDateTime semesterStart, LocalDateTime at) throws ScheduleException {
        return getWeek(getWeekNumber(semesterStart, at));
    }

    public Optional<Lesson> getNextLesson(LocalDateTime semesterStart) {
        LocalDateTime now = LocalDateTime.now();
        long nowSec = Duration.between(semesterStart, now).getSeconds();
        long weekSec = 7L * 86400L;
        long nowPosInWeek = nowSec % weekSec;
        int  week = 2 - getWeekNumber(semesterStart, now);

        WeekSchedule[] cycle = new WeekSchedule[] { evenWeekDays, oddWeekDays };

        for (int weekOffset = 0; weekOffset < 3; weekOffset++) {
            final int weekOffsetForLambda = weekOffset;
            WeekSchedule ws = cycle[(weekOffset + week)&1];
            Optional<Lesson> found = ws.entrySet().stream()
                .flatMap(kv -> kv.getValue().getLessons().stream()
                         .filter(l -> weekOffsetForLambda * weekSec
                                 + kv.getKey().ordinal() * 86400L
                                 + l.getStartTimeSecs() > nowPosInWeek))
                .findFirst();
            if (found.isPresent()) return found;
        }
        return Optional.empty();
    }

    @Override
    public String toString() {
        return "even(" + evenWeekDays + "), "
            + "odd(" + oddWeekDays + ")";
    }
}
