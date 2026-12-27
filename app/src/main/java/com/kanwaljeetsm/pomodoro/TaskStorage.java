package com.kanwaljeetsm.pomodoro;

import android.content.Context;
import android.os.Build;

import androidx.annotation.RequiresApi;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonSerializer;
import com.google.gson.reflect.TypeToken;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@RequiresApi(api = Build.VERSION_CODES.O)
public class TaskStorage {
    private static final String FILE_NAME = "tasks.json";

    private static final Gson gson = new GsonBuilder()
            .registerTypeAdapter(LocalDate.class, new LocalDateAdapter())
            .create();

    public static void saveTaskList(Context context, List<Task> taskList) {
        String json = gson.toJson(taskList);
        try (FileOutputStream fos = context.openFileOutput(FILE_NAME, Context.MODE_PRIVATE)) {
            fos.write(json.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static List<Task> loadTasks(Context context) {
        File file = new File(context.getFilesDir(), FILE_NAME);
        if (!file.exists()) {
            return new ArrayList<>();
        }

        try (FileInputStream fis = context.openFileInput(FILE_NAME)) {
            byte[] bytes = new byte[(int) file.length()];
            int read = fis.read(bytes);
            if (read <= 0) return new ArrayList<>();
            String json = new String(bytes, 0, read, StandardCharsets.UTF_8);

            Type listType = new TypeToken<ArrayList<Task>>() {}.getType();
            List<Task> list = gson.fromJson(json, listType);
            return list != null ? list : new ArrayList<>();
        } catch (IOException e) {
            e.printStackTrace();
            return new ArrayList<>();
        }
    }

    public static void addTask(Context context, Task newTask) {
        List<Task> tasks = loadTasks(context);
        tasks.add(0, newTask);
        saveTaskList(context, tasks);
    }

    public static void updateTask(Context context, Task updatedTask) {
        List<Task> tasks = loadTasks(context);
        for (int i = 0; i < tasks.size(); i++) {
            if (tasks.get(i).getId().equals(updatedTask.getId())) {
                tasks.set(i, updatedTask);
                break;
            }
        }
        saveTaskList(context, tasks);
        HistoryStorage.syncTaskUpdates(context, updatedTask);
    }

    public static void deleteTask(Context context, String taskId) {
        List<Task> tasks = loadTasks(context);
        tasks.removeIf(task -> task.getId().equals(taskId));
        saveTaskList(context, tasks);
        HistoryStorage.removeTaskLinks(context, taskId);
    }

    public static Task getTaskById(Context context, String taskId) {
        if (taskId == null || taskId.isEmpty()) return null;
        List<Task> tasks = loadTasks(context);
        for (Task t : tasks) {
            if (t.getId().equals(taskId)) {
                return t;
            }
        }
        return null;
    }

    private static class LocalDateAdapter implements JsonSerializer<LocalDate>, JsonDeserializer<LocalDate> {
        private final DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy");

        @Override
        public JsonElement serialize(LocalDate src, Type typeOfSrc, JsonSerializationContext context) {
            return new JsonPrimitive(formatter.format(src));
        }

        @Override
        public LocalDate deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context) throws JsonParseException {
            return LocalDate.parse(json.getAsString(), formatter);
        }
    }
}
