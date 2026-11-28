# Sannidhi — native Android phone-test prototype

This is a standalone Android app, not a website, WebView, Docker service or
localhost. The native home screen retains Sannidhi's green-and-gold senior
design and uses Android's SpeechRecognizer, TextToSpeech, PackageManager,
dialer, MediaRecorder and notification APIs.

**Build:** GitHub Actions validates the Gradle 8.9 wrapper, runs the Java self-tests, compiles and verifies a signed debug APK, and uploads it as a downloadable artifact. Real-device behavior depends on the phone's speech engine and must be tested on the phone.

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
| Tap mic once, speak “వాట్సాప్ ఓపెన్ చెయ్” | Recognised words appear; immediately opens installed WhatsApp |
| Say “వద్దు” or “కాల్ వద్దు” | Returns to home; no action |
| “Open YouTube”, “Open Camera”, or other installed name | Resolves the installed app label; launches directly when the name is unambiguous |
| “చిన్నాకి కాల్ చెయ్” | Calls the configured family number directly with Phone permission; no second question |
| “ఆడియో రికార్డ్ చెయ్” | Records real audio into private app storage, with red timer |
| Tap red stop or wait 60 seconds | Stops microphone and saves the audio |
| “రికార్డింగ్స్ చూపించు” / “Play recordings” | Lists and plays saved clips |
| “Morning BP tablet vesukunna, Ramesh ki cheppu, night malli gurthu chey” | Logs reported dose, schedules caregiver-configured reminder; opens WhatsApp draft if recipient exists |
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
  session after its final speech segment completes when a spoken reply is needed.
- The app displays **Heard:** so you can tell whether the recognizer
  transcribed your words correctly. The latest transcript stays in memory,
  not a persistent transcript log.
- Completed speech triggers clear commands directly; partial transcripts never
  initiate an action. A conflicting contact or low-confidence call is not dialed.
  Recognition considers up to five Android alternatives.
- The microphone shows its state, waits quietly for up to about 15 seconds
  for speech (the engine may endpoint earlier), and retries transient failures
  silently once. Silence returns to Home without any spoken error.
- If the in-app recognizer repeatedly fails early, Sannidhi can open Android's
  own voice-input dialog instead. Caregiver Settings also has a switch to use
  this system input by default. Offline-only mode never falls back online.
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
- After an unclear completed command, Sannidhi displays a brief instruction
  and waits for the next mic tap; it does not speak over the user.

## Permissions and safety

Grant **Microphone** for voice recognition and audio recording.
The recorder is explicit, foreground-only, stops at 60 seconds or when
the screen is left, and keeps audio in app-private storage. During
recording, recognition is paused to avoid capturing or transmitting
the same microphone stream to two consumers. Stop uses the large red orb.

**Phone** permission is required for direct calls: the first clear call
command requests it if needed. Once granted, a clear command calls the
configured family number without a second yes/no question. Turn off direct
calling in caregiver settings to use the system dialer instead. A bare
nickname, low-confidence call, negation, or conflicting targets do not dial. Never test direct calls with an emergency number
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
