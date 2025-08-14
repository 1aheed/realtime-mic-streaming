package com.realtimemic;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.util.Log;

/**
 * Boot Receiver for Auto-start on Device Restart
 * Ensures the audio streaming service starts automatically after device reboot
 */
public class BootReceiver extends BroadcastReceiver {
    
    private static final String TAG = "BootReceiver";
    
    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        Log.d(TAG, "📢 Received broadcast: " + action);
        
        if (isValidBootAction(action)) {
            RealTimeMicApplication app = (RealTimeMicApplication) context.getApplicationContext();
            
            if (app.isAutoStartEnabled()) {
                Log.d(TAG, "🚀 Auto-start enabled, starting service after boot");
                startAudioService(context);
            } else {
                Log.d(TAG, "⏸️ Auto-start disabled, not starting service");
            }
        }
    }
    
    /**
     * Check if the received action is a valid boot action
     */
    private boolean isValidBootAction(String action) {
        return Intent.ACTION_BOOT_COMPLETED.equals(action) ||
               Intent.ACTION_MY_PACKAGE_REPLACED.equals(action) ||
               Intent.ACTION_PACKAGE_REPLACED.equals(action) ||
               "android.intent.action.QUICKBOOT_POWERON".equals(action);
    }
    
    /**
     * Start the audio streaming service
     */
    private void startAudioService(Context context) {
        try {
            Intent serviceIntent = new Intent(context, AudioStreamingService.class);
            serviceIntent.setAction(AudioStreamingService.ACTION_START_SERVICE);
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent);
                Log.d(TAG, "✅ Foreground service started after boot");
            } else {
                context.startService(serviceIntent);
                Log.d(TAG, "✅ Background service started after boot");
            }
        } catch (Exception e) {
            Log.e(TAG, "❌ Failed to start service after boot: " + e.getMessage());
        }
    }
}
