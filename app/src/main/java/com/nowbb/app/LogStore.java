package com.nowbb.app;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.os.Environment;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class LogStore extends SQLiteOpenHelper {

    public static class Entry {
        public long id;
        public String dateKey;
        public String slotKey;
        public int slotMinutes;
        public String text;
        public String tag;
        public String source; // "manual" or "auto_sleep"
        public long createdMs;
    }

    private static final String DB_NAME = "nowbb.db";
    private static final int DB_VERSION = 1;
    private static final String TABLE = "entries";

    private static final String PREFS = "nowbb_prefs";
    private static final String KEY_INTERVAL = "ping_interval_min";
    private static final String KEY_AUTO_SLEEP = "auto_sleep_enabled";
    private static final String KEY_SLEEP_START = "sleep_start_hour";
    private static final String KEY_SLEEP_END = "sleep_end_hour";
    private static final String KEY_SLEEP_TIMEOUT = "sleep_timeout_min";
    private static final String KEY_NIGHT_SILENT = "night_silent";
    private static final String KEY_PING_ENABLED = "ping_enabled";

    private final SharedPreferences prefs;

    public LogStore(Context ctx) {
        super(ctx, DB_NAME, null, DB_VERSION);
        this.prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        restoreFromBackupIfEmpty();
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE + " (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "date_key TEXT NOT NULL," +
                "slot_key TEXT NOT NULL," +
                "slot_minutes INTEGER NOT NULL," +
                "text TEXT NOT NULL," +
                "tag TEXT NOT NULL," +
                "source TEXT NOT NULL," +
                "created_ms INTEGER NOT NULL," +
                "UNIQUE(date_key, slot_key))");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
    }

    // ==================== SETTINGS ====================

    public boolean isPingEnabled() {
        return prefs.getBoolean(KEY_PING_ENABLED, true);
    }

    public void setPingEnabled(boolean v) {
        prefs.edit().putBoolean(KEY_PING_ENABLED, v).commit();
    }

    public int getIntervalMinutes() {
        return prefs.getInt(KEY_INTERVAL, 60);
    }

    public void setIntervalMinutes(int min) {
        prefs.edit().putInt(KEY_INTERVAL, (min == 30) ? 30 : 60).commit();
    }

    public boolean isAutoSleepEnabled() {
        return prefs.getBoolean(KEY_AUTO_SLEEP, true);
    }

    public void setAutoSleepEnabled(boolean v) {
        prefs.edit().putBoolean(KEY_AUTO_SLEEP, v).commit();
    }

    public int getSleepStartHour() {
        return prefs.getInt(KEY_SLEEP_START, 0);
    }

    public void setSleepStartHour(int h) {
        prefs.edit().putInt(KEY_SLEEP_START, ((h % 24) + 24) % 24).commit();
    }

    public int getSleepEndHour() {
        return prefs.getInt(KEY_SLEEP_END, 7);
    }

    public void setSleepEndHour(int h) {
        prefs.edit().putInt(KEY_SLEEP_END, ((h % 24) + 24) % 24).commit();
    }

    public int getSleepTimeoutMinutes() {
        return prefs.getInt(KEY_SLEEP_TIMEOUT, 10);
    }

    public void setSleepTimeoutMinutes(int min) {
        prefs.edit().putInt(KEY_SLEEP_TIMEOUT, min).commit();
    }

    public boolean isNightSilent() {
        return prefs.getBoolean(KEY_NIGHT_SILENT, true);
    }

    public void setNightSilent(boolean v) {
        prefs.edit().putBoolean(KEY_NIGHT_SILENT, v).commit();
    }

    public boolean isHourInSleepWindow(int hour) {
        if (!isAutoSleepEnabled()) return false;
        int start = getSleepStartHour();
        int end = getSleepEndHour();
        if (start < end) {
            return hour >= start && hour < end;
        }
        if (start > end) {
            return hour >= start || hour < end;
        }
        return false;
    }

    // ==================== AUTO-TAGGING ====================

    public static String autoTag(String text) {
        if (text == null) return "life";
        String t = text.toLowerCase(Locale.US);
        if (t.contains("sleep") || t.contains("nap") || t.contains("bed") || t.contains("dormir")) {
            return "sleep";
        }
        if (t.contains("gym") || t.contains("walk") || t.contains("run") || t.contains("workout")
                || t.contains("lift") || t.contains("stretch") || t.contains("cardio") || t.contains("sport")) {
            return "move";
        }
        if (t.contains("study") || t.contains("work") || t.contains("code") || t.contains("coding")
                || t.contains("read") || t.contains("german") || t.contains("class")
                || t.contains("project") || t.contains("write") || t.contains("focus")
                || t.contains("orbit") || t.contains("anki") || t.contains("learn")) {
            return "focus";
        }
        return "life";
    }

    // ==================== TIME SLOTS ====================

    public static String todayDateKey() {
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
    }

    public static String dateKeyForOffset(int daysAgo) {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo);
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.getTime());
    }

    public String currentSlotKey() {
        Calendar cal = Calendar.getInstance();
        int h = cal.get(Calendar.HOUR_OF_DAY);
        int m = cal.get(Calendar.MINUTE);
        int interval = getIntervalMinutes();
        int alignedMin = (interval == 30) ? (m >= 30 ? 30 : 0) : 0;
        return String.format(Locale.US, "%02d:%02d", h, alignedMin);
    }

    public static int slotKeyToMinutes(String slotKey) {
        try {
            String[] p = slotKey.split(":");
            return Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1]);
        } catch (Exception e) {
            return 0;
        }
    }

    // ==================== CRUD ====================

    public void upsertEntry(String dateKey, String slotKey, String text, String source) {
        String clean = text != null ? text.trim() : "";
        if (clean.isEmpty()) return;
        String tag = "auto_sleep".equals(source) ? "sleep" : autoTag(clean);
        int slotMin = slotKeyToMinutes(slotKey);

        SQLiteDatabase db = getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("date_key", dateKey);
        cv.put("slot_key", slotKey);
        cv.put("slot_minutes", slotMin);
        cv.put("text", clean);
        cv.put("tag", tag);
        cv.put("source", source);
        cv.put("created_ms", System.currentTimeMillis());

        db.insertWithOnConflict(TABLE, null, cv, SQLiteDatabase.CONFLICT_REPLACE);
        exportBackupAsync();
    }

    public boolean hasEntry(String dateKey, String slotKey) {
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + TABLE + " WHERE date_key=? AND slot_key=?",
                new String[]{dateKey, slotKey});
        boolean exists = false;
        if (c.moveToFirst()) exists = c.getInt(0) > 0;
        c.close();
        return exists;
    }

    public List<Entry> getEntriesForDate(String dateKey) {
        List<Entry> list = new ArrayList<Entry>();
        SQLiteDatabase db = getReadableDatabase();
        Cursor c = db.query(TABLE, null, "date_key=?", new String[]{dateKey},
                null, null, "slot_minutes ASC, id ASC");
        while (c.moveToNext()) {
            Entry e = new Entry();
            e.id = c.getLong(c.getColumnIndex("id"));
            e.dateKey = c.getString(c.getColumnIndex("date_key"));
            e.slotKey = c.getString(c.getColumnIndex("slot_key"));
            e.slotMinutes = c.getInt(c.getColumnIndex("slot_minutes"));
            e.text = c.getString(c.getColumnIndex("text"));
            e.tag = c.getString(c.getColumnIndex("tag"));
            e.source = c.getString(c.getColumnIndex("source"));
            e.createdMs = c.getLong(c.getColumnIndex("created_ms"));
            list.add(e);
        }
        c.close();
        return list;
    }

    // ==================== BACKUP & HUB JSON EXPORT ====================

    public File getBackupFile() {
        File dir = new File(Environment.getExternalStorageDirectory(), "NowBB");
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, "nowbb_log.json");
    }

    public void exportBackupAsync() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                exportBackupSync();
            }
        }).start();
    }

    public synchronized boolean exportBackupSync() {
        try {
            SQLiteDatabase db = getReadableDatabase();
            Cursor c = db.query(TABLE, null, null, null, null, null, "date_key ASC, slot_minutes ASC");
            JSONArray arr = new JSONArray();
            while (c.moveToNext()) {
                JSONObject o = new JSONObject();
                o.put("date_key", c.getString(c.getColumnIndex("date_key")));
                o.put("slot_key", c.getString(c.getColumnIndex("slot_key")));
                o.put("slot_minutes", c.getInt(c.getColumnIndex("slot_minutes")));
                o.put("text", c.getString(c.getColumnIndex("text")));
                o.put("tag", c.getString(c.getColumnIndex("tag")));
                o.put("source", c.getString(c.getColumnIndex("source")));
                o.put("created_ms", c.getLong(c.getColumnIndex("created_ms")));
                arr.put(o);
            }
            c.close();

            JSONObject root = new JSONObject();
            root.put("app", "NowBB");
            root.put("exported_ms", System.currentTimeMillis());
            root.put("entries", arr);

            FileOutputStream fos = new FileOutputStream(getBackupFile());
            fos.write(root.toString(2).getBytes("UTF-8"));
            fos.flush();
            fos.close();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private void restoreFromBackupIfEmpty() {
        try {
            SQLiteDatabase db = getWritableDatabase();
            Cursor c = db.rawQuery("SELECT COUNT(*) FROM " + TABLE, null);
            int count = 0;
            if (c.moveToFirst()) count = c.getInt(0);
            c.close();
            if (count > 0) return;

            File f = getBackupFile();
            if (!f.exists() || f.length() == 0) return;

            BufferedReader br = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
            br.close();

            JSONObject root = new JSONObject(sb.toString());
            JSONArray arr = root.optJSONArray("entries");
            if (arr == null) return;

            db.beginTransaction();
            try {
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject o = arr.getJSONObject(i);
                    ContentValues cv = new ContentValues();
                    cv.put("date_key", o.getString("date_key"));
                    cv.put("slot_key", o.getString("slot_key"));
                    cv.put("slot_minutes", o.optInt("slot_minutes", slotKeyToMinutes(o.getString("slot_key"))));
                    cv.put("text", o.getString("text"));
                    cv.put("tag", o.optString("tag", "life"));
                    cv.put("source", o.optString("source", "manual"));
                    cv.put("created_ms", o.optLong("created_ms", System.currentTimeMillis()));
                    db.insertWithOnConflict(TABLE, null, cv, SQLiteDatabase.CONFLICT_IGNORE);
                }
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
        } catch (Exception ignored) {
        }
    }
}
