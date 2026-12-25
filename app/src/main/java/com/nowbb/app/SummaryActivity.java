package com.nowbb.app;

import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

public class SummaryActivity extends Activity {

    private LogStore store;
    private TextView tvSumDate, tvTotSleep, tvTotFocus, tvTotMove, tvTotLife;
    private TextView fAll, fFocus, fMove, fLife, fSleep;
    private LinearLayout sumContainer;

    private int daysAgo = 0;
    private String filter = "all";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_summary);

        store = new LogStore(this);
        tvSumDate = (TextView) findViewById(R.id.tvSumDate);
        tvTotSleep = (TextView) findViewById(R.id.tvTotSleep);
        tvTotFocus = (TextView) findViewById(R.id.tvTotFocus);
        tvTotMove = (TextView) findViewById(R.id.tvTotMove);
        tvTotLife = (TextView) findViewById(R.id.tvTotLife);
        sumContainer = (LinearLayout) findViewById(R.id.sumContainer);

        fAll = (TextView) findViewById(R.id.fAll);
        fFocus = (TextView) findViewById(R.id.fFocus);
        fMove = (TextView) findViewById(R.id.fMove);
        fLife = (TextView) findViewById(R.id.fLife);
        fSleep = (TextView) findViewById(R.id.fSleep);

        findViewById(R.id.btnSumBack).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) { finish(); }
        });
        findViewById(R.id.btnPrevDay).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                daysAgo++;
                render();
            }
        });
        findViewById(R.id.btnNextDay).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (daysAgo > 0) {
                    daysAgo--;
                    render();
                }
            }
        });

        setFilterClick(fAll, "all");
        setFilterClick(fFocus, "focus");
        setFilterClick(fMove, "move");
        setFilterClick(fLife, "life");
        setFilterClick(fSleep, "sleep");

        render();
    }

    private void setFilterClick(TextView tv, final String tag) {
        tv.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                filter = tag;
                render();
            }
        });
    }

    private void render() {
        Calendar cal = Calendar.getInstance();
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo);
        String dLbl = new SimpleDateFormat("MMM d", Locale.US).format(cal.getTime()).toUpperCase(Locale.US);
        tvSumDate.setText((daysAgo == 0 ? "TODAY · " : "") + dLbl + " SUMMARY");

        String dateKey = LogStore.dateKeyForOffset(daysAgo);
        List<LogStore.Entry> entries = store.getEntriesForDate(dateKey);

        int sMin = 0, fMin = 0, mMin = 0, lMin = 0;
        int step = store.getIntervalMinutes();
        for (LogStore.Entry e : entries) {
            if ("sleep".equals(e.tag)) sMin += step;
            else if ("focus".equals(e.tag)) fMin += step;
            else if ("move".equals(e.tag)) mMin += step;
            else lMin += step;
        }

        tvTotSleep.setText("Sleep " + fmtMin(sMin));
        tvTotFocus.setText("Focus " + fmtMin(fMin));
        tvTotMove.setText("Move " + fmtMin(mMin));
        tvTotLife.setText("Life " + fmtMin(lMin));

        stylePill(fAll, "all".equals(filter));
        stylePill(fFocus, "focus".equals(filter));
        stylePill(fMove, "move".equals(filter));
        stylePill(fLife, "life".equals(filter));
        stylePill(fSleep, "sleep".equals(filter));

        sumContainer.removeAllViews();
        int shown = 0;
        for (int i = entries.size() - 1; i >= 0; i--) {
            LogStore.Entry e = entries.get(i);
            if (!"all".equals(filter) && !filter.equals(e.tag)) continue;
            shown++;

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setPadding(0, dp(5), 0, dp(5));

            TextView tvT = new TextView(this);
            tvT.setText(e.slotKey);
            tvT.setWidth(dp(50));
            tvT.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            tvT.setTypeface(Typeface.SANS_SERIF, Typeface.BOLD);
            tvT.setTextColor(0xFF8C7E70);

            TextView tvB = new TextView(this);
            tvB.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
            tvB.setText(e.text);
            tvB.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
            tvB.setTypeface(Typeface.SERIF, "sleep".equals(e.tag) ? Typeface.ITALIC : Typeface.NORMAL);
            tvB.setTextColor("sleep".equals(e.tag) ? 0xFF6E6257 : 0xFF2C2520);

            TextView tvG = new TextView(this);
            tvG.setText(e.tag);
            tvG.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            tvG.setTypeface(Typeface.SANS_SERIF, Typeface.ITALIC);
            tvG.setTextColor(0xFF8C7E70);
            tvG.setPadding(dp(8), 0, 0, 0);

            row.addView(tvT);
            row.addView(tvB);
            row.addView(tvG);
            sumContainer.addView(row);
        }

        if (shown == 0) {
            TextView empty = new TextView(this);
            empty.setText("No matching entries for this day.");
            empty.setTextColor(0xFF8C7E70);
            empty.setTypeface(Typeface.SERIF, Typeface.ITALIC);
            empty.setPadding(0, dp(16), 0, 0);
            sumContainer.addView(empty);
        }
    }

    private String fmtMin(int min) {
        if (min == 0) return "0h";
        int h = min / 60;
        int m = min % 60;
        if (m == 0) return h + "h";
        return h + "h" + m + "m";
    }

    private void stylePill(TextView tv, boolean active) {
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(99));
        if (active) {
            d.setColor(0xFF2C2520);
            tv.setTextColor(0xFFF5EFE6);
        } else {
            d.setColor(0x00000000);
            d.setStroke(dp(1), 0xFFD1C5B4);
            tv.setTextColor(0xFF6E6257);
        }
        tv.setBackgroundDrawable(d);
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }
}
