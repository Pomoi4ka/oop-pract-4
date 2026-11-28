package impl;

import okhttp3.OkHttpClient;
import com.pengrad.telegrambot.*;
import com.pengrad.telegrambot.request.SetMyCommands;
import com.pengrad.telegrambot.request.SendMessage;
import com.pengrad.telegrambot.model.Update;
import com.pengrad.telegrambot.model.Message;
import com.pengrad.telegrambot.model.BotCommand;
import com.pengrad.telegrambot.model.LinkPreviewOptions;

import java.util.Optional;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.net.Proxy;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.LocalDateTime;
import java.time.DayOfWeek;

import impl.commands.CommandExecutor;
import impl.commands.CommandException;
import impl.commands.CommandDescriptor;
import impl.commands.AllWeekScheduleCommand;
import impl.commands.NearLessonCommand;
import impl.commands.DayCommand;
import impl.commands.TomorrowCommand;
import impl.commands.CalcCommand;

import impl.schedule.ScheduleProvider;
import impl.schedule.Day;
import impl.schedule.providers.ScheduleRequester;

import impl.MarkdownUtilities;

public class Main {
    private final Map<String, CommandDescriptor> commands;
    private final TelegramBot bot;

    private final ScheduleProvider schedProvider;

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
        commands = new HashMap<>();
        schedProvider = new ScheduleRequester();
    }

    private void registerCommand(String command, String description, CommandExecutor executor) {
        commands.put(command, new CommandDescriptor(description, executor));
    }

    private void standardErrorHandler(TelegramException e) {
        if (e.response() != null) {
            System.err.println("telegram " + e.response().errorCode() + ": " + e.response().description());
        } else {
            // probably network error
            e.printStackTrace();
        }
    }

    private void processMessage(Message message) {
        long chatId = message.chat().id();
        if (message == null) return;
        String text = message.text();
        if (text == null) return;
        String command = message.text().split(" ")[0]; // it's fine empty message is not possible
        Optional.ofNullable(commands.get(command))
            .flatMap(c -> {
                try {
                    return c.executor.run(message)
                        .stream()
                        .map(r -> bot.execute(r))
                        .filter(r -> !r.isOk())
                        .findFirst();
                } catch (CommandException e) {
                    System.err.println("command error: " + e);
                    String errorMessage = "Ошибка: " + e.getMessage() + "\n"
                        + "Причина: " + e.getCause().getMessage();
                    return Optional.of(bot.execute(new SendMessage(chatId, errorMessage)));
                }
            })
            .filter(r -> !r.isOk())
            .ifPresent(r -> System.err.println(r.description()));
    }

    private int processUpdates(List<Update> updates) {
        for (Update update : updates) {
            Message message = update.message();
            if (message != null) processMessage(message);
        }

        return UpdatesListener.CONFIRMED_UPDATES_ALL;
    }

    private void run() {
        registerCommand("/near_lesson", "Ближайшая пара", new NearLessonCommand(schedProvider));
        registerCommand("/all", "Расписание на всю неделю", new AllWeekScheduleCommand(schedProvider));
        registerCommand("/tomorrow", "Расписание на завтра", new TomorrowCommand(schedProvider));
        registerCommand("/day", "Расписание на день", new DayCommand(schedProvider));
        registerCommand("/calc", "Калькулятор", new CalcCommand());

        bot.setUpdatesListener(this::processUpdates, this::standardErrorHandler);
        bot.execute(new SetMyCommands(commands
                    .entrySet()
                    .stream()
                    .map(kv -> new BotCommand(kv.getKey(), kv.getValue().description))
                    .toArray(BotCommand[]::new)));
    }

    public static void main(String[] args) {
        new Main().run();
    }
}
