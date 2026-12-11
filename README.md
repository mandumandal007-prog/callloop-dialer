# Call Loop Dialer (Android — Kotlin + Jetpack Compose)

Aapke poore spec ke hisaab se bana lightweight, dark-premium Android app.

## Android Studio me APK kaise banayein

1. `CallLoopDialer.zip` ko extract karein.
2. **Android Studio** (Koala / Ladybug ya newer) kholein -> **Open** -> `CallLoopDialer` folder select karein.
3. Gradle sync poora hone dein (internet chahiye hoga sirf pehli baar dependencies download karne ke liye).
4. Phone ko USB debugging ON karke connect karein aur **Run (▶)** dabayein, ya menu se:
   **Build -> Build Bundle(s) / APK(s) -> Build APK(s)** se APK bana kar phone me install karein.

## First-Time Phone Setup

1. App khol kar **"Set as default dialer"** dabayein aur **Call Loop Dialer** ko default Phone app set karein (is se call state, mute, speaker, hold, DTMF keypad aur incoming banner poori tarah kaam karte hain).
2. Battery optimization me app ko **Unrestricted** rakhein taaki screen off hone par phone background loop ko kill na kare.
3. Number aur interval (minute) daalein aur upar bada **START LOOP** button dabayein.

## Honest Android Limitations (Spec Section 8)

- **Call Recording:** Android 10+ par third-party apps ke liye band hai; sirf system dialer kar sakta hai.
- **Video Call:** Chalu voice call ke beech video upgrade third-party dialer me supported nahi hota.
- **Call Waiting:** SIM/carrier (jaise Jio) ki taraf se line par Call Waiting ON hona zaroori hai.
