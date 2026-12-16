package com.nothingeq.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.media.audiofx.Equalizer;
import android.os.Build;
import android.view.View;
import android.widget.RemoteViews;

import java.util.Locale;

public class EqWidgetProvider extends AppWidgetProvider {

    public static final String ACTION_TOGGLE_POWER = "com.nothingeq.app.WIDGET_TOGGLE_POWER";
    public static final String ACTION_SELECT_PRESET = "com.nothingeq.app.WIDGET_SELECT_PRESET";
    public static final String ACTION_ADJUST_BAND = "com.nothingeq.app.WIDGET_ADJUST_BAND";
    public static final String ACTION_ADJUST_BASS = "com.nothingeq.app.WIDGET_ADJUST_BASS";
    public static final String ACTION_ADJUST_LOUDNESS = "com.nothingeq.app.WIDGET_ADJUST_LOUDNESS";

    private static final String EXTRA_SLOT = "slot";
    private static final String EXTRA_BAND_INDEX = "band_index";
    private static final String EXTRA_DELTA = "delta";

    private static final int[] PRESET_VIEW_IDS = {
            R.id.preset_slot_0,
            R.id.preset_slot_1,
            R.id.preset_slot_2,
            R.id.preset_slot_3,
            R.id.preset_slot_4,
            R.id.preset_slot_5
    };

    private static final int[] BAND_ROW_IDS = {
            R.id.band_row_0, R.id.band_row_1, R.id.band_row_2, R.id.band_row_3, R.id.band_row_4
    };
    private static final int[] BAND_FREQ_IDS = {
            R.id.band_freq_0, R.id.band_freq_1, R.id.band_freq_2, R.id.band_freq_3, R.id.band_freq_4
    };
    private static final int[] BAND_VAL_IDS = {
            R.id.band_val_0, R.id.band_val_1, R.id.band_val_2, R.id.band_val_3, R.id.band_val_4
    };
    private static final int[] BAND_DOWN_IDS = {
            R.id.band_down_0, R.id.band_down_1, R.id.band_down_2, R.id.band_down_3, R.id.band_down_4
    };
    private static final int[] BAND_UP_IDS = {
            R.id.band_up_0, R.id.band_up_1, R.id.band_up_2, R.id.band_up_3, R.id.band_up_4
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
        ensureMetadataCached(context);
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
            int slot = intent.getIntExtra(EXTRA_SLOT, -1);
            if (slot >= 0 && slot < EqPrefs.PRESET_COUNT) {
                ensureMetadataCached(context);
                EqPrefs.applyPresetSlot(
                        context, slot,
                        EqPrefs.getNumBands(context),
                        EqPrefs.getMinMb(context),
                        EqPrefs.getMaxMb(context));
                EqPrefs.setEnabled(context, true);
                startEqService(context);
                notifyWidgetChanged(context);
                broadcastStatusChanged(context);
            }
        } else if (ACTION_ADJUST_BAND.equals(action)) {
            int bandIdx = intent.getIntExtra(EXTRA_BAND_INDEX, -1);
            int delta = intent.getIntExtra(EXTRA_DELTA, 0);
            if (bandIdx >= 0 && bandIdx < BAND_ROW_IDS.length) {
                short minMb = EqPrefs.getMinMb(context);
                short maxMb = EqPrefs.getMaxMb(context);
                int next = Math.max(minMb, Math.min(maxMb, EqPrefs.getBandLevel(context, bandIdx) + delta));
                EqPrefs.setBandLevel(context, bandIdx, next);
                EqPrefs.setCustomActive(context);
                if (EqPrefs.isEnabled(context)) {
                    startEqService(context);
                }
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

    private static void ensureMetadataCached(Context context) {
        Equalizer eq = null;
        try {
            eq = new Equalizer(0, 0);
            short bands = eq.getNumberOfBands();
            if (bands > 0) {
                short[] range = eq.getBandLevelRange();
                int[] freqs = new int[bands];
                for (short b = 0; b < bands; b++) {
                    freqs[b] = eq.getCenterFreq(b);
                }
                EqPrefs.saveEqMetadata(context, bands, range[0], range[1], freqs);
            }
        } catch (Exception ignored) {
        } finally {
            if (eq != null) {
                try {
                    eq.release();
                } catch (Exception ignored) {}
            }
        }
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
        int activeSlot = EqPrefs.getActivePresetSlot(context);
        int numBands = Math.min(BAND_ROW_IDS.length, EqPrefs.getNumBands(context));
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

        // Preset buttons (dynamic custom titles)
        for (int i = 0; i < EqPrefs.PRESET_COUNT; i++) {
            String title = EqPrefs.getPresetTitle(context, i).toUpperCase(Locale.US);
            views.setTextViewText(PRESET_VIEW_IDS[i], title);
            views.setInt(PRESET_VIEW_IDS[i], "setBackgroundResource",
                    (i == activeSlot) ? R.drawable.bg_pill_active : R.drawable.bg_pill_inactive);

            Intent presetIntent = new Intent(context, EqWidgetProvider.class);
            presetIntent.setAction(ACTION_SELECT_PRESET);
            presetIntent.putExtra(EXTRA_SLOT, i);
            PendingIntent presetPi = PendingIntent.getBroadcast(
                    context, 20 + i, presetIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            views.setOnClickPendingIntent(PRESET_VIEW_IDS[i], presetPi);
        }

        // Band rows
        for (int b = 0; b < BAND_ROW_IDS.length; b++) {
            if (b < numBands) {
                views.setViewVisibility(BAND_ROW_IDS[b], View.VISIBLE);
                int freqMhz = EqPrefs.getBandFreqMhz(context, b);
                int mb = EqPrefs.getBandLevel(context, b);
                views.setTextViewText(BAND_FREQ_IDS[b], formatFreq(freqMhz));
                views.setTextViewText(BAND_VAL_IDS[b], formatDb(mb));

                views.setOnClickPendingIntent(BAND_DOWN_IDS[b],
                        makeBandPendingIntent(context, b, -150, 40 + b * 2));
                views.setOnClickPendingIntent(BAND_UP_IDS[b],
                        makeBandPendingIntent(context, b, 150, 40 + b * 2 + 1));
            } else {
                views.setViewVisibility(BAND_ROW_IDS[b], View.GONE);
            }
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

    private static PendingIntent makeBandPendingIntent(
            Context context, int bandIndex, int delta, int requestCode) {
        Intent intent = new Intent(context, EqWidgetProvider.class);
        intent.setAction(ACTION_ADJUST_BAND);
        intent.putExtra(EXTRA_BAND_INDEX, bandIndex);
        intent.putExtra(EXTRA_DELTA, delta);
        return PendingIntent.getBroadcast(
                context, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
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

    private static String formatFreq(int mHz) {
        int hz = mHz / 1000;
        if (hz >= 1000) {
            return String.format(Locale.US, "%.1f kHz", hz / 1000f);
        }
        return hz + " Hz";
    }

    private static String formatDb(int mb) {
        float db = mb / 100f;
        if (db > 0.05f) return String.format(Locale.US, "+%.1f dB", db);
        return String.format(Locale.US, "%.1f dB", db);
    }
}
