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
    public List<BaseRequest> run(Message msg) throws IOException, ScheduleException {
        String[] command = msg.text().split(" ");
        if (command.length < 3)
            return List.of(new SendMessage(msg.chat().id(), "syntax: " + command[0] + " weekNumber groupNumber"));

        return provider
            .getGroupSchedule(command[2])
            .getWeek(command[1])
            .send(msg.chat().id());
    }
}
