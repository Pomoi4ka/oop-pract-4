package impl.commands;

import java.util.List;
import java.time.LocalDateTime;

import com.pengrad.telegrambot.model.Message;
import com.pengrad.telegrambot.request.BaseRequest;
import com.pengrad.telegrambot.request.SendMessage;

import impl.schedule.ScheduleException;
import impl.schedule.ScheduleProvider;
import impl.schedule.Day;

public class TomorrowCommand implements CommandExecutor {
    private final ScheduleProvider provider;

    public TomorrowCommand(ScheduleProvider provider) {
        this.provider = provider;
    }

    @Override
    public List<? extends BaseRequest<?, ?>> run(Message msg) throws CommandException {
        long chatId = msg.chat().id();
        String[] command = msg.text().split(" ");
        if (command.length < 2)
            return List.of(new SendMessage(chatId, "syntax: " + command[0] + " groupNumber"));

        LocalDateTime tomorrow = LocalDateTime.now().plusDays(1);

        try {
            return provider.getGroupSchedule(Integer.parseInt(command[1]))
                .getWeek(provider.getCurrentSemesterStartWeekAligned(), tomorrow)
                .sendDay(chatId, Day.fromDayOfWeek(tomorrow.getDayOfWeek()));
        } catch (NumberFormatException | ScheduleException e) {
            throw new CommandException("ошибка команды", e);
        }
    }
}
