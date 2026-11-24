package impl.schedule;

import java.time.LocalTime;

import impl.MarkdownUtilities;

public class Lesson {
    private String name;
    private String room;
    private String url;
    private String subjectType;
    private int week;
    private int startTimeSeconds;
    private int endTimeSeconds;

    public Lesson(String name, String room, String url, String subjectType, int week, int startTimeSeconds, int endTimeSeconds) {
        this.name = name;
        this.room = room;
        this.url = url;
        this.subjectType = subjectType;
        this.week = week;
        this.startTimeSeconds = startTimeSeconds;
        this.endTimeSeconds = endTimeSeconds;
    }

    public int getEndTimeSecs() {
        return endTimeSeconds;
    }

    public int getStartTimeSecs() {
        return startTimeSeconds;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        if (room != null && !room.isEmpty())
            sb.append("Ауд\\. " + MarkdownUtilities.markdownAssEscaper(room) + " — ");
        String startTime = LocalTime.ofSecondOfDay(startTimeSeconds).toString();
        sb.append("\\(" + startTime + "\\) ");
        sb.append(MarkdownUtilities.markdownAssEscaper(name) + " " + MarkdownUtilities.markdownAssEscaper(subjectType));
        if (url != null) sb.append("\\([ссылка]("+url+")\\)");
        return sb.toString();
    }

    public int getWeek() {
        return week;
    }
}
