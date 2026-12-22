package com.ibrahim.privatednstoggle;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

/** A separate, compact one-button widget; existing widget IDs are unchanged. */
public class SmallDnsWidget extends AppWidgetProvider {
    @Override public void onUpdate(Context c, AppWidgetManager manager, int[] ids) {
        for (int id : ids) updateOne(c, manager, id);
    }
    static void updateOne(Context c, AppWidgetManager manager, int id) {
        boolean light = Prefs.isLightTheme(c);
        DnsState state = DnsController.readState(c);
        RemoteViews views = new RemoteViews(c.getPackageName(),
                light ? R.layout.widget_small_light : R.layout.widget_small_dark);
        views.setTextViewText(R.id.small_toggle, c.getString(state.isOn()
                ? R.string.widget_small_on : state.isAutomatic()
                ? R.string.widget_small_auto : state.isOff()
                ? R.string.widget_status_off : R.string.widget_small_unknown));
        views.setInt(R.id.small_toggle, "setBackgroundResource", state.isOn()
                ? (light ? R.drawable.widget_active_light : R.drawable.widget_active_dark)
                : (light ? R.drawable.widget_idle_light : R.drawable.widget_idle_dark));
        views.setTextColor(R.id.small_toggle, c.getColor(state.isOn()
                ? (light ? R.color.light_on_text : R.color.dark_on_text)
                : (light ? R.color.light_text : R.color.dark_text)));
        Intent intent = new Intent(c, WidgetToggleReceiver.class);
        intent.putExtra(WidgetToggleReceiver.EXTRA_TARGET, Prefs.targetToString(
                state.isOn() ? DnsState.Target.OFF : DnsState.Target.ON));
        views.setOnClickPendingIntent(R.id.small_toggle, PendingIntent.getBroadcast(c, 5, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        manager.updateAppWidget(id, views);
    }
}
