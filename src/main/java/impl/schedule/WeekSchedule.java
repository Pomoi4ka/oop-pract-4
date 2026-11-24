package impl.schedule;

import com.pengrad.telegrambot.request.SendMessage;
import com.pengrad.telegrambot.request.BaseRequest;
import com.pengrad.telegrambot.model.LinkPreviewOptions;
import com.pengrad.telegrambot.model.request.ParseMode;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.List;
import java.util.stream.Collectors;

public class WeekSchedule {
    private EnumMap<Day, DaySchedule> days;

    public WeekSchedule(EnumMap<Day, DaySchedule> days) {
        this.days = days;
    }

    public Set<Map.Entry<Day, DaySchedule>> entrySet() {
        return days.entrySet();
    }

    public List<? extends BaseRequest<?, ?>> sendDay(long id, Day day) {
        DaySchedule daySched = days.get(day);
        String daySchedRender = (daySched == null || daySched.getLessons().isEmpty())
            ? "Нет пар"
            : daySched.toString();

        SendMessage message = new SendMessage(id, "*" + day + "*\n" + daySchedRender)
            .linkPreviewOptions(new LinkPreviewOptions().isDisabled(true))
            .parseMode(ParseMode.MarkdownV2);
        return List.of(message);
    }

    public List<? extends BaseRequest<?, ?>> send(long id) {
        return days.entrySet().stream()
            .filter(kv -> !kv.getValue().getLessons().isEmpty())
            .flatMap(kv -> sendDay(id, kv.getKey()).stream())
            .collect(Collectors.toList());
    }
}
