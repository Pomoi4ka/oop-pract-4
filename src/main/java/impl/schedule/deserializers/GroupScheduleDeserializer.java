package impl.schedule.deserializers;

import java.util.EnumMap;
import java.util.Map;
import java.lang.reflect.Type;

import com.google.gson.JsonElement;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonDeserializationContext;

import impl.schedule.GroupSchedule;
import impl.schedule.Day;
import impl.schedule.DaySchedule;

public class GroupScheduleDeserializer implements JsonDeserializer<GroupSchedule> {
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
