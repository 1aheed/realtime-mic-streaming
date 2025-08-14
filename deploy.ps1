# 🚀 Real-time Microphone Streaming - Quick Deploy Script
# Run this script in PowerShell to deploy your server

Write-Host "🎤 Real-time Microphone Streaming Deployment Script" -ForegroundColor Cyan
Write-Host "=================================================" -ForegroundColor Cyan

# Check if Node.js is installed
try {
    $nodeVersion = node --version
    Write-Host "✅ Node.js detected: $nodeVersion" -ForegroundColor Green
} catch {
    Write-Host "❌ Node.js not found. Please install Node.js from https://nodejs.org/" -ForegroundColor Red
    exit 1
}

# Install dependencies
Write-Host "`n📦 Installing dependencies..." -ForegroundColor Yellow
Set-Location "backend"
npm install

if ($LASTEXITCODE -ne 0) {
    Write-Host "❌ Failed to install dependencies" -ForegroundColor Red
    exit 1
}

Write-Host "✅ Dependencies installed successfully" -ForegroundColor Green

# Test server locally
Write-Host "`n🧪 Testing server locally..." -ForegroundColor Yellow
Write-Host "Press Ctrl+C to stop the test server" -ForegroundColor Gray

# Start server in background for 5 seconds to test
$job = Start-Job -ScriptBlock { Set-Location $using:PWD; node server.js }
Start-Sleep -Seconds 3

# Check if server started successfully
if ($job.State -eq "Running") {
    Write-Host "✅ Server test passed!" -ForegroundColor Green
    Stop-Job $job
    Remove-Job $job
} else {
    Write-Host "❌ Server test failed" -ForegroundColor Red
    Remove-Job $job
    exit 1
}

# Display deployment options
Write-Host "`n🌐 FREE HOSTING OPTIONS:" -ForegroundColor Magenta
Write-Host "========================" -ForegroundColor Magenta

Write-Host "`n1. RENDER.COM (Recommended):" -ForegroundColor Cyan
Write-Host "   • Go to: https://render.com" -ForegroundColor White
Write-Host "   • Create account (free)" -ForegroundColor White
Write-Host "   • New + → Web Service" -ForegroundColor White
Write-Host "   • Upload your 'backend' folder" -ForegroundColor White
Write-Host "   • Build Command: npm install" -ForegroundColor White
Write-Host "   • Start Command: npm start" -ForegroundColor White
Write-Host "   • Plan: Free" -ForegroundColor White

Write-Host "`n2. RAILWAY.APP:" -ForegroundColor Cyan
Write-Host "   • Go to: https://railway.app" -ForegroundColor White
Write-Host "   • Deploy from GitHub repo" -ForegroundColor White
Write-Host "   • Auto-detects Node.js" -ForegroundColor White

Write-Host "`n3. GLITCH.COM:" -ForegroundColor Cyan
Write-Host "   • Go to: https://glitch.com" -ForegroundColor White
Write-Host "   • New Project → Import from GitHub" -ForegroundColor White
Write-Host "   • Auto-configures package.json" -ForegroundColor White

Write-Host "`n📱 ANDROID APP SETUP:" -ForegroundColor Magenta
Write-Host "=====================" -ForegroundColor Magenta
Write-Host "1. Open Android Studio" -ForegroundColor White
Write-Host "2. Copy files from 'android-app/' folder to your project" -ForegroundColor White
Write-Host "3. Update server URL in WebSocketAudioStreamer.java" -ForegroundColor White
Write-Host "4. Build → Build Bundle(s) / APK(s) → Build APK(s)" -ForegroundColor White

Write-Host "`n🔗 AFTER DEPLOYMENT:" -ForegroundColor Magenta
Write-Host "===================" -ForegroundColor Magenta
Write-Host "• Your server URL: https://your-service-name.onrender.com" -ForegroundColor White
Write-Host "• WebSocket URL: wss://your-service-name.onrender.com" -ForegroundColor White
Write-Host "• Health check: https://your-service-name.onrender.com/health" -ForegroundColor White

Write-Host "`n✅ READY TO DEPLOY!" -ForegroundColor Green
Write-Host "Follow the BUILD_GUIDE.md for detailed instructions" -ForegroundColor Gray
Write-Host "Your real-time microphone streaming app is ready! 🎤🚀" -ForegroundColor Yellow

Set-Location ".."
