# 🚀 Free Deployment Guide

This guide shows you how to deploy your real-time microphone streaming server to free hosting services.

## Option 1: Render.com (Recommended - Free Tier)

### Steps:

1. **Create Render Account**
   - Go to https://render.com
   - Sign up with GitHub account (free)

2. **Create New Web Service**
   - Click "New +" → "Web Service"
   - Connect your GitHub repository or upload files
   - Choose "Node" environment

3. **Configuration**
   - **Build Command**: `cd backend && npm install`
   - **Start Command**: `cd backend && npm start`
   - **Plan**: Free
   - **Health Check Path**: `/health`

4. **Deploy**
   - Click "Create Web Service"
   - Wait for deployment (2-5 minutes)
   - Your server URL will be: `https://your-service-name.onrender.com`

5. **WebSocket URL for Android**
   - Use: `wss://your-service-name.onrender.com` (secure WebSocket)

---

## Option 2: Railway.app (Free Tier - 500 hours/month)

### Steps:

1. **Create Railway Account**
   - Go to https://railway.app
   - Sign up with GitHub (free)

2. **Deploy**
   - Click "Deploy from GitHub repo"
   - Select your repository
   - Railway auto-detects Node.js

3. **Configuration**
   - No manual config needed
   - Railway automatically runs `npm start`

4. **Get URL**
   - Click on your service → "Settings" → "Domains"
   - Generate domain: `https://your-app-name-production.up.railway.app`

5. **WebSocket URL for Android**
   - Use: `wss://your-app-name-production.up.railway.app`

---

## Option 3: Glitch.com (Always Free)

### Steps:

1. **Create Glitch Account**
   - Go to https://glitch.com
   - Sign up (free)

2. **Create New Project**
   - Click "New Project" → "Import from GitHub"
   - Enter your repository URL

3. **Configuration**
   - Glitch automatically detects `package.json`
   - Runs `npm start` by default

4. **Get URL**
   - Your URL: `https://your-project-name.glitch.me`

5. **WebSocket URL for Android**
   - Use: `wss://your-project-name.glitch.me`

---

## Option 4: Heroku (Free Tier Discontinued - Use Alternatives)

❌ **Note**: Heroku ended free tier in November 2022. Use alternatives above.

---

## 🔧 Manual Upload Method (For any service)

If you can't connect GitHub:

1. **Prepare Files**
   - Copy `backend/` folder contents
   - Include `package.json` and `server.js`

2. **Upload**
   - Zip the backend folder
   - Upload to your chosen platform

3. **Configure**
   - Set build command: `npm install`
   - Set start command: `npm start`
   - Set port: Use environment variable `PORT`

---

## 📱 Update Android App

After deployment, update the server URL in your Android app:

1. **Edit WebSocketAudioStreamer.java**
   ```java
   private String serverUrl = "wss://your-deployed-url.com";
   ```

2. **Or use the settings in MainActivity**
   - The app allows dynamic URL configuration
   - Update through the UI or SharedPreferences

---

## 🔍 Testing Your Deployment

1. **Health Check**
   - Visit: `https://your-url.com/health`
   - Should return server status JSON

2. **WebSocket Test**
   - Use online WebSocket tester
   - Connect to: `wss://your-url.com`
   - Send test message: `{"type":"ping"}`

---

## 💡 Tips for Free Hosting

1. **Render.com**
   - ✅ 750 hours/month free
   - ✅ Automatic SSL certificates
   - ✅ Good performance
   - ❌ Sleeps after 15 min inactivity

2. **Railway.app**
   - ✅ 500 hours/month free
   - ✅ No sleep mode
   - ✅ Easy deployment
   - ❌ Limited monthly hours

3. **Glitch.com**
   - ✅ Always free
   - ✅ Online code editor
   - ✅ Community features
   - ❌ Sleeps after 5 min inactivity

## 🚀 Keep Service Alive

For services that sleep (Render, Glitch):

1. **Add to uptime monitoring**
   - Use uptimerobot.com (free)
   - Ping your `/health` endpoint every 5 minutes

2. **Android app keep-alive**
   - App already sends ping every 30 seconds
   - Automatically wakes up sleeping services

---

## ✅ Next Steps

1. Deploy server to chosen platform
2. Get your WebSocket URL
3. Update Android app with new URL
4. Build APK in Android Studio
5. Test real-time audio streaming!

**Your server will be live at**: `wss://your-chosen-service.com`
