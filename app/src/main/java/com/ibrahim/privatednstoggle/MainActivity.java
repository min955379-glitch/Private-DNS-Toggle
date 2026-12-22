package com.ibrahim.privatednstoggle;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.graphics.Color;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/** Single-screen Private DNS Toggle v6.0 UI (flat Slate & Amber / Paper & Ink):
 *  - Edge-to-edge WindowInsets safe on Android 15 & 16
 *  - 600dp centered max-width for tablets / foldables
 *  - Large-font safe buttons (minHeight 48dp, wrap_content height)
 *  - RTL-ready (English + Urdu)
 *  - Check for updates always at bottom of scrollable screen. */
public class MainActivity extends Activity {

    private String adbCommand() { return "adb shell pm grant " + getPackageName() + " android.permission.WRITE_SECURE_SETTINGS"; }
    private String shizukuCommand() { return "pm grant " + getPackageName() + " android.permission.WRITE_SECURE_SETTINGS"; }

    private boolean light;
    private int bg, card, text, secondary, onBg, onText, offBg, offText, border, okCol, warnCol, errCol;

    private TextView statusView;
    private TextView activeHostView, activeProviderView;
    private LinearLayout latencyRow;
    private TextView directStatus, accessibilityStatus, directLast, accessibilityLast, directSelected, accessibilitySelected, guidePermission;
    private Button directGuideButton, accessibilitySettingsButton;
    private LinearLayout guideContent, termuxContent;
    private ScrollView pageScroll;
    private int currentPage;
    private Button setupGuideButton;
    private LinearLayout warningsBox;
    private Spinner providerSpinner;
    private Spinner layerSpinner;
    private Button btnOn, btnAuto, btnOff;
    private LinearLayout homeContent, settingsContent, testCard;
    private TextView testSummary;
    private String testDetails, testHost;
    private boolean networkCallbackRegistered;
    private final ConnectivityManager.NetworkCallback networkCallback = new ConnectivityManager.NetworkCallback() {
        private void changed() {
            runOnUiThread(() -> {
                if (!foreground || isFinishing() || isDestroyed()) return;
                refresh();
                DnsWidget.updateAll(MainActivity.this);
            });
        }
        @Override public void onAvailable(Network network) { changed(); }
        @Override public void onLost(Network network) { changed(); }
    };
    private final Runnable latencyListener = () -> {
        if (foreground && !isFinishing() && !isDestroyed()) refresh();
    };

    private static volatile boolean foreground;
    public static boolean isForeground() { return foreground; }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        light = Prefs.isLightTheme(this);
        setTheme(light ? R.style.AppTheme_Light : R.style.AppTheme_Dark);
        super.onCreate(savedInstanceState);
        loadPalette();
        buildUi();
        if (savedInstanceState != null) showPage(savedInstanceState.getInt("page", 0));
        refresh();
        UpdateJobService.syncSchedule(this);
        // Auto-check has a 1-hour cooldown when Auto-update is ON.
        Updater.check(this, false);
    }

    @Override
    protected void onResume() {
        super.onResume();
        foreground = true;
        LatencyStore.setListener(latencyListener);
        ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        if (cm != null) {
            try {
                cm.registerDefaultNetworkCallback(networkCallback);
                networkCallbackRegistered = true;
            } catch (RuntimeException ignored) { }
        }
        refresh();
        Updater.resumePendingInstallIfReady(this);
    }

    @Override
    protected void onPause() {
        foreground = false;
        if (networkCallbackRegistered) {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
            if (cm != null) cm.unregisterNetworkCallback(networkCallback);
            networkCallbackRegistered = false;
        }
        LatencyStore.setListener(null);
        super.onPause();
    }

    private void loadPalette() {
        bg = Color.parseColor(light ? ThemePalette.Light.BG : ThemePalette.Dark.BG);
        card = Color.parseColor(light ? ThemePalette.Light.CARD : ThemePalette.Dark.CARD);
        text = Color.parseColor(light ? ThemePalette.Light.TEXT : ThemePalette.Dark.TEXT);
        secondary = Color.parseColor(light ? ThemePalette.Light.SECONDARY : ThemePalette.Dark.SECONDARY);
        onBg = Color.parseColor(light ? ThemePalette.Light.ON_BG : ThemePalette.Dark.ON_BG);
        onText = Color.parseColor(light ? ThemePalette.Light.ON_TEXT : ThemePalette.Dark.ON_TEXT);
        offBg = Color.parseColor(light ? ThemePalette.Light.OFF_BG : ThemePalette.Dark.OFF_BG);
        offText = Color.parseColor(light ? ThemePalette.Light.OFF_TEXT : ThemePalette.Dark.OFF_TEXT);
        border = Color.parseColor(light ? ThemePalette.Light.BORDER : ThemePalette.Dark.BORDER);
        okCol = Color.parseColor(light ? ThemePalette.Light.OK : ThemePalette.Dark.OK);
        warnCol = Color.parseColor(light ? ThemePalette.Light.WARN : ThemePalette.Dark.WARN);
        errCol = Color.parseColor(light ? ThemePalette.Light.ERR : ThemePalette.Dark.ERR);
    }

    private void buildUi() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(bg);

        ScrollView scroll = new ScrollView(this);
        pageScroll = scroll;
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);

        FrameLayout centerWrap = new FrameLayout(this);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int basePad = dp(16);
        content.setPadding(basePad, basePad, basePad, dp(28));

        // Max width 600dp centered for tablets / foldables.
        int screenW = getResources().getDisplayMetrics().widthPixels;
        int maxW = dp(600);
        FrameLayout.LayoutParams contentLp = new FrameLayout.LayoutParams(
                Math.min(screenW, maxW), FrameLayout.LayoutParams.WRAP_CONTENT);
        contentLp.gravity = Gravity.CENTER_HORIZONTAL;
        centerWrap.addView(content, contentLp);
        scroll.addView(centerWrap);
        root.addView(scroll);

        // Edge-to-edge WindowInsets (Android 15/16 safe).
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            int left = 0, top = 0, right = 0, bottom = 0;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets sys = insets.getInsets(
                        WindowInsets.Type.systemBars()
                        | WindowInsets.Type.displayCutout()
                        | WindowInsets.Type.ime());
                left = sys.left;
                top = sys.top;
                right = sys.right;
                bottom = sys.bottom;
            } else {
                left = insets.getSystemWindowInsetLeft();
                top = insets.getSystemWindowInsetTop();
                right = insets.getSystemWindowInsetRight();
                bottom = insets.getSystemWindowInsetBottom();
            }
            v.setPadding(left, top, right, bottom);
            return insets;
        });

        // A compact, accessible header with one-line title and vector icons.
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText(R.string.app_name);
        title.setTextColor(text);
        title.setSingleLine(true);
        title.setTextSize(18);
        title.setAutoSizeTextTypeUniformWithConfiguration(11, 18, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        title.setTypeface(title.getTypeface(), Typeface.BOLD);
        header.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        ImageButton themeBtn = makeIconButton(light ? R.drawable.ic_ui_moon : R.drawable.ic_ui_sun,
                light ? R.string.btn_theme_to_dark : R.string.btn_theme_to_light);
        themeBtn.setOnClickListener(v -> {
            Prefs.setLightTheme(this, !light);
            DnsWidget.updateAll(this);
            recreate();
        });
        header.addView(themeBtn);
        ImageButton homeBtn = makeIconButton(R.drawable.ic_ui_home, R.string.nav_home);
        homeBtn.setOnClickListener(v -> showPage(0));
        header.addView(homeBtn);
        ImageButton settingsBtn = makeIconButton(R.drawable.ic_ui_gear, R.string.settings_title);
        settingsBtn.setOnClickListener(v -> showPage(currentPage == 1 ? 0 : 1));
        header.addView(settingsBtn);
        content.addView(header, marginBottom(12));

        homeContent = new LinearLayout(this); homeContent.setOrientation(LinearLayout.VERTICAL); content.addView(homeContent);
        settingsContent = new LinearLayout(this); settingsContent.setOrientation(LinearLayout.VERTICAL); content.addView(settingsContent);
        guideContent = new LinearLayout(this); guideContent.setOrientation(LinearLayout.VERTICAL); content.addView(guideContent);
        termuxContent = new LinearLayout(this); termuxContent.setOrientation(LinearLayout.VERTICAL); content.addView(termuxContent);

        addHeading(homeContent, R.string.overview, R.string.overview_desc);
        warningsBox = new LinearLayout(this); warningsBox.setOrientation(LinearLayout.VERTICAL); homeContent.addView(warningsBox);

        LinearLayout hero = makeCard();
        LinearLayout statusRow = new LinearLayout(this); statusRow.setGravity(Gravity.CENTER_VERTICAL);
        statusView = new TextView(this); statusView.setTextSize(19); statusView.setTypeface(statusView.getTypeface(), Typeface.BOLD);
        statusRow.addView(statusView, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        ImageButton refreshButton = makeIconButton(R.drawable.ic_ui_refresh, R.string.refresh_latency_desc);
        refreshButton.setOnClickListener(v -> { LatencyStore.request(this, true); DnsWidget.updateAll(this); refresh(); });
        statusRow.addView(refreshButton); hero.addView(statusRow);
        latencyRow = new LinearLayout(this); latencyRow.setGravity(Gravity.CENTER_VERTICAL);
        activeProviderView = new TextView(this); activeProviderView.setTextSize(13); activeProviderView.setTextColor(secondary);
        latencyRow.addView(activeProviderView, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        activeHostView = new TextView(this); activeHostView.setTextSize(13); activeHostView.setTypeface(activeHostView.getTypeface(), Typeface.BOLD);
        latencyRow.addView(activeHostView);
        hero.addView(latencyRow, marginTop(4)); homeContent.addView(hero, marginBottom(12));

        LinearLayout actionRow = new LinearLayout(this); actionRow.setOrientation(LinearLayout.HORIZONTAL);
        btnOn = makeButton(getString(R.string.on_short), card, text, true);
        btnAuto = makeButton(getString(R.string.btn_automatic), card, text, true);
        btnOff = makeButton(getString(R.string.off_short), card, text, true);
        for (Button b : new Button[]{btnOn, btnAuto, btnOff}) { b.setPadding(dp(3), dp(8), dp(3), dp(8)); b.setTextSize(13); }
        btnOn.setOnClickListener(v -> { DnsAction.start(this, DnsState.Target.ON); refresh(); });
        btnAuto.setOnClickListener(v -> { DnsAction.start(this, DnsState.Target.AUTOMATIC); refresh(); });
        btnOff.setOnClickListener(v -> { DnsAction.start(this, DnsState.Target.OFF); refresh(); });
        actionRow.addView(btnOn, weightedLp(0, 3)); actionRow.addView(btnAuto, weightedLp(3, 3)); actionRow.addView(btnOff, weightedLp(3, 0));
        homeContent.addView(actionRow, marginBottom(12));

        LinearLayout dnsCard = makeCard();
        dnsCard.addView(makeSectionTitle(getString(R.string.section_dns)));
        providerSpinner = makeThemedSpinner(getResources().getStringArray(R.array.profile_names));
        providerSpinner.setSelection(Prefs.profile(this), false);
        providerSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                if (position != Prefs.profile(MainActivity.this)) { Prefs.setProfile(MainActivity.this, position); refresh(); }
            }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        dnsCard.addView(providerSpinner);
        TextView dnsDescription = new TextView(this); dnsDescription.setText(R.string.dns_list_description); dnsDescription.setTextColor(secondary); dnsDescription.setTextSize(12);
        dnsCard.addView(dnsDescription, marginTop(4));
        dnsCard.addView(makeSectionTitle(getString(R.string.section_layer)), marginTop(16));
        layerSpinner = makeThemedSpinner(getResources().getStringArray(R.array.layer_mode_names));
        layerSpinner.setSelection(Prefs.layerMode(this).index(), false);
        layerSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                LayerMode selected = LayerMode.fromIndex(position);
                if (selected != Prefs.layerMode(MainActivity.this)) { Prefs.setLayerMode(MainActivity.this, selected); refresh(); }
            }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        dnsCard.addView(layerSpinner); homeContent.addView(dnsCard, marginBottom(12));

        Button btnTest = makeButton(getString(R.string.btn_test_dns), card, text, true); addButtonIcon(btnTest, R.drawable.ic_ui_test);
        btnTest.setOnClickListener(v -> runDnsTestDialog()); homeContent.addView(btnTest, marginBottom(8));
        Button btnOpenSettings = makeButton(getString(R.string.open_android_dns), card, text, true); addButtonIcon(btnOpenSettings, R.drawable.ic_ui_phone);
        btnOpenSettings.setOnClickListener(v -> DnsController.openPrivateDnsSettings(this)); homeContent.addView(btnOpenSettings, marginBottom(8));
        setupGuideButton = makeButton(getString(R.string.direct_setup_missing), card, text, true);
        setupGuideButton.setOnClickListener(v -> showPage(2)); homeContent.addView(setupGuideButton, marginBottom(10));

        testCard = makeCard(); testCard.setVisibility(View.GONE); testCard.addView(makeSectionTitle(getString(R.string.test_title)));
        testSummary = new TextView(this); testSummary.setTextSize(18); testSummary.setTypeface(testSummary.getTypeface(), Typeface.BOLD); testCard.addView(testSummary);
        Button detailsButton = makeButton(getString(R.string.test_details), card, text, true); detailsButton.setOnClickListener(v -> showDnsTestDetails()); testCard.addView(detailsButton, marginTop(8));
        Button providerButton = makeButton(getString(R.string.test_open_provider_page), card, text, true);
        providerButton.setOnClickListener(v -> DnsController.openUrl(this, DnsProfiles.testUrlForHost(testHost))); testCard.addView(providerButton, marginTop(8));
        homeContent.addView(testCard, marginBottom(12));

        addHeading(settingsContent, R.string.settings_title, R.string.mode_status_desc);
        LinearLayout statusCard = makeCard(); statusCard.addView(makeSectionTitle(getString(R.string.method_status_title)));
        directSelected = new TextView(this); directStatus = new TextView(this); directLast = new TextView(this);
        addModeTitle(statusCard, R.string.method_direct, directSelected);
        styleModeStatus(directStatus); statusCard.addView(directStatus, marginTop(6));
        styleLast(directLast); statusCard.addView(directLast, marginTop(4));
        directGuideButton = makeButton(getString(R.string.btn_setup_guide), card, text, true); directGuideButton.setOnClickListener(v -> showPage(2)); statusCard.addView(directGuideButton, marginTop(8));
        accessibilitySelected = new TextView(this); accessibilityStatus = new TextView(this); accessibilityLast = new TextView(this);
        addModeTitle(statusCard, R.string.method_accessibility, accessibilitySelected);
        styleModeStatus(accessibilityStatus); statusCard.addView(accessibilityStatus, marginTop(6));
        styleLast(accessibilityLast); statusCard.addView(accessibilityLast, marginTop(4));
        accessibilitySettingsButton = makeButton(getString(R.string.method_setup_open), card, text, true);
        accessibilitySettingsButton.setOnClickListener(v -> DnsController.openAccessibilitySettings(this)); statusCard.addView(accessibilitySettingsButton, marginTop(8));
        settingsContent.addView(statusCard, marginBottom(12));

        LinearLayout moreCard = makeCard(); moreCard.addView(makeSectionTitle(getString(R.string.settings_tools)));
        Button guideButton = makeButton(getString(R.string.settings_setup_entry), card, text, true); guideButton.setOnClickListener(v -> showPage(2)); moreCard.addView(guideButton, marginBottom(8));
        Button debugBtn = makeButton(getString(R.string.btn_copy_debug), card, text, true);
        debugBtn.setOnClickListener(v -> { copyText("pdt_debug", DebugLog.report(this)); toast(getString(R.string.debug_copied)); }); moreCard.addView(debugBtn, marginBottom(8));
        Button privacyBtn = makeButton(getString(R.string.btn_privacy), card, text, true);
        privacyBtn.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle(R.string.privacy_title).setMessage(R.string.privacy_body).setPositiveButton(R.string.ok, null).show()); moreCard.addView(privacyBtn, marginBottom(8));
        Button toolsBtn = makeButton(getString(R.string.btn_more_tools), card, text, true); toolsBtn.setOnClickListener(v -> showMoreTools()); moreCard.addView(toolsBtn, marginBottom(8));
        LinearLayout autoRow = new LinearLayout(this); autoRow.setGravity(Gravity.CENTER_VERTICAL); autoRow.setMinimumHeight(dp(ThemePalette.MIN_TOUCH_DP));
        TextView autoLabel = new TextView(this); autoLabel.setText(R.string.update_auto_toggle); autoLabel.setTextColor(text); autoLabel.setTextSize(14);
        autoRow.addView(autoLabel, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        Switch autoSwitch = new Switch(this); autoSwitch.setChecked(Prefs.autoUpdateEnabled(this));
        autoSwitch.setMinWidth(dp(ThemePalette.MIN_TOUCH_DP)); autoSwitch.setMinHeight(dp(ThemePalette.MIN_TOUCH_DP));
        autoSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> { Prefs.setAutoUpdateEnabled(this, isChecked); UpdateJobService.syncSchedule(this); toast(getString(isChecked ? R.string.update_auto_enabled_toast : R.string.update_auto_disabled_toast)); });
        autoRow.addView(autoSwitch); moreCard.addView(autoRow, marginTop(8));
        TextView autoDesc = new TextView(this); autoDesc.setText(R.string.update_auto_desc); autoDesc.setTextColor(secondary); autoDesc.setTextSize(12); moreCard.addView(autoDesc, marginTop(2));
        Button updateBtn = makeButton(getString(R.string.btn_check_updates), card, text, true); updateBtn.setOnClickListener(v -> Updater.check(this, true)); moreCard.addView(updateBtn, marginTop(10));
        TextView footer = new TextView(this); footer.setText(getString(R.string.footer_version, currentVersionName())); footer.setTextColor(secondary); footer.setTextSize(12); footer.setGravity(Gravity.CENTER_HORIZONTAL); moreCard.addView(footer, marginTop(10));
        settingsContent.addView(moreCard);

        buildGuidePages();
        showPage(0);
        setContentView(root);
    }

    private void showPage(int page) {
        currentPage = page;
        homeContent.setVisibility(page == 0 ? View.VISIBLE : View.GONE);
        settingsContent.setVisibility(page == 1 ? View.VISIBLE : View.GONE);
        guideContent.setVisibility(page == 2 ? View.VISIBLE : View.GONE);
        termuxContent.setVisibility(page == 3 ? View.VISIBLE : View.GONE);
        if (pageScroll != null) pageScroll.post(() -> pageScroll.scrollTo(0, 0));
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putInt("page", currentPage); super.onSaveInstanceState(state);
    }

    @Override public void onBackPressed() {
        if (currentPage != 0) showPage(0);
        else super.onBackPressed();
    }

    private void markActive(Button button, boolean active) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(active ? onBg : card);
        shape.setCornerRadius(dp(ThemePalette.CORNER_RADIUS_DP));
        if (!active) shape.setStroke(dp(1), border);
        button.setBackground(shape);
        button.setTextColor(active ? onText : text);
    }

    private void refresh() {
        LatencyStore.request(this, false);
        DnsState state = DnsController.readState(this);
        if (!DnsController.isSupported()) statusView.setText(R.string.status_unsupported);
        else if (state.isOn()) statusView.setText(R.string.status_label_on);
        else if (state.isOff()) statusView.setText(R.string.status_label_off);
        else if (state.isAutomatic()) statusView.setText(R.string.status_label_auto);
        else statusView.setText(getString(R.string.status_unknown, "?"));
        statusView.setTextColor(state.isOn() ? okCol : state.isAutomatic() ? warnCol : text);
        long ms = LatencyStore.read(this, state);
        latencyRow.setVisibility(state.isOn() ? View.VISIBLE : View.GONE);
        activeProviderView.setText(state.isOn() ? profileNameForHost(state.specifier) : "");
        activeHostView.setText(state.isOn() ? LatencyUi.label(this, ms) : "");
        activeHostView.setTextColor(LatencyUi.color(this, ms));
        markActive(btnOn, state.isOn()); markActive(btnAuto, state.isAutomatic()); markActive(btnOff, state.isOff());

        boolean directReady = ModeStatus.direct(DnsController.isSupported(), DnsController.hasDirectPermission(this)) == ModeStatus.Direct.READY;
        ModeStatus.Accessibility access = ModeStatus.accessibility(DnsController.isAccessibilityOn(this), DnsController.isAccessibilityRunning());
        boolean accessOn = access != ModeStatus.Accessibility.OFF;
        boolean accessConnected = access == ModeStatus.Accessibility.CONNECTED;
        setupGuideButton.setVisibility(DnsController.isSupported() && Prefs.layerMode(this) == LayerMode.DIRECT && !directReady ? View.VISIBLE : View.GONE);
        directSelected.setVisibility(Prefs.layerMode(this) == LayerMode.DIRECT ? View.VISIBLE : View.GONE);
        accessibilitySelected.setVisibility(Prefs.layerMode(this) == LayerMode.ACCESSIBILITY ? View.VISIBLE : View.GONE);
        directStatus.setText(directReady ? R.string.method_ready : R.string.method_setup_needed);
        setStatusIcon(directStatus, directReady ? R.drawable.ic_ui_check : R.drawable.ic_ui_alert,
                directReady ? okCol : warnCol);
        directGuideButton.setVisibility(directReady ? View.GONE : View.VISIBLE);
        accessibilityStatus.setText(!accessOn ? R.string.method_acc_off : accessConnected ? R.string.method_acc_connected : R.string.method_acc_disconnected);
        setStatusIcon(accessibilityStatus, !accessOn ? R.drawable.ic_ui_error : accessConnected ? R.drawable.ic_ui_check : R.drawable.ic_ui_alert,
                !accessOn ? errCol : accessConnected ? okCol : warnCol);
        accessibilitySettingsButton.setVisibility(!accessOn ? View.VISIBLE : View.GONE);
        setLastResult(directLast, LayerMode.DIRECT);
        setLastResult(accessibilityLast, LayerMode.ACCESSIBILITY);
        guidePermission.setText(directReady ? R.string.direct_setup_granted : R.string.method_setup_needed);
        guidePermission.setTextColor(directReady ? okCol : warnCol);

        int curProfile = Prefs.profile(this);
        if (providerSpinner.getSelectedItemPosition() != curProfile) {
            providerSpinner.setSelection(curProfile, false);
        }

        int curLayer = Prefs.layerMode(this).index();
        if (layerSpinner.getSelectedItemPosition() != curLayer) {
            layerSpinner.setSelection(curLayer, false);
        }
        rebuildWarnings();
    }

    private void rebuildWarnings() {
        warningsBox.removeAllViews();
        String updated = Prefs.get(this).getString(Prefs.KEY_JUST_UPDATED_NAME, "");
        if (updated != null && !updated.isEmpty()) {
            addBanner(getString(R.string.banner_updated, updated), okCol, true, () -> {
                Prefs.get(this).edit().remove(Prefs.KEY_JUST_UPDATED_NAME).apply();
                rebuildWarnings();
            });
        }
        String updateErr = Prefs.get(this).getString(Prefs.KEY_UPDATE_ERROR, "");
        if (updateErr != null && !updateErr.isEmpty()) {
            addBanner(updateErr, errCol, true, () -> {
                Prefs.get(this).edit().remove(Prefs.KEY_UPDATE_ERROR).apply();
                rebuildWarnings();
            });
        }
        if (!DnsController.isSupported()) {
            addBanner(getString(R.string.warn_android_old), errCol, false, null);
        }
        if (DnsController.isPrivateDnsDisallowed(this)) {
            addBanner(getString(R.string.warn_admin_locked), errCol, false, null);
        }
        if (DnsController.hasActiveVpn(this)) {
            addBanner(getString(R.string.warn_vpn_active), warnCol, false, null);
        }
    }

    private void addBanner(String message, int accentColor,
                           boolean dismissible, Runnable onDismiss) {
        LinearLayout box = makeCard();
        GradientDrawable d = new GradientDrawable();
        d.setColor(card);
        d.setCornerRadius(dp(ThemePalette.CORNER_RADIUS_DP));
        d.setStroke(dp(2), accentColor);
        box.setBackground(d);

        TextView tv = new TextView(this);
        tv.setText(message);
        tv.setTextColor(text);
        tv.setTextSize(13);
        box.addView(tv);

        if (dismissible && onDismiss != null) {
            Button dismiss = makeButton(getString(R.string.dismiss), card, accentColor, true);
            dismiss.setOnClickListener(v -> onDismiss.run());
            box.addView(dismiss, marginTop(8));
        }
        warningsBox.addView(box, marginBottom(10));
    }

    private void showSetupGuide() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.btn_setup_guide)
                .setItems(R.array.layer_mode_names, (dialog, which) -> {
                    if (LayerMode.fromIndex(which) == LayerMode.DIRECT) {
                        showSetupWizard(PhoneBrandStore.currentBrand(this));
                    } else {
                        DnsController.openAccessibilitySettings(this);
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showMoreTools() {
        String[] actions = {getString(R.string.btn_battery_guide),
                getString(R.string.btn_reset_stuck)};
        new AlertDialog.Builder(this)
                .setTitle(R.string.btn_more_tools)
                .setItems(actions, (dialog, which) -> {
                    if (which == 0) showBatteryGuide(PhoneBrandStore.currentBrand(this));
                    else if (which == 1) DnsAction.clearStuck(this);
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showSetupWizard(PhoneBrandMap.BrandProfile brand) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.wizard_title)
                .setMessage(R.string.wizard_intro)
                .setPositiveButton(R.string.wizard_btn_pc, (d, w) ->
                        showCommandDialog(R.string.wizard_pc_title,
                                getString(R.string.wizard_pc_body, adbCommand()),
                                adbCommand()))
                .setNeutralButton(R.string.wizard_btn_nopc, (d, w) ->
                        showCommandDialog(R.string.wizard_nopc_title,
                                getString(R.string.wizard_nopc_body, shizukuCommand()),
                                shizukuCommand()))
                .setNegativeButton(R.string.wizard_btn_xiaomi, (d, w) ->
                        new AlertDialog.Builder(this)
                                .setTitle(R.string.wizard_oem_title)
                                .setMessage(getString(R.string.wizard_oem_body, brand.adbNote))
                                .setPositiveButton(R.string.btn_open_dev_settings,
                                        (d2, w2) -> DnsController.openDeveloperSettings(this))
                                .setNeutralButton(R.string.btn_open_app_info,
                                        (d2, w2) -> DnsController.openAppInfoSettings(this))
                                .setNegativeButton(R.string.ok, null)
                                .show())
                .show();
    }

    private void showCommandDialog(int titleRes, String body, String cmd) {
        new AlertDialog.Builder(this)
                .setTitle(titleRes)
                .setMessage(body)
                .setPositiveButton(R.string.btn_copy_command, (d, w) -> {
                    copyText("adb_cmd", cmd);
                    toast(getString(R.string.command_copied));
                })
                .setNeutralButton(R.string.btn_open_dev_settings,
                        (d, w) -> DnsController.openDeveloperSettings(this))
                .setNegativeButton(R.string.ok, null)
                .show();
    }

    private void showBatteryGuide(PhoneBrandMap.BrandProfile brand) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.battery_guide_title)
                .setMessage(brand.displayName + " (" + brand.skin + "):\n\n"
                        + brand.batteryGuide
                        + (brand.notes.isEmpty() ? "" : "\n\nNote: " + brand.notes))
                .setPositiveButton(R.string.btn_open_battery_settings,
                        (d, w) -> DnsController.openBatterySettings(this))
                .setNeutralButton(R.string.btn_open_app_info,
                        (d, w) -> DnsController.openAppInfoSettings(this))
                .setNegativeButton(R.string.ok, null)
                .show();
    }

    private String profileNameForHost(String host) {
        int index = DnsProfiles.indexOfHost(host);
        return index < 0 ? getString(R.string.other_dns_provider) : Prefs.profileName(this, index);
    }

    private void runDnsTestDialog() {
        String host = Prefs.host(this);
        toast(getString(R.string.test_running));
        new Thread(() -> {
            DnsController.DnsTestResult res = DnsController.runDnsTest(
                    getApplicationContext(), host);
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                String yes = getString(R.string.test_yes);
                String no = getString(R.string.test_no);
                boolean passed = res.connected && res.activePrivateDns && res.dnsResolved
                        && res.port853Reachable && host.equalsIgnoreCase(res.activeServer);
                testDetails = getString(R.string.test_body,
                        res.connected ? yes : no,
                        res.activePrivateDns ? yes : no,
                        res.activeServer.isEmpty() ? getString(R.string.test_none)
                                : profileNameForHost(res.activeServer),
                        res.dnsResolved ? yes : no,
                        res.resolveMs,
                        profileNameForHost(host),
                        res.port853Reachable ? yes : no,
                        res.vpnActive ? yes : no);
                testHost = host;
                testSummary.setText(passed ? R.string.test_pass : R.string.test_fail);
                testSummary.setTextColor(passed ? okCol : errCol);
                testCard.setVisibility(View.VISIBLE);
                pageScroll.post(() -> {
                    android.graphics.Rect rect = new android.graphics.Rect();
                    testCard.getDrawingRect(rect);
                    pageScroll.offsetDescendantRectToMyCoords(testCard, rect);
                    pageScroll.smoothScrollTo(0, rect.top);
                });
            });
        }, "pdt-dns-test").start();
    }

    private void showDnsTestDetails() {
        if (testDetails == null) return;
        new AlertDialog.Builder(this).setTitle(R.string.test_title).setMessage(testDetails)
                .setPositiveButton(R.string.test_open_provider_page,
                        (d, w) -> DnsController.openUrl(this, DnsProfiles.testUrlForHost(testHost)))
                .setNegativeButton(R.string.ok, null).show();
    }

    private ImageButton makeIconButton(int icon, int description) {
        ImageButton button = new ImageButton(this);
        button.setImageResource(icon);
        button.setImageTintList(ColorStateList.valueOf(text));
        button.setContentDescription(getString(description));
        button.setPadding(dp(12), dp(12), dp(12), dp(12));
        GradientDrawable shape = new GradientDrawable(); shape.setColor(card);
        shape.setCornerRadius(dp(10)); shape.setStroke(dp(1), border); button.setBackground(shape);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(44), dp(48));
        lp.setMarginStart(dp(3)); button.setLayoutParams(lp);
        return button;
    }

    private void addButtonIcon(Button button, int resource) {
        Drawable icon = getDrawable(resource);
        if (icon == null) return;
        icon = icon.mutate(); icon.setTint(text); icon.setBounds(0, 0, dp(20), dp(20));
        button.setCompoundDrawablesRelative(icon, null, null, null);
        button.setCompoundDrawablePadding(dp(8));
        button.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
    }

    private void addHeading(LinearLayout container, int title, int subtitle) {
        TextView heading = new TextView(this); heading.setText(title); heading.setTextColor(text);
        heading.setTextSize(22); heading.setTypeface(heading.getTypeface(), Typeface.BOLD); container.addView(heading);
        TextView sub = new TextView(this); sub.setText(subtitle); sub.setTextColor(secondary); sub.setTextSize(12);
        container.addView(sub, marginBottom(14));
    }

    private void addModeTitle(LinearLayout container, int title, TextView selected) {
        LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL);
        TextView label = new TextView(this); label.setText(title); label.setTextColor(text); label.setTextSize(15); label.setTypeface(label.getTypeface(), Typeface.BOLD);
        row.addView(label, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        selected.setText(R.string.method_selected); selected.setTextColor(onBg); selected.setTextSize(12);
        row.addView(selected); container.addView(row, marginTop(14));
    }

    private void styleModeStatus(TextView view) { view.setTextSize(14); view.setTypeface(view.getTypeface(), Typeface.BOLD); }
    private void setStatusIcon(TextView view, int resource, int color) {
        view.setTextColor(color);
        Drawable icon = getDrawable(resource);
        if (icon == null) return;
        icon = icon.mutate(); icon.setTint(color); icon.setBounds(0, 0, dp(18), dp(18));
        view.setCompoundDrawablesRelative(icon, null, null, null);
        view.setCompoundDrawablePadding(dp(8));
    }
    private void styleLast(TextView view) { view.setTextSize(12); view.setTextColor(secondary); }

    private void setLastResult(TextView view, LayerMode mode) {
        long time = SwitchHistory.time(this, mode);
        if (time == 0) { view.setText(R.string.method_last_not_tested); return; }
        boolean success = SwitchHistory.success(this, mode);
        String when = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT, java.text.DateFormat.SHORT).format(new java.util.Date(time));
        String message = getString(R.string.method_last_result, getString(success ? R.string.method_success : R.string.method_failed), when);
        if (!success && mode == LayerMode.DIRECT) {
            try {
                DirectSwitch.Result reason = DirectSwitch.Result.valueOf(SwitchHistory.reason(this, mode));
                message += "\n" + getString(R.string.method_failure_reason, getString(DnsAction.directErrorMessage(reason)));
            } catch (IllegalArgumentException ignored) {
                String code = SwitchHistory.reason(this, mode);
                int why = "ADMIN_LOCKED".equals(code) ? R.string.error_admin_locked
                        : "BUSY".equals(code) ? R.string.busy_retry
                        : "UNSUPPORTED".equals(code) ? R.string.error_android_too_old : R.string.direct_error_write;
                message += "\n" + getString(R.string.method_failure_reason, getString(why));
            }
        }
        view.setText(message);
    }

    private void addGuideText(LinearLayout box, int resource) {
        TextView body = new TextView(this); body.setText(resource); body.setTextSize(14);
        body.setTextColor(text); body.setLineSpacing(dp(3), 1f); box.addView(body, marginTop(8));
    }

    private void addPermissionCommand(LinearLayout box) {
        TextView command = new TextView(this); command.setText(adbCommand()); command.setTextSize(12);
        command.setTextColor(text); command.setTypeface(Typeface.MONOSPACE);
        command.setTextDirection(View.TEXT_DIRECTION_LTR); command.setTextIsSelectable(true);
        box.addView(command, marginTop(10));
        Button copy = makeButton(getString(R.string.direct_setup_copy), card, text, true);
        addButtonIcon(copy, R.drawable.ic_ui_copy);
        copy.setOnClickListener(v -> { copyText("adb_cmd", adbCommand()); toast(getString(R.string.command_copied)); });
        box.addView(copy, marginTop(8));
    }

    private void buildGuidePages() {
        addHeading(guideContent, R.string.direct_setup_title, R.string.direct_setup_subtitle);
        LinearLayout guideStatus = makeCard(); guidePermission = new TextView(this); guidePermission.setTextSize(14);
        guideStatus.addView(guidePermission); guideContent.addView(guideStatus, marginBottom(12));
        LinearLayout computer = makeCard(); computer.addView(makeSectionTitle(getString(R.string.direct_setup_computer)));
        addGuideText(computer, R.string.direct_setup_computer_steps); addPermissionCommand(computer);
        guideContent.addView(computer, marginBottom(12));
        Button termux = makeButton(getString(R.string.direct_setup_termux), card, text, true);
        termux.setOnClickListener(v -> showPage(3)); guideContent.addView(termux, marginBottom(8));
        Button legacy = makeButton(getString(R.string.direct_setup_legacy), card, text, true);
        legacy.setOnClickListener(v -> showSetupWizard(PhoneBrandStore.currentBrand(this))); guideContent.addView(legacy, marginBottom(8));
        Button access = makeButton(getString(R.string.method_setup_open), card, text, true);
        access.setOnClickListener(v -> DnsController.openAccessibilitySettings(this)); guideContent.addView(access, marginBottom(8));
        Button developer = makeButton(getString(R.string.direct_setup_open_dev), card, text, true);
        developer.setOnClickListener(v -> DnsController.openDeveloperSettings(this)); guideContent.addView(developer);

        addHeading(termuxContent, R.string.direct_setup_termux, R.string.direct_setup_hint);
        LinearLayout steps = makeCard(); addGuideText(steps, R.string.direct_setup_termux_steps); addPermissionCommand(steps);
        termuxContent.addView(steps, marginBottom(12));
        Button devOptions = makeButton(getString(R.string.direct_setup_open_dev), card, text, true);
        devOptions.setOnClickListener(v -> DnsController.openDeveloperSettings(this)); termuxContent.addView(devOptions);
    }

    /** Both selectors use exactly the same foreground and popup colors. */
    private Spinner makeThemedSpinner(String[] names) {
        Spinner spinner = new Spinner(this, Spinner.MODE_DROPDOWN);
        spinner.setMinimumHeight(dp(ThemePalette.MIN_TOUCH_DP));
        spinner.setPopupBackgroundDrawable(new android.graphics.drawable.ColorDrawable(card));
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(this,
                android.R.layout.simple_spinner_item, names) {
            private View styled(View view) {
                TextView label = (TextView) view;
                label.setTextColor(text);
                label.setTextSize(14);
                label.setMinHeight(dp(ThemePalette.MIN_TOUCH_DP));
                label.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
                label.setPaddingRelative(dp(12), dp(10), dp(32), dp(10));
                return label;
            }

            @Override public View getView(int position, View convertView, ViewGroup parent) {
                View row = styled(super.getView(position, convertView, parent));
                row.setBackgroundColor(Color.TRANSPARENT);
                return row;
            }

            @Override public View getDropDownView(int position, View convertView, ViewGroup parent) {
                View row = styled(super.getDropDownView(position, convertView, parent));
                row.setBackgroundColor(card);
                return row;
            }
        };
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        return spinner;
    }

    private LinearLayout makeCard() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        int p = dp(14);
        box.setPadding(p, p, p, p);
        GradientDrawable d = new GradientDrawable();
        d.setColor(card);
        d.setCornerRadius(dp(ThemePalette.CORNER_RADIUS_DP));
        d.setStroke(dp(1), border);
        box.setBackground(d);
        return box;
    }

    private TextView makeSectionTitle(String label) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(secondary);
        tv.setTextSize(12);
        tv.setAllCaps(true);
        tv.setTypeface(tv.getTypeface(), Typeface.BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        tv.setLayoutParams(lp);
        return tv;
    }

    /** Large-font safe flat button: never uses fixed height that clips wrapped text. */
    private Button makeButton(String label, int fillColor, int fgColor, boolean bordered) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(fgColor);
        b.setTextSize(14);
        b.setMinHeight(dp(ThemePalette.MIN_TOUCH_DP));
        b.setMinimumHeight(dp(ThemePalette.MIN_TOUCH_DP));
        b.setPadding(dp(12), dp(10), dp(12), dp(10));
        b.setStateListAnimator(null);
        b.setElevation(0);
        GradientDrawable d = new GradientDrawable();
        d.setColor(fillColor);
        d.setCornerRadius(dp(ThemePalette.CORNER_RADIUS_DP));
        if (bordered) d.setStroke(dp(1), border);
        b.setBackground(d);
        b.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));
        return b;
    }

    private LinearLayout.LayoutParams weightedLp(int startDp, int endDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMarginStart(dp(startDp));
        lp.setMarginEnd(dp(endDp));
        return lp;
    }

    private LinearLayout.LayoutParams marginTop(int dpVal) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(dpVal);
        return lp;
    }

    private LinearLayout.LayoutParams marginBottom(int dpVal) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(dpVal);
        return lp;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void copyText(String label, String value) {
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText(label, value));
    }

    @SuppressWarnings("deprecation")
    private String currentVersionName() {
        try {
            return Build.VERSION.SDK_INT >= 33
                    ? getPackageManager().getPackageInfo(
                            getPackageName(),
                            android.content.pm.PackageManager.PackageInfoFlags.of(0)).versionName
                    : getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "6.0.0";
        }
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show();
    }
}
