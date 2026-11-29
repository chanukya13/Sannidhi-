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
    private static final int MIC=11,CALL=12,NOTIFY=13,RECORD_MIC=15,CONTACTS_PERMISSION=16,TORCH_PERMISSION=17,PHOTO_PERMISSION=18,PHOTO_CAPTURE_RESULT=19;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private LocalData data;
    private final PhoneDirectory phoneDirectory=new PhoneDirectory();
    private final java.util.concurrent.ExecutorService contactsWorker=java.util.concurrent.Executors.newSingleThreadExecutor();
    private boolean requestingContacts=false,contactRetry=false,clarifyingCall=false,contactsLoaded=false;
    private int clarificationAttempts=0;
    private String lastRecognitionLocale="";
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
    private boolean foreground=false,settings=false,listening=false,speaking=false,ttsReady=false,requestingMic=false;
    private int speechGeneration=0,recognitionGeneration=0,recognitionAttempts=0;
    private static final long INITIAL_LISTEN_MS=15000, SPEECH_LIMIT_MS=45000;
    private long listeningStarted=0,callRequestedAt=0,echoGuardUntil=0;
    private String recentSpoken="";
    private boolean requestingCall=false,recordPermissionPending=false,greeted=false,requestingTorch=false;
    private String pendingTorch="",pendingPhoto="";
    private boolean requestingPhoto=false,photoLaunched=false;
    private VoiceRouter.Kind pendingParameter=null;
    private boolean waitingForNotificationAccess=false;
    private String callPermissionTarget="";
    private Runnable recognitionRestart;
    private Runnable silenceTimer,ttsAfter;
    private String lastPrompt="",expectedUtterance="",lastHeard="",lastStatus="";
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
                clock.setText(new SimpleDateFormat("h:mm a",Locale.US).format(new Date()));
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
    private TextView text(String value,float size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(color);
        t.setGravity(Gravity.CENTER);t.setPadding(dp(8),dp(5),dp(8),dp(5));
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        return t;
    }
    private Button button(String label,int color){
        Button b=new Button(this);b.setAllCaps(false);b.setText(label);b.setTextSize(18);
        b.setTextColor(color==GOLD?GREEN:CREAM);b.setBackground(round(color,14));b.setPadding(dp(12),dp(12),dp(12),dp(12));return b;
    }
    private void add(LinearLayout p,View v,int height){
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,height==-2?-2:dp(height));
        lp.setMargins(0,dp(6),0,dp(6));p.addView(v,lp);
    }
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);data=new LocalData(this);NativeNotifications.setup(this);
        getWindow().setStatusBarColor(GREEN);getWindow().setNavigationBarColor(GREEN);
        refreshApps();buildLauncher();home(false);probeSpeechSupport();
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
    private void buildLauncher(){
        settings=false;root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundColor(GREEN);root.setPadding(dp(22),dp(18),dp(22),dp(12));root.setFocusableInTouchMode(true);
        setContentView(root);
        LinearLayout top=new LinearLayout(this);top.setGravity(Gravity.CENTER_VERTICAL);
        View spacer=new View(this);top.addView(spacer,new LinearLayout.LayoutParams(dp(58),dp(54)));
        brand=text("✳  Sannidhi",24,GOLD,true);
        brand.setContentDescription("Sannidhi");
        brand.setOnLongClickListener(v->{showSettings();return true;});
        top.addView(brand,new LinearLayout.LayoutParams(0,dp(54),1));
        Button settingsButton=button("⚙",GOLD);settingsButton.setTextSize(25);settingsButton.setContentDescription(l("సెట్టింగ్స్","सेटिंग्स","Settings"));
        settingsButton.setOnClickListener(v->showSettings());
        top.addView(settingsButton,new LinearLayout.LayoutParams(dp(58),dp(54)));add(root,top,-2);
        add(root,text(l("సన్నిధి","सन्निधि","A voice that feels like home"),15,MUTED,false),-2);
        clock=text("--:--",53,CREAM,true);add(root,clock,-2);
        battery=text("",17,MUTED,false);add(root,battery,-2);
        LinearLayout centre=new LinearLayout(this);centre.setOrientation(LinearLayout.VERTICAL);centre.setGravity(Gravity.CENTER);
        root.addView(centre,new LinearLayout.LayoutParams(-1,0,1));
        headline=text("",29,CREAM,true);detail=text("",20,CREAM,false);cue=text("",19,GOLD,true);
        add(centre,headline,-2);add(centre,detail,-2);add(centre,cue,-2);
        orb=button("🎙",GOLD);orb.setTextSize(32);orb.setContentDescription("Start listening");
        LinearLayout.LayoutParams circle=new LinearLayout.LayoutParams(dp(130),dp(130));
        circle.gravity=Gravity.CENTER;circle.topMargin=dp(14);centre.addView(orb,circle);
        orb.setBackground(round(GOLD,100));
        orb.setOnClickListener(v->onOrb());
        heard=text("",15,MUTED,false);heard.setMaxLines(3);add(root,heard,-2);
        diagnostic=text("",13,MUTED,false);diagnostic.setMaxLines(3);add(root,diagnostic,-2);
        TextView hint=text(l("పై కుడివైపు సెట్టింగ్స్","ऊपर दाईं ओर सेटिंग्स","Settings at the top right")+"  ·  v2.0",12,MUTED,false);
        add(root,hint,-2);
    }
    private void screen(String title,String body,String instructions){
        if(settings)return;
        root.setBackgroundColor(page.equals("alert")?RED:GREEN);
        getWindow().setStatusBarColor(page.equals("alert")?RED:GREEN);
        headline.setText(title);detail.setText(body);cue.setText(instructions);
        clock.setVisibility(page.equals("home")?View.VISIBLE:View.GONE);
        battery.setVisibility(page.equals("home")?View.VISIBLE:View.GONE);
        heard.setText(lastHeard.isEmpty()?"":l("విన్న మాట: ","सुना: ","Heard: ")+lastHeard);
        diagnostic.setText(lastStatus);
        orb.setText(recorder!=null?"■":listening?"●":"🎙");
        orb.setBackground(round(recorder!=null?RED:GOLD,100));
        orb.setTextColor(recorder!=null?CREAM:GREEN);
        orb.setContentDescription(recorder!=null?"Stop recording":listening?"Stop listening":"Start listening");
    }
    private void status(String value){lastStatus=value;if(diagnostic!=null&&!settings)diagnostic.setText(value);}
    private void home(boolean clearTranscript){
        cancelRecognition();stopSpeech();page="home";recognitionAttempts=0;listeningStarted=0;contactRetry=false;clarifyingCall=false;clarificationAttempts=0;pendingParameter=null;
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
        if(requestingCall||requestingContacts||requestingMic||requestingTorch||requestingPhoto||photoLaunched)return;
        if(speaking){interruptSpeech();return;}
        if(page.equals("action"))home(false);
        if(listening){cancelRecognition();home(false);return;}
        page="listen";lastHeard="";lastStatus="";clarifyingCall=false;contactRetry=false;clarificationAttempts=0;pendingParameter=null;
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
        String selected=data.listeningLanguage();
        if(selected.equals("en-IN")||selected.equals("te-IN")||selected.equals("hi-IN"))return selected;
        if(selected.equals("regional"))return data.locale();
        // English app names are often transcribed more accurately with the
        // Indian English model. On an actual failure, try the regional model.
        if(!data.locale().equals("en-IN")&&(recognitionAttempts>1||clarificationAttempts>0))return data.locale();
        return "en-IN";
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
        if(bilingualReady()&&recognitionAttempts<=1&&clarificationAttempts==0){
            input.putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_SWITCH,RecognizerIntent.LANGUAGE_SWITCH_BALANCED);
            input.putStringArrayListExtra(RecognizerIntent.EXTRA_LANGUAGE_SWITCH_ALLOWED_LANGUAGES,new ArrayList<>(Arrays.asList("en-IN",data.locale())));
        }
        input.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,8);
        if(Build.VERSION.SDK_INT>=33){
            ArrayList<String> bias=AppAliases.publicBiasWords();
            if(data.flag("offline",false)){
                for(VoiceRouter.Item item:contactItems()){if(bias.size()>=100)break;bias.add(item.label);}
            }
            input.putStringArrayListExtra(RecognizerIntent.EXTRA_BIASING_STRINGS,bias);
        }
        input.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true);
        // These are advisory to the installed speech engine. Give natural
        // pauses more room where supported; do not execute partial guesses.
        input.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,2500L);
        input.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,1800L);
        if(data.flag("offline",false))input.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true);
        return input;
    }
    private void startRecognition(){
        if(!foreground||settings||speaking||recorder!=null||listening||requestingCall||requestingContacts||requestingMic)return;
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            requestingMic=true;requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},MIC);return;
        }
        boolean offline=data.flag("offline",false);
        if(listeningStarted==0)listeningStarted=SystemClock.elapsedRealtime();
        closeSupportProbe();
        if(offline&&(Build.VERSION.SDK_INT<31||!SpeechRecognizer.isOnDeviceRecognitionAvailable(this))){
            home(false);status(l("ఈ ఫోన్లో ఆఫ్‌లైన్ వాయిస్ లేదు. సెట్టింగ్స్ చూడండి.","इस फ़ोन पर ऑफ़लाइन पहचान उपलब्ध नहीं है।","On-device recognizer unavailable. Check settings."));return;
        }
        if(!offline&&!SpeechRecognizer.isRecognitionAvailable(this)){
            home(false);status(l("ఫోన్‌లో మాట వినే సేవ లేదు. సెట్టింగ్స్ చూడండి.","फ़ोन में बोलकर लिखने की सेवा नहीं है। सेटिंग देखें।","Android speech recognition is unavailable. Check Settings."));return;
        }
        cancelRecognition();int generation=++recognitionGeneration;
        recognitionAttempts++;
        try{
            recognizer=offline&&Build.VERSION.SDK_INT>=31?SpeechRecognizer.createOnDeviceSpeechRecognizer(this):SpeechRecognizer.createSpeechRecognizer(this);
            recognizer.setRecognitionListener(new RecognitionListener(){
                boolean heardSpeech=false;
                boolean valid(){return generation==recognitionGeneration&&recognizer!=null;}
                @Override public void onReadyForSpeech(Bundle params){
                    if(!valid())return;
                    listening=true;orb.setText("●");orb.setContentDescription("Listening");
                    orb.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                    status(l("వింటున్నా… చెప్పండి.","सुन रही हूँ… बोलिए।","Listening… speak now."));
                    cancelSilence();silenceTimer=()->{if(valid())quietHome();};
                    long remaining=INITIAL_LISTEN_MS-(SystemClock.elapsedRealtime()-listeningStarted);
                    ui.postDelayed(silenceTimer,Math.max(4000,remaining));
                }
                @Override public void onBeginningOfSpeech(){if(valid()){
                    heardSpeech=true;cancelSilence();
                    silenceTimer=()->{if(valid()){cancelRecognition();quietHome();}};
                    ui.postDelayed(silenceTimer,SPEECH_LIMIT_MS);
                }}
                @Override public void onRmsChanged(float rms){}
                @Override public void onBufferReceived(byte[] bytes){}
                @Override public void onEndOfSpeech(){if(valid()){
                    cancelSilence();silenceTimer=()->{if(valid()){cancelRecognition();recognitionError(SpeechRecognizer.ERROR_CLIENT,heardSpeech);}};
                    ui.postDelayed(silenceTimer,15000);
                    status(l("ఒక్క క్షణం…","एक पल…","One moment…"));
                }}
                @Override public void onError(int error){if(valid()){cancelRecognition();recognitionError(error,heardSpeech);}}
                @Override public void onResults(Bundle results){
                    if(!valid())return;
                    ArrayList<String> values=results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    float[] confidence=results.getFloatArray(SpeechRecognizer.CONFIDENCE_SCORES);
                    cancelRecognition();
                    if(values==null||values.isEmpty()){recognitionError(SpeechRecognizer.ERROR_NO_MATCH,heardSpeech);return;}
                    handleResults(values,confidence);
                }
                @Override public void onPartialResults(Bundle results){
                    if(!valid())return;
                    ArrayList<String> parts=results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if(parts!=null&&!parts.isEmpty()&&!parts.get(0).trim().isEmpty()){
                        if(!heardSpeech){
                            heardSpeech=true;cancelSilence();
                            silenceTimer=()->{if(valid())quietHome();};ui.postDelayed(silenceTimer,SPEECH_LIMIT_MS);
                        }
                        heard.setText(l("వింటున్నా: ","सुन रही हूँ: ","Hearing: ")+parts.get(0));
                    }
                }
                @Override public void onEvent(int type,Bundle params){}
            });
            listening=true;
            if(page.equals("listen")||page.equals("clarify"))screen(l("చెప్పండి","जी, बताइए","I'm listening"),l("ఏం చేయమంటారు?","क्या कर दूँ?","What would you like me to do?"),l("మెల్లగా చెప్పండి","आराम से बोलिए","Take your time"));
            orb.setText("●");status(l("ఒక్క క్షణం…","एक पल…","Getting ready…"));
            silenceTimer=()->{if(generation==recognitionGeneration&&listening){cancelRecognition();recognitionError(SpeechRecognizer.ERROR_CLIENT,false);}};
            ui.postDelayed(silenceTimer,15000);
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
        lastRecognizerError="Speech error "+error+" · "+lastRecognitionLocale;
        boolean transientError=error==SpeechRecognizer.ERROR_RECOGNIZER_BUSY||error==SpeechRecognizer.ERROR_CLIENT||error==SpeechRecognizer.ERROR_SERVER||error==SpeechRecognizer.ERROR_SERVER_DISCONNECTED||error==12||error==13;
        // No spoken error messages: never compete with the elder's microphone.
        // Retry inside Sannidhi. Never launch a Google/system voice dialog
        // automatically, and never speak an error for an empty session.
        if((silence||transientError)&&recognitionAttempts<2&&elapsed<INITIAL_LISTEN_MS){
            listening=true;status(l("వింటున్నాను…","सुन रही हूँ…","Listening…"));
            recognitionRestart=()->{recognitionRestart=null;listening=false;if(foreground&&!settings&&!speaking)startRecognition();};
            ui.postDelayed(recognitionRestart,650);return;
        }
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
        // A completed, unrecognised command is different from silence. Show
        // a short, quiet instruction and wait for the next deliberate tap.
        cancelRecognition();listeningStarted=0;recognitionAttempts=0;
        boolean listenAgain=clarificationAttempts==0;
        home(false);clarificationAttempts=1;
        status(prompt);
        if(listenAgain){
            page="listen";
            screen(prompt,"","");
            speak(prompt,()->{if(foreground&&!settings&&page.equals("listen"))startRecognition();},true);
        }else feedback(l("స్పష్టంగా అర్థం కాలేదు. ఏ పని చేయలేదు.","बात साफ़ नहीं समझ आई। कोई काम नहीं किया।","I could not identify the command. No action was taken."));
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
            orb.setContentDescription("Interrupt assistant");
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
        ArrayList<String> nonempty=new ArrayList<>();
        for(String value:values)if(value!=null&&!value.trim().isEmpty()&&nonempty.size()<8)nonempty.add(value);
        if(nonempty.isEmpty()){quietHome();return;}
        listeningStarted=0;recognitionAttempts=0;
        lastHeard=nonempty.get(0);lastAlternatives=new ArrayList<>(nonempty);lastRecognizerError="";
        String primary=VoiceRouter.norm(lastHeard);
        if(SystemClock.elapsedRealtime()<echoGuardUntil&&!primary.isEmpty()&&(" "+recentSpoken+" ").contains(" "+primary+" ")){quietHome();return;}
        status("");heard.setText(l("విన్న మాట: ","सुना: ","Heard: ")+lastHeard);
        if(VoiceRouter.isReplay(lastHeard)&&!lastPrompt.isEmpty()){speak(lastPrompt,null,false);return;}
        if(hasContactsPermission()&&!contactsLoaded&&VoiceRouter.isCallRequest(lastHeard)){
            page="contact_loading";status(l("ఒక్క క్షణం…","एक पल…","Checking contacts…"));
            refreshContacts(()->{if(foreground&&!settings&&page.equals("contact_loading"))handleResults(nonempty,confidence);});return;
        }
        if(pendingParameter!=null){
            VoiceRouter.Kind kind=pendingParameter;pendingParameter=null;
            if(VoiceRouter.parse(lastHeard,Collections.emptyList(),Collections.emptyList()).kind==VoiceRouter.Kind.STOP){quietHome();return;}
            String target=kind==VoiceRouter.Kind.SET_ALARM?EverydayCommands.time(lastHeard):Integer.toString(EverydayCommands.duration(lastHeard));
            if(!target.isEmpty()&&!target.equals("0")){
                // Ask once; reject conflicting recognition candidates.
                for(String alternative:nonempty){
                    String other=kind==VoiceRouter.Kind.SET_ALARM?EverydayCommands.time(alternative):Integer.toString(EverydayCommands.duration(alternative));
                    if(!other.isEmpty()&&!other.equals("0")&&!other.equals(target)){
                        feedback(l("సమయం స్పష్టంగా లేదు. అలారం పెట్టలేదు.","समय साफ़ नहीं है। अलार्म नहीं लगाया।","The time was unclear. Nothing was scheduled."));return;
                    }
                }
                execute(new VoiceRouter.Command(kind,target));return;
            }
            feedback(l("సమయం అర్థం కాలేదు. ఏమీ పెట్టలేదు.","समय समझ नहीं आया। कुछ नहीं लगाया।","I did not get the time. Nothing was scheduled."));return;
        }
        List<VoiceRouter.Item> contacts=contactItems();
        VoiceRouter.Command command=clarifyingCall?VoiceRouter.contactByName(nonempty,confidence,contacts):VoiceRouter.finalCommand(nonempty,confidence,apps,contacts);
        if(clarifyingCall)clarifyingCall=false;
        if(command.kind==VoiceRouter.Kind.UNKNOWN&&VoiceRouter.isOpenRequest(lastHeard)){
            VoiceRouter.Command known=VoiceRouter.finalCommand(nonempty,confidence,AppAliases.knownItems(),contacts);
            if(known.kind==VoiceRouter.Kind.OPEN)command=known;
        }
        if(command.kind==VoiceRouter.Kind.UNKNOWN&&VoiceRouter.isOpenRequest(lastHeard)){
            VoiceRouter.Command nearest=VoiceRouter.fuzzyInstalledApp(lastHeard,apps);
            if(nearest.kind==VoiceRouter.Kind.OPEN)command=nearest;
        }
        if((command.kind==VoiceRouter.Kind.UNKNOWN||command.kind==VoiceRouter.Kind.AMBIGUOUS||(command.kind==VoiceRouter.Kind.CALL&&contactNumber(command.target).isEmpty()))&&VoiceRouter.isCallRequest(lastHeard)&&!hasContactsPermission()){
            requestContactPermission(nonempty,confidence);return;
        }
        if((command.kind==VoiceRouter.Kind.UNKNOWN||command.kind==VoiceRouter.Kind.AMBIGUOUS)&&VoiceRouter.isCallRequest(lastHeard)&&!contactRetry){
            contactRetry=true;clarifyingCall=true;clarificationAttempts=1;page="clarify";
            String prompt=l("ఎవరికి కాల్ చెయ్యాలి? పేరు చెప్పండి.","किसको कॉल करना है? नाम बताइए।","Who should I call? Say the name.");
            screen(prompt,"","");speak(prompt,()->{if(foreground&&!settings){page="clarify";startRecognition();}},true);return;
        }
        if(command.kind==VoiceRouter.Kind.UNKNOWN||command.kind==VoiceRouter.Kind.AMBIGUOUS){
            if(command.kind==VoiceRouter.Kind.UNKNOWN&&VoiceRouter.isOpenRequest(lastHeard)){feedback(l("ఆ యాప్ ఈ ఫోన్లో కనిపించట్లేదు.","वह ऐप इस फ़ोन में नहीं मिला।","I could not find that app."));return;}
            if(command.kind==VoiceRouter.Kind.AMBIGUOUS){retry(l("ఏ ఒక్క పని చేయాలో చెప్పండి.","एक काम बताइए।","Tell me just one action."));return;}
            feedback(l("ఈ పని ఇంకా చేయలేను.","ये काम अभी नहीं कर पाती।","I cannot do that task yet."));return;
        }
        switch(command.kind){
            case START: page="listen";speak(l("చెప్పండి.","जी, बोलिए।","Go ahead."),this::startRecognition,true);break;
            case STOP:quietHome();break;
            case REPLAY: if(!lastPrompt.isEmpty())speak(lastPrompt,null,false);else home(false);break;
            case STOP_RECORD:feedback(l("ఇప్పుడు రికార్డింగ్ లేదు.","अभी रिकॉर्डिंग नहीं हो रही है।","There is no active recording."));break;
            case PLAY_RECORDINGS:announceAction(l("రికార్డింగ్స్ చూపిస్తున్నా.","रिकॉर्डिंग दिखा रही हूँ।","Opening your recordings."),this::showRecordings);break;
            case OPEN:case CALL:case RECORD:case MEDICINE:case FAMILY_ALERT:
            case SCAN_MESSAGES:case SET_ALARM:case ALARM_TIME_NEEDED:case SET_TIMER:case TIMER_DURATION_NEEDED:
            case SHOW_ALARMS:case SHOW_TIMERS:case TELL_TIME:case TELL_DATE:case BATTERY:
            case FLASHLIGHT:case VOLUME:case WIFI_SETTINGS:case BLUETOOTH_SETTINGS:case INTERNET_SETTINGS:
            case CAMERA:case SHOW_MESSAGES:case SHOW_CALLS:case SHOW_SETTINGS:case SHOW_HISTORY:case SMS_DRAFT:case WHATSAPP_DRAFT:
            case MEDIA_VIDEO:case MEDIA_MUSIC:case MEDIA_CONTROL:case PHOTO_CAPTURE:case SHOW_PHOTOS:execute(command);break;
            default:home(false);break;
        }
    }
    private void execute(VoiceRouter.Command c){
        switch(c.kind){
            case OPEN: openInstalled(c.target);break;
            case CALL: callContact(c.target);break;
            case RECORD: startRecording();break;
            case MEDICINE: saveDose(c);break;
            case FAMILY_ALERT:announceAction(l("ఇంట్లో వాళ్లకి మెసేజ్ సిద్ధం చేస్తున్నా.","घर वालों के लिए मैसेज बना रही हूँ।","Preparing a family message."),()->{home(false);composeFamily(data.familyTarget(),l("సన్నిధి: ఈ మెసేజ్ ఒకసారి చూసి చెప్పండి.","सन्निधि: ज़रा इस मैसेज को देख लीजिए।","Sannidhi: Please check a suspicious message."));});break;
            case SMS_DRAFT:case WHATSAPP_DRAFT:prepareMessage(c);break;
            case SCAN_MESSAGES: scanMessages(true);break;
            case SET_ALARM: setAlarm(c.target);break;
            case SET_TIMER: setTimer(c.target);break;
            case ALARM_TIME_NEEDED: askParameter(VoiceRouter.Kind.SET_ALARM,l("ఎన్ని గంటలకు అలారం పెట్టాలి? సమయం చెప్పండి.","कितने बजे अलार्म लगाऊँ? समय बताइए।","What time should I set the alarm?"));break;
            case TIMER_DURATION_NEEDED: askParameter(VoiceRouter.Kind.SET_TIMER,l("ఎన్ని నిమిషాలకు టైమర్ పెట్టాలి?","कितने मिनट का टाइमर लगाऊँ?","How many minutes for the timer?"));break;
            case SHOW_ALARMS: openPhoneAction(new Intent(android.provider.AlarmClock.ACTION_SHOW_ALARMS),l("అలారాలు చూపిస్తున్నా.","अलार्म दिखा रही हूँ।","Opening alarms."),"alarms");break;
            case SHOW_TIMERS: openPhoneAction(new Intent(android.provider.AlarmClock.ACTION_SHOW_TIMERS),l("టైమర్లు చూపిస్తున్నా.","टाइमर दिखा रही हूँ।","Opening timers."),"timers");break;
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
    private String videoLabel(String query){return query.isEmpty()?"YouTube":query;}
    private void playVideo(String query){
        // No title-to-video-ID guess: the official YouTube search link
        // preserves the spoken title and lets the user select the video.
        Intent view=new Intent(Intent.ACTION_VIEW,Uri.parse(query.isEmpty()?"https://www.youtube.com/":"https://www.youtube.com/results?search_query="+Uri.encode(query)));
        if(appFor(MediaCommands.YOUTUBE)!=null)view.setPackage(MediaCommands.YOUTUBE);
        String name=videoLabel(query);
        announceAction(l(name+" కోసం యూట్యూబ్‌లో చూస్తున్నా.",name+" यूट्यूब में ढूँढ रही हूँ।","Searching YouTube for "+name+"."),()->{
            home(false);
            try{startActivity(view);data.log("media","YouTube search",name);}
            catch(Exception e){
                try{view.setPackage(null);startActivity(view);data.log("media","YouTube search",name);}
                catch(Exception ignored){feedback(l("యూట్యూబ్ తెరవలేకపోయా.","यूट्यूब नहीं खोल पाई।","YouTube could not be opened."));}
            }
        });
    }
    private Intent mediaSearch(String query,String pack){
        Intent intent=new Intent(android.provider.MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH);
        intent.putExtra(android.provider.MediaStore.EXTRA_MEDIA_FOCUS,query.isEmpty()?"vnd.android.cursor.item/audio":"vnd.android.cursor.item/audio");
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
    private void playMusic(String provider,String query){
        String selected=provider.isEmpty()?data.get("music_provider",""):provider;
        if(!selected.isEmpty()&&appFor(selected)==null&&!musicOptions().contains(selected)){
            feedback(l("ఆ మ్యూజిక్ యాప్ ఈ ఫోన్లో లేదు.","वह म्यूज़िक ऐप इस फ़ोन में नहीं है।","That music app is not installed."));return;
        }
        android.media.session.MediaController active=activeMedia(selected);
        if(active!=null){
            android.media.session.PlaybackState state=active.getPlaybackState();
            long actions=state==null?0:state.getActions();
            if(query.isEmpty()&&(actions&android.media.session.PlaybackState.ACTION_PLAY)!=0){
                try{active.getTransportControls().play();data.log("media","play request",active.getPackageName());feedback(l("మ్యూజిక్ ప్లే చేస్తున్నా.","गाने चला रही हूँ।","Starting playback."));return;}catch(Exception ignored){}
            }
            if(!query.isEmpty()&&(actions&android.media.session.PlaybackState.ACTION_PLAY_FROM_SEARCH)!=0){
                try{active.getTransportControls().playFromSearch(query,new Bundle());data.log("media","play search",query);feedback(l(query+" కోసం ప్లే చెయ్యమని చెప్పా.",query+" चलाने को कहा है।","Playback requested for "+query+"."));return;}catch(Exception ignored){}
            }
        }
        if(selected.isEmpty()){
            List<String> options=musicOptions();if(!options.isEmpty())selected=options.get(0);
        }
        final String pack=selected,search=query;
        String name=pack.isEmpty()?"Music":(appFor(pack)==null?MediaCommands.label(pack):appFor(pack).label);
        String label=search.isEmpty()?name:search;
        announceAction(l(label+" ప్లే చెయ్యడానికి చూస్తున్నా.",label+" चलाने की कोशिश कर रही हूँ।","Requesting playback for "+label+"."),()->{
            home(false);
            try{startActivity(mediaSearch(search,pack));data.log("media","play request",label);return;}catch(Exception ignored){}
            // Some media apps do not implement Android's playback intent.
            // Search inside the requested service rather than falsely claim playback.
            if(!pack.isEmpty()){
                if(!search.isEmpty()){
                    Intent searchIntent=null;
                    if(pack.equals(MediaCommands.YOUTUBE_MUSIC))searchIntent=new Intent(Intent.ACTION_VIEW,Uri.parse("https://music.youtube.com/search?q="+Uri.encode(search))).setPackage(pack);
                    else if(pack.equals("com.spotify.music"))searchIntent=new Intent(Intent.ACTION_VIEW,Uri.parse("https://open.spotify.com/search/"+Uri.encode(search))).setPackage(pack);
                    else searchIntent=new Intent(Intent.ACTION_SEARCH).setPackage(pack).putExtra(android.app.SearchManager.QUERY,search);
                    try{startActivity(searchIntent);data.log("media","search opened",label);status(l("పాట కోసం వెతికాను. యాప్‌లో ఎంచుకోండి.","गाना ढूँढा है। ऐप में चुनिए।","Search opened in the music app."));return;}catch(Exception ignored){}
                }
                Intent launch=getPackageManager().getLaunchIntentForPackage(pack);
                if(launch!=null){
                    try{startActivity(launch);data.log("media","music app opened",name);status(l("మ్యూజిక్ యాప్ తెరిచాను.","म्यूज़िक ऐप खोल दिया।","Music app opened; playback not confirmed."));return;}catch(Exception ignored){}
                }
            }
            feedback(l("పాట ప్లే చేసే యాప్ దొరకలేదు.","गाना चलाने वाला ऐप नहीं मिला।","No compatible music app found."));
        });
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
                cancelRecognition();stopSpeech();settings=true;LinearLayout list=settingsLayout("Saved photos");
                for(File f:photos){ImageView image=new ImageView(this);image.setImageURI(Uri.fromFile(f));image.setAdjustViewBounds(true);add(list,image,-2);}
                Button back=button("Back to Sannidhi",GREEN);back.setOnClickListener(v->{buildLauncher();home(false);});add(list,back,54);return;
            }
        }
        Intent gallery=new Intent(Intent.ACTION_VIEW,android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI);
        openPhoneAction(gallery,l("ఫోటోలు చూపిస్తున్నా.","फ़ोटो दिखा रही हूँ।","Opening photos."),"photos");
    }
    private void prepareMessage(VoiceRouter.Command c){
        String number=contactNumber(c.target);
        if(number.isEmpty()){feedback(l("ఆ నంబర్ సెట్టింగ్స్‌లో పెట్టండి.","उसका नंबर सेटिंग में जोड़िए।","Add that contact's phone number in Settings."));return;}
        String name=contactName(c.target);
        String words=l(name+"కి మెసేజ్ సిద్ధం చేస్తున్నా.",name+" के लिए मैसेज बना रही हूँ।","Preparing a message for "+name+".");
        if(c.kind==VoiceRouter.Kind.WHATSAPP_DRAFT){
            announceAction(words,()->{home(false);composeFamily(c.target,c.message);});return;
        }
        Intent intent=new Intent(Intent.ACTION_SENDTO,Uri.fromParts("smsto",number,null));intent.putExtra("sms_body",c.message);
        announceAction(words,()->{
            home(false);
            try{startActivity(intent);data.log("messages","SMS draft opened",name);status(l("మెసేజ్ సిద్ధంగా ఉంది. పంపడానికి సెండ్ నొక్కండి.","मैसेज तैयार है। भेजने के लिए सेंड दबाइए।","Message draft is ready. Tap Send in Messages."));}
            catch(Exception e){feedback(l("మెసేజ్ యాప్ తెరవలేకపోయా.","मैसेज ऐप नहीं खोल पाई।","Could not open the messaging app."));}
        });
    }
    private void askParameter(VoiceRouter.Kind kind,String prompt){
        home(false);pendingParameter=kind;page="clarify";clarificationAttempts=1;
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
        else{status("WhatsApp is not installed.");return;}
        try{startActivity(open);data.log("messages","WhatsApp draft opened",contactName(id));status(l("వాట్సాప్‌లో మెసేజ్ సిద్ధంగా ఉంది.","व्हाट्सऐप में मैसेज तैयार है।","WhatsApp draft ready; tap Send in WhatsApp."));}catch(Exception e){status("WhatsApp composer unavailable. No message was sent.");}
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
        }
    }
    private void showRecordings(){
        cancelRecognition();stopSpeech();settings=true;
        LinearLayout list=settingsLayout("Audio recordings");
        File[] files=new File(getFilesDir(),"recordings").listFiles((f,n)->n.endsWith(".m4a"));
        if(files==null||files.length==0)add(list,text("No recordings yet.",18,GREEN,false),-2);
        else{
            Arrays.sort(files,Comparator.comparingLong(File::lastModified).reversed());
            for(File file:files){
                Button play=button(new SimpleDateFormat("dd MMM HH:mm",Locale.US).format(new Date(file.lastModified()))+" · Play",GREEN);
                play.setOnClickListener(v->{
                    try{if(player!=null)player.release();player=new MediaPlayer();player.setDataSource(file.getAbsolutePath());player.prepare();player.start();}
                    catch(Exception e){Toast.makeText(this,"Unable to play clip",Toast.LENGTH_SHORT).show();}
                });add(list,play,-2);
            }
        }
        Button back=button("Back to Sannidhi",GREEN);back.setOnClickListener(v->{releasePlayer();buildLauncher();home(true);});add(list,back,-2);
    }
    private void releasePlayer(){if(player!=null){try{player.release();}catch(Exception ignored){}player=null;}}

    private LinearLayout settingsLayout(String title){
        ScrollView scroller=new ScrollView(this);scroller.setFillViewport(true);scroller.setBackgroundColor(CREAM);
        LinearLayout list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);list.setPadding(dp(20),dp(18),dp(20),dp(25));
        scroller.addView(list);setContentView(scroller);
        getWindow().setStatusBarColor(GREEN);
        add(list,text(title,25,GREEN,true),-2);
        return list;
    }
    private EditText field(LinearLayout list,String label,String value,int type){
        TextView title=text(label,15,GREEN,true);title.setGravity(Gravity.START);add(list,title,-2);
        EditText input=new EditText(this);input.setText(value);input.setTextSize(18);input.setTextColor(GREEN);input.setSingleLine(true);
        input.setInputType(type);input.setPadding(dp(12),dp(12),dp(12),dp(12));input.setBackground(round(0xffE4EBDF,10));add(list,input,-2);
        return input;
    }
    private void section(LinearLayout list,String label){
        TextView t=text(label,21,GREEN,true);t.setGravity(Gravity.START);add(list,t,-2);
    }
    private void showHistory(boolean messages){
        cancelRecognition();stopSpeech();settings=true;
        LinearLayout list=settingsLayout(messages?"Messages & warnings":"Activity history");
        add(list,text(messages?"Only Sannidhi drafts and safety warnings are listed. Private message contents and OTPs are not stored.":"Recent actions on this phone · newest first · up to 300 items",14,GREEN,false),-2);
        org.json.JSONArray events=data.events();int count=0;
        for(int i=0;i<events.length();i++){
            org.json.JSONObject e=events.optJSONObject(i);if(e==null)continue;
            String category=e.optString("category");
            if(messages&&!category.equals("messages")&&!category.equals("safety"))continue;
            count++;
            LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(14),dp(8),dp(14),dp(8));card.setBackground(round(Color.WHITE,16));
            TextView title=text(e.optString("event").replace('_',' ')+" · "+e.optString("label"),17,GREEN,true);title.setGravity(Gravity.START);add(card,title,-2);
            TextView date=text(new SimpleDateFormat("d MMM · h:mm a",Locale.US).format(new Date(e.optLong("time"))),13,GREEN,false);date.setGravity(Gravity.START);add(card,date,-2);add(list,card,-2);
        }
        if(count==0)add(list,text("Nothing here yet.",20,GREEN,false),-2);
        Button back=button("Back to settings",GREEN);back.setOnClickListener(v->showSettings());add(list,back,54);
    }
    private void addContactCard(LinearLayout parent,String id,int number,List<String> ids,List<EditText> names,List<EditText> numbers,List<EditText> aliases){
        LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setPadding(dp(14),dp(8),dp(14),dp(8));card.setBackground(round(Color.WHITE,17));
        TextView caption=text("MEMBER "+number,13,GREEN,true);caption.setGravity(Gravity.START);add(card,caption,-2);
        ids.add(id);names.add(field(card,"Name",data.name(id),android.text.InputType.TYPE_CLASS_TEXT));
        numbers.add(field(card,"Phone number",data.get("phone_"+id,""),android.text.InputType.TYPE_CLASS_PHONE));
        EditText alias=field(card,"Nicknames (comma separated)",data.get("alias_"+id,""),android.text.InputType.TYPE_CLASS_TEXT);
        alias.setHint("e.g. చిన్నా, Chinna, Chyna, छोटू");aliases.add(alias);add(parent,card,-2);
    }
    private void showSettings(){
        if(recorder!=null){finishRecording(true);}
        cancelRecordStart();cancelRecognition();stopSpeech();releasePlayer();settings=true;
        LinearLayout shell=new LinearLayout(this);shell.setOrientation(LinearLayout.VERTICAL);shell.setBackgroundColor(CREAM);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(CREAM);
        LinearLayout list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);list.setPadding(dp(20),dp(18),dp(20),dp(18));scroll.addView(list);
        shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout footer=new LinearLayout(this);footer.setOrientation(LinearLayout.VERTICAL);footer.setPadding(dp(18),dp(8),dp(18),dp(10));footer.setBackground(round(0xffE6EFE7,0));
        shell.addView(footer,new LinearLayout.LayoutParams(-1,-2));setContentView(shell);
        getWindow().setStatusBarColor(GREEN);
        add(list,text("Caregiver settings",25,GREEN,true),-2);
        add(list,text("Your family, language and activity — all on this phone.",15,GREEN,false),-2);
        LinearLayout shortcuts=new LinearLayout(this);shortcuts.setOrientation(LinearLayout.HORIZONTAL);
        Button history=button("Activities",GREEN),messages=button("Messages",GREEN);
        history.setOnClickListener(v->showHistory(false));messages.setOnClickListener(v->showHistory(true));
        for(Button btn:new Button[]{history,messages}){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(54),1);lp.setMargins(dp(4),0,dp(4),0);shortcuts.addView(btn,lp);}add(list,shortcuts,-2);
        section(list,"01 · Language & voice");
        EditText elder=field(list,"Name shown on home screen",data.elder(),android.text.InputType.TYPE_CLASS_TEXT);
        TextView namePreview=text("Home name: "+data.elder(),15,GREEN,true);add(list,namePreview,-2);
        elder.addTextChangedListener(new android.text.TextWatcher(){
            @Override public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            @Override public void onTextChanged(CharSequence s,int start,int before,int count){namePreview.setText("Home name: "+s);}
            @Override public void afterTextChanged(android.text.Editable e){}
        });
        Spinner language=new Spinner(this);String[] langs={"తెలుగు  ·  Telugu","हिन्दी  ·  Hindi","English"};
        ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,langs);language.setAdapter(adapter);
        language.setSelection(data.language().equals("te")?0:data.language().equals("hi")?1:2);
        add(list,text("Choose your language",15,GREEN,true),-2);add(list,language,52);
        String[] listenValues={"auto","en-IN","te-IN","hi-IN","regional"};
        String[] listenLabels={"Auto · Indian English + regional","English (India) · app names","Telugu · తెలుగు","Hindi · हिन्दी","Same as speaking language"};
        Spinner listeningLanguage=new Spinner(this);
        listeningLanguage.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,listenLabels));
        int listenIndex=Arrays.asList(listenValues).indexOf(data.listeningLanguage());listeningLanguage.setSelection(Math.max(0,listenIndex));
        add(list,text("Listening language (does not change Sannidhi's voice)",15,GREEN,true),-2);add(list,listeningLanguage,52);
        add(list,text("If English app names are misheard, choose English (India). Auto supports bilingual switching when both models are installed; otherwise it retries with the regional model.",13,GREEN,false),-2);
        Button preview=button("Listen to a voice sample",GOLD);
        preview.setOnClickListener(v->{
            String locale=language.getSelectedItemPosition()==0?"te-IN":language.getSelectedItemPosition()==1?"hi-IN":"en-IN";
            applyVoice(locale);if(ttsReady&&tts!=null&&tts.isLanguageAvailable(Locale.forLanguageTag(locale))>=TextToSpeech.LANG_AVAILABLE){
                String sample=locale.equals("te-IN")?"నమస్కారం! చెప్పండి, ఏం చెయ్యాలి? నెమ్మదిగా చెప్పండి.":locale.equals("hi-IN")?"नमस्ते जी! बताइए, क्या करूँ? आराम से बोलिए।":"Hello! Tell me what you need. Take your time.";
                tts.speak(sample,TextToSpeech.QUEUE_FLUSH,null,"preview");
            }else Toast.makeText(this,"Install a voice for the selected language in Android text-to-speech settings.",Toast.LENGTH_LONG).show();
        });add(list,preview,54);
        Button voiceSettings=button("Android voice & pronunciation settings",GREEN);
        voiceSettings.setOnClickListener(v->{try{startActivity(new Intent("com.android.settings.TTS_SETTINGS"));}catch(Exception e){Toast.makeText(this,"Open Android Settings and search for text-to-speech.",Toast.LENGTH_LONG).show();}});add(list,voiceSettings,54);
        add(list,text("Voice engine: Android speech recognition. The home mic listens directly; no keyboard, Flow app, or Run Command button is required. Wispr API integration is not configured.",14,GREEN,false),-2);
        Switch offline=new Switch(this);offline.setText("Only on-device speech recognition");offline.setTextColor(GREEN);offline.setChecked(data.flag("offline",false));add(list,offline,-2);
        Switch interruptVoice=new Switch(this);interruptVoice.setText("Stop assistant when I speak (supported phones)");interruptVoice.setTextColor(GREEN);interruptVoice.setChecked(data.flag("interrupt_voice",true));add(list,interruptVoice,-2);
        add(list,text("Tap the mic at any time to interrupt speech. Automatic interruption needs the phone's echo cancellation.",13,GREEN,false),-2);
        section(list,"Music preference");
        List<String> musicIds=new ArrayList<>();musicIds.add("");musicIds.addAll(musicOptions());
        ArrayList<String> musicLabels=new ArrayList<>();musicLabels.add("Automatic · installed music app");
        for(int i=1;i<musicIds.size();i++){String id=musicIds.get(i);VoiceRouter.Item app=appFor(id);musicLabels.add(app==null?MediaCommands.label(id):app.label);}
        Spinner musicProvider=new Spinner(this);musicProvider.setAdapter(new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,musicLabels));
        musicProvider.setSelection(Math.max(0,musicIds.indexOf(data.get("music_provider",""))));add(list,musicProvider,52);
        add(list,text("Named music apps override this preference. Playback and search depend on each provider.",13,GREEN,false),-2);
        section(list,"Phone access");
        TextView contactState=text(hasContactsPermission()?"Phone contacts are allowed.":"Phone contacts are not connected.",14,GREEN,false);add(list,contactState,-2);
        Button contactsPermission=button("Allow phone contacts & calls",GOLD);
        contactsPermission.setOnClickListener(v->{
            if(!hasContactsPermission()||checkSelfPermission(Manifest.permission.CALL_PHONE)!=PackageManager.PERMISSION_GRANTED){
                requestingContacts=true;pendingContactWords=Collections.emptyList();
                requestPermissions(new String[]{Manifest.permission.READ_CONTACTS,Manifest.permission.CALL_PHONE},CONTACTS_PERMISSION);
            }else refreshContacts(()->{contactState.setText("Loaded "+phoneDirectory.people().size()+" phone numbers.");Toast.makeText(this,"Phone contacts and calls allowed.",Toast.LENGTH_SHORT).show();});
        });add(list,contactsPermission,58);
        if(hasContactsPermission())refreshContacts(()->contactState.setText("Loaded "+phoneDirectory.people().size()+" phone numbers."));
        section(list,"02 · Family members");
        add(list,text("Use names your elder says at home. Enter more than one nickname or spelling.",14,GREEN,false),-2);
        ArrayList<EditText> names=new ArrayList<>(),numbers=new ArrayList<>(),aliases=new ArrayList<>();
        ArrayList<String> ids=new ArrayList<>();
        LinearLayout cards=new LinearLayout(this);cards.setOrientation(LinearLayout.VERTICAL);add(list,cards,-2);
        for(String id:data.contactIds())addContactCard(cards,id,ids.size()+1,ids,names,numbers,aliases);
        Button addMember=button("+  Add family member",GOLD);
        addMember.setOnClickListener(v->{String id="family_"+UUID.randomUUID().toString().replace("-","");
            addContactCard(cards,id,ids.size()+1,ids,names,numbers,aliases);names.get(names.size()-1).requestFocus();
            addMember.post(()->addMember.requestRectangleOnScreen(new android.graphics.Rect(0,0,addMember.getWidth(),addMember.getHeight()),false));
        });add(list,addMember,60);
        Button fromPhone=button("Choose a family member from phone contacts",GREEN);
        fromPhone.setOnClickListener(v->{
            if(!hasContactsPermission()){requestingContacts=true;pendingContactWords=Collections.emptyList();requestPermissions(new String[]{Manifest.permission.READ_CONTACTS},CONTACTS_PERMISSION);return;}
            refreshContacts(()->{
                if(!settings)return;
                List<PhoneDirectory.Person> people=phoneDirectory.people();
                if(people.isEmpty()){Toast.makeText(this,"No phone contacts found.",Toast.LENGTH_SHORT).show();return;}
                String[] labels=people.stream().map(p->p.name+" · "+p.label+" · "+p.number).toArray(String[]::new);
                new AlertDialog.Builder(this).setTitle("Choose family contact").setItems(labels,(dialog,which)->{
                    PhoneDirectory.Person item=people.get(which);
                    String id="family_"+UUID.randomUUID().toString().replace("-","");
                    addContactCard(cards,id,ids.size()+1,ids,names,numbers,aliases);
                    names.get(names.size()-1).setText(item.name);numbers.get(numbers.size()-1).setText(item.number);
                    aliases.get(aliases.size()-1).requestFocus();
                }).setNegativeButton("Close",null).show();
            });
        });add(list,fromPhone,60);
        section(list,"03 · Medicine & safety");
        EditText reminder=field(list,"Evening reminder (24-hour HH:mm)",data.get("reminder_time","21:00"),android.text.InputType.TYPE_CLASS_DATETIME|android.text.InputType.TYPE_DATETIME_VARIATION_TIME);
        Button phonePermission=button("Allow direct phone calls",GREEN);
        phonePermission.setOnClickListener(v->{
            if(checkSelfPermission(Manifest.permission.CALL_PHONE)!=PackageManager.PERMISSION_GRANTED)
                requestPermissions(new String[]{Manifest.permission.CALL_PHONE},CALL);
            else Toast.makeText(this,"Phone permission already granted.",Toast.LENGTH_SHORT).show();
        });add(list,phonePermission,-2);
        Switch guardian=new Switch(this);guardian.setText("Enable local suspected-scam guardian");guardian.setTextColor(GREEN);guardian.setChecked(data.flag("guardian_enabled",false));add(list,guardian,-2);
        Button notification=button("Open Android notification access",GREEN);
        notification.setOnClickListener(v->{
            try{startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));}
            catch(Exception e){Toast.makeText(this,"Use Android Settings > notification access",Toast.LENGTH_LONG).show();}
        });add(list,notification,-2);
        if(Build.VERSION.SDK_INT>=33){
            Button allow=button("Allow safety and medicine notifications",GREEN);
            allow.setOnClickListener(v->requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},NOTIFY));add(list,allow,-2);
        }
        Button save=button("Save all changes & return",GREEN);
        save.setOnClickListener(v->{
            String name=elder.getText().toString().trim(),proposed=reminder.getText().toString().trim();
            if(name.isEmpty()){elder.setError("Enter the name you want to display");elder.requestFocus();Toast.makeText(this,"Enter the home display name.",Toast.LENGTH_LONG).show();return;}
            if(!proposed.matches("([01][0-9]|2[0-3]):[0-5][0-9]")){reminder.setError("Use HH:mm, for example 21:00");reminder.requestFocus();Toast.makeText(this,"Enter the reminder as HH:mm, e.g. 21:00.",Toast.LENGTH_LONG).show();return;}
            Map<String,String> values=new LinkedHashMap<>();Map<String,Boolean> flags=new LinkedHashMap<>();
            values.put("elder",name);values.put("language",language.getSelectedItemPosition()==0?"te":language.getSelectedItemPosition()==1?"hi":"en");
            values.put("listen_language",listenValues[listeningLanguage.getSelectedItemPosition()]);values.put("music_provider",musicIds.get(musicProvider.getSelectedItemPosition()));values.put("reminder_time",proposed);
            ArrayList<String> savedIds=new ArrayList<>();
            for(int i=0;i<ids.size();i++){
                String member=names.get(i).getText().toString().trim();
                if(member.isEmpty())continue;String id=ids.get(i);
                values.put("name_"+id,member);values.put("phone_"+id,numbers.get(i).getText().toString());
                values.put("alias_"+id,aliases.get(i).getText().toString().trim());savedIds.add(id);
            }
            flags.put("flow_input",false);flags.put("interrupt_voice",interruptVoice.isChecked());flags.put("offline",offline.isChecked());flags.put("system_voice",false);flags.put("guardian_enabled",guardian.isChecked());
            if(!data.saveSettings(values,flags,savedIds)){Toast.makeText(this,"Could not save settings. Please try again.",Toast.LENGTH_LONG).show();return;}
            ((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(elder.getWindowToken(),0);
            Toast.makeText(this,"Saved · "+data.elder(),Toast.LENGTH_SHORT).show();
            applyVoice();buildLauncher();home(true);
        });
        section(list,"04 · Tools & recordings");
        add(list,text("Last heard: "+(lastHeard.isEmpty()?"—":lastHeard)+"\nRecognition language: "+(lastRecognitionLocale.isEmpty()?"—":lastRecognitionLocale)+"\nAlternatives: "+(lastAlternatives.isEmpty()?"—":String.join(" | ",lastAlternatives))+"\nEngine status: "+(lastRecognizerError.isEmpty()?"—":lastRecognizerError)+"\nLast dose: "+data.get("last_dose","—")+"\nNext reminder: "+data.get("next_reminder","—"),15,GREEN,false),-2);
        Button system=button("Test voice microphone",GREEN);
        system.setOnClickListener(v->{buildLauncher();home(true);onOrb();});add(list,system,54);
        Button test=button("Test a suspected scam warning",GREEN);
        test.setOnClickListener(v->{buildLauncher();home(true);data.set("pending_alert",Long.toString(System.currentTimeMillis()));data.log("safety","sample warning","Demo only");checkAlerts();});add(list,test,-2);
        Button audio=button("Play saved recordings",GREEN);audio.setOnClickListener(v->showRecordings());add(list,audio,-2);
        Button home=button("Choose Android home app (optional)",GREEN);
        home.setOnClickListener(v->{try{startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));}catch(Exception ignored){}});add(list,home,-2);
        add(list,text("Installed apps: "+apps.size()+"\n"+(apps.isEmpty()?"No launchable apps found.":appNames()),14,GREEN,false),-2);
        Button back=button("Return without saving edits",GREEN);
        back.setOnClickListener(v->{applyVoice();buildLauncher();home(false);});add(list,back,-2);
        add(list,text("Use Save all changes below to apply your settings.",14,GREEN,false),-2);
        add(footer,save,60);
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
                    }else if(settings){Toast.makeText(this,"Phone contacts connected. Choose a family member or save settings.",Toast.LENGTH_LONG).show();}
                });
            }else if(callContext&&foreground){feedback(l("కాంటాక్ట్స్ పర్మిషన్ ఇవ్వాలి.","कॉन्टैक्ट्स की अनुमति चाहिए।","Contact permission is needed."));}
            else Toast.makeText(this,"Contacts permission was not granted.",Toast.LENGTH_SHORT).show();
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
                Toast.makeText(this,allowed?"Phone permission granted.":"Phone permission not granted; no calls will be placed.",Toast.LENGTH_LONG).show();
            }
        }else if(code==NOTIFY&&!allowed)Toast.makeText(this,"Background safety and medicine notifications will be unavailable.",Toast.LENGTH_LONG).show();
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
    @Override protected void onResume(){
        super.onResume();foreground=true;refreshApps();if(hasContactsPermission())refreshContacts(null);else{phoneDirectory.clear();contactsLoaded=false;}
        if(recorder!=null){showRecordingScreen();return;}
        if(photoLaunched)return;
        if(waitingForNotificationAccess){
            waitingForNotificationAccess=false;ui.postDelayed(()->{if(foreground&&!settings&&page.equals("home"))scanMessages(false);},1000);return;
        }
        greetIfIdle();
        if(!settings&&recorder==null&&!requestingMic&&!requestingCall)checkAlerts();
    }
    @Override protected void onPause(){
        super.onPause();foreground=false;cancelRecognition();stopSpeech();releasePlayer();
        if(recordingStarting)cancelRecordStart();
        // Pausing during a permission prompt or transient overlay is not
        // the same as leaving the visible recorder.
        if(recorder==null&&!settings&&!requestingMic&&!requestingCall&&!recordPermissionPending&&!requestingContacts&&!requestingTorch&&!requestingPhoto&&!photoLaunched)home(false);
    }
    @Override protected void onStop(){
        super.onStop();if(recorder!=null)finishRecording(true);
    }
    @Override protected void onDestroy(){
        foreground=false;closeSupportProbe();contactsWorker.shutdownNow();phoneDirectory.clear();cancelRecordStart();cancelRecognition();stopSpeech();releasePlayer();if(recorder!=null)finishRecording(true);
        if(tts!=null)tts.shutdown();ui.removeCallbacksAndMessages(null);super.onDestroy();
    }
    @Override public void onBackPressed(){
        if(settings){releasePlayer();buildLauncher();home(false);}
        else if(recorder!=null){finishRecording(true);}
        else if(!page.equals("home")){cancelRecordStart();home(false);}
        else super.onBackPressed();
    }
}
