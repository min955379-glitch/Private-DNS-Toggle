package com.ibrahim.privatednstoggle;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.graphics.Color;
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
    private TextView directStatusView;
    private TextView accStatusView;
    private LinearLayout warningsBox;
    private Spinner providerSpinner;
    private Spinner layerSpinner;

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

    @Override
    protected void onResume() {
        super.onResume();
        foreground = true;
        refresh();
        Updater.resumePendingInstallIfReady(this);
    }

    @Override
    protected void onPause() {
        foreground = false;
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

        Button themeBtn = makeButton(
                getString(light ? R.string.btn_theme_to_dark : R.string.btn_theme_to_light),
                card, text, true);
        themeBtn.setOnClickListener(v -> {
            Prefs.setLightTheme(this, !light);
            DnsWidget.updateAll(this);
            recreate();
        });
        header.addView(themeBtn);
        content.addView(header, marginBottom(12));

        // --- Dynamic warnings & post-update banner container ---
        warningsBox = new LinearLayout(this);
        warningsBox.setOrientation(LinearLayout.VERTICAL);
        content.addView(warningsBox);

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
        hero.addView(activeHostView, marginTop(4));

        // Primary action row: Turn ON / Automatic / Turn OFF (large-font safe).
        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        Button btnOn = makeButton(getString(R.string.btn_turn_on), onBg, onText, false);
        btnOn.setOnClickListener(v -> {
            DnsAction.start(this, DnsState.Target.ON);
            refresh();
        });
        Button btnAuto = makeButton(getString(R.string.btn_automatic), card, text, true);
        btnAuto.setOnClickListener(v -> {
            DnsAction.start(this, DnsState.Target.AUTOMATIC);
            refresh();
        });
        Button btnOff = makeButton(getString(R.string.btn_turn_off), offBg, offText, false);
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
        content.addView(hero, marginBottom(12));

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
        dnsCard.addView(makeSectionTitle(getString(R.string.section_layer)), marginTop(16));
        layerSpinner = makeThemedSpinner(getResources().getStringArray(R.array.layer_mode_names));
        layerSpinner.setSelection(Prefs.layerMode(this).index(), false);
        layerSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view,
                    int position, long id) {
                LayerMode selected = LayerMode.fromIndex(position);
                if (selected != Prefs.layerMode(MainActivity.this)) {
                    Prefs.setLayerMode(MainActivity.this, selected);
                }
            }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        dnsCard.addView(layerSpinner, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        content.addView(dnsCard, marginBottom(12));

        // --- Your phone card ---
        PhoneBrandMap.BrandProfile brand = PhoneBrandStore.currentBrand(this);
        LinearLayout phoneCard = makeCard();
        phoneCard.addView(makeSectionTitle(getString(R.string.section_phone)));

        TextView deviceLine = new TextView(this);
        deviceLine.setText(PhoneBrandStore.deviceSummary() + " · " + brand.skin);
        deviceLine.setTextColor(text);
        deviceLine.setTextSize(15);
        deviceLine.setTypeface(deviceLine.getTypeface(), Typeface.BOLD);
        phoneCard.addView(deviceLine);

        TextView pathLine = new TextView(this);
        pathLine.setText(getString(R.string.phone_path_label, brand.pathText()));
        pathLine.setTextColor(secondary);
        pathLine.setTextSize(13);
        phoneCard.addView(pathLine, marginTop(6));

        TextView adbLine = new TextView(this);
        adbLine.setText(getString(R.string.phone_adb_label, brand.adbNote));
        adbLine.setTextColor(secondary);
        adbLine.setTextSize(13);
        phoneCard.addView(adbLine, marginTop(4));

        Button batteryBtn = makeButton(getString(R.string.btn_battery_guide), card, text, true);
        batteryBtn.setOnClickListener(v -> showBatteryGuide(brand));
        phoneCard.addView(batteryBtn, marginTop(10));
        content.addView(phoneCard, marginBottom(12));

        // --- 3-layer Setup card ---
        LinearLayout setupCard = makeCard();
        setupCard.addView(makeSectionTitle(getString(R.string.section_setup)));

        directStatusView = new TextView(this);
        directStatusView.setTextSize(14);
        setupCard.addView(directStatusView);

        Button wizardBtn = makeButton(getString(R.string.btn_setup_wizard), onBg, onText, false);
        wizardBtn.setOnClickListener(v -> showSetupWizard(brand));
        setupCard.addView(wizardBtn, marginTop(8));

        accStatusView = new TextView(this);
        accStatusView.setTextSize(14);
        setupCard.addView(accStatusView, marginTop(14));

        LinearLayout accBtns = new LinearLayout(this);
        accBtns.setOrientation(LinearLayout.HORIZONTAL);
        Button accBtn = makeButton(getString(R.string.btn_enable_accessibility), card, text, true);
        accBtn.setOnClickListener(v -> DnsController.openAccessibilitySettings(this));
        Button resetBtn = makeButton(getString(R.string.btn_reset_stuck), card, text, true);
        resetBtn.setOnClickListener(v -> DnsAction.clearStuck(this));
        accBtns.addView(accBtn, weightedLp(0, 4));
        accBtns.addView(resetBtn, weightedLp(4, 0));
        setupCard.addView(accBtns, marginTop(8));

        TextView manualNote = new TextView(this);
        manualNote.setText(R.string.layer_manual_note);
        manualNote.setTextColor(secondary);
        manualNote.setTextSize(12);
        setupCard.addView(manualNote, marginTop(10));
        content.addView(setupCard, marginBottom(12));

        // --- Bottom Diagnostics & Updates card ---
        LinearLayout moreCard = makeCard();
        moreCard.addView(makeSectionTitle(getString(R.string.section_more)));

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
        content.addView(moreCard);

        setContentView(root);
    }

    private void refresh() {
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

        activeHostView.setText(Prefs.profileName(this));

        boolean direct = DnsController.hasDirectPermission(this);
        directStatusView.setText(direct
                ? R.string.layer_direct_on : R.string.layer_direct_off);
        directStatusView.setTextColor(direct ? okCol : warnCol);

        boolean accOn = DnsController.isAccessibilityOn(this);
        boolean accRun = DnsController.isAccessibilityRunning();
        if (accOn && accRun) {
            accStatusView.setText(R.string.layer_acc_running);
            accStatusView.setTextColor(okCol);
        } else if (accOn) {
            accStatusView.setText(R.string.layer_acc_on_not_running);
            accStatusView.setTextColor(errCol);
        } else {
            accStatusView.setText(R.string.layer_acc_off);
            accStatusView.setTextColor(secondary);
        }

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
                if (isFinishing()) return;
                String yes = getString(R.string.test_yes);
                String no = getString(R.string.test_no);
                String msg = getString(R.string.test_body,
                        res.connected ? yes : no,
                        res.activePrivateDns ? yes : no,
                        res.activeServer.isEmpty() ? getString(R.string.test_none)
                                : profileNameForHost(res.activeServer),
                        res.dnsResolved ? yes : no,
                        res.resolveMs,
                        profileNameForHost(host),
                        res.port853Reachable ? yes : no,
                        res.vpnActive ? yes : no);
                new AlertDialog.Builder(this)
                        .setTitle(R.string.test_title)
                        .setMessage(msg)
                        .setPositiveButton(R.string.test_open_provider_page,
                                (d, w) -> DnsController.openUrl(
                                        this, DnsProfiles.testUrlForHost(host)))
                        .setNegativeButton(R.string.ok, null)
                        .show();
            });
        }, "pdt-dns-test").start();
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
