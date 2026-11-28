package impl.commands;


import java.io.IOException;
import java.util.List;

import com.pengrad.telegrambot.model.Message;
import com.pengrad.telegrambot.request.BaseRequest;
import com.pengrad.telegrambot.request.SendMessage;

import impl.schedule.ScheduleException;
import impl.schedule.ScheduleProvider;
import impl.schedule.Day;

public class DayCommand implements CommandExecutor {
    private final ScheduleProvider provider;

    public DayCommand(ScheduleProvider provider) {
        this.provider = provider;
    }

    @Override
    public List<? extends BaseRequest<?, ?>> run(Message msg) throws CommandException {
        long chatId = msg.chat().id();
        String[] command = msg.text().split(" ");
        if (command.length < 4)
            return List.of(new SendMessage(chatId, "syntax: " + command[0] + " day weekNumber groupNumber"));

        Day day = Day.fromName(command[1]);
        if (day == null)
            return List.of(new SendMessage(chatId, "day expected to be (monday, tuesday, ...)"));

        try {
            return provider
                .getGroupSchedule(command[3])
                .getWeek(command[2])
                .sendDay(chatId, day);
        } catch (ScheduleException e) {
            throw new CommandException("ошибка команды", e);
        }
    }
}
