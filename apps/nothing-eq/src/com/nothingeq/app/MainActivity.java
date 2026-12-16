package com.nothingeq.app;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.media.audiofx.Equalizer;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {

    private int numBands = 5;
    private short minLevelMb = -1500;
    private short maxLevelMb = 1500;
    private int[] centerFreqsMhz = {60000, 230000, 910000, 3600000, 14000000};

    private TextView powerButton;
    private TextView statusLabel;
    private final List<TextView> presetViews = new ArrayList<>();
    private final List<SeekBar> bandSeekBars = new ArrayList<>();
    private final List<TextView> bandValueLabels = new ArrayList<>();
    private SeekBar bassSeekBar;
    private TextView bassValueLabel;
    private SeekBar loudnessSeekBar;
    private TextView loudnessValueLabel;
    private boolean updatingUi = false;

    private final BroadcastReceiver statusReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            syncUiFromPrefs();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        probeDeviceEqualizer();
        buildUi();
        syncUiFromPrefs();

        if (EqPrefs.isEnabled(this)) {
            startOrUpdateService();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        IntentFilter filter = new IntentFilter(EqService.ACTION_STATUS_CHANGED);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(statusReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
        } else {
            registerReceiver(statusReceiver, filter);
        }
        syncUiFromPrefs();
    }

    @Override
    protected void onPause() {
        try {
            unregisterReceiver(statusReceiver);
        } catch (Exception ignored) {}
        super.onPause();
    }

    private void probeDeviceEqualizer() {
        Equalizer eq = null;
        try {
            eq = new Equalizer(0, 0);
            short bands = eq.getNumberOfBands();
            if (bands > 0) {
                numBands = bands;
                short[] range = eq.getBandLevelRange();
                minLevelMb = range[0];
                maxLevelMb = range[1];
                centerFreqsMhz = new int[numBands];
                for (short b = 0; b < numBands; b++) {
                    centerFreqsMhz[b] = eq.getCenterFreq(b);
                }
            }
        } catch (Exception ignored) {
            // Fallback to default 5-band metadata
        } finally {
            if (eq != null) {
                try {
                    eq.release();
                } catch (Exception ignored) {}
            }
        }
        EqPrefs.saveEqMetadata(this, numBands, minLevelMb, maxLevelMb, centerFreqsMhz);
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(getColor(R.color.bg_black));
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(28), dp(20), dp(28));
        scroll.addView(root);

        // Header Row
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams headerLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headerLp.bottomMargin = dp(20);
        header.setLayoutParams(headerLp);

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        titleCol.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView title = new TextView(this);
        title.setText("NOTHING EQ");
        title.setTextColor(getColor(R.color.text_primary));
        title.setTextSize(22);
        title.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        title.setLetterSpacing(0.08f);
        titleCol.addView(title);

        statusLabel = new TextView(this);
        statusLabel.setText("STANDBY");
        statusLabel.setTextColor(getColor(R.color.text_secondary));
        statusLabel.setTextSize(11);
        statusLabel.setTypeface(Typeface.MONOSPACE);
        statusLabel.setPadding(0, dp(4), 0, 0);
        titleCol.addView(statusLabel);

        header.addView(titleCol);

        powerButton = new TextView(this);
        powerButton.setText("OFF");
        powerButton.setTextColor(getColor(R.color.text_primary));
        powerButton.setTextSize(13);
        powerButton.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        powerButton.setPadding(dp(20), dp(10), dp(20), dp(10));
        powerButton.setBackgroundResource(R.drawable.bg_pill_inactive);
        powerButton.setOnClickListener(v -> toggleMasterPower());
        header.addView(powerButton);

        root.addView(header);

        // Presets Strip
        LinearLayout presetHeaderRow = new LinearLayout(this);
        presetHeaderRow.setOrientation(LinearLayout.HORIZONTAL);
        presetHeaderRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams phLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        phLp.bottomMargin = dp(8);
        presetHeaderRow.setLayoutParams(phLp);

        TextView presetHeader = new TextView(this);
        presetHeader.setText("PRESETS");
        presetHeader.setTextColor(getColor(R.color.text_secondary));
        presetHeader.setTextSize(11);
        presetHeader.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        presetHeader.setLetterSpacing(0.1f);
        presetHeader.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        presetHeaderRow.addView(presetHeader);

        TextView presetHint = new TextView(this);
        presetHint.setText("HOLD TO EDIT");
        presetHint.setTextColor(getColor(R.color.text_secondary));
        presetHint.setTextSize(10);
        presetHint.setTypeface(Typeface.MONOSPACE);
        presetHeaderRow.addView(presetHint);

        root.addView(presetHeaderRow);

        HorizontalScrollView presetScroll = new HorizontalScrollView(this);
        presetScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout.LayoutParams presetScrollLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        presetScrollLp.bottomMargin = dp(20);
        presetScroll.setLayoutParams(presetScrollLp);

        LinearLayout presetRow = new LinearLayout(this);
        presetRow.setOrientation(LinearLayout.HORIZONTAL);
        for (int i = 0; i < EqPrefs.PRESET_COUNT; i++) {
            final int slot = i;
            TextView pill = new TextView(this);
            pill.setText(EqPrefs.getPresetTitle(this, slot).toUpperCase(Locale.US));
            pill.setTextSize(12);
            pill.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
            pill.setTextColor(getColor(R.color.text_primary));
            pill.setPadding(dp(14), dp(8), dp(14), dp(8));
            pill.setBackgroundResource(R.drawable.bg_pill_inactive);
            LinearLayout.LayoutParams pillLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            pillLp.rightMargin = dp(8);
            pill.setLayoutParams(pillLp);
            pill.setOnClickListener(v -> selectPresetSlot(slot));
            pill.setOnLongClickListener(v -> {
                showEditPresetDialog(slot);
                return true;
            });
            presetViews.add(pill);
            presetRow.addView(pill);
        }
        presetScroll.addView(presetRow);
        root.addView(presetScroll);

        // Bands Card
        TextView eqHeader = makeSectionLabel("SYSTEM EQUALIZER");
        root.addView(eqHeader);

        LinearLayout eqCard = makeCard();
        int totalRange = Math.max(1, maxLevelMb - minLevelMb);
        for (int i = 0; i < numBands; i++) {
            final int bandIdx = i;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.VERTICAL);
            LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i < numBands - 1) rowLp.bottomMargin = dp(14);
            row.setLayoutParams(rowLp);

            LinearLayout labelRow = new LinearLayout(this);
            labelRow.setOrientation(LinearLayout.HORIZONTAL);

            TextView freqTv = new TextView(this);
            freqTv.setText(formatFreq(centerFreqsMhz[i]));
            freqTv.setTextColor(getColor(R.color.text_primary));
            freqTv.setTextSize(13);
            freqTv.setTypeface(Typeface.MONOSPACE);
            freqTv.setLayoutParams(new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            labelRow.addView(freqTv);

            TextView valTv = new TextView(this);
            valTv.setText("0.0 dB");
            valTv.setTextColor(getColor(R.color.text_secondary));
            valTv.setTextSize(13);
            valTv.setTypeface(Typeface.MONOSPACE);
            labelRow.addView(valTv);
            bandValueLabels.add(valTv);

            row.addView(labelRow);

            SeekBar sb = makeSeekBar(totalRange);
            sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    int mb = minLevelMb + progress;
                    valTv.setText(formatDb(mb));
                    if (fromUser && !updatingUi) {
                        EqPrefs.setBandLevel(MainActivity.this, bandIdx, mb);
                        EqPrefs.setCustomActive(MainActivity.this);
                        refreshPresetHighlights();
                        if (EqPrefs.isEnabled(MainActivity.this)) {
                            startOrUpdateService();
                        }
                        EqWidgetProvider.notifyWidgetChanged(MainActivity.this);
                    }
                }

                @Override public void onStartTrackingTouch(SeekBar seekBar) {}
                @Override public void onStopTrackingTouch(SeekBar seekBar) {}
            });
            bandSeekBars.add(sb);
            row.addView(sb);
            eqCard.addView(row);
        }
        root.addView(eqCard);

        // Extra FX Card
        TextView fxHeader = makeSectionLabel("OUTPUT ENHANCEMENT");
        root.addView(fxHeader);

        LinearLayout fxCard = makeCard();

        // Bass Boost
        LinearLayout bassLabels = new LinearLayout(this);
        bassLabels.setOrientation(LinearLayout.HORIZONTAL);
        TextView bassTitle = new TextView(this);
        bassTitle.setText("BASS BOOST");
        bassTitle.setTextColor(getColor(R.color.text_primary));
        bassTitle.setTextSize(13);
        bassTitle.setTypeface(Typeface.MONOSPACE);
        bassTitle.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        bassLabels.addView(bassTitle);

        bassValueLabel = new TextView(this);
        bassValueLabel.setText("0%");
        bassValueLabel.setTextColor(getColor(R.color.text_secondary));
        bassValueLabel.setTextSize(13);
        bassValueLabel.setTypeface(Typeface.MONOSPACE);
        bassLabels.addView(bassValueLabel);
        fxCard.addView(bassLabels);

        bassSeekBar = makeSeekBar(1000);
        LinearLayout.LayoutParams bassSbLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        bassSbLp.bottomMargin = dp(14);
        bassSeekBar.setLayoutParams(bassSbLp);
        bassSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                bassValueLabel.setText((progress / 10) + "%");
                if (fromUser && !updatingUi) {
                    EqPrefs.setBassBoost(MainActivity.this, progress);
                    if (EqPrefs.isEnabled(MainActivity.this)) {
                        startOrUpdateService();
                    }
                    EqWidgetProvider.notifyWidgetChanged(MainActivity.this);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        fxCard.addView(bassSeekBar);

        // Loudness
        LinearLayout loudLabels = new LinearLayout(this);
        loudLabels.setOrientation(LinearLayout.HORIZONTAL);
        TextView loudTitle = new TextView(this);
        loudTitle.setText("LOUDNESS GAIN");
        loudTitle.setTextColor(getColor(R.color.text_primary));
        loudTitle.setTextSize(13);
        loudTitle.setTypeface(Typeface.MONOSPACE);
        loudTitle.setLayoutParams(new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        loudLabels.addView(loudTitle);

        loudnessValueLabel = new TextView(this);
        loudnessValueLabel.setText("0.0 dB");
        loudnessValueLabel.setTextColor(getColor(R.color.text_secondary));
        loudnessValueLabel.setTextSize(13);
        loudnessValueLabel.setTypeface(Typeface.MONOSPACE);
        loudLabels.addView(loudnessValueLabel);
        fxCard.addView(loudLabels);

        loudnessSeekBar = makeSeekBar(1500);
        loudnessSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                loudnessValueLabel.setText(formatDb(progress));
                if (fromUser && !updatingUi) {
                    EqPrefs.setLoudness(MainActivity.this, progress);
                    if (EqPrefs.isEnabled(MainActivity.this)) {
                        startOrUpdateService();
                    }
                    EqWidgetProvider.notifyWidgetChanged(MainActivity.this);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        fxCard.addView(loudnessSeekBar);

        root.addView(fxCard);

        // Footer Note
        TextView footer = new TextView(this);
        footer.setText("Long-press any preset pill to rename it or save your current sliders to that button.");
        footer.setTextColor(getColor(R.color.text_secondary));
        footer.setTextSize(11);
        footer.setPadding(dp(4), dp(8), dp(4), 0);
        root.addView(footer);

        setContentView(scroll);
    }

    private void showEditPresetDialog(int slot) {
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(dp(20), dp(12), dp(20), dp(4));

        TextView label = new TextView(this);
        label.setText("PRESET TITLE");
        label.setTextSize(11);
        label.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        label.setTextColor(getColor(R.color.text_secondary));
        container.addView(label);

        EditText titleInput = new EditText(this);
        titleInput.setText(EqPrefs.getPresetTitle(this, slot));
        titleInput.setSelection(titleInput.getText().length());
        titleInput.setSingleLine(true);
        titleInput.setTypeface(Typeface.MONOSPACE);
        container.addView(titleInput);

        CheckBox saveSlidersBox = new CheckBox(this);
        saveSlidersBox.setText("Save current sliders & FX to this preset");
        saveSlidersBox.setChecked(true);
        saveSlidersBox.setPadding(0, dp(10), 0, 0);
        container.addView(saveSlidersBox);

        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Customize Preset #" + (slot + 1))
                .setView(container)
                .setPositiveButton("Save", (d, w) -> {
                    String newTitle = titleInput.getText().toString().trim();
                    boolean overwrite = saveSlidersBox.isChecked();
                    EqPrefs.saveCurrentToPresetSlot(this, slot, newTitle, numBands, overwrite);
                    syncUiFromPrefs();
                    EqWidgetProvider.notifyWidgetChanged(this);
                    Toast.makeText(this, "Saved preset: " + EqPrefs.getPresetTitle(this, slot), Toast.LENGTH_SHORT).show();
                })
                .setNeutralButton("Reset Default", (d, w) -> {
                    EqPrefs.resetPresetSlot(this, slot, numBands);
                    if (EqPrefs.getActivePresetSlot(this) == slot) {
                        EqPrefs.applyPresetSlot(this, slot, numBands, minLevelMb, maxLevelMb);
                        if (EqPrefs.isEnabled(this)) {
                            startOrUpdateService();
                        }
                    }
                    syncUiFromPrefs();
                    EqWidgetProvider.notifyWidgetChanged(this);
                    Toast.makeText(this, "Reset to " + EqPrefs.getDefaultPresetTitle(slot), Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void toggleMasterPower() {
        boolean next = !EqPrefs.isEnabled(this);
        if (next && Build.VERSION.SDK_INT >= 33) {
            if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 101);
            }
        }
        EqPrefs.setEnabled(this, next);
        startOrUpdateService();
        refreshPowerAndStatus();
        EqWidgetProvider.notifyWidgetChanged(this);
    }

    private void selectPresetSlot(int slot) {
        EqPrefs.applyPresetSlot(this, slot, numBands, minLevelMb, maxLevelMb);
        syncUiFromPrefs();
        if (EqPrefs.isEnabled(this)) {
            startOrUpdateService();
        }
        EqWidgetProvider.notifyWidgetChanged(this);
    }

    private void syncUiFromPrefs() {
        updatingUi = true;
        for (int i = 0; i < bandSeekBars.size(); i++) {
            int mb = EqPrefs.getBandLevel(this, i);
            int clamped = Math.max(minLevelMb, Math.min(maxLevelMb, mb));
            bandSeekBars.get(i).setProgress(clamped - minLevelMb);
            bandValueLabels.get(i).setText(formatDb(clamped));
        }
        int bass = EqPrefs.getBassBoost(this);
        bassSeekBar.setProgress(bass);
        bassValueLabel.setText((bass / 10) + "%");

        int loud = EqPrefs.getLoudness(this);
        loudnessSeekBar.setProgress(loud);
        loudnessValueLabel.setText(formatDb(loud));

        refreshPresetHighlights();
        refreshPowerAndStatus();
        updatingUi = false;
    }

    private void refreshPresetHighlights() {
        int activeSlot = EqPrefs.getActivePresetSlot(this);
        for (int i = 0; i < presetViews.size(); i++) {
            TextView tv = presetViews.get(i);
            tv.setText(EqPrefs.getPresetTitle(this, i).toUpperCase(Locale.US));
            tv.setBackgroundResource(i == activeSlot ? R.drawable.bg_pill_active : R.drawable.bg_pill_inactive);
        }
    }

    private void refreshPowerAndStatus() {
        boolean enabled = EqPrefs.isEnabled(this);
        powerButton.setText(enabled ? "ON" : "OFF");
        powerButton.setBackgroundResource(enabled ? R.drawable.bg_pill_active : R.drawable.bg_pill_inactive);
        if (enabled) {
            String st = EqService.getCurrentStatus();
            statusLabel.setText("STANDBY".equals(st) ? "ACTIVE • STARTING..." : st);
            statusLabel.setTextColor(getColor(R.color.nothing_red));
        } else {
            statusLabel.setText("STANDBY");
            statusLabel.setTextColor(getColor(R.color.text_secondary));
        }
    }

    private void startOrUpdateService() {
        Intent intent = new Intent(this, EqService.class);
        intent.setAction(EqService.ACTION_APPLY_SETTINGS);
        if (EqPrefs.isEnabled(this)) {
            if (Build.VERSION.SDK_INT >= 26) {
                startForegroundService(intent);
            } else {
                startService(intent);
            }
        } else {
            startService(intent);
        }
    }

    private TextView makeSectionLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(getColor(R.color.text_secondary));
        tv.setTextSize(11);
        tv.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        tv.setLetterSpacing(0.1f);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        tv.setLayoutParams(lp);
        return tv;
    }

    private LinearLayout makeCard() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundResource(R.drawable.bg_card);
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(20);
        card.setLayoutParams(lp);
        return card;
    }

    private SeekBar makeSeekBar(int max) {
        SeekBar sb = new SeekBar(this);
        sb.setMax(max);
        sb.setProgressDrawable(getDrawable(R.drawable.seekbar_progress));
        sb.setThumb(getDrawable(R.drawable.seekbar_thumb));
        sb.setSplitTrack(false);
        sb.setPadding(dp(8), dp(8), dp(8), dp(4));
        return sb;
    }

    private String formatFreq(int mHz) {
        int hz = mHz / 1000;
        if (hz >= 1000) {
            return String.format(Locale.US, "%.1f kHz", hz / 1000f);
        }
        return hz + " Hz";
    }

    private String formatDb(int mb) {
        float db = mb / 100f;
        if (db > 0.05f) return String.format(Locale.US, "+%.1f dB", db);
        return String.format(Locale.US, "%.1f dB", db);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
