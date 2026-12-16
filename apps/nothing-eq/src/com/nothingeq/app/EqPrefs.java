package com.nothingeq.app;

import android.content.Context;
import android.content.SharedPreferences;

public final class EqPrefs {
    private static final String PREFS_NAME = "nothing_eq_prefs";
    private static final String KEY_ENABLED = "eq_enabled";
    private static final String KEY_BASS = "bass_boost";
    private static final String KEY_LOUDNESS = "loudness_gain";
    private static final String KEY_PRESET = "preset_name";
    private static final String KEY_BAND_PREFIX = "band_";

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
        return get(context).getString(KEY_PRESET, "Flat");
    }

    public static void setPreset(Context context, String preset) {
        get(context).edit().putString(KEY_PRESET, preset).apply();
    }

    public static void applyPresetValues(Context context, String preset, int numBands, short minMb, short maxMb) {
        // Normalized curves (-1.0 to +1.0) mapped to 5-band or N-band range
        float[] curve;
        switch (preset) {
            case "Nothing Crisp":
                curve = new float[]{0.25f, 0.05f, 0.10f, 0.35f, 0.45f};
                break;
            case "Bass Boost":
                curve = new float[]{0.65f, 0.40f, 0.05f, 0.0f, 0.10f};
                break;
            case "Vocal":
                curve = new float[]{-0.20f, 0.0f, 0.40f, 0.35f, 0.10f};
                break;
            case "Treble":
                curve = new float[]{0.0f, 0.0f, 0.10f, 0.40f, 0.65f};
                break;
            case "Electronic":
                curve = new float[]{0.55f, 0.25f, -0.10f, 0.25f, 0.50f};
                break;
            case "Flat":
            default:
                curve = new float[]{0.0f, 0.0f, 0.0f, 0.0f, 0.0f};
                break;
        }

        SharedPreferences.Editor editor = get(context).edit();
        editor.putString(KEY_PRESET, preset);
        for (int i = 0; i < numBands; i++) {
            float pos = (numBands <= 1) ? 0f : (float) i / (numBands - 1) * (curve.length - 1);
            int idx0 = (int) Math.floor(pos);
            int idx1 = Math.min(idx0 + 1, curve.length - 1);
            float frac = pos - idx0;
            float norm = curve[idx0] * (1f - frac) + curve[idx1] * frac;
            int mb = Math.round(norm >= 0 ? norm * maxMb : (-norm) * minMb);
            editor.putInt(KEY_BAND_PREFIX + i, mb);
        }
        editor.apply();
    }
}
