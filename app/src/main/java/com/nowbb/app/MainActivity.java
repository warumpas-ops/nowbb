package com.nowbb.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    private LogStore store;
    private TextView tvHeaderDate, tvDotsSummary, tvDotsNow, tvCurSlot;
    private DotStripView dotStrip;
    private ScrollView scrollFeed;
    private LinearLayout feedContainer;
    private EditText etEntry;

    private String activeSlotKey;
    private String activeDateKey;

    private final BroadcastReceiver refreshReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            render();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        store = new LogStore(this);
        tvHeaderDate = (TextView) findViewById(R.id.tvHeaderDate);
        tvDotsSummary = (TextView) findViewById(R.id.tvDotsSummary);
        tvDotsNow = (TextView) findViewById(R.id.tvDotsNow);
        tvCurSlot = (TextView) findViewById(R.id.tvCurSlot);
        dotStrip = (DotStripView) findViewById(R.id.dotStrip);
        scrollFeed = (ScrollView) findViewById(R.id.scrollFeed);
        feedContainer = (LinearLayout) findViewById(R.id.feedContainer);
        etEntry = (EditText) findViewById(R.id.etEntry);

        findViewById(R.id.btnSummary).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SummaryActivity.class));
            }
        });

        findViewById(R.id.btnSettings).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, SettingsActivity.class));
            }
        });

        findViewById(R.id.btnLog).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                submitCurrentInput();
            }
        });

        etEntry.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override
            public boolean onEditorAction(TextView v, int actionId, KeyEvent event) {
                if (actionId == EditorInfo.IME_ACTION_DONE
                        || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN)) {
                    submitCurrentInput();
                    return true;
                }
                return false;
            }
        });

        handleIntent(getIntent());
        PingScheduler.scheduleNextPing(this);
        render();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
        render();
    }

    private void handleIntent(Intent intent) {
        String d = intent != null ? intent.getStringExtra(PingScheduler.EXTRA_DATE_KEY) : null;
        String s = intent != null ? intent.getStringExtra(PingScheduler.EXTRA_SLOT_KEY) : null;
        activeDateKey = (d != null && !d.isEmpty()) ? d : LogStore.todayDateKey();
        activeSlotKey = (s != null && !s.isEmpty()) ? s : store.currentSlotKey();
        etEntry.requestFocus();
    }

    private void submitCurrentInput() {
        String txt = etEntry.getText().toString().trim();
        if (txt.isEmpty()) return;

        String dateKey = activeDateKey != null ? activeDateKey : LogStore.todayDateKey();
        String slotKey = activeSlotKey != null ? activeSlotKey : store.currentSlotKey();
        store.upsertEntry(dateKey, slotKey, txt, "manual");

        PingScheduler.cancelSleepTimeout(this);
        NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(PingReceiver.NOTIF_PING_ID);

        etEntry.setText("");
        activeDateKey = LogStore.todayDateKey();
        activeSlotKey = store.currentSlotKey();
        render();
    }

    private void render() {
        String todayKey = LogStore.todayDateKey();
        String dateLabel = new SimpleDateFormat("MMM d", Locale.US).format(new Date()).toUpperCase(Locale.US);
        tvHeaderDate.setText(dateLabel + " NOTEBOOK");

        if (activeSlotKey == null) activeSlotKey = store.currentSlotKey();
        tvCurSlot.setText(activeSlotKey);
        tvDotsNow.setText(store.currentSlotKey());

        List<LogStore.Entry> entries = store.getEntriesForDate(todayKey);
        int curHour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);

        int[] dotStates = new int[24];
        boolean[] hourHasSleep = new boolean[24];
        boolean[] hourHasAwake = new boolean[24];

        for (LogStore.Entry e : entries) {
            int h = Math.max(0, Math.min(23, e.slotMinutes / 60));
            if ("sleep".equals(e.tag)) {
                hourHasSleep[h] = true;
            } else {
                hourHasAwake[h] = true;
            }
        }

        int sleepCount = 0;
        int awakeCount = 0;
        for (int h = 0; h < 24; h++) {
            if (h == curHour) {
                dotStates[h] = 3; // now (terracotta)
            } else if (hourHasAwake[h]) {
                dotStates[h] = 1; // logged (espresso)
            } else if (hourHasSleep[h]) {
                dotStates[h] = 2; // sleep (warm taupe)
            } else {
                dotStates[h] = 0; // empty
            }
            if (hourHasSleep[h]) sleepCount++;
            if (hourHasAwake[h]) awakeCount++;
        }

        dotStrip.setStates(dotStates);
        tvDotsSummary.setText(sleepCount + "h sleep · " + awakeCount + "h awake logged");

        // Build collapsed notebook rows (group consecutive auto_sleep slots)
        feedContainer.removeAllViews();
        if (entries.isEmpty()) {
            TextView empty = new TextView(this);
            empty.setText("No entries yet today. Write what you're doing below.");
            empty.setTextColor(0xFF8C7E70);
            empty.setTypeface(Typeface.SERIF, Typeface.ITALIC);
            empty.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            empty.setPadding(0, dp(16), 0, dp(8));
            feedContainer.addView(empty);
        } else {
            List<DisplayRow> rows = collapseSleepRows(entries);
            for (final DisplayRow row : rows) {
                LinearLayout line = new LinearLayout(this);
                line.setOrientation(LinearLayout.HORIZONTAL);
                line.setPadding(0, dp(5), 0, dp(5));

                TextView tvT = new TextView(this);
                tvT.setText(row.timeLabel);
                tvT.setWidth(dp(50));
                tvT.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
                tvT.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
                tvT.setTextColor(row.isSleep ? 0xFF8C7E70 : 0xFF8C7E70);

                TextView tvBody = new TextView(this);
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
                tvBody.setLayoutParams(lp);
                tvBody.setText(row.text);
                tvBody.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
                tvBody.setTypeface(Typeface.SERIF, row.isSleep ? Typeface.ITALIC : Typeface.NORMAL);
                tvBody.setTextColor(row.isSleep ? 0xFF6E6257 : 0xFF2C2520);

                TextView tvTag = new TextView(this);
                tvTag.setText(row.tag);
                tvTag.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
                tvTag.setTypeface(Typeface.SANS_SERIF, Typeface.ITALIC);
                tvTag.setTextColor(0xFF8C7E70);
                tvTag.setPadding(dp(8), 0, 0, 0);

                line.addView(tvT);
                line.addView(tvBody);
                line.addView(tvTag);

                if (row.singleEntry != null) {
                    line.setOnClickListener(new View.OnClickListener() {
                        @Override
                        public void onClick(View v) {
                            showEditEntryDialog(row.singleEntry);
                        }
                    });
                }
                feedContainer.addView(line);
            }
        }

        scrollFeed.post(new Runnable() {
            @Override
            public void run() {
                scrollFeed.fullScroll(View.FOCUS_DOWN);
            }
        });
    }

    private void showEditEntryDialog(final LogStore.Entry entry) {
        final EditText input = new EditText(this);
        input.setText(entry.text);
        input.setSingleLine(true);
        new AlertDialog.Builder(this)
                .setTitle("Edit " + entry.slotKey)
                .setView(input)
                .setPositiveButton("Save", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        String val = input.getText().toString().trim();
                        if (!val.isEmpty()) {
                            store.upsertEntry(entry.dateKey, entry.slotKey, val, "manual");
                            render();
                        }
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private static class DisplayRow {
        String timeLabel;
        String text;
        String tag;
        boolean isSleep;
        LogStore.Entry singleEntry;
    }

    private List<DisplayRow> collapseSleepRows(List<LogStore.Entry> entries) {
        List<DisplayRow> out = new ArrayList<DisplayRow>();
        int i = 0;
        while (i < entries.size()) {
            LogStore.Entry e = entries.get(i);
            if ("auto_sleep".equals(e.source)) {
                int j = i;
                while (j + 1 < entries.size() && "auto_sleep".equals(entries.get(j + 1).source)) {
                    j++;
                }
                DisplayRow r = new DisplayRow();
                if (j > i) {
                    String startH = e.slotKey.substring(0, 2);
                    int endHour = ((entries.get(j).slotMinutes / 60) + 1) % 24;
                    String endH = String.format(Locale.US, "%02d", endHour);
                    r.timeLabel = startH + "–" + endH;
                } else {
                    r.timeLabel = e.slotKey;
                    r.singleEntry = e;
                }
                r.text = "Sleeping (auto)";
                r.tag = "sleep";
                r.isSleep = true;
                out.add(r);
                i = j + 1;
            } else {
                DisplayRow r = new DisplayRow();
                r.timeLabel = e.slotKey;
                r.text = e.text;
                r.tag = e.tag;
                r.isSleep = "sleep".equals(e.tag);
                r.singleEntry = e;
                out.add(r);
                i++;
            }
        }
        return out;
    }

    @Override
    protected void onResume() {
        super.onResume();
        registerReceiver(refreshReceiver, new IntentFilter(PingScheduler.ACTION_UI_REFRESH));
        activeDateKey = LogStore.todayDateKey();
        activeSlotKey = store.currentSlotKey();
        render();
    }

    @Override
    protected void onPause() {
        super.onPause();
        try {
            unregisterReceiver(refreshReceiver);
        } catch (Exception ignored) {}
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }
}
