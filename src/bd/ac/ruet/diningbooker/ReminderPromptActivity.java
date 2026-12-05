package bd.ac.ruet.diningbooker;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Full-screen alarm-style reminder prompt allowing immediate meal selection and booking.
 */
public class ReminderPromptActivity extends Activity {

    private static final int COLOR_BG = Color.parseColor("#0F172A");
    private static final int COLOR_CARD = Color.parseColor("#1E293B");
    private static final int COLOR_BORDER = Color.parseColor("#334155");
    private static final int COLOR_PRIMARY = Color.parseColor("#4F46E5");
    private static final int COLOR_INDIGO = Color.parseColor("#6366F1");
    private static final int COLOR_EMERALD = Color.parseColor("#10B981");
    private static final int COLOR_TEXT_PRIMARY = Color.parseColor("#F8FAFC");
    private static final int COLOR_TEXT_SECONDARY = Color.parseColor("#94A3B8");

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                    | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        if (!AlarmSoundPlayer.isRinging()) {
            AlarmSoundPlayer.startRinging(getApplicationContext(), AlarmSoundPlayer.DEFAULT_RING_DURATION_MS);
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(COLOR_BG);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(dp(20), dp(28), dp(20), dp(28));
        root.setFitsSystemWindows(true);

        // Top Time & Header
        TextView timeTv = new TextView(this);
        timeTv.setText(new SimpleDateFormat("h:mm a", Locale.getDefault()).format(new Date()));
        timeTv.setTextColor(COLOR_TEXT_PRIMARY);
        timeTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 34);
        timeTv.setTypeface(Typeface.DEFAULT_BOLD);
        timeTv.setGravity(Gravity.CENTER);
        root.addView(timeTv);

        TextView appSubTv = new TextView(this);
        appSubTv.setText("RUET Dining Reminder");
        appSubTv.setTextColor(Color.parseColor("#A5B4FC"));
        appSubTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        appSubTv.setTypeface(Typeface.DEFAULT_BOLD);
        appSubTv.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subP = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subP.topMargin = dp(4);
        root.addView(appSubTv, subP);

        TextView headlineTv = new TextView(this);
        headlineTv.setText("Book tomorrow's dining token?");
        headlineTv.setTextColor(COLOR_TEXT_PRIMARY);
        headlineTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        headlineTv.setTypeface(Typeface.DEFAULT_BOLD);
        headlineTv.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams headP = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headP.topMargin = dp(8);
        headP.bottomMargin = dp(12);
        root.addView(headlineTv, headP);

        final Button muteBtn = createActionButton("Mute Sound", COLOR_BORDER);
        muteBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        muteBtn.setPadding(dp(16), dp(6), dp(16), dp(6));
        GradientDrawable muteBg = new GradientDrawable();
        muteBg.setColor(COLOR_CARD);
        muteBg.setCornerRadius(dp(999));
        muteBg.setStroke(dp(1), COLOR_BORDER);
        muteBtn.setBackground(muteBg);
        muteBtn.setTextColor(Color.parseColor("#CBD5E1"));
        muteBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AlarmSoundPlayer.stop();
                muteBtn.setText("Sound Muted");
                muteBtn.setEnabled(false);
                muteBtn.setTextColor(COLOR_TEXT_SECONDARY);
            }
        });
        LinearLayout.LayoutParams muteP = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        muteP.bottomMargin = dp(18);
        root.addView(muteBtn, muteP);

        // Main Card
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(20), dp(20), dp(20));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(COLOR_CARD);
        cardBg.setCornerRadius(dp(20));
        cardBg.setStroke(dp(1), COLOR_BORDER);
        card.setBackground(cardBg);

        // Date & Wallet Pills
        String mealDate = Prefs.getLastMealDate(this);
        String balance = Prefs.getLastBalance(this);
        if (!TextUtils.isEmpty(mealDate) || !TextUtils.isEmpty(balance)) {
            LinearLayout chipRow = new LinearLayout(this);
            chipRow.setOrientation(LinearLayout.HORIZONTAL);
            chipRow.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams chipRowParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            chipRowParams.bottomMargin = dp(14);

            if (!TextUtils.isEmpty(mealDate)) {
                TextView dateChip = createPillBadge(
                        "Date: " + mealDate,
                        Color.parseColor("#312E81"),
                        Color.parseColor("#C7D2FE")
                );
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                p.rightMargin = dp(8);
                chipRow.addView(dateChip, p);
            }
            if (!TextUtils.isEmpty(balance)) {
                TextView balChip = createPillBadge(
                        "Wallet: " + balance,
                        Color.parseColor("#064E3B"),
                        Color.parseColor("#A7F3D0")
                );
                chipRow.addView(balChip);
            }
            card.addView(chipRow, chipRowParams);
        }

        // Meal Option Cards
        final List<Prefs.MealOption> options = Prefs.getAvailableMealOptions(this);
        final int[] selectedIdx = new int[]{-1};
        final List<LinearLayout> optionRows = new ArrayList<>();
        final List<View> radioViews = new ArrayList<>();
        final List<TextView> priceBadges = new ArrayList<>();
        final List<String> mealNames = new ArrayList<>();

        final Button confirmBtn = createActionButton("Select a Meal", COLOR_BORDER);
        confirmBtn.setTextColor(COLOR_TEXT_SECONDARY);
        confirmBtn.setEnabled(false);

        for (int i = 0; i < options.size(); i++) {
            final int index = i;
            Prefs.MealOption opt = options.get(i);
            String cleanLabel = opt.label.replaceAll("\\s+", " ").trim();
            String mealName = cleanLabel;
            String priceText = "";
            int dashIdx = cleanLabel.indexOf(" - ");
            if (dashIdx > 0) {
                mealName = cleanLabel.substring(0, dashIdx).trim();
                priceText = cleanLabel.substring(dashIdx + 3).trim();
            }
            mealNames.add(mealName);

            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(14), dp(14), dp(14));

            View radio = new View(this);
            LinearLayout.LayoutParams radioParams = new LinearLayout.LayoutParams(dp(18), dp(18));
            radioParams.rightMargin = dp(12);
            row.addView(radio, radioParams);
            radioViews.add(radio);

            TextView nameTv = new TextView(this);
            nameTv.setText(mealName);
            nameTv.setTextColor(COLOR_TEXT_PRIMARY);
            nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            nameTv.setTypeface(Typeface.DEFAULT_BOLD);
            row.addView(nameTv, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView priceTv = null;
            if (!TextUtils.isEmpty(priceText)) {
                priceTv = createPillBadge(priceText, COLOR_BORDER, COLOR_TEXT_PRIMARY);
                row.addView(priceTv);
            }
            priceBadges.add(priceTv);

            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowParams.bottomMargin = dp(8);
            card.addView(row, rowParams);
            optionRows.add(row);

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectedIdx[0] = index;
                    updateMealOptionCards(optionRows, radioViews, priceBadges, index);
                    confirmBtn.setEnabled(true);
                    confirmBtn.setText("Book " + mealNames.get(index));
                    confirmBtn.setTextColor(COLOR_BG);
                    GradientDrawable cBg = new GradientDrawable();
                    cBg.setColor(COLOR_EMERALD);
                    cBg.setCornerRadius(dp(12));
                    confirmBtn.setBackground(cBg);
                }
            });
        }
        updateMealOptionCards(optionRows, radioViews, priceBadges, -1);

        // Action Row
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams actionsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actionsParams.topMargin = dp(10);

        Button skipBtn = createActionButton("Skip Today", COLOR_BORDER);
        skipBtn.setTextColor(Color.parseColor("#E2E8F0"));
        GradientDrawable skipBg = new GradientDrawable();
        skipBg.setColor(COLOR_BORDER);
        skipBg.setCornerRadius(dp(12));
        skipBtn.setBackground(skipBg);
        skipBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AlarmSoundPlayer.stop();
                NotificationHelper.cancelDailyPrompt(ReminderPromptActivity.this);
                Prefs.recordTimestampedLog(ReminderPromptActivity.this, "Skipped today's dining booking.");
                finish();
            }
        });
        LinearLayout.LayoutParams skipParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        skipParams.rightMargin = dp(8);
        actions.addView(skipBtn, skipParams);

        GradientDrawable initConfirmBg = new GradientDrawable();
        initConfirmBg.setColor(COLOR_BORDER);
        initConfirmBg.setCornerRadius(dp(12));
        confirmBtn.setBackground(initConfirmBg);
        confirmBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (selectedIdx[0] < 0 || selectedIdx[0] >= options.size()) {
                    return;
                }
                Prefs.MealOption chosen = options.get(selectedIdx[0]);
                AlarmSoundPlayer.stop();
                NotificationHelper.cancelDailyPrompt(ReminderPromptActivity.this);
                launchBookingInMain(chosen);
            }
        });
        LinearLayout.LayoutParams confirmParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.4f);
        confirmParams.leftMargin = dp(8);
        actions.addView(confirmBtn, confirmParams);

        card.addView(actions, actionsParams);
        root.addView(card, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        scroll.addView(root);
        setContentView(scroll);
    }

    private void launchBookingInMain(final Prefs.MealOption chosen) {
        final Intent intent = new Intent(this, MainActivity.class);
        intent.putExtra(MainActivity.EXTRA_DIRECT_BOOK_VALUE, chosen.value);
        intent.putExtra(MainActivity.EXTRA_DIRECT_BOOK_LABEL, chosen.label);
        intent.putExtra(MainActivity.EXTRA_DIRECT_BOOK_KEYWORD, chosen.keyword);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_SINGLE_TOP
                | Intent.FLAG_ACTIVITY_CLEAR_TOP);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            KeyguardManager km = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
            if (km != null && km.isKeyguardLocked()) {
                km.requestDismissKeyguard(this, new KeyguardManager.KeyguardDismissCallback() {
                    @Override
                    public void onDismissSucceeded() {
                        startActivity(intent);
                        finish();
                    }

                    @Override
                    public void onDismissCancelled() {
                        startActivity(intent);
                        finish();
                    }

                    @Override
                    public void onDismissError() {
                        startActivity(intent);
                        finish();
                    }
                });
                return;
            }
        }
        startActivity(intent);
        finish();
    }

    private TextView createPillBadge(String text, int bgColor, int textColor) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(textColor);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setPadding(dp(10), dp(4), dp(10), dp(4));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(bgColor);
        bg.setCornerRadius(dp(999));
        tv.setBackground(bg);
        return tv;
    }

    private Button createActionButton(String label, int bgColor) {
        Button btn = new Button(this);
        btn.setText(label);
        btn.setAllCaps(false);
        btn.setTextColor(COLOR_TEXT_PRIMARY);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setPadding(dp(16), dp(12), dp(16), dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(bgColor);
        bg.setCornerRadius(dp(12));
        btn.setBackground(bg);
        return btn;
    }

    private void updateMealOptionCards(
            List<LinearLayout> rows,
            List<View> radios,
            List<TextView> priceBadges,
            int selectedIndex
    ) {
        for (int i = 0; i < rows.size(); i++) {
            boolean sel = (i == selectedIndex);

            GradientDrawable rowBg = new GradientDrawable();
            rowBg.setColor(sel ? Color.parseColor("#1E1B4B") : COLOR_BG);
            rowBg.setCornerRadius(dp(12));
            rowBg.setStroke(dp(sel ? 2 : 1), sel ? COLOR_INDIGO : COLOR_BORDER);
            rows.get(i).setBackground(rowBg);

            GradientDrawable radioBg = new GradientDrawable();
            radioBg.setShape(GradientDrawable.OVAL);
            if (sel) {
                radioBg.setColor(COLOR_INDIGO);
                radioBg.setStroke(dp(3), Color.parseColor("#C7D2FE"));
            } else {
                radioBg.setColor(Color.TRANSPARENT);
                radioBg.setStroke(dp(2), COLOR_TEXT_SECONDARY);
            }
            radios.get(i).setBackground(radioBg);

            TextView badge = priceBadges.get(i);
            if (badge != null) {
                GradientDrawable bBg = new GradientDrawable();
                bBg.setColor(sel ? COLOR_PRIMARY : COLOR_BORDER);
                bBg.setCornerRadius(dp(999));
                badge.setBackground(bBg);
                badge.setTextColor(COLOR_TEXT_PRIMARY);
            }
        }
    }

    @Override
    protected void onDestroy() {
        AlarmSoundPlayer.stop();
        super.onDestroy();
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                getResources().getDisplayMetrics()
        ));
    }
}
