package com.rickyy.voiceassistant;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class NotesManager {

    private static final String PREFS = "rickyy_notes";
    private static final String KEY_NOTES = "notes";

    private final SharedPreferences preferences;

    public NotesManager(Context context) {
        preferences = context.getApplicationContext()
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public boolean isNotesCommand(String command) {
        if (command == null) {
            return false;
        }

        String input = command.toLowerCase(Locale.ROOT);

        return input.startsWith("create note")
                || input.startsWith("add note")
                || input.startsWith("note ")
                || input.contains("show my notes")
                || input.contains("read my notes")
                || input.contains("list notes")
                || input.contains("clear notes")
                || input.contains("delete all notes");
    }

    public String handleCommand(String command) {
        String input = command == null ? "" : command.trim();
        String lower = input.toLowerCase(Locale.ROOT);

        if (lower.contains("show my notes")
                || lower.contains("read my notes")
                || lower.contains("list notes")) {

            return readNotes();
        }

        if (lower.contains("clear notes")
                || lower.contains("delete all notes")) {

            preferences.edit().remove(KEY_NOTES).apply();
            return "All notes deleted.";
        }

        String note = extractNote(input);

        if (note.isEmpty()) {
            return "Example: create note buy milk.";
        }

        List<String> notes = getNotes();
        notes.add(note);
        saveNotes(notes);

        return "Note saved: " + note;
    }

    private String extractNote(String command) {
        return command
                .replaceFirst(
                        "(?i)^(?:create\\s+note|add\\s+note|note)\\s*",
                        ""
                )
                .trim();
    }

    private String readNotes() {
        List<String> notes = getNotes();

        if (notes.isEmpty()) {
            return "Notes emi levu.";
        }

        StringBuilder result = new StringBuilder("Your notes are: ");

        for (int index = 0; index < notes.size(); index++) {
            if (index > 0) {
                result.append(". ");
            }

            result.append(index + 1)
                    .append(". ")
                    .append(notes.get(index));
        }

        return result.toString();
    }

    private List<String> getNotes() {
        List<String> notes = new ArrayList<>();
        String raw = preferences.getString(KEY_NOTES, "[]");

        try {
            JSONArray array = new JSONArray(raw);

            for (int index = 0; index < array.length(); index++) {
                notes.add(array.optString(index));
            }
        } catch (JSONException ignored) {
        }

        return notes;
    }

    private void saveNotes(List<String> notes) {
        JSONArray array = new JSONArray();

        for (String note : notes) {
            array.put(note);
        }

        preferences.edit()
                .putString(KEY_NOTES, array.toString())
                .apply();
    }
}
