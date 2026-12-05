package bd.ac.ruet.diningbooker;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.Dialog;
import android.app.DownloadManager;
import android.app.NotificationManager;
import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.os.SystemClock;
import android.provider.OpenableColumns;
import android.provider.Settings;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.DownloadListener;
import android.webkit.JavascriptInterface;
import android.webkit.JsResult;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URISyntaxException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

/**
 * Main UI host with Schedule Dashboard, live Portal WebView, and safe Auto-Booking Engine.
 */
public class MainActivity extends Activity {

    public static final String EXTRA_DIRECT_BOOK_VALUE = "direct_book_value";
    public static final String EXTRA_DIRECT_BOOK_LABEL = "direct_book_label";
    public static final String EXTRA_DIRECT_BOOK_KEYWORD = "direct_book_keyword";

    private static final String START_URL = "https://students.ruet.ac.bd/student/dining";
    private static final int FILE_CHOOSER_REQUEST_CODE = 1001;
    private static final int REQ_POST_NOTIFICATIONS = 1002;
    private static final int REQ_PICK_RINGTONE = 1003;
    private static final int REQ_PICK_AUDIO_FILE = 1004;
    private static final long BACK_PRESS_INTERVAL_MS = 2000L;
    private static final long STEP_TIMEOUT_MS = 25000L;

    private static final int COLOR_BG = Color.parseColor("#0F172A");
    private static final int COLOR_CARD = Color.parseColor("#1E293B");
    private static final int COLOR_BORDER = Color.parseColor("#334155");
    private static final int COLOR_PRIMARY = Color.parseColor("#4F46E5");
    private static final int COLOR_INDIGO = Color.parseColor("#6366F1");
    private static final int COLOR_EMERALD = Color.parseColor("#10B981");
    private static final int COLOR_AMBER = Color.parseColor("#F59E0B");
    private static final int COLOR_RED = Color.parseColor("#EF4444");
    private static final int COLOR_TEXT_PRIMARY = Color.parseColor("#F8FAFC");
    private static final int COLOR_TEXT_SECONDARY = Color.parseColor("#94A3B8");

    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    // Tabs & containers
    private Button tabScheduleBtn;
    private Button tabPortalBtn;
    private ScrollView scheduleScroll;
    private FrameLayout portalContainer;
    private int activeTab = 0; // 0 = Schedule, 1 = Portal

    // Dashboard views
    private TextView statusBadgeText;
    private TextView balanceText;
    private TextView mealDateText;
    private TextView optionsCountText;
    private Switch reminderSwitch;
    private TextView reminderTimeText;
    private TextView soundNameText;
    private TextView nextTriggerText;
    private Dialog activeSoundDialog;
    private LinearLayout permissionsBanner;
    private Button grantNotifBtn;
    private Button grantAlarmBtn;
    private Button grantFullScreenBtn;
    private Button grantOverlayBtn;
    private TextView recentLogText;

    // Portal views
    private WebView webView;
    private ProgressBar progressBar;
    private LinearLayout autoBanner;
    private TextView autoBannerText;
    private LinearLayout errorOverlay;
    private TextView errorSubtitle;

    // WebView state
    private ValueCallback<Uri[]> filePathCallback;
    private String lastFailedUrl = START_URL;
    private boolean mainFrameError = false;
    private long lastBackPressMs = 0L;
    private boolean portalLoadedOnce = false;

    // Auto-booking state
    private final Deque<Prefs.MealOption> pendingQueue = new ArrayDeque<>();
    private final List<String> bookingSummaries = new ArrayList<>();
    private Prefs.MealOption currentItem = null;
    private boolean bookingActive = false;
    private boolean awaitingSubmissionResult = false;
    private boolean navigatedSinceSubmit = false;
    private int totalBookingCount = 0;
    private int completedBookingCount = 0;
    private final Runnable stepWatchdog = new Runnable() {
        @Override
        public void run() {
            if (bookingActive) {
                finishBookingWithSummary("Booking timed out while waiting for the portal to respond.");
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        NotificationHelper.ensureChannels(this);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(COLOR_BG);
        root.setFitsSystemWindows(true);

        root.addView(buildTabBar());

        FrameLayout contentFrame = new FrameLayout(this);
        scheduleScroll = buildScheduleDashboard();
        portalContainer = buildPortalContainer();
        contentFrame.addView(scheduleScroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        contentFrame.addView(portalContainer, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.addView(contentFrame, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        setContentView(root);

        configureWebView();
        switchTab(0);
        refreshDashboard();

        if (savedInstanceState != null) {
            webView.restoreState(savedInstanceState);
            portalLoadedOnce = true;
        }

        handleIntentPrompt(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntentPrompt(intent);
    }

    private void handleIntentPrompt(Intent intent) {
        if (intent == null) {
            return;
        }
        String directLabel = intent.getStringExtra(EXTRA_DIRECT_BOOK_LABEL);
        if (!TextUtils.isEmpty(directLabel)) {
            final String directVal = intent.getStringExtra(EXTRA_DIRECT_BOOK_VALUE);
            final String directKey = intent.getStringExtra(EXTRA_DIRECT_BOOK_KEYWORD);
            intent.removeExtra(EXTRA_DIRECT_BOOK_VALUE);
            intent.removeExtra(EXTRA_DIRECT_BOOK_LABEL);
            intent.removeExtra(EXTRA_DIRECT_BOOK_KEYWORD);
            NotificationHelper.cancelDailyPrompt(this);
            mainHandler.post(new Runnable() {
                @Override
                public void run() {
                    startBookingQueue(Collections.singletonList(new Prefs.MealOption(
                            directVal != null ? directVal : "",
                            directLabel,
                            directKey != null ? directKey : ""
                    )));
                }
            });
            return;
        }
        if (intent.getBooleanExtra(NotificationHelper.EXTRA_OPEN_MEAL_PROMPT, false)) {
            intent.removeExtra(NotificationHelper.EXTRA_OPEN_MEAL_PROMPT);
            NotificationHelper.cancelDailyPrompt(this);
            mainHandler.post(new Runnable() {
                @Override
                public void run() {
                    showMealPickerDialog();
                }
            });
        }
    }

    private LinearLayout buildTabBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setBackgroundColor(COLOR_BG);
        bar.setPadding(dp(16), dp(12), dp(16), dp(8));

        tabScheduleBtn = createTabButton("Schedule");
        tabScheduleBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                switchTab(0);
            }
        });

        tabPortalBtn = createTabButton("Portal");
        tabPortalBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                switchTab(1);
            }
        });

        LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0, dp(42), 1f);
        p1.rightMargin = dp(6);
        LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0, dp(42), 1f);
        p2.leftMargin = dp(6);

        bar.addView(tabScheduleBtn, p1);
        bar.addView(tabPortalBtn, p2);
        return bar;
    }

    private Button createTabButton(String title) {
        Button btn = new Button(this);
        btn.setText(title);
        btn.setAllCaps(false);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        return btn;
    }

    private void switchTab(int index) {
        activeTab = index;
        if (index == 0) {
            scheduleScroll.setVisibility(View.VISIBLE);
            portalContainer.setVisibility(View.GONE);
            styleTabButton(tabScheduleBtn, true);
            styleTabButton(tabPortalBtn, false);
            refreshDashboard();
        } else {
            scheduleScroll.setVisibility(View.GONE);
            portalContainer.setVisibility(View.VISIBLE);
            styleTabButton(tabScheduleBtn, false);
            styleTabButton(tabPortalBtn, true);
            if (!portalLoadedOnce) {
                portalLoadedOnce = true;
                webView.loadUrl(START_URL);
            }
        }
    }

    private void styleTabButton(Button btn, boolean selected) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(selected ? COLOR_PRIMARY : COLOR_CARD);
        bg.setCornerRadius(dp(10));
        if (!selected) {
            bg.setStroke(dp(1), COLOR_BORDER);
        }
        btn.setBackground(bg);
        btn.setTextColor(selected ? COLOR_TEXT_PRIMARY : COLOR_TEXT_SECONDARY);
    }

    private ScrollView buildScheduleDashboard() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(COLOR_BG);

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(16), dp(8), dp(16), dp(24));

        // 1. Portal Status Card
        LinearLayout statusCard = createCard();
        LinearLayout statusHeader = new LinearLayout(this);
        statusHeader.setOrientation(LinearLayout.HORIZONTAL);
        statusHeader.setGravity(Gravity.CENTER_VERTICAL);

        TextView statusTitle = createCardTitle("Portal Connection");
        statusHeader.addView(statusTitle, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        statusBadgeText = new TextView(this);
        statusBadgeText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        statusBadgeText.setTypeface(Typeface.DEFAULT_BOLD);
        statusBadgeText.setPadding(dp(10), dp(4), dp(10), dp(4));
        statusHeader.addView(statusBadgeText);
        statusCard.addView(statusHeader);

        balanceText = createBodyText("Wallet: Open portal once to sync");
        mealDateText = createBodyText("Next meal date: Not synced yet");
        optionsCountText = createBodyText("Meal options: Default (Lunch, Dinner)");
        statusCard.addView(balanceText);
        statusCard.addView(mealDateText);
        statusCard.addView(optionsCountText);

        Button openPortalBtn = createActionButton("Open Portal / Sign In", COLOR_PRIMARY);
        openPortalBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                portalLoadedOnce = true;
                switchTab(1);
                webView.loadUrl(START_URL);
            }
        });
        LinearLayout.LayoutParams openBtnParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        openBtnParams.topMargin = dp(12);
        statusCard.addView(openPortalBtn, openBtnParams);
        container.addView(statusCard, cardLayoutParams());

        // 2. Daily Reminder Card
        LinearLayout reminderCard = createCard();
        LinearLayout remHeader = new LinearLayout(this);
        remHeader.setOrientation(LinearLayout.HORIZONTAL);
        remHeader.setGravity(Gravity.CENTER_VERTICAL);

        TextView remTitle = createCardTitle("Daily Ask Reminder");
        remHeader.addView(remTitle, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        reminderSwitch = new Switch(this);
        reminderSwitch.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(CompoundButton buttonView, boolean isChecked) {
                if (!buttonView.isPressed()) {
                    return;
                }
                Prefs.setReminderEnabled(MainActivity.this, isChecked);
                if (isChecked) {
                    requestNotificationPermissionIfNeeded();
                    ReminderScheduler.scheduleNext(MainActivity.this);
                    Toast.makeText(MainActivity.this,
                            "Daily reminder set for " + ReminderScheduler.formatTime12h(
                                    Prefs.getReminderHour(MainActivity.this),
                                    Prefs.getReminderMinute(MainActivity.this)),
                            Toast.LENGTH_SHORT).show();
                } else {
                    ReminderScheduler.cancel(MainActivity.this);
                    Toast.makeText(MainActivity.this, "Daily reminder turned off", Toast.LENGTH_SHORT).show();
                }
                refreshDashboard();
            }
        });
        remHeader.addView(reminderSwitch);
        reminderCard.addView(remHeader);

        LinearLayout timeRow = new LinearLayout(this);
        timeRow.setOrientation(LinearLayout.HORIZONTAL);
        timeRow.setGravity(Gravity.CENTER_VERTICAL);
        timeRow.setPadding(dp(12), dp(12), dp(12), dp(12));
        GradientDrawable timeBg = new GradientDrawable();
        timeBg.setColor(COLOR_BG);
        timeBg.setCornerRadius(dp(10));
        timeBg.setStroke(dp(1), COLOR_BORDER);
        timeRow.setBackground(timeBg);
        timeRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openTimePicker();
            }
        });

        reminderTimeText = new TextView(this);
        reminderTimeText.setTextColor(COLOR_TEXT_PRIMARY);
        reminderTimeText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        reminderTimeText.setTypeface(Typeface.DEFAULT_BOLD);
        timeRow.addView(reminderTimeText, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button changeTimeBtn = createActionButton("Change", COLOR_BORDER);
        changeTimeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                openTimePicker();
            }
        });
        timeRow.addView(changeTimeBtn);

        LinearLayout.LayoutParams timeRowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        timeRowParams.topMargin = dp(10);
        reminderCard.addView(timeRow, timeRowParams);

        // Sound Selector Row
        LinearLayout soundRow = new LinearLayout(this);
        soundRow.setOrientation(LinearLayout.HORIZONTAL);
        soundRow.setGravity(Gravity.CENTER_VERTICAL);
        soundRow.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable soundBg = new GradientDrawable();
        soundBg.setColor(COLOR_BG);
        soundBg.setCornerRadius(dp(10));
        soundBg.setStroke(dp(1), COLOR_BORDER);
        soundRow.setBackground(soundBg);
        soundRow.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSoundPickerDialog();
            }
        });

        LinearLayout soundLabelCol = new LinearLayout(this);
        soundLabelCol.setOrientation(LinearLayout.VERTICAL);
        TextView soundCap = new TextView(this);
        soundCap.setText("Reminder Sound (30s ring)");
        soundCap.setTextColor(COLOR_TEXT_SECONDARY);
        soundCap.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        soundLabelCol.addView(soundCap);

        soundNameText = new TextView(this);
        soundNameText.setTextColor(COLOR_TEXT_PRIMARY);
        soundNameText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        soundNameText.setTypeface(Typeface.DEFAULT_BOLD);
        soundLabelCol.addView(soundNameText);
        soundRow.addView(soundLabelCol, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button changeSoundBtn = createActionButton("Change", COLOR_BORDER);
        changeSoundBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showSoundPickerDialog();
            }
        });
        soundRow.addView(changeSoundBtn);

        LinearLayout.LayoutParams soundRowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        soundRowParams.topMargin = dp(8);
        reminderCard.addView(soundRow, soundRowParams);

        nextTriggerText = createBodyText("");
        reminderCard.addView(nextTriggerText);

        // Conditional Permissions Banner
        permissionsBanner = new LinearLayout(this);
        permissionsBanner.setOrientation(LinearLayout.VERTICAL);
        permissionsBanner.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable permBg = new GradientDrawable();
        permBg.setColor(Color.parseColor("#451A03"));
        permBg.setCornerRadius(dp(10));
        permBg.setStroke(dp(1), COLOR_AMBER);
        permissionsBanner.setBackground(permBg);

        TextView permMsg = new TextView(this);
        permMsg.setText("Permissions needed so daily reminders fire reliably on time:");
        permMsg.setTextColor(Color.parseColor("#FDE68A"));
        permMsg.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        permissionsBanner.addView(permMsg);

        grantNotifBtn = createActionButton("Allow Notifications", COLOR_AMBER);
        grantNotifBtn.setTextColor(COLOR_BG);
        grantNotifBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                requestNotificationPermissionIfNeeded();
            }
        });
        LinearLayout.LayoutParams permBtnParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        permBtnParams.topMargin = dp(8);
        permissionsBanner.addView(grantNotifBtn, permBtnParams);

        grantAlarmBtn = createActionButton("Allow Exact Alarms", COLOR_AMBER);
        grantAlarmBtn.setTextColor(COLOR_BG);
        grantAlarmBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    try {
                        Intent i = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM);
                        i.setData(Uri.parse("package:" + getPackageName()));
                        startActivity(i);
                    } catch (Exception e) {
                        Toast.makeText(MainActivity.this, "Open App Settings to allow Alarms & reminders.", Toast.LENGTH_LONG).show();
                    }
                }
            }
        });
        permissionsBanner.addView(grantAlarmBtn, permBtnParams);

        grantFullScreenBtn = createActionButton("Allow Full-Screen Popups", COLOR_AMBER);
        grantFullScreenBtn.setTextColor(COLOR_BG);
        grantFullScreenBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (Build.VERSION.SDK_INT >= 34) {
                    try {
                        Intent i = new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT);
                        i.setData(Uri.parse("package:" + getPackageName()));
                        startActivity(i);
                    } catch (Exception e) {
                        Toast.makeText(MainActivity.this, "Open App Settings to allow full-screen notifications.", Toast.LENGTH_LONG).show();
                    }
                }
            }
        });
        permissionsBanner.addView(grantFullScreenBtn, permBtnParams);

        grantOverlayBtn = createActionButton("Allow Popup Over Other Apps", COLOR_AMBER);
        grantOverlayBtn.setTextColor(COLOR_BG);
        grantOverlayBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                try {
                    Intent i = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:" + getPackageName()));
                    startActivity(i);
                } catch (Exception e) {
                    Toast.makeText(MainActivity.this, "Open App Settings to allow Display over other apps.", Toast.LENGTH_LONG).show();
                }
            }
        });
        permissionsBanner.addView(grantOverlayBtn, permBtnParams);

        LinearLayout.LayoutParams bannerParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bannerParams.topMargin = dp(10);
        reminderCard.addView(permissionsBanner, bannerParams);

        Button testReminderBtn = createActionButton("Test Reminder Now", COLOR_BORDER);
        testReminderBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                requestNotificationPermissionIfNeeded();
                NotificationHelper.showDailyPrompt(MainActivity.this);
                startActivity(new Intent(MainActivity.this, ReminderPromptActivity.class));
            }
        });
        LinearLayout.LayoutParams testParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        testParams.topMargin = dp(10);
        reminderCard.addView(testReminderBtn, testParams);

        container.addView(reminderCard, cardLayoutParams());

        // 3. Book Meals Now Card
        LinearLayout bookCard = createCard();
        bookCard.addView(createCardTitle("Book Meals Now"));
        bookCard.addView(createBodyText("Pick Lunch, Dinner, or both right now and let the app submit your booking on the portal."));
        Button bookNowBtn = createActionButton("Pick Meal & Book Now", COLOR_EMERALD);
        bookNowBtn.setTextColor(COLOR_BG);
        bookNowBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                showMealPickerDialog();
            }
        });
        LinearLayout.LayoutParams bookNowParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bookNowParams.topMargin = dp(12);
        bookCard.addView(bookNowBtn, bookNowParams);
        container.addView(bookCard, cardLayoutParams());

        // 4. Recent Activity Card
        LinearLayout logCard = createCard();
        logCard.addView(createCardTitle("Recent Activity"));
        recentLogText = createBodyText("");
        logCard.addView(recentLogText);
        container.addView(logCard, cardLayoutParams());

        scroll.addView(container);
        return scroll;
    }

    private FrameLayout buildPortalContainer() {
        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(COLOR_BG);

        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);

        autoBanner = new LinearLayout(this);
        autoBanner.setOrientation(LinearLayout.HORIZONTAL);
        autoBanner.setGravity(Gravity.CENTER_VERTICAL);
        autoBanner.setBackgroundColor(COLOR_PRIMARY);
        autoBanner.setPadding(dp(12), dp(8), dp(12), dp(8));
        autoBanner.setVisibility(View.GONE);

        autoBannerText = new TextView(this);
        autoBannerText.setTextColor(COLOR_TEXT_PRIMARY);
        autoBannerText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        autoBannerText.setTypeface(Typeface.DEFAULT_BOLD);
        autoBanner.addView(autoBannerText, new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        Button stopBtn = createActionButton("Stop", COLOR_RED);
        stopBtn.setPadding(dp(12), dp(6), dp(12), dp(6));
        stopBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                cancelBooking("Auto-booking stopped by user.");
            }
        });
        autoBanner.addView(stopBtn);
        column.addView(autoBanner, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        webView = new WebView(this);
        webView.setBackgroundColor(COLOR_BG);
        column.addView(webView, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        frame.addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setProgressTintList(ColorStateList.valueOf(COLOR_INDIGO));
        progressBar.setProgressBackgroundTintList(ColorStateList.valueOf(Color.TRANSPARENT));
        progressBar.setVisibility(View.GONE);
        FrameLayout.LayoutParams pbParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(3));
        pbParams.gravity = Gravity.TOP;
        frame.addView(progressBar, pbParams);

        errorOverlay = buildErrorOverlay();
        frame.addView(errorOverlay, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        return frame;
    }

    private LinearLayout buildErrorOverlay() {
        LinearLayout overlay = new LinearLayout(this);
        overlay.setOrientation(LinearLayout.VERTICAL);
        overlay.setGravity(Gravity.CENTER);
        overlay.setBackgroundColor(COLOR_BG);
        int pad = dp(28);
        overlay.setPadding(pad, pad, pad, pad);
        overlay.setVisibility(View.GONE);

        TextView title = new TextView(this);
        title.setText("Unable to load portal");
        title.setTextColor(COLOR_TEXT_PRIMARY);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        overlay.addView(title);

        errorSubtitle = new TextView(this);
        errorSubtitle.setText("Please check your internet connection and try again.");
        errorSubtitle.setTextColor(COLOR_TEXT_SECONDARY);
        errorSubtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        errorSubtitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subParams.topMargin = dp(10);
        subParams.bottomMargin = dp(24);
        overlay.addView(errorSubtitle, subParams);

        LinearLayout buttons = new LinearLayout(this);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        buttons.setGravity(Gravity.CENTER);

        Button retryBtn = createActionButton("Retry", COLOR_PRIMARY);
        retryBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                errorOverlay.setVisibility(View.GONE);
                String target = TextUtils.isEmpty(lastFailedUrl) ? START_URL : lastFailedUrl;
                webView.loadUrl(target);
            }
        });
        buttons.addView(retryBtn);

        Button homeBtn = createActionButton("Dining Home", COLOR_CARD);
        LinearLayout.LayoutParams homeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        homeParams.leftMargin = dp(12);
        homeBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                errorOverlay.setVisibility(View.GONE);
                webView.loadUrl(START_URL);
            }
        });
        buttons.addView(homeBtn, homeParams);

        overlay.addView(buttons);
        return overlay;
    }

    private LinearLayout createCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(COLOR_CARD);
        bg.setCornerRadius(dp(14));
        bg.setStroke(dp(1), COLOR_BORDER);
        card.setBackground(bg);
        return card;
    }

    private LinearLayout.LayoutParams cardLayoutParams() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.bottomMargin = dp(14);
        return p;
    }

    private TextView createCardTitle(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(COLOR_TEXT_PRIMARY);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        return tv;
    }

    private TextView createBodyText(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(COLOR_TEXT_SECONDARY);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        p.topMargin = dp(6);
        tv.setLayoutParams(p);
        return tv;
    }

    private Button createActionButton(String label, int bgColor) {
        Button btn = new Button(this);
        btn.setText(label);
        btn.setAllCaps(false);
        btn.setTextColor(COLOR_TEXT_PRIMARY);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        btn.setTypeface(Typeface.DEFAULT_BOLD);
        btn.setPadding(dp(16), dp(10), dp(16), dp(10));

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(bgColor);
        bg.setCornerRadius(dp(10));
        btn.setBackground(bg);
        return btn;
    }

    private void openTimePicker() {
        int hour = Prefs.getReminderHour(this);
        int minute = Prefs.getReminderMinute(this);
        TimePickerDialog dlg = new TimePickerDialog(this, new TimePickerDialog.OnTimeSetListener() {
            @Override
            public void onTimeSet(TimePicker view, int hourOfDay, int minuteOfHour) {
                Prefs.setReminderTime(MainActivity.this, hourOfDay, minuteOfHour);
                if (Prefs.isReminderEnabled(MainActivity.this)) {
                    ReminderScheduler.scheduleNext(MainActivity.this);
                }
                refreshDashboard();
                Toast.makeText(MainActivity.this,
                        "Reminder time updated to " + ReminderScheduler.formatTime12h(hourOfDay, minuteOfHour),
                        Toast.LENGTH_SHORT).show();
            }
        }, hour, minute, false);
        dlg.show();
    }

    private void refreshDashboard() {
        boolean loggedIn = Prefs.isLoggedIn(this);
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setCornerRadius(dp(8));
        if (loggedIn) {
            statusBadgeText.setText("Connected");
            statusBadgeText.setTextColor(COLOR_BG);
            badgeBg.setColor(COLOR_EMERALD);
        } else {
            statusBadgeText.setText("Sign In Needed");
            statusBadgeText.setTextColor(COLOR_BG);
            badgeBg.setColor(COLOR_AMBER);
        }
        statusBadgeText.setBackground(badgeBg);

        String bal = Prefs.getLastBalance(this);
        balanceText.setText(TextUtils.isEmpty(bal)
                ? "Wallet: Open portal once to sync"
                : "Wallet: " + bal);

        String date = Prefs.getLastMealDate(this);
        mealDateText.setText(TextUtils.isEmpty(date)
                ? "Next meal date: Not synced yet"
                : "Next meal date: " + date);

        List<Prefs.MealOption> opts = Prefs.getAvailableMealOptions(this);
        boolean hasSynced = !TextUtils.isEmpty(Prefs.getSyncedOptionsJson(this));
        optionsCountText.setText(hasSynced
                ? "Synced meal options: " + opts.size()
                : "Meal options: Default (Lunch, Dinner) — open portal to sync");

        reminderSwitch.setChecked(Prefs.isReminderEnabled(this));
        reminderTimeText.setText(ReminderScheduler.formatTime12h(
                Prefs.getReminderHour(this), Prefs.getReminderMinute(this)));
        soundNameText.setText(Prefs.getSoundName(this));
        nextTriggerText.setText(ReminderScheduler.formatNextTrigger(this));

        boolean needNotif = Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED;
        boolean needAlarm = false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
            needAlarm = am != null && !am.canScheduleExactAlarms();
        }
        boolean needFullScreen = false;
        if (Build.VERSION.SDK_INT >= 34) {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            needFullScreen = nm != null && !nm.canUseFullScreenIntent();
        }
        boolean needOverlay = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !Settings.canDrawOverlays(this);

        grantNotifBtn.setVisibility(needNotif ? View.VISIBLE : View.GONE);
        grantAlarmBtn.setVisibility(needAlarm ? View.VISIBLE : View.GONE);
        grantFullScreenBtn.setVisibility(needFullScreen ? View.VISIBLE : View.GONE);
        grantOverlayBtn.setVisibility(needOverlay ? View.VISIBLE : View.GONE);
        permissionsBanner.setVisibility((needNotif || needAlarm || needFullScreen || needOverlay) ? View.VISIBLE : View.GONE);

        recentLogText.setText(Prefs.getLastBookingLog(this));
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_POST_NOTIFICATIONS);
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        refreshDashboard();
    }

    private void showSoundPickerDialog() {
        if (activeSoundDialog != null && activeSoundDialog.isShowing()) {
            activeSoundDialog.dismiss();
        }

        final Dialog dialog = new Dialog(this);
        activeSoundDialog = dialog;
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override
            public void onDismiss(DialogInterface d) {
                AlarmSoundPlayer.stop();
            }
        });

        ScrollView scroll = new ScrollView(this);
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setPadding(dp(20), dp(20), dp(20), dp(20));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(20), dp(20), dp(20));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(COLOR_CARD);
        cardBg.setCornerRadius(dp(20));
        cardBg.setStroke(dp(1), COLOR_BORDER);
        card.setBackground(cardBg);

        TextView titleTv = new TextView(this);
        titleTv.setText("Reminder Sound");
        titleTv.setTextColor(COLOR_TEXT_PRIMARY);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(titleTv);

        TextView subTv = new TextView(this);
        subTv.setText("Tap any sound to preview. Rings for 30s at reminder time.");
        subTv.setTextColor(COLOR_TEXT_SECONDARY);
        subTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        LinearLayout.LayoutParams subP = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subP.topMargin = dp(4);
        subP.bottomMargin = dp(14);
        card.addView(subTv, subP);

        final List<String> keys = new ArrayList<>();
        final List<String> names = new ArrayList<>();
        keys.add(Prefs.SOUND_CHIME);        names.add("Warm Chime (Default)");
        keys.add(Prefs.SOUND_BELL);         names.add("Dining Bell");
        keys.add(Prefs.SOUND_ALARM);        names.add("Morning Alarm");
        keys.add(Prefs.SOUND_MARIMBA);      names.add("Soft Marimba");
        keys.add(Prefs.SOUND_SYS_ALARM);    names.add("Phone Default Alarm");
        keys.add(Prefs.SOUND_SYS_RINGTONE); names.add("Phone Default Ringtone");

        String currentKey = Prefs.getSoundKey(this);
        String currentName = Prefs.getSoundName(this);
        if (currentKey.startsWith("uri:")) {
            keys.add(currentKey);
            names.add("Custom: " + currentName);
        }

        final int[] selectedIdx = new int[]{0};
        for (int i = 0; i < keys.size(); i++) {
            if (keys.get(i).equals(currentKey)) {
                selectedIdx[0] = i;
                break;
            }
        }

        final List<LinearLayout> rows = new ArrayList<>();
        final List<View> radios = new ArrayList<>();
        final List<TextView> dummyBadges = new ArrayList<>();

        for (int i = 0; i < keys.size(); i++) {
            final int index = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(11), dp(12), dp(11));

            View radio = new View(this);
            LinearLayout.LayoutParams rP = new LinearLayout.LayoutParams(dp(16), dp(16));
            rP.rightMargin = dp(12);
            row.addView(radio, rP);
            radios.add(radio);

            TextView nameTv = new TextView(this);
            nameTv.setText(names.get(i));
            nameTv.setTextColor(COLOR_TEXT_PRIMARY);
            nameTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            nameTv.setTypeface(Typeface.DEFAULT_BOLD);
            row.addView(nameTv, new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            dummyBadges.add(null);

            LinearLayout.LayoutParams rowP = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            rowP.bottomMargin = dp(6);
            card.addView(row, rowP);
            rows.add(row);

            row.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    selectedIdx[0] = index;
                    updateMealOptionCards(rows, radios, dummyBadges, index);
                    AlarmSoundPlayer.previewSound(MainActivity.this, keys.get(index));
                }
            });
        }
        updateMealOptionCards(rows, radios, dummyBadges, selectedIdx[0]);

        // Device sound pickers
        Button pickRingtoneBtn = createActionButton("Pick Phone Ringtone / Alarm", COLOR_PRIMARY);
        GradientDrawable prBg = new GradientDrawable();
        prBg.setColor(Color.parseColor("#312E81"));
        prBg.setCornerRadius(dp(10));
        prBg.setStroke(dp(1), COLOR_INDIGO);
        pickRingtoneBtn.setBackground(prBg);
        pickRingtoneBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AlarmSoundPlayer.stop();
                Intent i = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER);
                i.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL);
                i.putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Select Reminder Sound");
                i.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true);
                i.putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false);
                String cur = Prefs.getSoundKey(MainActivity.this);
                if (cur.startsWith("uri:")) {
                    i.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(cur.substring(4)));
                }
                try {
                    startActivityForResult(i, REQ_PICK_RINGTONE);
                } catch (ActivityNotFoundException e) {
                    Toast.makeText(MainActivity.this, "No ringtone picker found.", Toast.LENGTH_SHORT).show();
                }
            }
        });
        LinearLayout.LayoutParams devBtnP = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        devBtnP.topMargin = dp(8);
        card.addView(pickRingtoneBtn, devBtnP);

        Button pickAudioBtn = createActionButton("Choose Audio File (MP3 / WAV)", COLOR_BORDER);
        GradientDrawable paBg = new GradientDrawable();
        paBg.setColor(COLOR_BG);
        paBg.setCornerRadius(dp(10));
        paBg.setStroke(dp(1), COLOR_BORDER);
        pickAudioBtn.setBackground(paBg);
        pickAudioBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AlarmSoundPlayer.stop();
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                i.addCategory(Intent.CATEGORY_OPENABLE);
                i.setType("audio/*");
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
                try {
                    startActivityForResult(i, REQ_PICK_AUDIO_FILE);
                } catch (ActivityNotFoundException e) {
                    Toast.makeText(MainActivity.this, "No audio file picker found.", Toast.LENGTH_SHORT).show();
                }
            }
        });
        card.addView(pickAudioBtn, devBtnP);

        // Cancel & Save Row
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams actP = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actP.topMargin = dp(14);

        Button cancelBtn = createActionButton("Cancel", COLOR_BORDER);
        GradientDrawable cBg = new GradientDrawable();
        cBg.setColor(COLOR_BORDER);
        cBg.setCornerRadius(dp(12));
        cancelBtn.setBackground(cBg);
        cancelBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AlarmSoundPlayer.stop();
                dialog.dismiss();
            }
        });
        LinearLayout.LayoutParams pLeft = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        pLeft.rightMargin = dp(8);
        actions.addView(cancelBtn, pLeft);

        Button saveBtn = createActionButton("Save Sound", COLOR_EMERALD);
        saveBtn.setTextColor(COLOR_BG);
        GradientDrawable sBg = new GradientDrawable();
        sBg.setColor(COLOR_EMERALD);
        sBg.setCornerRadius(dp(12));
        saveBtn.setBackground(sBg);
        saveBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                AlarmSoundPlayer.stop();
                int idx = selectedIdx[0];
                String k = keys.get(idx);
                String n = names.get(idx);
                if (n.startsWith("Custom: ")) {
                    n = n.substring(8);
                } else if (n.endsWith(" (Default)")) {
                    n = n.substring(0, n.length() - 10);
                }
                Prefs.setSound(MainActivity.this, k, n);
                refreshDashboard();
                dialog.dismiss();
                Toast.makeText(MainActivity.this, "Reminder sound set to " + n, Toast.LENGTH_SHORT).show();
            }
        });
        LinearLayout.LayoutParams pRight = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.3f);
        pRight.leftMargin = dp(8);
        actions.addView(saveBtn, pRight);

        card.addView(actions, actP);
        outer.addView(card);
        scroll.addView(outer);
        dialog.setContentView(scroll);

        Window win = dialog.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            win.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }

    private String queryAudioDisplayName(Uri uri) {
        if (uri == null) {
            return "Custom Audio";
        }
        Cursor cursor = null;
        try {
            cursor = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (cursor != null && cursor.moveToFirst()) {
                int col = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (col >= 0) {
                    String name = cursor.getString(col);
                    if (!TextUtils.isEmpty(name)) {
                        return name;
                    }
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (cursor != null) {
                cursor.close();
            }
        }
        String last = uri.getLastPathSegment();
        return !TextUtils.isEmpty(last) ? last : "Custom Audio";
    }

    private void showMealPickerDialog() {
        NotificationHelper.cancelDailyPrompt(this);
        final List<Prefs.MealOption> options = Prefs.getAvailableMealOptions(this);

        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setPadding(dp(20), dp(20), dp(20), dp(20));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(20), dp(20), dp(20));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(COLOR_CARD);
        cardBg.setCornerRadius(dp(20));
        cardBg.setStroke(dp(1), COLOR_BORDER);
        card.setBackground(cardBg);

        // Top info chips (Meal Date & Wallet Balance)
        String mealDate = Prefs.getLastMealDate(this);
        String balance = Prefs.getLastBalance(this);
        if (!TextUtils.isEmpty(mealDate) || !TextUtils.isEmpty(balance)) {
            LinearLayout chipRow = new LinearLayout(this);
            chipRow.setOrientation(LinearLayout.HORIZONTAL);
            chipRow.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams chipRowParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            chipRowParams.bottomMargin = dp(12);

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

        // Title & Subtitle
        TextView titleTv = new TextView(this);
        titleTv.setText("Book Dining Token");
        titleTv.setTextColor(COLOR_TEXT_PRIMARY);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(titleTv);

        TextView subtitleTv = new TextView(this);
        subtitleTv.setText("Choose your meal for tomorrow");
        subtitleTv.setTextColor(COLOR_TEXT_SECONDARY);
        subtitleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        subParams.topMargin = dp(4);
        subParams.bottomMargin = dp(16);
        card.addView(subtitleTv, subParams);

        // Selectable Meal Option Cards (single-select)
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

        // Bottom Action Row
        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams actionsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        actionsParams.topMargin = dp(10);

        Button skipBtn = createActionButton("Skip", COLOR_BORDER);
        skipBtn.setTextColor(Color.parseColor("#E2E8F0"));
        GradientDrawable skipBg = new GradientDrawable();
        skipBg.setColor(COLOR_BORDER);
        skipBg.setCornerRadius(dp(12));
        skipBtn.setBackground(skipBg);
        skipBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Prefs.recordTimestampedLog(MainActivity.this, "Skipped booking.");
                refreshDashboard();
                dialog.dismiss();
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
                dialog.dismiss();
                startBookingQueue(Collections.singletonList(chosen));
            }
        });
        LinearLayout.LayoutParams confirmParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.4f);
        confirmParams.leftMargin = dp(8);
        actions.addView(confirmBtn, confirmParams);

        card.addView(actions, actionsParams);
        outer.addView(card);
        dialog.setContentView(outer);

        Window win = dialog.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            win.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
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

    private void startBookingQueue(List<Prefs.MealOption> selected) {
        pendingQueue.clear();
        pendingQueue.addAll(selected);
        bookingSummaries.clear();
        currentItem = null;
        bookingActive = true;
        awaitingSubmissionResult = false;
        navigatedSinceSubmit = false;
        totalBookingCount = selected.size();
        completedBookingCount = 0;

        autoBanner.setVisibility(View.VISIBLE);
        autoBannerText.setText("Loading RUET dining portal...");
        portalLoadedOnce = true;
        switchTab(1);
        resetWatchdog();
        webView.loadUrl(START_URL);
    }

    private void cancelBooking(String reason) {
        mainHandler.removeCallbacks(stepWatchdog);
        pendingQueue.clear();
        currentItem = null;
        bookingActive = false;
        awaitingSubmissionResult = false;
        autoBanner.setVisibility(View.GONE);
        Prefs.recordTimestampedLog(this, reason);
        refreshDashboard();
        Toast.makeText(this, reason, Toast.LENGTH_SHORT).show();
    }

    private void resetWatchdog() {
        mainHandler.removeCallbacks(stepWatchdog);
        mainHandler.postDelayed(stepWatchdog, STEP_TIMEOUT_MS);
    }

    private void processNextBookingStep() {
        if (!bookingActive) {
            return;
        }
        if (pendingQueue.isEmpty()) {
            finishBookingWithSummary(null);
            return;
        }
        currentItem = pendingQueue.pollFirst();
        awaitingSubmissionResult = true;
        navigatedSinceSubmit = false;
        completedBookingCount++;
        autoBannerText.setText("Booking " + currentItem.label + " (" + completedBookingCount + "/" + totalBookingCount + ")...");
        resetWatchdog();
        executeSingleBookingJs(currentItem);
    }

    private void finishBookingWithSummary(String extraError) {
        mainHandler.removeCallbacks(stepWatchdog);
        bookingActive = false;
        awaitingSubmissionResult = false;
        pendingQueue.clear();
        currentItem = null;
        autoBanner.setVisibility(View.GONE);

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < bookingSummaries.size(); i++) {
            if (i > 0) {
                sb.append("\n");
            }
            sb.append(bookingSummaries.get(i));
        }
        if (!TextUtils.isEmpty(extraError)) {
            if (sb.length() > 0) {
                sb.append("\n");
            }
            sb.append(extraError);
        }
        String finalSummary = sb.length() > 0 ? sb.toString() : "Booking finished.";
        Prefs.recordTimestampedLog(this, finalSummary.replace("\n", " | "));
        refreshDashboard();

        NotificationHelper.showBookingResult(this, "RUET Dining Booking", finalSummary);
        showResultDialog("Booking Result", finalSummary);
    }

    private void showResultDialog(String title, String message) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setPadding(dp(20), dp(20), dp(20), dp(20));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(20), dp(20), dp(20), dp(20));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(COLOR_CARD);
        cardBg.setCornerRadius(dp(20));
        cardBg.setStroke(dp(1), COLOR_BORDER);
        card.setBackground(cardBg);

        TextView titleTv = new TextView(this);
        titleTv.setText(title);
        titleTv.setTextColor(COLOR_TEXT_PRIMARY);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        titleTv.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(titleTv);

        TextView msgTv = new TextView(this);
        msgTv.setText(message);
        msgTv.setTextColor(Color.parseColor("#CBD5E1"));
        msgTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        LinearLayout.LayoutParams msgParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        msgParams.topMargin = dp(10);
        msgParams.bottomMargin = dp(18);
        card.addView(msgTv, msgParams);

        Button doneBtn = createActionButton("Done", COLOR_PRIMARY);
        GradientDrawable doneBg = new GradientDrawable();
        doneBg.setColor(COLOR_PRIMARY);
        doneBg.setCornerRadius(dp(12));
        doneBtn.setBackground(doneBg);
        doneBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        card.addView(doneBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        outer.addView(card);
        dialog.setContentView(outer);

        Window win = dialog.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            win.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
        }
        dialog.show();
    }

    private void configureWebView() {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setCacheMode(WebSettings.LOAD_DEFAULT);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setSupportZoom(true);
        settings.setBuiltInZoomControls(true);
        settings.setDisplayZoomControls(false);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setLoadsImagesAutomatically(true);
        settings.setBlockNetworkImage(false);
        settings.setBlockNetworkLoads(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        settings.setJavaScriptCanOpenWindowsAutomatically(true);
        settings.setSupportMultipleWindows(true);

        String defaultUa = settings.getUserAgentString();
        if (defaultUa != null) {
            settings.setUserAgentString(defaultUa.replace("; wv", "").replace("Version/4.0 ", ""));
        }

        CookieManager cookieManager = CookieManager.getInstance();
        cookieManager.setAcceptCookie(true);
        cookieManager.setAcceptThirdPartyCookies(webView, true);

        webView.addJavascriptInterface(new BookingBridge(), "RuetBookerBridge");
        webView.setWebViewClient(new PortalWebViewClient());
        webView.setWebChromeClient(new PortalWebChromeClient());
        webView.setDownloadListener(new PortalDownloadListener());
    }

    private void syncPortalMetadataJs() {
        String js = "(function(){"
                + "try{"
                + "var forms=Array.prototype.slice.call(document.querySelectorAll('form'));"
                + "var targetForm=null;"
                + "for(var i=0;i<forms.length;i++){"
                + "  var f=forms[i];"
                + "  var txt=(f.innerText||'').toLowerCase();"
                + "  var sel=f.querySelector('select');"
                + "  var btn=f.querySelector('button[type=submit],input[type=submit],button');"
                + "  if(sel&&btn&&(txt.indexOf('buy')!==-1||txt.indexOf('meal')!==-1)){targetForm=f;break;}"
                + "}"
                + "var opts=[];"
                + "var mealDate='';"
                + "if(targetForm){"
                + "  var sel=targetForm.querySelector('select');"
                + "  for(var j=0;j<sel.options.length;j++){"
                + "    var o=sel.options[j];"
                + "    if(!o.disabled&&o.value!==''){opts.push({value:o.value,label:(o.textContent||'').replace(/\\s+/g,' ').trim()});}"
                + "  }"
                + "  var inputs=targetForm.querySelectorAll('input');"
                + "  for(var k=0;k<inputs.length;k++){"
                + "    var inp=inputs[k];"
                + "    if(inp.type!=='hidden'&&inp.value){mealDate=inp.value.trim();break;}"
                + "  }"
                + "}"
                + "var bodyTxt=document.body?document.body.innerText:'';"
                + "var balMatch=bodyTxt.match(/Tk\\s*[0-9,]+(?:\\.[0-9]{1,2})?/i);"
                + "var bal=balMatch?balMatch[0].trim():'';"
                + "RuetBookerBridge.onPortalSynced(JSON.stringify(opts),bal,mealDate);"
                + "}catch(e){}"
                + "})();";
        webView.evaluateJavascript(js, null);
    }

    private void executeSingleBookingJs(Prefs.MealOption item) {
        String qVal = JSONObject.quote(item.value != null ? item.value : "");
        String qLabel = JSONObject.quote(item.label != null ? item.label : "");
        String qKeyword = JSONObject.quote(item.keyword != null ? item.keyword : "");

        String js = "(function(){"
                + "var targetVal=" + qVal + ";"
                + "var targetLabel=" + qLabel + ".toLowerCase();"
                + "var targetKey=" + qKeyword + ".toLowerCase();"
                + "function findMealControls(){"
                + "  var forms=Array.prototype.slice.call(document.querySelectorAll('form'));"
                + "  for(var i=0;i<forms.length;i++){"
                + "    var f=forms[i];"
                + "    var txt=(f.innerText||'').toLowerCase();"
                + "    var sel=f.querySelector('select');"
                + "    var btn=f.querySelector('button[type=submit],input[type=submit]');"
                + "    if(!btn){"
                + "      var bs=f.querySelectorAll('button');"
                + "      for(var b=0;b<bs.length;b++){if((bs[b].innerText||'').toLowerCase().indexOf('buy')!==-1){btn=bs[b];break;}}"
                + "    }"
                + "    if(sel&&btn&&(txt.indexOf('buy')!==-1||txt.indexOf('meal')!==-1||txt.indexOf('lunch')!==-1||txt.indexOf('dinner')!==-1)){"
                + "      return {sel:sel,btn:btn};"
                + "    }"
                + "  }"
                + "  var sels=Array.prototype.slice.call(document.querySelectorAll('select'));"
                + "  for(var s=0;s<sels.length;s++){"
                + "    var sel=sels[s];"
                + "    var matchOpt=false;"
                + "    for(var o=0;o<sel.options.length;o++){"
                + "      var ot=(sel.options[o].textContent||'').replace(/\\s+/g,' ').trim().toLowerCase();"
                + "      if(ot.indexOf('lunch')!==-1||ot.indexOf('dinner')!==-1||ot.indexOf('tk')!==-1){matchOpt=true;break;}"
                + "    }"
                + "    if(!matchOpt)continue;"
                + "    var box=sel.closest('form')||sel.parentElement;"
                + "    while(box&&box!==document.body){"
                + "      var btn=box.querySelector('button[type=submit],input[type=submit]');"
                + "      if(!btn){"
                + "        var bs=box.querySelectorAll('button');"
                + "        for(var b=0;b<bs.length;b++){"
                + "          var bt=(bs[b].innerText||'').toLowerCase();"
                + "          if(bt.indexOf('buy')!==-1||bt.indexOf('purchase')!==-1||bt.indexOf('book')!==-1){btn=bs[b];break;}"
                + "        }"
                + "      }"
                + "      if(btn){return {sel:sel,btn:btn};}"
                + "      box=box.parentElement;"
                + "    }"
                + "  }"
                + "  return null;"
                + "}"
                + "function tryRun(attempt){"
                + "  try{"
                + "    var ctrl=findMealControls();"
                + "    if(!ctrl){"
                + "      if(attempt<12){setTimeout(function(){tryRun(attempt+1);},350);return;}"
                + "      RuetBookerBridge.onBookingStepResult('error','Meal purchase form not found on page.');return;"
                + "    }"
                + "    var sel=ctrl.sel;"
                + "    var btn=ctrl.btn;"
                + "    if(btn.disabled){RuetBookerBridge.onBookingStepResult('error','Buy button is currently disabled on the portal.');return;}"
                + "    var chosen=null;"
                + "    var wantGuest=targetLabel.indexOf('guest')!==-1||targetKey.indexOf('guest')!==-1;"
                + "    for(var j=0;j<sel.options.length;j++){"
                + "      var o=sel.options[j];if(o.disabled||o.value==='')continue;"
                + "      if(targetVal&&o.value===targetVal){chosen=o;break;}"
                + "    }"
                + "    if(!chosen){"
                + "      for(var j=0;j<sel.options.length;j++){"
                + "        var o=sel.options[j];if(o.disabled||o.value==='')continue;"
                + "        var ot=(o.textContent||'').replace(/\\s+/g,' ').trim().toLowerCase();"
                + "        if(ot===targetLabel){chosen=o;break;}"
                + "      }"
                + "    }"
                + "    if(!chosen&&targetKey){"
                + "      for(var j=0;j<sel.options.length;j++){"
                + "        var o=sel.options[j];if(o.disabled||o.value==='')continue;"
                + "        var ot=(o.textContent||'').replace(/\\s+/g,' ').trim().toLowerCase();"
                + "        if(targetKey==='both'){if(ot.indexOf('lunch')!==-1&&ot.indexOf('dinner')!==-1){chosen=o;break;}}"
                + "        else if(ot.indexOf(targetKey)!==-1&&(wantGuest||ot.indexOf('guest')===-1)){chosen=o;break;}"
                + "      }"
                + "    }"
                + "    if(!chosen){RuetBookerBridge.onBookingStepResult('error','Requested meal option not found on portal.');return;}"
                + "    sel.value=chosen.value;"
                + "    sel.dispatchEvent(new Event('input',{bubbles:true}));"
                + "    sel.dispatchEvent(new Event('change',{bubbles:true}));"
                + "    window.__ruetBookerSubmitted=true;"
                + "    btn.click();"
                + "    setTimeout(function(){"
                + "      try{"
                + "        var modalBtn=document.querySelector('.swal2-confirm');"
                + "        if(!modalBtn){"
                + "          var cand=document.querySelectorAll('.modal.show button,[role=dialog] button');"
                + "          for(var m=0;m<cand.length;m++){"
                + "            var mt=(cand[m].innerText||'').trim().toLowerCase();"
                + "            if(mt==='confirm'||mt==='yes'||mt==='ok'||mt==='proceed'){modalBtn=cand[m];break;}"
                + "          }"
                + "        }"
                + "        if(modalBtn&&modalBtn.offsetParent!==null){modalBtn.click();}"
                + "      }catch(ignored){}"
                + "    },1800);"
                + "    setTimeout(function(){"
                + "      if(window.__ruetBookerSubmitted){"
                + "        window.__ruetBookerSubmitted=false;"
                + "        var msg='';"
                + "        var el=document.querySelector('.swal2-html-container,.swal2-title,[role=alert],.alert-success,.alert-danger,.alert-warning,.alert,.bg-emerald-50,.bg-green-50,.bg-red-50,.bg-amber-50');"
                + "        if(el&&el.innerText){msg=el.innerText.replace(/\\s+/g,' ').trim();}"
                + "        RuetBookerBridge.onBookingStepResult('ajax_done',msg||'Submitted.');"
                + "      }"
                + "    },6000);"
                + "  }catch(e){RuetBookerBridge.onBookingStepResult('error','Script error: '+e.message);}"
                + "}"
                + "tryRun(0);"
                + "})();";
        webView.evaluateJavascript(js, null);
    }

    private void readSubmissionOutcomeJs() {
        String js = "(function(){"
                + "try{"
                + "window.__ruetBookerSubmitted=false;"
                + "var selectors=['.swal2-html-container','.swal2-title','[role=alert]','.alert-success','.alert-danger','.alert-warning','.alert','.bg-emerald-50','.bg-green-50','.bg-red-50','.bg-amber-50','.text-emerald-600','.text-green-600','.text-red-600','.text-rose-600','.text-emerald-300','.text-emerald-400','.text-red-400','.text-rose-400'];"
                + "var msg='';"
                + "for(var i=0;i<selectors.length;i++){"
                + "  var el=document.querySelector(selectors[i]);"
                + "  if(el&&el.innerText&&el.innerText.trim().length>2){msg=el.innerText.replace(/\\s+/g,' ').trim();break;}"
                + "}"
                + "var bodyTxt=document.body?document.body.innerText:'';"
                + "var balMatch=bodyTxt.match(/Tk\\s*[0-9,]+(?:\\.[0-9]{1,2})?/i);"
                + "var bal=balMatch?balMatch[0].trim():'';"
                + "var out=msg||'Booking request processed.';"
                + "if(bal&&out.indexOf(bal)===-1){out+=' (Wallet: '+bal+')';}"
                + "RuetBookerBridge.onBookingStepResult('page_done',out);"
                + "}catch(e){RuetBookerBridge.onBookingStepResult('page_done','Booking request processed.');}"
                + "})();";
        webView.evaluateJavascript(js, null);
    }

    private class BookingBridge {
        @JavascriptInterface
        public void onPortalSynced(final String optionsJson, final String balance, final String mealDate) {
            mainHandler.post(new Runnable() {
                @Override
                public void run() {
                    if (!TextUtils.isEmpty(optionsJson) && !"[]".equals(optionsJson)) {
                        Prefs.setSyncedOptionsJson(MainActivity.this, optionsJson);
                    }
                    if (!TextUtils.isEmpty(balance)) {
                        Prefs.setLastBalance(MainActivity.this, balance);
                    }
                    if (!TextUtils.isEmpty(mealDate)) {
                        Prefs.setLastMealDate(MainActivity.this, mealDate);
                    }
                    refreshDashboard();
                }
            });
        }

        @JavascriptInterface
        public void onBookingStepResult(final String status, final String message) {
            mainHandler.post(new Runnable() {
                @Override
                public void run() {
                    if (!bookingActive) {
                        return;
                    }
                    if ("ajax_done".equals(status) && navigatedSinceSubmit) {
                        return;
                    }
                    String label = currentItem != null ? currentItem.label : "Meal";
                    if ("error".equals(status)) {
                        bookingSummaries.add(label + ": Failed (" + message + ")");
                        awaitingSubmissionResult = false;
                        finishBookingWithSummary(null);
                        return;
                    }
                    bookingSummaries.add(label + ": " + (TextUtils.isEmpty(message) ? "Submitted" : message));
                    awaitingSubmissionResult = false;
                    processNextBookingStep();
                }
            });
        }
    }

    private boolean handleExternalUrl(String url) {
        if (TextUtils.isEmpty(url)) {
            return false;
        }
        if (url.startsWith("http://") || url.startsWith("https://")) {
            return false;
        }
        if (url.startsWith("intent://")) {
            try {
                Intent intent = Intent.parseUri(url, Intent.URI_INTENT_SCHEME);
                if (intent != null) {
                    if (intent.resolveActivity(getPackageManager()) != null) {
                        startActivity(intent);
                        return true;
                    }
                    String fallbackUrl = intent.getStringExtra("browser_fallback_url");
                    if (!TextUtils.isEmpty(fallbackUrl)) {
                        webView.loadUrl(fallbackUrl);
                        return true;
                    }
                }
            } catch (URISyntaxException | ActivityNotFoundException ignored) {
                return true;
            }
            return true;
        }

        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "No app found to open this link.", Toast.LENGTH_SHORT).show();
        }
        return true;
    }

    private class PortalWebViewClient extends WebViewClient {
        @Override
        public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            if (request == null || request.getUrl() == null) {
                return false;
            }
            return handleExternalUrl(request.getUrl().toString());
        }

        @Override
        public void onPageStarted(WebView view, String url, Bitmap favicon) {
            mainFrameError = false;
            errorOverlay.setVisibility(View.GONE);
            progressBar.setVisibility(View.VISIBLE);
            if (bookingActive && awaitingSubmissionResult) {
                navigatedSinceSubmit = true;
            }
        }

        @Override
        public void onPageFinished(WebView view, String url) {
            progressBar.setVisibility(View.GONE);
            CookieManager.getInstance().flush();
            if (url == null) {
                return;
            }
            if (url.contains("/login")) {
                Prefs.setLoggedIn(MainActivity.this, false);
                refreshDashboard();
                if (bookingActive) {
                    mainHandler.removeCallbacks(stepWatchdog);
                    autoBannerText.setText("Please sign in (check 'Keep me signed in') — booking will continue automatically!");
                }
            } else if (url.contains("/student/dining")) {
                Prefs.setLoggedIn(MainActivity.this, true);
                syncPortalMetadataJs();
                if (bookingActive) {
                    if (awaitingSubmissionResult) {
                        readSubmissionOutcomeJs();
                    } else if (!pendingQueue.isEmpty()) {
                        processNextBookingStep();
                    } else {
                        finishBookingWithSummary(null);
                    }
                }
            }
        }

        @Override
        public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
            if (request != null && request.isForMainFrame()) {
                mainFrameError = true;
                lastFailedUrl = request.getUrl() != null ? request.getUrl().toString() : START_URL;
                CharSequence desc = error != null ? error.getDescription() : null;
                errorSubtitle.setText(!TextUtils.isEmpty(desc)
                        ? desc.toString()
                        : "Please check your internet connection and try again.");
                progressBar.setVisibility(View.GONE);
                errorOverlay.setVisibility(View.VISIBLE);
                if (bookingActive) {
                    finishBookingWithSummary("Network error while loading portal: " + errorSubtitle.getText());
                }
            }
        }
    }

    private class PortalWebChromeClient extends WebChromeClient {
        @Override
        public void onProgressChanged(WebView view, int newProgress) {
            if (newProgress >= 100) {
                progressBar.setProgress(100);
                progressBar.setVisibility(View.GONE);
            } else {
                if (!mainFrameError) {
                    progressBar.setVisibility(View.VISIBLE);
                }
                progressBar.setProgress(newProgress);
            }
        }

        @Override
        public boolean onJsConfirm(WebView view, String url, String message, JsResult result) {
            if (bookingActive && awaitingSubmissionResult) {
                result.confirm();
                return true;
            }
            return super.onJsConfirm(view, url, message, result);
        }

        @Override
        public boolean onShowFileChooser(
                WebView view,
                ValueCallback<Uri[]> callback,
                FileChooserParams fileChooserParams
        ) {
            if (filePathCallback != null) {
                filePathCallback.onReceiveValue(null);
            }
            filePathCallback = callback;

            Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);

            boolean allowMultiple = fileChooserParams != null
                    && fileChooserParams.getMode() == FileChooserParams.MODE_OPEN_MULTIPLE;
            intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, allowMultiple);

            List<String> validMimeTypes = new ArrayList<>();
            if (fileChooserParams != null && fileChooserParams.getAcceptTypes() != null) {
                for (String raw : fileChooserParams.getAcceptTypes()) {
                    if (raw == null) {
                        continue;
                    }
                    String trimmed = raw.trim();
                    int slash = trimmed.indexOf('/');
                    if (slash > 0 && slash < trimmed.length() - 1) {
                        validMimeTypes.add(trimmed);
                    }
                }
            }

            if (validMimeTypes.isEmpty()) {
                intent.setType("*/*");
            } else if (validMimeTypes.size() == 1) {
                intent.setType(validMimeTypes.get(0));
            } else {
                intent.setType("*/*");
                intent.putExtra(Intent.EXTRA_MIME_TYPES, validMimeTypes.toArray(new String[0]));
            }

            try {
                startActivityForResult(Intent.createChooser(intent, "Choose file"), FILE_CHOOSER_REQUEST_CODE);
            } catch (ActivityNotFoundException e) {
                filePathCallback.onReceiveValue(null);
                filePathCallback = null;
                Toast.makeText(MainActivity.this, "No file picker available.", Toast.LENGTH_SHORT).show();
                return false;
            }
            return true;
        }

        @Override
        public boolean onCreateWindow(WebView view, boolean isDialog, boolean isUserGesture, Message resultMsg) {
            final WebView tempWebView = new WebView(MainActivity.this);
            tempWebView.setWebViewClient(new WebViewClient() {
                @Override
                public boolean shouldOverrideUrlLoading(WebView popupView, WebResourceRequest request) {
                    if (request != null && request.getUrl() != null) {
                        String targetUrl = request.getUrl().toString();
                        if (!handleExternalUrl(targetUrl)) {
                            webView.loadUrl(targetUrl);
                        }
                    }
                    tempWebView.destroy();
                    return true;
                }
            });
            WebView.WebViewTransport transport = (WebView.WebViewTransport) resultMsg.obj;
            transport.setWebView(tempWebView);
            resultMsg.sendToTarget();
            return true;
        }
    }

    private class PortalDownloadListener implements DownloadListener {
        @Override
        public void onDownloadStart(
                String url,
                String userAgent,
                String contentDisposition,
                String mimeType,
                long contentLength
        ) {
            if (TextUtils.isEmpty(url) || (!url.startsWith("http://") && !url.startsWith("https://"))) {
                Toast.makeText(MainActivity.this, "Unsupported download link.", Toast.LENGTH_SHORT).show();
                return;
            }
            try {
                DownloadManager.Request request = new DownloadManager.Request(Uri.parse(url));
                String filename = URLUtil.guessFileName(url, contentDisposition, mimeType);
                if (!TextUtils.isEmpty(mimeType)) {
                    request.setMimeType(mimeType);
                }
                String cookies = CookieManager.getInstance().getCookie(url);
                if (!TextUtils.isEmpty(cookies)) {
                    request.addRequestHeader("Cookie", cookies);
                }
                if (!TextUtils.isEmpty(userAgent)) {
                    request.addRequestHeader("User-Agent", userAgent);
                }
                request.setTitle(filename);
                request.setDescription("Downloading from RUET Student Portal");
                request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
                request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, filename);

                DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
                if (dm != null) {
                    dm.enqueue(request);
                    Toast.makeText(MainActivity.this, "Downloading " + filename, Toast.LENGTH_SHORT).show();
                }
            } catch (Exception e) {
                Toast.makeText(MainActivity.this, "Download failed: " + e.getMessage(), Toast.LENGTH_SHORT).show();
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_PICK_RINGTONE) {
            if (resultCode == RESULT_OK && data != null) {
                Uri uri = data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
                if (uri != null) {
                    String title = "Device Ringtone";
                    try {
                        Ringtone rt = RingtoneManager.getRingtone(this, uri);
                        if (rt != null) {
                            String t = rt.getTitle(this);
                            if (!TextUtils.isEmpty(t)) {
                                title = t;
                            }
                        }
                    } catch (Exception ignored) {
                    }
                    String key = "uri:" + uri.toString();
                    Prefs.setSound(this, key, title);
                    refreshDashboard();
                    if (activeSoundDialog != null && activeSoundDialog.isShowing()) {
                        activeSoundDialog.dismiss();
                    }
                    AlarmSoundPlayer.previewSound(this, key);
                    Toast.makeText(this, "Sound set: " + title, Toast.LENGTH_SHORT).show();
                }
            }
            return;
        }
        if (requestCode == REQ_PICK_AUDIO_FILE) {
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                Uri uri = data.getData();
                try {
                    getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                } catch (Exception ignored) {
                }
                String title = queryAudioDisplayName(uri);
                String key = "uri:" + uri.toString();
                Prefs.setSound(this, key, title);
                refreshDashboard();
                if (activeSoundDialog != null && activeSoundDialog.isShowing()) {
                    activeSoundDialog.dismiss();
                }
                AlarmSoundPlayer.previewSound(this, key);
                Toast.makeText(this, "Audio file set: " + title, Toast.LENGTH_SHORT).show();
            }
            return;
        }
        if (requestCode == FILE_CHOOSER_REQUEST_CODE) {
            if (filePathCallback == null) {
                super.onActivityResult(requestCode, resultCode, data);
                return;
            }
            Uri[] results = null;
            if (resultCode == RESULT_OK && data != null) {
                if (data.getClipData() != null) {
                    int count = data.getClipData().getItemCount();
                    results = new Uri[count];
                    for (int i = 0; i < count; i++) {
                        results[i] = data.getClipData().getItemAt(i).getUri();
                    }
                } else if (data.getData() != null) {
                    results = new Uri[]{data.getData()};
                }
            }
            filePathCallback.onReceiveValue(results);
            filePathCallback = null;
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    @Override
    public void onBackPressed() {
        if (activeTab == 1) {
            if (errorOverlay.getVisibility() == View.VISIBLE && webView.canGoBack()) {
                errorOverlay.setVisibility(View.GONE);
                webView.goBack();
                return;
            }
            if (webView.canGoBack()) {
                webView.goBack();
                return;
            }
            switchTab(0);
            return;
        }

        long now = SystemClock.elapsedRealtime();
        if (now - lastBackPressMs <= BACK_PRESS_INTERVAL_MS) {
            super.onBackPressed();
        } else {
            lastBackPressMs = now;
            Toast.makeText(this, "Press back again to exit", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshDashboard();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (webView != null) {
            webView.saveState(outState);
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        CookieManager.getInstance().flush();
    }

    @Override
    protected void onDestroy() {
        mainHandler.removeCallbacks(stepWatchdog);
        if (webView != null) {
            ViewGroup parent = (ViewGroup) webView.getParent();
            if (parent != null) {
                parent.removeView(webView);
            }
            webView.stopLoading();
            webView.setWebViewClient(null);
            webView.setWebChromeClient(null);
            webView.destroy();
            webView = null;
        }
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
