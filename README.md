# Sannidhi — native Android phone-test prototype

This is a standalone Android app, not a website, WebView, Docker service or
localhost. The native home screen retains Sannidhi's green-and-gold senior
design and uses Android's SpeechRecognizer, TextToSpeech, PackageManager,
dialer, MediaRecorder and notification APIs.

**Build status:** the pure Java intent and safety rules were compiled and
tested independently. All Android Java files were syntax-checked and the
manifest/resources parsed. The official Gradle 8.9 wrapper is included
and its JAR and distribution checksums are verified/pinned. An Android SDK and phone were not available in
the source-generation environment, so an APK has not yet been built or
device-tested. The included GitHub Actions workflow compiles a debug APK
and uploads it as a downloadable artifact.

## Build an APK (choose one)

### Option A — GitHub Actions
1. Create or open your Sannidhi Android source repository.
2. Upload the **contents** of this directory, including the hidden
   `.github/workflows/build-android.yml` directory. Do not upload personal
   contact data or a signing key.
3. In the repository, select **Actions → Build Sannidhi Android APK →
   Run workflow**. Pushing the source to main/master also starts the build.
   No API keys or secrets are required.
4. When the workflow succeeds, download **Sannidhi-native-test-apk** from
   the run's Artifacts section (sign in to GitHub). Extract its ZIP to find
   `Sannidhi-debug.apk`.
5. Transfer the APK to your test phone and install that trusted test build.
   Follow normal Android installation prompts; do not disable device
   security or grant unrelated permissions.

### Option B — Android Studio
Open this project root (the folder containing settings.gradle and app/).
Use JDK 17, Android SDK 35, and Gradle 8.9 / Android Gradle Plugin 8.7.3.
Install the required SDK components using Android Studio's official SDK
Manager and sync the Gradle project. Then build the debug APK or run it
on a connected test phone. The included Gradle wrapper downloads the
verified Gradle distribution automatically; a global Gradle install is
not required. On Linux or macOS:

```sh
./gradlew :app:assembleDebug --no-daemon
```

On Windows, double-click `Build-APK.bat` or run
`gradlew.bat :app:assembleDebug --no-daemon` in the project directory.

The generated file is `app/build/outputs/apk/debug/app-debug.apk`.
You do not need a server, Google Cloud key, OpenAI key or web account.
The device's default speech recognition service may need an internet
connection and the relevant language pack.

## What to test on the phone

| What to try | Expected behavior |
|---|---|
| Open Sannidhi | Large clock, greeting, one mic orb |
| Tap mic once, speak “వాట్సాప్ ఓపెన్ చెయ్” | Recognised words appear, asks “వాట్సాప్ ఓపెన్ చేయనా?” |
| Confirm “ఓపెన్ చెయ్” | Actually requests the installed WhatsApp activity to open |
| Instead say “వద్దు” | Returns to home; no app opens |
| “Open YouTube”, “Open Camera”, or other installed name | Resolves the installed app label; only launches after confirmation |
| “చిన్నాకి కాల్ చెయ్” | “చిన్నాకి కాల్ చేయనా?”; opens actual dialer after confirmation if phone number is configured |
| “ఆడియో రికార్డ్ చెయ్”, confirm “రికార్డ్ చెయ్” | Records real audio into private app storage, with red timer |
| Tap red stop or wait 60 seconds | Stops microphone and saves the audio |
| “రికార్డింగ్స్ చూపించు” / “Play recordings” | Lists and plays saved clips |
| “Morning BP tablet vesukunna, Ramesh ki cheppu, night malli gurthu chey” | Confirms, logs reported dose, schedules caregiver-configured reminder; opens WhatsApp draft if recipient exists |
| Hold Sannidhi name | Opens caregiver settings and diagnostic controls |

In caregiver settings choose Telugu, Hindi or English. Configure family
names, a nickname and phone numbers before trying a real call or family
draft. For WhatsApp drafts, use international phone numbers with country
code. The app never silently sends a WhatsApp message. A user must review
the opened draft and tap Send.

## Speech troubleshooting

- Tap the orb once to start listening. Android's speech recognizer is
  foreground/session-based; it is not a continuously running wake-word
  engine. The confirmation question automatically opens a new listening
  session after its final speech segment completes.
- The app displays **Heard:** so you can tell whether the recognizer
  transcribed your words correctly. The latest transcript stays in memory,
  not a persistent transcript log.
- No fixed confidence threshold rejects every code-switched command.
  The router considers up to five Android recognition alternatives.
  Clear app names and common Telugu/Hindi/English spelling variants can
  propose an action, but require explicit confirmation.
- A recognized-but-unknown command is different from a microphone problem.
  Network issues, missing regional language models, permission refusal
  and no speech have separate messages.
- The standard system speech service may use internet. Caregiver settings
  offer an on-device-only option when supported by the phone.
  If the on-device model is missing, the app does not silently use an
  online recognizer. Install the language model or change the setting.
- If the native recognizer fails, use caregiver **Test Android's system voice
  input** to compare the installed system recognizer.
- If the device lacks a Telugu/Hindi TTS voice, the app shows the complete
  regional text instead of selecting a foreign-language voice. Device
  pronunciation quality still depends on the installed speech engine.
- After an unclear reply, Sannidhi retries once and then returns to Home;
  it does not endlessly repeat the same failed prompt.

## Permissions and safety

Grant **Microphone** for voice recognition and audio recording.
The recorder is explicit, foreground-only, stops at 60 seconds or when
the screen is left, and keeps audio in app-private storage. During
recording, recognition is paused to avoid capturing or transmitting
the same microphone stream to two consumers. Stop uses the large red orb.

**Phone** permission is optional: by default a confirmed call opens the
system dialer. If direct calls are enabled in settings and Android grants
CALL_PHONE, the app can request a call to the configured family number
after voice confirmation. Never test direct calls with an emergency number
or a number whose owner has not agreed to the test.

**Notification access** is optional. Enable the local guardian and grant
access through Android Settings. The service examines notification text
from WhatsApp/WhatsApp Business and the default SMS app. It records only
a pending suspected-scam flag and source, not the original message,
and sends no contents to any backend. Real alerts depend on the
notification contents Android exposes and local rules; this is not
a bank or sender verification tool. Ordinary OTP-style messages are quiet.
The app posts a local warning notification and shows a red warning when
opened/in the foreground. Android controls background activity launching.

**Notifications** permission is optional for background reminders and
guardian notices on Android 13+. Reminders are one-shot, inexact OS alarms
and may be delayed; they are not medical advice, are not reliable after
device reboot, and should not be the sole medication reminder.

The app can be selected as an Android home app using **Choose Android home
app** in caregiver settings. This is optional and reversible through the
phone's usual Home app setting. Start by testing it as a regular app.

No contacts-wide, location, storage-wide, accessibility or screen
capture permission is needed.

## Prototype boundary

Native source is provided. A device APK build and a real-device test are
still necessary. There is no hosted website dependency. Wispr Flow is
not embedded as an Android SDK, and the native prototype uses the device's
speech service plus a deterministic local multilingual router rather than
an LLM. The optional guardian is rules-based. A commercial deployment
would need native wake-word support, elder usability testing, validated
regional speech, reliable alarms, stronger caregiver access controls
and a supported messaging integration.

## Official API references
- https://developer.android.com/reference/android/speech/SpeechRecognizer
- https://developer.android.com/reference/android/speech/RecognizerIntent
- https://developer.android.com/reference/android/speech/tts/TextToSpeech
- https://developer.android.com/training/package-visibility
