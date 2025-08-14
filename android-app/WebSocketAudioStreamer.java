package com.realtimemic;

import android.Manifest;
import android.content.pm.PackageManager;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.os.Build;
import android.util.Base64;
import android.util.Log;
import androidx.core.app.ActivityCompat;

import org.json.JSONObject;

import java.io.*;
import java.net.Socket;
import java.net.URI;
import java.nio.ByteBuffer;
import java.security.MessageDigest;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Simple WebSocket Audio Streamer for Android
 * Connects to Node.js WebSocket server and streams microphone audio in real-time
 */
public class WebSocketAudioStreamer {
    
    private static final String TAG = "WebSocketAudioStreamer";
    
    // Audio configuration
    private static final int SAMPLE_RATE = 8000;
    private static final int CHANNEL_CONFIG = AudioFormat.CHANNEL_IN_MONO;
    private static final int AUDIO_FORMAT = AudioFormat.ENCODING_PCM_16BIT;
    
    // WebSocket configuration
    private String serverUrl = "ws://your-railway-url.railway.app"; // Replace with your Railway URL
    private String deviceId;
    private String deviceName;
    
    // Audio recording
    private AudioRecord audioRecord;
    private boolean isRecording = false;
    private boolean isStreaming = false;
    private int bufferSize;
    
    // WebSocket connection
    private Socket socket;
    private BufferedReader reader;
    private PrintWriter writer;
    private boolean isConnected = false;
    
    // Threading
    private ExecutorService executor;
    
    public WebSocketAudioStreamer(String deviceId, String deviceName) {
        this.deviceId = deviceId;
        this.deviceName = deviceName;
        this.executor = Executors.newFixedThreadPool(3);
        
        // Initialize audio recording
        this.bufferSize = AudioRecord.getMinBufferSize(SAMPLE_RATE, CHANNEL_CONFIG, AUDIO_FORMAT) * 2;
        
        Log.d(TAG, "WebSocket Audio Streamer initialized for device: " + deviceId);
    }
    
    /**
     * Connect to WebSocket server
     */
    public boolean connect() {
        if (isConnected) {
            return true;
        }
        
        executor.execute(() -> {
            try {
                // Parse WebSocket URL
                URI uri = URI.create(serverUrl);
                String host = uri.getHost();
                int port = uri.getPort();
                if (port == -1) {
                    port = uri.getScheme().equals("wss") ? 443 : 80;
                }
                
                Log.d(TAG, "Connecting to " + host + ":" + port);
                
                // Create socket connection
                socket = new Socket(host, port);
                reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
                writer = new PrintWriter(new OutputStreamWriter(socket.getOutputStream()), true);
                
                // Perform WebSocket handshake
                if (performWebSocketHandshake(host)) {
                    isConnected = true;
                    Log.d(TAG, "✅ Connected to WebSocket server");
                    
                    // Register device
                    registerDevice();
                    
                    // Start message listener
                    startMessageListener();
                    
                } else {
                    Log.e(TAG, "WebSocket handshake failed");
                    disconnect();
                }
                
            } catch (Exception e) {
                Log.e(TAG, "Connection failed: " + e.getMessage());
                isConnected = false;
            }
        });
        
        return isConnected;
    }
    
    /**
     * Perform WebSocket handshake
     */
    private boolean performWebSocketHandshake(String host) {
        try {
            // Generate WebSocket key
            String key = Base64.encodeToString(("RealtimeMic" + System.currentTimeMillis()).getBytes(), Base64.NO_WRAP);
            
            // Send handshake request
            writer.println("GET / HTTP/1.1");
            writer.println("Host: " + host);
            writer.println("Upgrade: websocket");
            writer.println("Connection: Upgrade");
            writer.println("Sec-WebSocket-Key: " + key);
            writer.println("Sec-WebSocket-Version: 13");
            writer.println();
            
            // Read response
            String line;
            boolean upgradeConfirmed = false;
            while ((line = reader.readLine()) != null && !line.isEmpty()) {
                if (line.startsWith("HTTP/1.1 101")) {
                    upgradeConfirmed = true;
                }
                Log.d(TAG, "Handshake response: " + line);
            }
            
            return upgradeConfirmed;
            
        } catch (Exception e) {
            Log.e(TAG, "Handshake error: " + e.getMessage());
            return false;
        }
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
            Log.d(TAG, "Device registration sent");
            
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
            
            // WebSocket frame format: FIN(1) + RSV(3) + OPCODE(4) = 0x81 for text
            buffer.put((byte) 0x81);
            
            // Payload length and masking
            if (messageBytes.length < 126) {
                buffer.put((byte) (messageBytes.length | 0x80)); // Set mask bit
            } else {
                buffer.put((byte) (126 | 0x80));
                buffer.putShort((short) messageBytes.length);
            }
            
            // Masking key (required for client-to-server)
            byte[] mask = new byte[4];
            mask[0] = (byte) (Math.random() * 256);
            mask[1] = (byte) (Math.random() * 256);
            mask[2] = (byte) (Math.random() * 256);
            mask[3] = (byte) (Math.random() * 256);
            buffer.put(mask);
            
            // Masked payload
            for (int i = 0; i < messageBytes.length; i++) {
                buffer.put((byte) (messageBytes[i] ^ mask[i % 4]));
            }
            
            // Send frame
            socket.getOutputStream().write(buffer.array(), 0, buffer.position());
            socket.getOutputStream().flush();
            
        } catch (Exception e) {
            Log.e(TAG, "Failed to send WebSocket message: " + e.getMessage());
        }
    }
    
    /**
     * Start message listener thread
     */
    private void startMessageListener() {
        executor.execute(() -> {
            try {
                while (isConnected && socket != null && !socket.isClosed()) {
                    // Read WebSocket frames
                    int firstByte = socket.getInputStream().read();
                    if (firstByte == -1) break;
                    
                    int secondByte = socket.getInputStream().read();
                    if (secondByte == -1) break;
                    
                    // Parse frame length
                    int payloadLength = secondByte & 0x7F;
                    if (payloadLength == 126) {
                        byte[] lengthBytes = new byte[2];
                        socket.getInputStream().read(lengthBytes);
                        payloadLength = ((lengthBytes[0] & 0xFF) << 8) | (lengthBytes[1] & 0xFF);
                    }
                    
                    // Read payload
                    byte[] payload = new byte[payloadLength];
                    socket.getInputStream().read(payload);
                    
                    String message = new String(payload, "UTF-8");
                    handleServerMessage(message);
                }
            } catch (Exception e) {
                Log.e(TAG, "Message listener error: " + e.getMessage());
                disconnect();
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
            
            Log.d(TAG, "Received message: " + type);
            
            switch (type) {
                case "registration_success":
                    Log.d(TAG, "✅ Device registered successfully");
                    break;
                    
                case "start_streaming":
                    Log.d(TAG, "📡 Start streaming command received");
                    startAudioStreaming();
                    break;
                    
                case "stop_streaming":
                    Log.d(TAG, "🛑 Stop streaming command received");
                    stopAudioStreaming();
                    break;
                    
                case "welcome":
                    Log.d(TAG, "👋 Server welcome: " + json.optString("message"));
                    break;
                    
                case "pong":
                    // Keep-alive response
                    break;
                    
                default:
                    Log.d(TAG, "Unknown message type: " + type);
            }
            
        } catch (Exception e) {
            Log.e(TAG, "Error handling server message: " + e.getMessage());
        }
    }
    
    /**
     * Start audio streaming
     */
    public void startAudioStreaming() {
        if (isStreaming) return;
        
        // Check microphone permission
        if (ActivityCompat.checkSelfPermission(null, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            Log.e(TAG, "Microphone permission not granted");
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
            isRecording = true;
            isStreaming = true;
            
            Log.d(TAG, "🎤 Started audio streaming");
            
            // Start audio streaming thread
            executor.execute(this::streamAudioData);
            
        } catch (Exception e) {
            Log.e(TAG, "Failed to start audio streaming: " + e.getMessage());
        }
    }
    
    /**
     * Stream audio data to server
     */
    private void streamAudioData() {
        byte[] audioBuffer = new byte[bufferSize];
        
        while (isRecording && isStreaming) {
            try {
                int bytesRead = audioRecord.read(audioBuffer, 0, bufferSize);
                
                if (bytesRead > 0) {
                    // Encode audio data to Base64
                    String encodedAudio = Base64.encodeToString(audioBuffer, 0, bytesRead, Base64.NO_WRAP);
                    
                    // Create audio chunk message
                    JSONObject message = new JSONObject();
                    message.put("type", "audio_chunk");
                    
                    JSONObject data = new JSONObject();
                    data.put("audio_data", encodedAudio);
                    data.put("sample_rate", SAMPLE_RATE);
                    data.put("timestamp", System.currentTimeMillis());
                    data.put("size", bytesRead);
                    
                    message.put("data", data);
                    
                    // Send to server
                    sendWebSocketMessage(message.toString());
                }
                
                // Small delay to prevent overwhelming the server
                Thread.sleep(20); // 20ms = ~50 chunks per second
                
            } catch (Exception e) {
                Log.e(TAG, "Error streaming audio: " + e.getMessage());
                break;
            }
        }
    }
    
    /**
     * Stop audio streaming
     */
    public void stopAudioStreaming() {
        if (!isStreaming) return;
        
        isStreaming = false;
        isRecording = false;
        
        if (audioRecord != null) {
            try {
                audioRecord.stop();
                audioRecord.release();
                audioRecord = null;
                Log.d(TAG, "🛑 Stopped audio streaming");
            } catch (Exception e) {
                Log.e(TAG, "Error stopping audio record: " + e.getMessage());
            }
        }
    }
    
    /**
     * Disconnect from server
     */
    public void disconnect() {
        isConnected = false;
        
        // Stop streaming
        stopAudioStreaming();
        
        // Close connections
        try {
            if (writer != null) writer.close();
            if (reader != null) reader.close();
            if (socket != null) socket.close();
        } catch (Exception e) {
            Log.e(TAG, "Error closing connections: " + e.getMessage());
        }
        
        Log.d(TAG, "Disconnected from server");
    }
    
    /**
     * Check connection status
     */
    public boolean isConnected() {
        return isConnected;
    }
    
    /**
     * Check streaming status
     */
    public boolean isStreaming() {
        return isStreaming;
    }
}
