package com.ibrahim.privatednstoggle;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

/** Home-screen widget showing the real Private DNS state with ON and OFF
 *  buttons (48dp touch targets) matching the saved theme. */
public class DnsWidget extends AppWidgetProvider {

    @Override
    public void onUpdate(Context context, AppWidgetManager mgr, int[] ids) {
        for (int id : ids) updateOne(context, mgr, id);
    }

    public static void updateAll(Context context) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(context);
        int[] ids = mgr.getAppWidgetIds(
                new ComponentName(context, DnsWidget.class));
        for (int id : ids) updateOne(context, mgr, id);
    }

    static void updateOne(Context c, AppWidgetManager mgr, int id) {
        int layout = Prefs.isLightTheme(c)
                ? R.layout.widget_layout_light
                : R.layout.widget_layout_dark;
        RemoteViews rv = new RemoteViews(c.getPackageName(), layout);

        DnsState state = DnsController.readState(c);
        rv.setTextViewText(R.id.widget_status, statusText(c, state));

        rv.setOnClickPendingIntent(R.id.widget_on,
                toggleIntent(c, DnsState.Target.ON, 1));
        rv.setOnClickPendingIntent(R.id.widget_off,
                toggleIntent(c, DnsState.Target.OFF, 2));
        rv.setOnClickPendingIntent(R.id.widget_status,
                mainIntent(c));

        mgr.updateAppWidget(id, rv);
    }

    /** Show the provider actually configured in Android, not an un-applied choice. */
    private static String statusText(Context c, DnsState state) {
        if (!DnsController.isSupported()) return c.getString(R.string.status_unsupported);
        if (state.isOff()) return c.getString(R.string.widget_status_off);
        if (state.isOn()) {
            String name = WidgetStatus.activeProviderName(state,
                    c.getResources().getStringArray(R.array.profile_names),
                    c.getString(R.string.other_dns_provider));
            return c.getString(R.string.status_on, name);
        }
        if (state.mode == DnsState.Mode.UNKNOWN) {
            return c.getString(R.string.status_unknown, "?");
        }
        return DnsController.statusText(c, state);
    }

    private static PendingIntent toggleIntent(Context c, DnsState.Target target, int req) {
        Intent i = new Intent(c, WidgetToggleReceiver.class);
        i.putExtra(WidgetToggleReceiver.EXTRA_TARGET, Prefs.targetToString(target));
        return PendingIntent.getBroadcast(c, req, i,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | PendingIntent.FLAG_IMMUTABLE);
    }

    private static PendingIntent mainIntent(Context c) {
        Intent i = new Intent(c, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        return PendingIntent.getActivity(c, 3, i,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | PendingIntent.FLAG_IMMUTABLE);
    }
}
