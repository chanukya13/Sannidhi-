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
    private static final int MIC=11,CALL=12,NOTIFY=13,SYSTEM_VOICE=14;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private LocalData data;
    private LinearLayout root;
    private TextView clock,battery,headline,detail,cue,heard,diagnostic,brand;
    private Button orb;
    private final BargeInMonitor bargeIn=new BargeInMonitor();
    private TextToSpeech tts;
    private SpeechRecognizer recognizer;
    private boolean foreground=false,settings=false,listening=false,speaking=false,ttsReady=false,externalVoice=false,requestingMic=false;
    private int speechGeneration=0,recognitionGeneration=0,recognitionAttempts=0;
    private static final long INITIAL_LISTEN_MS=15000, SPEECH_LIMIT_MS=45000;
    private long listeningStarted=0,callRequestedAt=0,echoGuardUntil=0;
    private String recentSpoken="";
    private boolean requestingCall=false,voiceResultPending=false;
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
                    if(seconds>=60)finishRecording(true);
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
        refreshApps();buildLauncher();home(false);
        tts=new TextToSpeech(this,status->ui.post(()->{
            ttsReady=status==TextToSpeech.SUCCESS;
            if(ttsReady){
                applyVoice();
                tts.setOnUtteranceProgressListener(new UtteranceProgressListener(){
                    @Override public void onStart(String id){}
                    @Override public void onDone(String id){ui.post(()->completeSpeech(id,false));}
                    @Override public void onError(String id){ui.post(()->completeSpeech(id,true));}
                });
            }
        }));
        ui.post(ticker);
    }
    private void buildLauncher(){
        settings=false;root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackgroundColor(GREEN);root.setPadding(dp(22),dp(18),dp(22),dp(12));
        setContentView(root);
        brand=text("✳  Sannidhi",26,GOLD,true);
        brand.setContentDescription("Hold for caregiver settings");
        brand.setOnLongClickListener(v->{showSettings();return true;});
        add(root,brand,-2);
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
        TextView hint=text(l("సెట్టింగ్స్ కోసం సన్నిధిని నొక్కి పట్టుకోండి","सेटिंग के लिए सन्निधि को दबाकर रखें","Hold Sannidhi for caregiver settings")+"  ·  v1.3",12,MUTED,false);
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
        cancelRecognition();stopSpeech();page="home";recognitionAttempts=0;listeningStarted=0;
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
        if(externalVoice||requestingCall||voiceResultPending)return;
        if(speaking){interruptSpeech();return;}
        if(data.flag("flow_input",false)){showFlowCommand();return;}
        if(listening){cancelRecognition();home(false);return;}
        if(page.equals("home")){page="listen";lastHeard="";lastStatus="";}
        listeningStarted=0;recognitionAttempts=0;
        startRecognition();
    }

    private void refreshApps(){
        apps=new ArrayList<>();
        try{
            Intent query=new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
            Map<String,ResolveInfo> seen=new LinkedHashMap<>();
            for(ResolveInfo i:getPackageManager().queryIntentActivities(query,0)){
                if(i.activityInfo!=null&&i.activityInfo.exported&&!i.activityInfo.packageName.equals(getPackageName()))seen.putIfAbsent(i.activityInfo.packageName,i);
            }
            for(Map.Entry<String,ResolveInfo> e:seen.entrySet()){
                String pack=e.getKey();String label=String.valueOf(e.getValue().loadLabel(getPackageManager()));
                String[] aliases=new String[0];
                switch(pack){
                    case "com.whatsapp":aliases=new String[]{"whatsapp","whats app","what's app","watsapp","whatsup","వాట్సాప్","వాట్సప్","వాట్సాపు","వాట్స్యాప్","వాట్స్ అప్","వాట్స్అప్","వాట్సాప్‌","व्हाट्सऐप","व्हाट्सएप","वॉट्सऐप","व्हाट्स अप"};break;
                    case "com.google.android.youtube":aliases=new String[]{"youtube","you tube","యూట్యూబ్","యూట్యూబు","यूट्यूब"};break;
                    case "com.google.android.apps.maps":aliases=new String[]{"maps","google maps","మ్యాప్స్","మాప్స్","मैप्स","गूगल मैप्स"};break;
                    case "com.google.android.gm":aliases=new String[]{"gmail","జీమెయిల్","జిమెయిల్","जीमेल"};break;
                    case "com.google.android.apps.photos":aliases=new String[]{"photos","ఫోటోలు","ఫొటోలు","गूगल फ़ोटो","फोटो"};break;
                    case "com.android.chrome":aliases=new String[]{"chrome","browser","క్రోమ్","బ్రౌజర్","क्रोम"};break;
                    default:if(label.toLowerCase(Locale.ROOT).contains("camera"))aliases=new String[]{"camera","కెమెరా","कैमरा"};
                }
                apps.add(new VoiceRouter.Item(pack,label,aliases));
            }
        }catch(Exception ignored){}
    }
    private VoiceRouter.Item appFor(String id){for(VoiceRouter.Item i:apps)if(i.id.equals(id))return i;return null;}
    private String appLabel(VoiceRouter.Item app){
        if(app==null)return "";
        if(app.id.equals("com.whatsapp"))return l("వాట్సాప్","व्हाट्सऐप","WhatsApp");
        if(app.id.equals("com.google.android.youtube"))return l("యూట్యూబ్","यूट्यूब","YouTube");
        if(app.id.equals("com.google.android.apps.maps"))return l("మ్యాప్స్","मैप्स","Google Maps");
        if(app.id.equals("com.google.android.gm"))return l("జీమెయిల్","जीमेल","Gmail");
        return app.label;
    }
    private void cancelSilence(){if(silenceTimer!=null){ui.removeCallbacks(silenceTimer);silenceTimer=null;}}
    private void cancelRecognition(){
        recognitionGeneration++;listening=false;cancelSilence();
        if(recognitionRestart!=null){ui.removeCallbacks(recognitionRestart);recognitionRestart=null;}
        SpeechRecognizer old=recognizer;recognizer=null;
        if(old!=null){try{old.cancel();old.destroy();}catch(Exception ignored){}}
    }
    private Intent recognitionIntent(){
        Intent input=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        input.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        input.putExtra(RecognizerIntent.EXTRA_LANGUAGE,data.locale());
        input.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,5);
        input.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true);
        // These are advisory to the installed speech engine. Give natural
        // pauses more room where supported; do not execute partial guesses.
        input.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,2500L);
        input.putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,1800L);
        if(data.flag("offline",false))input.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true);
        return input;
    }
    private void startRecognition(){
        if(!foreground||settings||speaking||recorder!=null||listening||externalVoice||requestingCall)return;
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            requestingMic=true;requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},MIC);return;
        }
        boolean offline=data.flag("offline",false);
        if(listeningStarted==0)listeningStarted=SystemClock.elapsedRealtime();
        if(!offline&&data.flag("system_voice",false)){launchSystemVoice();return;}
        if(offline&&(Build.VERSION.SDK_INT<31||!SpeechRecognizer.isOnDeviceRecognitionAvailable(this))){
            home(false);status(l("ఈ ఫోన్లో ఆఫ్‌లైన్ వాయిస్ లేదు. సెట్టింగ్స్ చూడండి.","इस फ़ोन पर ऑफ़लाइन पहचान उपलब्ध नहीं है।","On-device recognizer unavailable. Check settings."));return;
        }
        if(!offline&&!SpeechRecognizer.isRecognitionAvailable(this)){
            launchSystemVoice();return;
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
                    if(!heardSpeech||values==null||values.isEmpty()){recognitionError(SpeechRecognizer.ERROR_NO_MATCH,heardSpeech);return;}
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
            if(page.equals("listen"))screen(l("చెప్పండి","जी, बताइए","I'm listening"),l("ఏం చేయమంటారు?","क्या कर दूँ?","What would you like me to do?"),l("మెల్లగా చెప్పండి","आराम से बोलिए","Take your time"));
            orb.setText("●");status(l("ఒక్క క్షణం…","एक पल…","Getting ready…"));
            silenceTimer=()->{if(generation==recognitionGeneration&&listening){cancelRecognition();recognitionError(SpeechRecognizer.ERROR_CLIENT,false);}};
            ui.postDelayed(silenceTimer,15000);
            recognizer.startListening(recognitionIntent());
        }catch(Exception failure){cancelRecognition();recognitionError(SpeechRecognizer.ERROR_CLIENT,false);}
    }
    private void quietHome(){
        home(false);status("");
    }
    private void launchSystemVoice(){
        if(!foreground||settings||externalVoice||data.flag("offline",false))return;
        cancelRecognition();externalVoice=true;
        Intent intent=recognitionIntent();
        intent.putExtra(RecognizerIntent.EXTRA_PROMPT,l("చెప్పండి, ఏం చేయమంటారు?","जी, क्या करना है?","Speak your complete command"));
        status(l("ఫోన్ వాయిస్ ఇన్‌పుట్ తెరుస్తున్నా…","फ़ोन का वॉइस इनपुट खोल रही हूँ…","Opening Android voice input…"));
        try{startActivityForResult(intent,SYSTEM_VOICE);}
        catch(Exception e){externalVoice=false;home(false);status(l("ఫోన్ వాయిస్ సేవ అందుబాటులో లేదు. సెట్టింగ్స్ చూడండి.","फ़ोन की स्पीच सेवा उपलब्ध नहीं है।","Android voice input is unavailable. Check caregiver settings."));}
    }
    private void recognitionError(int error,boolean heardSpeech){
        if(!foreground||settings||externalVoice||requestingMic||requestingCall)return;
        long elapsed=SystemClock.elapsedRealtime()-listeningStarted;
        boolean silence=error==SpeechRecognizer.ERROR_NO_MATCH||error==SpeechRecognizer.ERROR_SPEECH_TIMEOUT;
        boolean transientError=error==SpeechRecognizer.ERROR_RECOGNIZER_BUSY||error==SpeechRecognizer.ERROR_CLIENT||error==SpeechRecognizer.ERROR_SERVER||error==SpeechRecognizer.ERROR_SERVER_DISCONNECTED;
        // No spoken error messages: never compete with the elder's microphone.
        // Retry quietly once, and offer the system recognition UI if the engine
        // fails unusually quickly, not merely because the elder is silent.
        if((silence||transientError)&&recognitionAttempts<2&&elapsed<INITIAL_LISTEN_MS){
            listening=true;status(l("వింటున్నాను…","सुन रही हूँ…","Listening…"));
            recognitionRestart=()->{recognitionRestart=null;listening=false;if(foreground&&!settings&&!speaking)startRecognition();};
            ui.postDelayed(recognitionRestart,650);return;
        }
        if(!data.flag("offline",false)&&(transientError||(silence&&heardSpeech&&elapsed<INITIAL_LISTEN_MS/2&&recognitionAttempts>=2))){
            launchSystemVoice();return;
        }
        if(silence){
            if(!heardSpeech){quietHome();return;}
            home(false);status(l("మళ్లీ మైక్ తాకి చెప్పండి.","फिर माइक छूकर बोलिए।","Tap the microphone to try again."));return;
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
        home(false);
        status(prompt);
    }
    private void applyVoice(){
        if(!ttsReady||tts==null)return;
        Locale language=Locale.forLanguageTag(data.locale());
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
        tts.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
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
            int result=tts.speak(parts[i],i==0?TextToSpeech.QUEUE_FLUSH:TextToSpeech.QUEUE_ADD,null,id);
            if(result==TextToSpeech.ERROR){completeSpeech(expectedUtterance,true);break;}
        }
        if(speaking&&checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED&&!data.flag("flow_input",false)&&data.flag("interrupt_voice",true)){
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
        if(after!=null)ui.postDelayed(()->{if(gen==speechGeneration&&foreground&&!settings)after.run();},550);
    }

    private void interruptSpeech(){
        stopSpeech();cancelRecognition();
        if(!foreground||settings)return;
        page="listen";listeningStarted=0;recognitionAttempts=0;lastStatus="";lastHeard="";
        screen(l("చెప్పండి","बोलिए जी","Go ahead"),l("వింటున్నా","सुन रही हूँ","I'm listening"),"");
        final int gen=recognitionGeneration;
        ui.postDelayed(()->{if(gen==recognitionGeneration&&foreground&&!settings&&!speaking&&!listening&&page.equals("listen")){
            if(data.flag("flow_input",false))showFlowCommand();else startRecognition();
        }},180);
    }
    private void handleResults(List<String> values,float[] confidence){
        if(!foreground||settings||recorder!=null)return;
        ArrayList<String> nonempty=new ArrayList<>();
        for(String value:values)if(value!=null&&!value.trim().isEmpty()&&nonempty.size()<5)nonempty.add(value);
        if(nonempty.isEmpty()){quietHome();return;}
        listeningStarted=0;recognitionAttempts=0;
        lastHeard=nonempty.get(0);
        String primary=VoiceRouter.norm(lastHeard);
        if(SystemClock.elapsedRealtime()<echoGuardUntil&&!primary.isEmpty()&&(" "+recentSpoken+" ").contains(" "+primary+" ")){quietHome();return;}
        status("");heard.setText(l("విన్న మాట: ","सुना: ","Heard: ")+lastHeard);
        if(VoiceRouter.isReplay(lastHeard)&&!lastPrompt.isEmpty()){speak(lastPrompt,null,false);return;}
        VoiceRouter.Command command=VoiceRouter.finalCommand(nonempty,confidence,apps,data.contacts());
        if(command.kind==VoiceRouter.Kind.UNKNOWN||command.kind==VoiceRouter.Kind.AMBIGUOUS){
            retry(command.kind==VoiceRouter.Kind.AMBIGUOUS?
                l("ఒక్కరి పేరు చెప్పండి.","एक नाम बोलिए।","Say one name."):
                l("మైక్ నొక్కి మళ్లీ చెప్పండి.","माइक दबाकर फिर बोलिए।","Tap the mic to try again."));
            return;
        }
        switch(command.kind){
            case START: page="listen";startRecognition();break;
            case STOP:quietHome();break;
            case REPLAY: if(!lastPrompt.isEmpty())speak(lastPrompt,null,false);else home(false);break;
            case STOP_RECORD:home(false);status(l("రికార్డింగ్ లేదు.","रिकॉर्डिंग चालू नहीं है।","There is no active recording."));break;
            case PLAY_RECORDINGS:showRecordings();break;
            case OPEN:case CALL:case RECORD:case MEDICINE:case FAMILY_ALERT:execute(command);break;
            default:home(false);break;
        }
    }
    private void execute(VoiceRouter.Command c){
        switch(c.kind){
            case OPEN: openInstalled(c.target);break;
            case CALL: callContact(c.target);break;
            case RECORD: startRecording();break;
            case MEDICINE: saveDose(c);break;
            case FAMILY_ALERT:home(false);composeFamily(data.familyTarget(),l("సన్నిధి: ఈ మెసేజ్ ఒకసారి చూసి చెప్పండి.","सन्निधि: ज़रा इस मैसेज को देख लीजिए।","Sannidhi: Please check a suspicious message."));break;
            default:home(false);
        }
    }
    private void openInstalled(String pack){
        refreshApps();VoiceRouter.Item app=appFor(pack);
        if(app==null){home(false);status("This app is not currently installed.");return;}
        Intent intent=getPackageManager().getLaunchIntentForPackage(pack);
        if(intent==null){home(false);status("The installed app could not be opened.");return;}
        String name=appLabel(app);
        home(false);status(l(name+" ఓపెన్ చేస్తున్నా.",name+" खोल रही हूँ।","Opening "+name+"."));
        // Never wait for a TTS callback before launching an app.
        try{startActivity(intent);data.log("apps","opened",name);}catch(Exception e){status(l("యాప్ తెరవలేదు.","ऐप नहीं खुला।","Android could not open "+name));data.log("apps","failed",name);}
    }
    private void callContact(String id){
        String number=data.phone(id);if(number.isEmpty()){
            home(false);status(l("ఈ నంబర్ ముందుగా సెట్టింగ్స్‌లో పెట్టండి.","पहले सेटिंग में नंबर जोड़ें।","Add this person's phone number in caregiver settings."));return;
        }
        if(checkSelfPermission(Manifest.permission.CALL_PHONE)!=PackageManager.PERMISSION_GRANTED){
            // Android requires the owner to grant its Phone permission once.
            // Do not ask the elder to repeat the already-clear voice command.
            callPermissionTarget=id;callRequestedAt=SystemClock.elapsedRealtime();requestingCall=true;
            cancelRecognition();stopSpeech();page="result";
            screen(l(data.display(id)+"కి కాల్","कॉल: "+data.display(id),"Calling "+data.display(id)),
                l("ఫోన్ పర్మిషన్ ఇవ్వండి.","फ़ोन की अनुमति दें।","Allow Phone permission to place the call."),"");
            requestPermissions(new String[]{Manifest.permission.CALL_PHONE},CALL);return;
        }
        placeCall(id);
    }
    private void placeCall(String id){
        String number=data.phone(id);
        if(!foreground||settings||number.isEmpty()||checkSelfPermission(Manifest.permission.CALL_PHONE)!=PackageManager.PERMISSION_GRANTED){home(false);return;}
        Intent intent=new Intent(Intent.ACTION_CALL,Uri.fromParts("tel",number,null));
        home(false);
        status(l(data.display(id)+"కి కాల్ చేస్తున్నా.",data.display(id)+" को कॉल कर रही हूँ।","Calling "+data.display(id)+"."));
        try{startActivity(intent);data.log("calls","requested",data.display(id));}catch(Exception e){
            status(l("కాల్ కుదరలేదు.","कॉल नहीं लग पाई।","Android could not place the call."));data.log("calls","failed",data.display(id));
        }
    }
    private void saveDose(VoiceRouter.Command c){
        String stamp=new SimpleDateFormat("dd MMM yyyy, h:mm a",Locale.US).format(new Date());
        data.set("last_dose",stamp);data.log("medicine","dose reported","BP tablet");
        if(c.remind)scheduleReminder();
        home(false);String msg=l("మాత్ర వేసుకున్నట్టు రాసుకున్నా.","दवा लेने की बात लिख ली।","Dose noted.");
        if(!c.target.isEmpty()){
            status(msg);composeFamily(c.target,"Sannidhi: The elder reported taking their BP tablet. Please check with them.");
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
        String phone=data.phone(id);
        if(phone.isEmpty()||!phone.startsWith("+")){status(l("సెట్టింగ్స్‌లో దేశం కోడ్‌తో నంబర్ పెట్టండి.","सेटिंग में देश के कोड के साथ नंबर जोड़िए।","Add a phone number with country code in Settings."));return;}
        Uri link=Uri.parse("https://wa.me/"+phone.substring(1)+"?text="+Uri.encode(message));
        Intent open=new Intent(Intent.ACTION_VIEW,link);
        if(appFor("com.whatsapp")!=null)open.setPackage("com.whatsapp");
        else if(appFor("com.whatsapp.w4b")!=null)open.setPackage("com.whatsapp.w4b");
        else{status("WhatsApp is not installed.");return;}
        try{startActivity(open);data.log("messages","WhatsApp draft opened",data.display(id));status(l("వాట్సాప్‌లో మెసేజ్ సిద్ధంగా ఉంది.","व्हाट्सऐप में मैसेज तैयार है।","WhatsApp draft ready; tap Send in WhatsApp."));}catch(Exception e){status("WhatsApp composer unavailable. No message was sent.");}
    }
    private void startRecording(){
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){home(false);status("Microphone permission is required.");return;}
        stopSpeech();cancelRecognition();
        try{
            File folder=new File(getFilesDir(),"recordings");folder.mkdirs();
            recordingFile=new File(folder,"sannidhi-"+System.currentTimeMillis()+".m4a");
            recorder=Build.VERSION.SDK_INT>=31?new MediaRecorder(this):new MediaRecorder();
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC);recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);recorder.setAudioEncodingBitRate(96000);recorder.setOutputFile(recordingFile.getAbsolutePath());recorder.setMaxDuration(60000);
            recorder.setOnInfoListener((r,what,extra)->{if(what==MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED)ui.post(()->finishRecording(true));});
            recorder.setOnErrorListener((r,what,extra)->ui.post(()->finishRecording(false)));
            recorder.prepare();recorder.start();recordingStart=SystemClock.elapsedRealtime();
            page="recording";screen(l("రికార్డింగ్ అవుతోంది","रिकॉर्डिंग हो रही है","Recording audio"),"00:00 · REC",l("ఆపాలంటే ఎరుపు బటన్ నొక్కండి","रोकने के लिए लाल बटन दबाएँ","Tap red Stop to finish"));
            status(l("మీ ఫోన్లోనే సేవ్ అవుతుంది.","सिर्फ़ इसी फ़ोन में सेव होगी।","Saved only on this phone."));
        }catch(Exception e){finishRecording(false);home(false);status("Microphone recording could not start.");}
    }
    private void finishRecording(boolean save){
        MediaRecorder r=recorder;recorder=null;
        if(r==null)return;
        try{r.stop();}catch(Exception e){save=false;}
        try{r.release();}catch(Exception ignored){}
        if(!save&&recordingFile!=null)recordingFile.delete();
        recordingFile=null;
        if(!settings)home(false);
        if(save){data.log("audio","recording saved","Audio clip");status(l("రికార్డింగ్ సేవ్ అయింది.","रिकॉर्डिंग सेव हो गई।","Recording saved. Say Play recordings to listen."));if(foreground)speak(l("రికార్డింగ్ సేవ్ అయింది.","रिकॉर्डिंग सेव हो गई।","Recording saved."),null,false);}
    }
    private void checkAlerts(){
        if(!foreground||settings||!page.equals("home")||listening||speaking||externalVoice||voiceResultPending||requestingCall)return;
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
    private void showFlowCommand(){
        cancelRecognition();stopSpeech();settings=true;
        LinearLayout list=settingsLayout("Wispr Flow");
        add(list,text(l("ఏం చేయాలో చెప్పండి","बताइए क्या करना है","Say your command"),24,GREEN,true),-2);
        add(list,text("With the official Wispr Flow Android app installed and set up, tap the field, use its Flow Bubble, and stop dictation. Review the finished text, then run the command.",16,GREEN,false),-2);
        EditText input=field(list,l("మీ మాట","आपकी बात","Your command"),"",android.text.InputType.TYPE_CLASS_TEXT);
        input.setHint(l("చిన్నాకి కాల్ చెయ్","चिन्ना को कॉल करो","Call Chinna"));
        Button run=button(l("చెప్పిన పని చెయ్","काम करो","Run command"),GOLD);
        Runnable submit=()->{
            String words=input.getText().toString().trim();
            if(words.isEmpty())return;
            ((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(input.getWindowToken(),0);
            buildLauncher();home(true);handleResults(Collections.singletonList(words),null);
        };
        run.setOnClickListener(v->submit.run());add(list,run,56);
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_GO);
        input.setOnEditorActionListener((v,action,event)->{if(action==android.view.inputmethod.EditorInfo.IME_ACTION_GO){submit.run();return true;}return false;});
        Button back=button(l("వెనక్కి","वापस","Back"),GREEN);back.setOnClickListener(v->{buildLauncher();home(false);});add(list,back,54);
        input.requestFocus();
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
        cancelRecognition();stopSpeech();releasePlayer();settings=true;
        LinearLayout list=settingsLayout("Caregiver settings");
        add(list,text("Your family, language and activity — all on this phone.",15,GREEN,false),-2);
        LinearLayout shortcuts=new LinearLayout(this);shortcuts.setOrientation(LinearLayout.HORIZONTAL);
        Button history=button("Activities",GREEN),messages=button("Messages",GREEN);
        history.setOnClickListener(v->showHistory(false));messages.setOnClickListener(v->showHistory(true));
        for(Button btn:new Button[]{history,messages}){LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(54),1);lp.setMargins(dp(4),0,dp(4),0);shortcuts.addView(btn,lp);}add(list,shortcuts,-2);
        section(list,"01 · Language & voice");
        EditText elder=field(list,"Elder name",data.elder(),android.text.InputType.TYPE_CLASS_TEXT);
        Spinner language=new Spinner(this);String[] langs={"తెలుగు  ·  Telugu","हिन्दी  ·  Hindi","English"};
        ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,langs);language.setAdapter(adapter);
        language.setSelection(data.language().equals("te")?0:data.language().equals("hi")?1:2);
        add(list,text("Choose your language",15,GREEN,true),-2);add(list,language,52);
        language.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            @Override public void onItemSelected(AdapterView<?> parent,View item,int pos,long id){data.set("language",pos==0?"te":pos==1?"hi":"en");applyVoice();}
            @Override public void onNothingSelected(AdapterView<?> parent){}
        });
        Button preview=button("Listen to a voice sample",GOLD);
        preview.setOnClickListener(v->{
            applyVoice();if(ttsReady&&tts!=null&&tts.isLanguageAvailable(Locale.forLanguageTag(data.locale()))>=TextToSpeech.LANG_AVAILABLE){
                String sample=l("నమస్కారం! చెప్పండి, ఏం చెయ్యాలి? నెమ్మదిగా చెప్పండి.","नमस्ते जी! बताइए, क्या करूँ? आराम से बोलिए।","Hello! Tell me what you need. Take your time.");
                tts.speak(sample,TextToSpeech.QUEUE_FLUSH,null,"preview");
            }else Toast.makeText(this,"Install a voice for the selected language in Android text-to-speech settings.",Toast.LENGTH_LONG).show();
        });add(list,preview,54);
        Button voiceSettings=button("Android voice & pronunciation settings",GREEN);
        voiceSettings.setOnClickListener(v->{try{startActivity(new Intent("com.android.settings.TTS_SETTINGS"));}catch(Exception e){Toast.makeText(this,"Open Android Settings and search for text-to-speech.",Toast.LENGTH_LONG).show();}});add(list,voiceSettings,54);
        Switch flowInput=new Switch(this);flowInput.setText("Wispr Flow dictation mode (requires Flow app)");flowInput.setTextColor(GREEN);flowInput.setChecked(data.flag("flow_input",false));add(list,flowInput,-2);
        add(list,text("Flow uses its official Android Bubble. Native phone voice input is available with Flow mode off. No API key is embedded.",13,GREEN,false),-2);
        Switch offline=new Switch(this);offline.setText("Only on-device speech recognition");offline.setTextColor(GREEN);offline.setChecked(data.flag("offline",false));add(list,offline,-2);
        Switch systemVoice=new Switch(this);systemVoice.setText("Use Android system voice input");systemVoice.setTextColor(GREEN);systemVoice.setChecked(data.flag("system_voice",false));add(list,systemVoice,-2);
        Switch interruptVoice=new Switch(this);interruptVoice.setText("Stop assistant when I speak (supported phones)");interruptVoice.setTextColor(GREEN);interruptVoice.setChecked(data.flag("interrupt_voice",true));add(list,interruptVoice,-2);
        add(list,text("Tap the mic at any time to interrupt speech. Automatic interruption needs the phone's echo cancellation.",13,GREEN,false),-2);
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
        section(list,"03 · Medicine & safety");
        EditText reminder=field(list,"Evening reminder (24-hour HH:mm)",data.get("reminder_time","21:00"),android.text.InputType.TYPE_CLASS_DATETIME|android.text.InputType.TYPE_DATETIME_VARIATION_TIME);
        Button phonePermission=button("Allow direct phone calls",GREEN);
        phonePermission.setOnClickListener(v->{
            if(checkSelfPermission(Manifest.permission.CALL_PHONE)!=PackageManager.PERMISSION_GRANTED)
                requestPermissions(new String[]{Manifest.permission.CALL_PHONE},CALL);
            else Toast.makeText(this,"Phone permission already granted.",Toast.LENGTH_SHORT).show();
        });add(list,phonePermission,-2);
        Switch guardian=new Switch(this);guardian.setText("Enable local suspected-scam guardian");guardian.setTextColor(GREEN);guardian.setChecked(data.flag("guardian_enabled",false));add(list,guardian,-2);
        guardian.setOnCheckedChangeListener((view,checked)->data.setFlag("guardian_enabled",checked));
        Button notification=button("Open Android notification access",GREEN);
        notification.setOnClickListener(v->{
            try{startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));}
            catch(Exception e){Toast.makeText(this,"Use Android Settings > notification access",Toast.LENGTH_LONG).show();}
        });add(list,notification,-2);
        if(Build.VERSION.SDK_INT>=33){
            Button allow=button("Allow safety and medicine notifications",GREEN);
            allow.setOnClickListener(v->requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},NOTIFY));add(list,allow,-2);
        }
        Button save=button("Save settings and return",GREEN);
        save.setOnClickListener(v->{
            String proposed=reminder.getText().toString().trim();
            if(!proposed.matches("([01][0-9]|2[0-3]):[0-5][0-9]")){reminder.setError("Use HH:mm, for example 21:00");return;}
            data.set("elder",elder.getText().toString().trim().isEmpty()?"Lakshmi":elder.getText().toString().trim());
            data.set("language",language.getSelectedItemPosition()==0?"te":language.getSelectedItemPosition()==1?"hi":"en");
            ArrayList<String> savedIds=new ArrayList<>();
            for(int i=0;i<ids.size();i++){
                String name=names.get(i).getText().toString().trim();
                if(name.isEmpty())continue;String id=ids.get(i);
                data.set("name_"+id,name);
                data.set("phone_"+id,numbers.get(i).getText().toString());
                data.set("alias_"+id,aliases.get(i).getText().toString().trim());savedIds.add(id);
            }
            data.saveContacts(savedIds);
            data.setFlag("flow_input",flowInput.isChecked());data.setFlag("interrupt_voice",interruptVoice.isChecked());
            data.setFlag("offline",offline.isChecked());data.setFlag("system_voice",systemVoice.isChecked());data.set("reminder_time",proposed);
            data.setFlag("guardian_enabled",guardian.isChecked());
            applyVoice();buildLauncher();home(true);
        });add(list,save,-2);
        section(list,"04 · Tools & recordings");
        add(list,text("Last heard: "+(lastHeard.isEmpty()?"—":lastHeard)+"\nLast dose: "+data.get("last_dose","—")+"\nNext reminder: "+data.get("next_reminder","—"),15,GREEN,false),-2);
        Button system=button("Test Android's system voice input",GREEN);
        system.setOnClickListener(v->{
            buildLauncher();home(true);page="listen";
            if(data.flag("offline",false)){home(false);status("System input may use online speech. Disable offline-only mode first.");return;}
            launchSystemVoice();
        });add(list,system,-2);
        Button test=button("Test a suspected scam warning",GREEN);
        test.setOnClickListener(v->{buildLauncher();home(true);data.set("pending_alert",Long.toString(System.currentTimeMillis()));data.log("safety","sample warning","Demo only");checkAlerts();});add(list,test,-2);
        Button audio=button("Play saved recordings",GREEN);audio.setOnClickListener(v->showRecordings());add(list,audio,-2);
        Button home=button("Choose Android home app (optional)",GREEN);
        home.setOnClickListener(v->{try{startActivity(new Intent(Settings.ACTION_HOME_SETTINGS));}catch(Exception ignored){}});add(list,home,-2);
        add(list,text("Installed apps: "+apps.size()+"\n"+(apps.isEmpty()?"No launchable apps found.":appNames()),14,GREEN,false),-2);
        Button back=button("Return without saving edits",GREEN);
        back.setOnClickListener(v->{buildLauncher();home(false);});add(list,back,-2);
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
    @Override public void onActivityResult(int code,int result,Intent intent){
        super.onActivityResult(code,result,intent);
        if(code==SYSTEM_VOICE){
            externalVoice=false;voiceResultPending=true;
            ArrayList<String> values=result==RESULT_OK&&intent!=null?intent.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS):null;
            float[] confidence=result==RESULT_OK&&intent!=null?intent.getFloatArrayExtra(RecognizerIntent.EXTRA_CONFIDENCE_SCORES):null;
            ui.postDelayed(()->{voiceResultPending=false;if(foreground&&!settings){if(values!=null&&!values.isEmpty())handleResults(values,confidence);else quietHome();}},350);
        }
    }
    @Override protected void onResume(){
        super.onResume();foreground=true;refreshApps();
        if(!settings&&recorder==null&&!externalVoice&&!requestingMic&&!requestingCall&&!voiceResultPending)checkAlerts();
    }
    @Override protected void onPause(){
        super.onPause();foreground=false;cancelRecognition();stopSpeech();releasePlayer();
        if(recorder!=null)finishRecording(true);
        // Clear voice sessions when the elder leaves the app.
        if(!settings&&!externalVoice&&!requestingMic&&!requestingCall&&!voiceResultPending)home(false);
    }
    @Override protected void onDestroy(){
        foreground=false;cancelRecognition();stopSpeech();releasePlayer();if(recorder!=null)finishRecording(false);
        if(tts!=null)tts.shutdown();ui.removeCallbacksAndMessages(null);super.onDestroy();
    }
    @Override public void onBackPressed(){
        if(settings){releasePlayer();buildLauncher();home(false);}
        else if(recorder!=null){finishRecording(true);}
        else if(!page.equals("home"))home(false);
        else super.onBackPressed();
    }
}
