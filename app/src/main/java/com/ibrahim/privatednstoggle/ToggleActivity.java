package com.ibrahim.privatednstoggle;

import android.app.Activity;
import android.os.Bundle;

/** Invisible entry point for widget ON/OFF taps. Finishes immediately
 *  unless the manual-fallback dialog needs to stay on screen. */
public class ToggleActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        boolean on = getIntent().getBooleanExtra("on", true);
        DnsAction.Result result = DnsAction.start(this, on);
        if (result != DnsAction.Result.FALLBACK_MANUAL) finish();
        // FALLBACK_MANUAL: DnsAction's dialog finishes this activity.
    }
}
