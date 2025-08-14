# 🎤 Real-time Microphone Streaming System

A complete real-time microphone streaming solution with Android app and web client.

## 🌟 Features

- **📱 Android App**: Background audio streaming with admin permissions
- **🌐 Web Client**: Real-time audio listening from any browser  
- **🔌 WebSocket Server**: Low-latency audio streaming
- **🔄 Auto-start**: Survives device reboot and screen off
- **🛡️ Stable**: Multiple layers of crash recovery and persistence

## 🚀 Live Demo

- **Web Client**: https://your-deployment-url.onrender.com
- **WebSocket**: wss://your-deployment-url.onrender.com
- **Health Check**: https://your-deployment-url.onrender.com/health

## 📁 Project Structure

```
├── backend/              # Node.js WebSocket server
│   ├── server.js        # Main server with built-in web client
│   └── package.json     # Dependencies
├── android-app/         # Complete Android project files
│   ├── MainActivity.java
│   ├── AudioStreamingService.java
│   └── AndroidManifest.xml
└── BUILD_GUIDE.md      # Step-by-step build instructions
```

## 🛠️ Quick Start

### 1. Deploy Server (Render.com)
```bash
# Server deploys automatically from this repo
# Visit your Render dashboard to see deployment
```

### 2. Build Android APK
```bash
# Copy android-app/ files to Android Studio
# Update server URL in WebSocketAudioStreamer.java
# Build APK
```

### 3. Test System
- Install APK on Android device
- Grant all permissions (microphone, admin, battery)
- Start service
- Visit web client URL to listen

## 🎯 Key Features

### Android App
- ✅ Background foreground service
- ✅ Admin permissions for stability
- ✅ Auto-start on device boot
- ✅ Battery optimization bypass
- ✅ Crash recovery system
- ✅ Network change handling

### Web Client
- ✅ Real-time audio playback
- ✅ Device management interface
- ✅ Volume controls
- ✅ Connection status monitoring
- ✅ Latency measurements

### Server
- ✅ WebSocket server for devices
- ✅ Built-in web client hosting
- ✅ Device registration and management
- ✅ Real-time audio broadcasting
- ✅ Health monitoring endpoints

## 🔧 Technical Details

- **Audio Format**: 16kHz PCM, Base64 encoded
- **Protocol**: WebSocket for real-time communication
- **Server**: Node.js with native WebSocket support
- **Client**: Pure JavaScript Web Audio API
- **Android**: Native AudioRecord API

## 📱 Android Requirements

- Minimum SDK: API 21 (Android 5.0)
- Permissions: Microphone, Internet, Admin, Boot receiver
- Recommended: Disable battery optimization

## 🌐 Server Requirements

- Node.js 18.x
- WebSocket support
- HTTP/HTTPS hosting

## 🚀 Deployment

The server is configured for one-click deployment on:
- Render.com (free tier)
- Railway.app (500 hours free)
- Any Node.js hosting platform

## 🎵 Audio Quality

- Sample Rate: 16kHz (configurable)
- Bit Depth: 16-bit PCM
- Channels: Mono
- Latency: < 100ms typical

## 🔒 Security

- WSS (WebSocket Secure) for production
- Device authentication via unique IDs
- Admin permissions for Android stability
- No audio storage (real-time streaming only)

## 📈 Performance

- Handles multiple concurrent devices
- Auto-reconnection on network issues
- Memory efficient streaming
- Battery optimized on Android

## 🛠️ Built With

- **Backend**: Node.js, WebSocket
- **Frontend**: Vanilla JavaScript, Web Audio API  
- **Android**: Java, AudioRecord API, WebSocket
- **Hosting**: Render.com free tier

## 📄 License

MIT License - Feel free to use for personal and commercial projects.

---

**🎤 Start streaming your microphone in real-time! 🚀**
