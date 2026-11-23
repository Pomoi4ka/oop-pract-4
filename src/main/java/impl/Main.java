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
import java.time.LocalDateTime;
import java.time.ZonedDateTime;
import java.time.Duration;
import java.time.DayOfWeek;

interface CommandExecutor {
    public List<BaseRequest> run(Message message) throws IOException, ScheduleException;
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

    public static Day fromDayOfWeek(DayOfWeek d) {
        return fromNumber(d.ordinal());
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

class WeekSchedule extends EnumMap<Day, DaySchedule> {
    public WeekSchedule() {
        super(Day.class);
    }

    public List<BaseRequest> sendDay(long id, Day day) {
        BaseRequest message = new SendMessage(id, "*" + day + "*\n" + get(day))
            .linkPreviewOptions(new LinkPreviewOptions().isDisabled(true))
            .parseMode(ParseMode.MarkdownV2);
        return List.of(message);
    }

    public List<BaseRequest> send(long id) {
        return entrySet().stream()
            .filter(kv -> !kv.getValue().getLessons().isEmpty())
            .flatMap(kv -> sendDay(id, kv.getKey()).stream())
            .collect(Collectors.toList());
    }
}

class GroupSchedule {
    private WeekSchedule evenWeekDays;
    private WeekSchedule oddWeekDays;

    public GroupSchedule(EnumMap<Day, DaySchedule> days) {
        evenWeekDays = new WeekSchedule();
        oddWeekDays = new WeekSchedule();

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

    public WeekSchedule getWeek(String week) {
        return getWeek(Integer.parseInt(week));
    }

    public WeekSchedule getWeek(int week) {
        return week == 2 ? evenWeekDays
            : week == 1 ? oddWeekDays
            : null;
    }

    @Override
    public String toString() {
        return "even(" + evenWeekDays + "), "
            + "odd(" + oddWeekDays + ")";
    }
}

class ScheduleException extends Exception {
    public ScheduleException(String message) {
        super(message);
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

interface ScheduleProvider {
    public default GroupSchedule getGroupSchedule(String group) throws ScheduleException, IOException {
        return getGroupSchedule(Integer.parseInt(group));
    }

    public LocalDateTime getCurrentSemesterStart() throws ScheduleException, IOException;
    public GroupSchedule getGroupSchedule(int group) throws ScheduleException, IOException;
}

class ScheduleRequester implements ScheduleProvider {
    private final OkHttpClient client;
    private final Gson gson;

    // TODO: cache

    public ScheduleRequester() {
        gson = new GsonBuilder()
            .registerTypeAdapter(GroupSchedule.class, new GroupScheduleDeserializer())
            .create();
        client = new OkHttpClient();
    }

    @Override
    public LocalDateTime getCurrentSemesterStart() throws ScheduleException, IOException {
        Request request = new Request.Builder()
            .url("https://digital.etu.ru/api/mobile/semester?season=current&year=current&scheduleId=publicated")
            .build();

        JsonObject jsonBody;

        try (Response response = client.newCall(request).execute()) {
            jsonBody = gson.fromJson(response.body().string(), JsonObject.class);
        }

        JsonElement startDate = jsonBody.get("startDate");
        if (startDate == null) throw new ScheduleException("API changed");
        if (!startDate.isJsonPrimitive()) throw new ScheduleException("API changed");
        try {
            return ZonedDateTime.parse(startDate.getAsString()).toLocalDateTime();
        } catch (java.time.format.DateTimeParseException e) {
            throw new ScheduleException("API changed");
        }
    }

    @Override
    public GroupSchedule getGroupSchedule(int group) throws ScheduleException, IOException {
        Map<Integer, GroupSchedule> sched;
        Request request = new Request.Builder()
            .url("https://digital.etu.ru/api/mobile/schedule?groupNumber=" + group)
            .build();

        try (Response response = client.newCall(request).execute()) {
            Type schedType = new TypeToken<Map<Integer, GroupSchedule>>() {}.getType();
            sched = gson.fromJson(response.body().string(), schedType);
        }

        GroupSchedule groupSched = sched.get(group);
        if (groupSched == null) throw new ScheduleException("no such group " + group);
        return groupSched;
    }
}

class AllWeekScheduleCommand implements CommandExecutor {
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
            .flatMap(c -> {
                    try {
                        return c.executor.run(message)
                            .stream()
                            .map(r -> bot.execute(r))
                            .filter(r -> !r.isOk())
                            .findFirst();
                    } catch (IOException e) {
                        System.err.println(e);
                        return Optional.empty();
                    } catch (ScheduleException|NumberFormatException e) {
                        return Optional.of(bot.execute(new SendMessage(message.chat().id(), "Ошибка: " + e.getMessage())))
                            .filter(r -> !r.isOk());
                    }
                })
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
        registerCommand("/all", "Расписание на всю неделю", new AllWeekScheduleCommand(schedProvider));
        registerCommand("/tomorrow", "Расписание на завтра", (msg) -> {
                String[] command = msg.text().split(" ");
                if (command.length < 2)
                    return List.of(new SendMessage(msg.chat().id(), "syntax: " + command[0] + " groupNumber"));


                LocalDateTime now = LocalDateTime.now();
                LocalDateTime semesterStart = schedProvider.getCurrentSemesterStart();
                bot.execute(new SendMessage(msg.chat().id(), Duration.between(semesterStart, now).toDays()+""));
                int weekNumber = (int)(Duration.between(semesterStart, now).toDays()/7)&1 + 1;
                System.out.printf("Week number: " + weekNumber);
                WeekSchedule week = schedProvider.getGroupSchedule(Integer.parseInt(command[1]))
                    .getWeek(weekNumber);
                return week.sendDay(msg.chat().id(), Day.fromDayOfWeek(now.getDayOfWeek().plus(1)));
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
