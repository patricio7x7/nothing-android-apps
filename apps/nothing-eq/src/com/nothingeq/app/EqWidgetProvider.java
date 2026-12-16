package com.nothingeq.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.media.audiofx.Equalizer;
import android.os.Build;
import android.widget.RemoteViews;

import java.util.Locale;

public class EqWidgetProvider extends AppWidgetProvider {

    public static final String ACTION_TOGGLE_POWER = "com.nothingeq.app.WIDGET_TOGGLE_POWER";
    public static final String ACTION_SELECT_PRESET = "com.nothingeq.app.WIDGET_SELECT_PRESET";
    public static final String ACTION_ADJUST_BASS = "com.nothingeq.app.WIDGET_ADJUST_BASS";
    public static final String ACTION_ADJUST_LOUDNESS = "com.nothingeq.app.WIDGET_ADJUST_LOUDNESS";

    private static final String EXTRA_PRESET = "preset";
    private static final String EXTRA_DELTA = "delta";

    private static final String[] PRESET_NAMES = {
            "Flat", "Nothing Crisp", "Bass Boost", "Vocal", "Treble", "Electronic"
    };
    private static final int[] PRESET_VIEW_IDS = {
            R.id.preset_flat,
            R.id.preset_crisp,
            R.id.preset_bass,
            R.id.preset_vocal,
            R.id.preset_treble,
            R.id.preset_electronic
    };

    public static void notifyWidgetChanged(Context context) {
        AppWidgetManager mgr = AppWidgetManager.getInstance(context);
        if (mgr == null) return;
        ComponentName cn = new ComponentName(context, EqWidgetProvider.class);
        int[] ids = mgr.getAppWidgetIds(cn);
        if (ids != null && ids.length > 0) {
            for (int id : ids) {
                updateAppWidget(context, mgr, id);
            }
        }
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        for (int appWidgetId : appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId);
        }
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        super.onReceive(context, intent);
        if (intent == null || intent.getAction() == null) return;
        String action = intent.getAction();

        if (ACTION_TOGGLE_POWER.equals(action)) {
            boolean next = !EqPrefs.isEnabled(context);
            EqPrefs.setEnabled(context, next);
            if (next) {
                startEqService(context);
            } else {
                stopEqService(context);
            }
            notifyWidgetChanged(context);
            broadcastStatusChanged(context);
        } else if (ACTION_SELECT_PRESET.equals(action)) {
            String preset = intent.getStringExtra(EXTRA_PRESET);
            if (preset != null) {
                applyPreset(context, preset);
                EqPrefs.setEnabled(context, true);
                startEqService(context);
                notifyWidgetChanged(context);
                broadcastStatusChanged(context);
            }
        } else if (ACTION_ADJUST_BASS.equals(action)) {
            int delta = intent.getIntExtra(EXTRA_DELTA, 0);
            int next = Math.max(0, Math.min(1000, EqPrefs.getBassBoost(context) + delta));
            EqPrefs.setBassBoost(context, next);
            if (EqPrefs.isEnabled(context)) {
                startEqService(context);
            }
            notifyWidgetChanged(context);
            broadcastStatusChanged(context);
        } else if (ACTION_ADJUST_LOUDNESS.equals(action)) {
            int delta = intent.getIntExtra(EXTRA_DELTA, 0);
            int next = Math.max(0, Math.min(1500, EqPrefs.getLoudness(context) + delta));
            EqPrefs.setLoudness(context, next);
            if (EqPrefs.isEnabled(context)) {
                startEqService(context);
            }
            notifyWidgetChanged(context);
            broadcastStatusChanged(context);
        } else if (EqService.ACTION_STATUS_CHANGED.equals(action)) {
            notifyWidgetChanged(context);
        }
    }

    private static void applyPreset(Context context, String preset) {
        int numBands = 5;
        short minMb = -1500;
        short maxMb = 1500;
        Equalizer eq = null;
        try {
            eq = new Equalizer(0, 0);
            short bands = eq.getNumberOfBands();
            if (bands > 0) {
                numBands = bands;
                short[] range = eq.getBandLevelRange();
                minMb = range[0];
                maxMb = range[1];
            }
        } catch (Exception ignored) {
        } finally {
            if (eq != null) {
                try {
                    eq.release();
                } catch (Exception ignored) {}
            }
        }
        EqPrefs.applyPresetValues(context, preset, numBands, minMb, maxMb);
    }

    private static void startEqService(Context context) {
        Intent serviceIntent = new Intent(context, EqService.class);
        serviceIntent.setAction(EqService.ACTION_APPLY_SETTINGS);
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                context.startForegroundService(serviceIntent);
            } else {
                context.startService(serviceIntent);
            }
        } catch (Exception ignored) {}
    }

    private static void stopEqService(Context context) {
        try {
            context.stopService(new Intent(context, EqService.class));
        } catch (Exception ignored) {}
    }

    private static void broadcastStatusChanged(Context context) {
        Intent statusIntent = new Intent(EqService.ACTION_STATUS_CHANGED);
        statusIntent.setPackage(context.getPackageName());
        context.sendBroadcast(statusIntent);
    }

    private static void updateAppWidget(Context context, AppWidgetManager mgr, int appWidgetId) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_eq);

        boolean enabled = EqPrefs.isEnabled(context);
        String preset = EqPrefs.getPreset(context);
        int bass = EqPrefs.getBassBoost(context);
        int loudness = EqPrefs.getLoudness(context);

        // Power button & subtitle
        views.setTextViewText(R.id.widget_power_btn, enabled ? "ON" : "OFF");
        views.setInt(R.id.widget_power_btn, "setBackgroundResource",
                enabled ? R.drawable.bg_pill_active : R.drawable.bg_pill_inactive);

        String stateText = enabled ? "ACTIVE" : "STANDBY";
        views.setTextViewText(R.id.widget_subtitle,
                stateText + " • " + preset.toUpperCase(Locale.US));
        views.setTextColor(R.id.widget_subtitle,
                context.getColor(enabled ? R.color.nothing_red : R.color.text_secondary));

        // Preset buttons
        for (int i = 0; i < PRESET_NAMES.length; i++) {
            boolean active = PRESET_NAMES[i].equals(preset);
            views.setInt(PRESET_VIEW_IDS[i], "setBackgroundResource",
                    active ? R.drawable.bg_pill_active : R.drawable.bg_pill_inactive);

            Intent presetIntent = new Intent(context, EqWidgetProvider.class);
            presetIntent.setAction(ACTION_SELECT_PRESET);
            presetIntent.putExtra(EXTRA_PRESET, PRESET_NAMES[i]);
            PendingIntent presetPi = PendingIntent.getBroadcast(
                    context, 20 + i, presetIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            views.setOnClickPendingIntent(PRESET_VIEW_IDS[i], presetPi);
        }

        // Bass & Loudness labels
        views.setTextViewText(R.id.widget_bass_label, "BASS " + (bass / 10) + "%");
        views.setTextViewText(R.id.widget_loud_label,
                String.format(Locale.US, "LOUD %.1fdB", loudness / 100f));

        // Open app click
        Intent openIntent = new Intent(context, MainActivity.class);
        PendingIntent openPi = PendingIntent.getActivity(
                context, 10, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_open_app, openPi);

        // Power toggle click
        Intent powerIntent = new Intent(context, EqWidgetProvider.class);
        powerIntent.setAction(ACTION_TOGGLE_POWER);
        PendingIntent powerPi = PendingIntent.getBroadcast(
                context, 11, powerIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_power_btn, powerPi);

        // Bass steppers
        views.setOnClickPendingIntent(R.id.widget_bass_down,
                makeAdjustPendingIntent(context, ACTION_ADJUST_BASS, -200, 30));
        views.setOnClickPendingIntent(R.id.widget_bass_up,
                makeAdjustPendingIntent(context, ACTION_ADJUST_BASS, 200, 31));

        // Loudness steppers
        views.setOnClickPendingIntent(R.id.widget_loud_down,
                makeAdjustPendingIntent(context, ACTION_ADJUST_LOUDNESS, -300, 32));
        views.setOnClickPendingIntent(R.id.widget_loud_up,
                makeAdjustPendingIntent(context, ACTION_ADJUST_LOUDNESS, 300, 33));

        mgr.updateAppWidget(appWidgetId, views);
    }

    private static PendingIntent makeAdjustPendingIntent(
            Context context, String action, int delta, int requestCode) {
        Intent intent = new Intent(context, EqWidgetProvider.class);
        intent.setAction(action);
        intent.putExtra(EXTRA_DELTA, delta);
        return PendingIntent.getBroadcast(
                context, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }
}
