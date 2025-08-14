package com.realtimemic;

import android.Manifest;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.widget.*;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import android.util.Log;

/**
 * Enhanced MainActivity with Admin Permissions, Settings, and Background Service Management
 * Provides complete control over the real-time microphone streaming system
 */
public class EnhancedMainActivity extends AppCompatActivity {
    
    private static final String TAG = "EnhancedMainActivity";
    private static final int PERMISSION_REQUEST_CODE = 1001;
    private static final int BATTERY_OPTIMIZATION_REQUEST = 1002;
    private static final int DEVICE_ADMIN_REQUEST = 1003;
    private static final int OVERLAY_PERMISSION_REQUEST = 1004;
    
    // UI Components
    private TextView statusText;
    private TextView serviceStatusText;
    private Button serviceButton;
    private Button adminButton;
    private Button settingsButton;
    private EditText serverUrlInput;
    private Switch autoStartSwitch;
    private Switch batteryOptimizationSwitch;
    
    // System components
    private RealTimeMicApplication app;
    private DevicePolicyManager devicePolicyManager;
    private ComponentName deviceAdminReceiver;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        
        // Initialize application reference
        app = (RealTimeMicApplication) getApplication();
        
        // Initialize device admin components
        devicePolicyManager = (DevicePolicyManager) getSystemService(Context.DEVICE_POLICY_SERVICE);
        deviceAdminReceiver = new ComponentName(this, DeviceAdminReceiver.class);
        
        // Initialize UI
        initializeUI();
        
        // Setup event listeners
        setupEventListeners();
        
        // Request permissions
        requestAllPermissions();
        
        // Update UI state
        updateUIState();
        
        Log.d(TAG, "🚀 Enhanced MainActivity initialized");
    }
    
    /**
     * Initialize UI components
     */
    private void initializeUI() {
        statusText = findViewById(R.id.statusText);
        serviceStatusText = findViewById(R.id.serviceStatusText);
        serviceButton = findViewById(R.id.serviceButton);
        adminButton = findViewById(R.id.adminButton);
        settingsButton = findViewById(R.id.settingsButton);
        serverUrlInput = findViewById(R.id.serverUrlInput);
        autoStartSwitch = findViewById(R.id.autoStartSwitch);
        batteryOptimizationSwitch = findViewById(R.id.batteryOptimizationSwitch);
        
        // Set initial values
        serverUrlInput.setText(app.getServerUrl());
        autoStartSwitch.setChecked(app.isAutoStartEnabled());
        
        Log.d(TAG, "✅ UI components initialized");
    }
    
    /**
     * Setup event listeners for UI components
     */
    private void setupEventListeners() {
        // Service control button
        serviceButton.setOnClickListener(v -> toggleService());
        
        // Admin permissions button
        adminButton.setOnClickListener(v -> requestAdminPermissions());
        
        // Settings button
        settingsButton.setOnClickListener(v -> openAdvancedSettings());
        
        // Auto-start switch
        autoStartSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            app.setAutoStartEnabled(isChecked);
            updateStatus("Auto-start " + (isChecked ? "enabled" : "disabled"));
            
            if (isChecked && !isServiceRunning()) {
                startBackgroundService();
            }
        });
        
        // Battery optimization switch
        batteryOptimizationSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (isChecked) {
                requestBatteryOptimizationExemption();
            }
        });
        
        // Server URL input
        serverUrlInput.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus) {
                String newUrl = serverUrlInput.getText().toString().trim();
                if (!newUrl.isEmpty() && !newUrl.equals(app.getServerUrl())) {
                    app.setServerUrl(newUrl);
                    updateStatus("Server URL updated");
                    
                    // Restart service if running to apply new URL
                    if (isServiceRunning()) {
                        restartService();
                    }
                }
            }
        });
    }
    
    /**
     * Toggle background service on/off
     */
    private void toggleService() {
        if (isServiceRunning()) {
            stopBackgroundService();
        } else {
            startBackgroundService();
        }
    }
    
    /**
     * Start background audio streaming service
     */
    private void startBackgroundService() {
        if (!hasRequiredPermissions()) {
            requestAllPermissions();
            return;
        }
        
        try {
            Intent serviceIntent = new Intent(this, AudioStreamingService.class);
            serviceIntent.setAction(AudioStreamingService.ACTION_START_SERVICE);
            
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(serviceIntent);
            } else {
                startService(serviceIntent);
            }
            
            updateStatus("🎤 Background service started");
            updateUIState();
            Log.d(TAG, "✅ Background service started");
            
        } catch (Exception e) {
            updateStatus("❌ Failed to start service: " + e.getMessage());
            Log.e(TAG, "Failed to start service", e);
        }
    }
    
    /**
     * Stop background service
     */
    private void stopBackgroundService() {
        try {
            Intent serviceIntent = new Intent(this, AudioStreamingService.class);
            serviceIntent.setAction(AudioStreamingService.ACTION_STOP_SERVICE);
            stopService(serviceIntent);
            
            updateStatus("🛑 Background service stopped");
            updateUIState();
            Log.d(TAG, "🛑 Background service stopped");
            
        } catch (Exception e) {
            updateStatus("❌ Failed to stop service: " + e.getMessage());
            Log.e(TAG, "Failed to stop service", e);
        }
    }
    
    /**
     * Restart service
     */
    private void restartService() {
        updateStatus("🔄 Restarting service...");
        stopBackgroundService();
        
        // Wait a moment before restarting
        new android.os.Handler().postDelayed(() -> {
            startBackgroundService();
        }, 2000);
    }
    
    /**
     * Request admin permissions
     */
    private void requestAdminPermissions() {
        if (devicePolicyManager.isAdminActive(deviceAdminReceiver)) {
            updateStatus("✅ Device admin already active");
            return;
        }
        
        new AlertDialog.Builder(this)
            .setTitle("Admin Permissions Required")
            .setMessage("This app needs device admin permissions to ensure maximum stability and prevent the system from killing the background service.\n\nAdmin permissions will allow:\n• Keep service running in background\n• Prevent automatic termination\n• Ensure persistent operation")
            .setPositiveButton("Grant Admin", (dialog, which) -> {
                Intent intent = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
                intent.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, deviceAdminReceiver);
                intent.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                    "Enable device admin to ensure stable background operation");
                startActivityForResult(intent, DEVICE_ADMIN_REQUEST);
            })
            .setNegativeButton("Skip", null)
            .show();
    }
    
    /**
     * Request battery optimization exemption
     */
    private void requestBatteryOptimizationExemption() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PowerManager powerManager = (PowerManager) getSystemService(Context.POWER_SERVICE);
            
            if (!powerManager.isIgnoringBatteryOptimizations(getPackageName())) {
                Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
                intent.setData(Uri.parse("package:" + getPackageName()));
                
                try {
                    startActivityForResult(intent, BATTERY_OPTIMIZATION_REQUEST);
                } catch (Exception e) {
                    // Fallback to general battery optimization settings
                    Intent fallbackIntent = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
                    startActivity(fallbackIntent);
                }
            } else {
                updateStatus("✅ Battery optimization already disabled");
                batteryOptimizationSwitch.setChecked(true);
            }
        }
    }
    
    /**
     * Open advanced settings dialog
     */
    private void openAdvancedSettings() {
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("⚙️ Advanced Settings");
        
        String[] options = {
            "🔋 Battery Optimization Settings",
            "📱 App Info & Permissions", 
            "🔒 Device Admin Settings",
            "🎯 System Overlay Permission",
            "📊 View Crash Logs",
            "🔄 Reset All Settings"
        };
        
        builder.setItems(options, (dialog, which) -> {
            switch (which) {
                case 0: // Battery optimization
                    openBatteryOptimizationSettings();
                    break;
                case 1: // App info
                    openAppInfo();
                    break;
                case 2: // Device admin
                    openDeviceAdminSettings();
                    break;
                case 3: // Overlay permission
                    requestOverlayPermission();
                    break;
                case 4: // Crash logs
                    showCrashLogs();
                    break;
                case 5: // Reset settings
                    resetAllSettings();
                    break;
            }
        });
        
        builder.show();
    }
    
    /**
     * Open battery optimization settings
     */
    private void openBatteryOptimizationSettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
            startActivity(intent);
        } catch (Exception e) {
            updateStatus("❌ Could not open battery settings");
        }
    }
    
    /**
     * Open app info settings
     */
    private void openAppInfo() {
        try {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Exception e) {
            updateStatus("❌ Could not open app settings");
        }
    }
    
    /**
     * Open device admin settings
     */
    private void openDeviceAdminSettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_SECURITY_SETTINGS);
            startActivity(intent);
        } catch (Exception e) {
            updateStatus("❌ Could not open admin settings");
        }
    }
    
    /**
     * Request overlay permission
     */
    private void requestOverlayPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (!Settings.canDrawOverlays(this)) {
                Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION);
                intent.setData(Uri.parse("package:" + getPackageName()));
                startActivityForResult(intent, OVERLAY_PERMISSION_REQUEST);
            } else {
                updateStatus("✅ Overlay permission already granted");
            }
        }
    }
    
    /**
     * Show crash logs
     */
    private void showCrashLogs() {
        String crashInfo = app.getLastCrashInfo();
        
        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("📊 Crash Logs");
        builder.setMessage(crashInfo);
        builder.setPositiveButton("OK", null);
        builder.setNeutralButton("Clear Logs", (dialog, which) -> {
            // Clear crash logs (implement in app)
            updateStatus("🗑️ Crash logs cleared");
        });
        builder.show();
    }
    
    /**
     * Reset all settings
     */
    private void resetAllSettings() {
        new AlertDialog.Builder(this)
            .setTitle("⚠️ Reset All Settings")
            .setMessage("This will reset all app settings to default values. Continue?")
            .setPositiveButton("Reset", (dialog, which) -> {
                app.setAutoStartEnabled(false);
                app.setServerUrl("wss://your-server-url.com");
                autoStartSwitch.setChecked(false);
                serverUrlInput.setText(app.getServerUrl());
                updateStatus("🔄 Settings reset to defaults");
            })
            .setNegativeButton("Cancel", null)
            .show();
    }
    
    /**
     * Request all necessary permissions
     */
    private void requestAllPermissions() {
        String[] permissions = {
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.INTERNET,
            Manifest.permission.ACCESS_NETWORK_STATE,
            Manifest.permission.WAKE_LOCK,
            Manifest.permission.FOREGROUND_SERVICE,
            Manifest.permission.RECEIVE_BOOT_COMPLETED
        };
        
        boolean needsPermission = false;
        for (String permission : permissions) {
            if (ContextCompat.checkSelfPermission(this, permission) != PackageManager.PERMISSION_GRANTED) {
                needsPermission = true;
                break;
            }
        }
        
        if (needsPermission) {
            ActivityCompat.requestPermissions(this, permissions, PERMISSION_REQUEST_CODE);
        }
    }
    
    /**
     * Check if all required permissions are granted
     */
    private boolean hasRequiredPermissions() {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED &&
               ContextCompat.checkSelfPermission(this, Manifest.permission.INTERNET) == PackageManager.PERMISSION_GRANTED;
    }
    
    /**
     * Check if service is currently running
     */
    private boolean isServiceRunning() {
        // Simple implementation - could be enhanced with actual service status check
        return app.isAutoStartEnabled(); // Placeholder logic
    }
    
    /**
     * Update status text
     */
    private void updateStatus(String status) {
        runOnUiThread(() -> {
            statusText.setText(status);
            Log.d(TAG, "📝 Status: " + status);
        });
    }
    
    /**
     * Update UI state based on current conditions
     */
    private void updateUIState() {
        runOnUiThread(() -> {
            boolean serviceRunning = isServiceRunning();
            boolean hasPermissions = hasRequiredPermissions();
            boolean isAdmin = devicePolicyManager.isAdminActive(deviceAdminReceiver);
            
            // Update service button
            serviceButton.setText(serviceRunning ? "🛑 Stop Service" : "🎤 Start Service");
            serviceButton.setEnabled(hasPermissions);
            
            // Update admin button
            adminButton.setText(isAdmin ? "✅ Admin Active" : "🔒 Grant Admin");
            adminButton.setEnabled(!isAdmin);
            
            // Update service status
            String serviceStatus = serviceRunning ? "🟢 Running" : "🔴 Stopped";
            serviceStatusText.setText("Service Status: " + serviceStatus);
            
            // Update battery optimization status
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                PowerManager powerManager = (PowerManager) getSystemService(Context.POWER_SERVICE);
                boolean optimized = powerManager.isIgnoringBatteryOptimizations(getPackageName());
                batteryOptimizationSwitch.setChecked(optimized);
            }
        });
    }
    
    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        
        if (requestCode == PERMISSION_REQUEST_CODE) {
            boolean allGranted = true;
            for (int result : grantResults) {
                if (result != PackageManager.PERMISSION_GRANTED) {
                    allGranted = false;
                    break;
                }
            }
            
            if (allGranted) {
                updateStatus("✅ All permissions granted");
            } else {
                updateStatus("❌ Some permissions denied - app may not work properly");
            }
            
            updateUIState();
        }
    }
    
    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        
        switch (requestCode) {
            case DEVICE_ADMIN_REQUEST:
                if (resultCode == RESULT_OK) {
                    updateStatus("✅ Device admin permissions granted");
                } else {
                    updateStatus("❌ Device admin permissions denied");
                }
                updateUIState();
                break;
                
            case BATTERY_OPTIMIZATION_REQUEST:
                updateStatus("🔋 Battery optimization settings updated");
                updateUIState();
                break;
                
            case OVERLAY_PERMISSION_REQUEST:
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && Settings.canDrawOverlays(this)) {
                    updateStatus("✅ Overlay permission granted");
                } else {
                    updateStatus("❌ Overlay permission denied");
                }
                break;
        }
    }
    
    @Override
    protected void onResume() {
        super.onResume();
        updateUIState();
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        Log.d(TAG, "🛑 Enhanced MainActivity destroyed");
    }
}
