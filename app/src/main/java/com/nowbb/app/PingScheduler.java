package com.nowbb.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import java.util.Calendar;

public class PingScheduler {

    public static final String ACTION_PING = "com.nowbb.app.ACTION_PING";
    public static final String ACTION_SLEEP_TIMEOUT = "com.nowbb.app.ACTION_SLEEP_TIMEOUT";
    public static final String ACTION_UI_REFRESH = "com.nowbb.app.ACTION_UI_REFRESH";
    public static final String EXTRA_DATE_KEY = "date_key";
    public static final String EXTRA_SLOT_KEY = "slot_key";

    private static final int REQ_PING = 7101;
    private static final int REQ_TIMEOUT = 7102;

    public static void scheduleNextPing(Context ctx) {
        LogStore store = new LogStore(ctx);
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;

        Intent i = new Intent(ctx, PingReceiver.class);
        i.setAction(ACTION_PING);
        PendingIntent pi = PendingIntent.getBroadcast(ctx, REQ_PING, i, PendingIntent.FLAG_UPDATE_CURRENT);
        am.cancel(pi);

        if (!store.isPingEnabled()) {
            return;
        }

        int intervalMin = store.getIntervalMinutes();
        Calendar next = Calendar.getInstance();
        next.set(Calendar.SECOND, 0);
        next.set(Calendar.MILLISECOND, 0);

        if (intervalMin == 30) {
            int m = next.get(Calendar.MINUTE);
            if (m < 30) {
                next.set(Calendar.MINUTE, 30);
            } else {
                next.set(Calendar.MINUTE, 0);
                next.add(Calendar.HOUR_OF_DAY, 1);
            }
        } else {
            next.set(Calendar.MINUTE, 0);
            next.add(Calendar.HOUR_OF_DAY, 1);
        }

        am.set(AlarmManager.RTC_WAKEUP, next.getTimeInMillis(), pi);
    }

    public static void scheduleSleepTimeout(Context ctx, String dateKey, String slotKey, int timeoutMinutes) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;

        Intent i = new Intent(ctx, PingReceiver.class);
        i.setAction(ACTION_SLEEP_TIMEOUT);
        i.putExtra(EXTRA_DATE_KEY, dateKey);
        i.putExtra(EXTRA_SLOT_KEY, slotKey);
        PendingIntent pi = PendingIntent.getBroadcast(ctx, REQ_TIMEOUT, i, PendingIntent.FLAG_UPDATE_CURRENT);
        am.cancel(pi);

        long triggerAt = System.currentTimeMillis() + Math.max(1, timeoutMinutes) * 60L * 1000L;
        am.set(AlarmManager.RTC_WAKEUP, triggerAt, pi);
    }

    public static void cancelSleepTimeout(Context ctx) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent i = new Intent(ctx, PingReceiver.class);
        i.setAction(ACTION_SLEEP_TIMEOUT);
        PendingIntent pi = PendingIntent.getBroadcast(ctx, REQ_TIMEOUT, i, PendingIntent.FLAG_UPDATE_CURRENT);
        am.cancel(pi);
    }
}
