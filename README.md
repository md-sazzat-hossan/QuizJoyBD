# কুইজ জয় (QuizJoy) — Android Quiz, Live Leaderboard & Rewards App

**কুইজ জয়** হলো Kotlin ও Jetpack Compose (Material 3) দিয়ে তৈরি একটি সম্পূর্ণ বাংলা কুইজ অ্যাপ, যেখানে **Firebase Firestore** এবং **Google Sign-In (Credential Manager)** ব্যবহার করা হয়েছে।

---

## প্রধান ফিচারসমূহ

1. **প্রতিদিন কুইজ খেলা ও স্কোর ট্র্যাকিং**
   - ৬টি ক্যাটাগরিতে (বাংলাদেশ, বিজ্ঞান, বিশ্ব ও ভূগোল, খেলাধুলা, ইতিহাস ও সংস্কৃতি, প্রযুক্তি) বাংলা MCQ কুইজ।
   - সঠিক উত্তরে **+২ পয়েন্ট**, ভুল উত্তরে **-১ পয়েন্ট** (মাসিক স্কোর সর্বনিম্ন ০)।
   - দৈনিক স্ট্রিক ও কুইজ ইতিহাস ট্র্যাকিং।

2. **লাইভ লিডারবোর্ড ও ১০০ পয়েন্ট শর্ত**
   - রিয়েল-টাইম Firebase Firestore স্ন্যাপশট লিসেনার।
   - কমপক্ষে **১০০ জন অংশগ্রহণকারী** পূর্ণ হওয়ার প্রগ্রেস মিটার।
   - **১০০ পয়েন্ট অর্জন করলে** সম্পূর্ণ **টপ ১০০ লিডারবোর্ড তালিকা** আনলক হয়; তার আগে শুধুমাত্র **লাইভ স্কোর** দেখানো হয়।

3. **মাসিক স্বয়ংক্রিয় রিসেট**
   - প্রতিটি মাসের স্কোর আলাদা কালেকশন বাকেটে (`/months/{YYYY-MM}/scores/{userId}`) সংরক্ষিত হয়।
   - নতুন মাসের ১ তারিখে সবার স্কোর স্বয়ংক্রিয়ভাবে **০** থেকে শুরু হয়।

4. **মাসিক হুইল স্পিন ও স্ক্র্যাচ কার্ড পুরস্কার**
   - পুরস্কারের শর্ত: কমপক্ষে **১০০ জন অংশগ্রহণকারী**, **টপ ১/২/৩ অবস্থান**, **মাসের শেষ তারিখ**, **৫ জনকে সফল রেফার**, এবং **মাসে একবার** দাবি।
   - Canvas-নির্মিত অ্যানিমেটেড **হুইল স্পিন** (মোবাইল রিচার্জ কার্ড / মিনিট কার্ড / ডাটা কার্ড)।
   - আঙুল দিয়ে ঘষে খোলার মতো ইন্টারঅ্যাক্টিভ **স্ক্র্যাচ কার্ড** ও কোড কপি করার অপশন।
   - শর্ত পূরণের আগেই ডিজাইন পরীক্ষা করার জন্য আলাদা **ডেমো প্রিভিউ** মোড।

5. **রেফারেল সিস্টেম (৫ জন রেফার শর্ত)**
   - প্রতিটি ব্যবহারকারীর জন্য ইউনিক রেফারেল কোড (`QJXXXXXX`)।
   - শেয়ার শিট (`ACTION_SEND`) দিয়ে বন্ধুদের ইনভাইট করার সুবিধা।
   - Firestore সিকিউরিটি রুলসের মাধ্যমে **নিজেকে রেফার করা** ও **একাধিকবার কোড ব্যবহার** সম্পূর্ণ ব্লক করা।

6. **৫ কুইজের পর পপ-আপ অ্যাড (৫ সেকেন্ড পর স্কিপ)**
   - প্রতি ৫টি প্রশ্ন শেষে পপ-আপ ইন্টারস্টিশিয়াল অ্যাড (`AdInterstitialDialog`) ও ৫ সেকেন্ড কাউন্টডাউন শেষে স্কিপ বাটন।
   - **Unity Ads SDK** বসানোর জন্য `app/src/main/java/com/example/ads/AdManager.kt` প্রস্তুত।

---

## প্রজেক্ট স্ট্রাকচার

```text
app/src/main/java/com/example/
├── MainActivity.kt                  # Auth gating, Adaptive NavigationBar/Rail
├── ads/AdManager.kt                 # Unity Ads config & 5-quiz interstitial counter
├── data/
│   ├── BengaliQuizBank.kt           # বাংলা MCQ প্রশ্ন ব্যাংক
│   ├── DateUtils.kt                 # YYYY-MM মাসিক রিসেট ও বাংলা সংখ্যা ফরম্যাট
│   ├── FirestoreErrorHandler.kt     # Structured JSON error logging
│   ├── Models.kt                    # Firestore-safe @Keep data models
│   └── QuizRepository.kt            # Zero-trust Firestore Repository
└── ui/
    ├── QuizViewModel.kt             # StateFlow MVVM ViewModel
    ├── auth/AuthScreen.kt           # Google Sign-In (Credential Manager)
    ├── components/
    │   ├── AdInterstitialDialog.kt  # ৫ সেকেন্ড স্কিপ কাউন্টডাউন অ্যাড পপ-আপ
    │   └── SpinWheelAndScratch.kt   # Canvas হুইল স্পিন ও স্ক্র্যাচ কার্ড
    ├── screens/
    │   ├── QuizHomeScreen.kt
    │   ├── LeaderboardScreen.kt
    │   ├── RewardsScreen.kt
    │   └── ProfileReferralScreen.kt
    └── theme/                       # Color, Type (Hind Siliguri + Outfit), Theme
firestore.rules                      # Zero-trust Firestore Security Rules
firebase-blueprint.json              # Data model blueprint
firestore.test.js                    # Emulator security rules unit tests
```

---

## Unity Ads ইন্টিগ্রেশন গাইড

1. [Unity Dashboard](https://dashboard.unity3d.com/) থেকে আপনার **Android Game ID** (`800550994`) এবং **Interstitial Placement ID** (`Ads-1`) যাচাই করুন।
2. `app/build.gradle.kts` এর `dependencies` ব্লকে যোগ করুন:
   ```kotlin
   implementation("com.unity3d.ads:unity-ads:4.12.5")
   ```
3. `AdManager.kt` ফাইলে `UNITY_GAME_ID = "800550994"`, `UNITY_INTERSTITIAL_PLACEMENT = "Ads-1"` এবং `TEST_MODE = false` সেট করা আছে।
4. `MainActivity.kt` এর `onCreate()`-এ `UnityAds.initialize(this, AdConfig.UNITY_GAME_ID, AdConfig.TEST_MODE)` কল করুন এবং ৫ কুইজ পর `UnityAds.show(activity, AdConfig.UNITY_INTERSTITIAL_PLACEMENT, ...)` দেখান।

---

## Firebase Setup ও Security Rules ডিপ্লয়

1. Firebase Console-এ নতুন প্রজেক্ট তৈরি করে Android App (`com.aistudio.quizjoy.bnqxzr`) যুক্ত করুন এবং আপনার **SHA-1 / SHA-256** যোগ করুন।
2. `Authentication` → **Google Sign-In** চালু করুন।
3. `Firestore Database` তৈরি করুন এবং `app/src/main/res/values/firebase_applet_config.xml`-এ আপনার ডাটাবেস আইডি বসান।
4. Security Rules ডিপ্লয় করুন:
   ```bash
   firebase deploy --only firestore:rules
   ```

---

## GitHub-এ আপলোড করার ধাপ (Step-by-Step)

AI Studio-তে সরাসরি **GitHub বাটন** ব্যবহার করতে পারেন অথবা লোকাল কম্পিউটার থেকে নিচের কমান্ড চালান:

```bash
git init
git add .
git commit -m "Initial commit: QuizJoy Bengali Android App"
git branch -M main
git remote add origin https://github.com/<আপনার-ইউজারনেম>/quizjoy-android.git
git push -u origin main
```

> **নিরাপত্তা টিপস:** কোনো API Key, `debug.keystore`, অথবা `.env` ফাইল কখনো পাবলিক GitHub রিপোজিটরিতে কমিট করবেন না। `.gitignore` ফাইলে এগুলো ইতিমধ্যেই বাদ দেওয়া আছে।

---

## মাসিক পুরস্কার বিতরণ ও অ্যাডমিন নির্দেশিকা

- প্রতি মাসের শেষ তারিখে Firestore-এ `/months/{YYYY-MM}/scores` থেকে **সর্বোচ্চ স্কোরধারী টপ ৩** বিজয়ীর তথ্য যাচাই করুন।
- বিজয়ীর `/referrals` কালেকশনে কমপক্ষে ৫টি ভেরিফায়েড রেফারেল আছে কিনা নিশ্চিত করুন।
- বিজয়ী `/users/{uid}/rewards/{YYYY-MM}` ডকুমেন্টে স্ক্র্যাচ কোড দাবি করলে সেই রেফারেন্স কোড যাচাই করে মোবাইল রিচার্জ / মিনিট / ডাটা কার্ড প্রদান করুন।
