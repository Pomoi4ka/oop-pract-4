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
import com.google.gson.JsonPrimitive;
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
import java.util.Set;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Collections;
import java.util.function.BiFunction;
import java.net.Proxy;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.ZoneId;
import java.time.OffsetDateTime;
import java.time.LocalDateTime;
import java.time.LocalTime;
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

class MarkdownUtilities {
    public static String markdownAssEscaper(String s) {
        return s.replaceAll("([_*\\[\\]()~`>#+\\-=|{}.!\\\\])", "\\\\$1");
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

    public static Day fromName(String name) {
        switch (name) {
        case "monday": return Monday;
        case "tuesday": return Tuesday;
        case "wednesday": return Wednesday;
        case "thursday": return Thursday;
        case "friday": return Friday;
        case "saturday": return Saturday;
        case "sunday": return Sunday;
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
        return fromNumber(d.getValue() - 1);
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

    public int getEndTimeSecs() {
        return endTimeSeconds;
    }

    public int getStartTimeSecs() {
        return startTimeSeconds;
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        if (room != null && !room.isEmpty())
            sb.append("Ауд\\. " + MarkdownUtilities.markdownAssEscaper(room) + " — ");
        String startTime = LocalTime.ofSecondOfDay(startTimeSeconds).toString();
        sb.append("\\(" + startTime + "\\) ");
        sb.append(MarkdownUtilities.markdownAssEscaper(name) + " " + MarkdownUtilities.markdownAssEscaper(subjectType));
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

class WeekSchedule {
    private EnumMap<Day, DaySchedule> days;

    public WeekSchedule(EnumMap<Day, DaySchedule> days) {
        this.days = days;
    }

    public Set<Map.Entry<Day, DaySchedule>> entrySet() {
        return days.entrySet();
    }

    public List<BaseRequest> sendDay(long id, Day day) {
        DaySchedule daySched = days.get(day);
        String daySchedRender = (daySched == null || daySched.getLessons().isEmpty())
            ? "Нет пар"
            : daySched.toString();

        BaseRequest message = new SendMessage(id, "*" + day + "*\n" + daySchedRender)
            .linkPreviewOptions(new LinkPreviewOptions().isDisabled(true))
            .parseMode(ParseMode.MarkdownV2);
        return List.of(message);
    }

    public List<BaseRequest> send(long id) {
        return days.entrySet().stream()
            .filter(kv -> !kv.getValue().getLessons().isEmpty())
            .flatMap(kv -> sendDay(id, kv.getKey()).stream())
            .collect(Collectors.toList());
    }
}

class GroupSchedule {
    private WeekSchedule evenWeekDays;
    private WeekSchedule oddWeekDays;

    public GroupSchedule(EnumMap<Day, DaySchedule> days) {
        EnumMap<Day, DaySchedule> evenMap = new EnumMap<>(Day.class);
        EnumMap<Day, DaySchedule> oddMap = new EnumMap<>(Day.class);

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
            evenMap.put(day, new DaySchedule(even));
            oddMap.put(day, new DaySchedule(odd));
        }

        evenWeekDays = new WeekSchedule(evenMap);
        oddWeekDays = new WeekSchedule(oddMap);
    }

    public WeekSchedule getWeek(String week) throws ScheduleException {
        return getWeek(Integer.parseInt(week));
    }

    public WeekSchedule getWeek(int week) throws ScheduleException {
        if (week == 2) return evenWeekDays;
        if (week == 1) return oddWeekDays;
        throw new ScheduleException("invalid week number " + week);
    }

    private int getWeekNumber(LocalDateTime semesterStart) {
        return getWeekNumber(semesterStart, LocalDateTime.now());
    }

    private int getWeekNumber(LocalDateTime semesterStart, LocalDateTime at) {
        return 1 + (int)((Duration.between(semesterStart, at).toDays()/7)&1);
    }

    public WeekSchedule getWeek(LocalDateTime semesterStart) throws ScheduleException {
        return getWeek(semesterStart, LocalDateTime.now());
    }

    public WeekSchedule getWeek(LocalDateTime semesterStart, LocalDateTime at) throws ScheduleException {
        return getWeek(getWeekNumber(semesterStart, at));
    }

    public Optional<Lesson> getNextLesson(LocalDateTime semesterStart) {
        LocalDateTime now = LocalDateTime.now();
        long nowSec = Duration.between(semesterStart, now).getSeconds();
        long weekSec = 7L * 86400L;
        long nowPosInWeek = nowSec % weekSec;
        int  week = 2 - getWeekNumber(semesterStart, now);

        WeekSchedule[] cycle = new WeekSchedule[] { evenWeekDays, oddWeekDays };

        for (int weekOffset = 0; weekOffset < 3; weekOffset++) {
            final int weekOffsetForLambda = weekOffset;
            WeekSchedule ws = cycle[(weekOffset + week)&1];
            Optional<Lesson> found = ws.entrySet().stream()
                .flatMap(kv -> kv.getValue().getLessons().stream()
                         .filter(l -> weekOffsetForLambda * weekSec
                                 + kv.getKey().ordinal() * 86400L
                                 + l.getStartTimeSecs() > nowPosInWeek))
                .findFirst();
            if (found.isPresent()) return found;
        }
        return Optional.empty();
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

    public ScheduleException(String message, Throwable cause) {
        super(message, cause);
    }
}

class LessonDeserializer implements JsonDeserializer<Lesson> {
    @Override
    public Lesson deserialize(JsonElement json, Type t, JsonDeserializationContext ctx) {
        JsonObject obj = json.getAsJsonObject();
        String name          = ctx.deserialize(obj.get("name"), String.class);
        String room          = ctx.deserialize(obj.get("room"), String.class);
        String url           = ctx.deserialize(obj.get("url"), String.class);
        String subjectType   = ctx.deserialize(obj.get("subjectType"), String.class);
        int week             = ctx.deserialize(obj.get("week"), Integer.class);
        int startTimeSeconds = ctx.deserialize(obj.get("start_time_seconds"), Integer.class);
        int endTimeSeconds   = ctx.deserialize(obj.get("end_time_seconds"), Integer.class);
        return new Lesson(name, room, url, subjectType, week, startTimeSeconds, endTimeSeconds);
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

    private LocalDateTime semesterStart;
    private LocalDateTime semesterEnd;

    private class Cache extends LinkedHashMap<Integer, GroupSchedule> {
        private static final int CACHE_CAPACITY = 10;

        public Cache() {
            super(CACHE_CAPACITY, 0.75f, true);
        }

        protected boolean removeEldestEntry(Map.Entry eldest) {
            return size() > CACHE_CAPACITY;
        }
    }

    private Cache scheduleCache;

    public ScheduleRequester() {
        gson = new GsonBuilder()
            .registerTypeAdapter(GroupSchedule.class, new GroupScheduleDeserializer())
            .registerTypeAdapter(Lesson.class, new LessonDeserializer())
            .create();
        client = new OkHttpClient();
        scheduleCache = new Cache();
    }

    private void updateCurrentSemesterInfo() throws ScheduleException, IOException {
        Request request = new Request.Builder()
            .url("https://digital.etu.ru/api/mobile/semester?season=current&year=current&scheduleId=publicated")
            .build();

        JsonObject jsonBody;

        try (Response response = client.newCall(request).execute()) {
            jsonBody = gson.fromJson(response.body().string(), JsonObject.class);
        }

        JsonPrimitive startDateJson = jsonBody.getAsJsonPrimitive("startDate");
        if (startDateJson == null) throw new ScheduleException("API changed");
        if (!startDateJson.isString()) throw new ScheduleException("API changed");
        JsonPrimitive endDateJson = jsonBody.getAsJsonPrimitive("endDate");
        if (endDateJson == null) throw new ScheduleException("API changed");
        if (!endDateJson.isString()) throw new ScheduleException("API changed");
        try {
            semesterStart = OffsetDateTime.parse(startDateJson.getAsString()).toLocalDateTime();
            semesterEnd = OffsetDateTime.parse(endDateJson.getAsString()).toLocalDateTime();
        } catch (java.time.format.DateTimeParseException e) {
            throw new ScheduleException("API changed", e);
        }
    }

    @Override
    public LocalDateTime getCurrentSemesterStart() throws ScheduleException, IOException {
        if (semesterStart == null || semesterEnd == null)
            updateCurrentSemesterInfo();

        if (LocalDateTime.now().isAfter(semesterEnd))
            updateCurrentSemesterInfo();

        return semesterStart;
    }

    private GroupSchedule fetchGroupSchedule(int group) throws ScheduleException, IOException {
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

    @Override
    public GroupSchedule getGroupSchedule(int group) throws ScheduleException, IOException {
        GroupSchedule gs = scheduleCache.get(group);
        if (gs != null) return gs;
        gs = fetchGroupSchedule(group);
        scheduleCache.put(group, gs);
        return gs;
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

class TomorrowCommand implements CommandExecutor {
    private final ScheduleProvider provider;

    public TomorrowCommand(ScheduleProvider provider) {
        this.provider = provider;
    }

    @Override
    public List<BaseRequest> run(Message msg) throws IOException, ScheduleException {
        String[] command = msg.text().split(" ");
        if (command.length < 2)
            return List.of(new SendMessage(msg.chat().id(), "syntax: " + command[0] + " groupNumber"));

        LocalDateTime tomorrow = LocalDateTime.now().plusDays(1);

        return provider.getGroupSchedule(Integer.parseInt(command[1]))
            .getWeek(provider.getCurrentSemesterStart(), tomorrow)
            .sendDay(msg.chat().id(), Day.fromDayOfWeek(tomorrow.getDayOfWeek()));
    }
}

class NearLessonCommand implements CommandExecutor {
    private final ScheduleProvider provider;

    public NearLessonCommand(ScheduleProvider provider) {
        this.provider = provider;
    }

    @Override
    public List<BaseRequest> run(Message msg) throws IOException, ScheduleException {
        String[] command = msg.text().split(" ");
        if (command.length < 2)
            return List.of(new SendMessage(msg.chat().id(), "syntax: " + command[0] + " groupNumber"));

        return List.of(new SendMessage(msg.chat().id(),
                                       provider.getGroupSchedule(Integer.parseInt(command[1]))
                                       .getNextLesson(provider.getCurrentSemesterStart())
                                       .map(l -> l.toString()).orElse("Расписание пустое"))
                       .linkPreviewOptions(new LinkPreviewOptions().isDisabled(true))
                       .parseMode(ParseMode.MarkdownV2));
    }
}

class DayCommand implements CommandExecutor {
    private final ScheduleProvider provider;

    public DayCommand(ScheduleProvider provider) {
        this.provider = provider;
    }

    @Override
    public List<BaseRequest> run(Message msg) throws IOException, ScheduleException {
        String[] command = msg.text().split(" ");
        if (command.length < 4)
            return List.of(new SendMessage(msg.chat().id(), "syntax: " + command[0] + " day weekNumber groupNumber"));

        Day day = Day.fromName(command[1]);
        if (day == null)
            return List.of(new SendMessage(msg.chat().id(), "day expected to be (monday, tuesday, ...)"));

        return provider
            .getGroupSchedule(command[3])
            .getWeek(command[2])
            .sendDay(msg.chat().id(), day);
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
            System.err.println("telegram " + e.response().errorCode() + ": " + e.response().description());
        } else {
            // probably network error
            e.printStackTrace();
        }
    }

    private void processMessage(Message message) {
        if (message == null) return;
        String text = message.text();
        if (text == null) return;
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
                } catch (IOException | ScheduleException | NumberFormatException e) {
                    System.err.println("command error: " + e);
                    return Optional.of(bot.execute(new SendMessage(message.chat().id(), "Ошибка: " + e.getMessage())));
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
