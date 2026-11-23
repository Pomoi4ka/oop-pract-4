import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import com.pengrad.telegrambot.*;
import com.pengrad.telegrambot.request.SetMyCommands;
import com.pengrad.telegrambot.request.SendMessage;
import com.pengrad.telegrambot.request.BaseRequest;
import com.pengrad.telegrambot.model.Update;
import com.pengrad.telegrambot.model.Message;
import com.pengrad.telegrambot.model.BotCommand;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.google.gson.JsonElement;

import java.lang.reflect.Type;
import java.io.IOException;
import java.util.Optional;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Collections;
import java.net.Proxy;
import java.net.InetSocketAddress;
import java.net.URI;

interface CommandExecutor {
    public BaseRequest run(Message message);
}

class CommandDescriptor {
    public final String description;
    public final CommandExecutor executor;

    public CommandDescriptor(String description, CommandExecutor exec) {
        this.description = description;
        this.executor = exec;
    }
}

class LessonSchema {
    public String name;
    public String room;
    public String url;
    public int week;
    public int start_time_seconds;
    public int end_time_seconds;
}

class DayScheduleSchema {
    public String name;
    public List<LessonSchema> lessons;
}

class GroupScheduleSchema {
    public Map<Integer, DayScheduleSchema> days;
}

class ScheduleResponseSchema extends HashMap<Integer, GroupScheduleSchema> {}

class ScheduleRequester {
    private final OkHttpClient client;
    private final Gson gson;

    // TODO: cache

    public ScheduleRequester() {
        gson   = new Gson();
        client = new OkHttpClient();
    }

    public GroupScheduleSchema getGroupSchedule(int group) throws IOException {
        Request request = new Request.Builder()
            .url("https://digital.etu.ru/api/mobile/schedule?groupNumber=" + group)
            .build();
        ScheduleResponseSchema sched;

        try (Response response = client.newCall(request).execute()) {
            Type schedType = new TypeToken<ScheduleResponseSchema>() {}.getType();
            sched = gson.fromJson(response.body().string(), schedType);
        }

        return sched.get(group);
    }
}

public class Main {
    private static final Map<String, CommandDescriptor> commands;
    static {
        Map<String, CommandDescriptor> cmds = new HashMap<>();
        cmds.put("/near_lesson", new CommandDescriptor("Get near lesson schedule", (msg) -> new SendMessage(msg.chat().id(), "hello")));
        commands = Collections.unmodifiableMap(cmds);
    }

    private final TelegramBot bot;

    private Main() {
        String token = System.getenv("TOKEN");
        if (token == null) {
            System.err.println("error: TOKEN env var is not set");
            System.exit(1);
        }

        OkHttpClient.Builder builder = new OkHttpClient.Builder();

        String socksProxy = System.getenv("SOCKS_PROXY");
        if (socksProxy != null) {
            URI u = URI.create("socks5://" + socksProxy);
            int port = u.getPort() == -1 ? 1080 : u.getPort();
            Proxy proxy = new Proxy(Proxy.Type.SOCKS, InetSocketAddress.createUnresolved(u.getHost(), port));
            builder = builder.proxy(proxy);
        }

        bot = new TelegramBot.Builder(token).okHttpClient(builder.build()).build();
    }

    private void standardErrorHandler(TelegramException e) {
        if (e.response() != null) {
            // got bad response from telegram
            e.response().errorCode();
            e.response().description();
        } else {
            // probably network error
            e.printStackTrace();
        }
    }

    private void processMessage(Message message) {
        CommandDescriptor cmd = commands.get(message.text());
        if (cmd != null) {
            bot.execute(cmd.executor.run(message));
        }
    }

    private int processUpdates(List<Update> updates) {
        for (Update update : updates) {
            Message message = update.message();
            if (message != null) processMessage(message);
        }

        return UpdatesListener.CONFIRMED_UPDATES_ALL;
    }

    private void run() {
        bot.execute(new SetMyCommands(commands
            .entrySet()
            .stream()
            .map(kv -> new BotCommand(kv.getKey(), kv.getValue().description))
            .toArray(BotCommand[]::new)));
        bot.setUpdatesListener(this::processUpdates, this::standardErrorHandler);
    }

    public static void main(String[] args) {
        new Main().run();
    }
}
