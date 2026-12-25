package com.nowbb.app;

import android.app.Activity;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Locale;

public class SettingsActivity extends Activity {

    private LogStore store;
    private TextView btnInt30, btnInt60;
    private TextView btnSleepOn, btnSleepOff;
    private TextView tvSleepStart, tvSleepEnd;
    private TextView btnTo5, btnTo10, btnTo15;
    private TextView btnNightSilent, btnNightNormal;
    private LinearLayout boxSleepStart, boxSleepEnd;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);

        store = new LogStore(this);
        btnInt30 = (TextView) findViewById(R.id.btnInt30);
        btnInt60 = (TextView) findViewById(R.id.btnInt60);
        btnSleepOn = (TextView) findViewById(R.id.btnSleepOn);
        btnSleepOff = (TextView) findViewById(R.id.btnSleepOff);
        tvSleepStart = (TextView) findViewById(R.id.tvSleepStart);
        tvSleepEnd = (TextView) findViewById(R.id.tvSleepEnd);
        btnTo5 = (TextView) findViewById(R.id.btnTo5);
        btnTo10 = (TextView) findViewById(R.id.btnTo10);
        btnTo15 = (TextView) findViewById(R.id.btnTo15);
        btnNightSilent = (TextView) findViewById(R.id.btnNightSilent);
        btnNightNormal = (TextView) findViewById(R.id.btnNightNormal);
        boxSleepStart = (LinearLayout) findViewById(R.id.boxSleepStart);
        boxSleepEnd = (LinearLayout) findViewById(R.id.boxSleepEnd);

        findViewById(R.id.btnSetDone).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { finish(); }
        });

        btnInt30.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                store.setIntervalMinutes(30);
                PingScheduler.scheduleNextPing(SettingsActivity.this);
                render();
            }
        });
        btnInt60.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                store.setIntervalMinutes(60);
                PingScheduler.scheduleNextPing(SettingsActivity.this);
                render();
            }
        });

        btnSleepOn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                store.setAutoSleepEnabled(true);
                render();
            }
        });
        btnSleepOff.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                store.setAutoSleepEnabled(false);
                render();
            }
        });

        findViewById(R.id.btnStartMinus).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                store.setSleepStartHour(store.getSleepStartHour() - 1);
                render();
            }
        });
        findViewById(R.id.btnStartPlus).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                store.setSleepStartHour(store.getSleepStartHour() + 1);
                render();
            }
        });
        findViewById(R.id.btnEndMinus).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                store.setSleepEndHour(store.getSleepEndHour() - 1);
                render();
            }
        });
        findViewById(R.id.btnEndPlus).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                store.setSleepEndHour(store.getSleepEndHour() + 1);
                render();
            }
        });

        btnTo5.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { store.setSleepTimeoutMinutes(5); render(); }
        });
        btnTo10.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { store.setSleepTimeoutMinutes(10); render(); }
        });
        btnTo15.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { store.setSleepTimeoutMinutes(15); render(); }
        });

        btnNightSilent.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { store.setNightSilent(true); render(); }
        });
        btnNightNormal.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { store.setNightSilent(false); render(); }
        });

        TextView btnTest = (TextView) findViewById(R.id.btnTestPing);
        TextView btnExp = (TextView) findViewById(R.id.btnExportNow);
        styleSeg(btnTest, false);
        styleSeg(btnExp, false);

        btnTest.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                PingReceiver.showPingNotification(
                        SettingsActivity.this,
                        LogStore.todayDateKey(),
                        store.currentSlotKey(),
                        false
                );
                Toast.makeText(SettingsActivity.this, "Test ping sent!", Toast.LENGTH_SHORT).show();
            }
        });

        btnExp.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                boolean ok = store.exportBackupSync();
                Toast.makeText(
                        SettingsActivity.this,
                        ok ? "Exported to /mnt/sdcard/NowBB/nowbb_log.json" : "Export failed",
                        Toast.LENGTH_SHORT
                ).show();
            }
        });

        render();
    }

    private void render() {
        int iv = store.getIntervalMinutes();
        styleSeg(btnInt30, iv == 30);
        styleSeg(btnInt60, iv != 30);

        boolean autoSleep = store.isAutoSleepEnabled();
        styleSeg(btnSleepOn, autoSleep);
        styleSeg(btnSleepOff, !autoSleep);

        tvSleepStart.setText(String.format(Locale.US, "From %02d:00", store.getSleepStartHour()));
        tvSleepEnd.setText(String.format(Locale.US, "To %02d:00", store.getSleepEndHour()));

        GradientDrawable boxBg = new GradientDrawable();
        boxBg.setColor(0xFFEFE7DA);
        boxBg.setStroke(dp(1), 0xFFD1C5B4);
        boxBg.setCornerRadius(dp(6));
        boxSleepStart.setBackgroundDrawable(boxBg);
        boxSleepEnd.setBackgroundDrawable(boxBg);
        findViewById(R.id.sleepHoursRow).setAlpha(autoSleep ? 1f : 0.45f);

        int to = store.getSleepTimeoutMinutes();
        styleSeg(btnTo5, to == 5);
        styleSeg(btnTo10, to == 10);
        styleSeg(btnTo15, to == 15);

        boolean silent = store.isNightSilent();
        styleSeg(btnNightSilent, silent);
        styleSeg(btnNightNormal, !silent);
    }

    private void styleSeg(TextView tv, boolean active) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(6));
        if (active) {
            d.setColor(0xFF2C2520);
            tv.setTextColor(0xFFF5EFE6);
        } else {
            d.setColor(0xFFEFE7DA);
            d.setStroke(dp(1), 0xFFD1C5B4);
            tv.setTextColor(0xFF2C2520);
        }
        tv.setBackgroundDrawable(d);
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }
}
