package com.realtimemic;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.os.Build;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

/**
 * Simple MainActivity for Real-time Microphone Streaming
 * Minimal UI with connect/disconnect and streaming controls
 */
public class MainActivity extends AppCompatActivity {
    
    private static final int PERMISSION_REQUEST_CODE = 1;
    
    private WebSocketAudioStreamer audioStreamer;
    private TextView statusText;
    private Button connectButton;
    private Button streamButton;
    
    private String deviceId;
    private String deviceName;
    
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        
        // Generate device ID and name
        deviceId = "android_" + Build.MODEL.replaceAll("\\s", "_") + "_" + System.currentTimeMillis();
        deviceName = Build.MODEL + " (" + Build.MANUFACTURER + ")";
        
        // Initialize UI
        initializeUI();
        
        // Request permissions
        requestPermissions();
    }
    
    private void initializeUI() {
        statusText = findViewById(R.id.statusText);
        connectButton = findViewById(R.id.connectButton);
        streamButton = findViewById(R.id.streamButton);
        
        // Set initial states
        updateStatus("Ready to connect");
        streamButton.setEnabled(false);
        
        // Connect button
        connectButton.setOnClickListener(v -> {
            if (audioStreamer == null || !audioStreamer.isConnected()) {
                connectToServer();
            } else {
                disconnectFromServer();
            }
        });
        
        // Stream button
        streamButton.setOnClickListener(v -> {
            if (audioStreamer != null && audioStreamer.isConnected()) {
                if (audioStreamer.isStreaming()) {
                    audioStreamer.stopAudioStreaming();
                    updateStreamButton(false);
                } else {
                    audioStreamer.startAudioStreaming();
                    updateStreamButton(true);
                }
            }
        });
    }
    
    private void connectToServer() {
        updateStatus("Connecting...");
        connectButton.setEnabled(false);
        
        audioStreamer = new WebSocketAudioStreamer(deviceId, deviceName);
        
        // Connect in background thread
        new Thread(() -> {
            boolean connected = audioStreamer.connect();
            
            runOnUiThread(() -> {
                if (connected) {
                    updateStatus("Connected to server");
                    connectButton.setText("Disconnect");
                    connectButton.setEnabled(true);
                    streamButton.setEnabled(true);
                } else {
                    updateStatus("Connection failed");
                    connectButton.setEnabled(true);
                    Toast.makeText(this, "Failed to connect to server", Toast.LENGTH_SHORT).show();
                }
            });
        }).start();
    }
    
    private void disconnectFromServer() {
        if (audioStreamer != null) {
            audioStreamer.disconnect();
        }
        
        updateStatus("Disconnected");
        connectButton.setText("Connect");
        connectButton.setEnabled(true);
        streamButton.setEnabled(false);
        updateStreamButton(false);
    }
    
    private void updateStatus(String status) {
        runOnUiThread(() -> {
            statusText.setText(status);
        });
    }
    
    private void updateStreamButton(boolean streaming) {
        runOnUiThread(() -> {
            if (streaming) {
                streamButton.setText("Stop Streaming");
                streamButton.setBackgroundColor(getResources().getColor(android.R.color.holo_red_dark));
                updateStatus("Streaming audio...");
            } else {
                streamButton.setText("Start Streaming");
                streamButton.setBackgroundColor(getResources().getColor(android.R.color.holo_green_dark));
                updateStatus("Connected - Ready to stream");
            }
        });
    }
    
    private void requestPermissions() {
        String[] permissions = {
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.INTERNET,
            Manifest.permission.ACCESS_NETWORK_STATE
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
            
            if (!allGranted) {
                Toast.makeText(this, "Microphone permission is required for audio streaming", Toast.LENGTH_LONG).show();
                finish();
            }
        }
    }
    
    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (audioStreamer != null) {
            audioStreamer.disconnect();
        }
    }
}
