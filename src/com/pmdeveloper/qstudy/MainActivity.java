package com.pmdeveloper.qstudy;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.qtensor.ocr.QTensorOcrNative;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * QStudy MainActivity — Nordic Warm Paper + Cobalt Ink Bento Library,
 * Floating Bottom Navigation Dock + Raised Scan FAB, Tap-to-Flip Flashcards,
 * 4-Option Quiz, 25:00 Pomodoro Focus Timer, and Share Summary PNG / Markdown / Anki CSV.
 */
public class MainActivity extends Activity implements ProEntitlementManager.Listener {
    private static final String PREFS = "qstudy_ui_prefs";
    private static final String KEY_LIGHT = "theme_light";
    private static final int REQ_PICK_IMAGE = 501;
    private static final int REQ_CAMERA = 502;
    private static final int REQ_CAMERA_PERM = 503;

    private static final int PAGE_LIBRARY = 0;
    private static final int PAGE_STUDY = 1;

    private static final int STUDY_FLASHCARDS = 0;
    private static final int STUDY_QUIZ = 1;
    private static final int STUDY_POMODORO = 2;

    private static final String[] SUBJECTS = { "Science", "Math", "History", "Language", "Exam", "General" };

    private enum EngineState { LOADING, READY, ERROR }

    private boolean lightTheme = true;
    private int currentPage = PAGE_LIBRARY;
    private int studyMode = STUDY_FLASHCARDS;
    private String selectedSubject = "ALL";
    private String searchQuery = "";
    private String activeDeckId = "";
    private int flashIndex = 0;
    private boolean flashFlipped = false;

    // Quiz state
    private final List<StudyModels.Flashcard> quizPool = new ArrayList<>();
    private final List<String> quizOptions = new ArrayList<>();
    private int quizIndex = 0;
    private int quizScore = 0;
    private int quizPickedOpt = -1;
    private boolean quizAnswered = false;

    // Pomodoro state
    private boolean pomoBreakMode = false;
    private boolean pomoRunning = false;
    private int pomoSecondsLeft = 25 * 60;
    private final Handler pomoHandler = new Handler(Looper.getMainLooper());
    private StudyCanvasViews.PomodoroDialView pomoDialView;

    private boolean scanning = false;
    private boolean nlpReady = false;
    private EngineState engineState = EngineState.LOADING;
    private String engineError = "";

    private long nativeHandle = 0L;
    private QStudyModelManager modelManager;
    private ProEntitlementManager proManager;
    private AdMobRewardedManager adMobManager;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private Uri pendingCameraUri;

    private LinearLayout deckListHost;

    private final Runnable pomoTick = new Runnable() {
        @Override
        public void run() {
            if (!pomoRunning) return;
            if (pomoSecondsLeft > 0) {
                pomoSecondsLeft--;
                if (pomoDialView != null) {
                    int total = (pomoBreakMode ? 5 : 25) * 60;
                    int acc = pomoBreakMode ? StudyTheme.sage(lightTheme) : StudyTheme.primary(lightTheme);
                    pomoDialView.setState(pomoSecondsLeft, total,
                            pomoBreakMode ? t("BREAK") : t("FOCUS"),
                            acc, StudyTheme.mutedPillColor(lightTheme), StudyTheme.textPrimary(lightTheme));
                }
                pomoHandler.postDelayed(this, 1000L);
            } else {
                pomoRunning = false;
                pomoBreakMode = !pomoBreakMode;
                pomoSecondsLeft = (pomoBreakMode ? 5 : 25) * 60;
                StudyStore.recordStudyActivity(MainActivity.this);
                if (currentPage == PAGE_STUDY && studyMode == STUDY_POMODORO) rebuildUi();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        lightTheme = getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(KEY_LIGHT, true);
        modelManager = new QStudyModelManager(this);
        proManager = new ProEntitlementManager(this, this);
        if (!ProEntitlementManager.isPro(this)) {
            adMobManager = new AdMobRewardedManager(this);
        }

        applySystemBars();
        rebuildUi();
        initEngineAsync();
        handleIncomingIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        handleIncomingIntent(intent);
    }

    private void handleIncomingIntent(Intent intent) {
        if (intent != null && Intent.ACTION_SEND.equals(intent.getAction())) {
            Uri uri = intent.getParcelableExtra(Intent.EXTRA_STREAM);
            if (uri != null) processNoteUri(uri);
        }
    }

    private void initEngineAsync() {
        executor.execute(() -> {
            try {
                ensureEngineLoaded();
            } catch (Throwable t) {
                engineState = EngineState.ERROR;
                engineError = t.getMessage() != null ? t.getMessage() : "init error";
                runOnUiThread(this::rebuildUi);
            }
        });
    }

    private synchronized void ensureEngineLoaded() throws Exception {
        if (nativeHandle != 0L && engineState == EngineState.READY) return;
        File textModel = modelManager.ensureTextModel();
        File nlpModel = modelManager.ensureNlpModel();
        long handle = QTensorOcrNative.nativeCreate(4);
        if (handle == 0L) throw new IllegalStateException("Failed to initialize AI engine");
        int tRc = QTensorOcrNative.nativeLoadText(handle, textModel.getAbsolutePath());
        QTensorOcrNative.nativeSetQualityMode(handle, false);
        int nRc = QTensorOcrNative.nativeLoadNlp(handle, nlpModel.getAbsolutePath());
        Log.i("QStudyAI", "nativeLoadText rc=" + tRc + " nativeLoadNlp rc=" + nRc);
        if (tRc != 0) throw new IllegalStateException("OCR model rc=" + tRc);
        nativeHandle = handle;
        nlpReady = (nRc == 0);
        engineState = EngineState.READY;
        runOnUiThread(this::rebuildUi);
    }

    @Override
    protected void onDestroy() {
        pomoRunning = false;
        pomoHandler.removeCallbacks(pomoTick);
        if (proManager != null) proManager.destroy();
        if (nativeHandle != 0L) {
            try { QTensorOcrNative.nativeDestroy(nativeHandle); } catch (Throwable ignored) {}
            nativeHandle = 0L;
        }
        executor.shutdownNow();
        super.onDestroy();
    }

    @Override public void onProStateChanged(boolean isPro) { runOnUiThread(this::rebuildUi); }
    @Override public void onBillingMessage(String msg) { runOnUiThread(() -> Toast.makeText(this, msg, Toast.LENGTH_LONG).show()); }

    private String t(String key) { return AppLang.t(this, key); }
    private String tf(String key, Object... args) { return AppLang.tf(this, key, args); }
    private int dp(int v) { return StudyTheme.dp(this, v); }

    private void applySystemBars() {
        Window w = getWindow();
        if (w == null) return;
        int col = StudyTheme.bg(lightTheme);
        w.setStatusBarColor(col);
        w.setNavigationBarColor(col);
        if (Build.VERSION.SDK_INT >= 23) {
            int flags = w.getDecorView().getSystemUiVisibility();
            if (lightTheme) flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            else flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            w.getDecorView().setSystemUiVisibility(flags);
        }
    }

    private void rebuildUi() {
        applySystemBars();
        pomoDialView = null;
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(StudyTheme.bg(lightTheme));
        root.setFitsSystemWindows(true);
        root.addView(new StudyCanvasViews.AuroraBackdropView(this, lightTheme),
                new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setPadding(dp(16), dp(10), dp(16), dp(8));

        shell.addView(buildTopHeader());
        shell.addView(spaceV(10));

        if (scanning) {
            LinearLayout banner = new LinearLayout(this);
            banner.setOrientation(LinearLayout.HORIZONTAL);
            banner.setGravity(Gravity.CENTER_VERTICAL);
            banner.setBackground(StudyTheme.amberBento(this, 14, lightTheme));
            banner.setPadding(dp(14), dp(10), dp(14), dp(10));
            banner.addView(StudyTheme.vectorIcon(this, R.drawable.ic_book, 18, StudyTheme.amberTxt(lightTheme)));
            banner.addView(spaceH(8));
            TextView st = new TextView(this);
            st.setText(t("Reading lecture notes..."));
            st.setTextSize(13f);
            st.setTypeface(Typeface.DEFAULT_BOLD);
            st.setTextColor(StudyTheme.amberTxt(lightTheme));
            banner.addView(st);
            shell.addView(banner);
            shell.addView(spaceV(10));
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(0, 0, 0, dp(96));

        if (currentPage == PAGE_LIBRARY) buildLibraryPage(body);
        else buildStudyPage(body);

        scroll.addView(body);
        shell.addView(scroll, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(shell, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        View dock = buildFloatingDock();
        FrameLayout.LayoutParams dlp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dlp.gravity = Gravity.BOTTOM;
        dlp.setMargins(dp(16), 0, dp(16), dp(12));
        root.addView(dock, dlp);

        setContentView(root);
    }

    private View buildTopHeader() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        FrameLayout logo = new FrameLayout(this);
        logo.setBackground(StudyTheme.cobaltHero(this, 12));
        logo.addView(StudyTheme.vectorIcon(this, R.drawable.ic_book, 20, Color.WHITE),
                new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        row.addView(logo, new LinearLayout.LayoutParams(dp(40), dp(40)));
        row.addView(spaceH(10));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView appTitle = new TextView(this);
        appTitle.setText("QStudy");
        appTitle.setTextSize(20f);
        appTitle.setTypeface(Typeface.SERIF, Typeface.BOLD);
        appTitle.setTextColor(StudyTheme.textPrimary(lightTheme));
        titles.addView(appTitle);

        boolean isPro = ProEntitlementManager.isPro(this);
        TextView quotaTv = new TextView(this);
        quotaTv.setText(isPro ? t("Pro Active") : tf("Free %d/5 today", DailyQuotaManager.getRemaining(this, false)));
        quotaTv.setTextSize(11.5f);
        quotaTv.setTextColor(isPro ? StudyTheme.sage(lightTheme) : StudyTheme.textMuted(lightTheme));
        titles.addView(quotaTv);
        row.addView(titles);

        FrameLayout menuBtn = new FrameLayout(this);
        menuBtn.setBackground(StudyTheme.surface(this, 12, lightTheme, true));
        menuBtn.addView(StudyTheme.vectorIcon(this, R.drawable.ic_menu, 20, StudyTheme.textPrimary(lightTheme)),
                new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        menuBtn.setClickable(true);
        menuBtn.setOnClickListener(v -> showMenuSheet());
        row.addView(menuBtn, new LinearLayout.LayoutParams(dp(44), dp(44)));
        return row;
    }

    private View buildFloatingDock() {
        FrameLayout container = new FrameLayout(this);
        container.setClipChildren(false);
        container.setClipToPadding(false);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackground(StudyTheme.floatingDockBg(this, lightTheme));
        bar.setPadding(dp(8), dp(6), dp(8), dp(6));
        bar.setElevation(dp(8));

        bar.addView(dockTab(R.drawable.ic_book, t("Library"), currentPage == PAGE_LIBRARY, () -> {
            if (currentPage != PAGE_LIBRARY) { currentPage = PAGE_LIBRARY; rebuildUi(); }
        }));
        bar.addView(spaceH(132));
        bar.addView(dockTab(R.drawable.ic_cards, t("Study"), currentPage == PAGE_STUDY, () -> {
            if (currentPage != PAGE_STUDY) { currentPage = PAGE_STUDY; rebuildUi(); }
        }));

        FrameLayout.LayoutParams barLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(62));
        barLp.gravity = Gravity.BOTTOM;
        barLp.topMargin = dp(10);
        container.addView(bar, barLp);

        LinearLayout fab = new LinearLayout(this);
        fab.setOrientation(LinearLayout.HORIZONTAL);
        fab.setGravity(Gravity.CENTER);
        fab.setBackground(StudyTheme.luminousPill(this, 24));
        fab.setPadding(dp(18), 0, dp(18), 0);
        fab.setElevation(dp(12));
        fab.setClickable(true);
        fab.addView(StudyTheme.vectorIcon(this, R.drawable.ic_plus, 18, Color.WHITE));
        fab.addView(spaceH(6));
        TextView ft = new TextView(this);
        ft.setText(t("Scan Note"));
        ft.setTextSize(13f);
        ft.setTypeface(Typeface.DEFAULT_BOLD);
        ft.setTextColor(Color.WHITE);
        fab.addView(ft);
        fab.setOnClickListener(v -> showScanChooserSheet());

        FrameLayout.LayoutParams fabLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(48));
        fabLp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        container.addView(fab, fabLp);
        return container;
    }

    private View dockTab(int iconRes, String label, boolean active, Runnable onTap) {
        LinearLayout tab = new LinearLayout(this);
        tab.setOrientation(LinearLayout.VERTICAL);
        tab.setGravity(Gravity.CENTER);
        tab.setClickable(true);
        tab.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f));
        int col = active ? StudyTheme.primary(lightTheme) : StudyTheme.textMuted(lightTheme);
        ImageView iv = StudyTheme.vectorIcon(this, iconRes, 20, col);
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(20), dp(20));
        ilp.gravity = Gravity.CENTER_HORIZONTAL;
        tab.addView(iv, ilp);

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(11f);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        tv.setGravity(Gravity.CENTER);
        tv.setTypeface(active ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        tv.setTextColor(col);
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tlp.gravity = Gravity.CENTER_HORIZONTAL;
        tlp.topMargin = dp(2);
        tab.addView(tv, tlp);
        tab.setOnClickListener(v -> onTap.run());
        return tab;
    }

    private void buildLibraryPage(LinearLayout parent) {
        List<StudyModels.StudyDeck> all = StudyStore.list(this);

        // 1. Editorial Greeting + Compact Amber Streak Pill (KAIZEN-018 EdTech Archetype)
        LinearLayout greetRow = new LinearLayout(this);
        greetRow.setOrientation(LinearLayout.HORIZONTAL);
        greetRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView greetTv = new TextView(this);
        greetTv.setText(t("Ready to study today?"));
        greetTv.setTextSize(17.5f);
        greetTv.setTypeface(Typeface.SERIF, Typeface.BOLD);
        greetTv.setTextColor(StudyTheme.textPrimary(lightTheme));
        greetTv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        greetRow.addView(greetTv);

        TextView streakPill = new TextView(this);
        streakPill.setText(tf("%dd streak", StudyStore.getStreakDays(this)));
        streakPill.setTextSize(11.5f);
        streakPill.setTypeface(Typeface.DEFAULT_BOLD);
        streakPill.setTextColor(StudyTheme.amberTxt(lightTheme));
        streakPill.setBackground(StudyTheme.amberBento(this, 14, lightTheme));
        streakPill.setPadding(dp(10), dp(5), dp(10), dp(5));
        greetRow.addView(streakPill);
        parent.addView(greetRow);
        parent.addView(spaceV(10));

        // 2. 7-Day Horizontal Study Calendar Strip
        parent.addView(buildWeekCalendarStrip());
        parent.addView(spaceV(12));

        // 3. Circular Mastery Ring Card (Canvas Progress Ring + Continue Study CTA)
        int mastered = StudyStore.totalMasteredCards(all);
        int total = StudyStore.totalCards(all);
        int due = StudyStore.totalUnmasteredCards(all);
        float ratio = total > 0 ? (float) mastered / (float) total : 0f;

        LinearLayout masteryCard = new LinearLayout(this);
        masteryCard.setOrientation(LinearLayout.HORIZONTAL);
        masteryCard.setGravity(Gravity.CENTER_VERTICAL);
        masteryCard.setBackground(StudyTheme.surface(this, 22, lightTheme, true));
        masteryCard.setElevation(dp(4));
        masteryCard.setPadding(dp(16), dp(14), dp(16), dp(14));

        StudyCanvasViews.MasteryRingView ring = new StudyCanvasViews.MasteryRingView(this);
        ring.setProgress(ratio, t("Mastery"), StudyTheme.primary(lightTheme),
                StudyTheme.mutedPillColor(lightTheme), StudyTheme.textPrimary(lightTheme));
        masteryCard.addView(ring, new LinearLayout.LayoutParams(dp(96), dp(96)));
        masteryCard.addView(spaceH(16));

        LinearLayout ringRight = new LinearLayout(this);
        ringRight.setOrientation(LinearLayout.VERTICAL);
        ringRight.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView mTitle = new TextView(this);
        mTitle.setText(tf("%d / %d mastered", mastered, total));
        mTitle.setTextSize(16f);
        mTitle.setTypeface(Typeface.DEFAULT_BOLD);
        mTitle.setTextColor(StudyTheme.textPrimary(lightTheme));
        ringRight.addView(mTitle);

        TextView mSub = new TextView(this);
        mSub.setText(tf("%d due to review", due));
        mSub.setTextSize(12.5f);
        mSub.setTextColor(StudyTheme.textMuted(lightTheme));
        ringRight.addView(mSub);
        ringRight.addView(spaceV(10));

        LinearLayout ringActs = new LinearLayout(this);
        ringActs.setOrientation(LinearLayout.HORIZONTAL);
        ringActs.addView(compactActionBtn(R.drawable.ic_cards, t("Continue Study"), true, v -> {
            currentPage = PAGE_STUDY;
            studyMode = STUDY_FLASHCARDS;
            flashIndex = 0;
            flashFlipped = false;
            rebuildUi();
        }), new LinearLayout.LayoutParams(0, dp(40), 1.25f));
        ringActs.addView(spaceH(8));
        ringActs.addView(compactActionBtn(R.drawable.ic_timer, t("Pomodoro"), false, v -> {
            currentPage = PAGE_STUDY;
            studyMode = STUDY_POMODORO;
            rebuildUi();
        }), new LinearLayout.LayoutParams(0, dp(40), 1.05f));
        ringRight.addView(ringActs);
        masteryCard.addView(ringRight);
        parent.addView(masteryCard);
        parent.addView(spaceV(14));

        // 4. Horizontal Gradient Course Cover Carousel (EdTech Mobile-Native)
        if (!all.isEmpty()) {
            LinearLayout cHdrRow = new LinearLayout(this);
            cHdrRow.setOrientation(LinearLayout.HORIZONTAL);
            cHdrRow.setGravity(Gravity.CENTER_VERTICAL);
            TextView cHdr = new TextView(this);
            cHdr.setText(t("Featured Decks"));
            cHdr.setTextSize(13.5f);
            cHdr.setTypeface(Typeface.DEFAULT_BOLD);
            cHdr.setTextColor(StudyTheme.textPrimary(lightTheme));
            cHdr.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            cHdrRow.addView(cHdr);
            TextView cHint = new TextView(this);
            cHint.setText(t("Tap any cover to open"));
            cHint.setTextSize(11.5f);
            cHint.setTextColor(StudyTheme.textMuted(lightTheme));
            cHdrRow.addView(cHint);
            parent.addView(cHdrRow);
            parent.addView(spaceV(8));

            HorizontalScrollView coverScroll = new HorizontalScrollView(this);
            coverScroll.setHorizontalScrollBarEnabled(false);
            LinearLayout coverRow = new LinearLayout(this);
            coverRow.setOrientation(LinearLayout.HORIZONTAL);
            for (int i = 0; i < Math.min(all.size(), 8); i++) {
                View coverCard = buildCourseCoverCard(all.get(i));
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(164), dp(188));
                if (i > 0) clp.leftMargin = dp(10);
                coverRow.addView(coverCard, clp);
            }
            coverScroll.addView(coverRow);
            parent.addView(coverScroll);
            parent.addView(spaceV(14));
        }

        // 5. Compact Search + Subject Filter Pills + Clean Notes List
        LinearLayout searchBar = new LinearLayout(this);
        searchBar.setOrientation(LinearLayout.HORIZONTAL);
        searchBar.setGravity(Gravity.CENTER_VERTICAL);
        searchBar.setBackground(StudyTheme.surface(this, 16, lightTheme, true));
        searchBar.setPadding(dp(12), dp(3), dp(12), dp(3));
        searchBar.addView(StudyTheme.vectorIcon(this, R.drawable.ic_search, 18, StudyTheme.textMuted(lightTheme)));
        searchBar.addView(spaceH(8));

        EditText searchEt = new EditText(this);
        searchEt.setHint(t("Search notes, subjects, or flashcards..."));
        searchEt.setText(searchQuery);
        searchEt.setTextSize(13.5f);
        searchEt.setTextColor(StudyTheme.textPrimary(lightTheme));
        searchEt.setHintTextColor(StudyTheme.textMuted(lightTheme));
        searchEt.setBackground(null);
        searchEt.setSingleLine(true);
        searchEt.setPadding(0, dp(8), 0, dp(8));
        searchEt.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                searchQuery = s != null ? s.toString() : "";
                populateDeckList();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
        searchBar.addView(searchEt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        parent.addView(searchBar);
        parent.addView(spaceV(10));

        HorizontalScrollView subScroll = new HorizontalScrollView(this);
        subScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout subRow = new LinearLayout(this);
        subRow.setOrientation(LinearLayout.HORIZONTAL);
        String[] allSubs = new String[SUBJECTS.length + 1];
        allSubs[0] = "ALL";
        System.arraycopy(SUBJECTS, 0, allSubs, 1, SUBJECTS.length);
        for (int i = 0; i < allSubs.length; i++) {
            final String sj = allSubs[i];
            String label = "ALL".equals(sj) ? t("All") : t(sj);
            boolean sel = sj.equals(selectedSubject);
            TextView pill = new TextView(this);
            pill.setText(label);
            pill.setTextSize(12f);
            pill.setTypeface(Typeface.DEFAULT_BOLD);
            pill.setGravity(Gravity.CENTER);
            pill.setPadding(dp(14), dp(8), dp(14), dp(8));
            int col = "ALL".equals(sj) ? StudyTheme.primary(lightTheme) : StudyTheme.subjectColor(sj);
            pill.setBackground(sel ? StudyTheme.solidPill(this, 18, col) : StudyTheme.surface(this, 18, lightTheme, true));
            pill.setTextColor(sel ? Color.WHITE : StudyTheme.textPrimary(lightTheme));
            pill.setOnClickListener(v -> {
                if (!sj.equals(selectedSubject)) {
                    selectedSubject = sj;
                    rebuildUi();
                }
            });
            LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36));
            if (i > 0) slp.leftMargin = dp(8);
            subRow.addView(pill, slp);
        }
        subScroll.addView(subRow);
        parent.addView(subScroll);
        parent.addView(spaceV(10));

        TextView listHdr = new TextView(this);
        listHdr.setText(t("All Notes"));
        listHdr.setTextSize(13.5f);
        listHdr.setTypeface(Typeface.DEFAULT_BOLD);
        listHdr.setTextColor(StudyTheme.textPrimary(lightTheme));
        parent.addView(listHdr);
        parent.addView(spaceV(8));

        deckListHost = new LinearLayout(this);
        deckListHost.setOrientation(LinearLayout.VERTICAL);
        parent.addView(deckListHost);
        populateDeckList();
    }

    private View buildWeekCalendarStrip() {
        Calendar cal = Calendar.getInstance();
        int dow = cal.get(Calendar.DAY_OF_WEEK); // Sun=1, Mon=2 .. Sat=7
        int activeIdx = (dow == Calendar.SUNDAY) ? 6 : (dow - Calendar.MONDAY);
        String[] labels = AppLang.isThai(this)
                ? new String[]{ "จ", "อ", "พ", "พฤ", "ศ", "ส", "อา" }
                : new String[]{ "M", "T", "W", "T", "F", "S", "S" };

        Calendar startOfWeek = (Calendar) cal.clone();
        startOfWeek.add(Calendar.DAY_OF_MONTH, -activeIdx);

        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setGravity(Gravity.CENTER_VERTICAL);
        strip.setBackground(StudyTheme.surface(this, 18, lightTheme, true));
        strip.setElevation(dp(3));
        strip.setPadding(dp(8), dp(8), dp(8), dp(8));

        for (int i = 0; i < 7; i++) {
            Calendar dCal = (Calendar) startOfWeek.clone();
            dCal.add(Calendar.DAY_OF_MONTH, i);
            int dayNum = dCal.get(Calendar.DAY_OF_MONTH);
            boolean isToday = (i == activeIdx);

            LinearLayout cell = new LinearLayout(this);
            cell.setOrientation(LinearLayout.VERTICAL);
            cell.setGravity(Gravity.CENTER);
            cell.setPadding(dp(2), dp(6), dp(2), dp(6));
            cell.setBackground(isToday ? StudyTheme.luminousPill(this, 12) : null);
            cell.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView wd = new TextView(this);
            wd.setText(labels[i]);
            wd.setTextSize(10.5f);
            wd.setGravity(Gravity.CENTER);
            wd.setTypeface(Typeface.DEFAULT_BOLD);
            wd.setTextColor(isToday ? Color.parseColor("#BFDBFE") : StudyTheme.textMuted(lightTheme));
            LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            wlp.gravity = Gravity.CENTER_HORIZONTAL;
            cell.addView(wd, wlp);

            TextView dn = new TextView(this);
            dn.setText(String.valueOf(dayNum));
            dn.setTextSize(13f);
            dn.setGravity(Gravity.CENTER);
            dn.setTypeface(Typeface.DEFAULT_BOLD);
            dn.setTextColor(isToday ? Color.WHITE : StudyTheme.textPrimary(lightTheme));
            LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            dlp.gravity = Gravity.CENTER_HORIZONTAL;
            cell.addView(dn, dlp);

            strip.addView(cell);
        }
        return strip;
    }

    private View buildCourseCoverCard(StudyModels.StudyDeck d) {
        int cStart = StudyTheme.subjectColor(d.subject);
        int cEnd = Color.rgb(
                Math.max(12, Color.red(cStart) - 28),
                Math.max(12, Color.green(cStart) - 28),
                Math.max(24, Color.blue(cStart) - 10));
        GradientDrawable grad = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{ cStart, cEnd });
        grad.setCornerRadius(dp(20));

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(grad);
        card.setPadding(dp(14), dp(14), dp(14), dp(14));
        card.setElevation(dp(4));
        card.setClickable(true);

        TextView pill = new TextView(this);
        pill.setText(t(d.subject));
        pill.setTextSize(10.5f);
        pill.setTypeface(Typeface.DEFAULT_BOLD);
        pill.setTextColor(Color.WHITE);
        GradientDrawable pillBg = new GradientDrawable();
        pillBg.setCornerRadius(dp(10));
        pillBg.setColor(Color.argb(58, 255, 255, 255));
        pill.setBackground(pillBg);
        pill.setPadding(dp(8), dp(3), dp(8), dp(3));
        card.addView(pill, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        card.addView(spaceV(10));

        TextView ttl = new TextView(this);
        ttl.setText(d.title);
        ttl.setTextSize(15.5f);
        ttl.setTypeface(Typeface.SERIF, Typeface.BOLD);
        ttl.setTextColor(Color.WHITE);
        ttl.setMaxLines(3);
        ttl.setEllipsize(TextUtils.TruncateAt.END);
        ttl.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        card.addView(ttl);

        TextView meta = new TextView(this);
        meta.setText(tf("%d cards · %d mastered", d.cards.size(), d.masteredCount()));
        meta.setTextSize(11f);
        meta.setTextColor(Color.parseColor("#E0E7FF"));
        card.addView(meta);
        card.addView(spaceV(6));

        FrameLayout barTrack = new FrameLayout(this);
        GradientDrawable trBg = new GradientDrawable();
        trBg.setCornerRadius(dp(4));
        trBg.setColor(Color.argb(64, 255, 255, 255));
        barTrack.setBackground(trBg);
        int fillW = d.cards.isEmpty() ? dp(12) : Math.max(dp(14), Math.round(dp(134) * ((float) d.masteredCount() / d.cards.size())));
        View barFill = new View(this);
        barFill.setBackground(StudyTheme.solidPill(this, 4, Color.WHITE));
        barTrack.addView(barFill, new FrameLayout.LayoutParams(fillW, dp(5)));
        card.addView(barTrack, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(5)));

        card.setOnClickListener(v -> showDeckDetailDialog(d));
        return card;
    }

    private View bentoMiniPill(String label, boolean highlight, View.OnClickListener click) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(11.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(11), dp(6), dp(11), dp(6));
        GradientDrawable gd = new GradientDrawable();
        gd.setCornerRadius(dp(10));
        gd.setColor(highlight ? Color.WHITE : Color.parseColor("#1D4ED8"));
        if (!highlight) gd.setStroke(dp(1), Color.parseColor("#93C5FD"));
        tv.setBackground(gd);
        tv.setTextColor(highlight ? StudyTheme.INK_NAVY : Color.WHITE);
        tv.setClickable(true);
        tv.setOnClickListener(click);
        return tv;
    }

    private void populateDeckList() {
        if (deckListHost == null) return;
        deckListHost.removeAllViews();

        List<StudyModels.StudyDeck> all = StudyStore.list(this);
        List<StudyModels.StudyDeck> visible = StudyStore.filter(all, selectedSubject, searchQuery);

        if (all.isEmpty()) {
            LinearLayout empty = new LinearLayout(this);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setGravity(Gravity.CENTER);
            empty.setBackground(StudyTheme.surface(this, 18, lightTheme, false));
            empty.setPadding(dp(20), dp(36), dp(20), dp(36));
            empty.addView(StudyTheme.vectorIcon(this, R.drawable.ic_book, 34, StudyTheme.primary(lightTheme)));
            empty.addView(spaceV(10));
            TextView tv = new TextView(this);
            tv.setText(t("No study decks yet — tap + Scan Note below"));
            tv.setTextSize(14f);
            tv.setGravity(Gravity.CENTER);
            tv.setTextColor(StudyTheme.textMuted(lightTheme));
            empty.addView(tv);
            deckListHost.addView(empty);
            return;
        }
        if (visible.isEmpty()) {
            TextView em = new TextView(this);
            em.setText(t("No notes match search"));
            em.setTextSize(13.5f);
            em.setGravity(Gravity.CENTER);
            em.setTextColor(StudyTheme.textMuted(lightTheme));
            em.setPadding(dp(16), dp(28), dp(16), dp(28));
            deckListHost.addView(em);
            return;
        }

        for (StudyModels.StudyDeck d : visible) {
            int sCol = StudyTheme.subjectColor(d.subject);

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setBackground(StudyTheme.surface(this, 18, lightTheme, true));
            card.setPadding(dp(12), dp(12), dp(12), dp(10));
            card.setClickable(true);

            LinearLayout top = new LinearLayout(this);
            top.setOrientation(LinearLayout.HORIZONTAL);
            top.setGravity(Gravity.CENTER_VERTICAL);

            View stripe = new View(this);
            stripe.setBackground(StudyTheme.stripeDrawable(this, sCol));
            stripe.setLayoutParams(new LinearLayout.LayoutParams(dp(4), dp(46)));
            top.addView(stripe);
            top.addView(spaceH(10));

            FrameLayout badge = new FrameLayout(this);
            badge.setBackground(StudyTheme.tintBadge(this, 14, lightTheme, sCol));
            badge.addView(StudyTheme.vectorIcon(this, R.drawable.ic_book, 20, sCol),
                    new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
            top.addView(badge, new LinearLayout.LayoutParams(dp(42), dp(42)));
            top.addView(spaceH(10));

            LinearLayout info = new LinearLayout(this);
            info.setOrientation(LinearLayout.VERTICAL);
            info.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

            TextView titleTv = new TextView(this);
            titleTv.setText(d.title);
            titleTv.setTextSize(15f);
            titleTv.setSingleLine(true);
            titleTv.setEllipsize(TextUtils.TruncateAt.END);
            titleTv.setTypeface(Typeface.DEFAULT_BOLD);
            titleTv.setTextColor(StudyTheme.textPrimary(lightTheme));
            info.addView(titleTv);

            TextView metaTv = new TextView(this);
            metaTv.setText(t(d.subject) + " · " + tf("%d cards · %d mastered", d.cards.size(), d.masteredCount()));
            metaTv.setTextSize(12f);
            metaTv.setSingleLine(true);
            metaTv.setEllipsize(TextUtils.TruncateAt.END);
            metaTv.setTextColor(StudyTheme.textMuted(lightTheme));
            info.addView(metaTv);
            top.addView(info);

            Bitmap thumb = decodeSampledBitmap(d.imagePath, dp(112), dp(72));
            if (thumb != null) {
                top.addView(spaceH(8));
                ImageView iv = new ImageView(this);
                iv.setImageBitmap(thumb);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setClipToOutline(true);
                GradientDrawable clip = new GradientDrawable();
                clip.setCornerRadius(dp(8));
                clip.setColor(Color.WHITE);
                iv.setBackground(clip);
                top.addView(iv, new LinearLayout.LayoutParams(dp(56), dp(38)));
            }
            card.addView(top);

            if (!d.summaryBullets.isEmpty()) {
                card.addView(spaceV(6));
                TextView snip = new TextView(this);
                snip.setText("• " + d.summaryBullets.get(0));
                snip.setTextSize(12.5f);
                snip.setMaxLines(2);
                snip.setEllipsize(TextUtils.TruncateAt.END);
                snip.setTextColor(StudyTheme.textMuted(lightTheme));
                card.addView(snip);
            }

            card.addView(spaceV(8));
            LinearLayout actRow = new LinearLayout(this);
            actRow.setOrientation(LinearLayout.HORIZONTAL);
            actRow.setGravity(Gravity.CENTER_VERTICAL);

            TextView subPill = new TextView(this);
            subPill.setText(t(d.subject));
            subPill.setTextSize(11f);
            subPill.setTypeface(Typeface.DEFAULT_BOLD);
            subPill.setTextColor(sCol);
            subPill.setBackground(StudyTheme.tintBadge(this, 8, lightTheme, sCol));
            subPill.setPadding(dp(8), dp(4), dp(8), dp(4));
            actRow.addView(subPill);

            View sp = new View(this);
            sp.setLayoutParams(new LinearLayout.LayoutParams(0, 1, 1f));
            actRow.addView(sp);

            actRow.addView(miniCardAction(R.drawable.ic_cards, t("Flashcards"), v -> {
                activeDeckId = d.id;
                flashIndex = 0;
                flashFlipped = false;
                currentPage = PAGE_STUDY;
                studyMode = STUDY_FLASHCARDS;
                rebuildUi();
            }));
            actRow.addView(spaceH(6));
            actRow.addView(miniCardAction(R.drawable.ic_quiz, t("Quiz"), v -> {
                activeDeckId = d.id;
                startQuizForDeck(d);
                currentPage = PAGE_STUDY;
                studyMode = STUDY_QUIZ;
                rebuildUi();
            }));

            card.addView(actRow);
            card.setOnClickListener(v -> showDeckDetailDialog(d));

            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            clp.bottomMargin = dp(10);
            deckListHost.addView(card, clp);
        }
    }

    private View miniCardAction(int iconRes, String label, View.OnClickListener click) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.HORIZONTAL);
        b.setGravity(Gravity.CENTER_VERTICAL);
        b.setBackground(StudyTheme.mutedPill(this, 10, lightTheme));
        b.setPadding(dp(10), dp(6), dp(10), dp(6));
        b.addView(StudyTheme.vectorIcon(this, iconRes, 14, StudyTheme.primary(lightTheme)));
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(11.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(StudyTheme.textPrimary(lightTheme));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(4);
        b.addView(tv, lp);
        b.setOnClickListener(click);
        return b;
    }

    private StudyModels.StudyDeck resolveActiveDeck(List<StudyModels.StudyDeck> all) {
        if (all.isEmpty()) return null;
        for (StudyModels.StudyDeck d : all) {
            if (activeDeckId.equals(d.id)) return d;
        }
        activeDeckId = all.get(0).id;
        return all.get(0);
    }

    private void buildStudyPage(LinearLayout parent) {
        // Mode switcher row
        LinearLayout seg = new LinearLayout(this);
        seg.setOrientation(LinearLayout.HORIZONTAL);
        seg.setBackground(StudyTheme.surface(this, 16, lightTheme, true));
        seg.setPadding(dp(4), dp(4), dp(4), dp(4));

        seg.addView(studySegBtn(t("Flashcards"), studyMode == STUDY_FLASHCARDS, () -> {
            studyMode = STUDY_FLASHCARDS;
            rebuildUi();
        }));
        seg.addView(studySegBtn(t("Quiz"), studyMode == STUDY_QUIZ, () -> {
            List<StudyModels.StudyDeck> all = StudyStore.list(this);
            StudyModels.StudyDeck d = resolveActiveDeck(all);
            if (d != null) startQuizForDeck(d);
            studyMode = STUDY_QUIZ;
            rebuildUi();
        }));
        seg.addView(studySegBtn(t("Pomodoro 25m"), studyMode == STUDY_POMODORO, () -> {
            studyMode = STUDY_POMODORO;
            rebuildUi();
        }));
        parent.addView(seg);
        parent.addView(spaceV(12));

        List<StudyModels.StudyDeck> all = StudyStore.list(this);
        StudyModels.StudyDeck active = resolveActiveDeck(all);

        if (studyMode == STUDY_POMODORO) {
            buildPomodoroPanel(parent);
            return;
        }
        if (active == null || active.cards.isEmpty()) {
            LinearLayout empty = new LinearLayout(this);
            empty.setOrientation(LinearLayout.VERTICAL);
            empty.setGravity(Gravity.CENTER);
            empty.setBackground(StudyTheme.surface(this, 20, lightTheme, false));
            empty.setPadding(dp(20), dp(40), dp(20), dp(40));
            empty.addView(StudyTheme.vectorIcon(this, R.drawable.ic_cards, 36, StudyTheme.primary(lightTheme)));
            empty.addView(spaceV(12));
            TextView tv = new TextView(this);
            tv.setText(t("No flashcards yet — scan or create a deck first"));
            tv.setTextSize(14f);
            tv.setGravity(Gravity.CENTER);
            tv.setTextColor(StudyTheme.textMuted(lightTheme));
            empty.addView(tv);
            parent.addView(empty);
            return;
        }

        // Deck selector strip
        HorizontalScrollView ds = new HorizontalScrollView(this);
        ds.setHorizontalScrollBarEnabled(false);
        LinearLayout dr = new LinearLayout(this);
        dr.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < all.size(); i++) {
            final StudyModels.StudyDeck d = all.get(i);
            boolean sel = d.id.equals(active.id);
            TextView pill = new TextView(this);
            pill.setText(d.title);
            pill.setTextSize(12f);
            pill.setTypeface(Typeface.DEFAULT_BOLD);
            pill.setSingleLine(true);
            pill.setPadding(dp(12), dp(7), dp(12), dp(7));
            pill.setBackground(sel ? StudyTheme.solidPill(this, 16, StudyTheme.primary(lightTheme))
                    : StudyTheme.surface(this, 16, lightTheme, true));
            pill.setTextColor(sel ? Color.WHITE : StudyTheme.textPrimary(lightTheme));
            pill.setOnClickListener(v -> {
                activeDeckId = d.id;
                flashIndex = 0;
                flashFlipped = false;
                if (studyMode == STUDY_QUIZ) startQuizForDeck(d);
                rebuildUi();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34));
            if (i > 0) lp.leftMargin = dp(8);
            dr.addView(pill, lp);
        }
        ds.addView(dr);
        parent.addView(ds);
        parent.addView(spaceV(12));

        if (studyMode == STUDY_FLASHCARDS) buildFlashcardsPanel(parent, active);
        else buildQuizPanel(parent, active);
    }

    private View studySegBtn(String label, boolean active, Runnable click) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(12.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(8), dp(9), dp(8), dp(9));
        tv.setBackground(active ? StudyTheme.solidPill(this, 12, StudyTheme.primary(lightTheme)) : null);
        tv.setTextColor(active ? Color.WHITE : StudyTheme.textMuted(lightTheme));
        tv.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        tv.setOnClickListener(v -> click.run());
        return tv;
    }

    private void buildFlashcardsPanel(LinearLayout parent, StudyModels.StudyDeck deck) {
        List<StudyModels.Flashcard> reviewList = new ArrayList<>();
        for (StudyModels.Flashcard c : deck.cards) {
            if (!c.mastered) reviewList.add(c);
        }
        if (reviewList.isEmpty()) {
            LinearLayout done = new LinearLayout(this);
            done.setOrientation(LinearLayout.VERTICAL);
            done.setGravity(Gravity.CENTER);
            done.setBackground(StudyTheme.surface(this, 22, lightTheme, true));
            done.setPadding(dp(20), dp(36), dp(20), dp(36));
            done.addView(StudyTheme.vectorIcon(this, R.drawable.ic_check, 40, StudyTheme.sage(lightTheme)));
            done.addView(spaceV(12));
            TextView tv = new TextView(this);
            tv.setText(tf("All %d cards mastered in this deck!", deck.cards.size()));
            tv.setTextSize(16f);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setGravity(Gravity.CENTER);
            tv.setTextColor(StudyTheme.textPrimary(lightTheme));
            done.addView(tv);
            done.addView(spaceV(14));
            done.addView(actionButton(R.drawable.ic_undo, t("Review Again"), true, v -> {
                for (StudyModels.Flashcard c : deck.cards) c.mastered = false;
                StudyStore.upsert(this, deck);
                flashIndex = 0;
                flashFlipped = false;
                rebuildUi();
            }));
            parent.addView(done);
            return;
        }

        if (flashIndex >= reviewList.size()) flashIndex = 0;
        StudyModels.Flashcard card = reviewList.get(flashIndex);

        LinearLayout flipCard = new LinearLayout(this);
        flipCard.setOrientation(LinearLayout.VERTICAL);
        flipCard.setGravity(Gravity.CENTER);
        flipCard.setBackground(flashFlipped ? StudyTheme.cobaltHero(this, 24) : StudyTheme.surface(this, 24, lightTheme, true));
        flipCard.setPadding(dp(22), dp(34), dp(22), dp(34));
        flipCard.setMinimumHeight(dp(260));
        flipCard.setClickable(true);
        flipCard.setOnClickListener(v -> { flashFlipped = !flashFlipped; rebuildUi(); });

        TextView sideLbl = new TextView(this);
        sideLbl.setText(flashFlipped ? t("ANSWER — TAP TO FLIP") : t("QUESTION — TAP TO FLIP"));
        sideLbl.setTextSize(11f);
        sideLbl.setLetterSpacing(0.08f);
        sideLbl.setTypeface(Typeface.DEFAULT_BOLD);
        sideLbl.setTextColor(flashFlipped ? Color.parseColor("#BFDBFE") : StudyTheme.primary(lightTheme));
        flipCard.addView(sideLbl);
        flipCard.addView(spaceV(16));

        TextView bodyTv = new TextView(this);
        bodyTv.setText(flashFlipped ? card.back : card.front);
        bodyTv.setTextSize(19f);
        bodyTv.setTypeface(Typeface.SERIF, Typeface.BOLD);
        bodyTv.setGravity(Gravity.CENTER);
        bodyTv.setTextColor(flashFlipped ? Color.WHITE : StudyTheme.textPrimary(lightTheme));
        flipCard.addView(bodyTv);
        flipCard.addView(spaceV(18));

        TextView progTv = new TextView(this);
        progTv.setText((flashIndex + 1) + " / " + reviewList.size());
        progTv.setTextSize(12f);
        progTv.setTextColor(flashFlipped ? Color.parseColor("#DBEAFE") : StudyTheme.textMuted(lightTheme));
        flipCard.addView(progTv);

        parent.addView(wrapDeckStack(flipCard));
        parent.addView(spaceV(14));

        LinearLayout rateRow = new LinearLayout(this);
        rateRow.setOrientation(LinearLayout.HORIZONTAL);
        rateRow.addView(compactActionBtn(R.drawable.ic_undo, t("Still Learning"), false, v -> {
            card.mastered = false;
            card.reviewCount++;
            StudyStore.upsert(this, deck);
            StudyStore.recordStudyActivity(this);
            flashIndex = (flashIndex + 1) % reviewList.size();
            flashFlipped = false;
            rebuildUi();
        }), new LinearLayout.LayoutParams(0, dp(48), 1f));
        rateRow.addView(spaceH(10));
        rateRow.addView(compactActionBtn(R.drawable.ic_check, t("Got It!"), true, v -> {
            card.mastered = true;
            card.reviewCount++;
            StudyStore.upsert(this, deck);
            StudyStore.recordStudyActivity(this);
            flashFlipped = false;
            rebuildUi();
        }), new LinearLayout.LayoutParams(0, dp(48), 1f));
        parent.addView(rateRow);
    }

    private View wrapDeckStack(View frontCard) {
        FrameLayout stack = new FrameLayout(this);
        View backCard = new View(this);
        backCard.setBackground(StudyTheme.surface(this, 24, lightTheme, true));
        backCard.setRotation(1.6f);
        FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(256));
        blp.setMargins(dp(10), dp(12), dp(10), 0);
        stack.addView(backCard, blp);

        FrameLayout.LayoutParams flp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        flp.bottomMargin = dp(8);
        stack.addView(frontCard, flp);
        return stack;
    }

    private void startQuizForDeck(StudyModels.StudyDeck deck) {
        quizPool.clear();
        if (deck != null) quizPool.addAll(deck.cards);
        Collections.shuffle(quizPool, new Random());
        quizIndex = 0;
        quizScore = 0;
        quizAnswered = false;
        quizPickedOpt = -1;
        buildQuizOptions();
    }

    private void buildQuizOptions() {
        quizOptions.clear();
        if (quizIndex >= quizPool.size()) return;
        StudyModels.Flashcard target = quizPool.get(quizIndex);
        quizOptions.add(target.back);

        List<String> distractors = new ArrayList<>();
        for (StudyModels.StudyDeck d : StudyStore.list(this)) {
            for (StudyModels.Flashcard c : d.cards) {
                if (!c.back.equals(target.back) && !distractors.contains(c.back)) distractors.add(c.back);
            }
        }
        Collections.shuffle(distractors);
        for (int i = 0; i < distractors.size() && quizOptions.size() < 4; i++) {
            quizOptions.add(distractors.get(i));
        }
        Collections.shuffle(quizOptions);
    }

    private void buildQuizPanel(LinearLayout parent, StudyModels.StudyDeck deck) {
        if (quizPool.isEmpty()) startQuizForDeck(deck);
        if (StudyStore.totalCards(StudyStore.list(this)) < 2 || quizPool.isEmpty()) {
            TextView msg = new TextView(this);
            msg.setText(t("Need at least 2 flashcards in a deck to start a quiz"));
            msg.setTextSize(14f);
            msg.setGravity(Gravity.CENTER);
            msg.setTextColor(StudyTheme.textMuted(lightTheme));
            msg.setPadding(dp(20), dp(40), dp(20), dp(40));
            parent.addView(msg);
            return;
        }
        if (quizIndex >= quizPool.size()) {
            LinearLayout res = new LinearLayout(this);
            res.setOrientation(LinearLayout.VERTICAL);
            res.setGravity(Gravity.CENTER);
            res.setBackground(StudyTheme.surface(this, 22, lightTheme, true));
            res.setPadding(dp(20), dp(36), dp(20), dp(36));
            res.addView(StudyTheme.vectorIcon(this, R.drawable.ic_quiz, 40, StudyTheme.sage(lightTheme)));
            res.addView(spaceV(12));
            TextView tv = new TextView(this);
            tv.setText(tf("Quiz Complete: %d / %d", quizScore, quizPool.size()));
            tv.setTextSize(18f);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setTextColor(StudyTheme.textPrimary(lightTheme));
            res.addView(tv);
            res.addView(spaceV(14));
            res.addView(actionButton(R.drawable.ic_undo, t("Retry Quiz"), true, v -> {
                startQuizForDeck(deck);
                rebuildUi();
            }));
            parent.addView(res);
            return;
        }

        StudyModels.Flashcard q = quizPool.get(quizIndex);
        LinearLayout qBox = new LinearLayout(this);
        qBox.setOrientation(LinearLayout.VERTICAL);
        qBox.setBackground(StudyTheme.surface(this, 20, lightTheme, true));
        qBox.setPadding(dp(18), dp(20), dp(18), dp(20));

        TextView qMeta = new TextView(this);
        qMeta.setText(tf("Question %d of %d", quizIndex + 1, quizPool.size()));
        qMeta.setTextSize(11.5f);
        qMeta.setTypeface(Typeface.DEFAULT_BOLD);
        qMeta.setTextColor(StudyTheme.primary(lightTheme));
        qBox.addView(qMeta);
        qBox.addView(spaceV(8));

        TextView qTxt = new TextView(this);
        qTxt.setText(q.front);
        qTxt.setTextSize(17.5f);
        qTxt.setTypeface(Typeface.SERIF, Typeface.BOLD);
        qTxt.setTextColor(StudyTheme.textPrimary(lightTheme));
        qBox.addView(qTxt);
        parent.addView(qBox);
        parent.addView(spaceV(12));

        for (int i = 0; i < quizOptions.size(); i++) {
            final int optIdx = i;
            String opt = quizOptions.get(i);
            boolean isCorrect = opt.equals(q.back);

            LinearLayout optRow = new LinearLayout(this);
            optRow.setOrientation(LinearLayout.HORIZONTAL);
            optRow.setGravity(Gravity.CENTER_VERTICAL);
            Drawable bg = StudyTheme.surface(this, 14, lightTheme, true);
            int txtCol = StudyTheme.textPrimary(lightTheme);
            if (quizAnswered) {
                if (isCorrect) {
                    bg = StudyTheme.solidPill(this, 14, Color.parseColor("#0F766E"));
                    txtCol = Color.WHITE;
                } else if (optIdx == quizPickedOpt) {
                    bg = StudyTheme.solidPill(this, 14, Color.parseColor("#B91C1C"));
                    txtCol = Color.WHITE;
                }
            }
            optRow.setBackground(bg);
            optRow.setPadding(dp(14), dp(14), dp(14), dp(14));
            TextView ot = new TextView(this);
            ot.setText(opt);
            ot.setTextSize(14f);
            ot.setTypeface(Typeface.DEFAULT_BOLD);
            ot.setTextColor(txtCol);
            optRow.addView(ot);

            if (!quizAnswered) {
                optRow.setClickable(true);
                optRow.setOnClickListener(v -> {
                    quizAnswered = true;
                    quizPickedOpt = optIdx;
                    if (isCorrect) quizScore++;
                    StudyStore.recordStudyActivity(this);
                    rebuildUi();
                    pomoHandler.postDelayed(() -> {
                        quizIndex++;
                        quizAnswered = false;
                        quizPickedOpt = -1;
                        buildQuizOptions();
                        if (currentPage == PAGE_STUDY && studyMode == STUDY_QUIZ) rebuildUi();
                    }, 950L);
                });
            }
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = dp(8);
            parent.addView(optRow, lp);
        }
    }

    private void buildPomodoroPanel(LinearLayout parent) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setBackground(StudyTheme.surface(this, 24, lightTheme, true));
        card.setPadding(dp(22), dp(28), dp(22), dp(24));

        TextView modeLbl = new TextView(this);
        modeLbl.setText(pomoBreakMode ? t("SHORT BREAK") : t("FOCUS SESSION"));
        modeLbl.setTextSize(12f);
        modeLbl.setLetterSpacing(0.10f);
        modeLbl.setTypeface(Typeface.DEFAULT_BOLD);
        modeLbl.setTextColor(pomoBreakMode ? StudyTheme.sage(lightTheme) : StudyTheme.primary(lightTheme));
        card.addView(modeLbl);
        card.addView(spaceV(12));

        StudyCanvasViews.PomodoroDialView dial = new StudyCanvasViews.PomodoroDialView(this);
        int totalSec = (pomoBreakMode ? 5 : 25) * 60;
        int accCol = pomoBreakMode ? StudyTheme.sage(lightTheme) : StudyTheme.primary(lightTheme);
        dial.setState(pomoSecondsLeft, totalSec, pomoBreakMode ? t("BREAK") : t("FOCUS"),
                accCol, StudyTheme.mutedPillColor(lightTheme), StudyTheme.textPrimary(lightTheme));
        pomoDialView = dial;
        card.addView(dial, new LinearLayout.LayoutParams(dp(216), dp(216)));
        card.addView(spaceV(16));

        LinearLayout presetRow = new LinearLayout(this);
        presetRow.setOrientation(LinearLayout.HORIZONTAL);
        presetRow.addView(compactActionBtn(R.drawable.ic_timer, t("Focus 25:00"), !pomoBreakMode, v -> {
            pomoRunning = false;
            pomoHandler.removeCallbacks(pomoTick);
            pomoBreakMode = false;
            pomoSecondsLeft = 25 * 60;
            rebuildUi();
        }), new LinearLayout.LayoutParams(0, dp(42), 1f));
        presetRow.addView(spaceH(8));
        presetRow.addView(compactActionBtn(R.drawable.ic_timer, t("Break 05:00"), pomoBreakMode, v -> {
            pomoRunning = false;
            pomoHandler.removeCallbacks(pomoTick);
            pomoBreakMode = true;
            pomoSecondsLeft = 5 * 60;
            rebuildUi();
        }), new LinearLayout.LayoutParams(0, dp(42), 1f));
        card.addView(presetRow);
        card.addView(spaceV(12));

        LinearLayout ctrl = new LinearLayout(this);
        ctrl.setOrientation(LinearLayout.HORIZONTAL);
        ctrl.addView(compactActionBtn(R.drawable.ic_timer, pomoRunning ? t("Pause") : t("Start"), true, v -> {
            pomoRunning = !pomoRunning;
            pomoHandler.removeCallbacks(pomoTick);
            if (pomoRunning) pomoHandler.postDelayed(pomoTick, 1000L);
            rebuildUi();
        }), new LinearLayout.LayoutParams(0, dp(48), 1.4f));
        ctrl.addView(spaceH(8));
        ctrl.addView(compactActionBtn(R.drawable.ic_undo, t("Reset"), false, v -> {
            pomoRunning = false;
            pomoHandler.removeCallbacks(pomoTick);
            pomoSecondsLeft = (pomoBreakMode ? 5 : 25) * 60;
            rebuildUi();
        }), new LinearLayout.LayoutParams(0, dp(48), 1f));
        card.addView(ctrl);
        parent.addView(card);
    }

    private String formatClock(int totalSec) {
        int m = totalSec / 60;
        int s = totalSec % 60;
        return String.format(Locale.US, "%02d:%02d", m, s);
    }

    private void styleModalWindow(Dialog dlg, int maxWidthDp) {
        Window w = dlg.getWindow();
        if (w == null) return;
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        w.setDimAmount(0.76f);
        if (Build.VERSION.SDK_INT >= 31) {
            w.setBackgroundBlurRadius(dp(22));
        }
        int wPx = Math.min(dp(maxWidthDp), getResources().getDisplayMetrics().widthPixels - dp(24));
        w.setLayout(wPx, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private void showScanChooserSheet() {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(StudyTheme.modalSurface(this, 22, lightTheme));
        sheet.setElevation(dp(16));
        sheet.setPadding(dp(18), dp(18), dp(18), dp(18));

        TextView title = new TextView(this);
        title.setText(t("Scan Study Note"));
        title.setTextSize(17f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(StudyTheme.textPrimary(lightTheme));
        sheet.addView(title);
        sheet.addView(spaceV(12));

        sheet.addView(actionButton(R.drawable.ic_camera, t("Take Note Photo"), true, v -> { dlg.dismiss(); openCameraCapture(); }));
        sheet.addView(spaceV(8));
        sheet.addView(actionButton(R.drawable.ic_photo, t("Select Note Photo"), false, v -> { dlg.dismiss(); openGalleryPicker(); }));
        sheet.addView(spaceV(8));
        sheet.addView(actionButton(R.drawable.ic_plus, t("Create Blank Deck"), false, v -> {
            dlg.dismiss();
            showEditDeckDialog(StudyNoteAnalyzer.analyze("", "", ""), false);
        }));

        dlg.setContentView(sheet);
        styleModalWindow(dlg, 380);
        dlg.show();
    }

    private void showDeckDetailDialog(StudyModels.StudyDeck d) {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);

        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackground(StudyTheme.modalSurface(this, 22, lightTheme));
        outer.setElevation(dp(16));
        outer.setPadding(dp(16), dp(16), dp(16), dp(16));

        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        int sCol = StudyTheme.subjectColor(d.subject);
        TextView subBadge = new TextView(this);
        subBadge.setText(t(d.subject));
        subBadge.setTextSize(11.5f);
        subBadge.setTypeface(Typeface.DEFAULT_BOLD);
        subBadge.setTextColor(sCol);
        subBadge.setBackground(StudyTheme.tintBadge(this, 8, lightTheme, sCol));
        subBadge.setPadding(dp(10), dp(4), dp(10), dp(4));
        box.addView(subBadge, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(spaceV(6));

        TextView titleTv = new TextView(this);
        titleTv.setText(d.title);
        titleTv.setTextSize(18.5f);
        titleTv.setTypeface(Typeface.SERIF, Typeface.BOLD);
        titleTv.setTextColor(StudyTheme.textPrimary(lightTheme));
        box.addView(titleTv);
        box.addView(spaceV(10));

        // Export Strip (Share PNG | Markdown .md | Anki .csv)
        LinearLayout expRow = new LinearLayout(this);
        expRow.setOrientation(LinearLayout.HORIZONTAL);
        expRow.addView(compactActionBtn(R.drawable.ic_photo, t("Share Summary PNG"), true, v -> shareDeckSummaryPng(d)),
                new LinearLayout.LayoutParams(0, dp(42), 1.35f));
        expRow.addView(spaceH(6));
        expRow.addView(compactActionBtn(R.drawable.ic_share, t("Markdown (.md)"), false, v -> shareDeckTextFile(d, false)),
                new LinearLayout.LayoutParams(0, dp(42), 1f));
        expRow.addView(spaceH(6));
        expRow.addView(compactActionBtn(R.drawable.ic_share, t("Anki (.csv)"), false, v -> shareDeckTextFile(d, true)),
                new LinearLayout.LayoutParams(0, dp(42), 0.9f));
        box.addView(expRow);
        box.addView(spaceV(12));

        TextView sumHdr = new TextView(this);
        sumHdr.setText(t("Key Summary"));
        sumHdr.setTextSize(13f);
        sumHdr.setTypeface(Typeface.DEFAULT_BOLD);
        sumHdr.setTextColor(StudyTheme.primary(lightTheme));
        box.addView(sumHdr);
        box.addView(spaceV(6));

        LinearLayout sumCard = new LinearLayout(this);
        sumCard.setOrientation(LinearLayout.VERTICAL);
        sumCard.setBackground(StudyTheme.mutedPill(this, 14, lightTheme));
        sumCard.setPadding(dp(12), dp(10), dp(12), dp(10));
        for (String b : d.summaryBullets) {
            TextView bt = new TextView(this);
            bt.setText("• " + b);
            bt.setTextSize(13f);
            bt.setTextColor(StudyTheme.textPrimary(lightTheme));
            bt.setPadding(0, dp(3), 0, dp(3));
            sumCard.addView(bt);
        }
        box.addView(sumCard);
        box.addView(spaceV(12));

        LinearLayout fcHdrRow = new LinearLayout(this);
        fcHdrRow.setOrientation(LinearLayout.HORIZONTAL);
        fcHdrRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView fcHdr = new TextView(this);
        fcHdr.setText(tf("Flashcards (%d)", d.cards.size()));
        fcHdr.setTextSize(13f);
        fcHdr.setTypeface(Typeface.DEFAULT_BOLD);
        fcHdr.setTextColor(StudyTheme.primary(lightTheme));
        fcHdr.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        fcHdrRow.addView(fcHdr);

        TextView addFcBtn = new TextView(this);
        addFcBtn.setText(t("+ Add Card"));
        addFcBtn.setTextSize(12f);
        addFcBtn.setTypeface(Typeface.DEFAULT_BOLD);
        addFcBtn.setTextColor(StudyTheme.primary(lightTheme));
        addFcBtn.setPadding(dp(8), dp(4), dp(8), dp(4));
        addFcBtn.setOnClickListener(v -> { dlg.dismiss(); showAddFlashcardDialog(d); });
        fcHdrRow.addView(addFcBtn);
        box.addView(fcHdrRow);
        box.addView(spaceV(6));

        for (StudyModels.Flashcard c : d.cards) {
            LinearLayout fRow = new LinearLayout(this);
            fRow.setOrientation(LinearLayout.VERTICAL);
            fRow.setBackground(StudyTheme.modalInput(this, 12, lightTheme));
            fRow.setPadding(dp(10), dp(8), dp(10), dp(8));
            TextView qT = new TextView(this);
            qT.setText(c.front);
            qT.setTextSize(13f);
            qT.setTypeface(Typeface.DEFAULT_BOLD);
            qT.setTextColor(StudyTheme.textPrimary(lightTheme));
            fRow.addView(qT);
            TextView aT = new TextView(this);
            aT.setText(c.back);
            aT.setTextSize(12.5f);
            aT.setTextColor(StudyTheme.textMuted(lightTheme));
            fRow.addView(aT);
            LinearLayout.LayoutParams flp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            flp.bottomMargin = dp(6);
            box.addView(fRow, flp);
        }

        Bitmap previewBmp = decodeSampledBitmap(d.imagePath, 900, 900);
        if (previewBmp != null) {
            box.addView(spaceV(8));
            TextView imgLbl = new TextView(this);
            imgLbl.setText(t("Attached Note Photo") + " (" + t("Tap photo to zoom") + ")");
            imgLbl.setTextSize(12f);
            imgLbl.setTypeface(Typeface.DEFAULT_BOLD);
            imgLbl.setTextColor(StudyTheme.textMuted(lightTheme));
            box.addView(imgLbl);
            box.addView(spaceV(6));
            ImageView pv = new ImageView(this);
            pv.setImageBitmap(previewBmp);
            pv.setAdjustViewBounds(true);
            pv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            pv.setMaxHeight(dp(200));
            pv.setOnClickListener(v -> showFullPhotoDialog(d.imagePath));
            box.addView(pv);
        }

        sv.addView(box);
        outer.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        outer.addView(spaceV(10));

        LinearLayout bot = new LinearLayout(this);
        bot.setOrientation(LinearLayout.HORIZONTAL);
        bot.addView(actionButton(R.drawable.ic_text, t("Edit"), true, v -> {
            dlg.dismiss();
            showEditDeckDialog(d, true);
        }), new LinearLayout.LayoutParams(0, dp(44), 1f));
        bot.addView(spaceH(8));
        bot.addView(actionButton(R.drawable.ic_close, t("Delete"), false, v -> {
            StudyStore.deleteById(this, d.id);
            dlg.dismiss();
            rebuildUi();
        }), new LinearLayout.LayoutParams(0, dp(44), 0.9f));
        bot.addView(spaceH(8));
        bot.addView(actionButton(R.drawable.ic_close, t("Close"), false, v -> dlg.dismiss()),
                new LinearLayout.LayoutParams(0, dp(44), 0.8f));
        outer.addView(bot);

        dlg.setContentView(outer);
        styleModalWindow(dlg, 395);
        int maxH = Math.round(getResources().getDisplayMetrics().heightPixels * 0.88f);
        sv.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.min(maxH - dp(105), dp(510))));
        dlg.show();
    }

    private void showEditDeckDialog(StudyModels.StudyDeck deck, boolean isExisting) {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout outer = new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackground(StudyTheme.modalSurface(this, 22, lightTheme));
        outer.setElevation(dp(16));
        outer.setPadding(dp(16), dp(16), dp(16), dp(16));

        TextView title = new TextView(this);
        title.setText(t("Review & Save Study Deck"));
        title.setTextSize(17f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(StudyTheme.textPrimary(lightTheme));
        outer.addView(title);
        outer.addView(spaceV(10));

        ScrollView sv = new ScrollView(this);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        EditText titleEt = inputField(t("Deck Title"), deck.title);
        box.addView(titleEt);
        box.addView(spaceV(8));

        TextView subLbl = new TextView(this);
        subLbl.setText(t("Subject"));
        subLbl.setTextSize(12f);
        subLbl.setTypeface(Typeface.DEFAULT_BOLD);
        subLbl.setTextColor(StudyTheme.textMuted(lightTheme));
        box.addView(subLbl);
        box.addView(spaceV(6));

        final String[] chosenSub = { deck.subject != null && !deck.subject.isEmpty() ? deck.subject : "General" };
        HorizontalScrollView shs = new HorizontalScrollView(this);
        shs.setHorizontalScrollBarEnabled(false);
        LinearLayout sRow = new LinearLayout(this);
        sRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView[] sViews = new TextView[SUBJECTS.length];
        Runnable paintSubs = () -> {
            for (int i = 0; i < SUBJECTS.length; i++) {
                boolean sel = SUBJECTS[i].equals(chosenSub[0]);
                int col = StudyTheme.subjectColor(SUBJECTS[i]);
                sViews[i].setBackground(sel ? StudyTheme.solidPill(this, 14, col) : StudyTheme.mutedPill(this, 14, lightTheme));
                sViews[i].setTextColor(sel ? Color.WHITE : StudyTheme.textPrimary(lightTheme));
            }
        };
        for (int i = 0; i < SUBJECTS.length; i++) {
            final int idx = i;
            TextView tv = new TextView(this);
            tv.setText(t(SUBJECTS[i]));
            tv.setTextSize(12f);
            tv.setTypeface(Typeface.DEFAULT_BOLD);
            tv.setPadding(dp(12), dp(6), dp(12), dp(6));
            tv.setOnClickListener(v -> { chosenSub[0] = SUBJECTS[idx]; paintSubs.run(); });
            sViews[i] = tv;
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) lp.leftMargin = dp(6);
            sRow.addView(tv, lp);
        }
        paintSubs.run();
        shs.addView(sRow);
        box.addView(shs);
        box.addView(spaceV(10));

        EditText bulletsEt = inputField(t("Key Summary Bullets (1 per line)"), TextUtils.join("\n", deck.summaryBullets));
        bulletsEt.setSingleLine(false);
        bulletsEt.setMinLines(4);
        bulletsEt.setGravity(Gravity.TOP | Gravity.START);
        box.addView(bulletsEt);

        sv.addView(box);
        outer.addView(sv, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        outer.addView(spaceV(10));

        outer.addView(actionButton(R.drawable.ic_save, isExisting ? t("Save Deck") : t("Save Deck"), true, v -> {
            String ttl = titleEt.getText().toString().trim();
            deck.title = ttl.isEmpty() ? "Study Note" : ttl;
            deck.subject = chosenSub[0];
            deck.summaryBullets.clear();
            for (String ln : bulletsEt.getText().toString().split("\\r?\\n")) {
                String c = ln.replaceFirst("^[•\\-*]\\s*", "").trim();
                if (!c.isEmpty()) deck.summaryBullets.add(c);
            }
            if (deck.summaryBullets.isEmpty()) deck.summaryBullets.add(deck.title);
            if (deck.cards.isEmpty() && !deck.summaryBullets.isEmpty()) {
                deck.cards.add(new StudyModels.Flashcard(deck.id + "_1", deck.title, deck.summaryBullets.get(0), false, 0));
            }
            StudyStore.upsert(this, deck);
            activeDeckId = deck.id;
            dlg.dismiss();
            Toast.makeText(this, t("Deck saved"), Toast.LENGTH_SHORT).show();
            rebuildUi();
        }));
        outer.addView(spaceV(8));
        outer.addView(actionButton(R.drawable.ic_close, t("Cancel"), false, v -> dlg.dismiss()));

        dlg.setContentView(outer);
        styleModalWindow(dlg, 395);
        int maxH = Math.round(getResources().getDisplayMetrics().heightPixels * 0.85f);
        sv.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.min(maxH - dp(155), dp(390))));
        dlg.show();
    }

    private void showAddFlashcardDialog(StudyModels.StudyDeck deck) {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(StudyTheme.modalSurface(this, 22, lightTheme));
        box.setElevation(dp(16));
        box.setPadding(dp(18), dp(18), dp(18), dp(18));

        TextView title = new TextView(this);
        title.setText(t("Add Flashcard"));
        title.setTextSize(17f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(StudyTheme.textPrimary(lightTheme));
        box.addView(title);
        box.addView(spaceV(10));

        EditText frontEt = inputField(t("Front (Question / Term)"), "");
        EditText backEt = inputField(t("Back (Answer / Definition)"), "");
        backEt.setSingleLine(false);
        backEt.setMinLines(2);
        box.addView(frontEt);
        box.addView(spaceV(8));
        box.addView(backEt);
        box.addView(spaceV(12));

        box.addView(actionButton(R.drawable.ic_save, t("Add Flashcard"), true, v -> {
            String f = frontEt.getText().toString().trim();
            String b = backEt.getText().toString().trim();
            if (!f.isEmpty() && !b.isEmpty()) {
                deck.cards.add(new StudyModels.Flashcard(deck.id + "_" + System.currentTimeMillis(), f, b, false, 0));
                StudyStore.upsert(this, deck);
                dlg.dismiss();
                rebuildUi();
            }
        }));
        box.addView(spaceV(8));
        box.addView(actionButton(R.drawable.ic_close, t("Cancel"), false, v -> dlg.dismiss()));

        dlg.setContentView(box);
        styleModalWindow(dlg, 380);
        dlg.show();
    }

    private void showFullPhotoDialog(String imagePath) {
        if (imagePath == null || imagePath.isEmpty()) return;
        Bitmap bmp = decodeSampledBitmap(imagePath, 1600, 1600);
        if (bmp == null) {
            Toast.makeText(this, t("No photo attached"), Toast.LENGTH_SHORT).show();
            return;
        }
        Dialog dlg = new Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.parseColor("#0D1117"));
        root.setPadding(dp(12), dp(14), dp(12), dp(14));

        final boolean[] zoomed = { false };
        FrameLayout canvas = new FrameLayout(this);
        canvas.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        Runnable renderPhoto = () -> {
            canvas.removeAllViews();
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(bmp);
            if (!zoomed[0]) {
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                canvas.addView(iv, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            } else {
                ScrollView vScroll = new ScrollView(this);
                HorizontalScrollView hScroll = new HorizontalScrollView(this);
                int targetW = Math.max(bmp.getWidth(), getResources().getDisplayMetrics().widthPixels * 2);
                int targetH = Math.round((float) targetW * bmp.getHeight() / Math.max(1, bmp.getWidth()));
                iv.setScaleType(ImageView.ScaleType.FIT_XY);
                hScroll.addView(iv, new ViewGroup.LayoutParams(targetW, targetH));
                vScroll.addView(hScroll);
                canvas.addView(vScroll, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            }
        };
        renderPhoto.run();
        root.addView(canvas);
        root.addView(spaceV(10));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        TextView zoomBtn = chipToggle(t("Zoom 100%"), false, null);
        zoomBtn.setOnClickListener(v -> {
            zoomed[0] = !zoomed[0];
            zoomBtn.setText(zoomed[0] ? t("Fit Screen") : t("Zoom 100%"));
            renderPhoto.run();
        });
        bar.addView(zoomBtn, new LinearLayout.LayoutParams(0, dp(46), 1f));
        bar.addView(spaceH(10));
        bar.addView(actionButton(R.drawable.ic_close, t("Close"), true, v -> dlg.dismiss()),
                new LinearLayout.LayoutParams(0, dp(46), 1f));
        root.addView(bar);

        dlg.setContentView(root);
        dlg.show();
    }

    private void showMenuSheet() {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout sheet = new LinearLayout(this);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setBackground(StudyTheme.modalSurface(this, 22, lightTheme));
        sheet.setElevation(dp(16));
        sheet.setPadding(dp(18), dp(16), dp(18), dp(18));

        TextView title = new TextView(this);
        title.setText(t("More & Settings"));
        title.setTextSize(16f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(StudyTheme.textPrimary(lightTheme));
        sheet.addView(title);
        sheet.addView(spaceV(12));

        sheet.addView(actionButton(R.drawable.ic_theme_moon,
                lightTheme ? t("Switch to Night Study Slate") : t("Switch to Nordic Warm Paper"), false, v -> {
                    lightTheme = !lightTheme;
                    getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(KEY_LIGHT, lightTheme).apply();
                    dlg.dismiss();
                    rebuildUi();
                }));
        sheet.addView(spaceV(8));

        sheet.addView(actionButton(R.drawable.ic_language,
                AppLang.isThai(this) ? t("ภาษา: ไทย -> English") : t("Language: English -> ไทย"), false, v -> {
                    AppLang.toggle(this);
                    dlg.dismiss();
                    rebuildUi();
                }));
        sheet.addView(spaceV(8));

        boolean isPro = ProEntitlementManager.isPro(this);
        String price = ProEntitlementManager.getDisplayPrice(this);
        if (!isPro) {
            sheet.addView(actionButton(R.drawable.ic_play, t("Watch Ad for +2 Free Credits"), false, v -> {
                dlg.dismiss();
                if (adMobManager == null) adMobManager = new AdMobRewardedManager(this);
                adMobManager.showRewardedAd(this, () -> {
                    DailyQuotaManager.grantBonus(this, 2);
                    rebuildUi();
                    Toast.makeText(this, t("Earned +2 free credits!"), Toast.LENGTH_LONG).show();
                }, msg -> Toast.makeText(this, msg, Toast.LENGTH_SHORT).show());
            }));
            sheet.addView(spaceV(8));
        }
        sheet.addView(actionButton(R.drawable.ic_crown,
                isPro ? t("QStudy Pro Active (Unlimited)") : tf("Unlock QStudy Pro (%s Lifetime)", price),
                !isPro, v -> { dlg.dismiss(); if (!isPro) showProPaywallDialog(); }));
        sheet.addView(spaceV(8));

        sheet.addView(actionButton(R.drawable.ic_crown, t("Restore Purchase"), false, v -> {
            dlg.dismiss();
            proManager.restorePurchases();
        }));
        sheet.addView(spaceV(12));

        LinearLayout engineCard = new LinearLayout(this);
        engineCard.setOrientation(LinearLayout.VERTICAL);
        engineCard.setBackground(StudyTheme.mutedPill(this, 14, lightTheme));
        engineCard.setPadding(dp(12), dp(10), dp(12), dp(10));
        TextView eh = new TextView(this);
        eh.setText(t("Offline Study AI Engine"));
        eh.setTextSize(13f);
        eh.setTypeface(Typeface.DEFAULT_BOLD);
        eh.setTextColor(StudyTheme.textPrimary(lightTheme));
        engineCard.addView(eh);
        TextView eb = new TextView(this);
        String statusStr = engineState == EngineState.READY ? t("Thai/EN Study AI Ready 100%")
                : (engineState == EngineState.LOADING ? t("Preparing offline Thai/EN study AI...")
                : tf("Failed to load AI model: %s", engineError));
        eb.setText(statusStr + "\n" + t("Lecture notes and flashcards stay 100% on-device. Zero cloud uploads."));
        eb.setTextSize(12f);
        eb.setTextColor(StudyTheme.textMuted(lightTheme));
        engineCard.addView(eb);
        sheet.addView(engineCard);

        dlg.setContentView(sheet);
        styleModalWindow(dlg, 380);
        dlg.show();
    }

    private void showProPaywallDialog() {
        Dialog dlg = new Dialog(this);
        dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackground(StudyTheme.modalSurface(this, 22, lightTheme));
        box.setElevation(dp(16));
        box.setPadding(dp(18), dp(18), dp(18), dp(18));

        String price = ProEntitlementManager.getDisplayPrice(this);
        TextView title = new TextView(this);
        title.setText(tf("Unlock QStudy Pro (%s · One-Time)", price));
        title.setTextSize(17f);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setTextColor(StudyTheme.textPrimary(lightTheme));
        box.addView(title);
        box.addView(spaceV(6));

        TextView sub = new TextView(this);
        sub.setText(t("Study smarter offline — unlimited lecture note scans, auto flashcards, 4-option quiz & Anki/Markdown export."));
        sub.setTextSize(13f);
        sub.setTextColor(StudyTheme.textMuted(lightTheme));
        box.addView(sub);
        box.addView(spaceV(12));

        String[] perks = {
                t("Unlimited daily note & textbook scans (Thai + English)"),
                t("1-tap Share Summary PNG for LINE, Markdown (.md) & Anki (.csv)"),
                t("Ad-free forever — 100% private offline exam prep")
        };
        for (String pk : perks) {
            TextView pt = new TextView(this);
            pt.setText("• " + pk);
            pt.setTextSize(13f);
            pt.setTextColor(StudyTheme.textPrimary(lightTheme));
            pt.setPadding(0, dp(3), 0, dp(3));
            box.addView(pt);
        }
        box.addView(spaceV(14));
        box.addView(actionButton(R.drawable.ic_play, t("Watch Ad for +2 Free Credits"), false, v -> {
            dlg.dismiss();
            if (adMobManager == null) adMobManager = new AdMobRewardedManager(this);
            adMobManager.showRewardedAd(this, () -> {
                DailyQuotaManager.grantBonus(this, 2);
                rebuildUi();
                Toast.makeText(this, t("Earned +2 free credits!"), Toast.LENGTH_LONG).show();
            }, msg -> Toast.makeText(this, msg, Toast.LENGTH_SHORT).show());
        }));
        box.addView(spaceV(8));
        box.addView(actionButton(R.drawable.ic_crown, tf("Unlock Forever (%s)", price), true, v -> {
            dlg.dismiss();
            proManager.launchPurchase();
        }));
        box.addView(spaceV(8));
        box.addView(actionButton(R.drawable.ic_close, t("Close"), false, v -> dlg.dismiss()));

        dlg.setContentView(box);
        styleModalWindow(dlg, 380);
        dlg.show();
    }

    private void shareDeckSummaryPng(StudyModels.StudyDeck d) {
        executor.execute(() -> {
            Bitmap bmp = null;
            try {
                bmp = StudyStore.renderStudySummaryPng(d);
                File f = new File(StudyShareProvider.getSharedDir(this),
                        "QStudy_Summary_" + System.currentTimeMillis() + ".png");
                try (FileOutputStream fos = new FileOutputStream(f)) {
                    bmp.compress(Bitmap.CompressFormat.PNG, 95, fos);
                    fos.flush();
                }
                Uri u = StudyShareProvider.getUriForFile(f);
                runOnUiThread(() -> startActivity(Intent.createChooser(
                        new Intent(Intent.ACTION_SEND).setType("image/png")
                                .putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                        t("Share Summary PNG"))));
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, tf("Export failed: %s", e.getMessage()), Toast.LENGTH_LONG).show());
            } finally {
                if (bmp != null && !bmp.isRecycled()) bmp.recycle();
            }
        });
    }

    private void shareDeckTextFile(StudyModels.StudyDeck d, boolean asCsv) {
        executor.execute(() -> {
            try {
                String content = asCsv ? StudyNoteAnalyzer.toAnkiCsv(d) : StudyNoteAnalyzer.toMarkdown(d);
                String name = (asCsv ? "QStudy_Anki_" : "QStudy_Notes_") + System.currentTimeMillis() + (asCsv ? ".csv" : ".md");
                String mime = asCsv ? "text/csv" : "text/markdown";
                File f = new File(StudyShareProvider.getSharedDir(this), name);
                try (FileOutputStream fos = new FileOutputStream(f)) {
                    fos.write(content.getBytes(StandardCharsets.UTF_8));
                    fos.flush();
                }
                Uri u = StudyShareProvider.getUriForFile(f);
                runOnUiThread(() -> startActivity(Intent.createChooser(
                        new Intent(Intent.ACTION_SEND).setType(mime)
                                .putExtra(Intent.EXTRA_STREAM, u).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
                        asCsv ? t("Anki (.csv)") : t("Markdown (.md)"))));
            } catch (Exception e) {
                runOnUiThread(() -> Toast.makeText(this, tf("Export failed: %s", e.getMessage()), Toast.LENGTH_LONG).show());
            }
        });
    }

    private void openGalleryPicker() {
        Intent i = Build.VERSION.SDK_INT >= 33
                ? new Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*")
                : new Intent(Intent.ACTION_GET_CONTENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(i, REQ_PICK_IMAGE);
    }

    private void openCameraCapture() {
        if (checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAMERA_PERM);
            return;
        }
        File f = new File(StudyShareProvider.getSharedDir(this), "note_" + System.currentTimeMillis() + ".jpg");
        pendingCameraUri = StudyShareProvider.getUriForFile(f);
        Intent i = new Intent(MediaStore.ACTION_IMAGE_CAPTURE).putExtra(MediaStore.EXTRA_OUTPUT, pendingCameraUri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        startActivityForResult(i, REQ_CAMERA);
    }

    @Override
    public void onRequestPermissionsResult(int rc, String[] perms, int[] res) {
        if (rc == REQ_CAMERA_PERM) {
            if (res.length > 0 && res[0] == PackageManager.PERMISSION_GRANTED) openCameraCapture();
            else Toast.makeText(this, t("Camera permission is required to scan a study note"), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int rc, int resCode, Intent data) {
        if (resCode != RESULT_OK) return;
        if (rc == REQ_PICK_IMAGE && data != null && data.getData() != null) processNoteUri(data.getData());
        else if (rc == REQ_CAMERA && pendingCameraUri != null) processNoteUri(pendingCameraUri);
    }

    private void processNoteUri(Uri uri) {
        boolean pro = ProEntitlementManager.isPro(this);
        if (!DailyQuotaManager.canScan(this, pro)) {
            Toast.makeText(this, t("Daily free limit (5/5) reached — Unlock Pro for unlimited scans"), Toast.LENGTH_LONG).show();
            showProPaywallDialog();
            return;
        }
        scanning = true;
        rebuildUi();
        executor.execute(() -> {
            try {
                final String deckId = String.valueOf(System.currentTimeMillis());
                File tmp = new File(getCacheDir(), "scan_note.jpg");
                try (InputStream is = getContentResolver().openInputStream(uri);
                     FileOutputStream fos = new FileOutputStream(tmp)) {
                    byte[] buf = new byte[16384];
                    int n;
                    while (is != null && (n = is.read(buf)) > 0) fos.write(buf, 0, n);
                }
                ensureEngineLoaded();
                String rawJsonOrText = nativeHandle != 0L ? QTensorOcrNative.nativeRunTextFile(nativeHandle, tmp.getAbsolutePath()) : "";
                String cleanText = StudyNoteAnalyzer.extractCleanOcrText(rawJsonOrText);
                String nlpJson = (nativeHandle != 0L && nlpReady && !cleanText.isEmpty())
                        ? QTensorOcrNative.nativeAnalyzeNlpJson(nativeHandle, cleanText)
                        : "";
                String savedImagePath = StudyStore.saveNoteImage(this, tmp, deckId);
                StudyModels.StudyDeck parsed = StudyNoteAnalyzer.analyze(cleanText, nlpJson, savedImagePath);
                parsed.id = deckId;
                DailyQuotaManager.consumeOne(this, pro);
                runOnUiThread(() -> {
                    scanning = false;
                    rebuildUi();
                    showEditDeckDialog(parsed, false);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    scanning = false;
                    Toast.makeText(this, t("Could not read note image"), Toast.LENGTH_SHORT).show();
                    rebuildUi();
                });
            }
        });
    }

    private Bitmap decodeSampledBitmap(String path, int reqW, int reqH) {
        if (path == null || path.isEmpty()) return null;
        File f = new File(path);
        if (!f.exists()) return null;
        try {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(path, opts);
            int sample = 1;
            while ((opts.outWidth / sample) > reqW * 2 || (opts.outHeight / sample) > reqH * 2) sample *= 2;
            BitmapFactory.Options dec = new BitmapFactory.Options();
            dec.inSampleSize = sample;
            return BitmapFactory.decodeFile(path, dec);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private EditText inputField(String hint, String val) {
        EditText et = new EditText(this);
        et.setHint(hint);
        et.setText(val != null ? val : "");
        et.setTextSize(14f);
        et.setTextColor(StudyTheme.textPrimary(lightTheme));
        et.setHintTextColor(StudyTheme.textMuted(lightTheme));
        et.setBackground(StudyTheme.modalInput(this, 12, lightTheme));
        et.setPadding(dp(12), dp(10), dp(12), dp(10));
        return et;
    }

    private View compactActionBtn(int iconRes, String label, boolean primary, View.OnClickListener click) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.HORIZONTAL);
        b.setGravity(Gravity.CENTER);
        b.setBackground(primary ? StudyTheme.luminousPill(this, 12) : StudyTheme.mutedPill(this, 12, lightTheme));
        b.setPadding(dp(8), dp(8), dp(8), dp(8));
        b.addView(StudyTheme.vectorIcon(this, iconRes, 15, primary ? Color.WHITE : StudyTheme.textPrimary(lightTheme)));
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(11.5f);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(primary ? Color.WHITE : StudyTheme.textPrimary(lightTheme));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(5);
        b.addView(tv, lp);
        b.setOnClickListener(click);
        return b;
    }

    private View actionButton(int iconRes, String label, boolean primary, View.OnClickListener click) {
        LinearLayout b = new LinearLayout(this);
        b.setOrientation(LinearLayout.HORIZONTAL);
        b.setGravity(Gravity.CENTER);
        b.setMinimumHeight(dp(48));
        b.setBackground(primary ? StudyTheme.luminousPill(this, 22) : StudyTheme.mutedPill(this, 22, lightTheme));
        StudyTheme.applyButtonDepth(b, primary, lightTheme);
        StudyTheme.attachPressScale(b);
        b.setPadding(dp(14), dp(12), dp(14), dp(12));
        b.addView(StudyTheme.vectorIcon(this, iconRes, 18, primary ? Color.WHITE : StudyTheme.textPrimary(lightTheme)));
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(13f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setTextColor(primary ? Color.WHITE : StudyTheme.textPrimary(lightTheme));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = dp(7);
        b.addView(tv, lp);
        b.setOnClickListener(click);
        return b;
    }

    private TextView chipToggle(String label, boolean active, View.OnClickListener click) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextSize(12.5f);
        tv.setTypeface(Typeface.DEFAULT_BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(12), dp(9), dp(12), dp(9));
        tv.setBackground(active ? StudyTheme.luminousPill(this, 14) : StudyTheme.mutedPill(this, 14, lightTheme));
        tv.setTextColor(active ? Color.WHITE : StudyTheme.textPrimary(lightTheme));
        if (click != null) tv.setOnClickListener(click);
        return tv;
    }

    private View spaceV(int d) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(d)));
        return v;
    }

    private View spaceH(int d) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(dp(d), 1));
        return v;
    }
}
