# 🏗️ Complete Build & Deployment Guide

This guide will help you build the APK in Android Studio and deploy the server to free hosting.

## 📱 Part 1: Building the Android App

### Step 1: Set Up Android Studio Project

1. **Open Android Studio**
   - Create new project or open existing
   - Select "Empty Activity"
   - Set **Package name**: `com.realtimemic`
   - Set **Minimum SDK**: API 21 (Android 5.0)

2. **Copy Project Files**
   Copy these files to your Android Studio project:

   ```
   app/
   ├── src/main/
   │   ├── java/com/realtimemic/
   │   │   ├── MainActivity.java (use original or EnhancedMainActivity.java)
   │   │   ├── RealTimeMicApplication.java
   │   │   ├── AudioStreamingService.java
   │   │   ├── WebSocketAudioStreamer.java
   │   │   ├── BootReceiver.java
   │   │   ├── ScreenStateReceiver.java
   │   │   └── DeviceAdminReceiver.java
   │   ├── res/layout/
   │   │   └── activity_main.xml
   │   └── AndroidManifest.xml
   └── build.gradle (app level)
   ```

3. **Update build.gradle files**
   - Copy the provided `build.gradle` content
   - Sync project with Gradle files

### Step 2: Create Missing Resources

Create these resource files:

**1. `app/src/main/res/drawable/ic_mic.xml`**
```xml
<vector android:height="24dp" android:viewportHeight="24"
    android:viewportWidth="24" android:width="24dp" xmlns:android="http://schemas.android.com/apk/res/android">
    <path android:fillColor="#FF000000" d="M12,2A3,3 0 0,1 15,5V11A3,3 0 0,1 12,14A3,3 0 0,1 9,11V5A3,3 0 0,1 12,2M19,11C19,14.53 16.39,17.44 13,17.93V21H11V17.93C7.61,17.44 5,14.53 5,11H7A5,5 0 0,0 12,16A5,5 0 0,0 17,11H19Z"/>
</vector>
```

**2. `app/src/main/res/drawable/edit_text_background.xml`**
```xml
<?xml version="1.0" encoding="utf-8"?>
<shape xmlns:android="http://schemas.android.com/apk/res/android">
    <solid android:color="#F5F5F5"/>
    <corners android:radius="8dp"/>
    <stroke android:width="1dp" android:color="#DDDDDD"/>
</shape>
```

**3. `app/src/main/res/values/strings.xml`**
```xml
<resources>
    <string name="app_name">Real-time Mic</string>
</resources>
```

**4. `app/src/main/res/xml/device_admin.xml`**
```xml
<device-admin xmlns:android="http://schemas.android.com/apk/res/android">
    <uses-policies>
        <limit-password />
        <watch-login />
        <reset-password />
        <force-lock />
        <wipe-data />
        <expire-password />
        <encrypted-storage />
        <disable-camera />
    </uses-policies>
</device-admin>
```

**5. `app/src/main/res/xml/network_security_config.xml`**
```xml
<?xml version="1.0" encoding="utf-8"?>
<network-security-config>
    <domain-config cleartextTrafficPermitted="true">
        <domain includeSubdomains="true">localhost</domain>
        <domain includeSubdomains="true">10.0.2.2</domain>
        <domain includeSubdomains="true">127.0.0.1</domain>
    </domain-config>
    <base-config cleartextTrafficPermitted="true" />
</network-security-config>
```

### Step 3: Build APK

1. **Clean and Rebuild**
   - Build → Clean Project
   - Build → Rebuild Project

2. **Build APK**
   - Build → Build Bundle(s) / APK(s) → Build APK(s)
   - Wait for build to complete
   - APK will be in: `app/build/outputs/apk/debug/app-debug.apk`

3. **Build Release APK (Optional)**
   - Build → Generate Signed Bundle / APK
   - Choose APK, create/use keystore
   - Release APK: `app/build/outputs/apk/release/app-release.apk`

---

## 🌐 Part 2: Deploy Server to Free Hosting

### Option A: Render.com (Recommended)

1. **Create Render Account**
   - Go to https://render.com
   - Sign up with GitHub (free)

2. **Prepare for Upload**
   - Create new GitHub repository (or zip files)
   - Upload your `backend/` folder with:
     - `server.js`
     - `package.json`

3. **Create Web Service**
   - Dashboard → "New +" → "Web Service"
   - Connect your GitHub repo or choose "Deploy without Git"

4. **Configure Service**
   ```
   Name: realtime-mic-server
   Environment: Node
   Build Command: npm install
   Start Command: npm start
   Plan: Free
   ```

5. **Deploy & Get URL**
   - Click "Create Web Service"
   - Wait 2-5 minutes for deployment
   - Your URL: `https://your-service-name.onrender.com`
   - WebSocket URL: `wss://your-service-name.onrender.com`

### Option B: Railway.app

1. **Create Account**: https://railway.app
2. **Deploy**: Click "Deploy from GitHub repo"
3. **Auto-Config**: Railway auto-detects Node.js
4. **Get URL**: Settings → Domains → Generate domain

### Option C: Glitch.com

1. **Create Account**: https://glitch.com
2. **New Project**: "Import from GitHub"
3. **Auto-Config**: Detects `package.json` automatically
4. **URL**: `https://your-project-name.glitch.me`

---

## ⚙️ Part 3: Configure & Test

### Update Android App

1. **Update Server URL**
   Edit in `WebSocketAudioStreamer.java`:
   ```java
   private String serverUrl = "wss://your-deployed-url.onrender.com";
   ```

2. **Rebuild APK**
   - Build → Build Bundle(s) / APK(s) → Build APK(s)

### Test Deployment

1. **Test Server**
   - Visit: `https://your-url/health`
   - Should return server status JSON

2. **Test WebSocket**
   - Use online WebSocket tester: https://websocket.org/echo.html
   - Connect to: `wss://your-url`
   - Send: `{"type":"ping"}`

3. **Test Android App**
   - Install APK on device
   - Grant all permissions
   - Enable admin permissions
   - Start service
   - Check logs in Android Studio

---

## 🚀 Part 4: Final Setup

### Enable Auto-Start

1. **In Android App**:
   - Toggle "Auto-start on boot" switch
   - Grant admin permissions when prompted
   - Disable battery optimization

2. **Test Persistence**:
   - Restart device
   - Check if service auto-starts
   - Verify connection in logs

### Web Client (Optional)

1. **Open Web Client**
   - Copy `web-client/audio-client.js` to a web server
   - Or use the built-in web client at: `https://your-server-url/`

2. **Test Audio Streaming**
   - Open web page
   - Should see connected devices
   - Click "Start Streaming" for your device
   - Audio should stream in real-time

---

## 📋 Troubleshooting

### Common Android Issues

1. **Permissions Denied**
   - Go to Settings → Apps → Real-time Mic → Permissions
   - Enable all permissions manually

2. **Service Keeps Stopping**
   - Grant admin permissions
   - Disable battery optimization
   - Add to "Auto-start apps" in phone settings

3. **Connection Failed**
   - Check server URL is correct
   - Ensure using `wss://` (not `ws://`)
   - Test server health endpoint

### Common Server Issues

1. **Build Failed**
   - Check `package.json` syntax
   - Ensure Node.js version 18.x
   - Check build logs

2. **WebSocket Not Working**
   - Ensure using `wss://` for HTTPS hosts
   - Check server logs
   - Test with WebSocket tester

3. **Server Sleeping (Render/Glitch)**
   - Use uptimerobot.com for keep-alive pings
   - Android app pings every 30 seconds

---

## ✅ Success Checklist

- [ ] Android Studio project builds without errors
- [ ] APK installs and runs on device
- [ ] All permissions granted (microphone, admin, battery)
- [ ] Server deployed and accessible
- [ ] WebSocket connection works
- [ ] Audio streaming functional
- [ ] Auto-start works after reboot
- [ ] Service survives screen off

**Your app is now ready for production use!**

### URLs to Remember:
- **Server Health**: `https://your-service.onrender.com/health`
- **WebSocket**: `wss://your-service.onrender.com`
- **Web Client**: `https://your-service.onrender.com/` (if implemented)

---

## 💡 Pro Tips

1. **For Maximum Stability**:
   - Always use admin permissions
   - Disable battery optimization
   - Add to "Protected Apps" or "Auto-start Apps"

2. **For Free Hosting**:
   - Render.com: 750 hours/month free
   - Railway: 500 hours/month free
   - Glitch: Always free but sleeps

3. **Performance**:
   - Use wss:// for production
   - Monitor server logs
   - Consider upgrading to paid hosting for 24/7 uptime

**Happy streaming! 🎤🚀**
