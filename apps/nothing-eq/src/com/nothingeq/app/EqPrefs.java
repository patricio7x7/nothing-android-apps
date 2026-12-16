package com.nothingeq.app;

import android.content.Context;
import android.content.SharedPreferences;

public final class EqPrefs {
    public static final int PRESET_COUNT = 6;

    private static final String PREFS_NAME = "nothing_eq_prefs";
    private static final String KEY_ENABLED = "eq_enabled";
    private static final String KEY_BASS = "bass_boost";
    private static final String KEY_LOUDNESS = "loudness_gain";
    private static final String KEY_PRESET = "preset_name";
    private static final String KEY_PRESET_SLOT = "preset_slot";
    private static final String KEY_BAND_PREFIX = "band_";

    private static final String KEY_NUM_BANDS = "eq_num_bands";
    private static final String KEY_MIN_MB = "eq_min_mb";
    private static final String KEY_MAX_MB = "eq_max_mb";
    private static final String KEY_FREQ_PREFIX = "eq_freq_";

    private static final String KEY_SLOT_TITLE = "slot_title_";
    private static final String KEY_SLOT_CUSTOM = "slot_custom_";
    private static final String KEY_SLOT_BAND = "slot_band_";
    private static final String KEY_SLOT_BASS = "slot_bass_";
    private static final String KEY_SLOT_LOUDNESS = "slot_loud_";

    private static final String[] DEFAULT_TITLES = {
            "Flat", "Nothing Crisp", "Bass Boost", "Vocal", "Treble", "Electronic"
    };

    private static final float[][] DEFAULT_CURVES = {
            {0.0f, 0.0f, 0.0f, 0.0f, 0.0f},
            {0.25f, 0.05f, 0.10f, 0.35f, 0.45f},
            {0.65f, 0.40f, 0.05f, 0.0f, 0.10f},
            {-0.20f, 0.0f, 0.40f, 0.35f, 0.10f},
            {0.0f, 0.0f, 0.10f, 0.40f, 0.65f},
            {0.55f, 0.25f, -0.10f, 0.25f, 0.50f}
    };

    private static final int[] DEFAULT_FREQS_MHZ = {
            60000, 230000, 910000, 3600000, 14000000
    };

    private EqPrefs() {}

    public static SharedPreferences get(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static boolean isEnabled(Context context) {
        return get(context).getBoolean(KEY_ENABLED, false);
    }

    public static void setEnabled(Context context, boolean enabled) {
        get(context).edit().putBoolean(KEY_ENABLED, enabled).apply();
    }

    public static int getBandLevel(Context context, int bandIndex) {
        return get(context).getInt(KEY_BAND_PREFIX + bandIndex, 0);
    }

    public static void setBandLevel(Context context, int bandIndex, int millibels) {
        get(context).edit().putInt(KEY_BAND_PREFIX + bandIndex, millibels).apply();
    }

    public static int getBassBoost(Context context) {
        return get(context).getInt(KEY_BASS, 0);
    }

    public static void setBassBoost(Context context, int strength) {
        get(context).edit().putInt(KEY_BASS, strength).apply();
    }

    public static int getLoudness(Context context) {
        return get(context).getInt(KEY_LOUDNESS, 0);
    }

    public static void setLoudness(Context context, int millibels) {
        get(context).edit().putInt(KEY_LOUDNESS, millibels).apply();
    }

    public static String getPreset(Context context) {
        return get(context).getString(KEY_PRESET, DEFAULT_TITLES[0]);
    }

    public static void setPreset(Context context, String preset) {
        get(context).edit().putString(KEY_PRESET, preset).apply();
    }

    public static int getActivePresetSlot(Context context) {
        SharedPreferences prefs = get(context);
        if (prefs.contains(KEY_PRESET_SLOT)) {
            return prefs.getInt(KEY_PRESET_SLOT, 0);
        }
        String current = getPreset(context);
        if ("Custom".equals(current)) return -1;
        for (int i = 0; i < PRESET_COUNT; i++) {
            if (getPresetTitle(context, i).equals(current)) return i;
        }
        return -1;
    }

    public static void setCustomActive(Context context) {
        get(context).edit()
                .putString(KEY_PRESET, "Custom")
                .putInt(KEY_PRESET_SLOT, -1)
                .apply();
    }

    public static String getPresetTitle(Context context, int slot) {
        if (slot < 0 || slot >= PRESET_COUNT) return "Custom";
        return get(context).getString(KEY_SLOT_TITLE + slot, DEFAULT_TITLES[slot]);
    }

    public static String getDefaultPresetTitle(int slot) {
        if (slot < 0 || slot >= PRESET_COUNT) return "Custom";
        return DEFAULT_TITLES[slot];
    }

    public static boolean isSlotCustomized(Context context, int slot) {
        if (slot < 0 || slot >= PRESET_COUNT) return false;
        SharedPreferences prefs = get(context);
        return prefs.getBoolean(KEY_SLOT_CUSTOM + slot, false)
                || prefs.contains(KEY_SLOT_TITLE + slot);
    }

    public static void saveEqMetadata(Context context, int numBands, short minMb, short maxMb, int[] freqsMhz) {
        SharedPreferences.Editor editor = get(context).edit();
        editor.putInt(KEY_NUM_BANDS, numBands);
        editor.putInt(KEY_MIN_MB, minMb);
        editor.putInt(KEY_MAX_MB, maxMb);
        if (freqsMhz != null) {
            for (int i = 0; i < freqsMhz.length; i++) {
                editor.putInt(KEY_FREQ_PREFIX + i, freqsMhz[i]);
            }
        }
        editor.apply();
    }

    public static int getNumBands(Context context) {
        return get(context).getInt(KEY_NUM_BANDS, 5);
    }

    public static short getMinMb(Context context) {
        return (short) get(context).getInt(KEY_MIN_MB, -1500);
    }

    public static short getMaxMb(Context context) {
        return (short) get(context).getInt(KEY_MAX_MB, 1500);
    }

    public static int getBandFreqMhz(Context context, int bandIndex) {
        int fallback = bandIndex < DEFAULT_FREQS_MHZ.length
                ? DEFAULT_FREQS_MHZ[bandIndex] : 1000000;
        return get(context).getInt(KEY_FREQ_PREFIX + bandIndex, fallback);
    }

    public static void saveCurrentToPresetSlot(
            Context context, int slot, String newTitle, int numBands, boolean overwriteSliders) {
        if (slot < 0 || slot >= PRESET_COUNT) return;
        String cleanTitle = (newTitle == null || newTitle.trim().isEmpty())
                ? DEFAULT_TITLES[slot] : newTitle.trim();

        SharedPreferences prefs = get(context);
        SharedPreferences.Editor editor = prefs.edit();
        editor.putString(KEY_SLOT_TITLE + slot, cleanTitle);

        if (overwriteSliders) {
            editor.putBoolean(KEY_SLOT_CUSTOM + slot, true);
            for (int i = 0; i < numBands; i++) {
                editor.putInt(KEY_SLOT_BAND + slot + "_" + i, getBandLevel(context, i));
            }
            editor.putInt(KEY_SLOT_BASS + slot, getBassBoost(context));
            editor.putInt(KEY_SLOT_LOUDNESS + slot, getLoudness(context));
            editor.putInt(KEY_PRESET_SLOT, slot);
            editor.putString(KEY_PRESET, cleanTitle);
        } else if (getActivePresetSlot(context) == slot) {
            editor.putString(KEY_PRESET, cleanTitle);
        }
        editor.apply();
    }

    public static void resetPresetSlot(Context context, int slot, int numBands) {
        if (slot < 0 || slot >= PRESET_COUNT) return;
        SharedPreferences.Editor editor = get(context).edit();
        editor.remove(KEY_SLOT_TITLE + slot);
        editor.remove(KEY_SLOT_CUSTOM + slot);
        for (int i = 0; i < Math.max(numBands, 10); i++) {
            editor.remove(KEY_SLOT_BAND + slot + "_" + i);
        }
        editor.remove(KEY_SLOT_BASS + slot);
        editor.remove(KEY_SLOT_LOUDNESS + slot);
        if (getActivePresetSlot(context) == slot) {
            editor.putString(KEY_PRESET, DEFAULT_TITLES[slot]);
        }
        editor.apply();
    }

    public static void applyPresetSlot(
            Context context, int slot, int numBands, short minMb, short maxMb) {
        if (slot < 0 || slot >= PRESET_COUNT) return;
        SharedPreferences prefs = get(context);
        SharedPreferences.Editor editor = prefs.edit();
        String title = getPresetTitle(context, slot);
        editor.putString(KEY_PRESET, title);
        editor.putInt(KEY_PRESET_SLOT, slot);

        if (prefs.getBoolean(KEY_SLOT_CUSTOM + slot, false)) {
            for (int i = 0; i < numBands; i++) {
                int mb = prefs.getInt(KEY_SLOT_BAND + slot + "_" + i, 0);
                int clamped = Math.max(minMb, Math.min(maxMb, mb));
                editor.putInt(KEY_BAND_PREFIX + i, clamped);
            }
            editor.putInt(KEY_BASS, prefs.getInt(KEY_SLOT_BASS + slot, 0));
            editor.putInt(KEY_LOUDNESS, prefs.getInt(KEY_SLOT_LOUDNESS + slot, 0));
        } else {
            float[] curve = DEFAULT_CURVES[slot];
            for (int i = 0; i < numBands; i++) {
                float pos = (numBands <= 1) ? 0f : (float) i / (numBands - 1) * (curve.length - 1);
                int idx0 = (int) Math.floor(pos);
                int idx1 = Math.min(idx0 + 1, curve.length - 1);
                float frac = pos - idx0;
                float norm = curve[idx0] * (1f - frac) + curve[idx1] * frac;
                int mb = Math.round(norm >= 0 ? norm * maxMb : (-norm) * minMb);
                editor.putInt(KEY_BAND_PREFIX + i, mb);
            }
        }
        editor.apply();
    }
}
