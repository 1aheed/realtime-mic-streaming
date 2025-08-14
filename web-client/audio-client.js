/**
 * Real-time Audio Streaming Client
 * WebSocket client for receiving and playing audio streams from Android devices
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
    }
    
    // Initialize the web interface
    initializeUI() {
        // Get DOM elements
        this.connectionStatus = document.getElementById('connectionStatus');
        this.devicesContainer = document.getElementById('devicesContainer');
        this.volumeSlider = document.getElementById('volumeSlider');
        this.volumeValue = document.getElementById('volumeValue');
        
        // Statistics elements
        this.connectedDevicesEl = document.getElementById('connectedDevices');
        this.streamingDevicesEl = document.getElementById('streamingDevices');
        this.latencyEl = document.getElementById('latency');
        this.dataReceivedEl = document.getElementById('dataReceived');
        
        // Setup volume control
        this.volumeSlider.addEventListener('input', (e) => {
            this.volume = e.target.value / 100;
            this.volumeValue.textContent = e.target.value + '%';
            if (this.currentGainNode) {
                this.currentGainNode.gain.value = this.volume;
            }
        });
        
        // Auto-connect on page load
        this.connect();
    }
    
    // Initialize Web Audio API
    async initializeAudio() {
        try {
            // Create audio context with user interaction
            document.addEventListener('click', async () => {
                if (!this.audioContext) {
                    this.audioContext = new (window.AudioContext || window.webkitAudioContext)({
                        sampleRate: 44100,
                        latencyHint: 'interactive'
                    });
                    
                    // Create master gain node for volume control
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
    
    // Connect to WebSocket server
    connect() {
        const wsUrl = this.getWebSocketUrl();
        
        try {
            this.websocket = new WebSocket(wsUrl);
            this.updateConnectionStatus('connecting');
            
            this.websocket.onopen = () => {
                console.log('🔗 Connected to server');
                this.isConnected = true;
                this.updateConnectionStatus('connected');
                
                // Register as listener
                this.sendMessage({
                    type: 'register_listener',
                    timestamp: new Date().toISOString()
                });
                
                // Start keep-alive pings
                this.startKeepAlive();
            };
            
            this.websocket.onmessage = (event) => {
                this.handleMessage(JSON.parse(event.data));
            };
            
            this.websocket.onclose = () => {
                console.log('🔌 Disconnected from server');
                this.isConnected = false;
                this.updateConnectionStatus('disconnected');
                
                // Attempt to reconnect after 3 seconds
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
    
    // Get WebSocket URL (auto-detect from current page or use default)
    getWebSocketUrl() {
        // You'll replace this with your Railway deployment URL
        const wsUrl = 'ws://localhost:8080'; // Default for local testing
        
        // For production, replace with your Railway URL:
        // const wsUrl = 'wss://your-app-name-production.up.railway.app';
        
        return wsUrl;
    }
    
    // Send message to server
    sendMessage(message) {
        if (this.websocket && this.websocket.readyState === WebSocket.OPEN) {
            this.websocket.send(JSON.stringify(message));
        }
    }
    
    // Handle incoming messages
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
                console.log(`✅ Command sent: ${message.command} to ${message.device_id}`);
                break;
                
            case 'command_failed':
                console.error(`❌ Command failed: ${message.error}`);
                break;
                
            case 'pong':
                // Keep-alive response
                break;
                
            default:
                console.log('Unknown message type:', message.type);
        }
    }
    
    // Update device list
    updateDeviceList(devices) {
        this.devices = devices;
        this.renderDevices();
        this.updateStatistics();
    }
    
    // Add new device
    addDevice(deviceId, deviceInfo) {
        this.devices[deviceId] = deviceInfo;
        this.renderDevices();
        this.updateStatistics();
    }
    
    // Remove device
    removeDevice(deviceId) {
        delete this.devices[deviceId];
        this.renderDevices();
        this.updateStatistics();
    }
    
    // Render devices in UI
    renderDevices() {
        const deviceCount = Object.keys(this.devices).length;
        
        if (deviceCount === 0) {
            this.devicesContainer.innerHTML = `
                <div class="no-devices">
                    No devices connected. Install the app on your Android device to get started.
                </div>
            `;
            return;
        }
        
        const deviceGrid = document.createElement('div');
        deviceGrid.className = 'device-grid';
        
        for (const [deviceId, device] of Object.entries(this.devices)) {
            if (device.status !== 'connected') continue;
            
            const deviceCard = document.createElement('div');
            deviceCard.className = `device-card device-connected ${device.streaming ? 'device-streaming' : ''}`;
            
            const statusClass = device.streaming ? 'status-streaming' : 'status-online';
            const statusText = device.streaming ? '🎙️ Streaming' : '✅ Online';
            
            deviceCard.innerHTML = `
                <div class="device-name">${device.name}</div>
                <div class="device-id">${deviceId}</div>
                <div class="device-status ${statusClass}">${statusText}</div>
                <div class="control-buttons">
                    <button class="btn btn-start" onclick="audioClient.startStreaming('${deviceId}')" 
                            ${device.streaming ? 'disabled' : ''}>
                        🎤 Start
                    </button>
                    <button class="btn btn-stop" onclick="audioClient.stopStreaming('${deviceId}')"
                            ${!device.streaming ? 'disabled' : ''}>
                        🛑 Stop
                    </button>
                </div>
            `;
            
            deviceGrid.appendChild(deviceCard);
        }
        
        this.devicesContainer.innerHTML = '';
        this.devicesContainer.appendChild(deviceGrid);
    }
    
    // Start streaming from device
    startStreaming(deviceId) {
        this.sendMessage({
            type: 'start_streaming',
            device_id: deviceId
        });
        
        // Update local state optimistically
        if (this.devices[deviceId]) {
            this.devices[deviceId].streaming = true;
            this.renderDevices();
        }
    }
    
    // Stop streaming from device
    stopStreaming(deviceId) {
        this.sendMessage({
            type: 'stop_streaming',
            device_id: deviceId
        });
        
        // Update local state optimistically
        if (this.devices[deviceId]) {
            this.devices[deviceId].streaming = false;
            this.renderDevices();
        }
    }
    
    // Play audio chunk
    async playAudioChunk(audioData) {
        if (!this.audioContext) {
            await this.initializeAudio();
            return;
        }
        
        try {
            // Clean Base64 audio data (remove any invalid characters)
            const cleanBase64 = audioData.audio_data.replace(/[^A-Za-z0-9+/=]/g, '');
            
            // Decode Base64 to raw audio data
            const rawAudioData = atob(cleanBase64);
            const audioBytes = new Uint8Array(rawAudioData.length);
            for (let i = 0; i < rawAudioData.length; i++) {
                audioBytes[i] = rawAudioData.charCodeAt(i);
            }
            
            // Convert to Float32Array for Web Audio API
            const audioFloat32 = new Float32Array(audioBytes.length / 2);
            const dataView = new DataView(audioBytes.buffer);
            
            for (let i = 0; i < audioFloat32.length; i++) {
                // Convert 16-bit PCM to float (-1 to 1 range)
                const sample = dataView.getInt16(i * 2, true); // little-endian
                audioFloat32[i] = sample / 32768.0;
            }
            
            // Create audio buffer
            const sampleRate = audioData.sample_rate || 8000;
            const audioBuffer = this.audioContext.createBuffer(1, audioFloat32.length, sampleRate);
            audioBuffer.copyToChannel(audioFloat32, 0);
            
            // Create and play audio source
            const source = this.audioContext.createBufferSource();
            source.buffer = audioBuffer;
            source.connect(this.currentGainNode);
            source.start();
            
            // Update statistics
            this.updateLatency(audioData);
            this.statistics.dataReceived += audioBytes.length;
            
        } catch (error) {
            console.error('Error playing audio chunk:', error);
        }
    }
    
    // Update latency calculation
    updateLatency(audioData) {
        const now = Date.now();
        const deviceTimestamp = audioData.timestamp || now;
        const latency = now - deviceTimestamp;
        
        this.statistics.latency = Math.max(0, latency);
    }
    
    // Update statistics display
    updateStatistics() {
        const connectedCount = Object.values(this.devices).filter(d => d.status === 'connected').length;
        const streamingCount = Object.values(this.devices).filter(d => d.streaming).length;
        
        this.statistics.connectedDevices = connectedCount;
        this.statistics.streamingDevices = streamingCount;
        
        // Update UI
        this.connectedDevicesEl.textContent = this.statistics.connectedDevices;
        this.streamingDevicesEl.textContent = this.statistics.streamingDevices;
        this.latencyEl.textContent = this.statistics.latency > 0 ? `${this.statistics.latency}ms` : '--';
        this.dataReceivedEl.textContent = `${Math.round(this.statistics.dataReceived / 1024)} KB`;
    }
    
    // Update connection status
    updateConnectionStatus(status) {
        const statusEl = this.connectionStatus;
        
        // Remove all status classes
        statusEl.classList.remove('status-connecting', 'status-connected', 'status-disconnected');
        
        switch (status) {
            case 'connecting':
                statusEl.classList.add('status-connecting');
                statusEl.innerHTML = '🔄 Connecting to server...';
                break;
                
            case 'connected':
                statusEl.classList.add('status-connected');
                statusEl.innerHTML = '✅ Connected to server';
                break;
                
            case 'disconnected':
                statusEl.classList.add('status-disconnected');
                statusEl.innerHTML = '❌ Disconnected - Attempting to reconnect...';
                break;
        }
    }
    
    // Start keep-alive ping
    startKeepAlive() {
        setInterval(() => {
            if (this.isConnected) {
                this.sendMessage({
                    type: 'ping',
                    timestamp: Date.now()
                });
            }
        }, 30000); // Ping every 30 seconds
    }
}

// Initialize client when page loads
let audioClient;

document.addEventListener('DOMContentLoaded', () => {
    audioClient = new AudioStreamingClient();
    
    // Update statistics every second
    setInterval(() => {
        audioClient.updateStatistics();
    }, 1000);
});
