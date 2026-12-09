# Sannidhi | Round 2 submission

**Start the judge-accessible browser prototype (no keys):**

```bash
docker compose up --build
```

Then open **http://localhost:3000**. The root page is the functioning
Sannidhi reviewer interface, not a server placeholder. This is a browser
companion to the native Android app. It demonstrates regional speech,
nickname-aware simulated direct calls, scam/OTP sample notifications,
medicine/check-in workflows, caregiver settings and browser audio recording.
Use the included scenario controls if your browser has no microphone or
regional speech service. Browser calls, family messages, notifications and
reminders are simulated; the native APK is used for real Android actions.
Browser app links/recording retain browser-specific permission prompts.
The browser demo is for sample data only and is not a production caregiver
service. No API key or .env file is necessary. Optional cloud-review settings
are documented in .env.example; default mode is local and key-free.

**Native phone prototype:** build with `./gradlew :app:assembleDebug`
or download the signed debug APK from GitHub Actions. This is the version
used in the phone demo. The existing Android source, Gradle wrapper,
features and tests are unchanged by adding the Docker companion.

**Review tests:** `cd review-web && npm test` (Node.js 22+).
Stop the container with `docker compose down`.

---

# Sannidhi — native Android phone-test prototype

This is a standalone Android app, not a website, WebView, Docker service or
localhost. The native home screen retains Sannidhi's green-and-gold senior
design and uses Android's SpeechRecognizer, TextToSpeech, PackageManager,
dialer, MediaRecorder and notification APIs.

**Build:** GitHub Actions validates the Gradle 8.9 wrapper, runs the Java self-tests, compiles and verifies a signed debug APK, and uploads it as a downloadable artifact. Real-device behavior depends on the phone's speech engine and must be tested on the phone.

## 2.5.4 news test

The Android test APK installs as **Sannidhi News Test** alongside 2.5.3.
To build that APK locally, use `./gradlew :app:assembleDebug -PsannidhiNewsTest`.

- Tap the mic and say “What is the latest news?”, “ఈరోజు తాజా వార్తలు చెప్పు”,
  or “आज की ताज़ा ख़बरें सुनाओ”. Sannidhi reads up to three dated headlines
  from the selected Indian Google News edition and names their publishers.
  Tap a headline to read its article.
- Try “Latest news about electric vehicles” or “What is the new G.O. on electric
  vehicles in Telangana?” Government-order results are related headlines.
  The search link opens government websites for checking the order itself.
- News needs internet access. If the feed times out or has no fresh items,
  Sannidhi says so and offers a search link.

## App description for 2.5.3

Sannidhi is a voice-first Android companion for older adults. Tap the mic and
speak in Telugu, Hindi, or English to call family, manage alarms, open apps,
find videos, or ask a question. Google Search, YouTube, and AI are available
without entering an API key or enabling an integration in Settings.

**Heads up.** Google Search and YouTube need internet. Some new videos open
as search results, and some phones need a one-time AI model download. Your
Clock app may open its own controls, for example when you ask to change a
timer or when several alarms match a time.

### Voice and Clock behavior

- “Keep alarm at 9:30” requests a one-time 09:30 alarm. “Remove the alarm at
  9:30” requests dismissal of that time. Say “9:30 PM” for an evening alarm.
  “Cancel my alarm” asks for the time. “Cancel the next alarm” targets the
  next scheduled or currently ringing alarm.
- “Snooze the alarm for five minutes” requests a snooze for a ringing alarm.
  Pausing, restarting, or stopping an active timer opens the Clock app’s
  timers. Android supports dismissing expired timers through a separate action.
- Clock decides whether the action is supported, how it displays multiple
  matches, and whether dismissal of a repeating alarm affects just the next
  occurrence. Permanent changes to repeating alarms or multiple alarms are
  handled in Clock.
- The app prefers a compatible installed Wispr Flow Android speech service
  when the device exposes one and can switch to Android recognition if that
  service fails. On typical Android installations, the phone's speech
  recognizer handles the voice-only mic. Direct Wispr API transcription
  requires documented speech access from Wispr.

### Default service configuration

The APK works without a server. Google Search and Maps use Google links.
YouTube opens curated or saved titles directly and can open YouTube search
for new titles. AI uses Gemini Nano on supported devices, with a verified
Qwen 2.5 0.5B model as the downloadable on-device fallback.

For a build with managed cloud services, deploy the existing Node/Docker
server behind HTTPS, set `GEMINI_API_KEY` and `YOUTUBE_DATA_API_KEY` on that
server, and build the APK with `SANNIDHI_SERVICE_ORIGIN` set to its HTTPS
origin. In GitHub Actions, this is a repository variable containing only the
public origin. Keep both provider keys server-side. The static browser
deployment does not host these endpoints.

With that setup, the app uses Gemini 3.5 Flash-Lite for eligible questions
and the YouTube Data API for new video searches. Only the current eligible
question or video query and its language are sent to the corresponding
service. The app uses its built-in fallbacks when the server is unavailable
or its quota is reached. Provider free tiers have usage limits. The server
has per-process limits, so apply a shared rate limit at the HTTPS edge if
deploying multiple instances.

## Build an APK (choose one)

### Option A — GitHub Actions
1. Create or open your Sannidhi Android source repository.
2. Upload the **contents** of this directory, including the hidden
   `.github/workflows/build-android.yml` directory. Do not upload personal
   contact data or a signing key.
3. In the repository, select **Actions → Build Sannidhi Android APK →
   Run workflow**. Pushing the source to main/master also starts the build.
   No API keys or secrets are required.
4. When the workflow succeeds, download **Sannidhi-v2.5.3-native-test-apk** from
   the run's Artifacts section (sign in to GitHub). Extract its ZIP to find
   `Sannidhi-v2.5.3-debug.apk`.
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

## Version 1.6: speech-language controls and reliable settings save

- Tap **⚙ Settings** in the top-right corner (long-pressing Sannidhi also works). Choose Telugu, Hindi, or
  English; preview the phone's installed voice. The phrase set is simplified
  in each language. Voice/accent quality depends on installed Android TTS.
- Tap **Allow phone contacts & calls** inside Settings. Android requests
  Contacts and Phone permissions. Sannidhi can read saved phone names and
  numbers locally, resolve matching calls, and import a selected contact into
  a family card. Phone numbers stay in local memory unless explicitly saved
  by the caregiver. Device contacts are not uploaded by Sannidhi.
- Add family cards with the large **+ Add family member** button after the
  existing cards. Save a name and phone number; use comma-separated nicknames
  such as చిన్నా, Chinna, Chyna, छोटू. Configure the first contact with a
  phone number for family-warning drafts. A clear named call is direct after
  Android Phone permission; there is no yes/no step.
- Android launcher discovery and targeted visibility now include ChatGPT
  and common app packages; a known explicit app command can use Android's
  own launch sender on supported devices if its launcher entry was hidden.
  The recognizer can use public app-name bias strings on supported phones;
  it is not a guarantee of perfect transcription.
- For an ambiguous call, Sannidhi asks for the name once (not yes/no) and
  automatically listens again. A clear name and call command proceeds
  straight to the spoken acknowledgement and dial request.
- Activities and Messages show local action history (up to 300 recent
  events), including call requests, apps opened, recordings, medicine logs,
  reminders, WhatsApp drafts, and suspected scam alerts. These are not a
  full device call log or a private SMS/WhatsApp inbox. No raw messages, OTPs,
  phone numbers or saved speech transcripts are retained in the history.
- Silence and cancellation do not cause spoken errors or unsolicited “okay.”
  Sannidhi greets the elder when ready and speaks a short, natural statement
  before opening an app, calling, or starting a recording. The action follows
  automatically; speech completion has a bounded 3.2-second deadline, never
  a yes/no question. Tapping the orb interrupts speech immediately and opens a new listening session.
  On compatible devices the optional foreground echo-cancelled detector
  attempts to stop speech when the elder speaks. The device may not support
  acoustic echo cancellation or the first part of an interruption may be
  missed, so tap-to-interrupt remains available. Interruption samples are
  never stored or sent.
- **Voice-only home (v1.8):** Tap the microphone once and speak when the
  listening indicator appears. The Android speech service captures voice
  directly in the background of this app, and Sannidhi routes the final
  recognised command automatically. There is no editable command field,
  keyboard, Run button or separate voice page. The microphone permission
  is requested once if needed. Flow installation is not required.
- **Wispr Flow integration status:** the former text-field/Bubble
  workaround was removed. The public Wispr Android help describes
  inserting dictation into an editable field, not a callable transcription
  endpoint for this voice-only UI. A documented, authorized Wispr API/SDK
  would be required to replace the current Android speech engine. No
  Wispr API key or undocumented endpoint is embedded or used.
  Reference: https://docs.wisprflow.ai/articles/8858845757

## v1.8 test checklist

1. Open the top-right settings gear. Edit **Name shown on home screen**.
   Check the live name preview. Tap the fixed **Save all changes & return**
   at the bottom; the app stores every setting in a single preferences
   transaction and immediately rebuilds the home screen with that name.
2. For English app names, choose **Listening language → English (India)**.
   This does not alter the regional speaking language or phrases. Auto
   mode starts with Indian English and can switch to the selected regional
   model on compatible phones with both models installed. If speech
   recognition fails it retries inside the app using the regional model.
3. Say "Open GitHub". The GitHub Android package and commonly transcribed
   variants are now included, including Git Hub, Get Hub and regional
   spellings. Installed-app lookup handles narrowly bounded spelling
   mistakes only when one installed app uniquely matches. Calls are never
   resolved using fuzzy spelling.
4. Use **Settings → Test voice microphone** to test the same in-app
   recognition path. The Settings diagnostic displays the actual latest
   transcript, language, alternatives and engine error in memory only.

Native Android recognition is still dependent on the installed speech
service and language models. No Wispr API key is claimed.
The home microphone never opens a text input or Flow Bubble.

## v1.9 everyday phone commands

| Say | Expected action |
|---|---|
| Set an alarm at 12:00 | Requests an alarm at 12 noon via Android Clock |
| Set alarm at 6:30 PM | Requests an 18:30 alarm |
| Set timer for five minutes | Requests a 300-second timer |
| Check whether any fake messages are there or not | Scans visible SMS/WhatsApp notifications with local scam indicators |
| What time is it / what is today's date / battery percentage | Speaks the answer |
| Turn on / off flashlight | Changes the flash (Camera permission required once) |
| Increase / decrease volume | Changes media volume |
| Open Wi-Fi / Bluetooth / mobile data settings | Opens the corresponding Android settings |
| Take a photo | Opens the camera; user controls the shutter |
| Show messages / show missed calls | Requests the system messaging/call-history screen |
| Send a message to Chinna saying I am home | Opens a populated SMS draft for review and Send |
| Send a WhatsApp message to Chinna saying I am home | Opens a WhatsApp draft; never silently sends |
| Show alarms / show activity history / open settings | Shows the respective screen |

Commands work through the app's voice-only mic. Alarm and timer time
formats support common English, Telugu and Hindi numeric phrases.
Set-alarm/timer requests are delegated to the phone's Clock app, which
may display its own UI. The application does not claim an alarm is
installed unless Clock handles it; check the Clock app after testing.

Manual scam checking requires Android notification access. It examines
only currently visible SMS/WhatsApp notifications; previous local
warnings are separately reported. It does not inspect private chat
history or guarantee that a message is genuine. Raw message contents
and OTPs remain unpersisted. The offline rules are heuristic and
cannot reliably detect every scam.

An unsupported, recognised command now receives a limitation message
rather than an endless request to repeat. Missing time or an ambiguous
name can get one targeted clarification. Recognition is still supplied
by Android; not every phone task can be controlled directly by an app.

## v2.0 entertainment and photos

- "Play Super Batam from YouTube" opens the YouTube search for exactly
  that spoken title. It does not guess a video ID or claim a video has
  started. The user may need to select the result.
- "Play music", "play devotional songs", or "play old Telugu songs on
  Spotify" requests playback through Android's media-play-from-search
  intent or an active compatible media session. Choose a preferred
  installed music app in Settings → Music preference. Named providers
  override this choice. If a provider does not implement playback
  requests, the app opens its search or main screen instead.
- "Next song", "pause music", "resume music", "previous song" request
  playback controls. Notification access enables active-session control;
  otherwise the system's media-key dispatch is attempted.
- "Take a photo", "click a photo from my camera" and "take a selfie"
  launch Sannidhi's visible camera preview, display a three-second
  countdown, then take the actual JPEG. Camera permission is required
  once. Photos save to Pictures/Sannidhi in Gallery on Android 10+;
  older Android versions save app-private copies. "Show my photos"
  opens the relevant photo view. The visible Cancel button stops capture.
  Camera access and third-party media behavior still need device testing.

## What to test on the phone

| What to try | Expected behavior |
|---|---|
| Open Sannidhi | Large clock, greeting, one mic orb |
| Tap mic once, speak “వాట్సాప్ ఓపెన్ చెయ్” | Recognised words appear; immediately opens installed WhatsApp |
| Say “వద్దు” or “కాల్ వద్దు” | Returns to home; no action |
| “Open Instagram”, “Open YouTube”, “Open Camera”, or other installed name | Speaks an acknowledgement; launches the matching installed app without confirmation |
| “చిన్నాకి కాల్ చెయ్” | Calls the configured family number directly with Phone permission; no second question |
| “ఆడియో రికార్డ్ చెయ్” | Records real audio into private app storage, with red timer |
| Tap red stop or wait 5 minutes | Stops microphone and saves the audio |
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
  engine. Clear completed commands execute directly, without a second
  confirmation question in any language.
- The app displays **Heard:** so you can tell whether the recognizer
  transcribed your words correctly. The latest transcript stays in memory,
  not a persistent transcript log.
- Completed speech triggers clear commands directly; partial transcripts never
  initiate an action. A conflicting contact or low-confidence call is not dialed.
  Recognition considers up to five Android alternatives.
- The microphone shows its state, waits quietly for up to about 15 seconds
  for speech (the engine may endpoint earlier), and retries transient failures
  silently once. Silence returns to Home without any spoken error.
- Normal microphone taps never launch the external Android/Google voice dialog.
  The built-in recognizer retries inside Sannidhi; the optional phone voice
  diagnostic is only available when deliberately selected in caregiver settings.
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
The recorder is explicit, foreground-only, stops at five minutes or when
the app fully leaves the screen, and keeps audio in app-private storage.
It waits for the recognizer and speech playback to release the microphone,
retries recorder setup once if the device is busy, keeps the screen awake,
and preserves recordings across transient pauses while visible. During
recording, recognition is paused to avoid capturing or transmitting
the same microphone stream to two consumers. Stop uses the large red orb.

**Phone** permission is required for direct calls: the first clear call
command requests it if needed. Once granted, a clear command calls the
configured family number without a second yes/no question, regardless of
regional language. A bare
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

READ_CONTACTS is optional for addressing real phone contacts. No location, storage-wide, accessibility or screen capture permission is needed by Sannidhi.

## Prototype boundary

Native source is provided. The automated APK build is configured; a real-device test is still necessary. There is no hosted website dependency. Wispr Flow is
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

## v2.1 — Everyday playback, daily routines and localized settings

v2.0 remains in Git history at commit 024f6d9f7b57574590ce7d0256b17ddd98cab959.
v2.1 retains native calling, app launch, camera, recording, safety, alarms,
medicine and activity history. The app launches with no secret keys.

- **Music:** “Play songs” first attempts to resume the selected or most recent
  media session, including a paused track. When notification access is not
  available, it tries Android's last media-button receiver; then uses the
  standard any-music search-and-play intent. Actual playback depends on the
  receiving app, active session and device.
- **Video:** “Play Super Bottom from YouTube” first checks a saved exact video
  link, then tries the YouTube media session and Android video-play intent.
  If neither is supported, the assistant explicitly announces a YouTube search
  fallback. There is no fabricated video-ID lookup; arbitrary title lookup
  without YouTube Data API credentials cannot guarantee autoplay. In Settings
  → Music & videos, save the spoken title and actual YouTube share link once.
- **Daily classes:** “Remind me every day at 7 PM to attend my Zoom class”
  creates a recurring routine. If time or app selection is missing, a small
  setup dialog appears. In Settings → Daily routines & classes, a caregiver
  can edit the time, app, optional matching notification phrase (e.g. a named
  Telegram group), and HTTPS meeting/class link. Routine notification access
  is opt-in. Only a matching timestamp is retained, not notification contents.
  A matching update is not proof of an actual class. No matching update is
  **unknown**, not proof that a class is canceled. Android cannot read all
  private in-app schedules. Tap a reminder to open the stored link/app, or
  say “Open my class.” Reminders recur after restart and time-zone changes.
  Grant notification permission and exact-alarm access for precise scheduling;
  inexact fallback may be delayed by Android power management. While Sannidhi
  is foregrounded, the reminder is spoken; while backgrounded it is an Android
  notification, never an unsolicited background app launch.
- **Settings:** a centered settings gear, no home version/hint line, name and
  language, real family members only, one blank nickname/number card on a
  fresh install, plus button, collapsible routine/media/safety/history/advanced
  sections, and a persistent save button. Save the selected language to apply
  Telugu, Hindi or English throughout app-owned screens; app-provided names,
  personal names, links and OS/provider UI remain as supplied.
- Speech is still Android SpeechRecognizer. A Wispr API is not configured.
  No claim of Wispr-backed voice recognition is made.

### Testing v2.1
The workflow now runs RouterSelfTest, SafetyRulesSelfTest and RoutineSelfTest
before building the signed debug APK. Physical Android microphone quality,
third-party media behavior and scheduling under device battery restrictions
must be checked on the actual phone. Debug APK certificates issued by separate
CI runners may differ; retain older builds and avoid erasing user data to
resolve a signature conflict without a backup.

## v2.2 — Recipe playback, accessible theme and simpler settings

- “Play paneer recipe”, “show me paneer recipe”, Telugu “పనీర్ రెసిపీ
  చూపించు”, Hindi “पनीर रेसिपी दिखाओ”, cooking, tutorial and how-to video
  requests go to YouTube instead of music. A short localized acknowledgement
  is spoken before opening the exact search. A saved video link opens its
  specific video directly. If a compatible active YouTube session actually
  reports matching media playback, the app confirms it; otherwise it opens
  the search. No claim that a third-party app played a video merely because
  Android accepted an intent.
- Named music requests have an audible acknowledgement; provider search and
  YouTube search are fallbacks if the relevant player cannot receive the
  request. Generic music continues the last paused session where supported.
- Settings now uses seven clear navigation categories (personal appearance,
  family, daily routines, music, medicine/safety, activities, voice/access).
  Open just one category; drafts remain when returning to the category menu.
  Save at the bottom. Original features and stored data remain.
- Personal & appearance includes Default (original green), Light and Dark.
  Both home and settings follow the saved theme. Native dark widgets and
  camera controls use the matching colors. Theme text, cues and buttons
  pass the JVM contrast checks.
- Auto speech uses the selected region first, uses the last successful
  speech language on subsequent utterances, and retries with Indian English
  if necessary. Supported Android 14+ bilingual switching is limited to
  installed language models. More recipe/title bias words, longer pauses,
  and a single retry are provided; only a repeated partial received after
  end-of-speech and a recognizer failure can recover a **video search**.
  No partial result can execute calls, camera, messages, recording, alarms
  or routine changes.
- Android's documented RecognitionService interface is used. Automatic
  voice mode checks whether the official Wispr Flow Android package
  advertises a compatible exported service. If none is present, Android
  speech recognition is used and the settings screen says so. The public
  Wispr Android dictation documentation describes the floating bubble;
  no documented direct audio API for this integration was provided.
  Sannidhi does not acquire private tokens, use reverse-engineered APIs,
  insert editable text fields, or claim a Wispr connection when unavailable.
  An organizer-provided official API specification is needed for a true
  direct Wispr transcription backend. No keys are required to build or run.
- GitHub Actions builds on the previously verified Ubuntu 24.04/SDK 35
  runner. Four local self-test suites cover previous behavior and new
  recipe, speech recovery, language fallback and theme contrast checks.

## v2.3 — Everyday command recognition and helpful recovery

The prior v2.2 build is preserved. This release addresses the generic
“I cannot do that task yet” response when a final speech transcript did not
match the finite local router.

- The command router recognizes more polite and conversational alternatives,
  Telugu/Hindi script and commonly spoken Romanized Telugu/Hindi, for existing
  app launch, contact calls, messages, photos, recording, alarms/timers,
  media, safety, time/date and volume/flashlight actions.
- Missing message text opens the named contact's composer without inventing a
  body or silently sending anything. Explicit daily medicine reminders and
  one-shot Clock reminders use only the stated time. Existing medicine dose
  logging and class routines remain available.
- Additional bounded voice routes: command help, installed apps, phone
  contacts, scam history, display settings, theme changes, explicit public
  web searches and map searches/directions. Internet and Maps results are
  delegated to the browser/Maps; Sannidhi does not pretend to know live data.
- Automatic listening uses Indian English first for mixed-language speech
  when bilingual models are unavailable, remembers the last successful
  locale, and retries in the alternative regional model. On supported
  Android models, optional language detection can guide the single retry.
  Manual regional/English selection and the compatible-service discovery
  remain. Actual Wispr direct API integration still requires its official
  specification.
- One context-specific clarification is permitted for an unrecognized
  completed transcript; a repeated failure shows relevant supported command
  examples and explicitly states no action was taken. Unknown speech is
  never sent to an external search engine as a guess, never executes an
  arbitrary command, and is not saved as raw speech in the activity log.
- Retain confidence indices when dropping blank recognition alternatives.
  Fuzzy app-name recovery cannot override a credible conflicting or cancelled
  transcript. Direct calls and other sensitive actions retain strict
  unambiguous final-transcript requirements.
- Five Java test suites run before the Android debug APK is built and
  signature-verified. Phone-level speech accuracy, device-specific permissions
  and third-party playback still need real-device testing.

## v2.4 — Conversational AI, traditional floral wallpaper, direct YouTube

This section describes the historical v2.4 configuration. Current builds use
the default service configuration described above.

Version 2.3 remains preserved at commit e1fbc9a027c38264e90b1e126669507615650cfc
and in its previous APK. The v2.4 native app retains the previous speech
recognition and TTS settings, phone features, daily routines, and theme choices.

### Conversational answers
Tap the existing microphone and ask a basic or medium-level question. Clearly
recognized phone commands still execute through the previous local router. The
answer-only path cannot issue device commands or call tools. Replies are short,
in the selected Telugu, Hindi or English language, and are read aloud through
the unchanged regional TTS. The last two conversation turns are volatile and
are not saved to activity history.

- **Gemini Nano**: free on-device generation through Google's official ML Kit
  prompt SDK, when the phone's AICore supports it. Settings → AI answers &
  direct video → Check / prepare free on-device AI. The user initiates model
  download; availability varies by model/device.
- **Gemini Flash-Lite**: optional official Gemini Developer API (2.5 Flash-Lite
  or 3.1 Flash-Lite). A caregiver can enable online AI and enter an unbilled
  free-tier key from Google AI Studio. Network access, per-project limits and
  service availability apply. No paid subscription or secret is built in.
  Only spoken questions and recent conversation context are sent after opt-in;
  avoid personal details. Key storage uses Android Keystore AES-GCM.
- Common greetings and a few factual answers work locally even without either
  model. These are clearly identified as basic answers rather than LLM
  output. Other questions explain that an AI model needs setup. The main app
  starts without keys. No claim of guaranteed unlimited free cloud usage.
- Explicit, unsupported device commands are not invented or executed by an
  AI answer. The existing contextual clarification remains in place.

### Direct media playback
The known verified Saregama Telugu recording of M. S. Subbulakshmi's
Sri Venkateswara Suprabhatham is opened directly with the official YouTube
watch URL (krGYd5tZe0A). Common transliteration variants map to that recording.
An explicitly different singer or composition is not substituted.
Other verified titles, saved favorites, evergreen Telugu/Hindi tracks and
a Telugu paneer recipe video offer direct watch URLs without a key.
"Play songs" defaults to a fresh YouTube music selection instead of resuming
the paused session; "resume music" still resumes. Explicit music apps and the
previous music preference can still be used by turning off the new YouTube
default switch.

For arbitrary new titles, Settings → AI answers & direct video → YouTube Data
API key enables official search.list and videos.list requests. The resolver
filters relevant playable public candidates and ranks the relevant results by
likes, then views. This is ranking within the returned results, not a claim
of global highest likes. Actual playback is subject to YouTube app behavior,
availability, ads, network or account restrictions. If no accurate ID is
available, a clearly identified search fallback remains; it never invents
an ID, scrapes YouTube, or automates clicks inside the app. There is no
required API key for the judges' startup.

### Appearance
Subtle drawn lotus, floral rosettes and rangoli-inspired vines decorate the
existing Default, Light and Dark backgrounds. The central reading area,
clock, voice orb and scam alert remain high contrast. Settings structure
and existing controls are retained.

### Verification
Six Java self-test suites verify the previous command routes plus
conversational questions, mixed-language phrases, verified watch IDs, fresh
versus resume behavior and like-based ranking. GitHub Actions compiles and
signature-verifies the APK. Live cloud calls require the owner's free keys,
and device-specific Nano support and YouTube playback must be verified on
actual Android hardware.

## v2.4.1 — Notification command hotfix

"Check my notifications", "read my notifications", "how many notifications",
and equivalent Telugu/Hindi commands now route to the Android notification
listener instead of the unrecognized-command or AI answer paths. The result
is a spoken, on-screen summary of current active notification counts and their
app sources, excluding duplicate group summaries. It does not read private
notification text or send notification contents to an AI. It does not claim
to see dismissed notification history. Android notification-listener access
is required once: the command opens the appropriate permission screen and
retries after returning to Sannidhi. The check runs on an independent worker
with a bounded wait for the notification service to connect. Scam-message
screening remains a separate command and all v2.4 features are preserved.

## Version 2.5 — natural voice and premium design

Version 2.5 is a native Android upgrade; previous v2.4.1 is preserved in
Git history. The existing voice recognition/TTS configuration, contacts,
nicknames, calling, notifications, guardian, music/video, camera, alarms,
recordings, routines and family settings remain. The launcher and settings
now use a jade/ivory/dark gradient wallpaper, restrained Indian lotus
ornament, and translucent high-contrast surfaces.

### Default AI (no key)
No LLM key or model selector is required. The app first checks the device
for Gemini Nano. On other compatible phones, it offers a one-time download
of the fixed Apache-2.0 Qwen2.5-0.5B-Instruct MediaPipe model (~547 MB).
In Settings > AI companion & videos, tap Prepare free AI once; the first
AI request can also offer setup. Wi-Fi and sufficient RAM/storage are
recommended. The model bundle is downloaded over HTTPS and verified
against the published SHA-256 before installation. Inference is local,
with no conversation sent to an AI API. MediaPipe SDK may collect usage
metrics. Android speech recognition and third-party apps retain their own
network behavior. Model source:
https://huggingface.co/litert-community/Qwen2.5-0.5B-Instruct

Supported commands still use the immediate local router, including calls
without a yes/no confirmation. For an unfamiliar phrasing the default
AI can interpret intent and answer normal questions. Model outputs are
validated against a finite set of supported Android actions and known
installed apps; titles and times must come from the transcript. The model
cannot invent contact numbers, send messages, or execute arbitrary code.
Not every conceivable phone operation is exposed by Android or third-party
apps; failed or genuinely ambiguous recognition remains safe. Small local
models may misunderstand complex or regional questions. AI model
loading/inference depends on hardware and is not guaranteed on all
phones; ordinary command routing works without the download.

YouTube Data API remains **optional and separate from AI**. It enables
official search by arbitrary spoken title and video statistics for
ranking; without it, saved/verified direct video links still work,
and unknown videos use the existing search fallback. YouTube controls
whether playback actually starts. The key is stored locally, not in
this repository. There are no secrets required for building/installing.

Run the CI JVM tests including IntentInterpreterSelfTest, then assemble
and verify the debug APK. Model setup and on-device recognition/playback
still require testing on actual Android hardware.

Version 2.5.1 adds recovery when Android AICore is already downloading or its provisioning callback stalls; the approved local-model fallback is used if necessary.

### Version 2.5.2 — spoken phone numbers

Preserves v2.5.1 and adds a dedicated read-only phone-number action:
“Tell me Chinna's phone number”, “చిన్నా నంబర్ చెప్పు”, “चिन्ना का नंबर बताओ”,
or “Check my phone number”. Saved nicknames and device contacts are resolved
locally. The actual stored number is displayed and spoken digit by digit in the
chosen language, including leading zeroes and the country code. Unclear names
receive one name clarification; conflicting requests never dial a contact.
The lookup does not send phone numbers to the AI or log them.

For the owner's number, Android first uses the optional number saved under
Settings > Personal & appearance. If it is blank, Sannidhi requests the
READ_PHONE_NUMBERS permission only when needed and reads the default voice
subscription (the default subscription if no voice default exists). Some
carriers do not expose their number to Android. In that case, save it once in
the optional field; no number is guessed. All other interface and functionality
remain unchanged.
