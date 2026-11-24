package impl.schedule;

import java.time.DayOfWeek;

public enum Day {
    Monday,
    Tuesday,
    Wednesday,
    Thursday,
    Friday,
    Saturday,
    Sunday;

    @Override
    public String toString() {
        switch (this) {
        case Monday: return "Понедельник";
        case Tuesday: return "Вторник";
        case Wednesday: return "Среда";
        case Thursday: return "Четверг";
        case Friday: return "Пятница";
        case Saturday: return "Суббота";
        case Sunday: return "Воскресенье";
        }
        return null;
    }

    public static Day fromName(String name) {
        switch (name) {
        case "monday": return Monday;
        case "tuesday": return Tuesday;
        case "wednesday": return Wednesday;
        case "thursday": return Thursday;
        case "friday": return Friday;
        case "saturday": return Saturday;
        case "sunday": return Sunday;
        }
        return null;
    }

    public static Day fromNumber(int n) {
        switch (n) {
        case 0: return Monday;
        case 1: return Tuesday;
        case 2: return Wednesday;
        case 3: return Thursday;
        case 4: return Friday;
        case 5: return Saturday;
        case 6: return Sunday;
        }
        return null;
    }

    public static Day fromDayOfWeek(DayOfWeek d) {
        return fromNumber(d.getValue() - 1);
    }
}
