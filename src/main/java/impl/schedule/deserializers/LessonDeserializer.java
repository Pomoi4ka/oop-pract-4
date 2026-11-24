package impl.schedule.deserializers;

import java.lang.reflect.Type;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonDeserializationContext;

import impl.schedule.Lesson;

public class LessonDeserializer implements JsonDeserializer<Lesson> {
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
