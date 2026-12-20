package com.ibrahim.privatednstoggle;

import android.app.Activity;
import android.os.Bundle;

/** Translucent trampoline launched by the widget buttons. Keeps manual
 *  guidance dialog alive until the user dismisses it or opens Settings. */
public class ToggleActivity extends Activity {
    public static final String EXTRA_ON = "on";
    public static final String EXTRA_TARGET = "target";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        DnsState.Target target = Prefs.parsePendingTarget(
                getIntent().getStringExtra(EXTRA_TARGET));
        if (target == null) {
            boolean on = getIntent().getBooleanExtra(EXTRA_ON, true);
            target = on ? DnsState.Target.ON : DnsState.Target.OFF;
        }
        DnsAction.Result r = DnsAction.start(this, target);
        if (r != DnsAction.Result.FALLBACK_MANUAL) {
            finish();
        }
    }
}
