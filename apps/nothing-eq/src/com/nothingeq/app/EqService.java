package com.nothingeq.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.audiofx.AudioEffect;
import android.media.audiofx.BassBoost;
import android.media.audiofx.Equalizer;
import android.media.audiofx.LoudnessEnhancer;
import android.os.Build;
import android.os.IBinder;
import android.util.SparseArray;

public class EqService extends Service {

    public static final String ACTION_APPLY_SETTINGS = "com.nothingeq.app.APPLY_SETTINGS";
    public static final String ACTION_DISABLE_EQ = "com.nothingeq.app.DISABLE_EQ";
    public static final String ACTION_STATUS_CHANGED = "com.nothingeq.app.STATUS_CHANGED";

    private static final String CHANNEL_ID = "nothing_eq_channel";
    private static final int NOTIF_ID = 1001;

    private static volatile String currentStatus = "STANDBY";

    private static class SessionEffects {
        Equalizer equalizer;
        BassBoost bassBoost;
        LoudnessEnhancer loudness;
    }

    private final SparseArray<SessionEffects> activeSessions = new SparseArray<>();
    private boolean receiverRegistered = false;

    private final BroadcastReceiver audioSessionReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || intent.getAction() == null) return;
            int sessionId = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, -1);
            if (sessionId <= 0) return;

            String action = intent.getAction();
            if (AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION.equals(action)) {
                attachSession(sessionId);
                applyToAllSessions();
            } else if (AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION.equals(action)) {
                releaseSession(sessionId);
                updateStatus();
            }
        }
    };

    public static String getCurrentStatus() {
        return currentStatus;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        registerAudioSessionReceiver();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : null;

        if (ACTION_DISABLE_EQ.equals(action)) {
            EqPrefs.setEnabled(this, false);
            releaseAllSessions();
            currentStatus = "STANDBY";
            notifyStatusChanged();
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
            return START_NOT_STICKY;
        }

        if (!EqPrefs.isEnabled(this)) {
            releaseAllSessions();
            currentStatus = "STANDBY";
            notifyStatusChanged();
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
            return START_NOT_STICKY;
        }

        startForeground(NOTIF_ID, buildNotification());
        attachSession(0); // Global output mix
        applyToAllSessions();
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        if (receiverRegistered) {
            try {
                unregisterReceiver(audioSessionReceiver);
            } catch (Exception ignored) {}
            receiverRegistered = false;
        }
        releaseAllSessions();
        currentStatus = "STANDBY";
        notifyStatusChanged();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void registerAudioSessionReceiver() {
        if (receiverRegistered) return;
        IntentFilter filter = new IntentFilter();
        filter.addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION);
        filter.addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(audioSessionReceiver, filter, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(audioSessionReceiver, filter);
        }
        receiverRegistered = true;
    }

    private void attachSession(int sessionId) {
        if (activeSessions.get(sessionId) != null) return;
        SessionEffects fx = new SessionEffects();
        try {
            fx.equalizer = new Equalizer(100, sessionId);
        } catch (Exception e) {
            fx.equalizer = null;
        }
        try {
            fx.bassBoost = new BassBoost(100, sessionId);
        } catch (Exception e) {
            fx.bassBoost = null;
        }
        try {
            fx.loudness = new LoudnessEnhancer(sessionId);
        } catch (Exception e) {
            fx.loudness = null;
        }
        if (fx.equalizer != null || fx.bassBoost != null || fx.loudness != null) {
            activeSessions.put(sessionId, fx);
        }
    }

    private void applyToAllSessions() {
        boolean enabled = EqPrefs.isEnabled(this);
        int bassStrength = EqPrefs.getBassBoost(this);
        int loudnessGain = EqPrefs.getLoudness(this);

        for (int i = 0; i < activeSessions.size(); i++) {
            SessionEffects fx = activeSessions.valueAt(i);
            if (fx == null) continue;

            if (fx.equalizer != null) {
                try {
                    short bands = fx.equalizer.getNumberOfBands();
                    short[] range = fx.equalizer.getBandLevelRange();
                    short minMb = range[0];
                    short maxMb = range[1];
                    for (short b = 0; b < bands; b++) {
                        int target = EqPrefs.getBandLevel(this, b);
                        short clamped = (short) Math.max(minMb, Math.min(maxMb, target));
                        fx.equalizer.setBandLevel(b, clamped);
                    }
                    fx.equalizer.setEnabled(enabled);
                } catch (Exception ignored) {}
            }

            if (fx.bassBoost != null) {
                try {
                    if (fx.bassBoost.getStrengthSupported()) {
                        short clampedBass = (short) Math.max(0, Math.min(1000, bassStrength));
                        fx.bassBoost.setStrength(clampedBass);
                    }
                    fx.bassBoost.setEnabled(enabled && bassStrength > 0);
                } catch (Exception ignored) {}
            }

            if (fx.loudness != null) {
                try {
                    fx.loudness.setTargetGain(Math.max(0, Math.min(1500, loudnessGain)));
                    fx.loudness.setEnabled(enabled && loudnessGain > 0);
                } catch (Exception ignored) {}
            }
        }
        updateStatus();
    }

    private void updateStatus() {
        if (!EqPrefs.isEnabled(this)) {
            currentStatus = "STANDBY";
        } else {
            int count = activeSessions.size();
            boolean hasGlobal = activeSessions.get(0) != null;
            if (hasGlobal && count > 1) {
                currentStatus = "ACTIVE • GLOBAL + " + (count - 1) + " APP";
            } else if (hasGlobal) {
                currentStatus = "ACTIVE • GLOBAL MIX";
            } else if (count > 0) {
                currentStatus = "ACTIVE • " + count + " SESSION";
            } else {
                currentStatus = "ACTIVE • WAITING FOR AUDIO";
            }
        }
        notifyStatusChanged();
    }

    private void notifyStatusChanged() {
        Intent statusIntent = new Intent(ACTION_STATUS_CHANGED);
        statusIntent.setPackage(getPackageName());
        sendBroadcast(statusIntent);
        EqWidgetProvider.notifyWidgetChanged(this);
    }

    private void releaseSession(int sessionId) {
        SessionEffects fx = activeSessions.get(sessionId);
        if (fx != null) {
            releaseEffects(fx);
            activeSessions.remove(sessionId);
        }
    }

    private void releaseAllSessions() {
        for (int i = 0; i < activeSessions.size(); i++) {
            releaseEffects(activeSessions.valueAt(i));
        }
        activeSessions.clear();
    }

    private void releaseEffects(SessionEffects fx) {
        if (fx == null) return;
        try {
            if (fx.equalizer != null) {
                fx.equalizer.setEnabled(false);
                fx.equalizer.release();
            }
        } catch (Exception ignored) {}
        try {
            if (fx.bassBoost != null) {
                fx.bassBoost.setEnabled(false);
                fx.bassBoost.release();
            }
        } catch (Exception ignored) {}
        try {
            if (fx.loudness != null) {
                fx.loudness.setEnabled(false);
                fx.loudness.release();
            }
        } catch (Exception ignored) {}
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.notif_channel_name),
                    NotificationManager.IMPORTANCE_LOW
            );
            channel.setShowBadge(false);
            NotificationManager nm = getSystemService(NotificationManager.class);
            if (nm != null) {
                nm.createNotificationChannel(channel);
            }
        }
    }

    private Notification buildNotification() {
        Intent openIntent = new Intent(this, MainActivity.class);
        PendingIntent contentPi = PendingIntent.getActivity(
                this, 0, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Intent disableIntent = new Intent(this, EqService.class);
        disableIntent.setAction(ACTION_DISABLE_EQ);
        PendingIntent disablePi = PendingIntent.getService(
                this, 1, disableIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);

        return builder
                .setSmallIcon(R.drawable.ic_eq_notif)
                .setContentTitle(getString(R.string.notif_title))
                .setContentText(getString(R.string.notif_text))
                .setContentIntent(contentPi)
                .setOngoing(true)
                .addAction(new Notification.Action.Builder(
                        null, getString(R.string.action_disable), disablePi).build())
                .build();
    }
}
