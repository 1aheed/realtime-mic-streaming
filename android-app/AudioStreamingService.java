package com.realtimemic;

import android.app.*;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.*;
import android.util.Base64;
import android.util.Log;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import org.json.JSONObject;
import java.io.*;
import java.net.Socket;
import java.net.URI;
import java.nio.ByteBuffer;
import java.util.concurrent.*;

/**
 * Advanced Background Audio Streaming Service
 * Multi-layered persistence with foreground service, wake locks, and crash recovery
 */
public class AudioStreamingService extends Service {
    
    private static final String TAG = "AudioStreamingService";
    
    // Service actions
    public static final String ACTION_START_SERVICE = "START_AUDIO_SERVICE";
    public static final String ACTION_STOP_SERVICE = "STOP_AUDIO_SERVICE";
    public static final String ACTION_START_STREAMING = "START_STREAMING";
    public static final String ACTION_STOP_STREAMING = "STOP_STREAMING";
    
    // Foreground notification
    private static final int NOTIFICATION_ID = 1001;
    
    // Audio configuration
    private static final int SAMPLE_RATE = 16000;
    private static final int CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO;
    private static final int AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT;
    
    // Service state
    private boolean isServiceRunning = false;
    private boolean isStreaming = false;
    private boolean shouldReconnect = true;
    
    // Audio recording
    private AudioRecord audioRecord;
    private int bufferSize;
    private PowerManager.WakeLock wakeLock;
    
    // WebSocket connection
    private Socket socket;
    private BufferedReader reader;
    private PrintWriter writer;
    private boolean isConnected = false;
    
    // Device info
    private String deviceId;
    private String deviceName;
    private String serverUrl;
    
    // Threading
    private ExecutorService executorService;
    private Future<?> connectionTask;
    private Future<?> streamingTask;
    private Future<?> keepAliveTask;
    
    // Crash recovery
    private int consecutiveCrashes = 0;
    private long lastCrashTime = 0;
    private static final int MAX_CONSECUTIVE_CRASHES = 5;
    private static final long CRASH_RESET_TIME = 300000; // 5 minutes
    
    // Connection retry
    private int reconnectAttempts = 0;
    private static final int MAX_RECONNECT_ATTEMPTS = 10;
    private static final long RECONNECT_DELAY = 5000; // 5 seconds
    
    @Override
    public void onCreate() {
        super.onCreate();
        Log.d(TAG, "🎤 Audio Streaming Service created");
        
        // Initialize components
        initializeService();
        
        // Setup crash recovery
        setupCrashRecovery();
    }
    
    /**
     * Initialize service components
     */
    private void initializeService() {
        // Generate device info
        deviceId = "android_" + Build.MODEL.replaceAll("\\s", "_") + "_" + System.currentTimeMillis();
        deviceName = Build.MODEL + " (" + Build.MANUFACTURER + ")";
        
        // Get server URL from application
        RealTimeMicApplication app = (RealTimeMicApplication) getApplication();
        serverUrl = app.getServerUrl();
        
        // Initialize audio
        bufferSize = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT) * 2;
        
        // Initialize threading
        executorService = Executors.newFixedThreadPool(5);
        
        // Initialize wake lock
        initializeWakeLock();
        
        Log.d(TAG, "✅ Service components initialized");
    }
    
    /**
     * Initialize wake lock for persistent operation
     */
    private void initializeWakeLock() {
        try {
            PowerManager powerManager = (PowerManager) getSystemService(Context.POWER_SERVICE);
            wakeLock = powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK | PowerManager.ON_AFTER_RELEASE,
                "RealTimeMic::ServiceWakeLock"
            );
            
            wakeLock.setReferenceCounted(false);
            Log.d(TAG, "🔋 Wake lock initialized");
        } catch (Exception e) {
            Log.e(TAG, "Failed to initialize wake lock: " + e.getMessage());
        }
    }
    
    /**
     * Setup crash recovery mechanism
     */
    private void setupCrashRecovery() {
        Thread.setDefaultUncaughtExceptionHandler((thread, exception) -> {
            Log.e(TAG, "💥 Service crash in thread " + thread.getName(), exception);
            
            // Track crash statistics
            long currentTime = System.currentTimeMillis();
            if (currentTime - lastCrashTime > CRASH_RESET_TIME) {
                consecutiveCrashes = 1;
            } else {
                consecutiveCrashes++;
            }
            lastCrashTime = currentTime;
            
            // Restart if not too many consecutive crashes
            if (consecutiveCrashes <= MAX_CONSECUTIVE_CRASHES) {
                Log.d(TAG, "🔄 Attempting crash recovery (attempt " + consecutiveCrashes + ")");
                restartService();
            } else {
                Log.e(TAG, "❌ Too many consecutive crashes, stopping service");
                stopSelf();
            }
        });
    }
    
    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            String action = intent.getAction();
            Log.d(TAG, "📨 Received action: " + action);
            
            switch (action) {
                case ACTION_START_SERVICE:
                    startForegroundService();
                    connectToServer();
                    break;
                case ACTION_STOP_SERVICE:
                    stopForegroundService();
                    break;
                case ACTION_START_STREAMING:
                    startAudioStreaming();
                    break;
                case ACTION_STOP_STREAMING:
                    stopAudioStreaming();
                    break;
            }
        } else {
            // Restart scenario
            Log.d(TAG, "🔄 Service restarted by system");
            startForegroundService();
            connectToServer();
        }
        
        // Return START_STICKY for maximum persistence
        return START_STICKY;
    }
    
    /**
     * Start foreground service with persistent notification
     */
    private void startForegroundService() {
        if (isServiceRunning) return;
        
        // Acquire wake lock
        if (wakeLock != null && !wakeLock.isHeld()) {
            wakeLock.acquire();
            Log.d(TAG, "🔋 Service wake lock acquired");
        }
        
        // Create foreground notification
        Notification notification = createForegroundNotification();
        startForeground(NOTIFICATION_ID, notification);
        
        isServiceRunning = true;
        Log.d(TAG, "🚀 Foreground service started");
        
        // Start keep-alive mechanism
        startKeepAlive();
    }
    
    /**
     * Create foreground notification
     */
    private Notification createForegroundNotification() {
        Intent notificationIntent = new Intent(this, MainActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(
            this, 0, notificationIntent, 
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
        
        String statusText = isConnected ? 
            (isStreaming ? "🎙️ Streaming audio" : "✅ Connected - Ready") : 
            "🔄 Connecting...";
        
        return new NotificationCompat.Builder(this, RealTimeMicApplication.CHANNEL_FOREGROUND_SERVICE)
            .setContentTitle("Real-time Mic Streaming")
            .setContentText(statusText)
            .setSmallIcon(R.drawable.ic_mic)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build();
    }
    
    /**
     * Connect to WebSocket server
     */
    private void connectToServer() {
        if (isConnected || connectionTask != null) return;
        
        connectionTask = executorService.submit(() -> {
            while (shouldReconnect && reconnectAttempts < MAX_RECONNECT_ATTEMPTS) {
                try {
                    Log.d(TAG, "🔗 Attempting connection (attempt " + (reconnectAttempts + 1) + ")");
                    
                    if (performConnection()) {
                        reconnectAttempts = 0; // Reset on successful connection
                        updateNotification();
                        
                        // Start message listener
                        startMessageListener();
                        break;
                    }
                    
                } catch (Exception e) {
                    Log.e(TAG, "Connection attempt failed: " + e.getMessage());
                }
                
                reconnectAttempts++;
                
                if (reconnectAttempts < MAX_RECONNECT_ATTEMPTS) {
                    try {
                        Thread.sleep(RECONNECT_DELAY * reconnectAttempts); // Exponential backoff
                    } catch (InterruptedException e) {
                        break;
                    }
                }
            }
            
            connectionTask = null;
        });
    }
    
    /**
     * Perform actual WebSocket connection
     */
    private boolean performConnection() {
        try {
            // Parse server URL
            URI uri = URI.create(serverUrl);
            String host = uri.getHost();
            int port = uri.getPort();
            if (port == -1) {
                port = uri.getScheme().equals("wss") ? 443 : 80;
            }
            
            // Create socket connection
            socket = new Socket(host, port);
            socket.setSoTimeout(30000); // 30 second timeout
            
            reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            writer = new PrintWriter(new OutputStreamWriter(socket.getOutputStream()), true);
            
            // Perform WebSocket handshake
            if (performWebSocketHandshake(host)) {
                isConnected = true;
                Log.d(TAG, "✅ Connected to server");
                
                // Register device
                registerDevice();
                return true;
            }
            
        } catch (Exception e) {
            Log.e(TAG, "Connection failed: " + e.getMessage());
            cleanupConnection();
        }
        
        return false;
    }
    
    /**
     * WebSocket handshake
     */
    private boolean performWebSocketHandshake(String host) {
        try {
            String key = Base64.encodeToString(("RealTimeMic" + System.currentTimeMillis()).getBytes(), Base64.NO_WRAP);
            
            writer.println("GET / HTTP/1.1");
            writer.println("Host: " + host);
            writer.println("Upgrade: websocket");
            writer.println("Connection: Upgrade");
            writer.println("Sec-WebSocket-Key: " + key);
            writer.println("Sec-WebSocket-Version: 13");
            writer.println();
            
            String line;
            while ((line = reader.readLine()) != null && !line.isEmpty()) {
                if (line.startsWith("HTTP/1.1 101")) {
                    return true;
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Handshake failed: " + e.getMessage());
        }
        
        return false;
    }
    
    /**
     * Register device with server
     */
    private void registerDevice() {
        try {
            JSONObject message = new JSONObject();
            message.put("type", "register_device");
            message.put("device_id", deviceId);
            message.put("device_name", deviceName);
            message.put("timestamp", System.currentTimeMillis());
            
            sendWebSocketMessage(message.toString());
            Log.d(TAG, "📱 Device registered");
        } catch (Exception e) {
            Log.e(TAG, "Failed to register device: " + e.getMessage());
        }
    }
    
    /**
     * Send WebSocket message
     */
    private void sendWebSocketMessage(String message) {
        try {
            byte[] messageBytes = message.getBytes("UTF-8");
            ByteBuffer buffer = ByteBuffer.allocate(messageBytes.length + 10);
            
            buffer.put((byte) 0x81); // Text frame
            
            if (messageBytes.length < 126) {
                buffer.put((byte) (messageBytes.length | 0x80));
            } else {
                buffer.put((byte) (126 | 0x80));
                buffer.putShort((short) messageBytes.length);
            }
            
            // Masking key
            byte[] mask = new byte[4];
            for (int i = 0; i < 4; i++) {
                mask[i] = (byte) (Math.random() * 256);
            }
            buffer.put(mask);
            
            // Masked payload
            for (int i = 0; i < messageBytes.length; i++) {
                buffer.put((byte) (messageBytes[i] ^ mask[i % 4]));
            }
            
            socket.getOutputStream().write(buffer.array(), 0, buffer.position());
            socket.getOutputStream().flush();
            
        } catch (Exception e) {
            Log.e(TAG, "Failed to send message: " + e.getMessage());
            handleConnectionError();
        }
    }
    
    /**
     * Message listener thread
     */
    private void startMessageListener() {
        executorService.submit(() -> {
            try {
                while (isConnected && socket != null && !socket.isClosed()) {
                    int firstByte = socket.getInputStream().read();
                    if (firstByte == -1) break;
                    
                    int secondByte = socket.getInputStream().read();
                    if (secondByte == -1) break;
                    
                    int payloadLength = secondByte & 0x7F;
                    if (payloadLength == 126) {
                        byte[] lengthBytes = new byte[2];
                        socket.getInputStream().read(lengthBytes);
                        payloadLength = ((lengthBytes[0] & 0xFF) << 8) | (lengthBytes[1] & 0xFF);
                    }
                    
                    byte[] payload = new byte[payloadLength];
                    socket.getInputStream().read(payload);
                    
                    String message = new String(payload, "UTF-8");
                    handleServerMessage(message);
                }
            } catch (Exception e) {
                Log.e(TAG, "Message listener error: " + e.getMessage());
                handleConnectionError();
            }
        });
    }
    
    /**
     * Handle messages from server
     */
    private void handleServerMessage(String message) {
        try {
            JSONObject json = new JSONObject(message);
            String type = json.getString("type");
            
            switch (type) {
                case "registration_success":
                    Log.d(TAG, "✅ Device registered successfully");
                    break;
                case "start_streaming":
                    startAudioStreaming();
                    break;
                case "stop_streaming":
                    stopAudioStreaming();
                    break;
                case "pong":
                    // Keep-alive response
                    break;
            }
        } catch (Exception e) {
            Log.e(TAG, "Error handling message: " + e.getMessage());
        }
    }
    
    /**
     * Start audio streaming
     */
    private void startAudioStreaming() {
        if (isStreaming || streamingTask != null) return;
        
        if (ActivityCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Log.e(TAG, "No microphone permission");
            return;
        }
        
        try {
            audioRecord = new AudioRecord(
                MediaRecorder.AudioSource.MIC,
                SAMPLE_RATE,
                CHANNEL_CONFIG,
                AUDIO_FORMAT,
                bufferSize
            );
            
            if (audioRecord.getState() != AudioRecord.STATE_INITIALIZED) {
                Log.e(TAG, "AudioRecord initialization failed");
                return;
            }
            
            audioRecord.startRecording();
            isStreaming = true;
            
            Log.d(TAG, "🎙️ Audio streaming started");
            updateNotification();
            
            // Start streaming thread
            streamingTask = executorService.submit(this::streamAudioData);
            
        } catch (Exception e) {
            Log.e(TAG, "Failed to start audio streaming: " + e.getMessage());
        }
    }
    
    /**
     * Stream audio data
     */
    private void streamAudioData() {
        byte[] audioBuffer = new byte[bufferSize];
        
        while (isStreaming && audioRecord != null) {
            try {
                int bytesRead = audioRecord.read(audioBuffer, 0, bufferSize);
                
                if (bytesRead > 0 && isConnected) {
                    String encodedAudio = Base64.encodeToString(audioBuffer, 0, bytesRead, Base64.NO_WRAP);
                    
                    JSONObject message = new JSONObject();
                    message.put("type", "audio_chunk");
                    
                    JSONObject data = new JSONObject();
                    data.put("audio_data", encodedAudio);
                    data.put("sample_rate", SAMPLE_RATE);
                    data.put("timestamp", System.currentTimeMillis());
                    data.put("size", bytesRead);
                    
                    message.put("data", data);
                    sendWebSocketMessage(message.toString());
                }
                
                Thread.sleep(20); // 50 FPS
                
            } catch (Exception e) {
                Log.e(TAG, "Streaming error: " + e.getMessage());
                break;
            }
        }
    }
    
    /**
     * Stop audio streaming
     */
    private void stopAudioStreaming() {
        isStreaming = false;
        
        if (audioRecord != null) {
            try {
                audioRecord.stop();
                audioRecord.release();
                audioRecord = null;
                Log.d(TAG, "🛑 Audio streaming stopped");
            } catch (Exception e) {
                Log.e(TAG, "Error stopping audio: " + e.getMessage());
            }
        }
        
        if (streamingTask != null) {
            streamingTask.cancel(true);
            streamingTask = null;
        }
        
        updateNotification();
    }
    
    /**
     * Start keep-alive mechanism
     */
    private void startKeepAlive() {
        keepAliveTask = executorService.scheduleAtFixedRate(() -> {
            if (isConnected) {
                try {
                    JSONObject ping = new JSONObject();
                    ping.put("type", "ping");
                    ping.put("timestamp", System.currentTimeMillis());
                    sendWebSocketMessage(ping.toString());
                } catch (Exception e) {
                    Log.e(TAG, "Keep-alive failed: " + e.getMessage());
                    handleConnectionError();
                }
            } else if (shouldReconnect) {
                connectToServer();
            }
        }, 30, 30, TimeUnit.SECONDS);
    }
    
    /**
     * Handle connection error
     */
    private void handleConnectionError() {
        if (!shouldReconnect) return;
        
        Log.w(TAG, "⚠️ Connection error detected");
        cleanupConnection();
        
        // Attempt reconnection after delay
        executorService.schedule(() -> {
            if (shouldReconnect) {
                connectToServer();
            }
        }, RECONNECT_DELAY, TimeUnit.MILLISECONDS);
    }
    
    /**
     * Cleanup connection resources
     */
    private void cleanupConnection() {
        isConnected = false;
        
        try {
            if (reader != null) reader.close();
            if (writer != null) writer.close();
            if (socket != null) socket.close();
        } catch (Exception e) {
            Log.e(TAG, "Error cleaning up connection: " + e.getMessage());
        }
        
        reader = null;
        writer = null;
        socket = null;
        
        updateNotification();
    }
    
    /**
     * Update foreground notification
     */
    private void updateNotification() {
        if (isServiceRunning) {
            Notification notification = createForegroundNotification();
            NotificationManager notificationManager = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            notificationManager.notify(NOTIFICATION_ID, notification);
        }
    }
    
    /**
     * Stop foreground service
     */
    private void stopForegroundService() {
        shouldReconnect = false;
        
        stopAudioStreaming();
        cleanupConnection();
        
        if (keepAliveTask != null) {
            keepAliveTask.cancel(true);
            keepAliveTask = null;
        }
        
        if (wakeLock != null && wakeLock.isHeld()) {
            wakeLock.release();
            Log.d(TAG, "🔋 Wake lock released");
        }
        
        stopForeground(true);
        isServiceRunning = false;
        
        Log.d(TAG, "🛑 Foreground service stopped");
    }
    
    /**
     * Restart service
     */
    private void restartService() {
        new Handler(Looper.getMainLooper()).post(() -> {
            Intent restartIntent = new Intent(this, AudioStreamingService.class);
            restartIntent.setAction(ACTION_START_SERVICE);
            startService(restartIntent);
        });
    }
    
    @Override
    public IBinder onBind(Intent intent) {
        return null; // Not a bound service
    }
    
    @Override
    public void onDestroy() {
        Log.d(TAG, "🛑 Service destroying");
        
        stopForegroundService();
        
        if (executorService != null) {
            executorService.shutdownNow();
        }
        
        super.onDestroy();
        
        // Restart if needed
        RealTimeMicApplication app = (RealTimeMicApplication) getApplication();
        if (app.isAutoStartEnabled()) {
            Log.d(TAG, "🔄 Auto-restarting service");
            restartService();
        }
    }
    
    @Override
    public void onTaskRemoved(Intent rootIntent) {
        super.onTaskRemoved(rootIntent);
        Log.d(TAG, "📱 Task removed - keeping service alive");
        
        // Don't stop the service when task is removed
        // Service continues in background
    }
}
