package com.ibrahim.privatednstoggle;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ClipboardManager;
import android.graphics.Color;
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

    private static final String ADB_COMMAND =
            "adb shell pm grant com.ibrahim.privatednstoggle android.permission.WRITE_SECURE_SETTINGS";
    private static final String SHIZUKU_COMMAND =
            "pm grant com.ibrahim.privatednstoggle android.permission.WRITE_SECURE_SETTINGS";

    private boolean light;
    private int bg, card, text, secondary, onBg, onText, offBg, offText, border, okCol, warnCol, errCol;

    private TextView statusView;
    private TextView activeHostView;
    private Button setupGuideButton;
    private LinearLayout warningsBox;
    private Spinner providerSpinner;
    private Spinner layerSpinner;
    private Button btnOn, btnAuto, btnOff;
    private LinearLayout homeContent, settingsContent, testCard;
    private TextView testSummary;
    private String testDetails, testHost;
    private boolean showingSettings;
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
    private final BroadcastReceiver latencyReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) { refresh(); }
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
        refresh();
        UpdateJobService.syncSchedule(this);
        // Auto-check has a 1-hour cooldown when Auto-update is ON.
        Updater.check(this, false);
    }

    // Pre-33 has no RECEIVER_NOT_EXPORTED flag; this package-scoped signal
    // only refreshes locally read state and carries no trusted data.
    @android.annotation.SuppressLint("UnspecifiedRegisterReceiverFlag")
    @Override
    protected void onResume() {
        super.onResume();
        foreground = true;
        IntentFilter filter = new IntentFilter(LatencyStore.ACTION_UPDATED);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(latencyReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(latencyReceiver, filter);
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
        unregisterReceiver(latencyReceiver);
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

        // --- Header row ---
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = new TextView(this);
        title.setText(R.string.app_name);
        title.setTextColor(text);
        title.setTextSize(22);
        title.setTypeface(title.getTypeface(), Typeface.BOLD);
        LinearLayout.LayoutParams titleLp = new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        header.addView(title, titleLp);

        Button themeBtn = makeButton(light ? "☾" : "☀", card, text, true);
        themeBtn.setContentDescription(getString(light ? R.string.btn_theme_to_dark : R.string.btn_theme_to_light));
        themeBtn.setOnClickListener(v -> {
            Prefs.setLightTheme(this, !light);
            DnsWidget.updateAll(this);
            recreate();
        });
        header.addView(themeBtn);
        Button settingsBtn = makeButton("⚙", card, text, true);
        settingsBtn.setContentDescription(getString(R.string.settings_title));
        settingsBtn.setOnClickListener(v -> showSettings(!showingSettings));
        header.addView(settingsBtn);
        content.addView(header, marginBottom(12));
        homeContent = new LinearLayout(this);
        homeContent.setOrientation(LinearLayout.VERTICAL);
        content.addView(homeContent);
        settingsContent = new LinearLayout(this);
        settingsContent.setOrientation(LinearLayout.VERTICAL);
        settingsContent.setVisibility(View.GONE);
        content.addView(settingsContent);

        // --- Dynamic warnings & post-update banner container ---
        warningsBox = new LinearLayout(this);
        warningsBox.setOrientation(LinearLayout.VERTICAL);
        homeContent.addView(warningsBox);

        // --- Hero status card ---
        LinearLayout hero = makeCard();
        statusView = new TextView(this);
        statusView.setTextColor(text);
        statusView.setTextSize(19);
        statusView.setTypeface(statusView.getTypeface(), Typeface.BOLD);
        hero.addView(statusView);

        activeHostView = new TextView(this);
        activeHostView.setTextColor(secondary);
        activeHostView.setTextSize(13);
        LinearLayout latencyRow = new LinearLayout(this);
        latencyRow.setGravity(Gravity.CENTER_VERTICAL);
        latencyRow.addView(activeHostView, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        Button refreshButton = makeButton(getString(R.string.refresh_latency), card, text, true);
        refreshButton.setOnClickListener(v -> {
            LatencyStore.request(this, true);
            DnsWidget.updateAll(this);
            refresh();
        });
        latencyRow.addView(refreshButton);
        hero.addView(latencyRow, marginTop(4));

        // Primary action row: Turn ON / Automatic / Turn OFF (large-font safe).
        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        btnOn = makeButton(getString(R.string.btn_turn_on), onBg, onText, false);
        btnOn.setOnClickListener(v -> {
            DnsAction.start(this, DnsState.Target.ON);
            refresh();
        });
        btnAuto = makeButton(getString(R.string.btn_automatic), card, text, true);
        btnAuto.setOnClickListener(v -> {
            DnsAction.start(this, DnsState.Target.AUTOMATIC);
            refresh();
        });
        btnOff = makeButton(getString(R.string.btn_turn_off), offBg, offText, false);
        btnOff.setOnClickListener(v -> {
            DnsAction.start(this, DnsState.Target.OFF);
            refresh();
        });
        actionRow.addView(btnOn, weightedLp(0, 4));
        actionRow.addView(btnAuto, weightedLp(4, 4));
        actionRow.addView(btnOff, weightedLp(4, 0));
        hero.addView(actionRow, marginTop(14));

        LinearLayout heroSubRow = new LinearLayout(this);
        heroSubRow.setOrientation(LinearLayout.HORIZONTAL);
        Button btnTest = makeButton(getString(R.string.btn_test_dns), card, text, true);
        btnTest.setOnClickListener(v -> runDnsTestDialog());
        Button btnOpenSettings = makeButton(getString(R.string.btn_open_dns_settings), card, text, true);
        btnOpenSettings.setOnClickListener(v -> DnsController.openPrivateDnsSettings(this));
        heroSubRow.addView(btnTest, weightedLp(0, 4));
        heroSubRow.addView(btnOpenSettings, weightedLp(4, 0));
        hero.addView(heroSubRow, marginTop(8));
        homeContent.addView(hero, marginBottom(12));
        testCard = makeCard();
        testCard.setVisibility(View.GONE);
        testCard.addView(makeSectionTitle(getString(R.string.test_title)));
        testSummary = new TextView(this);
        testSummary.setTextSize(18);
        testSummary.setTypeface(testSummary.getTypeface(), Typeface.BOLD);
        testCard.addView(testSummary);
        Button detailsButton = makeButton(getString(R.string.test_details), card, text, true);
        detailsButton.setOnClickListener(v -> showDnsTestDetails());
        testCard.addView(detailsButton, marginTop(8));
        Button providerButton = makeButton(getString(R.string.test_open_provider_page), card, text, true);
        providerButton.setOnClickListener(v -> DnsController.openUrl(this, DnsProfiles.testUrlForHost(testHost)));
        testCard.addView(providerButton, marginTop(8));
        homeContent.addView(testCard, marginBottom(12));

        // --- DNS provider card ---
        LinearLayout dnsCard = makeCard();
        dnsCard.addView(makeSectionTitle(getString(R.string.section_dns)));

        providerSpinner = makeThemedSpinner(getResources().getStringArray(R.array.profile_names));
        providerSpinner.setSelection(Prefs.profile(this), false);
        providerSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view,
                    int position, long id) {
                if (position != Prefs.profile(MainActivity.this)) {
                    Prefs.setProfile(MainActivity.this, position);
                    refresh();
                }
            }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        dnsCard.addView(providerSpinner, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        TextView dnsDescription = new TextView(this);
        dnsDescription.setText(R.string.dns_list_description);
        dnsDescription.setTextColor(secondary);
        dnsDescription.setTextSize(13);
        dnsCard.addView(dnsDescription, marginTop(4));
        dnsCard.addView(makeSectionTitle(getString(R.string.section_layer)), marginTop(16));
        layerSpinner = makeThemedSpinner(getResources().getStringArray(R.array.layer_mode_names));
        layerSpinner.setSelection(Prefs.layerMode(this).index(), false);
        layerSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view,
                    int position, long id) {
                LayerMode selected = LayerMode.fromIndex(position);
                if (selected != Prefs.layerMode(MainActivity.this)) {
                    Prefs.setLayerMode(MainActivity.this, selected);
                    refresh();
                }
            }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        dnsCard.addView(layerSpinner, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        homeContent.addView(dnsCard, marginBottom(12));

        // --- Setup, diagnostics and updates share one card. ---
        LinearLayout moreCard = makeCard();
        moreCard.addView(makeSectionTitle(getString(R.string.section_more)));

        setupGuideButton = makeButton(getString(R.string.btn_setup_guide), onBg, onText, false);
        setupGuideButton.setVisibility(View.GONE);
        setupGuideButton.setOnClickListener(v -> showSetupGuide());
        homeContent.addView(setupGuideButton, marginBottom(10));

        LinearLayout utilRow = new LinearLayout(this);
        utilRow.setOrientation(LinearLayout.HORIZONTAL);
        Button debugBtn = makeButton(getString(R.string.btn_copy_debug), card, text, true);
        debugBtn.setOnClickListener(v -> {
            copyText("pdt_debug", DebugLog.report(this));
            toast(getString(R.string.debug_copied));
        });
        Button privacyBtn = makeButton(getString(R.string.btn_privacy), card, text, true);
        privacyBtn.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle(R.string.privacy_title)
                .setMessage(R.string.privacy_body)
                .setPositiveButton(R.string.ok, null)
                .show());
        utilRow.addView(debugBtn, weightedLp(0, 4));
        utilRow.addView(privacyBtn, weightedLp(4, 0));
        moreCard.addView(utilRow);

        // Keep maintenance actions available without adding another card.
        Button toolsBtn = makeButton(getString(R.string.btn_more_tools), card, text, true);
        toolsBtn.setOnClickListener(v -> showMoreTools());
        moreCard.addView(toolsBtn, marginTop(8));

        // Auto-update toggle (default ON): checks every 12h + on launch, installs automatically.
        LinearLayout autoRow = new LinearLayout(this);
        autoRow.setOrientation(LinearLayout.HORIZONTAL);
        autoRow.setGravity(Gravity.CENTER_VERTICAL);
        autoRow.setMinimumHeight(dp(ThemePalette.MIN_TOUCH_DP));
        TextView autoLabel = new TextView(this);
        autoLabel.setText(R.string.update_auto_toggle);
        autoLabel.setTextColor(text);
        autoLabel.setTextSize(14);
        autoRow.addView(autoLabel, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        Switch autoSwitch = new Switch(this);
        autoSwitch.setChecked(Prefs.autoUpdateEnabled(this));
        autoSwitch.setMinWidth(dp(ThemePalette.MIN_TOUCH_DP));
        autoSwitch.setMinHeight(dp(ThemePalette.MIN_TOUCH_DP));
        autoSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            Prefs.setAutoUpdateEnabled(this, isChecked);
            UpdateJobService.syncSchedule(this);
            toast(getString(isChecked
                    ? R.string.update_auto_enabled_toast
                    : R.string.update_auto_disabled_toast));
        });
        autoRow.addView(autoSwitch);
        moreCard.addView(autoRow, marginTop(10));

        TextView autoDesc = new TextView(this);
        autoDesc.setText(R.string.update_auto_desc);
        autoDesc.setTextColor(secondary);
        autoDesc.setTextSize(12);
        moreCard.addView(autoDesc, marginTop(2));

        // Check for updates sits at the very bottom of the scroll view.
        Button updateBtn = makeButton(getString(R.string.btn_check_updates), card, text, true);
        updateBtn.setOnClickListener(v -> Updater.check(this, true));
        moreCard.addView(updateBtn, marginTop(10));

        TextView footer = new TextView(this);
        footer.setText(getString(R.string.footer_version, currentVersionName()));
        footer.setTextColor(secondary);
        footer.setTextSize(12);
        footer.setGravity(Gravity.CENTER_HORIZONTAL);
        moreCard.addView(footer, marginTop(10));
        settingsContent.addView(moreCard);

        setContentView(root);
    }

    private void showSettings(boolean show) {
        showingSettings = show;
        homeContent.setVisibility(show ? View.GONE : View.VISIBLE);
        settingsContent.setVisibility(show ? View.VISIBLE : View.GONE);
    }

    @Override public void onBackPressed() {
        if (showingSettings) showSettings(false);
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
        if (state.isOn()) {
            int active = DnsProfiles.indexOfHost(state.specifier);
            statusView.setText(getString(R.string.status_on, active >= 0
                    ? Prefs.profileName(this, active) : getString(R.string.other_dns_provider)));
        } else if (state.mode == DnsState.Mode.UNKNOWN) {
            statusView.setText(getString(R.string.status_unknown, "?"));
        } else {
            statusView.setText(DnsController.statusText(this, state));
        }
        if (state.isOn()) statusView.setTextColor(okCol);
        else if (state.isAutomatic()) statusView.setTextColor(warnCol);
        else statusView.setTextColor(text);

        long ms = LatencyStore.read(this, state);
        activeHostView.setVisibility(state.isOn() ? View.VISIBLE : View.INVISIBLE);
        activeHostView.setText(state.isOn() ? LatencyUi.label(this, ms) : "");
        activeHostView.setTextColor(LatencyUi.color(this, ms));
        markActive(btnOn, state.isOn());
        markActive(btnAuto, state.isAutomatic());
        markActive(btnOff, state.isOff());

        boolean showSetup = SetupGuidePolicy.shouldShow(
                DnsController.isSupported(), Prefs.layerMode(this),
                DnsController.hasDirectPermission(this),
                DnsController.isAccessibilityOn(this),
                DnsController.isAccessibilityRunning());
        setupGuideButton.setVisibility(showSetup ? View.VISIBLE : View.GONE);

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
                                getString(R.string.wizard_pc_body, ADB_COMMAND),
                                ADB_COMMAND))
                .setNeutralButton(R.string.wizard_btn_nopc, (d, w) ->
                        showCommandDialog(R.string.wizard_nopc_title,
                                getString(R.string.wizard_nopc_body, SHIZUKU_COMMAND),
                                SHIZUKU_COMMAND))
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
