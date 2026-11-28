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
    private TextToSpeech tts;
    private SpeechRecognizer recognizer;
    private VoiceRouter.Command pending;
    private boolean foreground=false,settings=false,listening=false,speaking=false,ttsReady=false,externalVoice=false,requestingMic=false;
    private int speechGeneration=0,recognitionGeneration=0,retries=0;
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
        TextView hint=text(l("సెట్టింగ్స్ కోసం సన్నిధిని నొక్కి పట్టుకోండి","सेटिंग के लिए सन्निधि को दबाकर रखें","Hold Sannidhi for caregiver settings"),12,MUTED,false);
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
        cancelRecognition();stopSpeech();pending=null;page="home";retries=0;
        if(clearTranscript){lastHeard="";lastStatus="";}
        if(settings)return;
        String name=data.elder();
        if(name.equals("Lakshmi"))name=l("లక్ష్మి","लक्ष्मी","Lakshmi");
        screen(l("నమస్కారం "+name+" గారూ!","नमस्ते "+name+" जी!","Namaste "+name+"!"),
            l("చెప్పండి, ఏం చేయమంటారు?","बताइए जी, क्या कर दूँ?","Tell me what you need."),
            l("మైక్ తాకి మాట్లాడండి","माइक छूकर बोलिए","Tap the microphone once, then speak"));
    }
    private void onOrb(){
        if(settings)return;
        if(recorder!=null){finishRecording(true);return;}
        if(speaking)return; // don't let the microphone recognise Sannidhi's own speech
        if(listening){cancelRecognition();home(false);return;}
        if(page.equals("home")){page="listen";pending=null;retries=0;lastHeard="";lastStatus="";}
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
        SpeechRecognizer old=recognizer;recognizer=null;
        if(old!=null){try{old.cancel();old.destroy();}catch(Exception ignored){}}
    }
    private void startRecognition(){
        if(!foreground||settings||speaking||recorder!=null||listening)return;
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            requestingMic=true;requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},MIC);return;
        }
        boolean offline=data.flag("offline",false);
        if(offline&&(Build.VERSION.SDK_INT<31||!SpeechRecognizer.isOnDeviceRecognitionAvailable(this))){
            status(l("ఈ ఫోన్లో ఆఫ్‌లైన్ వాయిస్ అందుబాటులో లేదు.","इस फ़ोन पर ऑफ़लाइन पहचान उपलब्ध नहीं है।","On-device recognizer unavailable. Change the offline setting."));home(false);return;
        }
        if(!offline&&!SpeechRecognizer.isRecognitionAvailable(this)){
            status(l("ఫోన్లో వాయిస్ సర్వీస్ లేదు. సెట్టింగ్స్ చూడండి.","फ़ोन की स्पीच सेवा उपलब्ध नहीं है।","Android speech service unavailable. Check caregiver settings."));home(false);return;
        }
        cancelRecognition();int generation=++recognitionGeneration;
        try{
            recognizer=offline&&Build.VERSION.SDK_INT>=31?SpeechRecognizer.createOnDeviceSpeechRecognizer(this):SpeechRecognizer.createSpeechRecognizer(this);
            recognizer.setRecognitionListener(new RecognitionListener(){
                boolean valid(){return generation==recognitionGeneration&&recognizer!=null;}
                @Override public void onReadyForSpeech(Bundle params){
                    if(!valid())return;
                    listening=true;orb.setText("●");orb.setContentDescription("Listening");
                    status(l("వింటున్నాను…","सुन रही हूँ…","Listening…"));
                    cancelSilence();silenceTimer=()->{
                        if(!valid())return;
                        cancelRecognition();status(l("మాట వినిపించలేదు. మళ్లీ మైక్ తాకండి.","कोई आवाज़ नहीं आई। फिर माइक छूएँ।","No speech detected. Tap the microphone to try again."));home(false);
                    };ui.postDelayed(silenceTimer,8000);
                }
                @Override public void onBeginningOfSpeech(){if(valid()){
                    cancelSilence();
                    silenceTimer=()->{if(valid()){cancelRecognition();recognitionError(SpeechRecognizer.ERROR_SPEECH_TIMEOUT);}};
                    ui.postDelayed(silenceTimer,30000);
                }}
                @Override public void onRmsChanged(float rms){}
                @Override public void onBufferReceived(byte[] bytes){}
                @Override public void onEndOfSpeech(){if(valid()){cancelSilence();silenceTimer=()->{if(valid()){cancelRecognition();recognitionError(SpeechRecognizer.ERROR_CLIENT);}};ui.postDelayed(silenceTimer,15000);status(l("మీ మాట అర్థం చేసుకుంటున్నా…","आपकी बात समझ रही हूँ…","Understanding your words…"));}}
                @Override public void onError(int error){if(valid()){cancelRecognition();recognitionError(error);}}
                @Override public void onResults(Bundle results){
                    if(!valid())return;
                    ArrayList<String> values=results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    cancelRecognition();handleResults(values==null?Collections.emptyList():values);
                }
                @Override public void onPartialResults(Bundle results){
                    if(!valid())return;ArrayList<String> parts=results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if(parts!=null&&!parts.isEmpty()){heard.setText(l("వింటున్నా: ","सुन रही हूँ: ","Hearing: ")+parts.get(0));}
                }
                @Override public void onEvent(int type,Bundle params){}
            });
            if(page.equals("listen"))screen(l("చెప్పండి","जी, बताइए","I'm listening"),l("ఏం చేయమంటారు?","क्या कर दूँ?","What would you like me to do?"),"");
            Intent input=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            input.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            input.putExtra(RecognizerIntent.EXTRA_LANGUAGE,data.locale());
            input.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,5);
            input.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true);
            if(offline)input.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true);
            listening=true;status(l("మైక్ సిద్ధమవుతోంది…","माइक तैयार हो रहा है…","Preparing microphone…"));
            recognizer.startListening(input);
            // If the engine never emits ready/error, terminate the attempt
            // instead of leaving a permanently listening screen.
            silenceTimer=()->{if(generation==recognitionGeneration&&listening){cancelRecognition();recognitionError(SpeechRecognizer.ERROR_CLIENT);}};
            ui.postDelayed(silenceTimer,15000);
        }catch(Exception failure){cancelRecognition();recognitionError(SpeechRecognizer.ERROR_CLIENT);}
    }
    private void recognitionError(int error){
        if(!foreground||settings)return;
        if(error==SpeechRecognizer.ERROR_NO_MATCH||error==SpeechRecognizer.ERROR_SPEECH_TIMEOUT){
            retry(l("మాట స్పష్టంగా వినిపించలేదు. ఇంకోసారి చెప్పండి.","आवाज़ साफ़ नहीं आई। फिर बोलिए।","No clear speech was detected. Please try once more."));
        }else{
            String reason;
            if(error==SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS)reason=l("మైక్ పర్మిషన్ ఇవ్వాలి.","माइक की अनुमति चाहिए।","Microphone permission is required.");
            else if(error==SpeechRecognizer.ERROR_NETWORK||error==SpeechRecognizer.ERROR_NETWORK_TIMEOUT)reason=l("వాయిస్ సర్వీస్‌కి కనెక్షన్ లేదు.","स्पीच सेवा से कनेक्शन नहीं है।","Speech service network connection failed.");
            else if(error==SpeechRecognizer.ERROR_AUDIO)reason=l("మైక్ పని చేయడం లేదు.","माइक काम नहीं कर रहा।","Microphone audio is unavailable.");
            else if(error==12||error==13)reason=l("ఈ భాష వాయిస్ మోడల్ అందుబాటులో లేదు.","इस भाषा का स्पीच मॉडल उपलब्ध नहीं है।","Selected language recognition model is unavailable.");
            else reason=l("వాయిస్ సర్వీస్ సమస్య. మళ్లీ మైక్ తాకండి.","स्पीच सेवा में दिक्कत है। फिर माइक छूएँ।","Android speech service error. Tap the mic or check settings.");
            home(false);status(reason+" ("+error+")");speak(reason,null,false);
        }
    }
    private void retry(String prompt){
        if(++retries>1){
            home(false);status(l("మళ్లీ మైక్ తాకి ప్రయత్నించండి.","फिर माइक छूकर कोशिश करें।","Tap the microphone to try again."));return;
        }
        status(prompt);speak(prompt,this::startRecognition,true);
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
                if(selected==null||(!v.isNetworkConnectionRequired()&&selected.isNetworkConnectionRequired())||
                  (v.isNetworkConnectionRequired()==selected.isNetworkConnectionRequired()&&v.getQuality()>selected.getQuality()))selected=v;
            }
            if(selected!=null)tts.setVoice(selected);
        }
        tts.setSpeechRate(.92f);tts.setPitch(1f);
    }
    private void stopSpeech(){
        speechGeneration++;speaking=false;ttsAfter=null;expectedUtterance="";
        if(tts!=null&&ttsReady)tts.stop();
    }
    private void speak(String words,Runnable after,boolean remember){
        cancelRecognition();stopSpeech();if(remember)lastPrompt=words;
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
        // Recovery only for a stalled TTS service, not a text-length cutoff.
        ui.postDelayed(()->{if(gen==speechGeneration&&speaking)completeSpeech(expectedUtterance,true);},90000);
    }
    private void completeSpeech(String id,boolean failed){
        if(!speaking||(!id.equals(expectedUtterance)&&!(failed&&id.startsWith("sannidhi-"+speechGeneration+"-"))))return;
        Runnable after=ttsAfter;speaking=false;ttsAfter=null;expectedUtterance="";
        if(failed){stopSpeech();status(l("వాయిస్ ప్లే కాలేదు. స్క్రీన్ చూడండి.","आवाज़ नहीं चली। स्क्रीन देखिए।","Speech playback failed. Read the full prompt."));}
        int gen=speechGeneration;
        if(after!=null)ui.postDelayed(()->{if(gen==speechGeneration&&foreground&&!settings)after.run();},550);
    }

    private void handleResults(List<String> values){
        if(!foreground||settings||recorder!=null)return;
        ArrayList<String> nonempty=new ArrayList<>();
        for(String value:values)if(value!=null&&!value.trim().isEmpty()&&nonempty.size()<5)nonempty.add(value);
        if(nonempty.isEmpty()){recognitionError(SpeechRecognizer.ERROR_NO_MATCH);return;}
        lastHeard=nonempty.get(0);
        status("");heard.setText(l("విన్న మాట: ","सुना: ","Heard: ")+lastHeard);
        if(VoiceRouter.isReplay(lastHeard)&&!lastPrompt.isEmpty()){speak(lastPrompt,this::startRecognition,false);return;}
        if(pending!=null){
            VoiceRouter.Kind decision=VoiceRouter.confirmAlternatives(nonempty,pending.kind);
            if(decision==VoiceRouter.Kind.REJECT){home(false);speak(l("సరే అండి, ఆపేశా.","ठीक है जी।","Okay, canceled."),null,false);return;}
            if(decision==VoiceRouter.Kind.CONFIRM){
                VoiceRouter.Command approved=pending;pending=null;retries=0;execute(approved);return;
            }
            retry(l("ఈ పని చేయమంటారా, వద్దా? స్క్రీన్ మీద ఉన్న మాట చెప్పండి.","करना है या नहीं? स्क्रीन पर लिखा जवाब बोलिए।","Please say the exact confirmation or cancellation shown."));return;
        }
        VoiceRouter.Command command=VoiceRouter.alternatives(nonempty,apps,data.contacts());
        if(command.kind==VoiceRouter.Kind.UNKNOWN||command.kind==VoiceRouter.Kind.AMBIGUOUS){
            retry(command.kind==VoiceRouter.Kind.AMBIGUOUS?
                l("రెండు మాటలు వినిపించాయి. ఒక్క యాప్ లేదా ఒకరి పేరు చెప్పండి.","दो अलग बातें सुनाई दीं। एक नाम बोलिए।","I heard different commands. Say one app or contact name."):
                l("మీ మాట వినిపించింది. ఈ పని ఇంకా అర్థం కాలేదు. యాప్ పేరు లేదా కాల్ చెప్పండి.","आपकी आवाज़ सुनी। यह काम समझ नहीं आया। ऐप का नाम या कॉल बोलिए।","I heard your words, but don't recognise that command. Say an app name or a call."));
            return;
        }
        retries=0;
        switch(command.kind){
            case START: page="listen";speak(l("చెప్పండి.","जी, बोलिए।","Tell me."),this::startRecognition,true);break;
            case STOP:home(false);speak(l("సరే అండి.","ठीक है जी।","Okay."),null,false);break;
            case REPLAY: if(!lastPrompt.isEmpty())speak(lastPrompt,this::startRecognition,false);else home(false);break;
            case STOP_RECORD:home(false);status(l("రికార్డింగ్ లేదు.","रिकॉर्डिंग चालू नहीं है।","There is no active recording."));break;
            case PLAY_RECORDINGS:showRecordings();break;
            default:askConfirmation(command);break;
        }
    }
    private void askConfirmation(VoiceRouter.Command c){
        pending=c;page="confirm";
        String title,positive,speech;
        switch(c.kind){
            case OPEN:
                VoiceRouter.Item app=appFor(c.target);
                if(app==null){home(false);status("App is not installed.");return;}
                String appName=appLabel(app);
                title=l(appName+" ఓపెన్ చేయనా?",appName+" खोल दूँ?","Open "+app.label+"?");
                positive=l("ఓపెన్ చెయ్","खोल दो","Open");break;
            case CALL:
                String name=data.display(c.target);
                title=l(name+"కి కాల్ చేయనా?",name+" को कॉल करूँ?","Call "+data.get("name_"+c.target,c.target)+"?");
                positive=l("కాల్ చెయ్","कॉल करो","Call");break;
            case RECORD:
                title=l("ఆడియో రికార్డ్ చేయనా?","आवाज़ रिकॉर्ड करूँ?","Record your voice?");
                positive=l("రికార్డ్ చెయ్","रिकॉर्ड करो","Record");break;
            case MEDICINE:
                title=l("మాత్ర వేసుకున్నట్టు సేవ్ చేయనా?","दवा लेने की बात सेव करूँ?","Save your reported dose?");
                positive=l("సేవ్ చెయ్","सेव करो","Save");break;
            case FAMILY_ALERT:
                title=l("ఇంట్లో వాళ్లకి చెప్పనా?","घर वालों को बता दूँ?","Prepare a family warning?");
                positive=l("చెప్పు","बता दो","Tell family");break;
            default:home(false);return;
        }
        String negative=l("వద్దు","मत करो","No");
        speech=title+" "+l(positive+" అనండి. లేదంటే, వద్దు అనండి।",positive+" बोलिए। नहीं तो, मत करो बोलिए।","Say "+positive+". Otherwise, say no.");
        screen(title,l("మీరు చెప్పాకే చేస్తాను.","आपके कहने पर ही करूँगी।","I will act only after your confirmation."),positive+"   /   "+negative);
        speak(speech,this::startRecognition,true);
    }
    private void execute(VoiceRouter.Command c){
        switch(c.kind){
            case OPEN: openInstalled(c.target);break;
            case CALL: callContact(c.target);break;
            case RECORD: startRecording();break;
            case MEDICINE: saveDose(c);break;
            case FAMILY_ALERT:home(false);composeFamily("chinna","Sannidhi: Please check a suspected scam message.");break;
            default:home(false);
        }
    }
    private void openInstalled(String pack){
        refreshApps();VoiceRouter.Item app=appFor(pack);
        if(app==null){home(false);status("This app is not currently installed.");return;}
        Intent intent=getPackageManager().getLaunchIntentForPackage(pack);
        if(intent==null){home(false);status("The installed app could not be opened.");return;}
        String name=appLabel(app);page="result";
        String words=l("సరే, "+name+" ఓపెన్ చేస్తున్నా.","ठीक है, "+name+" खोल रही हूँ।","Opening "+name+".");
        screen(words,"","");
        speak(words,()->{home(false);try{startActivity(intent);}catch(Exception e){status("Android could not open "+name);}},true);
    }
    private void callContact(String id){
        String number=data.phone(id);if(number.isEmpty()){
            home(false);status(l("ఈ నంబర్ ముందుగా సెట్టింగ్స్‌లో పెట్టండి.","पहले सेटिंग में नंबर जोड़ें।","Add this person's phone number in caregiver settings."));return;
        }
        boolean direct=data.flag("direct_call",false)&&checkSelfPermission(Manifest.permission.CALL_PHONE)==PackageManager.PERMISSION_GRANTED;
        Intent intent=new Intent(direct?Intent.ACTION_CALL:Intent.ACTION_DIAL,Uri.fromParts("tel",number,null));
        String words=l("సరే, "+data.display(id)+"కి కాల్ చేస్తున్నా.","ठीक है, "+data.display(id)+" को कॉल कर रही हूँ।","Opening the call to "+data.display(id)+".");
        page="result";screen(words,direct?"":l("ఫోన్‌లో కాల్ నొక్కండి.","फ़ोन में कॉल दबाइए।","Press Call in the system dialer."),"");
        speak(words,()->{
            home(false);try{startActivity(intent);}catch(Exception e){status("Phone dialer could not be opened.");}
        },true);
    }
    private void saveDose(VoiceRouter.Command c){
        String stamp=new SimpleDateFormat("dd MMM yyyy, h:mm a",Locale.US).format(new Date());
        data.set("last_dose",stamp);
        if(c.remind)scheduleReminder();
        home(false);String msg=l("సరే, మాత్ర వేసుకున్నట్టు సేవ్ చేశా.","ठीक है, दवा की बात सेव हो गई।","Your reported dose is saved.");
        speak(msg,()->{if(!c.target.isEmpty())composeFamily(c.target,"Sannidhi: The elder reported taking their BP tablet. Please check with them.");},true);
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
        data.set("next_reminder",new SimpleDateFormat("dd MMM, h:mm a",Locale.US).format(time.getTime()));
    }
    private void composeFamily(String id,String message){
        String phone=data.phone(id);
        if(phone.isEmpty()||!phone.startsWith("+")){status("Add an international phone number (+country code) for this person.");return;}
        Uri link=Uri.parse("https://wa.me/"+phone.substring(1)+"?text="+Uri.encode(message));
        Intent open=new Intent(Intent.ACTION_VIEW,link);
        if(appFor("com.whatsapp")!=null)open.setPackage("com.whatsapp");
        else if(appFor("com.whatsapp.w4b")!=null)open.setPackage("com.whatsapp.w4b");
        else{status("WhatsApp is not installed.");return;}
        try{startActivity(open);status("WhatsApp draft opened; review and tap Send.");}catch(Exception e){status("WhatsApp composer unavailable. No message was sent.");}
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
        if(save){status(l("రికార్డింగ్ సేవ్ అయింది.","रिकॉर्डिंग सेव हो गई।","Recording saved. Say Play recordings to listen."));if(foreground)speak(l("రికార్డింగ్ సేవ్ అయింది.","रिकॉर्डिंग सेव हो गई।","Recording saved."),null,false);}
    }
    private void checkAlerts(){
        if(!foreground||settings||page.equals("alert"))return;
        String alert=data.get("pending_alert","");
        if(!alert.isEmpty()){
            data.set("pending_alert","");stopSpeech();cancelRecognition();pending=new VoiceRouter.Command(VoiceRouter.Kind.FAMILY_ALERT);
            page="alert";retries=0;
            String title=l("జాగ్రత్త! మెసేజ్ తెరవకండి","सावधान! मैसेज मत खोलिए","Suspicious message — do not open");
            String body=l("మోసం కావొచ్చు. లింక్ నొక్కకండి.","धोखा हो सकता है। लिंक मत दबाइए।","It may be a scam. Do not tap links.");
            screen(title,body,l("ఇంట్లో వాళ్లకి చెప్పు / వద్దు","घर वालों को बता दो / मत करो","Tell family / No"));
            speak(title+". "+body+" "+l("ఇంట్లో వాళ్లకి చెప్పమంటే చెప్పు అనండి. లేదంటే వద్దు అనండి.","घर वालों को बता दो बोलिए। नहीं तो मत करो बोलिए।","Say tell family, or no."),this::startRecognition,true);
        }else if(page.equals("home")&&!speaking&&!listening&&!data.get("pending_reminder","").isEmpty()){
            data.set("pending_reminder","");String msg=l("మందుల టైమైంది. డాక్టరు చెప్పినట్టే వేసుకోండి.","दवा का वक्त हो गया। डॉक्टर के बताए अनुसार लीजिए।","It's your scheduled medicine time. Follow your prescription.");
            screen(msg,"","");speak(msg,()->home(false),true);
        }
    }
    private void showRecordings(){
        cancelRecognition();stopSpeech();pending=null;settings=true;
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
    private void showSettings(){
        if(recorder!=null){finishRecording(true);}
        cancelRecognition();stopSpeech();releasePlayer();pending=null;settings=true;
        LinearLayout list=settingsLayout("Caregiver settings");
        add(list,text("All settings are stored on this phone. Grant only the permissions you need.",15,GREEN,false),-2);
        EditText elder=field(list,"Elder name",data.elder(),android.text.InputType.TYPE_CLASS_TEXT);
        Spinner language=new Spinner(this);String[] langs={"తెలుగు  ·  Telugu","हिन्दी  ·  Hindi","English"};
        ArrayAdapter<String> adapter=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,langs);language.setAdapter(adapter);
        language.setSelection(data.language().equals("te")?0:data.language().equals("hi")?1:2);
        add(list,text("Speaking language",15,GREEN,true),-2);add(list,language,52);
        Switch offline=new Switch(this);offline.setText("Only on-device speech recognition (if available)");offline.setTextColor(GREEN);offline.setChecked(data.flag("offline",false));add(list,offline,-2);
        add(list,text("The standard Android speech service may use internet. On-device recognition requires a supported language model.",13,GREEN,false),-2);
        ArrayList<EditText> names=new ArrayList<>(),numbers=new ArrayList<>(),aliases=new ArrayList<>();
        String[] ids={"chinna","ramesh","anjali"};
        String[] defaultNames={"Chinna","Ramesh","Anjali"};
        for(int i=0;i<ids.length;i++){
            String id=ids[i];add(list,text("Family contact "+(i+1),18,GREEN,true),-2);
            names.add(field(list,"Name",data.get("name_"+id,defaultNames[i]),android.text.InputType.TYPE_CLASS_TEXT));
            numbers.add(field(list,"Phone with country code (for WhatsApp)",data.get("phone_"+id,""),android.text.InputType.TYPE_CLASS_PHONE));
            aliases.add(field(list,"Additional nickname",data.get("alias_"+id,""),android.text.InputType.TYPE_CLASS_TEXT));
        }
        EditText reminder=field(list,"Evening reminder (24-hour HH:mm)",data.get("reminder_time","21:00"),android.text.InputType.TYPE_CLASS_DATETIME|android.text.InputType.TYPE_DATETIME_VARIATION_TIME);
        Switch direct=new Switch(this);direct.setText("Direct calls after explicit voice confirmation");direct.setTextColor(GREEN);direct.setChecked(data.flag("direct_call",false)&&checkSelfPermission(Manifest.permission.CALL_PHONE)==PackageManager.PERMISSION_GRANTED);add(list,direct,-2);
        direct.setOnCheckedChangeListener((view,checked)->{
            if(checked&&checkSelfPermission(Manifest.permission.CALL_PHONE)!=PackageManager.PERMISSION_GRANTED)requestPermissions(new String[]{Manifest.permission.CALL_PHONE},CALL);
            if(!checked)data.setFlag("direct_call",false);
        });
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
            for(int i=0;i<ids.length;i++){
                String name=names.get(i).getText().toString().trim();
                data.set("name_"+ids[i],name.isEmpty()?defaultNames[i]:name);
                data.set("phone_"+ids[i],numbers.get(i).getText().toString());
                data.set("alias_"+ids[i],aliases.get(i).getText().toString().trim());
            }
            data.setFlag("offline",offline.isChecked());data.set("reminder_time",proposed);
            data.setFlag("direct_call",direct.isChecked()&&checkSelfPermission(Manifest.permission.CALL_PHONE)==PackageManager.PERMISSION_GRANTED);
            data.setFlag("guardian_enabled",guardian.isChecked());
            applyVoice();buildLauncher();home(true);
        });add(list,save,-2);
        add(list,text("Phone test tools",20,GREEN,true),-2);
        add(list,text("Last heard: "+(lastHeard.isEmpty()?"—":lastHeard)+"\nLast dose: "+data.get("last_dose","—")+"\nNext reminder: "+data.get("next_reminder","—"),15,GREEN,false),-2);
        Button system=button("Test Android's system voice input",GREEN);
        system.setOnClickListener(v->{
            buildLauncher();home(true);page="listen";externalVoice=true;
            Intent intent=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE,data.locale());
            intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,5);
            if(data.flag("offline",false)){externalVoice=false;status("System dialog may use online speech. Disable offline-only mode before using it.");home(false);return;}
            try{startActivityForResult(intent,SYSTEM_VOICE);}catch(Exception e){externalVoice=false;home(false);status("Android system recognition dialog unavailable.");}
        });add(list,system,-2);
        Button test=button("Test a suspected scam warning",GREEN);
        test.setOnClickListener(v->{buildLauncher();home(true);data.set("pending_alert",Long.toString(System.currentTimeMillis()));checkAlerts();});add(list,test,-2);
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
            if(!allowed)data.setFlag("direct_call",false);
            Toast.makeText(this,allowed?"Permission granted. Save settings to enable direct calls.":"Direct calls disabled; the dialer is still available.",Toast.LENGTH_LONG).show();
        }else if(code==NOTIFY&&!allowed)Toast.makeText(this,"Background safety and medicine notifications will be unavailable.",Toast.LENGTH_LONG).show();
    }
    @Override public void onActivityResult(int code,int result,Intent intent){
        super.onActivityResult(code,result,intent);
        if(code==SYSTEM_VOICE){
            externalVoice=false;
            ArrayList<String> values=result==RESULT_OK&&intent!=null?intent.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS):null;
            ui.postDelayed(()->{if(foreground){if(values!=null)handleResults(values);else{home(false);status("System voice test canceled.");}}},350);
        }
    }
    @Override protected void onResume(){
        super.onResume();foreground=true;refreshApps();
        if(!settings&&recorder==null&&!externalVoice&&!requestingMic)checkAlerts();
    }
    @Override protected void onPause(){
        super.onPause();foreground=false;cancelRecognition();stopSpeech();releasePlayer();
        if(recorder!=null)finishRecording(true);
        // Never leave a pending authorization when the elder leaves the app.
        if(!settings&&!externalVoice&&!requestingMic)home(false);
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
