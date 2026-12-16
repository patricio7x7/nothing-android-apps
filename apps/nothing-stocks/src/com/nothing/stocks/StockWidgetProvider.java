package com.nothing.stocks;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.widget.RemoteViews;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class StockWidgetProvider extends AppWidgetProvider {
    public static final String ACTION_REFRESH = "com.nothing.stocks.ACTION_REFRESH";
    public static final String ACTION_DATA_UPDATED = "com.nothing.stocks.ACTION_DATA_UPDATED";

    public static void notifyWidgetDataChanged(Context context) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(context);
        ComponentName cn = new ComponentName(context, StockWidgetProvider.class);
        int[] ids = mgr.getAppWidgetIds(cn);
        if (ids != null && ids.length > 0) {
            for (int id : ids) {
                updateAppWidget(context, mgr, id);
            }
            mgr.notifyAppWidgetViewDataChanged(ids, R.id.widget_list);
        }
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        for (int appWidgetId : appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId);
        }
        appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetIds, R.id.widget_list);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        String action = intent.getAction();
        if (ACTION_REFRESH.equals(action)) {
            final PendingResult pendingResult = goAsync();
            new Thread(() -> {
                try {
                    WatchlistStore store = new WatchlistStore(context);
                    WatchlistStore.Watchlist wl = store.getWidgetWatchlist();
                    StockFetcher.fetchAll(wl.tickers, store);
                    notifyWidgetDataChanged(context);
                } finally {
                    pendingResult.finish();
                }
            }).start();
        } else if (ACTION_DATA_UPDATED.equals(action)) {
            notifyWidgetDataChanged(context);
        }
    }

    private static void updateAppWidget(Context context, AppWidgetManager mgr, int appWidgetId) {
        WatchlistStore store = new WatchlistStore(context);
        WatchlistStore.Watchlist wl = store.getWidgetWatchlist();

        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_stocks);
        views.setTextViewText(R.id.widget_title, wl.name.toUpperCase(Locale.US));

        long lastUpdated = store.getLastUpdated();
        if (lastUpdated > 0) {
            String timeStr = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(lastUpdated));
            views.setTextViewText(R.id.widget_updated, "Updated " + timeStr);
        } else {
            views.setTextViewText(R.id.widget_updated, "Tap ↻ to update");
        }

        // Adapter for ListView
        Intent svcIntent = new Intent(context, StockWidgetService.class);
        svcIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
        svcIntent.setData(Uri.parse(svcIntent.toUri(Intent.URI_INTENT_SCHEME)));
        views.setRemoteAdapter(R.id.widget_list, svcIntent);
        views.setEmptyView(R.id.widget_list, R.id.widget_empty);

        // Refresh button PendingIntent
        Intent refreshIntent = new Intent(context, StockWidgetProvider.class);
        refreshIntent.setAction(ACTION_REFRESH);
        PendingIntent refreshPi = PendingIntent.getBroadcast(
                context, 0, refreshIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_refresh_btn, refreshPi);

        // Open app PendingIntent
        Intent appIntent = new Intent(context, MainActivity.class);
        PendingIntent appPi = PendingIntent.getActivity(
                context, 0, appIntent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_edit_btn, appPi);
        views.setOnClickPendingIntent(R.id.widget_title, appPi);
        views.setPendingIntentTemplate(R.id.widget_list, appPi);

        mgr.updateAppWidget(appWidgetId, views);
    }
}
