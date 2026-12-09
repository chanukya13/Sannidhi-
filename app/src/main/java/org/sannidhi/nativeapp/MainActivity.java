package org.sannidhi.nativeapp;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.AlarmClock;
import android.provider.Settings;
import android.speech.*;
import android.speech.tts.*;
import android.view.*;
import android.widget.*;

import java.io.File;
import java.text.SimpleDateFormat;
import java.util.*;

public final class MainActivity extends Activity {
    private static final int GREEN=0xff14392E, CREAM=0xffFFF7E4, GOLD=0xffFFD990, MUTED=0xffC4DCD0, RED=0xff912F32;
    private static final int MIC=11,CALL=12,NOTIFY=13,RECORD_MIC=15,CONTACTS_PERMISSION=16,TORCH_PERMISSION=17,PHOTO_PERMISSION=18,PHOTO_CAPTURE_RESULT=19,OWN_NUMBER_PERMISSION=20;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private LocalData data;
    private FloralWallpaper wallpaper;
    private final java.util.concurrent.ExecutorService serviceWorker=java.util.concurrent.Executors.newFixedThreadPool(2);
    private int serviceGeneration=0;
    private final Deque<String> conversationHistory=new ArrayDeque<>();
    private ThemePalette palette=ThemePalette.of("default");
    private LinearLayout settingsShellView,settingsDashboard,settingsActivePanel;
    private ScrollView settingsScroll;
    private final List<LinearLayout> settingsPanels=new ArrayList<>();
    private boolean inSettingsDetail=false;

    private final PhoneDirectory phoneDirectory=new PhoneDirectory();
    private final java.util.concurrent.ExecutorService contactsWorker=java.util.concurrent.Executors.newSingleThreadExecutor();
    private boolean requestingContacts=false,contactRetry=false,clarifyingCall=false,contactsLoaded=false;
    private boolean clarifyingNumber=false,requestingOwnNumber=false;
    private long ownNumberRequestedAt;
    private int clarificationAttempts=0;
    private String lastRecognitionLocale="",lastSuccessfulSpeechLocale="",detectedSpeechLocale="",retryDetectedLocale="";
    private String lastRecognizerError="";
    private List<String> lastAlternatives=Collections.emptyList();
    private final Set<String> installedSpeechModels=new HashSet<>();
    private SpeechRecognizer supportProbe;
    private List<String> pendingContactWords=Collections.emptyList();
    private float[] pendingContactConfidence;
    private long contactsRequestAt;
    private final Map<String,ComponentName> appComponents=new LinkedHashMap<>();
    private LinearLayout root;
    private TextView clock,battery,headline,detail,cue,heard,diagnostic,brand;
    private Button orb;
    private final BargeInMonitor bargeIn=new BargeInMonitor();
    private TextToSpeech tts;
    private SpeechRecognizer recognizer;
    private boolean usingWisprService=false;
    private boolean foreground=false,settings=false,listening=false,speaking=false,ttsReady=false,requestingMic=false;
    private int speechGeneration=0,recognitionGeneration=0,recognitionAttempts=0;
    private static final long INITIAL_LISTEN_MS=15000, SPEECH_LIMIT_MS=30000;
    private static final long RECOGNIZER_START_MS=4500, FINAL_RESULT_MS=3500, WISPR_RETRY_AFTER_MS=60000;
    private long wisprRetryAfter;
    private long listeningStarted=0,callRequestedAt=0,echoGuardUntil=0;
    private String recentSpoken="";
    private boolean requestingCall=false,recordPermissionPending=false,greeted=false,requestingTorch=false;
    private String pendingTorch="",pendingPhoto="";
    private boolean requestingPhoto=false,photoLaunched=false;
    private VoiceRouter.Kind pendingParameter=null;
    private boolean waitingForNotificationAccess=false,waitingForNotificationSummary=false;
    private final java.util.concurrent.ExecutorService notificationWorker=java.util.concurrent.Executors.newSingleThreadExecutor();
    private String callPermissionTarget="";
    private Runnable recognitionRestart;
    private Runnable silenceTimer,ttsAfter;
    private String lastPrompt="",expectedUtterance="",lastHeard="",lastStatus="";
    private String lastUnknownPhrase="";private NaturalCommands.Hint lastUnknownHint=NaturalCommands.Hint.GENERAL;private long lastUnknownAt=0;
    private String page="home";
    private List<VoiceRouter.Item> apps=new ArrayList<>();
    private MediaRecorder recorder;
    private MediaPlayer player;
    private File recordingFile;
    private long recordingStart;
    private static final long MAX_RECORDING_MS=300000;
    private int recordingGeneration=0;
    private boolean recordingStarting=false;
    private final Runnable ticker=new Runnable(){
        @Override public void run(){
            if(!settings&&clock!=null){
                clock.setText(new SimpleDateFormat("h:mm a",Locale.forLanguageTag(data.locale())).format(new Date()));
                BatteryManager bm=getSystemService(BatteryManager.class);
                int level=bm==null?-1:bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
                battery.setText(new SimpleDateFormat("EEE, d MMM",Locale.forLanguageTag(data.locale())).format(new Date())+(level>=0&&level<=100?"   ·   "+level+"%":""));
                if(recorder!=null&&page.equals("recording")){
                    long seconds=(SystemClock.elapsedRealtime()-recordingStart)/1000;
                    detail.setText(String.format(Locale.US,"%02d:%02d  ·  REC",seconds/60,seconds%60));
                    if(seconds>=MAX_RECORDING_MS/1000)finishRecording(true);
                }
                if(foreground&&recorder==null)checkAlerts();
            }
            ui.postDelayed(this,1000);
        }
    };

    private String l(String te,String hi,String en){return data.language().equals("te")?te:data.language().equals("hi")?hi:en;}
    private int dp(float n){return (int)(n*getResources().getDisplayMetrics().density+0.5f);}
    private GradientDrawable round(int color,int radius){
        GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;
    }
    private android.graphics.drawable.Drawable glass(int color,int radius,boolean raised){
        return PremiumStyle.surface(color,dp(radius),dp(1),raised);
    }
    private TextView text(String value,float size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color==GREEN?palette.ink:color==CREAM?palette.homeInk:color==GOLD?palette.homeAccent:color==MUTED?palette.homeMuted:color);
        t.setGravity(Gravity.CENTER);t.setPadding(dp(8),dp(5),dp(8),dp(5));
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        return t;
    }
    private Button button(String label,int color){
        Button b=new Button(this);b.setAllCaps(false);b.setText(label);b.setTextSize(18);
        b.setTextColor(color==GOLD?palette.accentInk:color==GREEN?palette.primaryInk:0xfffff7e4);b.setBackground(glass(color==GOLD?palette.accent:color==GREEN?palette.primary:color,23,true));b.setElevation(dp(2));b.setMinHeight(dp(50));b.setPadding(dp(12),dp(12),dp(12),dp(12));return b;
    }
    private void add(LinearLayout p,View v,int height){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,height==-2?-2:dp(height));
        lp.setMargins(0,dp(6),0,dp(6));p.addView(v,lp);
    }
    @Override public void onCreate(Bundle saved){
        data=new LocalData(this);palette=ThemePalette.of(data.theme());lastSuccessfulSpeechLocale=data.get("last_successful_speech_locale","");
        if(palette.id.equals("dark"))setTheme(R.style.AppThemeDark);
        super.onCreate(saved);NativeNotifications.setup(this);
        systemChrome(palette.home,palette.lightChrome);
        refreshApps();buildLauncher();home(false);probeSpeechSupport();serviceWorker.execute(DefaultAssistant::probe);
        tts=new TextToSpeech(this,status->ui.post(()->{
            ttsReady=status==TextToSpeech.SUCCESS;
            if(ttsReady){
                applyVoice();
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener(){
                    @Override public void onStart(String id){}
                    @Override public void onDone(String id){ui.post(()->completeSpeech(id,false));}
                    @Override public void onError(String id){ui.post(()->completeSpeech(id,true));}
                });
                greetIfIdle();
            }
        }));
        ui.post(ticker);
    }
    private void systemChrome(int background,boolean light){
        getWindow().setStatusBarColor(background);getWindow().setNavigationBarColor(background);
        int flags=getWindow().getDecorView().getSystemUiVisibility();
        int mask=View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        getWindow().getDecorView().setSystemUiVisibility(light?(flags|mask):(flags&~mask));
    }
    private void buildLauncher(){
        palette=ThemePalette.of(data.theme());settingsShellView=null;settingsDashboard=null;settingsActivePanel=null;settingsPanels.clear();inSettingsDetail=false;
        settings=false;root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setGravity(Gravity.CENTER_HORIZONTAL);
        wallpaper=new FloralWallpaper(palette);root.setBackground(wallpaper);root.setPadding(dp(22),dp(18),dp(22),dp(12));root.setFocusableInTouchMode(true);
        setContentView(root);
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
        View spacer=new View(this);top.addView(spacer,new LinearLayout.LayoutParams(dp(58),dp(54)));
        brand=text(l("✳  సన్నిధి","✳  सन्निधि","✳  Sannidhi"),24,GOLD,true);
        brand.setContentDescription(l("సన్నిధి","सन्निधि","Sannidhi"));
        brand.setOnLongClickListener(v->{showSettings();return true;});
        top.addView(brand,new LinearLayout.LayoutParams(0,dp(54),1));
        ImageButton settingsButton=new ImageButton(this);
        settingsButton.setBackground(glass(palette.accent,19,true));settingsButton.setElevation(dp(3));settingsButton.setPadding(dp(12),dp(10),dp(12),dp(10));
        settingsButton.setScaleType(ImageView.ScaleType.FIT_CENTER);
        settingsButton.setImageResource(R.drawable.ic_settings);settingsButton.setColorFilter(palette.accentInk);
        settingsButton.setContentDescription(l("సెట్టింగ్స్","सेटिंग्स","Settings"));
        settingsButton.setOnClickListener(v->showSettings());
        top.addView(settingsButton,new LinearLayout.LayoutParams(dp(58),dp(54)));add(root,top,-2);
        add(root,text(l("సన్నిధి","सन्निधि","A voice that feels like home"),15,MUTED,false),-2);
        clock=text("--:--",53,CREAM,true);add(root,clock,-2);
        battery=text("",17,MUTED,false);add(root,battery,-2);
        LinearLayout centre=new LinearLayout(this);centre.setOrientation(LinearLayout.VERTICAL);centre.setGravity(Gravity.CENTER);
        root.addView(centre,new LinearLayout.LayoutParams(-1,0,1));
        headline=text("",29,CREAM,true);detail=text("",20,CREAM,false);cue=text("",19,GOLD,true);
        add(centre,headline,-2);add(centre,detail,-2);add(centre,cue,-2);
        orb=button("🎙",GOLD);orb.setTextSize(32);orb.setContentDescription(l("వినడం మొదలు","सुनना शुरू करें","Start listening"));
        LinearLayout.LayoutParams circle=new LinearLayout.LayoutParams(dp(130),dp(130));
        circle.gravity=Gravity.CENTER;circle.topMargin=dp(14);centre.addView(orb,circle);
        orb.setBackground(PremiumStyle.orb(palette.accent,dp(9)));orb.setElevation(dp(10));
        orb.setOnClickListener(v->onOrb());
        heard=text("",15,MUTED,false);heard.setMaxLines(3);add(root,heard,-2);
        diagnostic=text("",13,MUTED,false);diagnostic.setMaxLines(3);add(root,diagnostic,-2);

    }
    private void screen(String title,String body,String instructions){
        if(settings)return;
        boolean alert=page.equals("alert");
        root.setBackground(alert?new android.graphics.drawable.ColorDrawable(RED):wallpaper);systemChrome(alert?RED:palette.home,!alert&&palette.lightChrome);
        headline.setTextColor(alert?0xfffff7e4:palette.homeInk);detail.setTextColor(alert?0xfffff7e4:palette.homeInk);
        cue.setTextColor(alert?0xffffd990:palette.homeAccent);heard.setTextColor(alert?0xfffff7e4:palette.homeMuted);diagnostic.setTextColor(alert?0xfffff7e4:palette.homeMuted);
        brand.setTextColor(alert?0xffffd990:palette.homeAccent);
        if(detail.getMovementMethod()!=null)detail.setMovementMethod(null);
        cue.setOnClickListener(null);cue.setClickable(false);
        headline.setText(title);detail.setText(body);detail.setMaxLines(page.equals("answer")?9:Integer.MAX_VALUE);cue.setText(instructions);
        clock.setVisibility(page.equals("home")?View.VISIBLE:View.GONE);
        battery.setVisibility(page.equals("home")?View.VISIBLE:View.GONE);
        heard.setText(lastHeard.isEmpty()?"":l("విన్న మాట: ","सुना: ","Heard: ")+lastHeard);
        diagnostic.setText(lastStatus);
        orb.setText(recorder!=null?"■":listening?"●":"🎙");
        orb.setBackground(PremiumStyle.orb(recorder!=null?RED:palette.accent,dp(9)));
        orb.setTextColor(recorder!=null?0xfffff7e4:palette.accentInk);
        orb.setContentDescription(recorder!=null?l("రికార్డింగ్ ఆపు","रिकॉर्डिंग रोकें","Stop recording"):listening?l("వినడం ఆపు","सुनना रोकें","Stop listening"):l("వినడం మొదలు","सुनना शुरू करें","Start listening"));
    }
    private void status(String value){lastStatus=value;if(diagnostic!=null&&!settings)diagnostic.setText(value);}
    private void home(boolean clearTranscript){
        serviceGeneration++;cancelRecognition();stopSpeech();page="home";recognitionAttempts=0;listeningStarted=0;contactRetry=false;clarifyingCall=false;clarifyingNumber=false;clarificationAttempts=0;pendingParameter=null;
        if(clearTranscript){lastHeard="";lastStatus="";}
        if(settings)return;
        String name=data.elder();
        if(name.equals("Lakshmi"))name=l("లక్ష్మి","लक्ष्मी","Lakshmi");
        screen(l("నమస్కారం "+name+" గారూ!","नमस्ते "+name+" जी!","Namaste "+name+"!"),
            l("చెప్పండి, ఏం కావాలి?","जी, क्या चाहिए?","What can I do for you?"),
            l("మైక్ నొక్కి చెప్పండి","माइक दबाकर बोलिए","Tap the mic and speak"));
    }
    private void onOrb(){
        if(settings)return;
        if(recorder!=null){finishRecording(true);return;}
        if(recordingStarting){cancelRecordStart();home(false);return;}
        if(requestingCall||requestingContacts||requestingOwnNumber||requestingMic||requestingTorch||requestingPhoto||photoLaunched)return;
        if(speaking){interruptSpeech();return;}
        if(page.equals("action")||page.equals("answer_wait")||page.equals("video_wait")||page.equals("news_wait")||page.equals("notification_wait")||page.equals("number_wait"))home(false);
        if(listening){cancelRecognition();home(false);return;}
        page="listen";lastHeard="";lastStatus="";retryDetectedLocale="";clarifyingCall=false;clarifyingNumber=false;contactRetry=false;clarificationAttempts=0;pendingParameter=null;
        listeningStarted=0;recognitionAttempts=0;
        screen(l("చెప్పండి","जी, बताइए","I'm listening"),l("ఏం చేయమంటారు?","क्या कर दूँ?","What would you like me to do?"),"");
        startRecognition();
    }

    private void refreshApps(){
        Map<String,VoiceRouter.Item> discovered=new LinkedHashMap<>();appComponents.clear();
        PackageManager pm=getPackageManager();
        try{
            Intent query=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            for(ResolveInfo i:pm.queryIntentActivities(query,0)){
                if(i.activityInfo==null||i.activityInfo.packageName.equals(getPackageName()))continue;
                String pack=i.activityInfo.packageName,label=String.valueOf(i.loadLabel(pm));
                if(i.activityInfo.exported){appComponents.putIfAbsent(pack,new ComponentName(pack,i.activityInfo.name));discovered.putIfAbsent(pack,new VoiceRouter.Item(pack,label,AppAliases.aliases(pack,label)));}
            }
        }catch(Exception ignored){}
        try{
            LauncherApps launcher=getSystemService(LauncherApps.class);
            if(launcher!=null)for(LauncherActivityInfo i:launcher.getActivityList(null,android.os.Process.myUserHandle())){
                String pack=i.getComponentName().getPackageName();if(pack.equals(getPackageName()))continue;
                String label=String.valueOf(i.getLabel());
                appComponents.putIfAbsent(pack,i.getComponentName());discovered.putIfAbsent(pack,new VoiceRouter.Item(pack,label,AppAliases.aliases(pack,label)));
            }
        }catch(Exception ignored){}
        // Query known packages explicitly when Android's launcher list is incomplete.
        for(String pack:AppAliases.knownPackages()){
            try{
                Intent launch=pm.getLaunchIntentForPackage(pack);
                if(launch==null)continue;
                String label=String.valueOf(pm.getApplicationLabel(pm.getApplicationInfo(pack,0)));
                discovered.putIfAbsent(pack,new VoiceRouter.Item(pack,label,AppAliases.aliases(pack,label)));
                if(launch.getComponent()!=null)appComponents.putIfAbsent(pack,launch.getComponent());
            }catch(Exception ignored){}
        }
        apps=new ArrayList<>(discovered.values());
    }
    private boolean hasContactsPermission(){return checkSelfPermission(Manifest.permission.READ_CONTACTS)==PackageManager.PERMISSION_GRANTED;}
    private void refreshContacts(Runnable after){
        if(!hasContactsPermission()){phoneDirectory.clear();contactsLoaded=false;if(after!=null)after.run();return;}
        if(contactsWorker.isShutdown())return;
        contactsWorker.submit(()->{phoneDirectory.load(getApplicationContext());ui.post(()->{if(!isDestroyed()){contactsLoaded=true;if(after!=null)after.run();}});});
    }
    private String contactNumber(String id){
        if(id.startsWith("device_")){PhoneDirectory.Person p=hasContactsPermission()?phoneDirectory.get(id):null;return p==null?"":p.number;}
        return data.phone(id);
    }
    private String contactName(String id){
        if(id.startsWith("device_")){PhoneDirectory.Person p=hasContactsPermission()?phoneDirectory.get(id):null;return p==null?"":p.name;}
        return data.display(id);
    }
    private List<VoiceRouter.Item> contactItems(){
        List<VoiceRouter.Item> family=data.contacts(),device=hasContactsPermission()?phoneDirectory.items():Collections.emptyList();
        Map<String,VoiceRouter.Item> merged=new LinkedHashMap<>();
        for(VoiceRouter.Item item:device)merged.put(item.id,item);
        for(VoiceRouter.Item f:family){
            String number=data.phone(f.id);List<VoiceRouter.Item> matches=new ArrayList<>();
            for(VoiceRouter.Item d:device){
                if(!number.isEmpty()){
                    if(PhoneDirectory.numberKey(number).equals(PhoneDirectory.numberKey(contactNumber(d.id))))matches.add(d);
                }else{
                    boolean same= f.aliases.stream().filter(x->!x.trim().isEmpty()).anyMatch(x->d.aliases.stream().anyMatch(y->VoiceRouter.norm(x).equals(VoiceRouter.norm(y))));
                    if(same)matches.add(d);
                }
            }
            if(matches.size()==1){
                VoiceRouter.Item match=matches.get(0);VoiceRouter.Item previous=merged.remove(match.id);
                if(previous==null)previous=match;
                String id=number.isEmpty()?match.id:f.id;
                List<String> aliases=new ArrayList<>(previous.aliases);aliases.addAll(f.aliases);
                merged.put(id,new VoiceRouter.Item(id,f.label,aliases.toArray(new String[0])));
            }else if(!number.isEmpty()||matches.isEmpty())merged.put(f.id,f);
            // If a nickname maps to several different numbers, leave the
            // existing candidate names ambiguous; do not invent a number.
        }
        Map<String,VoiceRouter.Item> unique=new LinkedHashMap<>();
        for(VoiceRouter.Item item:merged.values()){
            String key=PhoneDirectory.numberKey(contactNumber(item.id));if(key.isEmpty())key=item.id;
            VoiceRouter.Item existing=unique.get(key);
            if(existing==null)unique.put(key,item);
            else{
                List<String> aliases=new ArrayList<>(existing.aliases);aliases.addAll(item.aliases);
                unique.put(key,new VoiceRouter.Item(existing.id,existing.label,aliases.toArray(new String[0])));
            }
        }
        return new ArrayList<>(unique.values());
    }
    private void requestContactPermission(List<String> words,float[] scores){
        pendingContactWords=new ArrayList<>(words);pendingContactConfidence=scores;
        contactsRequestAt=SystemClock.elapsedRealtime();requestingContacts=true;page="contact_permission";
        requestPermissions(new String[]{Manifest.permission.READ_CONTACTS},CONTACTS_PERMISSION);
    }
    private VoiceRouter.Item appFor(String id){for(VoiceRouter.Item i:apps)if(i.id.equals(id))return i;return null;}
    private String appLabel(VoiceRouter.Item app){
        return app==null?"":AppAliases.regionalLabel(app.id,app.label,data.language());
    }
    private void cancelSilence(){if(silenceTimer!=null){ui.removeCallbacks(silenceTimer);silenceTimer=null;}}
    private void cancelRecognition(){
        recognitionGeneration++;listening=false;cancelSilence();
        if(recognitionRestart!=null){ui.removeCallbacks(recognitionRestart);recognitionRestart=null;}
        SpeechRecognizer old=recognizer;recognizer=null;
        if(old!=null){try{old.cancel();old.destroy();}catch(Exception ignored){}}
    }
    private String recognitionLocale(){
        return SpeechRecovery.commandLocale(data.listeningLanguage(),data.locale(),clarificationAttempts>0?Math.max(2,recognitionAttempts):recognitionAttempts,bilingualReady(),lastSuccessfulSpeechLocale,retryDetectedLocale);
    }
    private boolean bilingualReady(){
        return Build.VERSION.SDK_INT>=34&&data.listeningLanguage().equals("auto")&&!data.locale().equals("en-IN")
            &&installedSpeechModels.contains("en")&&installedSpeechModels.contains(Locale.forLanguageTag(data.locale()).getLanguage());
    }
    private void probeSpeechSupport(){
        if(Build.VERSION.SDK_INT<33||!SpeechRecognizer.isRecognitionAvailable(this)||supportProbe!=null)return;
        try{
            supportProbe=SpeechRecognizer.createSpeechRecognizer(this);
            Intent request=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            supportProbe.checkRecognitionSupport(request,getMainExecutor(),new RecognitionSupportCallback(){
                @Override public void onSupportResult(RecognitionSupport result){
                    installedSpeechModels.clear();
                    for(String tag:result.getInstalledOnDeviceLanguages())installedSpeechModels.add(Locale.forLanguageTag(tag).getLanguage());
                    closeSupportProbe();
                }
                @Override public void onError(int error){closeSupportProbe();}
            });
        }catch(Exception ignored){closeSupportProbe();}
    }
    private void closeSupportProbe(){
        SpeechRecognizer probe=supportProbe;supportProbe=null;
        if(probe!=null)try{probe.destroy();}catch(Exception ignored){}
    }
    private Intent recognitionIntent(){
        Intent input=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        input.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        String locale=recognitionLocale();
        lastRecognitionLocale=locale;
        input.putExtra(RecognizerIntent.EXTRA_LANGUAGE,locale);
        if(!usingWisprService&&Build.VERSION.SDK_INT>=34&&data.listeningLanguage().equals("auto")){
            input.putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_DETECTION,true);
            input.putStringArrayListExtra(RecognizerIntent.EXTRA_LANGUAGE_DETECTION_ALLOWED_LANGUAGES,new ArrayList<>(Arrays.asList("en-IN",data.locale())));
        }
        if(!usingWisprService&&bilingualReady()&&recognitionAttempts<=1){
            input.putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_SWITCH,RecognizerIntent.LANGUAGE_SWITCH_BALANCED);
            input.putStringArrayListExtra(RecognizerIntent.EXTRA_LANGUAGE_SWITCH_ALLOWED_LANGUAGES,new ArrayList<>(Arrays.asList("en-IN",data.locale())));
        }
        input.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,8);
        if(Build.VERSION.SDK_INT>=33){
            ArrayList<String> bias=AppAliases.publicBiasWords();
            bias.addAll(Arrays.asList("play songs","play music","play video from YouTube","YouTube Music","Zoom class","Telegram group","daily reminder","every day at","play paneer recipe","paneer recipe","recipe","cooking video","tutorial","how to make","పనీర్ రెసిపీ","వంట వీడియో","యూట్యూబ్‌లో చూపించు","पनीर रेसिपी","खाना बनाने की विधि","यूट्यूब पर दिखाओ","show my messages","show contacts","set a reminder","take a picture","open WhatsApp","torch on","show installed apps","what time is it","daily medicine reminder","check suspicious messages","check my notifications","show notifications","read notifications","నోటిఫికేషన్లు చూడు","नोटिफिकेशन देखो","ఏం చెప్పాలి","గుర్తు పెట్టు","ఫోటో తీసుకో","मेरे मैसेज दिखाओ","याद दिलाओ"));
            bias.addAll(Arrays.asList("set an alarm","keep alarm","remove the alarm","cancel the alarm","turn off the alarm","snooze the alarm","show alarms","set a timer","stop the timer","cancel the reminder",
                "అలారం పెట్టు","అలారం తీసేయి","అలారం ఆపు","టైమర్ పెట్టు","టైమర్ ఆపు",
                "अलार्म लगाओ","अलार्म हटा दो","अलार्म बंद करो","टाइमर लगाओ","टाइमर रोक दो"));
            bias.addAll(Arrays.asList("latest news","today's headlines","government order","new electric vehicle rules","G.O.","Telangana","తాజా వార్తలు","ఈరోజు వార్తలు","జీవో","ఎలక్ట్రిక్ వాహనాలు","आज की खबरें","ताज़ा समाचार","सरकारी आदेश","इलेक्ट्रिक वाहन"));
            if(data.flag("offline",false))try{java.util.Iterator<String> keys=new org.json.JSONObject(data.get("favorite_videos","{}")).keys();while(keys.hasNext()&&bias.size()<120)bias.add(keys.next());}catch(Exception ignored){}
            if(data.flag("offline",false)){
                for(VoiceRouter.Item item:contactItems()){if(bias.size()>=100)break;bias.add(item.label);}
            }
            input.putStringArrayListExtra(RecognizerIntent.EXTRA_BIASING_STRINGS,bias);
        }
        input.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true);
        // These are advisory to the installed speech engine. Give natural
        // pauses more room where supported; do not execute partial guesses.
        input.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,2200L);
        input.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,1650L);
        if(data.flag("offline",false))input.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true);
        return input;
    }
    private void startRecognition(){
        if(!foreground||settings||speaking||recorder!=null||listening||requestingCall||requestingContacts||requestingOwnNumber||requestingMic)return;
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            requestingMic=true;requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},MIC);return;
        }
        boolean offline=data.flag("offline",false);
        if(listeningStarted==0)listeningStarted=SystemClock.elapsedRealtime();
        closeSupportProbe();
        if(offline&&(Build.VERSION.SDK_INT<31||!SpeechRecognizer.isOnDeviceRecognitionAvailable(this))){
            home(false);status(l("ఈ ఫోన్లో ఆఫ్‌లైన్ వాయిస్ లేదు. సెట్టింగ్స్ చూడండి.","इस फ़ोन पर ऑफ़लाइन पहचान उपलब्ध नहीं है।","On-device recognizer unavailable. Check settings."));return;
        }
        boolean androidAvailable=SpeechRecognizer.isRecognitionAvailable(this);
        ComponentName wispr=!offline&&SystemClock.elapsedRealtime()>=wisprRetryAfter?VoiceService.compatibleWispr(this):null;
        usingWisprService=wispr!=null&&(!androidAvailable||(recognitionAttempts==0&&clarificationAttempts==0));
        if(!offline&&!usingWisprService&&!androidAvailable){
            home(false);status(l("ఫోన్‌లో మాట వినే సేవ లేదు. సెట్టింగ్స్ చూడండి.","फ़ोन में बोलकर लिखने की सेवा नहीं है। सेटिंग देखें।","Android speech recognition is unavailable. Check Settings."));return;
        }
        cancelRecognition();int generation=++recognitionGeneration;
        recognitionAttempts++;detectedSpeechLocale="";
        try{
            recognizer=offline&&Build.VERSION.SDK_INT>=31?SpeechRecognizer.createOnDeviceSpeechRecognizer(this):usingWisprService?SpeechRecognizer.createSpeechRecognizer(this,wispr):SpeechRecognizer.createSpeechRecognizer(this);
            recognizer.setRecognitionListener(new RecognitionListener(){
                boolean heardSpeech=false,ended=false;
                String stablePartial="";int repeatPartial=0;
                boolean recoverVideoSearch(){
                    VoiceRouter.Command recovered=SpeechRecovery.videoSearch(stablePartial,repeatPartial,ended,apps);
                    if(recovered==null)return false;
                    lastHeard=stablePartial;lastAlternatives=Collections.emptyList();
                    cancelRecognition();openYouTubeSearch(recovered.message);return true;
                }
                boolean valid(){return generation==recognitionGeneration&&recognizer!=null;}
                @Override public void onReadyForSpeech(Bundle params){
                    if(!valid())return;
                    if(heardSpeech||ended)return;
                    listening=true;orb.setText("●");orb.setContentDescription(l("వినడం ఆపు","सुनना रोकें","Stop listening"));
                    orb.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    status(l("వింటున్నా… చెప్పండి.","सुन रही हूँ… बोलिए।","Listening… speak now."));
                    cancelSilence();silenceTimer=()->{if(valid())quietHome();};
                    long remaining=INITIAL_LISTEN_MS-(SystemClock.elapsedRealtime()-listeningStarted);
                    ui.postDelayed(silenceTimer,Math.max(0,remaining));
                }
                void markSpeech(){
                    if(heardSpeech||ended)return;
                    heardSpeech=true;cancelSilence();
                    silenceTimer=()->{
                        if(!valid()||ended)return;
                        try{recognizer.stopListening();awaitFinal();}catch(RuntimeException e){fail(SpeechRecognizer.ERROR_CLIENT);}
                    };
                    ui.postDelayed(silenceTimer,SPEECH_LIMIT_MS);
                }
                void fail(int error){
                    if(!valid())return;
                    cancelRecognition();recognitionError(error,heardSpeech);
                }
                void awaitFinal(){
                    if(!valid()||ended)return;
                    ended=true;cancelSilence();
                    silenceTimer=()->{if(valid()&&!recoverVideoSearch())fail(SpeechRecognizer.ERROR_CLIENT);};
                    ui.postDelayed(silenceTimer,FINAL_RESULT_MS);
                    orb.setText("◌");
                    status(l("ఒక్క క్షణం…","एक पल…","Understanding…"));
                }
                @Override public void onBeginningOfSpeech(){if(valid())markSpeech();}
                @Override public void onRmsChanged(float rms){}
                @Override public void onBufferReceived(byte[] bytes){}
                @Override public void onEndOfSpeech(){awaitFinal();}
                @Override public void onError(int error){if(valid()){
                    if((error==SpeechRecognizer.ERROR_NO_MATCH||error==SpeechRecognizer.ERROR_SPEECH_TIMEOUT)&&recoverVideoSearch())return;
                    fail(error);
                }}
                @Override public void onResults(Bundle results){
                    if(!valid())return;
                    ArrayList<String> values=results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    float[] confidence=results.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES);
                    if(!SpeechRecovery.hasTranscript(values)){
                        if(!recoverVideoSearch())fail(SpeechRecognizer.ERROR_NO_MATCH);
                        return;
                    }
                    cancelRecognition();
                    handleResults(values,confidence);
                }
                @Override public void onPartialResults(Bundle results){
                    if(!valid())return;
                    ArrayList<String> parts=results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    String partial=SpeechRecovery.firstTranscript(parts);
                    if(!partial.isEmpty()){
                        markSpeech();
                        if(VoiceRouter.norm(partial).equals(VoiceRouter.norm(stablePartial)))repeatPartial++;else{stablePartial=partial;repeatPartial=1;}
                        heard.setText(l("వింటున్నా: ","सुन रही हूँ: ","Hearing: ")+partial);
                    }
                }
                @Override public void onLanguageDetection(Bundle results){
                    if(valid()&&Build.VERSION.SDK_INT>=34){String detected=results.getString(SpeechRecognizer.DETECTED_LANGUAGE);if(detected!=null){detectedSpeechLocale=detected;retryDetectedLocale=detected;}}
                }
                @Override public void onEvent(int type,Bundle params){}
            });
            listening=true;
            if(page.equals("listen")||page.equals("clarify"))screen(l("చెప్పండి","जी, बताइए","I'm listening"),l("ఏం చేయమంటారు?","क्या कर दूँ?","What would you like me to do?"),l("మెల్లగా చెప్పండి","आराम से बोलिए","Take your time"));
            orb.setText("●");status(l("ఒక్క క్షణం…","एक पल…","Getting ready…"));
            silenceTimer=()->{if(generation==recognitionGeneration&&listening){cancelRecognition();recognitionError(SpeechRecognizer.ERROR_CLIENT,false);}};
            ui.postDelayed(silenceTimer,RECOGNIZER_START_MS);
            recognizer.startListening(recognitionIntent());
        }catch(Exception failure){cancelRecognition();recognitionError(SpeechRecognizer.ERROR_CLIENT,false);}
    }
    private void quietHome(){
        home(false);status("");
    }
    private void recognitionError(int error,boolean heardSpeech){
        if(!foreground||settings||requestingMic||requestingCall)return;
        long elapsed=SystemClock.elapsedRealtime()-listeningStarted;
        boolean silence=error==SpeechRecognizer.ERROR_NO_MATCH||error==SpeechRecognizer.ERROR_SPEECH_TIMEOUT;
        lastRecognizerError=l("వాయిస్ లోపం ","स्पीच त्रुटि ","Speech error ")+error+" · "+lastRecognitionLocale+(usingWisprService?" · Wispr Android":" · Android");
        boolean providerFailure=error==SpeechRecognizer.ERROR_NETWORK||error==SpeechRecognizer.ERROR_NETWORK_TIMEOUT||
            error==SpeechRecognizer.ERROR_RECOGNIZER_BUSY||error==SpeechRecognizer.ERROR_CLIENT||error==SpeechRecognizer.ERROR_SERVER||
            error==SpeechRecognizer.ERROR_SERVER_DISCONNECTED||error==SpeechRecognizer.ERROR_AUDIO||error==12||error==13;
        if(usingWisprService&&providerFailure&&SpeechRecognizer.isRecognitionAvailable(this))
            wisprRetryAfter=SystemClock.elapsedRealtime()+WISPR_RETRY_AFTER_MS;
        if(!heardSpeech&&(silence||providerFailure)&&recognitionAttempts<2&&elapsed<INITIAL_LISTEN_MS){
            listening=true;status(l("మైక్ సిద్ధం అవుతోంది…","माइक तैयार हो रहा है…","Getting the mic ready…"));
            recognitionRestart=()->{recognitionRestart=null;listening=false;if(foreground&&!settings&&!speaking)startRecognition();};
            ui.postDelayed(recognitionRestart,250);return;
        }
        if(heardSpeech&&providerFailure){retry(l("మాట పూర్తిగా వినిపించలేదు. ఇంకోసారి చెప్పండి.","पूरी बात नहीं सुनी। एक बार फिर बोलिए।","I missed part of that. Please say it once more."));return;}
        if(silence){
            if(!heardSpeech){quietHome();return;}
            retry(l("ఇంకోసారి చెప్పండి.","एक बार फिर बोलिए।","Say it once more."));return;
        }
        String reason;
        if(error==SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS)reason=l("మైక్ పర్మిషన్ ఇవ్వాలి.","माइक की अनुमति चाहिए।","Microphone permission is required.");
        else if(error==SpeechRecognizer.ERROR_NETWORK||error==SpeechRecognizer.ERROR_NETWORK_TIMEOUT)reason=l("వాయిస్ సేవకు కనెక్షన్ లేదు.","स्पीच सेवा से कनेक्शन नहीं है।","Speech service network connection failed.");
        else if(error==SpeechRecognizer.ERROR_AUDIO)reason=l("మైక్ అందుబాటులో లేదు.","माइक उपलब्ध नहीं है।","Microphone audio is unavailable.");
        else if(error==12||error==13)reason=l("ఈ భాష వాయిస్ మోడల్ లేదు.","इस भाषा का स्पीच मॉडल उपलब्ध नहीं है।","Selected language model is unavailable.");
        else reason=l("వాయిస్ సెట్టింగ్స్ చూడండి.","स्पीच सेटिंग देखें।","Check Android speech settings.");
        home(false);status(reason+" ("+error+")");
    }
    private void retry(String prompt){
        cancelRecognition();listeningStarted=0;recognitionAttempts=0;
        boolean listenAgain=clarificationAttempts==0;
        VoiceRouter.Kind parameter=pendingParameter;
        home(false);clarificationAttempts=1;
        if(listenAgain)pendingParameter=parameter;
        status(prompt);
        if(listenAgain){
            page="listen";
            screen(prompt,"","");
            speak(prompt,()->{if(foreground&&!settings&&page.equals("listen"))startRecognition();},true);
        }else showCommandHelp(NaturalCommands.hint(lastHeard),true);
    }
    private void greetIfIdle(){
        if(greeted||!ttsReady||!foreground||settings||!page.equals("home")||listening||speaking||recorder!=null)return;
        greeted=true;String greeting=l("నమస్కారం! చెప్పండి, ఏం చెయ్యాలి?","नमस्ते जी! बताइए, क्या करना है?","Hello! Tell me what you need.");
        speak(greeting,null,true);
    }
    private void feedback(String words){
        home(false);status(words);speak(words,null,true);
    }
    // A spoken statement, not a question. A bounded deadline ensures that
    // actions still happen even on devices with a stalled TTS engine.
    private void announceAction(String words,Runnable action){
        home(false);page="action";screen(words,"",l("మైక్ నొక్కితే ఆగుతుంది","माइक दबाकर रोकें","Tap mic to interrupt"));
        final boolean[] ran={false};
        Runnable once=()->{
            if(ran[0]||!foreground||settings||!page.equals("action"))return;
            ran[0]=true;stopSpeech();action.run();
        };
        speak(words,once,true);
        int gen=speechGeneration;
        ui.postDelayed(()->{if(gen==speechGeneration)once.run();},3200);
    }
    private void applyVoice(){applyVoice(data.locale());}
    private void applyVoice(String locale){
        if(!ttsReady||tts==null)return;
        Locale language=Locale.forLanguageTag(locale);
        int available=tts.setLanguage(language);
        if(available>=TextToSpeech.LANG_AVAILABLE){
            Voice selected=null;
            Set<Voice> voices=tts.getVoices();
            if(voices!=null)for(Voice v:voices){
                if(!v.getLocale().getLanguage().equals(language.getLanguage()))continue;
                if(selected==null||(v.getLocale().equals(language)&&!selected.getLocale().equals(language))||
                  (v.getLocale().equals(language)==selected.getLocale().equals(language)&&!v.isNetworkConnectionRequired()&&selected.isNetworkConnectionRequired())||
                  (v.getLocale().equals(language)==selected.getLocale().equals(language)&&v.isNetworkConnectionRequired()==selected.isNetworkConnectionRequired()&&v.getQuality()>selected.getQuality()))selected=v;
            }
            if(selected!=null)tts.setVoice(selected);
        }
        tts.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
        tts.setSpeechRate(.92f);tts.setPitch(1f);
    }
    private void stopSpeech(){
        if(speaking)echoGuardUntil=SystemClock.elapsedRealtime()+1200;
        bargeIn.stop();speechGeneration++;speaking=false;ttsAfter=null;expectedUtterance="";
        if(tts!=null&&ttsReady)tts.stop();
    }
    private void speak(String words,Runnable after,boolean remember){
        cancelRecognition();stopSpeech();recentSpoken=VoiceRouter.norm(words);if(remember)lastPrompt=words;
        if(!foreground||settings){return;}
        if(!ttsReady||tts==null||tts.isLanguageAvailable(Locale.forLanguageTag(data.locale()))<TextToSpeech.LANG_AVAILABLE){
            status(l("ఈ భాష వాయిస్ లేదు. స్క్రీన్‌లో సూచనలు చూడండి.","इस भाषा की बोलने वाली आवाज़ उपलब्ध नहीं है।","Regional speaking voice unavailable. Read the displayed prompt."));
            if(after!=null)ui.postDelayed(after,400);return;
        }
        applyVoice();speaking=true;ttsAfter=after;
        int gen=++speechGeneration;
        String[] parts=words.split("(?<=[.?!।])\\s+");
        for(int i=0;i<parts.length;i++){
            String id="sannidhi-"+gen+"-"+i;
            if(i==parts.length-1)expectedUtterance=id;
            Bundle audio=new Bundle();audio.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME,1f);
            int result=tts.speak(parts[i],i==0?TextToSpeech.QUEUE_FLUSH:TextToSpeech.QUEUE_ADD,audio,id);
            if(result==TextToSpeech.ERROR){completeSpeech(expectedUtterance,true);break;}
        }
        if(speaking&&!page.equals("action")&&checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED&&data.flag("interrupt_voice",true)){
            boolean canInterrupt=bargeIn.start(()->ui.post(()->{if(gen==speechGeneration&&speaking&&foreground&&!settings)interruptSpeech();}));
            orb.setContentDescription(l("మధ్యలో ఆపు","बीच में रोकें","Interrupt assistant"));
            cue.setText(canInterrupt?l("మాట్లాడితే ఆగుతాను","बोलेंगे तो रुक जाऊँगी","Speak to interrupt"):l("మైక్ నొక్కితే ఆగుతాను","माइक दबाएँ, मैं रुक जाऊँगी","Tap mic to interrupt"));

        }
        // Recovery only for a stalled TTS service, not a text-length cutoff.
        ui.postDelayed(()->{if(gen==speechGeneration&&speaking)completeSpeech(expectedUtterance,true);},90000);
    }
    private void completeSpeech(String id,boolean failed){
        if(!speaking||(!id.equals(expectedUtterance)&&!(failed&&id.startsWith("sannidhi-"+speechGeneration+"-"))))return;
        bargeIn.stop();echoGuardUntil=SystemClock.elapsedRealtime()+1200;Runnable after=ttsAfter;speaking=false;ttsAfter=null;expectedUtterance="";
        if(failed){stopSpeech();status(l("వాయిస్ ప్లే కాలేదు. స్క్రీన్ చూడండి.","आवाज़ नहीं चली। स्क्रीन देखिए।","Speech playback failed. Read the full prompt."));}
        int gen=speechGeneration;
        if(after!=null)ui.postDelayed(()->{if(gen==speechGeneration&&foreground&&!settings)after.run();},180);
    }

    private void interruptSpeech(){
        stopSpeech();cancelRecognition();
        if(!foreground||settings)return;
        page="listen";listeningStarted=0;recognitionAttempts=0;lastStatus="";lastHeard="";
        screen(l("చెప్పండి","बोलिए जी","Go ahead"),l("వింటున్నా","सुन रही हूँ","I'm listening"),"");
        final int gen=recognitionGeneration;
        ui.postDelayed(()->{if(gen==recognitionGeneration&&foreground&&!settings&&!speaking&&!listening&&page.equals("listen")){
            startRecognition();
        }},180);
    }
    private void handleResults(List<String> values,float[] confidence){
        if(!foreground||settings||recorder!=null)return;
        ArrayList<String> nonempty=new ArrayList<>();List<Float> alignedValues=new ArrayList<>();
        for(int i=0;i<values.size()&&nonempty.size()<8;i++){
            String value=values.get(i);if(value==null||value.trim().isEmpty())continue;
            nonempty.add(value);alignedValues.add(confidence!=null&&i<confidence.length?confidence[i]:-1f);
        }
        if(nonempty.isEmpty()){quietHome();return;}
        final float[] aligned=new float[alignedValues.size()];for(int i=0;i<aligned.length;i++)aligned[i]=alignedValues.get(i);
        listeningStarted=0;recognitionAttempts=0;
        lastHeard=nonempty.get(0);lastAlternatives=new ArrayList<>(nonempty);lastRecognizerError="";
        String primary=VoiceRouter.norm(lastHeard);
        if(SystemClock.elapsedRealtime()<echoGuardUntil&&!primary.isEmpty()&&(" "+recentSpoken+" ").contains(" "+primary+" ")){quietHome();return;}
        status("");heard.setText(l("విన్న మాట: ","सुना: ","Heard: ")+lastHeard);
        if(VoiceRouter.isReplay(lastHeard)&&!lastPrompt.isEmpty()){speak(lastPrompt,null,false);return;}
        boolean isMessage=NaturalCommands.messageRequest(NaturalCommands.canonical(primary));
        boolean numberPhrase=PhoneNumberCommands.requested(lastHeard);
        if(hasContactsPermission()&&!contactsLoaded&&(VoiceRouter.isCallRequest(lastHeard)||isMessage||clarifyingNumber||(numberPhrase&&!PhoneNumberCommands.ownOnly(lastHeard)))){
            page="contact_loading";status(l("ఒక్క క్షణం…","एक पल…","Checking contacts…"));
            refreshContacts(()->{if(foreground&&!settings&&page.equals("contact_loading"))handleResults(nonempty,aligned);});return;
        }
        if(pendingParameter!=null){
            VoiceRouter.Kind kind=pendingParameter;pendingParameter=null;
            VoiceRouter.Command reply=ClockCommands.parameter(kind,nonempty,aligned,apps,contactItems());
            if(reply.kind==VoiceRouter.Kind.STOP){quietHome();return;}
            if(reply.kind==kind){execute(reply);return;}
            feedback(l("సమయం స్పష్టంగా వినిపించలేదు. క్లాక్‌లో ఏ మార్పూ చేయలేదు.","समय साफ़ नहीं सुना। क्लॉक में कोई बदलाव नहीं किया।","I couldn't make out the time. Clock was left as it was."));return;
        }
        List<VoiceRouter.Item> contacts=contactItems();
        boolean numberFollowup=clarifyingNumber;
        VoiceRouter.Kind primaryKind=VoiceRouter.parse(lastHeard,apps,contacts).kind;
        boolean readNumber=numberPhrase||primaryKind==VoiceRouter.Kind.CONTACT_NUMBER||primaryKind==VoiceRouter.Kind.OWN_NUMBER;
        VoiceRouter.Command command=numberFollowup&&!readNumber?VoiceRouter.contactByName(nonempty,aligned,contacts,VoiceRouter.Kind.CONTACT_NUMBER):
            clarifyingCall&&!readNumber?VoiceRouter.contactByName(nonempty,aligned,contacts):VoiceRouter.finalCommand(nonempty,aligned,apps,contacts);
        if(clarifyingCall)clarifyingCall=false;
        // Number queries and their clarification replies never fall through
        // to the dialer, contacts screen, or AI when unresolved.
        if(numberFollowup||readNumber||command.kind==VoiceRouter.Kind.CONTACT_NUMBER||command.kind==VoiceRouter.Kind.OWN_NUMBER){
            if(command.kind==VoiceRouter.Kind.STOP){quietHome();return;}
            if(command.kind==VoiceRouter.Kind.OWN_NUMBER){clarifyingNumber=false;readOwnNumber();return;}
            if(command.kind==VoiceRouter.Kind.CONTACT_NUMBER&&!command.target.isEmpty()&&!contactNumber(command.target).isEmpty()){
                clarifyingNumber=false;readContactNumber(command.target);return;
            }
            if(!hasContactsPermission()){requestContactPermission(nonempty,aligned);return;}
            clarifyingNumber=false;
            if(command.kind==VoiceRouter.Kind.CONTACT_NUMBER&&!command.target.isEmpty()){
                feedback(l("ఆ నంబర్ సేవ్ చేసి లేదు.","उसका नंबर सेव नहीं है।","That contact has no saved number."));return;
            }
            if(numberFollowup){
                feedback(l("ఆ పేరు స్పష్టంగా దొరకలేదు. పేరు, నంబర్ సేవ్ చేశారో చూడండి.","वह नाम साफ़ नहीं मिला। देखिए कि नाम और नंबर सेव हैं।","I couldn't find a unique saved number for that name."));return;
            }
            askNumberContact();return;
        }
        // Opposing credible hypotheses (call versus number lookup) must not
        // become a dial request through the old contact clarification path.
        if(command.kind==VoiceRouter.Kind.AMBIGUOUS&&nonempty.stream().anyMatch(w->PhoneNumberCommands.requested(w))){
            feedback(l("నంబర్ చెప్పాలా, కాల్ చేయాలా అనేది స్పష్టంగా వినిపించలేదు. ఒక్కసారి చెప్పండి.","नंबर बताना है या कॉल करना है, साफ़ नहीं सुना। एक बार बताइए।","I couldn't tell whether you want the number or a call. Please say it once more."));return;
        }
        if(command.kind==VoiceRouter.Kind.UNKNOWN&&VoiceRouter.isOpenRequest(lastHeard)){
            VoiceRouter.Command known=VoiceRouter.finalCommand(nonempty,aligned,AppAliases.knownItems(),contacts);
            if(known.kind==VoiceRouter.Kind.OPEN)command=known;
        }
        if(command.kind==VoiceRouter.Kind.UNKNOWN&&VoiceRouter.isOpenRequest(lastHeard)){
            VoiceRouter.Command nearest=NaturalCommands.recoverApp(nonempty,aligned,apps,contacts);
            if(nearest.kind==VoiceRouter.Kind.OPEN||nearest.kind==VoiceRouter.Kind.AMBIGUOUS)command=nearest;
        }
        if((command.kind==VoiceRouter.Kind.UNKNOWN||command.kind==VoiceRouter.Kind.AMBIGUOUS||((command.kind==VoiceRouter.Kind.CALL||command.kind==VoiceRouter.Kind.SMS_DRAFT||command.kind==VoiceRouter.Kind.WHATSAPP_DRAFT)&&contactNumber(command.target).isEmpty()))&&(VoiceRouter.isCallRequest(lastHeard)||isMessage)&&!hasContactsPermission()){
            requestContactPermission(nonempty,aligned);return;
        }
        if((command.kind==VoiceRouter.Kind.UNKNOWN||command.kind==VoiceRouter.Kind.AMBIGUOUS)&&VoiceRouter.isCallRequest(lastHeard)&&!contactRetry){
            contactRetry=true;clarifyingCall=true;clarificationAttempts=1;page="clarify";
            String prompt=l("ఎవరికి కాల్ చెయ్యాలి? పేరు చెప్పండి.","किसको कॉल करना है? नाम बताइए।","Who should I call? Say the name.");
            screen(prompt,"","");speak(prompt,()->{if(foreground&&!settings){page="clarify";startRecognition();}},true);return;
        }
        if(command.kind==VoiceRouter.Kind.UNKNOWN||command.kind==VoiceRouter.Kind.AMBIGUOUS){
            if(command.kind==VoiceRouter.Kind.AMBIGUOUS){handleUnknown(true);return;}
            if(IntentInterpreter.eligible(lastHeard,aligned[0])&&nonempty.stream().noneMatch(w->VoiceRouter.parse(w,apps,contacts).kind==VoiceRouter.Kind.STOP)){interpretNaturalRequest(lastHeard);return;}
            handleUnknown(false);return;
        }
        lastUnknownPhrase="";lastUnknownAt=0;
        // Show the completed hypothesis actually selected by the router,
        // instead of always displaying the speech engine's first candidate.
        for(String candidate:nonempty){if(VoiceRouter.parse(candidate,apps,contacts).key().equals(command.key())){lastHeard=candidate;break;}}
        if(command.kind!=VoiceRouter.Kind.UNKNOWN&&command.kind!=VoiceRouter.Kind.AMBIGUOUS&&command.kind!=VoiceRouter.Kind.STOP){
            String lang=detectedSpeechLocale.isEmpty()?lastRecognitionLocale:detectedSpeechLocale;
            String code=Locale.forLanguageTag(lang).getLanguage();
            if(Arrays.asList("en","hi","te").contains(code)){lastSuccessfulSpeechLocale=code+"-IN";data.set("last_successful_speech_locale",lastSuccessfulSpeechLocale);}
        }
        switch(command.kind){
            case START: page="listen";speak(l("చెప్పండి.","जी, बोलिए।","Go ahead."),this::startRecognition,true);break;
            case STOP:quietHome();break;
            case REPLAY: if(!lastPrompt.isEmpty())speak(lastPrompt,null,false);else home(false);break;
            case STOP_RECORD:feedback(l("ఇప్పుడు రికార్డింగ్ లేదు.","अभी रिकॉर्डिंग नहीं हो रही है।","There is no active recording."));break;
            case PLAY_RECORDINGS:announceAction(l("రికార్డింగ్స్ చూపిస్తున్నా.","रिकॉर्डिंग दिखा रही हूँ।","Opening your recordings."),this::showRecordings);break;
            case OPEN:case CALL:case RECORD:case MEDICINE:case FAMILY_ALERT:
            case CHECK_NOTIFICATIONS:case SCAN_MESSAGES:case SET_ALARM:case ALARM_TIME_NEEDED:case SET_TIMER:case TIMER_DURATION_NEEDED:
            case DISMISS_ALARM:case DISMISS_ALARM_TIME_NEEDED:case SNOOZE_ALARM:case DISMISS_EXPIRED_TIMERS:case MANAGE_ALARMS:case MANAGE_TIMERS:
            case SHOW_ALARMS:case SHOW_TIMERS:case TELL_TIME:case TELL_DATE:case BATTERY:
            case FLASHLIGHT:case VOLUME:case WIFI_SETTINGS:case BLUETOOTH_SETTINGS:case INTERNET_SETTINGS:
            case CAMERA:case SHOW_MESSAGES:case SHOW_CALLS:case SHOW_SETTINGS:case SHOW_HISTORY:case SMS_DRAFT:case WHATSAPP_DRAFT:
            case MEDIA_VIDEO:case MEDIA_MUSIC:case MEDIA_CONTROL:case PHOTO_CAPTURE:case SHOW_PHOTOS:case ADD_ROUTINE:case SHOW_ROUTINES:case OPEN_ROUTINE:
            case SHOW_HELP:case SHOW_APPS:case SHOW_CONTACTS:case SHOW_WARNINGS:case DISPLAY_SETTINGS:case SET_THEME:case WEB_SEARCH:case MAP_SEARCH:case NEWS:case ANSWER:execute(command);break;
            default:home(false);break;
        }
    }
    private String exampleFor(NaturalCommands.Hint hint){
        switch(hint){
            case MEDIA:return l("పనీర్ రెసిపీ చూపించు. పాటలు పెట్టు.","पनीर रेसिपी दिखाओ। गाने चलाओ।","Play paneer recipe. Play songs.");
            case MESSAGE:return l("చిన్నాకి మెసేజ్ పంపు అని చెప్పండి.","चिन्ना को मैसेज भेजो बोलिए।","Send a message to Chinna.");
            case ALARM:return l("తొమ్మిదిన్నరకు అలారం పెట్టు. తొమ్మిదిన్నర అలారం తీసేయి.","साढ़े नौ बजे का अलार्म लगाओ। साढ़े नौ का अलार्म हटा दो।","Set an alarm at 9:30. Remove the 9:30 alarm.");
            case SEARCH:return l("వాతావరణం చూడు. దగ్గర్లో మెడికల్ షాప్ చూపించు.","मौसम बताओ। पास की दवाई की दुकान दिखाओ।","Show today's weather. Find a pharmacy near me.");
            case APP:return l("వాట్సాప్ తెరువు. యాప్స్ చూపించు.","व्हाट्सऐप खोलो। सभी ऐप दिखाओ।","Open WhatsApp. Show my apps.");
            case PHONE:return l("చిన్నాకి కాల్ చెయ్. లైట్ ఆన్ చెయ్.","चिन्ना को कॉल करो। टॉर्च चालू करो।","Call Chinna. Turn on flashlight.");
            default:return l("వాట్సాప్ తెరువు. పాటలు పెట్టు. అలారం పెట్టు.","व्हाट्सऐप खोलो। गाने चलाओ। अलार्म लगाओ।","Open WhatsApp. Play songs. Set an alarm.");
        }
    }
    private void handleUnknown(boolean ambiguous){
        NaturalCommands.Hint hint=NaturalCommands.hint(lastHeard);
        String normalized=NaturalCommands.canonical(VoiceRouter.norm(lastHeard));
        long now=SystemClock.elapsedRealtime();
        boolean repeated=clarificationAttempts>0||(!lastUnknownPhrase.isEmpty()&&now-lastUnknownAt<90000&&(lastUnknownPhrase.equals(normalized)||lastUnknownHint==hint));
        lastUnknownPhrase=normalized;lastUnknownHint=hint;lastUnknownAt=now;
        if(repeated){showCommandHelp(hint,true);return;}
        String prompt=ambiguous?l("ఏ ఒక్క పని చేయాలో చెప్పండి.","एक काम बताइए।","Tell me just one action."):
            l("మాట విన్నా. ఏ పని చేయాలో స్పష్టంగా చెప్పండి.","बात सुनी। कौन सा काम करना है, साफ़ बताइए।","I heard you. Tell me which action you want.");
        home(false);clarificationAttempts=1;page="clarify";
        screen(prompt,exampleFor(hint),l("మైక్ సిద్ధంగా ఉంటుంది","माइक तैयार रहेगा","The microphone will listen again"));
        // One guided retry, never a loop of generic refusals.
        speak(prompt,()->{if(foreground&&!settings&&page.equals("clarify"))startRecognition();},true);
    }
    private void showCommandHelp(NaturalCommands.Hint hint,boolean afterFailure){
        home(false);page="help";
        String title=afterFailure?l("ఏ పని చేయలేదు.","कोई काम नहीं किया।","No action was taken."):l("నేను ఏం చేస్తా?","मैं क्या कर सकती हूँ?","Try these voice commands");
        String example=exampleFor(hint);
        String cue=l("మైక్ నొక్కి చెప్పండి","माइक दबाकर बोलिए","Tap the mic and speak");
        screen(title,example,cue);
        speak(title+" "+example,null,true);
    }
    private void showInstalledApps(){
        cancelRecognition();stopSpeech();refreshApps();settings=true;
        LinearLayout list=settingsLayout(l("మీ ఫోన్లో యాప్స్","आपके फ़ोन के ऐप","Installed apps"));
        add(list,text(l("యాప్ పేరు నొక్కండి లేదా హోమ్‌లో చెప్పండి.","ऐप का नाम दबाएँ या होम पर बोलें।","Tap an app, or say its name on home."),17,GREEN,false),-2);
        List<VoiceRouter.Item> sorted=new ArrayList<>(apps);sorted.sort(Comparator.comparing(a->a.label.toLowerCase(Locale.ROOT)));
        for(VoiceRouter.Item app:sorted){Button item=button(appLabel(app),GREEN);item.setOnClickListener(v->{buildLauncher();home(false);openInstalled(app.id);});add(list,item,54);}
        Button back=button(l("ఇంటికి","होम","Home"),GOLD);back.setOnClickListener(v->{buildLauncher();home(false);});add(list,back,54);
    }
    private void changeTheme(String requested){
        String theme=ThemePalette.of(requested).id;
        if(theme.equals(data.theme())){feedback(l("ఇప్పటికే ఈ థీమ్ ఉంది.","यही थीम लगी है।","That theme is already selected."));return;}
        announceAction(l("థీమ్ మారుస్తున్నా.","थीम बदल रही हूँ।","Changing the theme."),()->{
            if(data.p.edit().putString("theme",theme).commit())recreate();
            else feedback(l("థీమ్ సేవ్ కాలేదు.","थीम सेव नहीं हुई।","Could not save the theme."));
        });
    }
    private void openPublicSearch(String query){
        if(query==null||query.trim().isEmpty()){showCommandHelp(NaturalCommands.Hint.SEARCH,false);return;}
        Intent intent=new Intent(Intent.ACTION_VIEW,Uri.parse("https://www.google.com/search?q="+Uri.encode(query)));
        openPhoneAction(intent,l("ఇంటర్నెట్‌లో చూస్తున్నా.","इंटरनेट पर देख रही हूँ।","Opening web search."),"web search");
    }
    private void openMapSearch(String kind,String query){
        if(query==null||query.trim().isEmpty()){showCommandHelp(NaturalCommands.Hint.SEARCH,false);return;}
        boolean directions="directions".equals(kind);
        String url=directions?"https://www.google.com/maps/dir/?api=1&destination="+Uri.encode(query):"https://www.google.com/maps/search/?api=1&query="+Uri.encode(query);
        openPhoneAction(new Intent(Intent.ACTION_VIEW,Uri.parse(url)),l("మ్యాప్స్‌లో చూస్తున్నా.","मैप्स में देख रही हूँ।","Opening Maps."),"map search");
    }
    private void execute(VoiceRouter.Command c){
        switch(c.kind){
            case ANSWER:answerQuestion(c.message);break;
            case NEWS:requestNews(c.message,c.target.equals("official"));break;
            case SHOW_HELP:showCommandHelp(NaturalCommands.Hint.GENERAL,false);break;
            case SHOW_APPS:showInstalledApps();break;
            case SHOW_CONTACTS:openPhoneAction(new Intent(Intent.ACTION_VIEW,android.provider.ContactsContract.Contacts.CONTENT_URI),l("కాంటాక్ట్స్ చూపిస్తున్నా.","कॉन्टैक्ट दिखा रही हूँ।","Opening contacts."),"contacts");break;
            case SHOW_WARNINGS:announceAction(l("హెచ్చరికలు చూపిస్తున్నా.","चेतावनी दिखा रही हूँ।","Showing messages and warnings."),()->showHistory(true));break;
            case DISPLAY_SETTINGS:openPhoneAction(new Intent(Settings.ACTION_DISPLAY_SETTINGS),l("స్క్రీన్ సెట్టింగ్స్ తెరుస్తున్నా.","स्क्रीन सेटिंग खोल रही हूँ।","Opening display settings."),"display settings");break;
            case SET_THEME:changeTheme(c.target);break;
            case WEB_SEARCH:openPublicSearch(c.message);break;
            case MAP_SEARCH:openMapSearch(c.target,c.message);break;
            case OPEN: openInstalled(c.target);break;
            case CONTACT_NUMBER:readContactNumber(c.target);break;
            case OWN_NUMBER:readOwnNumber();break;
            case CALL: callContact(c.target);break;
            case RECORD: startRecording();break;
            case MEDICINE: saveDose(c);break;
            case FAMILY_ALERT:announceAction(l("ఇంట్లో వాళ్లకి మెసేజ్ సిద్ధం చేస్తున్నా.","घर वालों के लिए मैसेज बना रही हूँ।","Preparing a family message."),()->{home(false);composeFamily(data.familyTarget(),l("సన్నిధి: ఈ మెసేజ్ ఒకసారి చూసి చెప్పండి.","सन्निधि: ज़रा इस मैसेज को देख लीजिए।","Sannidhi: Please check a suspicious message."));});break;
            case SMS_DRAFT:case WHATSAPP_DRAFT:prepareMessage(c);break;
            case CHECK_NOTIFICATIONS:checkNotifications(true);break;
            case SCAN_MESSAGES: scanMessages(true);break;
            case SET_ALARM: setAlarm(c.target);break;
            case DISMISS_ALARM: dismissAlarm(c.target);break;
            case DISMISS_ALARM_TIME_NEEDED:askParameter(VoiceRouter.Kind.DISMISS_ALARM,l("ఏ సమయానికి ఉన్న అలారం తీసేయాలి?","किस समय का अलार्म हटाऊँ?","Which alarm should I remove? Say the time."));break;
            case SNOOZE_ALARM:
                Intent snooze=new Intent(AlarmClock.ACTION_SNOOZE_ALARM);
                if(!c.target.isEmpty())snooze.putExtra(AlarmClock.EXTRA_ALARM_SNOOZE_DURATION,Integer.parseInt(c.target));
                requestClockChange(snooze,false,"alarm snooze request","");break;
            case DISMISS_EXPIRED_TIMERS:requestClockChange(new Intent(AlarmClock.ACTION_DISMISS_TIMER),true,"timer dismissal request","");break;
            case SET_TIMER: setTimer(c.target);break;
            case ALARM_TIME_NEEDED: askParameter(VoiceRouter.Kind.SET_ALARM,l("ఎన్ని గంటలకు అలారం పెట్టాలి? సమయం చెప్పండి.","कितने बजे अलार्म लगाऊँ? समय बताइए।","What time should I set the alarm?"));break;
            case TIMER_DURATION_NEEDED: askParameter(VoiceRouter.Kind.SET_TIMER,l("ఎన్ని నిమిషాలకు టైమర్ పెట్టాలి?","कितने मिनट का टाइमर लगाऊँ?","How many minutes for the timer?"));break;
            case SHOW_ALARMS: openPhoneAction(new Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS),l("అలారాలు చూపిస్తున్నా.","अलार्म दिखा रही हूँ।","Opening alarms."),"alarms");break;
            case SHOW_TIMERS: openPhoneAction(new Intent(android.provider.AlarmClock.ACTION_SHOW_TIMERS),l("టైమర్లు చూపిస్తున్నా.","टाइमर दिखा रही हूँ।","Opening timers."),"timers");break;
            case MANAGE_ALARMS:showClockControls(false);break;
            case MANAGE_TIMERS:showClockControls(true);break;
            case TELL_TIME:{
                String now=new SimpleDateFormat("h:mm a",Locale.forLanguageTag(data.locale())).format(new Date());
                feedback(l("ఇప్పుడు "+now+".","अभी "+now+" बजे हैं।","It is "+now+"."));break;
            }
            case TELL_DATE:{
                String date=new SimpleDateFormat("EEEE, d MMMM yyyy",Locale.forLanguageTag(data.locale())).format(new Date());
                feedback(l("ఈ రోజు "+date+".","आज "+date+" है।","Today is "+date+"."));break;
            }
            case BATTERY:{
                BatteryManager bm=getSystemService(BatteryManager.class);int level=bm==null?-1:bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY);
                if(level<0||level>100)feedback(l("బ్యాటరీ వివరాలు కనిపించట్లేదు.","बैटरी की जानकारी नहीं मिली।","Battery information is unavailable."));
                else feedback(l("బ్యాటరీ "+level+" శాతం ఉంది.","बैटरी "+level+" प्रतिशत है।","Battery is at "+level+" percent."));break;
            }
            case FLASHLIGHT: setTorch(c.target);break;
            case VOLUME: changeVolume(c.target);break;
            case WIFI_SETTINGS:openPhoneAction(new Intent(Settings.ACTION_WIFI_SETTINGS),l("వైఫై సెట్టింగ్స్ తెరుస్తున్నా.","वाईफ़ाई सेटिंग खोल रही हूँ।","Opening Wi-Fi settings."),"Wi-Fi");break;
            case BLUETOOTH_SETTINGS:openPhoneAction(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS),l("బ్లూటూత్ సెట్టింగ్స్ తెరుస్తున్నా.","ब्लूटूथ सेटिंग खोल रही हूँ।","Opening Bluetooth settings."),"Bluetooth");break;
            case INTERNET_SETTINGS:openPhoneAction(new Intent(Settings.ACTION_WIRELESS_SETTINGS),l("ఇంటర్నెట్ సెట్టింగ్స్ తెరుస్తున్నా.","इंटरनेट सेटिंग खोल रही हूँ।","Opening internet settings."),"internet");break;
            case ADD_ROUTINE:addRoutineFromVoice(c);break;
            case SHOW_ROUTINES:showRoutines();break;
            case OPEN_ROUTINE:openDailyClass();break;
            case MEDIA_VIDEO:playVideo(c.message);break;
            case MEDIA_MUSIC:playMusic(c.target,c.message);break;
            case MEDIA_CONTROL:controlMedia(c.target);break;
            case PHOTO_CAPTURE:takePhoto(c.target);break;
            case SHOW_PHOTOS:showPhotos();break;
            case CAMERA:openPhoneAction(new Intent(android.provider.MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),l("కెమెరా ఓపెన్ చేస్తున్నా.","कैमरा खोल रही हूँ।","Opening camera."),"camera");break;
            case SHOW_MESSAGES:openMessages();break;
            case SHOW_CALLS:openPhoneAction(new Intent(Intent.ACTION_VIEW,android.provider.CallLog.Calls.CONTENT_URI),l("కాల్ హిస్టరీ చూపిస్తున్నా.","कॉल हिस्ट्री खोल रही हूँ।","Opening call history."),"call history");break;
            case SHOW_SETTINGS:announceAction(l("సెట్టింగ్స్ తెరుస్తున్నా.","सेटिंग खोल रही हूँ।","Opening settings."),this::showSettings);break;
            case SHOW_HISTORY:announceAction(l("మీ పనుల వివరాలు చూపిస్తున్నా.","आपकी गतिविधियाँ दिखा रही हूँ।","Showing activity history."),()->showHistory(false));break;
            default:home(false);break;
        }
    }
    private void interpretNaturalRequest(String phrase){
        requestAssistant(phrase,true);
    }
    private void answerQuestion(String question){
        if(question==null||question.trim().isEmpty()){showCommandHelp(NaturalCommands.Hint.GENERAL,false);return;}
        String local=ConversationRules.localAnswer(question,data.language());
        if(!local.isEmpty()){showConversationAnswer(question,local,"local");return;}
        requestAssistant(question,false);
    }
    private void requestAssistant(String question,boolean interpret){
        final String q=question.trim().length()>900?question.trim().substring(0,900):question.trim();
        final String lang=data.language();
        final boolean cloud=!interpret&&onlineServices()&&ConversationRules.cloudQuestion(q);
        if(!cloud&&!DefaultAssistant.ready(this)){assistantUnavailable(q,interpret);return;}
        home(false);page="answer_wait";final int generation=++serviceGeneration;
        screen(l("ఒక్క క్షణం…","एक पल…","One moment…"),interpret?l("మీ మాట అర్థం చేసుకుంటున్నా.","आपकी बात समझ रही हूँ।","Understanding your request."):l("మీ ప్రశ్నకు సమాధానం చూస్తున్నా.","आपके सवाल का जवाब ढूँढ रही हूँ।","Finding an answer."),l("మైక్ నొక్కితే ఆగుతుంది","माइक दबाकर रोकें","Tap mic to cancel"));
        final String prompt=interpret?IntentInterpreter.prompt(q,lang):ConversationRules.prompt(q,lang,String.join("\n",conversationHistory));
        final List<VoiceRouter.Item> availableApps=new ArrayList<>(apps);
        serviceWorker.execute(()->{
            String hosted=cloud?NativeServices.answer(getApplicationContext(),q,lang):"";
            String answer=hosted.isEmpty()?DefaultAssistant.generate(getApplicationContext(),prompt):hosted;
            VoiceRouter.Command route=interpret?IntentInterpreter.decode(answer,q,availableApps):null;
            ui.post(()->{
                if(!foreground||settings||generation!=serviceGeneration||!page.equals("answer_wait"))return;
                if(interpret){
                    if(route.kind==VoiceRouter.Kind.ANSWER){showConversationAnswer(q,route.message,DefaultAssistant.name(this));return;}
                    if(route.kind!=VoiceRouter.Kind.UNKNOWN){lastUnknownPhrase="";lastUnknownAt=0;execute(route);return;}
                    handleUnknown(false);return;
                }
                if(!answer.isEmpty())showConversationAnswer(q,answer,hosted.isEmpty()?DefaultAssistant.name(this):"Gemini Flash-Lite");
                else if(!DefaultAssistant.ready(this)){home(false);assistantUnavailable(q,false);}
                else feedback(l("ఇప్పుడు AI సమాధానం రాలేదు. కొంచెం తర్వాత అడగండి.","अभी AI का जवाब नहीं मिला। थोड़ा बाद में पूछिए।","AI could not answer just now. Please try later."));
            });
        });
        ui.postDelayed(()->{if(foreground&&!settings&&generation==serviceGeneration&&page.equals("answer_wait")){
            home(false);feedback(l("సమాధానం రావడానికి ఎక్కువ సమయం పడుతోంది. కొంచెం తర్వాత అడగండి.","जवाब आने में समय लग रहा है। बाद में पूछिए।","The answer is taking too long. Please try again later."));
        }},35000);
    }
    private boolean onlineServices(){return !data.flag("offline",false)&&NativeServices.configured(this);}
    private void assistantUnavailable(String question,boolean interpret){
        if(interpret){handleUnknown(false);return;}
        if(DefaultAssistant.installing()){
            feedback(l("ఫోన్‌లో AI సిద్ధం అవుతోంది. సిద్ధమైనప్పుడు మళ్లీ అడగండి.","फ़ोन पर AI तैयार हो रही है। तैयार होने पर फिर पूछें।","On-device AI is getting ready. Ask again when it finishes."));return;
        }
        offerDefaultAssistant(null,()->answerQuestion(question));
    }
    private String assistantState(){
        if(DefaultAssistant.installing())return l("AI సిద్ధం అవుతోంది. ","AI तैयार हो रही है। ","Preparing AI. ")+Math.max(0,DefaultAssistant.progress())+"%";
        if(DefaultAssistant.ready(this))return l("AI సిద్ధం · కీ అవసరం లేదు","AI तैयार · की की ज़रूरत नहीं","AI ready · no key needed")+" · "+DefaultAssistant.name(this);
        if(DefaultAssistant.failed())return l("AI సిద్ధం కాలేదు. మళ్లీ ప్రయత్నించండి.","AI तैयार नहीं हुई। फिर कोशिश करें।","AI setup did not complete. Try again.");
        return l("ఒక్కసారి సిద్ధం చేయండి · ఉచితం","एक बार तैयार करें · मुफ़्त","One-time setup · free");
    }
    private void offerDefaultAssistant(TextView state,Runnable whenReady){
        if(DefaultAssistant.ready(this)){
            if(state!=null)state.setText(assistantState());
            else if(whenReady!=null)whenReady.run();
            return;
        }
        if(DefaultAssistant.installing()){if(state!=null)state.setText(assistantState());return;}
        new AlertDialog.Builder(this)
            .setTitle(l("ఉచిత AI సిద్ధం చేద్దామా?","मुफ़्त AI तैयार करें?","Prepare free AI"))
            .setMessage(l("AI ఫోన్‌లోనే పనిచేస్తుంది. కీ అవసరం లేదు. అవసరమైతే ఒక్కసారి 547 MB వరకు డౌన్‌లోడ్ అవుతుంది. వైఫై వాడండి.","AI फ़ोन में ही चलेगी। की नहीं चाहिए। ज़रूरत होने पर लगभग 547 MB एक बार डाउनलोड होगा। वाई-फ़ाई इस्तेमाल करें।","AI runs on the phone without an API key. If the system AI is unavailable, a one-time ~547 MB model download is needed. Use Wi-Fi, allow storage and SDK usage metrics."))
            .setPositiveButton(l("సిద్ధం చేయండి","तैयार करें","Prepare"),(d,w)->{
                if(state==null)feedback(l("AI సిద్ధం అవుతోంది. ఫోన్ పనులు చేయొచ్చు.","AI तैयार हो रही है। फ़ोन के काम कर सकते हैं।","Preparing AI. Phone commands still work."));
                int generation=serviceGeneration;
                DefaultAssistant.prepare(getApplicationContext(),result->ui.post(()->{
                    if(isFinishing()||isDestroyed())return;
                    if(state!=null)state.setText(assistantState());
                    if(foreground&&!settings&&page.equals("home")&&!listening){
                        if(result==100&&generation==serviceGeneration&&whenReady!=null){whenReady.run();return;}
                        if(!speaking)feedback(result==100?l("AI సిద్ధం. మీ ప్రశ్న అడగండి.","AI तैयार है। सवाल पूछिए।","AI is ready. Ask your question."):l("AI సిద్ధం కాలేదు. వైఫై, ఫోన్ స్టోరేజ్ చూసి మళ్లీ ప్రయత్నించండి.","AI तैयार नहीं हुई। वाई-फ़ाई और जगह देखकर फिर कोशिश करें।","AI setup failed. Check Wi-Fi and phone storage, then retry."));
                    }
                }));
                if(state!=null)state.setText(assistantState());
            })
            .setNegativeButton(l("తర్వాత","बाद में","Later"),(d,w)->{if(!settings)home(false);}).setOnCancelListener(d->{if(!settings)home(false);}).show();
    }
    private void showConversationAnswer(String question,String answer,String engine){
        String cleaned=ConversationRules.clean(answer);if(cleaned.isEmpty())return;
        // Volatile history only; never store conversations in the activity log.
        conversationHistory.addLast("Question: "+question+"\nAnswer: "+cleaned);
        while(conversationHistory.size()>2)conversationHistory.removeFirst();
        home(false);page="answer";
        screen(l("సన్నిధి సమాధానం","सन्निधि का जवाब","Sannidhi’s answer"),cleaned,l("మైక్ నొక్కి మళ్లీ అడగండి","फिर पूछने के लिए माइक दबाएँ","Tap mic to ask another question"));
        status(engine.equals("local")?l("ఫోన్‌లోని సాధారణ సమాధానం","फ़ोन में मौजूद सामान्य जवाब","On-device basic answer"):engine);speak(cleaned,null,true);
    }
    private void requestNews(String query,boolean official){
        home(false);page="news_wait";int generation=serviceGeneration;
        screen(l("వార్తలు చూస్తున్నా…","ख़बरें देख रही हूँ…","Checking the news…"),"",
            l("మైక్ నొక్కి ఇంకోటి అడగండి","माइक दबाकर कुछ और पूछिए","Tap the mic to ask something else"));
        String language=data.language();
        serviceWorker.execute(()->{
            List<NewsFeed.Headline> headlines;
            try{headlines=NewsFeed.fetch(query,language);}
            catch(Exception error){headlines=Collections.emptyList();}
            List<NewsFeed.Headline> result=headlines;
            ui.post(()->{if(newsRequestActive(generation))showNews(query,official,result);});
        });
        ui.postDelayed(()->{if(newsRequestActive(generation))showNews(query,official,Collections.emptyList());},8500);
    }
    private boolean newsRequestActive(int generation){
        return foreground&&!settings&&generation==serviceGeneration&&page.equals("news_wait");
    }
    private void showNews(String query,boolean official,List<NewsFeed.Headline> headlines){
        home(false);page="news";
        String heading=official?l("ప్రభుత్వ ఉత్తర్వుల వార్తలు","सरकारी आदेश से जुड़ी ख़बरें","Government order news"):
            l("తాజా వార్తలు","ताज़ा ख़बरें",query.isEmpty()?"Latest headlines":"Recent headlines");
        String linkLabel=official?l("ప్రభుత్వ వెబ్‌సైట్లలో వెతకండి","सरकारी वेबसाइटों पर खोजें","Search government websites"):
            l("Google News తెరవండి","Google News खोलें","Open Google News");
        String sourceUrl=official?NewsFeed.governmentUrl(query):NewsFeed.searchUrl(query,data.language());
        if(headlines.isEmpty()){
            String unavailable=l("తాజా వార్తలు ఇప్పుడే దొరకలేదు.","अभी ताज़ा ख़बरें नहीं मिलीं।","I couldn't find fresh headlines right now.");
            screen(heading,unavailable,"");
            speak(unavailable+" "+linkLabel,null,true);
        }else{
            screen(heading,"","");
            android.text.SpannableStringBuilder body=new android.text.SpannableStringBuilder();
            StringBuilder spoken=new StringBuilder(heading).append(". ");
            for(NewsFeed.Headline story:headlines){
                if(body.length()>0)body.append("\n\n");
                int from=body.length();
                body.append(story.title);
                body.setSpan(new android.text.style.ClickableSpan(){
                    @Override public void onClick(View view){openNewsLink(story.url);}
                    @Override public void updateDrawState(android.text.TextPaint paint){
                        paint.setColor(palette.homeInk);paint.setUnderlineText(true);
                    }
                },from,body.length(),android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                String date=story.date(data.locale());
                body.append("\n").append(story.publisher).append(" · ").append(date);
                spoken.append(story.publisher).append(", ").append(date).append(". ").append(story.title).append(". ");
            }
            detail.setMaxLines(10);
            detail.setText(body);
            detail.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
            if(official)spoken.append(l("ఉత్తర్వు వివరాలు ప్రభుత్వ వెబ్‌సైట్‌లో చూడండి.",
                "आदेश की पुष्टि सरकारी वेबसाइट पर करें।","Check the government website to confirm the order."));
            speak(spoken.toString().trim(),null,true);
        }
        cue.setText(linkLabel);cue.setOnClickListener(v->openNewsLink(sourceUrl));
    }
    private void openNewsLink(String url){
        stopSpeech();
        try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}
        catch(ActivityNotFoundException error){toast(l("వార్తల లింక్ తెరవలేకపోయా.","ख़बर का लिंक नहीं खुला।","Could not open the news link."));}
    }
    private String videoLabel(String query){return query.isEmpty()?l("యూట్యూబ్","यूट्यूब","YouTube"):query;}
    private String favoriteVideo(String query){
        try{org.json.JSONObject saved=new org.json.JSONObject(data.get("favorite_videos","{}"));String id=saved.optString(VoiceRouter.norm(query));return id.matches("[A-Za-z0-9_-]{11}")?id:"";}catch(Exception e){return "";}
    }
    private boolean openVideoUri(String url){
        Uri uri=Uri.parse(url);
        Intent view=new Intent(Intent.ACTION_VIEW,uri);
        // Explicit YouTube first (when installed), then normal Android link
        // routing so a browser can open the exact search if YouTube is absent.
        try{startActivity(new Intent(view).setPackage(MediaCommands.YOUTUBE));return true;}catch(Exception ignored){}
        try{startActivity(view);return true;}catch(Exception ignored){return false;}
    }
    private void openYouTubeSearch(String query){
        final String name=videoLabel(query);
        final String url=query.isEmpty()?"https://www.youtube.com/":"https://www.youtube.com/results?search_query="+Uri.encode(query);
        announceAction(l("యూట్యూబ్‌లో చూస్తున్నా.","यूट्यूब पर ढूँढ रही हूँ।","Opening YouTube search."),()->{
            home(false);
            if(openVideoUri(url)){data.log("media","YouTube search",name);status(l("యూట్యూబ్‌లో వెతికాను.","यूट्यूब में खोजा।","YouTube search opened."));}
            else feedback(l("యూట్యూబ్ తెరవలేకపోయా. ఇంటర్నెట్ చూసుకోండి.","यूट्यूब नहीं खुला। इंटरनेट देखिए।","Could not open YouTube. Check your connection."));
        });
    }
    private boolean matchesPlayingTitle(android.media.session.MediaController c,String query){
        try{
            if(!mediaPlaying(c))return false;
            android.media.MediaMetadata m=c.getMetadata();
            String title=m==null?"":m.getString(android.media.MediaMetadata.METADATA_KEY_TITLE);
            String needle=VoiceRouter.norm(query),haystack=VoiceRouter.norm(title);
            return !needle.isEmpty()&&(" "+haystack+" ").contains(" "+needle+" ");
        }catch(Exception ignored){return false;}
    }
    private void openExactVideo(String id,String title,String query){
        if(!VideoCatalog.validId(id)){openYouTubeSearch(query);return;}
        announceAction(l("వీడియో పెడుతున్నా.","वीडियो चला रही हूँ।","Opening the requested video."),()->{
            home(false);
            if(openVideoUri("https://www.youtube.com/watch?v="+id+"&autoplay=1")){
                data.set("last_video_id",id);data.log("media","video watch opened",title);
                return;
            }
            openYouTubeSearch(query);
        });
    }
    private void playVideo(String query){
        final boolean fresh=VideoCatalog.generic(query);
        final String name=videoLabel(query), normalized=VideoCatalog.normalizeTopic(query);
        String saved=favoriteVideo(query);
        if(saved.isEmpty()&&!query.isEmpty()){
            Set<String> matches=new HashSet<>();
            for(String alt:lastAlternatives){VoiceRouter.Command c=MediaCommands.parse(VoiceRouter.norm(alt),apps);if(c!=null&&c.kind==VoiceRouter.Kind.MEDIA_VIDEO&&!c.message.isEmpty()){String found=favoriteVideo(c.message);if(!found.isEmpty())matches.add(found);}}
            if(matches.size()==1)saved=matches.iterator().next();
        }
        if(!saved.isEmpty()){openExactVideo(saved,name,query);return;}
        // A verified famous rendition is always safe to use for an exact
        // or generic composition request, even in the keyless demo.
        VideoCatalog.Entry curated=VideoCatalog.regionalMatch(normalized,data.language());
        if(curated!=null){openExactVideo(curated.id,curated.title,query);return;}
        String previous=data.get("last_video_id","");
        final String lang=data.language(),lookup=fresh?VideoCatalog.defaultQuery(lang):normalized;
        if(!onlineServices()){
            if(fresh){VideoCatalog.Entry pick=VideoCatalog.freshDefault(lang,previous);openExactVideo(pick.id,pick.title,lookup);return;}
            tryVideoSession(query);return;
        }
        home(false);page="video_wait";final int generation=++serviceGeneration;
        screen(l("వీడియో చూస్తున్నా…","वीडियो ढूँढ रही हूँ…","Finding the video…"),name,l("మైక్ నొక్కితే ఆగుతుంది","माइक दबाकर रोकें","Tap mic to cancel"));
        serviceWorker.execute(()->{
            VideoRanking.Candidate chosen=NativeServices.video(getApplicationContext(),lookup,lang,previous,fresh);
            ui.post(()->{
                if(!foreground||settings||generation!=serviceGeneration||!page.equals("video_wait"))return;
                if(chosen!=null){openExactVideo(chosen.id,chosen.title,lookup);return;}
                if(fresh){VideoCatalog.Entry pick=VideoCatalog.freshDefault(lang,previous);openExactVideo(pick.id,pick.title,lookup);return;}
                tryVideoSession(query);
            });
        });
        ui.postDelayed(()->{if(foreground&&!settings&&generation==serviceGeneration&&page.equals("video_wait")){
            if(fresh){VideoCatalog.Entry pick=VideoCatalog.freshDefault(lang,previous);openExactVideo(pick.id,pick.title,lookup);}
            else tryVideoSession(query);
        }},9000);
    }
    private void tryVideoSession(String query){
        final String name=videoLabel(query);
        android.media.session.MediaController controller=activeMedia(MediaCommands.YOUTUBE);
        if(controller!=null&&!query.isEmpty()){
            try{
                android.media.session.PlaybackState state=controller.getPlaybackState();
                if(state!=null&&(state.getActions()&android.media.session.PlaybackState.ACTION_PLAY_FROM_SEARCH)!=0){
                    announceAction(l("వీడియో కోసం చూస్తున్నా.","वीडियो ढूँढ रही हूँ।","Requesting the video."),()->{
                        home(false);
                        try{controller.getTransportControls().playFromSearch(query,new Bundle());status(l("వీడియో కోసం చూస్తున్నా.","वीडियो ढूँढ रही हूँ।","Video requested."));
                            final int generation=recognitionGeneration;
                            ui.postDelayed(()->{if(!foreground||settings||generation!=recognitionGeneration||!page.equals("home"))return;
                                if(matchesPlayingTitle(controller,query)){data.log("media","play search",name);status(l("వీడియో ప్లే అవుతోంది.","वीडियो चल रहा है।","Matching video is playing."));}
                                else openYouTubeSearch(query);
                            },1600);
                        }catch(Exception e){openYouTubeSearch(query);}
                    });return;
                }
            }catch(Exception ignored){}
        }
        // A successful activity intent is not proof of actual playback. A
        // real HTTPS title search is the reliable fallback for unsaved titles.
        openYouTubeSearch(query);
    }
    private Intent mediaSearch(String query,String pack){
        Intent intent=new Intent(android.provider.MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH);
        // Android's Any/Unstructured search: empty query resumes the last playlist or plays a provider-selected song.
        intent.putExtra(android.provider.MediaStore.EXTRA_MEDIA_FOCUS,"vnd.android.cursor.item/*");
        intent.putExtra(android.app.SearchManager.QUERY,query);
        if(pack!=null&&!pack.isEmpty())intent.setPackage(pack);
        return intent;
    }
    private List<String> musicOptions(){
        LinkedHashSet<String> result=new LinkedHashSet<>();
        for(String p:MediaCommands.musicPackages())if(appFor(p)!=null)result.add(p);
        try{for(ResolveInfo info:getPackageManager().queryIntentActivities(mediaSearch("",""),0)){
            if(info.activityInfo!=null&&!info.activityInfo.packageName.equals(getPackageName()))result.add(info.activityInfo.packageName);
        }}catch(Exception ignored){}
        return new ArrayList<>(result);
    }
    private android.media.session.MediaController activeMedia(String pack){
        try{
            android.media.session.MediaSessionManager manager=getSystemService(android.media.session.MediaSessionManager.class);
            if(manager==null)return null;
            List<android.media.session.MediaController> controllers=manager.getActiveSessions(new ComponentName(this,GuardianService.class));
            android.media.session.MediaController first=null;
            for(android.media.session.MediaController c:controllers){
                if(!pack.isEmpty()&&!pack.equals(c.getPackageName()))continue;
                if(first==null)first=c;
                android.media.session.PlaybackState state=c.getPlaybackState();
                if(state!=null&&state.getState()==android.media.session.PlaybackState.STATE_PLAYING)return c;
            }return first;
        }catch(Exception ignored){return null;}
    }
    private boolean mediaPlaying(android.media.session.MediaController c){
        android.media.session.PlaybackState st=c==null?null:c.getPlaybackState();
        return st!=null&&(st.getState()==android.media.session.PlaybackState.STATE_PLAYING||st.getState()==android.media.session.PlaybackState.STATE_BUFFERING);
    }
    private boolean dispatchPlay(android.media.session.MediaController c){
        try{
            if(mediaPlaying(c))return true;
            // Some apps omit ACTION_PLAY in their advertised flags even when
            // their paused session accepts play(). Prefer the session itself.
            c.getTransportControls().play();
            return true;
        }catch(Exception e){return false;}
    }
    private void playMusic(String provider,String query){
        if(VideoCatalog.useYouTubeForMusic(provider,true)){playVideo(query);return;}
        // Brief spoken acknowledgement before invoking another app or
        // resuming music; no confirmation question and no silent launch.
        announceAction(l("పాట కోసం చూస్తున్నా.","गाना चलाने की कोशिश कर रही हूँ।","Requesting music."),()->playMusicNow(provider,query));
    }
    private void playMusicNow(String provider,String query){
        String selected=provider.isEmpty()?data.get("music_provider",""):provider;
        if(!selected.isEmpty()&&appFor(selected)==null&&!musicOptions().contains(selected)){
            feedback(l("ఆ మ్యూజిక్ యాప్ ఈ ఫోన్లో లేదు.","वह म्यूज़िक ऐप इस फ़ोन में नहीं है।","That music app is not installed."));return;
        }
        home(false); // Stop speech before using media transport; don't steal audio focus.
        final int generation=recognitionGeneration;
        android.media.session.MediaController active=activeMedia(selected);
        if(active==null&&provider.isEmpty()&&query.isEmpty())active=activeMedia("");
        if(active!=null){
            android.media.session.PlaybackState state=active.getPlaybackState();
            long actions=state==null?0:state.getActions();
            if(query.isEmpty()&&dispatchPlay(active)){
                final android.media.session.MediaController session=active;
                final String resumePack=session.getPackageName();
                status(l("పాట ప్లే చేస్తున్నా…","गाना चला रही हूँ…","Resuming playback…"));
                ui.postDelayed(()->{
                    if(!foreground||settings||!page.equals("home")||speaking||listening||generation!=recognitionGeneration)return;
                    if(mediaPlaying(session)){data.log("media","play request",resumePack);status(l("పాట ప్లే అవుతోంది.","गाना चल रहा है।","Playback active."));return;}
                    try{session.dispatchMediaButtonEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_MEDIA_PLAY));session.dispatchMediaButtonEvent(new KeyEvent(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_MEDIA_PLAY));}catch(Exception ignored){}
                    ui.postDelayed(()->{if(foreground&&!settings&&page.equals("home")&&!listening&&!speaking&&generation==recognitionGeneration){if(mediaPlaying(session))status(l("పాట ప్లే అవుతోంది.","गाना चल रहा है।","Playback active."));else launchMusicRequest(resumePack,"");}},900);
                },1100);return;
            }
            if(!query.isEmpty()&&(actions&android.media.session.PlaybackState.ACTION_PLAY_FROM_SEARCH)!=0){
                try{active.getTransportControls().playFromSearch(query,new Bundle());data.log("media","play search",query);status(l("పాట ప్లే చెయ్యమని చెప్పా.","गाना चलाने को कहा है।","Playback requested."));return;}catch(Exception ignored){}
            }
        }
        if(selected.isEmpty()){List<String> options=musicOptions();if(!options.isEmpty())selected=options.get(0);}
        final String pack=selected;
        if(query.isEmpty()&&provider.isEmpty()){
            // Without notification access, Android still routes PLAY to the
            // last media session. This is a direct resume, not just launching UI.
            try{
                AudioManager manager=getSystemService(AudioManager.class);
                if(manager!=null){
                    manager.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,KeyEvent.KEYCODE_MEDIA_PLAY));
                    manager.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,KeyEvent.KEYCODE_MEDIA_PLAY));
                    status(l("పాట ప్లే చేస్తున్నా…","गाना चला रही हूँ…","Resuming last playback…"));
                    ui.postDelayed(()->{if(foreground&&!settings&&page.equals("home")&&!listening&&!speaking&&generation==recognitionGeneration){if(manager.isMusicActive()){data.log("media","play request",l("పాట","गाना","Music"));status(l("పాట ప్లే అవుతోంది.","गाना चल रहा है।","Playback active."));}else launchMusicRequest(pack,"");}},1200);return;
                }
            }catch(Exception ignored){}
        }
        launchMusicRequest(pack,query);
    }
    private void launchMusicRequest(String pack,String search){
        String name=pack.isEmpty()?l("పాట","गाना","Music"):(appFor(pack)==null?MediaCommands.label(pack):appLabel(appFor(pack)));
        String label=search.isEmpty()?name:search;
        try{startActivity(mediaSearch(search,pack));data.log("media","play request",label);status(l("పాట ప్లే చెయ్యమని చెప్పా.","गाना चलाने को कहा है।","Playback requested."));return;}catch(Exception ignored){}
        if(!pack.isEmpty()&&!search.isEmpty()){
            Intent searchIntent;
            if(pack.equals(MediaCommands.YOUTUBE_MUSIC))searchIntent=new Intent(Intent.ACTION_VIEW,Uri.parse("https://music.youtube.com/search?q="+Uri.encode(search))).setPackage(pack);
            else if(pack.equals("com.spotify.music"))searchIntent=new Intent(Intent.ACTION_VIEW,Uri.parse("https://open.spotify.com/search/"+Uri.encode(search))).setPackage(pack);
            else searchIntent=new Intent(Intent.ACTION_SEARCH).setPackage(pack).putExtra(android.app.SearchManager.QUERY,search);
            announceAction(l("నేరుగా పాట పెట్టలేకపోయా. వెతుకుతున్నా.","गाना सीधे नहीं चला पाई। ढूँढ रही हूँ।","Direct playback is unavailable. Opening search."),()->{
                home(false);try{startActivity(searchIntent);data.log("media","search opened",label);}catch(Exception e){openYouTubeSearch(search);}
            });return;
        }
        if(!search.isEmpty()){openYouTubeSearch(search);return;}
        // Don't silently open a bare app and imply that the song is playing.
        feedback(l("పాట మొదలు కాలేదు. సెట్టింగ్స్‌లో మ్యూజిక్ యాప్ ఎంచుకోండి, నోటిఫికేషన్ పర్మిషన్ ఇవ్వండి.","गाना शुरू नहीं हुआ। सेटिंग में म्यूज़िक ऐप चुनें और सूचना की अनुमति दें।","Music did not start. Choose a music app and allow notification access in Settings."));
    }
    private void controlMedia(String command){
        android.media.session.MediaController media=activeMedia("");
        try{
            if(media!=null){
                android.media.session.MediaController.TransportControls controls=media.getTransportControls();
                android.media.session.PlaybackState state=media.getPlaybackState();long actions=state==null?0:state.getActions();
                boolean done=false;
                switch(command){
                    case "pause":if((actions&android.media.session.PlaybackState.ACTION_PAUSE)!=0){controls.pause();done=true;}break;
                    case "play":if((actions&android.media.session.PlaybackState.ACTION_PLAY)!=0){controls.play();done=true;}break;
                    case "next":if((actions&android.media.session.PlaybackState.ACTION_SKIP_TO_NEXT)!=0){controls.skipToNext();done=true;}break;
                    case "previous":if((actions&android.media.session.PlaybackState.ACTION_SKIP_TO_PREVIOUS)!=0){controls.skipToPrevious();done=true;}break;
                }
                if(done){data.log("media","playback control",command);feedback(l("పాటకి చెప్పాను.","गाने को कह दिया।","Playback command sent."));return;}
            }
            AudioManager audio=getSystemService(AudioManager.class);
            if(audio==null||(!audio.isMusicActive()&&media==null&&!command.equals("play"))){feedback(l("ఇప్పుడు పాట ప్లే అవ్వట్లేదు.","अभी गाना नहीं चल रहा।","No active playback."));return;}
            int key=command.equals("pause")?KeyEvent.KEYCODE_MEDIA_PAUSE:command.equals("next")?KeyEvent.KEYCODE_MEDIA_NEXT:command.equals("previous")?KeyEvent.KEYCODE_MEDIA_PREVIOUS:KeyEvent.KEYCODE_MEDIA_PLAY;
            audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN,key));audio.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP,key));
            data.log("media","playback control request",command);feedback(l("పాటకి చెప్పాను.","गाने को कह दिया।","Playback command sent."));
        }catch(Exception e){feedback(l("పాట మార్చడం కుదరలేదు.","गाना बदल नहीं पाई।","Playback control unavailable."));}
    }
    private void takePhoto(String facing){
        if(!foreground||settings||photoLaunched)return;
        if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){
            requestingPhoto=true;pendingPhoto=facing;page="photo_permission";
            requestPermissions(new String[]{Manifest.permission.CAMERA},PHOTO_PERMISSION);return;
        }
        String words=l("కెమెరా చూపిస్తున్నా. మూడు సెకన్లలో ఫోటో తీస్తా.","कैमरा खोल रही हूँ। तीन सेकंड में फ़ोटो लूँगी।","Opening the camera. Photo in three seconds.");
        announceAction(words,()->{
            home(false);photoLaunched=true;
            try{startActivityForResult(new Intent(this,VoiceCameraActivity.class).putExtra("language",data.language()).putExtra("facing",facing),PHOTO_CAPTURE_RESULT);}
            catch(Exception e){photoLaunched=false;feedback(l("కెమెరా తెరవలేకపోయా.","कैमरा नहीं खोल पाई।","Cannot open the camera."));}
        });
    }
    private void showPhotos(){
        if(Build.VERSION.SDK_INT<29){
            // On older Android releases, the app saves capture privately.
            File dir=new File(getFilesDir(),"photos");File[] photos=dir.listFiles((d,n)->n.endsWith(".jpg"));
            if(photos!=null&&photos.length>0){
                Arrays.sort(photos,Comparator.comparingLong(File::lastModified).reversed());
                cancelRecognition();stopSpeech();settings=true;LinearLayout list=settingsLayout(l("సేవ్ చేసిన ఫోటోలు","सेव की गई फ़ोटो","Saved photos"));
                for(File f:photos){ImageView image=new ImageView(this);image.setImageURI(Uri.fromFile(f));image.setAdjustViewBounds(true);add(list,image,-2);}
                Button back=button(l("సన్నిధికి వెళ్ళండి","सन्निधि पर लौटें","Back to Sannidhi"),GREEN);back.setOnClickListener(v->{buildLauncher();home(false);});add(list,back,54);return;
            }
        }
        Intent gallery=new Intent(Intent.ACTION_VIEW,android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        openPhoneAction(gallery,l("ఫోటోలు చూపిస్తున్నా.","फ़ोटो दिखा रही हूँ।","Opening photos."),"photos");
    }
    private void prepareMessage(VoiceRouter.Command c){
        String number=contactNumber(c.target);
        if(number.isEmpty()){feedback(l("ఆ నంబర్ సెట్టింగ్స్‌లో పెట్టండి.","उसका नंबर सेटिंग में जोड़िए।","Add that contact's phone number in Settings."));return;}
        String name=contactName(c.target);
        String words=c.message.isEmpty()?l(name+"కి మెసేజ్ తెరుస్తున్నా.",name+" के लिए मैसेज खोल रही हूँ।","Opening a message to "+name+"."):l(name+"కి మెసేజ్ సిద్ధం చేస్తున్నా.",name+" के लिए मैसेज बना रही हूँ।","Preparing a message for "+name+".");
        if(c.kind==VoiceRouter.Kind.WHATSAPP_DRAFT){
            announceAction(words,()->{home(false);composeFamily(c.target,c.message);});return;
        }
        Intent intent=new Intent(Intent.ACTION_SENDTO,Uri.fromParts("smsto",number,null));intent.putExtra("sms_body",c.message);
        announceAction(words,()->{
            home(false);
            try{startActivity(intent);data.log("messages","SMS draft opened",name);status(c.message.isEmpty()?l("మెసేజ్ యాప్ తెరిచాను. మెసేజ్ పంపలేదు.","मैसेज ऐप खोला। मैसेज नहीं भेजा।","Message composer opened. Nothing was sent."):l("మెసేజ్ సిద్ధంగా ఉంది. పంపడానికి సెండ్ నొక్కండి.","मैसेज तैयार है। भेजने के लिए सेंड दबाइए।","Message draft is ready. Tap Send in Messages."));}
            catch(Exception e){feedback(l("మెసేజ్ యాప్ తెరవలేకపోయా.","मैसेज ऐप नहीं खोल पाई।","Could not open the messaging app."));}
        });
    }
    private void askParameter(VoiceRouter.Kind kind,String prompt){
        home(false);pendingParameter=kind;page="clarify";
        screen(prompt,"","");speak(prompt,()->{if(foreground&&!settings&&pendingParameter==kind)startRecognition();},true);
    }
    private void openPhoneAction(Intent intent,String words,String label){
        announceAction(words,()->{
            home(false);
            try{startActivity(intent);data.log("phone","opened",label);}
            catch(Exception e){feedback(l("ఈ ఫోన్లో ఆ పని అందుబాటులో లేదు.","इस फ़ोन में यह सुविधा नहीं मिली।","This phone does not support that action."));}
        });
    }
    private void setAlarm(String clockTime){
        try{
            String[] parts=clockTime.split(":");int hour=Integer.parseInt(parts[0]),minute=Integer.parseInt(parts[1]);
            if(hour<0||hour>23||minute<0||minute>59)throw new IllegalArgumentException();
            Intent intent=new Intent(android.provider.AlarmClock.ACTION_SET_ALARM)
                .putExtra(android.provider.AlarmClock.EXTRA_HOUR,hour).putExtra(android.provider.AlarmClock.EXTRA_MINUTES,minute)
                .putExtra(android.provider.AlarmClock.EXTRA_MESSAGE,"Sannidhi").putExtra(android.provider.AlarmClock.EXTRA_SKIP_UI,true);
            String time=String.format(Locale.ROOT,"%02d:%02d",hour,minute);
            announceAction(l(time+"కి అలారం పెడుతున్నా.",time+" बजे का अलार्म लगा रही हूँ।","Setting an alarm for "+time+"."),()->{
                home(false);
                try{startActivity(intent);data.log("alarm","alarm request",time);status(l("అలారం కోసం క్లాక్ యాప్‌కి చెప్పాను.","क्लॉक ऐप को अलार्म लगाने को कहा है।","Alarm request sent to Clock."));}
                catch(Exception e){feedback(l("అలారం పెట్టే యాప్ దొరకలేదు.","अलार्म लगाने वाला ऐप नहीं मिला।","There is no compatible Clock app."));}
            });
        }catch(Exception e){feedback(l("సమయం సరిగా లేదు.","समय सही नहीं है।","That alarm time is invalid."));}
    }
    private void dismissAlarm(String target){
        Intent request=new Intent(AlarmClock.ACTION_DISMISS_ALARM);
        if(target.equals("next")){
            request.putExtra(AlarmClock.EXTRA_ALARM_SEARCH_MODE,AlarmClock.ALARM_SEARCH_MODE_NEXT);
        }else{
            String[] parts=target.split(":");
            int hour=Integer.parseInt(parts[0]),minute=Integer.parseInt(parts[1]);
            request.putExtra(AlarmClock.EXTRA_ALARM_SEARCH_MODE,AlarmClock.ALARM_SEARCH_MODE_TIME)
                .putExtra(AlarmClock.EXTRA_HOUR,hour>12?hour-12:hour).putExtra(AlarmClock.EXTRA_MINUTES,minute)
                .putExtra(AlarmClock.EXTRA_IS_PM,hour>=12);
        }
        requestClockChange(request,false,"alarm dismissal request",target);
    }
    private void requestClockChange(Intent intent,boolean timer,String event,String detail){
        announceAction(l("క్లాక్ యాప్‌కి చెప్తున్నా.","क्लॉक ऐप को बता रही हूँ।","Sending the request to Clock."),()->{
            home(false);
            try{
                startActivity(intent);
                data.log("alarm",event,detail);
                status(l("క్లాక్ యాప్‌కి అభ్యర్థన పంపాను.","क्लॉक ऐप को अनुरोध भेजा।","Request sent to Clock."));
            }catch(ActivityNotFoundException|SecurityException e){showClockControls(timer);}
        });
    }
    private void showClockControls(boolean timer){
        openPhoneAction(new Intent(timer?AlarmClock.ACTION_SHOW_TIMERS:AlarmClock.ACTION_SHOW_ALARMS),
            timer?l("మార్చాల్సిన టైమర్‌ని క్లాక్‌లో ఎంచుకోండి.","बदलने वाला टाइमर क्लॉक में चुनें।","Choose the timer to change in Clock."):
                l("మార్చాల్సిన అలారాన్ని క్లాక్‌లో ఎంచుకోండి.","बदलने वाला अलार्म क्लॉक में चुनें।","Choose the alarm to change in Clock."),
            timer?"timers":"alarms");
    }
    private void setTimer(String duration){
        try{
            int seconds=Integer.parseInt(duration);if(seconds<1||seconds>86400)throw new IllegalArgumentException();
            Intent intent=new Intent(android.provider.AlarmClock.ACTION_SET_TIMER).putExtra(android.provider.AlarmClock.EXTRA_LENGTH,seconds)
                .putExtra(android.provider.AlarmClock.EXTRA_MESSAGE,"Sannidhi").putExtra(android.provider.AlarmClock.EXTRA_SKIP_UI,true);
            String label=(seconds%60==0)?(seconds/60)+" min":seconds+" sec";
            announceAction(l(label+" టైమర్ పెడుతున్నా.",label+" का टाइमर लगा रही हूँ।","Starting a "+label+" timer."),()->{
                home(false);try{startActivity(intent);data.log("alarm","timer request",label);}
                catch(Exception e){feedback(l("టైమర్ పెట్టే యాప్ లేదు.","टाइमर वाला ऐप नहीं मिला।","No compatible timer app found."));}
            });
        }catch(Exception e){feedback(l("టైమర్ సమయం సరిగా లేదు.","टाइमर का समय सही नहीं है।","That timer duration is invalid."));}
    }
    private boolean notificationAccessGranted(){
        ComponentName listener=new ComponentName(this,GuardianService.class);
        try{
            if(Build.VERSION.SDK_INT>=27){
                NotificationManager manager=getSystemService(NotificationManager.class);
                if(manager!=null&&manager.isNotificationListenerAccessGranted(listener))return true;
            }
            String enabled=Settings.Secure.getString(getContentResolver(),"enabled_notification_listeners");
            if(enabled!=null)for(String part:enabled.split(":"))if(listener.equals(ComponentName.unflattenFromString(part)))return true;
        }catch(Exception ignored){}
        return false;
    }
    private boolean notificationRequestCurrent(int generation){
        return foreground&&!settings&&generation==serviceGeneration&&page.equals("notification_wait");
    }
    private void checkNotifications(boolean allowPermissionPrompt){
        home(false);
        if(!notificationAccessGranted()&&!GuardianService.available()){
            if(!allowPermissionPrompt){
                feedback(l("నోటిఫికేషన్ అనుమతి ఇంకా ఇవ్వలేదు. సెట్టింగ్స్‌లో ఇవ్వండి.","नोटिफिकेशन की अनुमति अभी नहीं मिली। सेटिंग में दें।","Notification access is not enabled. Allow access in Settings."));return;
            }
            // Explain the one-time authorization; Android controls consent.
            String words=l("ఒక్కసారి నోటిఫికేషన్ల అనుమతి ఇవ్వండి.","एक बार नोटिफिकेशन देखने की अनुमति दें।","Allow notification access once.");
            announceAction(words,()->{
                waitingForNotificationSummary=true;
                try{startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));}
                catch(Exception e){waitingForNotificationSummary=false;feedback(l("నోటిఫికేషన్ అనుమతి కోసం సెట్టింగ్స్ చూడండి.","नोटिफिकेशन की अनुमति के लिए सेटिंग देखें।","Open Android notification-access Settings."));}
            });return;
        }
        page="notification_wait";final int generation=++serviceGeneration;
        screen(l("నోటిఫికేషన్లు చూస్తున్నా","नोटिफिकेशन देख रही हूँ","Checking notifications"),"",l("ఒక్క క్షణం","एक पल","One moment"));
        if(!GuardianService.available())try{android.service.notification.NotificationListenerService.requestRebind(new ComponentName(this,GuardianService.class));}catch(Exception ignored){}
        notificationAttempt(generation,0);
    }
    private void notificationAttempt(int generation,int attempt){
        if(!notificationRequestCurrent(generation))return;
        notificationWorker.execute(()->{
            NotificationCommands.Summary summary=GuardianService.notificationSummary();
            ui.post(()->{
                if(!notificationRequestCurrent(generation))return;
                if(summary!=null){displayNotificationSummary(summary);return;}
                // Android may bind the listener shortly after the owner
                // grants access. Retry quietly, then give a specific error.
                if(attempt<8){ui.postDelayed(()->notificationAttempt(generation,attempt+1),250);return;}
                feedback(l("నోటిఫికేషన్ సేవ ఇంకా సిద్ధం కాలేదు. కొంచెం తర్వాత చూడండి.","नोटिफिकेशन सेवा अभी तैयार नहीं है। थोड़ी देर बाद देखें।","Notification access is granted, but Android has not connected the service yet. Try again shortly."));
            });
        });
        if(attempt==0)ui.postDelayed(()->{if(notificationRequestCurrent(generation))feedback(l("నోటిఫికేషన్లు చూడటానికి ఆలస్యం అవుతోంది.","नोटिफिकेशन देखने में देरी हो रही है।","Android notification service is taking too long. Try again shortly."));},4000);
    }
    private void displayNotificationSummary(NotificationCommands.Summary summary){
        home(false);page="notification_summary";
        String title=l("మీ నోటిఫికేషన్లు","आपके नोटिफिकेशन","Your notifications");
        String body;
        if(summary.total==0)body=l("ఇప్పుడు కొత్తగా కనిపించే నోటిఫికేషన్లు లేవు.","अभी कोई नोटिफिकेशन दिखाई नहीं दे रहा।","There are no active notifications right now.");
        else{
            body=l("ఇప్పుడు "+summary.total+" నోటిఫికేషన్లు ఉన్నాయి.","अभी "+summary.total+" नोटिफिकेशन हैं।","You have "+summary.total+" active notifications.");
            StringBuilder line=new StringBuilder(body);
            int shown=0;
            for(Map.Entry<String,Integer> source:summary.sources){
                if(shown++>=4)break;
                String name=notificationAppName(source.getKey());
                line.append(" ").append(name).append(": ").append(source.getValue()).append(".");
            }
            if(summary.sources.size()>4)line.append(" ").append(l("ఇంకా ఇతర యాప్స్ ఉన్నాయి.","और भी ऐप हैं।","There are also other apps."));
            body=line.toString();
        }
        screen(title,body,l("మైక్ నొక్కి ఇంకో పని చెప్పండి","माइक दबाकर अगला काम बताइए","Tap mic for your next command"));
        // Only counts and app labels are spoken; message text, OTPs and
        // other secrets stay private, and no content goes to the LLM.
        speak(body,null,true);
    }
    private String notificationAppName(String pkg){
        if(pkg.equals(getPackageName()))return l("సన్నిధి","सन्निधि","Sannidhi");
        VoiceRouter.Item item=appFor(pkg);
        if(item!=null)return AppAliases.regionalLabel(pkg,item.label,data.language());
        try{
            PackageManager manager=getPackageManager();String label=String.valueOf(manager.getApplicationLabel(manager.getApplicationInfo(pkg,0)));
            return AppAliases.regionalLabel(pkg,label,data.language());
        }catch(Exception e){return l("మరో యాప్","दूसरा ऐप","Another app");}
    }
    private void scanMessages(boolean promptPermission){
        GuardianService.Scan scan=GuardianService.scan();
        if(!scan.available){
            if(promptPermission){
                // The user chooses to grant access in Android; no silent permission changes.
                announceAction(l("మెసేజెస్ చెక్ చేయడానికి నోటిఫికేషన్ పర్మిషన్ కావాలి.","मैसेज जाँचने के लिए नोटिफ़िकेशन की अनुमति चाहिए।","Message checking needs notification access."),()->{
                    home(false);waitingForNotificationAccess=true;
                    try{startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));}
                    catch(Exception e){waitingForNotificationAccess=false;feedback(l("సెట్టింగ్స్‌లో నోటిఫికేషన్స్ అనుమతి ఇవ్వండి.","सेटिंग में नोटिफ़िकेशन की अनुमति दें।","Enable notification access in Settings."));}
                });
            }else feedback(l("మెసేజెస్ ఇంకా చూడలేకపోతున్నా. నోటిఫికేషన్ అనుమతి చూడండి.","अभी मैसेज नहीं देख पा रही। नोटिफ़िकेशन की अनुमति देखें।","Message access is not available yet."));
            return;
        }
        int previous=0;org.json.JSONArray events=data.events();long cutoff=System.currentTimeMillis()-86400000L;
        for(int i=0;i<events.length();i++){org.json.JSONObject row=events.optJSONObject(i);if(row!=null&&row.optLong("time")>=cutoff&&row.optString("category").equals("safety")&&row.optString("event").equals("suspected scam warning"))previous++;}
        data.log("safety","manual safety scan",scan.checked+" checked · "+scan.suspected+" suspected");
        if(scan.suspected>0){
            home(false);page="alert";
            String title=l("జాగ్రత్త! "+scan.suspected+" అనుమానాస్పద మెసేజెస్.","सावधान! "+scan.suspected+" संदिग्ध मैसेज।","Careful! "+scan.suspected+" suspicious notifications.");
            String words=l("లింకులు నొక్కకండి. ఇంట్లో వాళ్లకి చెప్పండి.","लिंक मत दबाइए। घर वालों को बताइए।","Do not open links. Ask your family.");
            data.set("pending_alert","");screen(title,words,l("ఇంట్లో వాళ్లకి చెప్పు","घर वालों को बता दो","Tell family"));speak(title+" "+words,null,true);
        }else if(previous>0)feedback(l("ఇప్పుడు కొత్త అనుమానాస్పద మెసేజెస్ కనిపించలేదు. గత రోజు హెచ్చరికలు ఉన్నాయి. సెట్టింగ్స్‌లో చూడండి.","अभी कोई संदिग्ध मैसेज नहीं दिखा। पिछले 24 घंटों में चेतावनी आई थी। सेटिंग में देखें।","No suspicious current notifications found. There were warnings in the last 24 hours; see Messages in Settings."));
        else if(scan.checked==0)feedback(l("ఇప్పుడు చూడడానికి మెసేజ్ నోటిఫికేషన్స్ లేవు. పాత మెసేజెస్ చూడలేదు.","अभी जाँचने के लिए मैसेज नोटिफ़िकेशन नहीं हैं। पुराने मैसेज नहीं देखे।","No current message notifications to check. Older messages weren't scanned."));
        else feedback(l("ఇప్పుడు కనిపించిన "+scan.checked+" మెసేజెస్‌లో మోసం లక్షణాలు కనిపించలేదు. జాగ్రత్తగా ఉండండి.","अभी दिखे "+scan.checked+" मैसेज में धोखे के संकेत नहीं मिले। सावधान रहें।","No scam indicators found in the "+scan.checked+" visible notifications. Stay cautious."));
    }
    private void setTorch(String target){
        if(!target.equals("on")&&!target.equals("off"))return;
        if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){
            requestingTorch=true;pendingTorch=target;page="torch_permission";requestPermissions(new String[]{Manifest.permission.CAMERA},TORCH_PERMISSION);return;
        }
        try{
            android.hardware.camera2.CameraManager manager=getSystemService(android.hardware.camera2.CameraManager.class);
            if(manager==null)throw new IllegalStateException();
            String chosen=null;
            for(String id:manager.getCameraIdList()){
                android.hardware.camera2.CameraCharacteristics ch=manager.getCameraCharacteristics(id);
                if(Boolean.TRUE.equals(ch.get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE))){
                    if(chosen==null)chosen=id;
                    if(Objects.equals(ch.get(android.hardware.camera2.CameraCharacteristics.LENS_FACING),android.hardware.camera2.CameraCharacteristics.LENS_FACING_BACK)){chosen=id;break;}
                }
            }
            if(chosen==null)throw new IllegalStateException();
            boolean on=target.equals("on");manager.setTorchMode(chosen,on);data.log("phone","flashlight",target);
            feedback(on?l("లైట్ ఆన్ చేశా.","टॉर्च चालू हो गई।","Flashlight is on."):l("లైట్ ఆఫ్ చేశా.","टॉर्च बंद हो गई।","Flashlight is off."));
        }catch(Exception e){feedback(l("లైట్ ఆన్ లేదా ఆఫ్ చేయడం కుదరలేదు.","टॉर्च बदल नहीं पाई।","Could not change the flashlight."));}
    }
    private void changeVolume(String target){
        try{
            AudioManager audio=getSystemService(AudioManager.class);if(audio==null)throw new IllegalStateException();
            boolean up=target.equals("up");
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,up?AudioManager.ADJUST_RAISE:AudioManager.ADJUST_LOWER,AudioManager.FLAG_SHOW_UI);
            data.log("phone","media volume",target);
            feedback(up?l("వాల్యూమ్ పెంచా.","आवाज़ बढ़ा दी।","Volume increased."):l("వాల్యూమ్ తగ్గించా.","आवाज़ कम कर दी।","Volume decreased."));
        }catch(Exception e){feedback(l("వాల్యూమ్ మార్చలేకపోయా.","आवाज़ बदल नहीं पाई।","Could not change volume."));}
    }
    private void openMessages(){
        try{
            String pkg=android.provider.Telephony.Sms.getDefaultSmsPackage(this);
            Intent launch=pkg==null?null:getPackageManager().getLaunchIntentForPackage(pkg);
            if(launch==null)launch=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING);
            openPhoneAction(launch,l("మెసేజెస్ తెరుస్తున్నా.","मैसेज खोल रही हूँ।","Opening messages."),"messages");
        }catch(Exception e){feedback(l("మెసేజెస్ తెరవలేకపోయా.","मैसेज नहीं खोल पाई।","Could not open messages."));}
    }
    private void openInstalled(String pack){
        refreshApps();VoiceRouter.Item app=appFor(pack);PackageManager pm=getPackageManager();
        Intent intent=pm.getLaunchIntentForPackage(pack);
        if(intent==null&&appComponents.containsKey(pack))intent=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(appComponents.get(pack));
        IntentSender sender=null;
        if(intent==null&&Build.VERSION.SDK_INT>=33&&AppAliases.knownPackages().contains(pack)){
            try{sender=pm.getLaunchIntentSenderForPackage(pack);}catch(Exception ignored){}
        }
        if(intent==null&&sender==null){feedback(l("ఆ యాప్ ఈ ఫోన్లో కనిపించట్లేదు.","वह ऐप इस फ़ोन में नहीं मिला।","That app could not be found on your phone."));return;}
        String name=app==null?AppAliases.regionalLabel(pack,"App",data.language()):appLabel(app);
        final Intent launch=intent;final IntentSender hiddenLaunch=sender;
        String words=l(name+" ఓపెన్ చేస్తున్నా.",name+" खोल रही हूँ।","Opening "+name+".");
        announceAction(words,()->{
            home(false);
            try{
                if(launch!=null)startActivity(launch);else startIntentSender(hiddenLaunch,null,0,0,0);
                data.log("apps","opened",name);
            }catch(Exception e){data.log("apps","failed",name);feedback(l("యాప్ తెరవలేదు.","ऐप नहीं खुला।","Android could not open "+name));}
        });
    }
    private void askNumberContact(){
        home(false);page="clarify";clarifyingNumber=true;clarificationAttempts=1;
        String prompt=l("ఎవరి నంబర్ కావాలి? పూర్తి పేరు చెప్పండి.","किसका नंबर चाहिए? पूरा नाम बताइए।","Whose number would you like? Say the full name.");
        screen(prompt,"","");speak(prompt,()->{if(foreground&&!settings&&clarifyingNumber&&page.equals("clarify"))startRecognition();},true);
    }
    private void readContactNumber(String id){
        String number=PhoneDirectory.cleanNumber(contactNumber(id));
        if(number.isEmpty()){feedback(l("ఆ నంబర్ సేవ్ చేసి లేదు.","उसका नंबर सेव नहीं है।","That contact has no saved number."));return;}
        String name=contactName(id);
        showSpokenNumber(l(name+" నంబర్",name+" का नंबर",name+"'s phone number"),number);
    }
    private void showSpokenNumber(String title,String number){
        // Display the real local number and pronounce each digit, including
        // zeroes and the country code. Do not log it or give it to the LLM.
        home(false);page="number_result";
        screen(title,number,l("మళ్లీ చెప్పు అనండి","फिर से बोलो कहिए","Say repeat to hear it again"));
        speak(title+". "+PhoneNumberCommands.spokenDigits(number,data.language()),null,true);
    }
    private void readOwnNumber(){
        String saved=PhoneDirectory.cleanNumber(data.get("own_number",""));
        if(!saved.isEmpty()){showOwnNumber(saved);return;}
        if(checkSelfPermission(Manifest.permission.READ_PHONE_NUMBERS)!=PackageManager.PERMISSION_GRANTED){
            home(false);page="number_permission";requestingOwnNumber=true;ownNumberRequestedAt=SystemClock.elapsedRealtime();
            requestPermissions(new String[]{Manifest.permission.READ_PHONE_NUMBERS},OWN_NUMBER_PERMISSION);return;
        }
        home(false);page="number_wait";final int generation=++serviceGeneration;
        screen(l("ఒక్క క్షణం…","एक पल…","One moment…"),l("మీ నంబర్ చూస్తున్నా.","आपका नंबर देख रही हूँ।","Checking your number."),"");
        serviceWorker.execute(()->{
            String found=OwnPhoneNumber.read(getApplicationContext());
            ui.post(()->{
                if(!foreground||settings||generation!=serviceGeneration||!page.equals("number_wait"))return;
                if(!found.isEmpty())showOwnNumber(found);else ownNumberUnavailable();
            });
        });
        ui.postDelayed(()->{if(foreground&&!settings&&generation==serviceGeneration&&page.equals("number_wait"))ownNumberUnavailable();},5000);
    }
    private void showOwnNumber(String number){
        showSpokenNumber(l("మీ ఫోన్ నంబర్","आपका फ़ोन नंबर","Your phone number"),number);
    }
    private void ownNumberUnavailable(){
        feedback(l("మీ సిమ్ నంబర్ కనిపించడం లేదు. సెట్టింగ్స్‌లో మీ నంబర్ ఒకసారి సేవ్ చేయండి.","सिम से आपका नंबर नहीं मिला। सेटिंग में अपना नंबर एक बार सेव करें।","Your SIM number isn't available. Save your own number once in Settings."));
    }
    private void callContact(String id){
        String number=contactNumber(id);if(number.isEmpty()){
            feedback(l("ఈ నంబర్ సెట్టింగ్స్‌లో పెట్టాలి.","पहले सेटिंग में नंबर जोड़िए।","Add this person’s phone number in Settings."));return;
        }
        if(checkSelfPermission(Manifest.permission.CALL_PHONE)!=PackageManager.PERMISSION_GRANTED){
            // Android requires the owner to grant its Phone permission once.
            // Do not ask the elder to repeat the already-clear voice command.
            callPermissionTarget=id;callRequestedAt=SystemClock.elapsedRealtime();requestingCall=true;
            cancelRecognition();stopSpeech();page="result";
            screen(l(contactName(id)+"కి కాల్","कॉल: "+contactName(id),"Calling "+contactName(id)),
                l("ఫోన్ పర్మిషన్ ఇవ్వండి.","फ़ोन की अनुमति दें।","Allow Phone permission to place the call."),"");
            requestPermissions(new String[]{Manifest.permission.CALL_PHONE},CALL);return;
        }
        placeCall(id);
    }
    private void placeCall(String id){
        String number=contactNumber(id);
        if(!foreground||settings||number.isEmpty()||checkSelfPermission(Manifest.permission.CALL_PHONE)!=PackageManager.PERMISSION_GRANTED){home(false);return;}
        Intent intent=new Intent(Intent.ACTION_CALL,Uri.fromParts("tel",number,null));
        String name=contactName(id);
        announceAction(l(name+"కి కాల్ చేస్తున్నా.",name+" को कॉल लगा रही हूँ।","Calling "+name+"."),()->{
            home(false);
            try{startActivity(intent);data.log("calls","requested",name);}catch(Exception e){data.log("calls","failed",name);feedback(l("కాల్ కుదరలేదు.","कॉल नहीं लग पाई।","Android could not place the call."));}
        });
    }
    private void saveDose(VoiceRouter.Command c){
        String stamp=new SimpleDateFormat("dd MMM yyyy, h:mm a",Locale.US).format(new Date());
        data.set("last_dose",stamp);data.log("medicine","dose reported","BP tablet");
        if(c.remind)scheduleReminder();
        home(false);String msg=l("మాత్ర వేసుకున్నట్టు రాసుకున్నా.","दवा लेने की बात लिख ली।","Dose noted.");
        if(!c.target.isEmpty()){
            announceAction(msg,()->{home(false);composeFamily(c.target,"Sannidhi: The elder reported taking their BP tablet. Please check with them.");});
        }else speak(msg,null,true);
    }
    private void scheduleReminder(){
        int hour=21,minute=0;
        try{String[] h=data.get("reminder_time","21:00").split(":");hour=Integer.parseInt(h[0]);minute=Integer.parseInt(h[1]);}catch(Exception ignored){}
        if(hour<0||hour>23||minute<0||minute>59){hour=21;minute=0;}
        Calendar time=Calendar.getInstance();time.set(Calendar.HOUR_OF_DAY,hour);time.set(Calendar.MINUTE,minute);time.set(Calendar.SECOND,0);time.set(Calendar.MILLISECOND,0);
        if(time.getTimeInMillis()<=System.currentTimeMillis())time.add(Calendar.DAY_OF_YEAR,1);
        Intent i=new Intent(this,ReminderReceiver.class);
        PendingIntent alarm=PendingIntent.getBroadcast(this,501,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        getSystemService(AlarmManager.class).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,time.getTimeInMillis(),alarm);
        data.set("next_reminder",new SimpleDateFormat("dd MMM, h:mm a",Locale.US).format(time.getTime()));data.log("medicine","reminder scheduled",data.get("next_reminder",""));
    }
    private void composeFamily(String id,String message){
        String phone=contactNumber(id);
        if(phone.isEmpty()||!phone.startsWith("+")){status(l("సెట్టింగ్స్‌లో దేశం కోడ్‌తో నంబర్ పెట్టండి.","सेटिंग में देश के कोड के साथ नंबर जोड़िए।","Add a phone number with country code in Settings."));return;}
        Uri link=Uri.parse("https://wa.me/"+phone.substring(1)+"?text="+Uri.encode(message));
        Intent open=new Intent(Intent.ACTION_VIEW,link);
        if(appFor("com.whatsapp")!=null)open.setPackage("com.whatsapp");
        else if(appFor("com.whatsapp.w4b")!=null)open.setPackage("com.whatsapp.w4b");
        else{status(l("వాట్సాప్ ఈ ఫోన్లో లేదు.","व्हाट्सऐप इस फ़ोन में नहीं है।","WhatsApp is not installed."));return;}
        try{startActivity(open);data.log("messages","WhatsApp draft opened",contactName(id));status(message.isEmpty()?l("వాట్సాప్ మెసేజ్ తెరిచాను. పంపలేదు.","व्हाट्सऐप चैट खोली। मैसेज नहीं भेजा।","WhatsApp composer opened. Nothing was sent."):l("వాట్సాప్‌లో మెసేజ్ సిద్ధంగా ఉంది.","व्हाट्सऐप में मैसेज तैयार है।","WhatsApp draft ready; tap Send in WhatsApp."));}catch(Exception e){status(l("వాట్సాప్ తెరవలేదు. మెసేజ్ పంపలేదు.","व्हाट्सऐप नहीं खुला। मैसेज नहीं भेजा।","WhatsApp composer unavailable. No message was sent."));}
    }
    private void startRecording(){
        if(!foreground||settings||recorder!=null||recordingStarting)return;
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            recordPermissionPending=true;page="record_permission";requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},RECORD_MIC);return;
        }
        announceAction(l("రికార్డింగ్ మొదలుపెడుతున్నా.","रिकॉर्डिंग शुरू कर रही हूँ।","Starting recording."),()->{
            home(false);page="record_start";recordingStarting=true;
            screen(l("రికార్డింగ్ సిద్ధం చేస్తున్నా","रिकॉर्डिंग तैयार हो रही है","Preparing recording"),"",l("ఒక్క క్షణం","एक पल","One moment"));
            int gen=++recordingGeneration;ui.postDelayed(()->openRecorder(gen,0),550);
        });
    }
    private void cancelRecordStart(){recordingGeneration++;recordingStarting=false;}
    private void openRecorder(int gen,int attempt){
        if(gen!=recordingGeneration||!recordingStarting||!foreground||settings||recorder!=null)return;
        MediaRecorder candidate=null;File file=null;
        try{
            File folder=new File(getFilesDir(),"recordings");if(!folder.exists()&&!folder.mkdirs())throw new java.io.IOException("folder");
            file=new File(folder,"sannidhi-"+System.currentTimeMillis()+".m4a");
            candidate=Build.VERSION.SDK_INT>=31?new MediaRecorder(this):new MediaRecorder();
            candidate.setAudioSource(MediaRecorder.AudioSource.MIC);candidate.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            candidate.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);candidate.setAudioEncodingBitRate(96000);candidate.setOutputFile(file.getAbsolutePath());
            final MediaRecorder active=candidate;
            candidate.setOnErrorListener((r,what,extra)->ui.post(()->{if(recorder==active)finishRecording(true);}));
            candidate.prepare();candidate.start();
            recorder=candidate;recordingFile=file;recordingStart=SystemClock.elapsedRealtime();recordingStarting=false;
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            showRecordingScreen();
        }catch(Exception e){
            if(candidate!=null)try{candidate.release();}catch(Exception ignored){}
            if(file!=null)file.delete();
            if(attempt==0&&gen==recordingGeneration){ui.postDelayed(()->openRecorder(gen,1),850);return;}
            cancelRecordStart();feedback(l("రికార్డింగ్ మొదలు కాలేదు. ఇంకోసారి చెప్పండి.","रिकॉर्डिंग शुरू नहीं हुई। फिर कोशिश करें।","Recording could not start. Please try again."));
        }
    }
    private void showRecordingScreen(){
        page="recording";long seconds=Math.max(0,(SystemClock.elapsedRealtime()-recordingStart)/1000);
        screen(l("రికార్డింగ్ అవుతోంది","रिकॉर्डिंग हो रही है","Recording audio"),String.format(Locale.US,"%02d:%02d · REC",seconds/60,seconds%60),l("ఆపాలంటే ఎరుపు బటన్ నొక్కండి","रोकने के लिए लाल बटन दबाएँ","Tap red Stop to finish"));
        status(l("మీ ఫోన్లోనే సేవ్ అవుతుంది.","सिर्फ़ इसी फ़ोन में सेव होगी।","Saved only on this phone."));
    }
    private void finishRecording(boolean save){
        cancelRecordStart();MediaRecorder r=recorder;recorder=null;
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if(r==null)return;
        File file=recordingFile;recordingFile=null;
        try{r.stop();}catch(Exception e){save=false;}
        try{r.release();}catch(Exception ignored){}
        if(file==null||!file.exists()||file.length()<256)save=false;
        if(!save&&file!=null)file.delete();
        if(!settings)home(false);
        if(save){
            data.log("audio","recording saved","Audio clip");
            String words=l("రికార్డింగ్ సేవ్ అయింది.","रिकॉर्डिंग सेव हो गई।","Recording saved.");
            if(foreground)feedback(words);else status(words);
        }else if(foreground){feedback(l("రికార్డింగ్ సేవ్ కాలేదు. మళ్లీ ప్రయత్నించండి.","रिकॉर्डिंग सेव नहीं हुई। फिर कोशिश करें।","Recording was not saved. Please try again."));}
    }
    private void checkAlerts(){
        if(!foreground||settings||!page.equals("home")||listening||speaking||requestingCall)return;
        String alert=data.get("pending_alert","");
        if(!alert.isEmpty()){
            data.set("pending_alert","");stopSpeech();cancelRecognition();
            page="alert";
            String title=l("జాగ్రత్త! ఈ మెసేజ్ తెరవకండి.","सावधान! ये मैसेज मत खोलिए।","Careful! Do not open this message.");
            String body=l("ఇది మోసం అయి ఉండొచ్చు. లింక్ నొక్కకండి.","ये धोखा हो सकता है। लिंक मत दबाइए।","It may be a scam. Do not tap links.");
            screen(title,body,l("ఇంట్లో వాళ్లకి చెప్పు","घर वालों को बता दो","Tell family"));
            speak(title+". "+body+" "+l("ఇంట్లో వాళ్లకి చెప్పాలంటే మైక్ నొక్కండి.","घर वालों को बताना हो तो माइक दबाइए।","Tap the mic if you want to tell family."),null,true);
        }else if(page.equals("home")&&!speaking&&!listening&&!data.get("pending_reminder","").isEmpty()){
            data.set("pending_reminder","");String msg=l("మందు వేసుకునే టైమైంది. డాక్టర్ చెప్పినట్టే వేసుకోండి.","दवा का समय हो गया। डॉक्टर ने जैसा कहा है, वैसे ही लीजिए।","It is medicine time. Follow your prescription.");
            screen(msg,"","");speak(msg,()->home(false),true);
        }else{
            RoutineStore store=new RoutineStore(this);long now=System.currentTimeMillis();
            for(RoutineStore.Routine r:store.all())if(r.enabled&&r.lastDue>r.lastSpoken&&RoutineRules.today(now,r.lastDue,TimeZone.getDefault())){
                store.markSpoken(r.id,r.lastDue);String msg=RoutineReceiver.message(this,r);
                String cue=l("క్లాస్ తెరువు అని చెప్పండి.","क्लास खोलो बोलिए।","Say open my class.");
                screen(msg,"",cue);speak(msg+" "+cue,()->home(false),true);break;
            }
        }
    }
    private void showRecordings(){
        cancelRecognition();stopSpeech();settings=true;
        LinearLayout list=settingsLayout(l("రికార్డింగ్స్","रिकॉर्डिंग","Audio recordings"));
        File[] files=new File(getFilesDir(),"recordings").listFiles((f,n)->n.endsWith(".m4a"));
        if(files==null||files.length==0)add(list,text(l("ఇంకా రికార్డింగ్స్ లేవు.","अभी कोई रिकॉर्डिंग नहीं है।","No recordings yet."),18,GREEN,false),-2);
        else{
            Arrays.sort(files,Comparator.comparingLong(File::lastModified).reversed());
            for(File file:files){
                Button play=button(new SimpleDateFormat("dd MMM HH:mm",Locale.forLanguageTag(data.locale())).format(new Date(file.lastModified()))+" · "+l("ప్లే","चलाएँ","Play"),GREEN);
                play.setOnClickListener(v->{
                    try{if(player!=null)player.release();player=new MediaPlayer();player.setDataSource(file.getAbsolutePath());player.prepare();player.start();}
                    catch(Exception e){Toast.makeText(this,l("రికార్డింగ్ ప్లే కాలేదు.","रिकॉर्डिंग नहीं चली।","Unable to play clip"),Toast.LENGTH_SHORT).show();}
                });add(list,play,-2);
            }
        }
        Button back=button(l("సన్నిధికి వెళ్ళండి","सन्निधि पर लौटें","Back to Sannidhi"),GREEN);back.setOnClickListener(v->{releasePlayer();buildLauncher();home(true);});add(list,back,-2);
    }
    private void releasePlayer(){if(player!=null){try{player.release();}catch(Exception ignored){}player=null;}}

    private LinearLayout settingsLayout(String title){
        inSettingsDetail=true;ScrollView scroller=new ScrollView(this);scroller.setFillViewport(true);scroller.setBackground(new FloralWallpaper(palette,true));
        LinearLayout list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);list.setPadding(dp(20),dp(18),dp(20),dp(25));
        scroller.addView(list);setContentView(scroller);
        systemChrome(palette.lightChrome?palette.settings:palette.home,palette.lightChrome);
        add(list,text(title,25,GREEN,true),-2);
        return list;
    }
    private EditText field(LinearLayout list,String label,String value,int type){
        TextView title=text(label,15,GREEN,true);title.setGravity(Gravity.START);add(list,title,-2);
        EditText input=new EditText(this);input.setText(value);input.setTextSize(18);input.setTextColor(palette.ink);input.setSingleLine(true);
        input.setInputType(type);input.setPadding(dp(12),dp(12),dp(12),dp(12));input.setBackground(glass(palette.field,16,false));add(list,input,-2);
        return input;
    }
    private void section(LinearLayout list,String label){
        TextView t=text(label,21,GREEN,true);t.setGravity(Gravity.START);add(list,t,-2);
    }
    private String historyEvent(String event){switch(event){
        case "opened":return l("తెరిచారు","खोला",event);
        case "failed":return l("కుదరలేదు","नहीं हुआ",event);
        case "requested":return l("కాల్ చేశారు","कॉल की",event);
        case "photo saved":return l("ఫోటో సేవ్","फ़ोटो सेव",event);
        case "play request":return l("ప్లే చేయమన్నారు","चलाने का अनुरोध",event);
        case "play search":return l("ప్లే కోసం వెతికారు","चलाने के लिए खोजा",event);
        case "video play request":return l("వీడియో ప్లే","वीडियो चलाने का अनुरोध",event);
        case "saved video opened":return l("సేవ్ చేసిన వీడియో తెరిచారు","सेव किया वीडियो खोला",event);
        case "YouTube search":return l("యూట్యూబ్‌లో వెతికారు","यूट्यूब पर खोजा",event);
        case "search opened":return l("వెతికారు","खोज खोली",event);
        case "music app opened":return l("పాటల యాప్ తెరిచారు","गाने का ऐप खोला",event);
        case "playback control":return l("పాట మార్చారు","गाना बदला",event);
        case "playback control request":return l("పాట మార్చమన్నారు","गाना बदलने का अनुरोध",event);
        case "SMS draft opened":return l("మెసేజ్ సిద్ధం","मैसेज तैयार",event);
        case "WhatsApp draft opened":return l("వాట్సాప్ మెసేజ్ సిద్ధం","व्हाट्सऐप मैसेज तैयार",event);
        case "alarm request":return l("అలారం","अलार्म",event);
        case "alarm dismissal request":return l("అలారం ఆపమని పంపారు","अलार्म हटाने का अनुरोध",event);
        case "alarm snooze request":return l("అలారం వాయిదా వేయమని పంపారు","अलार्म स्नूज़ का अनुरोध",event);
        case "timer dismissal request":return l("టైమర్ ఆపమని పంపారు","टाइमर हटाने का अनुरोध",event);
        case "timer request":return l("టైమర్","टाइमर",event);
        case "suspected scam warning":return l("మోసపు మెసేజ్ హెచ్చరిక","संदिग्ध मैसेज चेतावनी",event);
        case "manual safety scan":return l("మెసేజెస్ చెక్","मैसेज जाँच",event);
        case "sample warning":return l("హెచ్చరిక పరీక్ష","चेतावनी जाँच",event);
        case "flashlight":return l("టార్చ్","टॉर्च",event);
        case "media volume":return l("సౌండ్","आवाज़",event);
        case "dose reported":return l("మందు వేసుకున్నట్టు నమోదు","दवा ली गई",event);
        case "reminder scheduled":return l("గుర్తు పెట్టారు","याद लगाई",event);
        case "reminder shown":return l("గుర్తు చూపించారు","याद दिलाई",event);
        case "recording saved":return l("రికార్డింగ్ సేవ్","रिकॉर्डिंग सेव",event);
        case "daily reminder":return l("రోజువారీ గుర్తు","रोज़ की याद",event);
        case "daily routine saved":return l("రోజువారీ పని సేవ్","रोज़ का काम सेव",event);
        case "routine opened":return l("రోజువారీ పని తెరిచారు","रोज़ का काम खोला",event);
        default:return l("పని","काम",event);}}
    private String historyLabel(String value){switch(value){
        case "BP tablet":return l("బీపీ మాత్ర","बीपी की गोली",value);
        case "Audio clip":return l("రికార్డింగ్","रिकॉर्डिंग",value);
        case "Sannidhi photo":return l("సన్నిధి ఫోటో","सन्निधि फ़ोटो",value);
        case "Scheduled reminder":return l("గుర్తు","याद",value);
        case "Demo only":return l("పరీక్ష","जाँच",value);
        case "camera":return l("కెమెరా","कैमरा",value);
        case "photos":return l("ఫోటోలు","फ़ोटो",value);
        case "call history":return l("కాల్ వివరాలు","कॉल हिस्ट्री",value);
        case "alarms":return l("అలారాలు","अलार्म",value);
        case "timers":return l("టైమర్లు","टाइमर",value);
        case "on":return l("ఆన్","चालू",value);
        case "off":return l("ఆఫ్","बंद",value);
        case "up":return l("పెంచారు","बढ़ाया",value);
        case "down":return l("తగ్గించారు","घटाया",value);
        case "play":return l("ప్లే","चलाएँ",value);
        case "pause":return l("ఆపారు","रोका",value);
        case "next":return l("తర్వాతి పాట","अगला गाना",value);
        case "previous":return l("ముందటి పాట","पिछला गाना",value);
        default:if(value.startsWith("com.")||value.startsWith("org.")||value.startsWith("us."))return packageLabel(value);return value;}}
    private void showHistory(boolean messages){
        cancelRecognition();stopSpeech();settings=true;
        LinearLayout list=settingsLayout(messages?l("మెసేజెస్ & హెచ్చరికలు","मैसेज और चेतावनी","Messages & warnings"):l("పనుల వివరాలు","काम का हिसाब","Activity history"));
        add(list,text(messages?l("సన్నిధి మెసేజ్ వివరాలు, హెచ్చరికలు మాత్రమే. అసలు మెసేజెస్, ఓటీపీలు సేవ్ చేయము.","सन्निधि के मैसेज और चेतावनी ही दिखते हैं। निजी मैसेज और OTP सेव नहीं होते।","Only Sannidhi drafts and safety warnings; private messages and OTPs are not stored."):l("ఇటీవల చేసిన పనులు · కొత్తవి ముందు","हाल के काम · नए पहले","Recent actions · newest first"),14,GREEN,false),-2);
        org.json.JSONArray events=data.events();int count=0;
        for(int i=0;i<events.length();i++){
            org.json.JSONObject e=events.optJSONObject(i);if(e==null)continue;
            String category=e.optString("category");
            if(messages&&!category.equals("messages")&&!category.equals("safety"))continue;
            count++;
            LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(14),dp(8),dp(14),dp(8));card.setBackground(glass(palette.card,22,false));
            TextView title=text(historyEvent(e.optString("event"))+" · "+historyLabel(e.optString("label")),17,GREEN,true);title.setGravity(Gravity.START);add(card,title,-2);
            TextView date=text(new SimpleDateFormat("d MMM · h:mm a",Locale.forLanguageTag(data.locale())).format(new Date(e.optLong("time"))),13,GREEN,false);date.setGravity(Gravity.START);add(card,date,-2);add(list,card,-2);
        }
        if(count==0)add(list,text(l("ఇంకా పనులు లేవు.","अभी कुछ नहीं है।","Nothing here yet."),20,GREEN,false),-2);
        Button back=button(l("సెట్టింగ్స్‌కి వెళ్ళండి","सेटिंग पर लौटें","Back to settings"),GREEN);back.setOnClickListener(v->returnToSettings());add(list,back,54);
    }
    private void toast(String msg){Toast.makeText(this,msg,Toast.LENGTH_LONG).show();}
    private Button actionButton(LinearLayout list,String title,Runnable action,int color){
        Button b=button(title,color);b.setOnClickListener(v->action.run());add(list,b,-2);return b;
    }
    private void requestNotificationAccess(){
        new AlertDialog.Builder(this).setTitle(l("నోటిఫికేషన్ అనుమతి","सूचना की अनुमति","Notification access"))
            .setMessage(l("పాటలు, మీరు ఎంచుకున్న యాప్స్ సమాచారం, భద్రత కోసం ఫోన్ అనుమతి కావాలి. అసలు మెసేజెస్ సేవ్ చేయము.","गाने, चुने हुए ऐप की सूचना और सुरक्षा के लिए फ़ोन की अनुमति चाहिए। निजी मैसेज सेव नहीं होते।","Android grants notification access for media controls, selected routine apps and safety checks. Private notification text is not stored."))
            .setNegativeButton(l("వద్దు","रद्द करें","Cancel"),null)
            .setPositiveButton(l("సెట్టింగ్స్ తెరువు","सेटिंग खोलें","Open settings"),(d,w)->{try{startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));}catch(Exception e){toast(l("ఫోన్ సెట్టింగ్స్ చూడండి.","फ़ोन सेटिंग देखें।","Open Android notification access settings."));}}).show();
    }
    private void reminderPermissions(){
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},NOTIFY);
        else toast(l("గుర్తుల కోసం నోటిఫికేషన్ అనుమతి ఉంది.","याद दिलाने की सूचना की अनुमति है।","Reminder notifications are allowed."));
    }
    private void exactTimePermission(){
        if(Build.VERSION.SDK_INT>=31&&!RoutineReceiver.exact(this)){
            try{startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));}
            catch(Exception e){toast(l("ఫోన్ సెట్టింగ్స్‌లో అలారం అనుమతి ఇవ్వండి.","फ़ोन सेटिंग में अलार्म की अनुमति दें।","Allow alarms in Android Settings."));}
        }else{RoutineReceiver.reschedule(this);toast(l("సమయానికి గుర్తు పెట్టొచ్చు.","समय पर याद दिला सकते हैं।","Precise scheduling is available."));}
    }
    private String packageLabel(String pkg){
        if(pkg.isEmpty())return l("యాప్ లేదు","कोई ऐप नहीं","No app");
        VoiceRouter.Item item=appFor(pkg);if(item!=null)return appLabel(item);
        return AppAliases.regionalLabel(pkg,pkg,data.language());
    }
    private void addRoutineFromVoice(VoiceRouter.Command c){
        String[] parts=c.message.split("\\|",-1);String pkg=parts.length>0?parts[0]:"",type=parts.length>1?parts[1]:"event";
        String title=type.equals("class")?l("క్లాస్","क्लास","Class"):type.equals("medicine")?l("మందుల గుర్తు","दवा की याद","Medicine reminder"):l("రోజువారీ పని","रोज़ का काम","Daily activity");
        if(!pkg.isEmpty())title=packageLabel(pkg)+" "+title;
        RoutineStore.Routine r=new RoutineStore.Routine(UUID.randomUUID().toString(),title,c.target,pkg,"","",true);
        // A time with no explicit app opens the small setup form, rather than guessing.
        if(c.target.isEmpty()||(!type.equals("medicine")&&(pkg.isEmpty()||appFor(pkg)==null))){home(false);editRoutine(r,()->{buildLauncher();home(true);});return;}
        for(RoutineStore.Routine known:new RoutineStore(this).all())if(known.enabled&&known.pkg.equals(pkg)&&known.time.equals(c.target)&&known.title.equals(title)&&known.keyword.isEmpty()){
            feedback(l("ఈ గుర్తు ఇప్పటికే ఉంది.","यह याद पहले से लगी है।","This daily reminder is already set."));return;
        }
        if(saveRoutine(r)){
            String words=l("ప్రతి రోజు "+r.time+"కి గుర్తు చేస్తా.","हर दिन "+r.time+" पर याद दिलाऊँगी।","I'll remind you every day at "+r.time+".");
            if(!pkg.isEmpty()&&!GuardianService.available())words+=" "+l("యాప్ సమాచారం కోసం సెట్టింగ్స్‌లో నోటిఫికేషన్ అనుమతి ఇవ్వండి.","ऐप की सूचना देखने के लिए सेटिंग में अनुमति दें।","Allow notification access in Settings to check that app.");
            if(!RoutineReceiver.exact(this))words+=" "+l("సరిగ్గా సమయానికి గుర్తు కోసం అలారం అనుమతి ఇవ్వండి.","ठीक समय के लिए अलार्म अनुमति दें।","Enable exact alarms for precise timing.");
            feedback(words);
            if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)ui.postDelayed(()->{if(foreground&&!settings)reminderPermissions();},3000);
        }
    }
    private boolean saveRoutine(RoutineStore.Routine r){
        RoutineStore store=new RoutineStore(this);
        if(!r.valid()||!RoutineRules.validLink(r.link)||!store.save(r)){toast(l("గుర్తు సేవ్ కాలేదు. వివరాలు చూడండి.","याद सेव नहीं हुई। जानकारी जाँचें।","Could not save reminder. Check details."));return false;}
        RoutineReceiver.schedule(this,r);data.log("routine","daily routine saved",r.title);
        return true;
    }
    private void editRoutine(RoutineStore.Routine old,Runnable after){
        boolean existing=new RoutineStore(this).get(old.id)!=null;
        LinearLayout list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);list.setPadding(dp(17),dp(10),dp(17),dp(16));
        ScrollView scroller=new ScrollView(this);scroller.addView(list);
        EditText title=field(list,l("పని పేరు","काम का नाम","Activity name"),old.title,android.text.InputType.TYPE_CLASS_TEXT);
        final String[] time={old.time.isEmpty()?"08:00":old.time};
        Button times=button(l("ప్రతి రోజు: ","हर दिन: ","Every day: ")+time[0],GOLD);
        times.setOnClickListener(v->{String[] t=time[0].split(":");new TimePickerDialog(this,(picker,h,m)->{time[0]=String.format(Locale.ROOT,"%02d:%02d",h,m);times.setText(l("ప్రతి రోజు: ","हर दिन: ","Every day: ")+time[0]);},Integer.parseInt(t[0]),Integer.parseInt(t[1]),true).show();});add(list,times,54);
        List<String> ids=new ArrayList<>();ids.add("");List<String> labels=new ArrayList<>();labels.add(packageLabel(""));
        for(VoiceRouter.Item item:apps)if(!ids.contains(item.id)){ids.add(item.id);labels.add(appLabel(item));}
        if(!old.pkg.isEmpty()&&!ids.contains(old.pkg)){ids.add(old.pkg);labels.add(packageLabel(old.pkg));}
        Spinner app=spinner(labels);app.setSelection(Math.max(0,ids.indexOf(old.pkg)));
        add(list,text(l("ఏ యాప్ చూడాలి?","किस ऐप की सूचना देखें?","Which app to check?"),15,GREEN,true),-2);add(list,app,52);
        EditText keyword=field(list,l("గ్రూప్ / క్లాస్ పేరు (ఐచ్ఛికం)","ग्रुप / क्लास का नाम (वैकल्पिक)","Group / class name (optional)"),old.keyword,android.text.InputType.TYPE_CLASS_TEXT);
        EditText link=field(list,l("క్లాస్ లింక్ (ఐచ్ఛికం)","क्लास का लिंक (वैकल्पिक)","Class link (optional)"),old.link,android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);
        add(list,text(l("ఆ యాప్ నోటిఫికేషన్‌లో ఈ పేరు కనిపిస్తేనే సమాచారం వచ్చినట్టు చెబుతుంది. లింక్ ఇస్తే నేరుగా తెరుస్తుంది.","चुना हुआ नाम सूचना में मिले, तभी अपडेट बताएगी। लिंक देने पर सीधे खोलेगी।","If a group name is entered, only matching notifications count. A saved HTTPS link opens directly."),13,GREEN,false),-2);
        Switch enabled=new Switch(this);enabled.setText(l("ప్రతి రోజు గుర్తు","हर दिन याद","Daily reminder"));enabled.setChecked(old.enabled);enabled.setTextColor(palette.ink);add(list,enabled,-2);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle(existing?l("పని మార్చండి","काम बदलें","Edit routine"):l("కొత్త రోజువారీ పని","नया रोज़ का काम","New daily routine")).setView(scroller)
            .setNegativeButton(l("వద్దు","रद्द करें","Cancel"),null).setPositiveButton(l("సేవ్","सेव करें","Save"),null).create();
        dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String name=title.getText().toString().trim(),url=link.getText().toString().trim(),pkg=ids.get(app.getSelectedItemPosition()),term=keyword.getText().toString().trim();
            if(name.isEmpty()){title.setError(l("పేరు రాయండి","नाम लिखें","Enter a name"));return;}
            if(!RoutineRules.validLink(url)){link.setError(l("https:// లింక్ ఇవ్వండి","https:// लिंक दें","Enter an HTTPS link"));return;}
            RoutineStore.Routine r=new RoutineStore.Routine(old.id,name,time[0],pkg,term,url,enabled.isChecked());
            if(old.pkg.equals(pkg)&&old.keyword.equals(term))r.lastUpdate=old.lastUpdate;
            if(old.time.equals(r.time)){r.lastDue=old.lastDue;r.lastSpoken=old.lastSpoken;}
            if(saveRoutine(r)){dialog.dismiss();after.run();if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)reminderPermissions();}
        }));dialog.show();
    }
    private LinearLayout card(LinearLayout parent){
        LinearLayout p=new LinearLayout(this);p.setOrientation(LinearLayout.VERTICAL);p.setPadding(dp(17),dp(12),dp(17),dp(14));p.setBackground(glass(palette.card,23,false));p.setElevation(dp(1));add(parent,p,-2);return p;
    }
    private Spinner spinner(List<String> labels){
        Spinner sp=new Spinner(this);sp.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,labels));return sp;
    }
    private Switch toggle(LinearLayout list,String label,boolean checked){Switch sw=new Switch(this);sw.setText(label);sw.setTextColor(palette.ink);sw.setTextSize(16);sw.setChecked(checked);add(list,sw,-2);return sw;}
    private LinearLayout expandable(LinearLayout list,String label){
        LinearLayout content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);
        Button toggle=actionButton(list,label+"  ▾",()->{},GREEN);toggle.setOnClickListener(v->{boolean show=content.getVisibility()!=View.VISIBLE;content.setVisibility(show?View.VISIBLE:View.GONE);toggle.setText(label+(show?"  ▴":"  ▾"));});
        add(list,content,-2);content.setVisibility(View.GONE);return content;
    }
    private void drawRoutines(LinearLayout list,boolean editing){
        list.removeAllViews();RoutineStore store=new RoutineStore(this);List<RoutineStore.Routine> rows=store.all();
        if(rows.isEmpty())add(list,text(l("ఇంకా రోజువారీ పనులు లేవు.","अभी रोज़ के काम नहीं हैं।","No daily routines yet."),17,GREEN,false),-2);
        for(RoutineStore.Routine r:rows){
            LinearLayout c=card(list);add(c,text(r.title+" · "+r.time,20,GREEN,true),-2);
            String details=packageLabel(r.pkg)+(r.enabled?"":l(" · ఆపారు"," · बंद"," · Disabled"));
            if(!r.keyword.isEmpty())details+=" · "+r.keyword;add(c,text(details,14,GREEN,false),-2);
            if(!editing&&r.enabled)add(c,text(RoutineReceiver.message(this,r),15,GREEN,false),-2);
            if(!r.pkg.isEmpty()||!r.link.isEmpty())actionButton(c,l("ఇప్పుడు తెరువు","अभी खोलें","Open now"),()->openRoutine(r),GOLD);
            if(editing){
                actionButton(c,l("మార్చండి","बदलें","Edit"),()->editRoutine(r,()->drawRoutines(list,true)),GREEN);
                actionButton(c,l("తీసేయండి","हटाएँ","Remove"),()->new AlertDialog.Builder(this).setTitle(l("ఈ గుర్తు తీసేయాలా?","यह याद हटाएँ?","Remove this reminder?")).setNegativeButton(l("వద్దు","रद्द करें","Cancel"),null).setPositiveButton(l("తీసేయి","हटाएँ","Remove"),(d,w)->{if(store.remove(r.id)){RoutineReceiver.cancel(this,r);getSystemService(NotificationManager.class).cancel("routine:"+r.id,r.token());drawRoutines(list,true);}}).show(),GREEN);
            }
        }
        if(editing)actionButton(list,l("+ కొత్త పని","+ नया काम","+ Add daily routine"),()->editRoutine(new RoutineStore.Routine(UUID.randomUUID().toString(),"","08:00","","","",true),()->drawRoutines(list,true)),GOLD);
    }
    private void showRoutines(){
        cancelRecognition();stopSpeech();settings=true;LinearLayout list=settingsLayout(l("రోజువారీ పనులు","रोज़ के काम","Daily routines"));
        LinearLayout rows=new LinearLayout(this);rows.setOrientation(LinearLayout.VERTICAL);add(list,rows,-2);drawRoutines(rows,false);
        actionButton(list,l("సెట్టింగ్స్","सेटिंग्स","Settings"),this::showSettings,GREEN);
        actionButton(list,l("ఇంటికి","होम","Home"),()->{buildLauncher();home(false);},GREEN);
    }
    private void openRoutine(RoutineStore.Routine r){
        if(!r.link.isEmpty()&&RoutineRules.validLink(r.link)){
            try{Intent view=new Intent(Intent.ACTION_VIEW,Uri.parse(r.link));if(settings)buildLauncher();home(false);startActivity(view);data.log("routine","routine opened",r.title);return;}catch(Exception ignored){}
        }
        if(!r.pkg.isEmpty()){if(settings)buildLauncher();openInstalled(r.pkg);return;}
        if(settings)buildLauncher();feedback(l("ఈ పనికి యాప్ లేదా లింక్ ఇవ్వలేదు.","इस काम के लिए ऐप या लिंक नहीं दिया है।","No app or link is saved for this routine."));
    }
    private void openDailyClass(){
        List<RoutineStore.Routine> choices=new ArrayList<>(),due=new ArrayList<>();long now=System.currentTimeMillis();
        for(RoutineStore.Routine r:new RoutineStore(this).all())if(r.enabled&&(!r.pkg.isEmpty()||!r.link.isEmpty())){
            choices.add(r);if(RoutineRules.today(now,r.lastDue,TimeZone.getDefault())&&now-r.lastDue<2*60*60*1000L)due.add(r);
        }
        if(due.size()==1)openRoutine(due.get(0));else if(choices.size()==1)openRoutine(choices.get(0));else showRoutines();
    }
    private void drawFavorites(LinearLayout list){
        list.removeAllViews();
        try{
            org.json.JSONObject saved=new org.json.JSONObject(data.get("favorite_videos","{}"));
            Iterator<String> keys=saved.keys();while(keys.hasNext()){
                String key=keys.next();LinearLayout c=card(list);add(c,text(key,18,GREEN,true),-2);
                actionButton(c,l("తీసేయి","हटाएँ","Remove"),()->{saved.remove(key);data.set("favorite_videos",saved.toString());drawFavorites(list);},GREEN);
            }
        }catch(Exception ignored){}
        actionButton(list,l("+ వీడియో పేరు, లింక్","+ वीडियो का नाम और लिंक","+ Save video name and link"),()->{
            LinearLayout form=new LinearLayout(this);form.setOrientation(LinearLayout.VERTICAL);form.setPadding(dp(18),dp(8),dp(18),dp(14));
            EditText name=field(form,l("చెప్పే వీడియో పేరు","बोलने वाला वीडियो नाम","Spoken video title"),"",android.text.InputType.TYPE_CLASS_TEXT);
            EditText link=field(form,l("యూట్యూబ్ లింక్","यूट्यूब लिंक","YouTube link"),"",android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);
            AlertDialog d=new AlertDialog.Builder(this).setTitle(l("వీడియో సేవ్","वीडियो सेव करें","Save video")).setView(form).setNegativeButton(l("వద్దు","रद्द करें","Cancel"),null).setPositiveButton(l("సేవ్","सेव करें","Save"),null).create();
            d.setOnShowListener(v->d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b->{
                String label=VoiceRouter.norm(name.getText().toString()),id=RoutineRules.videoId(link.getText().toString().trim());
                if(label.isEmpty()){name.setError(l("పేరు ఇవ్వండి","नाम दें","Enter title"));return;}
                if(id.isEmpty()){link.setError(l("వీడియో లింక్ ఇవ్వండి","वीडियो का लिंक दें","Use a valid YouTube video link"));return;}
                try{org.json.JSONObject saved=new org.json.JSONObject(data.get("favorite_videos","{}"));saved.put(label,id);data.set("favorite_videos",saved.toString());d.dismiss();drawFavorites(list);}
                catch(Exception e){toast(l("సేవ్ కాలేదు.","सेव नहीं हुआ।","Could not save."));}
            }));d.show();
        },GOLD);
    }
    private static final class MemberInputs{
        final String id;final EditText nickname,phone;MemberInputs(String id,EditText n,EditText p){this.id=id;nickname=n;phone=p;}
    }
    private void addMemberCard(LinearLayout parent,String id,List<MemberInputs> members){
        LinearLayout c=card(parent);
        EditText n=field(c,l("ముద్దుపేరు","घर का नाम","Nickname"),data.name(id),android.text.InputType.TYPE_CLASS_TEXT);
        EditText p=field(c,l("ఫోన్ నంబర్","फ़ोन नंबर","Phone number"),data.get("phone_"+id,""),android.text.InputType.TYPE_CLASS_PHONE);
        MemberInputs input=new MemberInputs(id,n,p);members.add(input);
        actionButton(c,l("తీసేయి","हटाएँ","Remove"),()->{members.remove(input);parent.removeView(c);},GREEN);
    }
    // A calm single-level category menu; detail screens are kept alive while
    // navigating so unsaved edits are not discarded between categories.
    private LinearLayout makeSettingsPanel(LinearLayout parent,String icon,String title,String subtitle){
        LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(82));row.setPadding(dp(13),dp(12),dp(13),dp(12));row.setBackground(glass(palette.card,23,false));row.setElevation(dp(2));
        TextView glyph=text(icon,24,GREEN,true);glyph.setTextColor(palette.accentInk);glyph.setBackground(glass(palette.accent,16,true));row.addView(glyph,new LinearLayout.LayoutParams(dp(48),dp(48)));
        LinearLayout labels=new LinearLayout(this);labels.setOrientation(LinearLayout.VERTICAL);labels.setPadding(dp(9),0,dp(5),0);
        TextView headline=text(title,19,GREEN,true);headline.setGravity(Gravity.START);headline.setPadding(0,0,0,0);labels.addView(headline,new LinearLayout.LayoutParams(-1,-2));
        TextView sub=text(subtitle,14,GREEN,false);sub.setGravity(Gravity.START);sub.setPadding(0,dp(3),0,0);labels.addView(sub,new LinearLayout.LayoutParams(-1,-2));
        row.addView(labels,new LinearLayout.LayoutParams(0,-2,1));TextView chevron=text("›",27,GREEN,true);row.addView(chevron,new LinearLayout.LayoutParams(dp(22),-2));
        row.setFocusable(true);row.setClickable(true);row.setContentDescription(title+". "+subtitle);add(settingsDashboard,row,-2);
        LinearLayout detail=new LinearLayout(this);detail.setOrientation(LinearLayout.VERTICAL);
        actionButton(detail,l("‹ సెట్టింగ్స్","‹ सेटिंग्स","‹ Settings"),()->showSettingsPanel(null),GREEN);
        add(detail,text(title,25,GREEN,true),-2);add(parent,detail,-2);detail.setVisibility(View.GONE);settingsPanels.add(detail);
        row.setOnClickListener(v->showSettingsPanel(detail));return detail;
    }
    private void showSettingsPanel(LinearLayout chosen){
        if(settingsDashboard==null)return;
        View focus=getCurrentFocus();if(focus!=null){((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(focus.getWindowToken(),0);focus.clearFocus();}
        settingsActivePanel=chosen;settingsDashboard.setVisibility(chosen==null?View.VISIBLE:View.GONE);if(chosen==null)settingsDashboard.requestFocus();
        for(LinearLayout panel:settingsPanels)panel.setVisibility(panel==chosen?View.VISIBLE:View.GONE);
        if(settingsScroll!=null)settingsScroll.post(()->settingsScroll.scrollTo(0,0));
    }
    private void returnToSettings(){
        if(settingsShellView!=null){settings=true;setContentView(settingsShellView);inSettingsDetail=false;systemChrome(palette.lightChrome?palette.settings:palette.home,palette.lightChrome);}
        else showSettings();
    }
    private void showSettings(){
        if(recorder!=null)finishRecording(true);
        serviceGeneration++;cancelRecordStart();cancelRecognition();stopSpeech();releasePlayer();settings=true;
        LinearLayout shell=new LinearLayout(this);shell.setOrientation(LinearLayout.VERTICAL);shell.setBackground(new FloralWallpaper(palette,true));
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);LinearLayout list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);list.setPadding(dp(18),dp(12),dp(18),dp(15));scroll.addView(list);
        shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout footer=new LinearLayout(this);footer.setOrientation(LinearLayout.VERTICAL);footer.setPadding(dp(18),dp(6),dp(18),dp(8));footer.setBackground(glass(palette.footer,24,false));footer.setElevation(dp(6));shell.addView(footer,new LinearLayout.LayoutParams(-1,-2));setContentView(shell);
        systemChrome(palette.lightChrome?palette.settings:palette.home,palette.lightChrome);
        settingsShellView=shell;settingsScroll=scroll;settingsPanels.clear();settingsActivePanel=null;inSettingsDetail=false;
        settingsDashboard=new LinearLayout(this);settingsDashboard.setOrientation(LinearLayout.VERTICAL);settingsDashboard.setFocusableInTouchMode(true);add(list,settingsDashboard,-2);
        add(settingsDashboard,text(l("సెట్టింగ్స్","सेटिंग्स","Settings"),32,GREEN,true),-2);
        TextView intro=text(l("ఏది మార్చాలో ఎంచుకోండి.","जो बदलना है, चुनिए।","Choose what you want to change."),16,GREEN,false);add(settingsDashboard,intro,-2);
        LinearLayout profile=makeSettingsPanel(list,"◉",l("నా వివరాలు, రూపం","मेरी जानकारी, रूप","Personal & appearance"),l("పేరు, భాష, రంగులు","नाम, भाषा, रंग","Name, language, theme"));
        LinearLayout basic=card(profile);EditText elder=field(basic,l("హోమ్‌లో పేరు","होम पर नाम","Home name"),data.elder(),android.text.InputType.TYPE_CLASS_TEXT);
        EditText ownNumber=field(basic,l("నా ఫోన్ నంబర్ (ఐచ్ఛికం)","मेरा फ़ोन नंबर (वैकल्पिक)","My phone number (optional)"),data.get("own_number",""),android.text.InputType.TYPE_CLASS_PHONE);
        section(basic,l("భాష","भाषा","Language"));
        Spinner language=spinner(Arrays.asList("తెలుగు","हिन्दी","English"));language.setSelection(data.language().equals("te")?0:data.language().equals("hi")?1:2);add(basic,language,52);
        add(basic,text(l("భాష మార్చాక కింద సేవ్ నొక్కండి.","भाषा बदलकर नीचे सेव करें।","Select a language, then tap Save."),13,GREEN,false),-2);
        section(basic,l("థీమ్","थीम","Theme"));
        Spinner theme=spinner(Arrays.asList(l("డిఫాల్ట్ · పచ్చ, బంగారు","डिफ़ॉल्ट · हरा, सुनहरा","Default · jade & gold"),l("లైట్","लाइट","Light"),l("డార్క్","डार्क","Dark")));
        theme.setSelection(Math.max(0,Arrays.asList(ThemePalette.OPTIONS).indexOf(data.theme())));add(basic,theme,52);
        add(basic,text(l("మార్పులు కింద సేవ్ చేయండి.","बदलाव नीचे सेव करें।","Save below to apply changes."),13,GREEN,false),-2);
        LinearLayout family=makeSettingsPanel(list,"♟",l("కుటుంబ సభ్యులు","परिवार के सदस्य","Family members"),l("ముద్దుపేర్లు, ఫోన్ నంబర్లు","घर के नाम, फ़ोन नंबर","Nicknames and phone numbers"));
        LinearLayout cards=new LinearLayout(this);cards.setOrientation(LinearLayout.VERTICAL);add(family,cards,-2);
        ArrayList<MemberInputs> members=new ArrayList<>();
        for(String id:data.contactIds())addMemberCard(cards,id,members);
        if(members.isEmpty())addMemberCard(cards,"family_"+UUID.randomUUID(),members);
        actionButton(family,l("+ కొత్త సభ్యుడు","+ नया सदस्य","+ Add member"),()->{addMemberCard(cards,"family_"+UUID.randomUUID(),members);members.get(members.size()-1).nickname.requestFocus();},GOLD);
        LinearLayout routines=makeSettingsPanel(list,"◷",l("రోజువారీ పనులు, క్లాసులు","रोज़ के काम, क्लास","Daily routines & classes"),l("రోజూ గుర్తు చేయండి","हर दिन याद दिलाएँ","Daily reminders and class links"));
        add(routines,text(l("ఒక్కసారి సమయం, యాప్ లేదా క్లాస్ లింక్ సేవ్ చేయండి. ప్రతి రోజు గుర్తు చేస్తుంది.","एक बार समय और ऐप या लिंक सेव करें। हर दिन याद दिलाएगी।","Set the time, app or class link once. Get a reminder every day."),15,GREEN,false),-2);
        LinearLayout routineRows=new LinearLayout(this);routineRows.setOrientation(LinearLayout.VERTICAL);add(routines,routineRows,-2);drawRoutines(routineRows,true);
        actionButton(routines,l("యాప్ సమాచారం & పాటల అనుమతి","ऐप की सूचना और गाने की अनुमति","Allow app updates & media control"),this::requestNotificationAccess,GOLD);
        actionButton(routines,l("గుర్తు నోటిఫికేషన్ అనుమతి","याद दिलाने की अनुमति","Allow reminder notifications"),this::reminderPermissions,GREEN);
        actionButton(routines,l("సమయానికి అలారం అనుమతి","ठीक समय पर अलार्म की अनुमति","Allow precise reminder times"),this::exactTimePermission,GREEN);
        LinearLayout music=makeSettingsPanel(list,"♫",l("పాటలు, వీడియోలు","गाने, वीडियो","Music & videos"),l("పాటల యాప్, ఇష్టమైన వీడియోలు","गाने का ऐप, पसंदीदा वीडियो","Music app and favourite videos"));
        List<String> musicIds=new ArrayList<>();musicIds.add("");musicIds.addAll(musicOptions());
        List<String> musicLabels=new ArrayList<>();musicLabels.add(l("ఆటోమేటిక్","अपने आप","Automatic"));
        for(int i=1;i<musicIds.size();i++)musicLabels.add(packageLabel(musicIds.get(i)));
        Spinner musicProvider=spinner(musicLabels);musicProvider.setSelection(Math.max(0,musicIds.indexOf(data.get("music_provider",""))));add(music,text(l("పాటలు వినే యాప్","गाने का ऐप","Music app"),16,GREEN,true),-2);add(music,musicProvider,52);
        actionButton(music,l("పాట ప్లే చేయడానికి అనుమతి","गाना चलाने की अनुमति","Allow media controls"),this::requestNotificationAccess,GOLD);
        add(music,text(l("కావాల్సిన వీడియో లింక్ ఒక్కసారి సేవ్ చేస్తే, ఆ పేరు చెప్పగానే నేరుగా తెరుస్తుంది.","वीडियो का लिंक एक बार सेव करें। नाम बोलने पर सीधे खुलेगा।","Save a video link once to open the exact video by its spoken title."),14,GREEN,false),-2);
        LinearLayout videos=new LinearLayout(this);videos.setOrientation(LinearLayout.VERTICAL);add(music,videos,-2);drawFavorites(videos);
        LinearLayout ai=makeSettingsPanel(list,"✦",l("సన్నిధి AI & వీడియోలు","सन्निधि AI और वीडियो","AI companion & videos"),l("ఫోన్‌లో ఉచిత AI, వీడియోలు","फ़ोन में मुफ़्त AI, वीडियो","Free on-device AI and video playback"));
        LinearLayout modelCard=card(ai);
        section(modelCard,l("సన్నిధితో మాట్లాడండి","सन्निधि से बात करें","Talk to Sannidhi"));
        add(modelCard,text(l("మీకు సులభమైన భాషలో అడగండి. సన్నిధి తనంతట తానే AI వాడుతుంది. API కీ అవసరం లేదు.","जिस भाषा में आसानी हो, उसमें पूछिए। सन्निधि अपने आप AI इस्तेमाल करती है। API key डालने की ज़रूरत नहीं है।","Ask in your preferred language. Sannidhi picks the AI automatically. No API key is needed."),16,GREEN,false),-2);
        TextView nanoState=text(assistantState(),16,GREEN,true);add(modelCard,nanoState,-2);
        actionButton(modelCard,l("ఫోన్‌లో AI సిద్ధం చేయండి","फ़ोन पर AI तैयार करें","Prepare on-device AI"),()->offerDefaultAssistant(nanoState,null),GOLD);
        Runnable refreshState=new Runnable(){public void run(){if(!isFinishing()&&!isDestroyed()&&settings&&nanoState.isAttachedToWindow()){nanoState.setText(assistantState());ui.postDelayed(this,1500);}}};ui.postDelayed(refreshState,1500);
        add(ai,text(l("గమనిక. Google సెర్చ్, YouTube వీడియోలకు ఇంటర్నెట్ అవసరం. కొన్ని వీడియోలను YouTubeలో ఎంచుకోవాలి. కొన్ని ఫోన్లలో AI కోసం ఒక్కసారి డౌన్‌లోడ్ అవసరం.",
            "ध्यान दें। Google खोज और YouTube वीडियो के लिए इंटरनेट चाहिए। कुछ वीडियो YouTube में चुनने होंगे। कुछ फ़ोन पर AI एक बार डाउनलोड करनी होगी।",
            "Heads up. Google Search and YouTube need internet. Some videos need to be selected in YouTube. Some phones need a one-time AI download."),14,GREEN,false),-2);
        if(NativeServices.configured(this))add(ai,text(l("ఆన్‌లైన్ AI ప్రశ్నలు, వీడియో సెర్చ్ మాటలు Google సేవలకు వెళ్తాయి.",
            "ऑनलाइन AI सवाल और वीडियो खोज के शब्द Google की सेवाओं को भेजे जाते हैं।",
            "Online AI questions and video search terms are sent to Google services."),14,GREEN,false),-2);
        LinearLayout safety=makeSettingsPanel(list,"✚",l("మందులు, భద్రత","दवा, सुरक्षा","Medicine & safety"),l("మందుల గుర్తు, మోసపు మెసేజెస్","दवा की याद, संदिग्ध मैसेज","Medicine reminders and scam alerts"));
        EditText reminder=field(safety,l("మందుల గుర్తు (24 గంటల సమయం)","दवा की याद (24 घंटे का समय)","Medicine reminder (24-hour time)"),data.get("reminder_time","21:00"),android.text.InputType.TYPE_CLASS_DATETIME|android.text.InputType.TYPE_DATETIME_VARIATION_TIME);
        Switch guardian=toggle(safety,l("మోసపు మెసేజెస్ హెచ్చరిక","संदिग्ध मैसेज की चेतावनी","Warn about suspected scams"),data.flag("guardian_enabled",false));
        actionButton(safety,l("నోటిఫికేషన్లు చూడటానికి అనుమతి","सूचना देखने की अनुमति","Allow notification access"),this::requestNotificationAccess,GOLD);
        actionButton(safety,l("హెచ్చరికల అనుమతి","चेतावनी की अनुमति","Allow alerts"),this::reminderPermissions,GREEN);
        LinearLayout logs=makeSettingsPanel(list,"≡",l("పనుల వివరాలు, మెసేజెస్","काम और मैसेज","Activity & messages"),l("హిస్టరీ, రికార్డింగ్స్","हिस्ट्री, रिकॉर्डिंग","History, warnings and recordings"));
        actionButton(logs,l("పనుల వివరాలు","काम का हिसाब","Activity history"),()->showHistory(false),GREEN);
        actionButton(logs,l("మెసేజెస్ & హెచ్చరికలు","मैसेज और चेतावनी","Messages & warnings"),()->showHistory(true),GREEN);
        actionButton(logs,l("రికార్డింగ్స్","रिकॉर्डिंग","Recordings"),this::showRecordings,GREEN);
        LinearLayout advanced=makeSettingsPanel(list,"●",l("వాయిస్, ఫోన్ అనుమతులు","आवाज़, फ़ोन की अनुमति","Voice & phone access"),l("మాట వినడం, అనుమతులు","सुनने की भाषा, अनुमतियाँ","Speech settings, access and tests"));
        boolean wisprAvailable=VoiceService.compatibleWispr(this)!=null;
        add(advanced,text(l("వాయిస్ సేవ","स्पीच सेवा","Voice service"),16,GREEN,true),-2);
        add(advanced,text(wisprAvailable?l("Wispr Flow అందుబాటులో ఉంది. అవసరమైతే ఫోన్ వాయిస్ సేవ వాడతాం.","Wispr Flow उपलब्ध है। ज़रूरत पर फ़ोन की स्पीच सेवा चलेगी।","Wispr Flow is available. Android speech handles fallback automatically."):l("మాట వినడానికి ఫోన్ వాయిస్ సేవ వాడుతున్నాం.","सुनने के लिए फ़ोन की स्पीच सेवा इस्तेमाल होगी।","Listening uses your phone's Android speech service."),14,GREEN,false),-2);
        String[] listenValues={"auto","en-IN","te-IN","hi-IN","regional"};
        Spinner listeningLanguage=spinner(Arrays.asList(l("ఆటో: భాష + ఇంగ్లీష్","अपने आप: भाषा + अंग्रेज़ी","Auto: regional + English"),"English (India)","తెలుగు","हिन्दी",l("ఎంచుకున్న భాష","चुनी भाषा","Selected language")));
        listeningLanguage.setSelection(Math.max(0,Arrays.asList(listenValues).indexOf(data.listeningLanguage())));
        add(advanced,text(l("మాట వినే భాష","सुनने की भाषा","Listening language"),16,GREEN,true),-2);add(advanced,listeningLanguage,52);
        Switch offline=toggle(advanced,l("ఆఫ్‌లైన్‌లో మాత్రమే వినాలి","सिर्फ़ ऑफ़लाइन सुनें","On-device speech only"),data.flag("offline",false));
        Switch interruptVoice=toggle(advanced,l("మాట్లాడితే సన్నిధి ఆగాలి","आप बोलें तो सन्निधि रुके","Interrupt assistant by speaking"),data.flag("interrupt_voice",true));
        actionButton(advanced,l("వాయిస్ వినండి","आवाज़ सुनें","Voice sample"),()->{
            String locale=language.getSelectedItemPosition()==0?"te-IN":language.getSelectedItemPosition()==1?"hi-IN":"en-IN";applyVoice(locale);
            if(ttsReady&&tts!=null&&tts.isLanguageAvailable(Locale.forLanguageTag(locale))>=TextToSpeech.LANG_AVAILABLE)tts.speak(locale.equals("te-IN")?"నమస్కారం! చెప్పండి, ఏం చెయ్యాలి?":locale.equals("hi-IN")?"नमस्ते जी! बताइए, क्या करूँ?":"Hello! Tell me what you need.",TextToSpeech.QUEUE_FLUSH,null,"preview");
            else toast(l("ఈ భాష వాయిస్‌ని ఫోన్ సెట్టింగ్స్‌లో పెట్టండి.","इस भाषा की आवाज़ फ़ोन सेटिंग में जोड़ें।","Install this voice in Android settings."));
        },GOLD);
        actionButton(advanced,l("మాట గుర్తించే ఫోన్ సేవ","फ़ोन की स्पीच पहचान सेवा","Android speech input settings"),()->{try{startActivity(new Intent(Settings.ACTION_VOICE_INPUT_SETTINGS));}catch(Exception e){toast(l("ఫోన్ సెట్టింగ్స్‌లో స్పీచ్ సేవ చూడండి.","फ़ोन सेटिंग में स्पीच सेवा देखें।","Find speech recognition in Android settings."));}},GREEN);
        actionButton(advanced,l("ఫోన్ వాయిస్ సెట్టింగ్స్","फ़ोन की आवाज़ सेटिंग","Android voice settings"),()->{try{startActivity(new Intent("com.android.settings.TTS_SETTINGS"));}catch(Exception e){toast(l("ఫోన్ సెట్టింగ్స్‌లో వాయిస్ చూడండి.","फ़ोन सेटिंग में आवाज़ देखें।","Open Android text-to-speech settings."));}},GREEN);
        actionButton(advanced,l("కాంటాక్ట్స్, కాల్స్ అనుమతి","कॉन्टैक्ट और कॉल की अनुमति","Allow contacts & calls"),()->{
            if(!hasContactsPermission()||checkSelfPermission(Manifest.permission.CALL_PHONE)!=PackageManager.PERMISSION_GRANTED){requestingContacts=true;pendingContactWords=Collections.emptyList();requestPermissions(new String[]{Manifest.permission.READ_CONTACTS,Manifest.permission.CALL_PHONE},CONTACTS_PERMISSION);}
            else toast(l("పర్మిషన్ ఉంది.","अनुमति है।","Permission granted."));
        },GOLD);
        actionButton(family,l("ఫోన్ కాంటాక్ట్‌ని ఎంచుకోండి","फ़ोन से संपर्क चुनें","Choose phone contact"),()->{
            if(!hasContactsPermission()){requestingContacts=true;pendingContactWords=Collections.emptyList();requestPermissions(new String[]{Manifest.permission.READ_CONTACTS},CONTACTS_PERMISSION);return;}
            refreshContacts(()->{if(!settings)return;List<PhoneDirectory.Person> people=phoneDirectory.people();if(people.isEmpty()){toast(l("కాంటాక్ట్స్ లేవు.","कोई संपर्क नहीं मिला।","No contacts found."));return;}
                String[] labels=people.stream().map(p->p.name+" · "+p.label+" · "+p.number).toArray(String[]::new);
                new AlertDialog.Builder(this).setTitle(l("సభ్యుడిని ఎంచుకోండి","सदस्य चुनें","Choose family contact")).setItems(labels,(d,w)->{PhoneDirectory.Person p=people.get(w);addMemberCard(cards,"family_"+UUID.randomUUID(),members);MemberInputs m=members.get(members.size()-1);m.nickname.setText(p.name);m.phone.setText(p.number);}).setNegativeButton(l("వద్దు","रद्द करें","Cancel"),null).show();
            });
        },GREEN);
        actionButton(advanced,l("మైక్ పరీక్ష","माइक जाँच","Test microphone"),()->{buildLauncher();home(true);onOrb();},GREEN);
        actionButton(advanced,l("మోసపు మెసేజ్ పరీక్ష","संदिग्ध मैसेज जाँच","Test a safety warning"),()->{buildLauncher();home(true);data.set("pending_alert",Long.toString(System.currentTimeMillis()));data.log("safety","sample warning","Demo only");checkAlerts();},GREEN);
        actionButton(advanced,l("హోమ్ యాప్ ఎంచుకోండి","होम ऐप चुनें","Choose Android home app"),()->{try{startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));}catch(Exception ignored){}},GREEN);
        add(advanced,text(l("చివరగా విన్న మాట: ","आख़िरी सुनी बात: ","Last heard: ")+(lastHeard.isEmpty()?"—":lastHeard)+"\n"+l("విన్న భాష: ","सुनी भाषा: ","Listening language: ")+lastRecognitionLocale+"\n"+l("వాయిస్ వివరాలు: ","स्पीच जानकारी: ","Speech details: ")+lastRecognizerError+"\n"+l("చివరి మందు: ","आख़िरी दवा: ","Last dose: ")+data.get("last_dose","—")+"\n"+l("తర్వాతి గుర్తు: ","अगली याद: ","Next reminder: ")+data.get("next_reminder","—"),14,GREEN,false),-2);
        actionButton(settingsDashboard,l("సేవ్ చేయకుండా వెళ్ళండి","बिना सेव किए लौटें","Return without saving"),()->{applyVoice();buildLauncher();home(false);},GREEN);
        Button save=button(l("సేవ్ చేయండి","सेव करें","Save changes"),GREEN);
        save.setOnClickListener(v->{
            String name=elder.getText().toString().trim(),proposed=reminder.getText().toString().trim();
            if(name.isEmpty()){showSettingsPanel(profile);elder.setError(l("పేరు ఇవ్వండి","नाम लिखें","Enter a name"));elder.requestFocus();return;}
            if(!proposed.matches("([01][0-9]|2[0-3]):[0-5][0-9]")){showSettingsPanel(safety);reminder.setError(l("21:00 లాగా ఇవ్వండి","21:00 की तरह लिखें","Use HH:mm, e.g. 21:00"));reminder.requestFocus();return;}
            String ownRaw=ownNumber.getText().toString().trim(),ownClean=PhoneDirectory.cleanNumber(ownRaw);
            if(!ownRaw.isEmpty()&&ownClean.isEmpty()){showSettingsPanel(profile);ownNumber.setError(l("సరైన నంబర్ ఇవ్వండి","सही नंबर दें","Enter a valid number"));ownNumber.requestFocus();return;}
            Map<String,String> values=new LinkedHashMap<>();Map<String,Boolean> flags=new LinkedHashMap<>();
            values.put("own_number",ownClean);
            String selectedTheme=ThemePalette.OPTIONS[theme.getSelectedItemPosition()];boolean themeChanged=!selectedTheme.equals(data.theme());values.put("theme",selectedTheme);
            values.put("elder",name);values.put("language",language.getSelectedItemPosition()==0?"te":language.getSelectedItemPosition()==1?"hi":"en");
            values.put("listen_language",listenValues[listeningLanguage.getSelectedItemPosition()]);values.put("music_provider",musicIds.get(musicProvider.getSelectedItemPosition()));values.put("reminder_time",proposed);
            ArrayList<String> savedIds=new ArrayList<>();
            for(MemberInputs m:members){String nickname=m.nickname.getText().toString().trim(),phone=m.phone.getText().toString().trim();
                if(nickname.isEmpty()&&phone.isEmpty())continue;
                if(nickname.isEmpty()){showSettingsPanel(family);m.nickname.setError(l("పేరు ఇవ్వండి","नाम दें","Enter nickname"));m.nickname.requestFocus();return;}
                if(!phone.isEmpty()&&!phone.replaceAll("[^+0-9]","").matches("\\+?[0-9]{7,15}")){showSettingsPanel(family);m.phone.setError(l("సరైన నంబర్ ఇవ్వండి","सही नंबर दें","Enter a valid number"));m.phone.requestFocus();return;}
                values.put("name_"+m.id,nickname);values.put("phone_"+m.id,phone);values.put("alias_"+m.id,data.get("alias_"+m.id,""));savedIds.add(m.id);
            }
            flags.put("flow_input",false);flags.put("interrupt_voice",interruptVoice.isChecked());flags.put("offline",offline.isChecked());flags.put("system_voice",false);flags.put("guardian_enabled",guardian.isChecked());
            if(!data.saveSettings(values,flags,savedIds)){toast(l("సేవ్ కాలేదు.","सेव नहीं हुआ।","Could not save."));return;}
            ((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(elder.getWindowToken(),0);
            lastSuccessfulSpeechLocale="";retryDetectedLocale="";data.set("last_successful_speech_locale","");NativeNotifications.setup(this);toast(l("సేవ్ అయింది.","सेव हो गया।","Saved."));if(themeChanged){recreate();return;}applyVoice();buildLauncher();home(true);
        });add(footer,save,54);showSettingsPanel(null);
    }
    private String appNames(){
        StringBuilder s=new StringBuilder();
        for(VoiceRouter.Item app:apps){
            if(s.length()>1000){s.append("…");break;}
            if(s.length()>0)s.append(", ");s.append(app.label);
        }
        return s.toString();
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results){
        super.onRequestPermissionsResult(code,permissions,results);
        boolean allowed=results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED;
        if(code==MIC){
            requestingMic=false;
            if(allowed){ui.postDelayed(()->{if(foreground&&!settings)startRecognition();},300);}
            else{home(false);status(l("మైక్ పర్మిషన్ ఇవ్వలేదు.","माइक की अनुमति नहीं दी गई।","Microphone permission denied. Enable it in Android settings."));}
        }else if(code==CONTACTS_PERMISSION){
            requestingContacts=false;List<String> words=new ArrayList<>(pendingContactWords);float[] scores=pendingContactConfidence;
            pendingContactWords=Collections.emptyList();pendingContactConfidence=null;
            boolean callContext=!words.isEmpty()&&SystemClock.elapsedRealtime()-contactsRequestAt<45000;
            if(hasContactsPermission()){
                refreshContacts(()->{
                    if(callContext){
                        ui.postDelayed(()->{if(foreground&&!settings&&page.equals("contact_permission"))handleResults(words,scores);},250);
                    }else if(settings){toast(l("కాంటాక్ట్స్ అనుమతి ఉంది.","कॉन्टैक्ट की अनुमति मिल गई।","Contacts connected."));}
                });
            }else if(callContext&&foreground){feedback(l("కాంటాక్ట్స్ పర్మిషన్ ఇవ్వాలి.","कॉन्टैक्ट्स की अनुमति चाहिए।","Contact permission is needed."));}
            else toast(l("కాంటాక్ట్స్ అనుమతి ఇవ్వలేదు.","कॉन्टैक्ट की अनुमति नहीं मिली।","Contacts permission not granted."));
        }else if(code==OWN_NUMBER_PERMISSION){
            boolean recent=requestingOwnNumber&&SystemClock.elapsedRealtime()-ownNumberRequestedAt<45000;
            requestingOwnNumber=false;
            if(recent)ui.postDelayed(()->{if(foreground&&!settings&&page.equals("number_permission")){
                if(allowed)readOwnNumber();else ownNumberUnavailable();
            }},300);
        }else if(code==PHOTO_PERMISSION){
            requestingPhoto=false;String facing=pendingPhoto;pendingPhoto="";
            if(allowed)ui.postDelayed(()->{if(foreground&&!settings&&page.equals("photo_permission"))takePhoto(facing);},300);
            else if(foreground)feedback(l("ఫోటో కోసం కెమెరా పర్మిషన్ కావాలి.","फ़ोटो के लिए कैमरा की अनुमति चाहिए।","Camera permission is needed."));
        }else if(code==TORCH_PERMISSION){
            requestingTorch=false;String target=pendingTorch;pendingTorch="";
            if(allowed)ui.postDelayed(()->{if(foreground&&!settings&&page.equals("torch_permission"))setTorch(target);},300);
            else if(foreground)feedback(l("లైట్ కోసం కెమెరా పర్మిషన్ కావాలి.","टॉर्च के लिए कैमरा अनुमति चाहिए।","Flashlight needs camera permission."));
        }else if(code==RECORD_MIC){
            recordPermissionPending=false;
            if(allowed)ui.postDelayed(()->{if(foreground&&!settings&&page.equals("record_permission"))startRecording();},300);
            else if(foreground)feedback(l("రికార్డింగ్‌కి మైక్ పర్మిషన్ కావాలి.","रिकॉर्डिंग के लिए माइक की अनुमति चाहिए।","Recording needs microphone permission."));
        }else if(code==CALL){
            if(requestingCall){
                String id=callPermissionTarget;long age=SystemClock.elapsedRealtime()-callRequestedAt;
                requestingCall=false;callPermissionTarget="";
                if(allowed&&age<45000&&!id.isEmpty()){
                    ui.postDelayed(()->{if(foreground&&!settings&&page.equals("result"))placeCall(id);},350);
                }else{
                    home(false);status(l("ఫోన్ పర్మిషన్ లేక కాల్ చేయలేదు.","फ़ोन की अनुमति नहीं मिली। कॉल नहीं की।","Phone permission not granted; no call placed."));
                }
            }else{
                toast(allowed?l("కాల్ అనుమతి ఉంది.","कॉल की अनुमति है।","Phone permission granted."):l("కాల్ అనుమతి లేదు.","कॉल की अनुमति नहीं मिली।","Call permission not granted."));
            }
        }else if(code==NOTIFY&&!allowed)toast(l("నోటిఫికేషన్ అనుమతి లేదు. హెచ్చరికలు, గుర్తులు బయట కనిపించవు.","सूचना की अनुमति नहीं है। बाहर याद और चेतावनी नहीं दिखेंगी।","Notification permission denied; background reminders and alerts are unavailable."));
    }
    @Override protected void onActivityResult(int code,int result,Intent intent){
        super.onActivityResult(code,result,intent);
        if(code!=PHOTO_CAPTURE_RESULT)return;
        photoLaunched=false;
        ui.postDelayed(()->{
            if(!foreground||settings)return;
            if(result==RESULT_OK){
                data.log("camera","photo saved","Sannidhi photo");
                boolean gallery=intent!=null&&"gallery".equals(intent.getStringExtra("photo_location"));
                feedback(gallery?l("ఫోటో తీశా. గ్యాలరీలో ఉంది.","फ़ोटो खींच ली। गैलरी में है।","Photo taken and saved in Gallery."):l("ఫోటో తీశా. సన్నిధిలో ఉంది.","फ़ोटो खींच ली। सन्निधि में है।","Photo taken and saved in Sannidhi."));
            }else feedback(l("ఫోటో సేవ్ కాలేదు.","फ़ोटो सेव नहीं हुई।","No photo was saved."));
        },400);
    }
    private boolean openRoutineNotice(){
        Intent intent=getIntent();if(intent==null)return false;
        String id=intent.getStringExtra(RoutineReceiver.ROUTINE_ID);if(id==null)return false;
        intent.removeExtra(RoutineReceiver.ROUTINE_ID);
        RoutineStore.Routine r=new RoutineStore(this).get(id);
        if(r==null||!r.enabled)return false;
        if(recorder!=null)return false;
        if(settings)buildLauncher();home(false);
        if(!r.link.isEmpty()||!r.pkg.isEmpty()){openRoutine(r);return true;}
        feedback(RoutineReceiver.message(this,r));return true;
    }
    @Override protected void onNewIntent(Intent intent){super.onNewIntent(intent);setIntent(intent);if(foreground)openRoutineNotice();}
    @Override protected void onResume(){
        super.onResume();foreground=true;refreshApps();if(hasContactsPermission())refreshContacts(null);else{phoneDirectory.clear();contactsLoaded=false;}
        if(recorder!=null){showRecordingScreen();return;}
        if(photoLaunched)return;
        if(openRoutineNotice())return;
        if(waitingForNotificationSummary){
            waitingForNotificationSummary=false;
            ui.postDelayed(()->{if(foreground&&!settings&&page.equals("home"))checkNotifications(false);},250);return;
        }
        if(waitingForNotificationAccess){
            waitingForNotificationAccess=false;ui.postDelayed(()->{if(foreground&&!settings&&page.equals("home"))scanMessages(false);},1000);return;
        }
        greetIfIdle();
        if(!settings&&recorder==null&&!requestingMic&&!requestingCall&&!requestingOwnNumber)checkAlerts();
    }
    @Override protected void onPause(){
        super.onPause();foreground=false;serviceGeneration++;cancelRecognition();stopSpeech();releasePlayer();
        if(recordingStarting)cancelRecordStart();
        // Pausing during a permission prompt or transient overlay is not
        // the same as leaving the visible recorder.
        if(recorder==null&&!settings&&!requestingMic&&!requestingCall&&!recordPermissionPending&&!requestingContacts&&!requestingOwnNumber&&!requestingTorch&&!requestingPhoto&&!photoLaunched)home(false);
    }
    @Override protected void onStop(){
        super.onStop();if(recorder!=null)finishRecording(true);
    }
    @Override protected void onDestroy(){
        foreground=false;serviceGeneration++;serviceWorker.shutdownNow();notificationWorker.shutdownNow();conversationHistory.clear();closeSupportProbe();contactsWorker.shutdownNow();phoneDirectory.clear();cancelRecordStart();cancelRecognition();stopSpeech();releasePlayer();if(recorder!=null)finishRecording(true);
        if(tts!=null)tts.shutdown();ui.removeCallbacksAndMessages(null);super.onDestroy();
    }
    @Override public void onBackPressed(){
        if(settings){releasePlayer();if(inSettingsDetail&&settingsShellView!=null){returnToSettings();return;}if(settingsActivePanel!=null&&!inSettingsDetail){showSettingsPanel(null);return;}buildLauncher();home(false);}
        else if(recorder!=null){finishRecording(true);}
        else if(!page.equals("home")){cancelRecordStart();home(false);}
        else super.onBackPressed();
    }
}
