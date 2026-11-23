package impl;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import com.pengrad.telegrambot.*;
import com.pengrad.telegrambot.model.request.ParseMode;
import com.pengrad.telegrambot.request.SetMyCommands;
import com.pengrad.telegrambot.request.SendMessage;
import com.pengrad.telegrambot.request.BaseRequest;
import com.pengrad.telegrambot.model.Update;
import com.pengrad.telegrambot.model.Message;
import com.pengrad.telegrambot.model.BotCommand;
import com.pengrad.telegrambot.model.LinkPreviewOptions;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonDeserializationContext;

import java.lang.reflect.Type;
import java.io.IOException;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.Arrays;
import java.util.List;
import java.util.ArrayList;
import java.util.Map;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Collections;
import java.net.Proxy;
import java.net.InetSocketAddress;
import java.net.URI;

interface CommandExecutor {
    public List<BaseRequest> run(Message message);
}

class CommandDescriptor {
    public final String description;
    public final CommandExecutor executor;

    public CommandDescriptor(String description, CommandExecutor exec) {
        this.description = description;
        this.executor = exec;
    }
}

enum Day {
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
}

class Lesson {
    private String name;
    private String room;
    private String url;
    private String subjectType;
    private int week;
    private int startTimeSeconds;
    private int endTimeSeconds;

    public Lesson(String name, String room, String url, String subjectType, int week, int startTimeSeconds, int endTimeSeconds) {
        this.name = name;
        this.room = room;
        this.url = url;
        this.subjectType = subjectType;
        this.week = week;
        this.startTimeSeconds = startTimeSeconds;
        this.endTimeSeconds = endTimeSeconds;
    }

    private static String markdownAssEscaper(String s) {
        return s.replaceAll("([_*\\[\\]()~`>#+\\-=|{}.!\\\\])", "\\\\$1");
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        if (room != null && !room.isEmpty())
            sb.append("Ауд\\. " + markdownAssEscaper(room) + " — ");
        sb.append(markdownAssEscaper(name) + " " + subjectType);
        if (url != null) sb.append("\\([ссылка]("+url+")\\)");
        return sb.toString();
    }

    public int getWeek() {
        return week;
    }
}

class DaySchedule {
    private List<Lesson> lessons;

    public List<Lesson> getLessons() {
        return Collections.unmodifiableList(lessons);
    }

    public DaySchedule(List<Lesson> lessons) {
        this.lessons = lessons;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        for (Lesson lesson : lessons) {
            sb.append(lesson + "\n");
        }

        return sb.toString();
    }
}

class GroupSchedule {
    private EnumMap<Day, DaySchedule> evenWeekDays;
    private EnumMap<Day, DaySchedule> oddWeekDays;

    public GroupSchedule(EnumMap<Day, DaySchedule> days) {
        evenWeekDays = new EnumMap<>(Day.class);
        oddWeekDays = new EnumMap<>(Day.class);

        for (Map.Entry<Day, DaySchedule> entry : days.entrySet()) {
            Day day = entry.getKey();
            List<Lesson> odd = new ArrayList<>();
            List<Lesson> even = new ArrayList<>();
            for (Lesson lesson : entry.getValue().getLessons()) {
                switch (lesson.getWeek()) {
                case 1: odd.add(lesson); break;
                case 2: even.add(lesson); break;
                }
            }
            evenWeekDays.put(day, new DaySchedule(even));
            oddWeekDays.put(day, new DaySchedule(odd));
        }
    }

    public EnumMap<Day, DaySchedule> getEvenWeek() {
        return evenWeekDays;
    }

    public EnumMap<Day, DaySchedule> getOddWeek() {
        return oddWeekDays;
    }

    @Override
    public String toString() {
        return "even(" + evenWeekDays + "), "
            + "odd(" + oddWeekDays + ")";
    }
}

class GroupScheduleDeserializer implements JsonDeserializer<GroupSchedule> {
    @Override
    public GroupSchedule deserialize(JsonElement json, Type t, JsonDeserializationContext ctx) {
        EnumMap<Day, DaySchedule> days = new EnumMap<>(Day.class);
        JsonElement jsonDays = json.getAsJsonObject().get("days");

        for (Map.Entry<String, JsonElement> e : jsonDays.getAsJsonObject().entrySet()) {
            Day day = Day.fromNumber(Integer.parseInt(e.getKey()));
            if (day == null) continue;
            days.put(day, ctx.deserialize(e.getValue(), DaySchedule.class));
        }
        return new GroupSchedule(days);
    }
}

class ScheduleRequester {
    private final OkHttpClient client;
    private final Gson gson;

    // TODO: cache

    private ScheduleRequester() {
        gson   = new GsonBuilder()
            .registerTypeAdapter(GroupSchedule.class, new GroupScheduleDeserializer())
            .create();
        client = new OkHttpClient();
    }

    private static ScheduleRequester instance;

    public static ScheduleRequester getInstance() {
        if (instance == null)
            instance = new ScheduleRequester();
        return instance;
    }

    public GroupSchedule getGroupSchedule(int group) throws IOException {
        Map<Integer, GroupSchedule> sched;
        Request request = new Request.Builder()
            .url("https://digital.etu.ru/api/mobile/schedule?groupNumber=" + group)
            .build();

        try (Response response = client.newCall(request).execute()) {
            Type schedType = new TypeToken<Map<Integer, GroupSchedule>>() {}.getType();
            sched = gson.fromJson(response.body().string(), schedType);
        }

        return sched.get(group);
    }
}

public class Main {
    private final Map<String, CommandDescriptor> commands;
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
        commands = new HashMap<>();
    }

    private void registerCommand(String command, String description, CommandExecutor executor) {
        commands.put(command, new CommandDescriptor(description, executor));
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
        Arrays.asList(message.text().split(" "))
            .stream()
            .findFirst()
            .flatMap(e -> Optional.ofNullable(commands.get(e)))
            .flatMap(c -> c.executor
                       .run(message).stream()
                       .map(r -> bot.execute(r))
                       .filter(r -> !r.isOk())
                       .findFirst())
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
        registerCommand("/near_lesson", "Ближайшая пара", (msg) -> List.of(new SendMessage(msg.chat().id(), "hello")));
        registerCommand("/all", "Расписание на всю неделю", (msg) -> {
                String[] command = msg.text().split(" ");
                if (command.length < 3) return List.of(new SendMessage(msg.chat().id(), "bruh"));
                ScheduleRequester sr = ScheduleRequester.getInstance();
                try {
                    GroupSchedule sched = sr.getGroupSchedule(Integer.parseInt(command[2]));
                    EnumMap<Day, DaySchedule> week;
                    switch (command[1]) {
                    case "1": week = sched.getOddWeek(); break;
                    case "2": week = sched.getEvenWeek(); break;
                    default:
                        return List.of(new SendMessage(msg.chat().id(), "Week number is expected to be either \"1\" or \"2\""));
                    }

                    return week.entrySet().stream()
                        .filter(kv -> !kv.getValue().getLessons().isEmpty())
                        .map(kv -> new SendMessage(msg.chat().id(), "*" + kv.getKey() + "*\n" + kv.getValue())
                             .linkPreviewOptions(new LinkPreviewOptions().isDisabled(true))
                             .parseMode(ParseMode.MarkdownV2))
                        .collect(Collectors.toList());
                } catch (IOException|NumberFormatException e) {
                    return List.of(new SendMessage(msg.chat().id(), e.toString()));
                }
            });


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
