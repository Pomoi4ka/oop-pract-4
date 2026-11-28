package impl.schedule.providers;

import java.lang.reflect.Type;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.google.gson.reflect.TypeToken;

import impl.schedule.ScheduleProvider;
import impl.schedule.GroupSchedule;
import impl.schedule.ScheduleException;
import impl.schedule.Lesson;
import impl.schedule.deserializers.LessonDeserializer;
import impl.schedule.deserializers.GroupScheduleDeserializer;

public class ScheduleRequester implements ScheduleProvider {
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

    private void updateCurrentSemesterInfo() throws ScheduleException {
        Request request = new Request.Builder()
            .url("https://digital.etu.ru/api/mobile/semester?season=current&year=current&scheduleId=publicated")
            .build();

        JsonObject jsonBody;

        try {
            try (Response response = client.newCall(request).execute()) {
                jsonBody = gson.fromJson(response.body().string(), JsonObject.class);
            }
        } catch (IOException e) {
            throw new ScheduleException("Service error", e);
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
        } catch (DateTimeParseException e) {
            throw new ScheduleException("API changed", e);
        }
    }

    @Override
    public LocalDateTime getCurrentSemesterStart() throws ScheduleException {
        if (semesterStart == null || semesterEnd == null)
            updateCurrentSemesterInfo();

        if (LocalDateTime.now().isAfter(semesterEnd))
            updateCurrentSemesterInfo();

        return semesterStart;
    }

    private GroupSchedule fetchGroupSchedule(int group) throws ScheduleException {
        Map<Integer, GroupSchedule> sched;
        Request request = new Request.Builder()
            .url("https://digital.etu.ru/api/mobile/schedule?groupNumber=" + group)
            .build();

        try {
            try (Response response = client.newCall(request).execute()) {
                Type schedType = new TypeToken<Map<Integer, GroupSchedule>>() {}.getType();
                sched = gson.fromJson(response.body().string(), schedType);
            }
        } catch (IOException e) {
            throw new ScheduleException("Service error", e);
        }

        GroupSchedule groupSched = sched.get(group);
        if (groupSched == null) throw new ScheduleException("no such group " + group);
        return groupSched;
    }

    @Override
    public GroupSchedule getGroupSchedule(int group) throws ScheduleException {
        GroupSchedule gs = scheduleCache.get(group);
        if (gs != null) return gs;
        gs = fetchGroupSchedule(group);
        scheduleCache.put(group, gs);
        return gs;
    }
}
