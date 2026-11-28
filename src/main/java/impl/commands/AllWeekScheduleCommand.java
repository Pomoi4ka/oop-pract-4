package impl.commands;

import java.io.IOException;
import java.util.List;

import com.pengrad.telegrambot.model.Message;
import com.pengrad.telegrambot.request.BaseRequest;
import com.pengrad.telegrambot.request.SendMessage;

import impl.schedule.ScheduleException;
import impl.schedule.ScheduleProvider;

public class AllWeekScheduleCommand implements CommandExecutor {
    private final ScheduleProvider provider;

    public AllWeekScheduleCommand(ScheduleProvider provider) {
        this.provider = provider;
    }

    @Override
    public List<? extends BaseRequest<?, ?>> run(Message msg) throws CommandException {
        long chatId = msg.chat().id();
        String[] command = msg.text().split(" ");
        if (command.length < 3)
            return List.of(new SendMessage(chatId, "syntax: " + command[0] + " weekNumber groupNumber"));

        try {
            return provider
                .getGroupSchedule(command[2])
                .getWeek(command[1])
                .send(chatId);
        } catch (ScheduleException e) {
            throw new CommandException("ошибка команды", e);
        }
    }
}
