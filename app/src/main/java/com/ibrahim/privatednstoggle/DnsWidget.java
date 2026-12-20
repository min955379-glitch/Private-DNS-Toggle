package com.ibrahim.privatednstoggle;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.RemoteViews;

/** Home-screen widget: shows the real Private DNS state, matches the
 *  saved app theme (separate dark/light layouts), big ON/OFF buttons. */
public class DnsWidget extends AppWidgetProvider {

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) update(c, m, id);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m,
                                          int id, Bundle opts) {
        update(c, m, id);
    }

    /** Refresh every placed widget (state, profile or theme changed). */
    public static void updateAll(Context c) {
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            int[] ids = m.getAppWidgetIds(
                    new ComponentName(c, DnsWidget.class));
            for (int id : ids) update(c, m, id);
        } catch (Exception ignored) {}
    }

    static void update(Context c, AppWidgetManager m, int id) {
        int layout = Prefs.isLightTheme(c)
                ? R.layout.widget_layout_light
                : R.layout.widget_layout_dark;
        RemoteViews v = new RemoteViews(c.getPackageName(), layout);
        DnsState state = DnsController.readState(c);
        String status = c.getString(R.string.widget_label) + ": "
                + DnsController.statusText(c, state);
        v.setTextViewText(R.id.widget_status, status);
        v.setContentDescription(R.id.widget_status, status);
        v.setOnClickPendingIntent(R.id.widget_on, pendingIntent(c, true));
        v.setOnClickPendingIntent(R.id.widget_off, pendingIntent(c, false));
        m.updateAppWidget(id, v);
    }

    static PendingIntent pendingIntent(Context c, boolean on) {
        Intent i = new Intent(c, ToggleActivity.class);
        i.setAction(on ? "com.ibrahim.privatednstoggle.DNS_ON"
                       : "com.ibrahim.privatednstoggle.DNS_OFF");
        i.setData(Uri.parse(on ? "privatedns://on" : "privatedns://off"));
        i.putExtra("on", on);
        i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        return PendingIntent.getActivity(c, on ? 101 : 102, i,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | PendingIntent.FLAG_IMMUTABLE);
    }
}
