const WebSocket = require('ws');
const http = require('http');
const url = require('url');

/**
 * Real-time Microphone Streaming Server
 * Node.js WebSocket server for audio streaming between Android devices and web clients
 */

class AudioStreamingServer {
    constructor() {
        this.connectedDevices = new Map(); // deviceId -> websocket
        this.connectedListeners = new Set(); // web clients
        this.deviceInfo = new Map(); // deviceId -> device info
        this.streamingDevices = new Set(); // currently streaming device IDs
    }

    // Register a new audio streaming device
    registerDevice(ws, deviceId, deviceName = 'Unknown Device') {
        this.connectedDevices.set(deviceId, ws);
        this.deviceInfo.set(deviceId, {
            name: deviceName,
            connectedAt: new Date().toISOString(),
            status: 'connected',
            lastSeen: Date.now()
        });

        console.log(`📱 Device registered: ${deviceId} (${deviceName})`);
        
        // Notify all listeners about new device
        this.broadcastToListeners({
            type: 'device_connected',
            device_id: deviceId,
            device_name: deviceName,
            timestamp: new Date().toISOString()
        });
    }

    // Unregister a device
    unregisterDevice(deviceId) {
        if (this.connectedDevices.has(deviceId)) {
            this.connectedDevices.delete(deviceId);
        }
        
        if (this.deviceInfo.has(deviceId)) {
            const info = this.deviceInfo.get(deviceId);
            info.status = 'disconnected';
            info.disconnectedAt = new Date().toISOString();
        }

        this.streamingDevices.delete(deviceId);

        console.log(`📱 Device disconnected: ${deviceId}`);
        
        // Notify all listeners about device disconnect
        this.broadcastToListeners({
            type: 'device_disconnected',
            device_id: deviceId,
            timestamp: new Date().toISOString()
        });
    }

    // Add a new web listener
    addListener(ws) {
        this.connectedListeners.add(ws);
        console.log(`🎧 New listener connected. Total listeners: ${this.connectedListeners.size}`);
        
        // Send current device list to new listener
        const devices = {};
        for (const [deviceId, info] of this.deviceInfo) {
            if (info.status === 'connected') {
                devices[deviceId] = {
                    ...info,
                    streaming: this.streamingDevices.has(deviceId)
                };
            }
        }
        
        ws.send(JSON.stringify({
            type: 'device_list',
            devices: devices,
            timestamp: new Date().toISOString()
        }));
    }

    // Remove a web listener
    removeListener(ws) {
        this.connectedListeners.delete(ws);
        console.log(`🎧 Listener disconnected. Total listeners: ${this.connectedListeners.size}`);
    }

    // Broadcast message to all connected listeners
    broadcastToListeners(message) {
        if (this.connectedListeners.size === 0) return;
        
        const messageStr = JSON.stringify(message);
        const disconnectedListeners = [];
        
        for (const listener of this.connectedListeners) {
            try {
                if (listener.readyState === WebSocket.OPEN) {
                    listener.send(messageStr);
                } else {
                    disconnectedListeners.push(listener);
                }
            } catch (error) {
                console.error('Error sending to listener:', error.message);
                disconnectedListeners.push(listener);
            }
        }
        
        // Remove disconnected listeners
        disconnectedListeners.forEach(listener => {
            this.connectedListeners.delete(listener);
        });
    }

    // Handle incoming audio chunk from device
    handleAudioChunk(deviceId, audioData) {
        // Add device info to audio data
        const enrichedData = {
            ...audioData,
            device_id: deviceId,
            server_timestamp: new Date().toISOString(),
            server_received_at: Date.now()
        };
        
        // Mark device as streaming
        this.streamingDevices.add(deviceId);
        
        // Update device last seen
        if (this.deviceInfo.has(deviceId)) {
            this.deviceInfo.get(deviceId).lastSeen = Date.now();
        }
        
        // Broadcast audio to all listeners
        this.broadcastToListeners({
            type: 'audio_chunk',
            data: enrichedData
        });
    }

    // Send command to specific device
    sendCommandToDevice(deviceId, command) {
        const deviceWs = this.connectedDevices.get(deviceId);
        if (deviceWs && deviceWs.readyState === WebSocket.OPEN) {
            try {
                deviceWs.send(JSON.stringify({
                    type: command,
                    timestamp: new Date().toISOString()
                }));
                return true;
            } catch (error) {
                console.error(`Error sending command to device ${deviceId}:`, error.message);
                return false;
            }
        }
        return false;
    }

    // Handle WebSocket connections
    handleConnection(ws, request) {
        let clientType = null;
        let deviceId = null;
        
        console.log('🔗 New WebSocket connection');
        
        // Send welcome message
        ws.send(JSON.stringify({
            type: 'welcome',
            message: 'Connected to Real-time Audio Streaming Server',
            timestamp: new Date().toISOString()
        }));

        ws.on('message', (data) => {
            try {
                const message = JSON.parse(data.toString());
                const messageType = message.type;
                
                switch (messageType) {
                    case 'register_device':
                        // Android device registration
                        clientType = 'device';
                        deviceId = message.device_id;
                        const deviceName = message.device_name || 'Unknown Device';
                        
                        this.registerDevice(ws, deviceId, deviceName);
                        
                        // Send confirmation
                        ws.send(JSON.stringify({
                            type: 'registration_success',
                            device_id: deviceId,
                            timestamp: new Date().toISOString()
                        }));
                        break;
                        
                    case 'register_listener':
                        // Web client registration
                        clientType = 'listener';
                        this.addListener(ws);
                        
                        // Send confirmation
                        ws.send(JSON.stringify({
                            type: 'listener_registered',
                            timestamp: new Date().toISOString()
                        }));
                        break;
                        
                    case 'audio_chunk':
                        // Audio data from device
                        if (clientType === 'device' && deviceId) {
                            this.handleAudioChunk(deviceId, message.data || {});
                        }
                        break;
                        
                    case 'start_streaming':
                        // Command from web client to start streaming from device
                        const targetDevice = message.device_id;
                        if (this.sendCommandToDevice(targetDevice, 'start_streaming')) {
                            ws.send(JSON.stringify({
                                type: 'command_sent',
                                command: 'start_streaming',
                                device_id: targetDevice,
                                success: true
                            }));
                        } else {
                            ws.send(JSON.stringify({
                                type: 'command_failed',
                                command: 'start_streaming',
                                device_id: targetDevice,
                                error: 'Device not connected'
                            }));
                        }
                        break;
                        
                    case 'stop_streaming':
                        // Command from web client to stop streaming from device
                        const stopDevice = message.device_id;
                        if (this.sendCommandToDevice(stopDevice, 'stop_streaming')) {
                            this.streamingDevices.delete(stopDevice);
                            ws.send(JSON.stringify({
                                type: 'command_sent',
                                command: 'stop_streaming',
                                device_id: stopDevice,
                                success: true
                            }));
                        }
                        break;
                        
                    case 'ping':
                        // Keep-alive ping
                        ws.send(JSON.stringify({
                            type: 'pong',
                            timestamp: new Date().toISOString()
                        }));
                        break;
                        
                    default:
                        console.log('Unknown message type:', messageType);
                }
                
            } catch (error) {
                console.error('Error parsing message:', error.message);
            }
        });

        ws.on('close', () => {
            console.log('🔌 WebSocket connection closed');
            
            // Cleanup on disconnect
            if (clientType === 'device' && deviceId) {
                this.unregisterDevice(deviceId);
            } else if (clientType === 'listener') {
                this.removeListener(ws);
            }
        });

        ws.on('error', (error) => {
            console.error('WebSocket error:', error.message);
        });
    }

    // Start the server
    start(port = 8080) {
        // Create HTTP server for health checks and web client
        const server = http.createServer((req, res) => {
            const pathname = url.parse(req.url).pathname;
            
            if (pathname === '/health') {
                res.writeHead(200, { 'Content-Type': 'application/json' });
                res.end(JSON.stringify({
                    status: 'online',
                    uptime: process.uptime(),
                    connected_devices: this.connectedDevices.size,
                    connected_listeners: this.connectedListeners.size,
                    streaming_devices: this.streamingDevices.size,
                    timestamp: new Date().toISOString()
                }));
            } else if (pathname === '/' || pathname === '/index.html') {
                // Serve the built-in web client
                res.writeHead(200, { 'Content-Type': 'text/html' });
                res.end(this.getWebClientHTML());
            } else if (pathname === '/client.js') {
                // Serve the JavaScript client
                res.writeHead(200, { 'Content-Type': 'application/javascript' });
                res.end(this.getWebClientJS());
            } else {
                res.writeHead(404);
                res.end('Not Found');
            }
        });
        
        // Create WebSocket server
        const wss = new WebSocket.Server({ server });
        
        wss.on('connection', (ws, request) => {
            this.handleConnection(ws, request);
        });
        
        // Start listening
        server.listen(port, '0.0.0.0', () => {
            console.log(`🎤 Real-time Audio Streaming Server started`);
            console.log(`📡 WebSocket Server: ws://0.0.0.0:${port}`);
            console.log(`🔍 Health Check: http://0.0.0.0:${port}/health`);
            console.log(`✅ Server ready for connections!`);
        });
        
        // Cleanup inactive devices every 30 seconds
        setInterval(() => {
            const now = Date.now();
            for (const [deviceId, info] of this.deviceInfo) {
                if (info.status === 'connected' && (now - info.lastSeen) > 60000) { // 1 minute timeout
                    console.log(`⏰ Device ${deviceId} timed out`);
                    this.unregisterDevice(deviceId);
                }
            }
        }, 30000);
    }

    // Get web client HTML
    getWebClientHTML() {
        return `
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>🎤 Real-time Microphone Streaming</title>
    <style>
        * {
            margin: 0;
            padding: 0;
            box-sizing: border-box;
        }
        body {
            font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif;
            background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
            min-height: 100vh;
            padding: 20px;
        }
        .container {
            max-width: 1200px;
            margin: 0 auto;
            background: white;
            border-radius: 15px;
            box-shadow: 0 20px 40px rgba(0,0,0,0.1);
            padding: 30px;
        }
        .header {
            text-align: center;
            margin-bottom: 30px;
        }
        .header h1 {
            color: #333;
            font-size: 2.5em;
            margin-bottom: 10px;
        }
        .header p {
            color: #666;
            font-size: 1.1em;
        }
        .status-card {
            background: #f8f9fa;
            border-radius: 10px;
            padding: 20px;
            margin-bottom: 20px;
            border-left: 5px solid #007bff;
        }
        .stats-grid {
            display: grid;
            grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
            gap: 15px;
            margin-bottom: 30px;
        }
        .stat-item {
            background: #e8f4f8;
            padding: 15px;
            border-radius: 8px;
            text-align: center;
        }
        .stat-number {
            font-size: 2em;
            font-weight: bold;
            color: #007bff;
        }
        .device-grid {
            display: grid;
            grid-template-columns: repeat(auto-fit, minmax(300px, 1fr));
            gap: 20px;
            margin-top: 20px;
        }
        .device-card {
            background: white;
            border: 2px solid #e0e0e0;
            border-radius: 12px;
            padding: 20px;
            transition: all 0.3s ease;
        }
        .device-card.streaming {
            border-color: #28a745;
            background: #f8fff9;
        }
        .device-name {
            font-size: 1.2em;
            font-weight: bold;
            margin-bottom: 8px;
            color: #333;
        }
        .device-id {
            font-size: 0.9em;
            color: #666;
            margin-bottom: 12px;
            font-family: monospace;
        }
        .device-status {
            display: inline-block;
            padding: 4px 12px;
            border-radius: 20px;
            font-size: 0.85em;
            font-weight: bold;
            margin-bottom: 15px;
        }
        .status-online {
            background: #d4edda;
            color: #155724;
        }
        .status-streaming {
            background: #d1ecf1;
            color: #0c5460;
        }
        .control-buttons {
            display: flex;
            gap: 10px;
        }
        .btn {
            padding: 8px 16px;
            border: none;
            border-radius: 6px;
            cursor: pointer;
            font-size: 0.9em;
            font-weight: 500;
            transition: all 0.2s ease;
            flex: 1;
        }
        .btn-start {
            background: #28a745;
            color: white;
        }
        .btn-start:hover {
            background: #218838;
        }
        .btn-stop {
            background: #dc3545;
            color: white;
        }
        .btn-stop:hover {
            background: #c82333;
        }
        .btn:disabled {
            opacity: 0.5;
            cursor: not-allowed;
        }
        .volume-control {
            margin: 20px 0;
        }
        .volume-slider {
            width: 100%;
            margin: 10px 0;
        }
        .no-devices {
            text-align: center;
            padding: 40px;
            color: #666;
            font-size: 1.1em;
        }
        .connection-indicator {
            position: fixed;
            top: 20px;
            right: 20px;
            padding: 10px 15px;
            border-radius: 25px;
            color: white;
            font-size: 0.9em;
            z-index: 1000;
        }
        .connected {
            background: #28a745;
        }
        .disconnected {
            background: #dc3545;
        }
        .connecting {
            background: #ffc107;
            color: #333;
        }
    </style>
</head>
<body>
    <div class="connection-indicator" id="connectionStatus">🔄 Connecting...</div>
    
    <div class="container">
        <div class="header">
            <h1>🎤 Real-time Microphone Streaming</h1>
            <p>Control and listen to connected Android devices</p>
        </div>

        <div class="status-card">
            <h3>📊 Server Statistics</h3>
            <div class="stats-grid">
                <div class="stat-item">
                    <div class="stat-number" id="connectedDevices">0</div>
                    <div>Connected Devices</div>
                </div>
                <div class="stat-item">
                    <div class="stat-number" id="streamingDevices">0</div>
                    <div>Streaming</div>
                </div>
                <div class="stat-item">
                    <div class="stat-number" id="latency">--</div>
                    <div>Latency</div>
                </div>
                <div class="stat-item">
                    <div class="stat-number" id="dataReceived">0 KB</div>
                    <div>Data Received</div>
                </div>
            </div>
        </div>

        <div class="volume-control">
            <h3>🔊 Volume Control</h3>
            <input type="range" id="volumeSlider" class="volume-slider" min="0" max="100" value="50">
            <div>Volume: <span id="volumeValue">50%</span></div>
        </div>

        <div>
            <h3>📱 Connected Devices</h3>
            <div id="devicesContainer" class="device-grid">
                <div class="no-devices">
                    No devices connected. Install the Android app to get started.
                </div>
            </div>
        </div>
    </div>

    <script src="/client.js"></script>
</body>
</html>
        `;
    }

    // Get web client JavaScript
    getWebClientJS() {
        return `
/**
 * Real-time Audio Streaming Web Client
 * Connects to WebSocket server and plays audio from Android devices
 */

class AudioStreamingClient {
    constructor() {
        this.websocket = null;
        this.isConnected = false;
        this.devices = {};
        this.audioContext = null;
        this.currentGainNode = null;
        this.volume = 0.5;
        this.statistics = {
            connectedDevices: 0,
            streamingDevices: 0,
            dataReceived: 0,
            latency: 0
        };
        
        this.initializeUI();
        this.initializeAudio();
        this.connect();
    }
    
    initializeUI() {
        this.connectionStatus = document.getElementById('connectionStatus');
        this.devicesContainer = document.getElementById('devicesContainer');
        this.volumeSlider = document.getElementById('volumeSlider');
        this.volumeValue = document.getElementById('volumeValue');
        
        this.connectedDevicesEl = document.getElementById('connectedDevices');
        this.streamingDevicesEl = document.getElementById('streamingDevices');
        this.latencyEl = document.getElementById('latency');
        this.dataReceivedEl = document.getElementById('dataReceived');
        
        this.volumeSlider.addEventListener('input', (e) => {
            this.volume = e.target.value / 100;
            this.volumeValue.textContent = e.target.value + '%';
            if (this.currentGainNode) {
                this.currentGainNode.gain.value = this.volume;
            }
        });
    }
    
    async initializeAudio() {
        try {
            document.addEventListener('click', async () => {
                if (!this.audioContext) {
                    this.audioContext = new (window.AudioContext || window.webkitAudioContext)({
                        sampleRate: 44100,
                        latencyHint: 'interactive'
                    });
                    
                    this.currentGainNode = this.audioContext.createGain();
                    this.currentGainNode.connect(this.audioContext.destination);
                    this.currentGainNode.gain.value = this.volume;
                    
                    console.log('🎵 Audio context initialized');
                }
            }, { once: true });
        } catch (error) {
            console.error('Failed to initialize audio:', error);
        }
    }
    
    connect() {
        const protocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
        const wsUrl = \`\${protocol}//\${window.location.host}\`;
        
        try {
            this.websocket = new WebSocket(wsUrl);
            this.updateConnectionStatus('connecting');
            
            this.websocket.onopen = () => {
                console.log('🔗 Connected to server');
                this.isConnected = true;
                this.updateConnectionStatus('connected');
                
                this.sendMessage({
                    type: 'register_listener',
                    timestamp: new Date().toISOString()
                });
                
                this.startKeepAlive();
            };
            
            this.websocket.onmessage = (event) => {
                this.handleMessage(JSON.parse(event.data));
            };
            
            this.websocket.onclose = () => {
                console.log('🔌 Disconnected from server');
                this.isConnected = false;
                this.updateConnectionStatus('disconnected');
                
                setTimeout(() => {
                    if (!this.isConnected) {
                        this.connect();
                    }
                }, 3000);
            };
            
            this.websocket.onerror = (error) => {
                console.error('WebSocket error:', error);
                this.updateConnectionStatus('disconnected');
            };
            
        } catch (error) {
            console.error('Failed to connect:', error);
            this.updateConnectionStatus('disconnected');
        }
    }
    
    sendMessage(message) {
        if (this.websocket && this.websocket.readyState === WebSocket.OPEN) {
            this.websocket.send(JSON.stringify(message));
        }
    }
    
    handleMessage(message) {
        switch (message.type) {
            case 'welcome':
                console.log('👋 Server welcome:', message.message);
                break;
                
            case 'listener_registered':
                console.log('✅ Registered as listener');
                break;
                
            case 'device_list':
                this.updateDeviceList(message.devices);
                break;
                
            case 'device_connected':
                this.addDevice(message.device_id, {
                    name: message.device_name,
                    status: 'connected',
                    streaming: false
                });
                break;
                
            case 'device_disconnected':
                this.removeDevice(message.device_id);
                break;
                
            case 'audio_chunk':
                this.playAudioChunk(message.data);
                break;
                
            case 'command_sent':
                console.log(\`✅ Command sent: \${message.command} to \${message.device_id}\`);
                break;
                
            case 'command_failed':
                console.error(\`❌ Command failed: \${message.error}\`);
                break;
                
            case 'pong':
                break;
                
            default:
                console.log('Unknown message type:', message.type);
        }
    }
    
    updateDeviceList(devices) {
        this.devices = devices;
        this.renderDevices();
        this.updateStatistics();
    }
    
    addDevice(deviceId, deviceInfo) {
        this.devices[deviceId] = deviceInfo;
        this.renderDevices();
        this.updateStatistics();
    }
    
    removeDevice(deviceId) {
        delete this.devices[deviceId];
        this.renderDevices();
        this.updateStatistics();
    }
    
    renderDevices() {
        const deviceCount = Object.keys(this.devices).length;
        
        if (deviceCount === 0) {
            this.devicesContainer.innerHTML = \`
                <div class="no-devices">
                    No devices connected. Install the Android app to get started.
                </div>
            \`;
            return;
        }
        
        let html = '';
        
        for (const [deviceId, device] of Object.entries(this.devices)) {
            if (device.status !== 'connected') continue;
            
            const streamingClass = device.streaming ? 'streaming' : '';
            const statusClass = device.streaming ? 'status-streaming' : 'status-online';
            const statusText = device.streaming ? '🎙️ Streaming' : '✅ Online';
            
            html += \`
                <div class="device-card \${streamingClass}">
                    <div class="device-name">\${device.name}</div>
                    <div class="device-id">\${deviceId}</div>
                    <div class="device-status \${statusClass}">\${statusText}</div>
                    <div class="control-buttons">
                        <button class="btn btn-start" onclick="audioClient.startStreaming('\${deviceId}')" 
                                \${device.streaming ? 'disabled' : ''}>
                            🎤 Start
                        </button>
                        <button class="btn btn-stop" onclick="audioClient.stopStreaming('\${deviceId}')"
                                \${!device.streaming ? 'disabled' : ''}>
                            🛑 Stop
                        </button>
                    </div>
                </div>
            \`;
        }
        
        this.devicesContainer.innerHTML = html;
    }
    
    startStreaming(deviceId) {
        this.sendMessage({
            type: 'start_streaming',
            device_id: deviceId
        });
        
        if (this.devices[deviceId]) {
            this.devices[deviceId].streaming = true;
            this.renderDevices();
        }
    }
    
    stopStreaming(deviceId) {
        this.sendMessage({
            type: 'stop_streaming',
            device_id: deviceId
        });
        
        if (this.devices[deviceId]) {
            this.devices[deviceId].streaming = false;
            this.renderDevices();
        }
    }
    
    async playAudioChunk(audioData) {
        if (!this.audioContext) {
            await this.initializeAudio();
            return;
        }
        
        try {
            const cleanBase64 = audioData.audio_data.replace(/[^A-Za-z0-9+/=]/g, '');
            const rawAudioData = atob(cleanBase64);
            const audioBytes = new Uint8Array(rawAudioData.length);
            
            for (let i = 0; i < rawAudioData.length; i++) {
                audioBytes[i] = rawAudioData.charCodeAt(i);
            }
            
            const audioFloat32 = new Float32Array(audioBytes.length / 2);
            const dataView = new DataView(audioBytes.buffer);
            
            for (let i = 0; i < audioFloat32.length; i++) {
                const sample = dataView.getInt16(i * 2, true);
                audioFloat32[i] = sample / 32768.0;
            }
            
            const sampleRate = audioData.sample_rate || 16000;
            const audioBuffer = this.audioContext.createBuffer(1, audioFloat32.length, sampleRate);
            audioBuffer.copyToChannel(audioFloat32, 0);
            
            const source = this.audioContext.createBufferSource();
            source.buffer = audioBuffer;
            source.connect(this.currentGainNode);
            source.start();
            
            this.updateLatency(audioData);
            this.statistics.dataReceived += audioBytes.length;
            
        } catch (error) {
            console.error('Error playing audio chunk:', error);
        }
    }
    
    updateLatency(audioData) {
        const now = Date.now();
        const deviceTimestamp = audioData.timestamp || now;
        const latency = now - deviceTimestamp;
        
        this.statistics.latency = Math.max(0, latency);
    }
    
    updateStatistics() {
        const connectedCount = Object.values(this.devices).filter(d => d.status === 'connected').length;
        const streamingCount = Object.values(this.devices).filter(d => d.streaming).length;
        
        this.statistics.connectedDevices = connectedCount;
        this.statistics.streamingDevices = streamingCount;
        
        this.connectedDevicesEl.textContent = this.statistics.connectedDevices;
        this.streamingDevicesEl.textContent = this.statistics.streamingDevices;
        this.latencyEl.textContent = this.statistics.latency > 0 ? \`\${this.statistics.latency}ms\` : '--';
        this.dataReceivedEl.textContent = \`\${Math.round(this.statistics.dataReceived / 1024)} KB\`;
    }
    
    updateConnectionStatus(status) {
        const statusEl = this.connectionStatus;
        
        statusEl.classList.remove('connecting', 'connected', 'disconnected');
        
        switch (status) {
            case 'connecting':
                statusEl.classList.add('connecting');
                statusEl.innerHTML = '🔄 Connecting...';
                break;
                
            case 'connected':
                statusEl.classList.add('connected');
                statusEl.innerHTML = '✅ Connected';
                break;
                
            case 'disconnected':
                statusEl.classList.add('disconnected');
                statusEl.innerHTML = '❌ Disconnected';
                break;
        }
    }
    
    startKeepAlive() {
        setInterval(() => {
            if (this.isConnected) {
                this.sendMessage({
                    type: 'ping',
                    timestamp: Date.now()
                });
            }
        }, 30000);
    }
}

// Initialize client when page loads
let audioClient;

document.addEventListener('DOMContentLoaded', () => {
    audioClient = new AudioStreamingClient();
    
    setInterval(() => {
        audioClient.updateStatistics();
    }, 1000);
});
        `;
    }
}

// Start the server
const port = process.env.PORT || 8080;
const audioServer = new AudioStreamingServer();
audioServer.start(port);

// Graceful shutdown
process.on('SIGTERM', () => {
    console.log('🛑 Server shutting down...');
    process.exit(0);
});

process.on('SIGINT', () => {
    console.log('🛑 Server shutting down...');
    process.exit(0);
});
