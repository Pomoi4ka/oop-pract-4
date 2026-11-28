package impl.commands;


import java.io.IOException;
import java.util.List;

import com.pengrad.telegrambot.model.Message;
import com.pengrad.telegrambot.model.LinkPreviewOptions;
import com.pengrad.telegrambot.model.request.ParseMode;
import com.pengrad.telegrambot.request.BaseRequest;
import com.pengrad.telegrambot.request.SendMessage;

import impl.schedule.ScheduleException;
import impl.schedule.ScheduleProvider;

public class NearLessonCommand implements CommandExecutor {
    private final ScheduleProvider provider;

    public NearLessonCommand(ScheduleProvider provider) {
        this.provider = provider;
    }

    @Override
    public List<? extends BaseRequest<?, ?>> run(Message msg) throws CommandException {
        long chatId = msg.chat().id();
        String[] command = msg.text().split(" ");
        if (command.length < 2)
            return List.of(new SendMessage(chatId, "syntax: " + command[0] + " groupNumber"));

        try {
        return List.of(new SendMessage(chatId,
                                       provider.getGroupSchedule(Integer.parseInt(command[1]))
                                       .getNextLesson(provider.getCurrentSemesterStartWeekAligned())
                                       .map(l -> l.toString()).orElse("Расписание пустое"))
                       .linkPreviewOptions(new LinkPreviewOptions().isDisabled(true))
                       .parseMode(ParseMode.MarkdownV2));
        } catch (NumberFormatException | ScheduleException e) {
            throw new CommandException("ошибка команды", e);
        }
    }
}
