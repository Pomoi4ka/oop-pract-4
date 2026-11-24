package impl.commands;

import java.util.List;
import java.io.IOException;

import com.pengrad.telegrambot.model.Message;
import com.pengrad.telegrambot.request.BaseRequest;

import impl.schedule.ScheduleException;

public interface CommandExecutor {
    public List<? extends BaseRequest<?, ?>> run(Message message) throws IOException, ScheduleException;
}
