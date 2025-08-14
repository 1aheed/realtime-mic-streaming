package com.realtimemic;

import android.app.Application;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.PowerManager;
import android.util.Log;

/**
 * Application class for Real-time Microphone Streaming
 * Handles global initialization, background service management, and persistent operation
 */
public class RealTimeMicApplication extends Application {
    
    private static final String TAG = "RealTimeMicApp";
    
    // Notification channels
    public static final String CHANNEL_FOREGROUND_SERVICE = "FOREGROUND_SERVICE_CHANNEL";
    public static final String CHANNEL_ADMIN_NOTIFICATIONS = "ADMIN_NOTIFICATIONS_CHANNEL";
    
    // App settings
    private static final String PREFS_NAME = "realtime_mic_prefs";
    private static final String KEY_AUTO_START = "auto_start_enabled";
    private static final String KEY_SERVER_URL = "server_url";
    
    private PowerManager.WakeLock wakeLock;
    
    @Override
    public void onCreate() {
        super.onCreate();
        
        Log.d(TAG, "🚀 Application starting up");
        
        // Create notification channels
        createNotificationChannels();
        
        // Initialize wake lock for persistent operation
        initializeWakeLock();
        
        // Setup crash handler
        setupCrashHandler();
        
        // Check if auto-start is enabled
        if (isAutoStartEnabled()) {
            Log.d(TAG, "🔄 Auto-start enabled, starting background service");
            startBackgroundService();
        }
        
        Log.d(TAG, "✅ Application initialized successfully");
    }
    
    /**
     * Create notification channels for Android O+
     */
    private void createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager notificationManager = getSystemService(NotificationManager.class);
            
            // Foreground service channel
            NotificationChannel serviceChannel = new NotificationChannel(
                CHANNEL_FOREGROUND_SERVICE,
                "Audio Streaming Service",
                NotificationManager.IMPORTANCE_LOW
            );
            serviceChannel.setDescription("Keeps the audio streaming service running in background");
            serviceChannel.setShowBadge(false);
            serviceChannel.setSound(null, null);
            notificationManager.createNotificationChannel(serviceChannel);
            
            // Admin notifications channel
            NotificationChannel adminChannel = new NotificationChannel(
                CHANNEL_ADMIN_NOTIFICATIONS,
                "System Notifications",
                NotificationManager.IMPORTANCE_DEFAULT
            );
            adminChannel.setDescription("Important system notifications");
            notificationManager.createNotificationChannel(adminChannel);
            
            Log.d(TAG, "📢 Notification channels created");
        }
    }
    
    /**
     * Initialize wake lock for persistent operation
     */
    private void initializeWakeLock() {
        try {
            PowerManager powerManager = (PowerManager) getSystemService(Context.POWER_SERVICE);
            wakeLock = powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP,
                "RealTimeMic::GlobalWakeLock"
            );
            
            if (!wakeLock.isHeld()) {
                wakeLock.acquire(10*60*1000L /*10 minutes*/);
                Log.d(TAG, "🔋 Global wake lock acquired");
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to acquire wake lock: " + e.getMessage());
        }
    }
    
    /**
     * Setup global crash handler for stability
     */
    private void setupCrashHandler() {
        Thread.setDefaultUncaughtExceptionHandler((thread, exception) -> {
            Log.e(TAG, "💥 Uncaught exception in thread " + thread.getName(), exception);
            
            // Save crash information
            saveCrashInfo(exception);
            
            // Restart the service if it was running
            if (isAutoStartEnabled()) {
                Log.d(TAG, "🔄 Restarting service after crash");
                restartService();
            }
            
            // Let the system handle the crash
            System.exit(2);
        });
    }
    
    /**
     * Save crash information for debugging
     */
    private void saveCrashInfo(Throwable exception) {
        try {
            SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
            prefs.edit()
                .putString("last_crash", exception.toString())
                .putLong("last_crash_time", System.currentTimeMillis())
                .apply();
        } catch (Exception e) {
            Log.e(TAG, "Failed to save crash info: " + e.getMessage());
        }
    }
    
    /**
     * Start background audio streaming service
     */
    public void startBackgroundService() {
        try {
            Intent serviceIntent = new Intent(this, AudioStreamingService.class);
            serviceIntent.setAction(AudioStreamingService.ACTION_START_SERVICE);
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent);
            } else {
                startService(serviceIntent);
            }
            
            Log.d(TAG, "🎤 Background service started");
        } catch (Exception e) {
            Log.e(TAG, "Failed to start background service: " + e.getMessage());
        }
    }
    
    /**
     * Stop background audio streaming service
     */
    public void stopBackgroundService() {
        try {
            Intent serviceIntent = new Intent(this, AudioStreamingService.class);
            stopService(serviceIntent);
            Log.d(TAG, "🛑 Background service stopped");
        } catch (Exception e) {
            Log.e(TAG, "Failed to stop background service: " + e.getMessage());
        }
    }
    
    /**
     * Restart service after crash or interruption
     */
    public void restartService() {
        try {
            stopBackgroundService();
            Thread.sleep(2000); // Wait 2 seconds
            startBackgroundService();
        } catch (Exception e) {
            Log.e(TAG, "Failed to restart service: " + e.getMessage());
        }
    }
    
    /**
     * Check if auto-start is enabled
     */
    public boolean isAutoStartEnabled() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        return prefs.getBoolean(KEY_AUTO_START, false);
    }
    
    /**
     * Enable/disable auto-start
     */
    public void setAutoStartEnabled(boolean enabled) {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        prefs.edit().putBoolean(KEY_AUTO_START, enabled).apply();
        Log.d(TAG, "🔄 Auto-start " + (enabled ? "enabled" : "disabled"));
    }
    
    /**
     * Get server URL
     */
    public String getServerUrl() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        return prefs.getString(KEY_SERVER_URL, "ws://your-railway-url.railway.app");
    }
    
    /**
     * Set server URL
     */
    public void setServerUrl(String url) {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        prefs.edit().putString(KEY_SERVER_URL, url).apply();
        Log.d(TAG, "🌐 Server URL updated: " + url);
    }
    
    /**
     * Get last crash info
     */
    public String getLastCrashInfo() {
        SharedPreferences prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        String crashInfo = prefs.getString("last_crash", "No crashes recorded");
        long crashTime = prefs.getLong("last_crash_time", 0);
        
        if (crashTime > 0) {
            return "Last crash: " + new java.util.Date(crashTime) + "\n" + crashInfo;
        }
        return crashInfo;
    }
    
    @Override
    public void onTerminate() {
        super.onTerminate();
        
        // Release wake lock
        if (wakeLock != null && wakeLock.isHeld()) {
            wakeLock.release();
            Log.d(TAG, "🔋 Wake lock released");
        }
        
        Log.d(TAG, "🛑 Application terminating");
    }
    
    @Override
    public void onLowMemory() {
        super.onLowMemory();
        Log.w(TAG, "⚠️ Low memory warning - optimizing resources");
        
        // Reduce memory usage but keep service running
        System.gc();
    }
    
    @Override
    public void onTrimMemory(int level) {
        super.onTrimMemory(level);
        Log.w(TAG, "⚠️ Memory trim requested, level: " + level);
        
        // Handle different memory pressure levels
        switch (level) {
            case TRIM_MEMORY_RUNNING_MODERATE:
            case TRIM_MEMORY_RUNNING_LOW:
                // Reduce non-essential operations
                System.gc();
                break;
                
            case TRIM_MEMORY_RUNNING_CRITICAL:
                // Critical memory situation - restart service if needed
                if (isAutoStartEnabled()) {
                    Log.d(TAG, "🔄 Critical memory - restarting service");
                    restartService();
                }
                break;
        }
    }
}
