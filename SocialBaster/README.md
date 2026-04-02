# Social Blaster - Social Media Campaign Android App

## Overview
Social Blaster is an Android app that enables users to complete social media tasks (likes, comments, follows, etc.) through automated campaign distribution via Firebase Cloud Messaging (FCM).

## Features
- ✅ **Automatic Device Registration**: Registers device automatically after notification permission is granted
- ✅ **FCM Push Notifications**: Receives campaign tasks via push notifications
- ✅ **Multi-Platform Support**: Facebook, Instagram, Twitter, TikTok, LinkedIn, YouTube, Pinterest, Snapchat, Reddit, Telegram
- ✅ **Task Types**: Like, Comment, Share, Follow, View Story, Watch Video, Save Post, Join Group, React
- ✅ **Campaign Tracking**: Mark campaigns as completed/failed/skipped
- ✅ **Real-time Updates**: Backend tracks campaign completion status

## Tech Stack
- **Language**: Kotlin
- **Min SDK**: 24 (Android 7.0)
- **Target SDK**: 34 (Android 14)
- **Architecture**: MVVM pattern with Coroutines
- **Networking**: Retrofit 2 + OkHttp
- **Push Notifications**: Firebase Cloud Messaging (FCM)
- **Local Storage**: SharedPreferences

## Setup Instructions

### 1. Firebase Setup
1. Go to [Firebase Console](https://console.firebase.google.com/)
2. Create a new project or use existing one
3. Add Android app with package name: `com.example.socialblaster`
4. Download `google-services.json`
5. Place it in `app/` directory

### 2. Backend Configuration
Update `RetrofitClient.kt` with your backend URL:
```kotlin
private const val BASE_URL = "http://YOUR_SERVER_IP:8000/"
```

### 3. Build & Run
```bash
./gradlew build
./gradlew installDebug
```

## App Flow

### First Launch
1. App opens → Requests notification permission
2. User grants permission → Device auto-registers with backend
3. FCM token is sent to backend during registration
4. Device is now ready to receive campaigns

### Campaign Received
1. Backend sends FCM push notification to device
2. Notification appears on device
3. User opens app and sees campaign task
4. User performs task (like, comment, etc.)
5. User marks task as "Completed"
6. App sends completion status to backend
7. Backend tracks progress and marks campaign as complete when all devices finish

## API Endpoints

### Device Registration
```
POST /api/v1/social-blaster/devices/register/
Body: {
  "device_unique_id": "android-id",
  "device_name": "Samsung Galaxy S21",
  "device_model": "SM-G991B",
  "device_manufacturer": "Samsung",
  "android_version": "12",
  "fcm_token": "fcm-token-here"
}
```

### Campaign Completion
```
POST /api/v1/social-blaster/campaigns/complete/
Body: {
  "device_unique_id": "android-id",
  "campaign_id": "uuid",
  "status": "COMPLETED" | "FAILED" | "SKIPPED",
  "user_notes": "Optional notes",
  "screenshot_url": "Optional screenshot URL"
}
```

## Project Structure
```
app/
├── src/main/
│   ├── java/com/example/socialblaster/
│   │   ├── MainActivity.kt              # Main activity with permission handling
│   │   ├── FCMService.kt                # FCM service for push notifications
│   │   ├── SocialBlasterApplication.kt  # Application class
│   │   ├── api/
│   │   │   ├── ApiService.kt            # Retrofit API interface
│   │   │   └── RetrofitClient.kt        # Retrofit client configuration
│   │   ├── models/
│   │   │   └── ApiModels.kt             # Data models
│   │   └── utils/
│   │       ├── SharedPreferencesHelper.kt # Local storage helper
│   │       └── CampaignManager.kt        # Campaign management
│   ├── res/
│   │   ├── layout/
│   │   │   └── activity_main.xml        # Main UI layout
│   │   ├── values/
│   │   │   ├── strings.xml
│   │   │   ├── colors.xml
│   │   │   └── themes.xml
│   │   └── drawable/
│   │       └── ic_notification.xml      # Notification icon
│   └── AndroidManifest.xml
└── build.gradle.kts
```

## Permissions Required
- `android.permission.INTERNET` - For API calls
- `android.permission.POST_NOTIFICATIONS` - For receiving push notifications (Android 13+)
- `android.permission.WAKE_LOCK` - For FCM

## Notes
- Notification permission is requested **every time** on app open if not granted
- Device auto-registers after notification permission is granted
- FCM token is automatically refreshed and sent to backend
- Campaign data is stored locally using SharedPreferences
- All API calls use Retrofit with Coroutines for async processing

## License
MIT
