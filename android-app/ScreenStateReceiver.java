package com.realtimemic;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

/**
 * Screen State Receiver
 * Handles screen on/off events to ensure service continues running
 */
public class ScreenStateReceiver extends BroadcastReceiver {
    
    private static final String TAG = "ScreenStateReceiver";
    
    @Override
    public void onReceive(Context context, Intent intent) {
        String action = intent.getAction();
        Log.d(TAG, "📱 Screen state changed: " + action);
        
        switch (action) {
            case Intent.ACTION_SCREEN_OFF:
                handleScreenOff(context);
                break;
                
            case Intent.ACTION_SCREEN_ON:
                handleScreenOn(context);
                break;
                
            case Intent.ACTION_USER_PRESENT:
                handleUserPresent(context);
                break;
        }
    }
    
    /**
     * Handle screen turning off
     */
    private void handleScreenOff(Context context) {
        Log.d(TAG, "📱 Screen turned OFF - ensuring service continues");
        
        RealTimeMicApplication app = (RealTimeMicApplication) context.getApplicationContext();
        if (app.isAutoStartEnabled()) {
            // Ensure service is still running when screen turns off
            ensureServiceIsRunning(context);
        }
    }
    
    /**
     * Handle screen turning on
     */
    private void handleScreenOn(Context context) {
        Log.d(TAG, "📱 Screen turned ON - checking service status");
        
        RealTimeMicApplication app = (RealTimeMicApplication) context.getApplicationContext();
        if (app.isAutoStartEnabled()) {
            // Check if service is still running when screen turns on
            ensureServiceIsRunning(context);
        }
    }
    
    /**
     * Handle user unlocking device
     */
    private void handleUserPresent(Context context) {
        Log.d(TAG, "👤 User present - verifying service");
        
        RealTimeMicApplication app = (RealTimeMicApplication) context.getApplicationContext();
        if (app.isAutoStartEnabled()) {
            ensureServiceIsRunning(context);
        }
    }
    
    /**
     * Ensure the audio streaming service is running
     */
    private void ensureServiceIsRunning(Context context) {
        try {
            Intent serviceIntent = new Intent(context, AudioStreamingService.class);
            serviceIntent.setAction(AudioStreamingService.ACTION_START_SERVICE);
            
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                context.startForegroundService(serviceIntent);
            } else {
                context.startService(serviceIntent);
            }
            
            Log.d(TAG, "✅ Service start command sent");
        } catch (Exception e) {
            Log.e(TAG, "❌ Failed to ensure service is running: " + e.getMessage());
        }
    }
}
