package com.nowbb.app;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import java.util.Calendar;

public class PingReceiver extends BroadcastReceiver {

    public static final int NOTIF_PING_ID = 7201;

    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent != null ? intent.getAction() : null;
        LogStore store = new LogStore(context);

        if (Intent.ACTION_BOOT_COMPLETED.equals(action)) {
            PingScheduler.scheduleNextPing(context);
            return;
        }

        if (PingScheduler.ACTION_SLEEP_TIMEOUT.equals(action)) {
            String dateKey = intent.getStringExtra(PingScheduler.EXTRA_DATE_KEY);
            String slotKey = intent.getStringExtra(PingScheduler.EXTRA_SLOT_KEY);
            if (dateKey != null && slotKey != null && store.isAutoSleepEnabled()) {
                if (!store.hasEntry(dateKey, slotKey)) {
                    store.upsertEntry(dateKey, slotKey, "Sleeping (auto)", "auto_sleep");
                    NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
                    if (nm != null) nm.cancel(NOTIF_PING_ID);
                    context.sendBroadcast(new Intent(PingScheduler.ACTION_UI_REFRESH));
                }
            }
            return;
        }

        if (PingScheduler.ACTION_PING.equals(action)) {
            String dateKey = LogStore.todayDateKey();
            String slotKey = store.currentSlotKey();
            int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
            boolean nightWindow = store.isHourInSleepWindow(hour);

            showPingNotification(context, dateKey, slotKey, nightWindow && store.isNightSilent());

            if (nightWindow) {
                PingScheduler.scheduleSleepTimeout(context, dateKey, slotKey, store.getSleepTimeoutMinutes());
            }

            PingScheduler.scheduleNextPing(context);
        }
    }

    public static void showPingNotification(Context ctx, String dateKey, String slotKey, boolean silent) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        Intent open = new Intent(ctx, MainActivity.class);
        open.putExtra(PingScheduler.EXTRA_DATE_KEY, dateKey);
        open.putExtra(PingScheduler.EXTRA_SLOT_KEY, slotKey);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(ctx, 7301, open, PendingIntent.FLAG_UPDATE_CURRENT);

        Notification.Builder nb = new Notification.Builder(ctx)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(slotKey + " · What are you doing?")
                .setContentText("Tap to log this moment in your notebook")
                .setContentIntent(pi)
                .setAutoCancel(true);

        if (!silent) {
            nb.setDefaults(Notification.DEFAULT_SOUND | Notification.DEFAULT_VIBRATE);
        }

        Notification n = nb.getNotification();
        nm.notify(NOTIF_PING_ID, n);
    }
}
