package com.ibrahim.privatednstoggle;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

/** Main screen: title, real-status card, big ON/OFF, DNS profile
 *  chooser, direct-mode (ADB) help, accessibility status with
 *  disclosure, widget help, manual steps and update check.
 *  Flat design, radius 12dp, no gradients or shadows. Dark
 *  "Slate & Amber" by default; light "Paper & Ink" switch is saved. */
public class MainActivity extends Activity {

    private boolean light;
    private int cBg, cCard, cText, cSecondary, cOnBg, cOnText,
            cOffBg, cOffText, cBorder;
    private TextView statusValue, statusDetail, directStatus,
            accessibilityStatus, manualSteps;
    private final List<View> profileRows = new ArrayList<>();
    private final List<TextView> profileRadios = new ArrayList<>();

    private int dp(float v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void loadColors() {
        light = Prefs.isLightTheme(this);
        String p = light ? "light_" : "dark_";
        cBg = color(p + "bg");
        cCard = color(p + "card");
        cText = color(p + "text");
        cSecondary = color(p + "secondary");
        cOnBg = color(p + "on_bg");
        cOnText = color(p + "on_text");
        cOffBg = color(p + "off_bg");
        cOffText = color(p + "off_text");
        cBorder = color(p + "border");
    }

    private int color(String name) {
        int id = getResources().getIdentifier(name, "color", getPackageName());
        return getColor(id);
    }

    private GradientDrawable flat(int fill, int stroke, int strokeDp) {
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.RECTANGLE);
        g.setColor(fill);
        g.setCornerRadius(dp(ThemePalette.CORNER_RADIUS_DP));
        if (strokeDp > 0) g.setStroke(dp(strokeDp), stroke);
        return g;
    }

    private TextView text(String s, float sizeSp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(sizeSp);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    private TextView heading(String s) {
        TextView t = text(s, 16, cText, true);
        if (Build.VERSION.SDK_INT >= 28) t.setAccessibilityHeading(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, 0, 0, dp(8));
        t.setLayoutParams(lp);
        return t;
    }

    private LinearLayout card() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(16), dp(16), dp(16));
        box.setBackground(flat(cCard, cBorder, 1));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(0, dp(8), 0, dp(8));
        box.setLayoutParams(lp);
        return box;
    }

    private Button button(String label, int bg, int fg, int heightDp) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextColor(fg);
        b.setTextSize(16);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(ThemePalette.MIN_TOUCH_DP));
        b.setMinimumHeight(dp(ThemePalette.MIN_TOUCH_DP));
        b.setPadding(dp(12), dp(8), dp(12), dp(8));
        b.setBackground(flat(bg, bg, 0));
        b.setElevation(0);
        b.setStateListAnimator(null);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(heightDp));
        lp.setMargins(0, dp(6), 0, dp(6));
        b.setLayoutParams(lp);
        return b;
    }

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        loadColors();
        setTheme(light ? R.style.AppTheme_Light : R.style.AppTheme_Dark);
        buildUi();
        Updater.check(this, false);
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(cBg);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(24), dp(20), dp(24));
        scroll.addView(root, new ScrollView.LayoutParams(
                ScrollView.LayoutParams.MATCH_PARENT,
                ScrollView.LayoutParams.WRAP_CONTENT));

        // Title
        TextView title = text(getString(R.string.app_name), 26, cText, true);
        title.setGravity(Gravity.CENTER);
        if (Build.VERSION.SDK_INT >= 28) title.setAccessibilityHeading(true);
        root.addView(title);
        TextView subtitle = text(getString(R.string.app_subtitle),
                14, cSecondary, false);
        subtitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams subLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        subLp.setMargins(0, dp(4), 0, dp(12));
        subtitle.setLayoutParams(subLp);
        root.addView(subtitle);

        // Theme switch (saved; widget follows the same theme)
        Button themeBtn = button(
                getString(light ? R.string.theme_light : R.string.theme_dark),
                cCard, cText, 48);
        themeBtn.setBackground(flat(cCard, cBorder, 1));
        themeBtn.setContentDescription(getString(light
                ? R.string.theme_switch_dark : R.string.theme_switch_light));
        themeBtn.setOnClickListener(v -> {
            Prefs.setLightTheme(this, !light);
            DnsWidget.updateAll(this);
            recreate();
        });
        root.addView(themeBtn);

        // Status card (real Settings.Global state)
        LinearLayout statusCard = card();
        statusCard.addView(heading(getString(R.string.status_title)));
        statusValue = text("", 20, cText, true);
        statusCard.addView(statusValue);
        statusDetail = text("", 14, cSecondary, false);
        statusCard.addView(statusDetail);
        Button refresh = button(getString(R.string.status_refresh),
                cOffBg, cOffText, 48);
        refresh.setOnClickListener(v -> refreshStatus());
        statusCard.addView(refresh);
        root.addView(statusCard);

        // Big ON / OFF
        LinearLayout onOff = new LinearLayout(this);
        onOff.setOrientation(LinearLayout.HORIZONTAL);
        Button on = button(getString(R.string.turn_on), cOnBg, cOnText, 64);
        on.setTextSize(18);
        LinearLayout.LayoutParams onLp = new LinearLayout.LayoutParams(
                0, dp(64), 1f);
        onLp.setMargins(0, dp(6), dp(6), dp(6));
        on.setLayoutParams(onLp);
        on.setOnClickListener(v -> {
            DnsAction.start(this, true);
            refreshStatus();
        });
        Button off = button(getString(R.string.turn_off),
                cOffBg, cOffText, 64);
        off.setTextSize(18);
        LinearLayout.LayoutParams offLp = new LinearLayout.LayoutParams(
                0, dp(64), 1f);
        offLp.setMargins(dp(6), dp(6), 0, dp(6));
        off.setLayoutParams(offLp);
        off.setOnClickListener(v -> {
            DnsAction.start(this, false);
            refreshStatus();
        });
        onOff.addView(on);
        onOff.addView(off);
        root.addView(onOff);

        // DNS profile chooser (5 profiles)
        LinearLayout chooser = card();
        chooser.addView(heading(getString(R.string.choose_dns)));
        String[] names = getResources().getStringArray(R.array.profile_names);
        String[] descs = getResources()
                .getStringArray(R.array.profile_descriptions);
        for (int i = 0; i < DnsProfiles.count(); i++) {
            final int index = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(12), dp(10), dp(12), dp(10));
            row.setMinimumHeight(dp(56));
            row.setFocusable(true);
            row.setClickable(true);
            TextView radio = text("○", 20, cSecondary, false);
            radio.setPadding(0, 0, dp(12), 0);
            row.addView(radio);
            LinearLayout labels = new LinearLayout(this);
            labels.setOrientation(LinearLayout.VERTICAL);
            labels.addView(text(names[i], 16, cText, true));
            labels.addView(text(descs[i], 13, cSecondary, false));
            labels.addView(text(DnsProfiles.host(i), 13, cSecondary, false));
            row.addView(labels);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            rowLp.setMargins(0, dp(4), 0, dp(4));
            row.setLayoutParams(rowLp);
            row.setOnClickListener(v -> {
                Prefs.setProfile(this, index);
                refreshProfileSelection();
                refreshStatus();
                DnsWidget.updateAll(this);
            });
            profileRows.add(row);
            profileRadios.add(radio);
            chooser.addView(row);
        }
        root.addView(chooser);

        // Direct mode (ADB grant) with guided copy
        LinearLayout direct = card();
        direct.addView(heading(getString(R.string.direct_title)));
        directStatus = text("", 14, cText, false);
        directStatus.setLineSpacing(0, 1.25f);
        direct.addView(directStatus);
        TextView adb = text(getString(R.string.adb_command), 13, cText, false);
        adb.setTypeface(Typeface.MONOSPACE);
        adb.setTextIsSelectable(true);
        adb.setPadding(dp(12), dp(12), dp(12), dp(12));
        adb.setBackground(flat(cBg, cBorder, 1));
        LinearLayout.LayoutParams adbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        adbLp.setMargins(0, dp(10), 0, dp(4));
        adb.setLayoutParams(adbLp);
        direct.addView(adb);
        Button copy = button(getString(R.string.copy_adb),
                cOffBg, cOffText, 48);
        copy.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager)
                    getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText(
                        "adb", getString(R.string.adb_command)));
                Toast.makeText(this, R.string.copied,
                        Toast.LENGTH_SHORT).show();
            }
        });
        direct.addView(copy);
        root.addView(direct);

        // Accessibility status + disclosure before enabling
        LinearLayout acc = card();
        acc.addView(heading(getString(R.string.accessibility_title)));
        accessibilityStatus = text("", 14, cText, true);
        acc.addView(accessibilityStatus);
        Button accBtn = button(getString(R.string.accessibility_open),
                cOffBg, cOffText, 48);
        accBtn.setOnClickListener(v -> {
            if (DnsController.isAccessibilityOn(this)) {
                DnsController.openAccessibilitySettings(this);
            } else {
                showAccessibilityDisclosure();
            }
        });
        acc.addView(accBtn);
        Button reset = button(getString(R.string.reset_stuck),
                cOffBg, cOffText, 48);
        reset.setOnClickListener(v -> { DnsAction.clearStuck(this); refreshStatus(); });
        acc.addView(reset);
        Button debug = button(getString(R.string.copy_debug),
                cOffBg, cOffText, 48);
        debug.setOnClickListener(v -> {
            ClipboardManager cm = (ClipboardManager)
                    getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(ClipData.newPlainText(
                        "debug", DebugLog.report(this)));
                Toast.makeText(this, R.string.debug_copied,
                        Toast.LENGTH_LONG).show();
            }
        });
        acc.addView(debug);
        root.addView(acc);

        // Widget help
        LinearLayout widgetHelp = card();
        widgetHelp.addView(heading(getString(R.string.widget_help_title)));
        TextView widgetText = text(getString(R.string.widget_help),
                14, cText, false);
        widgetText.setLineSpacing(0, 1.25f);
        widgetHelp.addView(widgetText);
        root.addView(widgetHelp);

        // Manual steps fallback
        LinearLayout manual = card();
        manual.addView(heading(getString(R.string.manual_title)));
        manualSteps = text("", 14, cText, false);
        manualSteps.setLineSpacing(0, 1.25f);
        manual.addView(manualSteps);
        Button openSettings = button(
                getString(R.string.manual_open_settings),
                cOffBg, cOffText, 48);
        openSettings.setOnClickListener(v ->
                DnsController.openPrivateDnsSettings(this));
        manual.addView(openSettings);
        root.addView(manual);

        // Version (from PackageInfo) + update check
        TextView version = text(getString(R.string.version_label,
                Updater.currentVersionName(this)), 13, cSecondary, false);
        version.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams verLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        verLp.setMargins(0, dp(16), 0, dp(4));
        version.setLayoutParams(verLp);
        root.addView(version);
        Button update = button(getString(R.string.check_update),
                cOnBg, cOnText, 52);
        update.setOnClickListener(v -> Updater.check(this, true));
        root.addView(update);

        setContentView(scroll);
        refreshProfileSelection();
        refreshStatus();
    }

    private void showAccessibilityDisclosure() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.accessibility_disclosure_title)
                .setMessage(R.string.accessibility_disclosure)
                .setPositiveButton(R.string.accessibility_enable, (d, w) ->
                        DnsController.openAccessibilitySettings(this))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void refreshProfileSelection() {
        int selected = Prefs.profile(this);
        String[] names = getResources().getStringArray(R.array.profile_names);
        for (int i = 0; i < profileRows.size(); i++) {
            boolean isSelected = i == selected;
            profileRows.get(i).setBackground(isSelected
                    ? flat(cBg, cOnBg, 2)
                    : flat(cCard, cBorder, 1));
            profileRadios.get(i).setText(isSelected ? "●" : "○");
            profileRadios.get(i).setTextColor(isSelected ? cOnBg : cSecondary);
            profileRows.get(i).setContentDescription(getString(
                    isSelected ? R.string.profile_selected_desc
                               : R.string.profile_desc,
                    names[i], DnsProfiles.host(i)));
        }
        if (manualSteps != null) {
            manualSteps.setText(getString(R.string.manual_steps_on,
                    Prefs.host(this)));
        }
    }

    private void refreshStatus() {
        if (statusValue == null) return;
        DnsState state = DnsController.readState(this);
        statusValue.setText(DnsController.statusText(this, state));
        statusDetail.setText(
                getString(R.string.status_profile, Prefs.profileName(this))
                + "\n" + getString(R.string.status_host, Prefs.host(this)));
        directStatus.setText(DnsController.hasDirectPermission(this)
                ? R.string.direct_ready : R.string.direct_not_ready);
        accessibilityStatus.setText(!DnsController.isAccessibilityOn(this)
                ? getString(R.string.accessibility_off)
                : DnsController.isAccessibilityRunning()
                    ? getString(R.string.accessibility_running)
                    : getString(R.string.accessibility_not_running));
        refreshProfileSelection();
        DnsWidget.updateAll(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Theme may have been changed; rebuild if it no longer matches.
        if (Prefs.isLightTheme(this) != light) {
            recreate();
            return;
        }
        refreshStatus();
    }
}
