package org.sannidhi.nativeapp;

import java.text.Normalizer;
import java.util.*;

/** Pure local command parser. Only completed, unambiguous speech may
 * initiate a direct action; a partial transcript is never authorization. */
public final class VoiceRouter {
    public enum Kind { UNKNOWN, AMBIGUOUS, START, STOP, REPLAY, OPEN, CALL, RECORD,
        STOP_RECORD, MEDICINE, FAMILY_ALERT, PLAY_RECORDINGS, SCAN_MESSAGES, SET_ALARM, ALARM_TIME_NEEDED,
        SET_TIMER, TIMER_DURATION_NEEDED, DISMISS_ALARM, DISMISS_ALARM_TIME_NEEDED, SNOOZE_ALARM, DISMISS_EXPIRED_TIMERS,
        SHOW_ALARMS, MANAGE_ALARMS, SHOW_TIMERS, MANAGE_TIMERS, TELL_TIME, TELL_DATE, BATTERY,
        FLASHLIGHT, VOLUME, WIFI_SETTINGS, BLUETOOTH_SETTINGS, INTERNET_SETTINGS, CAMERA,
        SHOW_MESSAGES, SHOW_CALLS, SHOW_SETTINGS, SHOW_HISTORY, SMS_DRAFT, WHATSAPP_DRAFT, MEDIA_VIDEO, MEDIA_MUSIC, MEDIA_CONTROL, PHOTO_CAPTURE, SHOW_PHOTOS, ADD_ROUTINE, SHOW_ROUTINES, OPEN_ROUTINE, SHOW_HELP, SHOW_APPS, SHOW_CONTACTS, SHOW_WARNINGS, DISPLAY_SETTINGS, SET_THEME, WEB_SEARCH, MAP_SEARCH, NEWS, ANSWER, CHECK_NOTIFICATIONS, CONTACT_NUMBER, OWN_NUMBER }
    public static final class Item {
        public final String id, label;
        public final List<String> aliases;
        public Item(String id, String label, String... aliases) {
            this.id=id; this.label=label;
            this.aliases=new ArrayList<>(Arrays.asList(aliases)); this.aliases.add(label);
        }
    }
    public static final class Command {
        public final Kind kind;
        public final String target;
        public final boolean remind;
        public final String message;
        public Command(Kind kind){this(kind,"",false);}
        public Command(Kind kind,String target){this(kind,target,false);}
        public Command(Kind kind,String target,boolean remind){
            this(kind,target,remind,"");
        }
        public Command(Kind kind,String target,boolean remind,String message){
            this.kind=kind;this.target=target;this.remind=remind;this.message=message;
        }
        String key(){return kind+"|"+target+"|"+remind+"|"+message;}
    }
    static String norm(String s){
        return Normalizer.normalize(s==null?"":s,Normalizer.Form.NFKC)
            .toLowerCase(Locale.ROOT).replaceAll("[\\u200c\\u200d]","")
            .replaceAll("[\\p{P}\\p{S}]"," ").replaceAll("\\s+"," ").trim();
    }
    static boolean eq(String text,String... variants){
        String s=norm(text);
        for(String word:variants)if(s.equals(norm(word)))return true;
        return false;
    }
    static boolean has(String s,String... variants){
        for(String item:variants){
            String w=norm(item);
            if(w.isEmpty())continue;
            if((" "+s+" ").contains(" "+w+" "))return true;
            if(w.matches(".*[\\u0900-\\u097F\\u0C00-\\u0C7F].*")&&s.contains(w))return true;
        }
        return false;
    }
    private static String correction(String s) {
        int best=-1,end=0;
        for(String w:new String[]{"actually no","actually","i mean","sorry","kaadu","kadu","కాదు","नहीं","nahi","instead"}){
            int i=(" "+s+" ").lastIndexOf(" "+norm(w)+" ");
            if(i>=0&&i+norm(w).length()>end){best=i;end=i+norm(w).length();}
        }
        return best<0?s:s.substring(Math.min(end,s.length())).trim();
    }
    private static List<Item> matches(String s,List<Item> list){
        List<Item> out=new ArrayList<>();
        for(Item i:list)if(has(s,i.aliases.toArray(new String[0])))out.add(i);
        // Prefer a more specific matching label only when the longer
        // name actually occurs in the command, and retain unrelated conflicts.
        List<Item> snapshot=new ArrayList<>(out);
        out.removeIf(item->snapshot.stream().anyMatch(other->other!=item&&
            norm(other.label).startsWith(norm(item.label)+" ")&&has(s,other.aliases.toArray(new String[0]))));
        return out;
    }
    private static List<Item> contactMatches(String text,List<Item> list){return contactMatches(text,list,false);}
    private static List<Item> contactMatches(String text,List<Item> list,boolean numberLookup){
        Map<Item,String> best=new LinkedHashMap<>();String padded=" "+text+" ";
        for(Item item:list){
            for(String alias:item.aliases){
                String w=norm(alias);if(w.isEmpty())continue;
                boolean matched=padded.contains(" "+w+" ");
                if(!matched)for(String end:new String[]{"కి","కు","కీ","గారికి","ki","ku","को","के","जी"}){
                    if(padded.contains(" "+w+end+" ")){matched=true;break;}
                }
                if(!matched&&numberLookup)for(String end:new String[]{"గారి","యొక్క","ది","వి","నంబర్","నెంబర్","నంబరు","ka","ki","gari","का","की","के","जीका","नंबर","नम्बर"}){
                    if(padded.contains(" "+w+end+" ")){matched=true;break;}
                }
                if(matched&&(best.get(item)==null||w.length()>best.get(item).length()))best.put(item,w);
            }
        }
        List<Item> out=new ArrayList<>(best.keySet());
        List<Item> snapshot=new ArrayList<>(out);
        out.removeIf(item->snapshot.stream().anyMatch(other->other!=item&&best.get(other).length()>best.get(item).length()
            &&(" "+best.get(other)+" ").contains(" "+best.get(item)+" ")));
        return out;
    }
    static boolean isCallRequest(String text){
        return !PhoneNumberCommands.requested(text)&&NaturalCommands.explicitCall(text);
    }
    static Command contactByName(List<String> texts,float[] scores,List<Item> contacts){
        return contactByName(texts,scores,contacts,Kind.CALL);
    }
    static Command contactByName(List<String> texts,float[] scores,List<Item> contacts,Kind kind){
        if(texts==null||texts.isEmpty())return new Command(Kind.UNKNOWN);
        List<String> names=new ArrayList<>();
        for(int i=0;i<texts.size();i++){
            String t=texts.get(i);
            Command parsed=parse(t,Collections.emptyList(),contacts);
            if(parsed.kind==Kind.STOP)return new Command(Kind.STOP);
            List<Item> found=contactMatches(norm(t),contacts,kind==Kind.CONTACT_NUMBER);
            if(found.size()!=1){if(i==0)return new Command(found.isEmpty()?Kind.UNKNOWN:Kind.AMBIGUOUS);continue;}
            if(i==0||score(scores,i)<0||score(scores,0)<0||score(scores,i)>=Math.max(.35f,score(scores,0)-.25f))names.add(found.get(0).id);
        }
        if(names.isEmpty()||(score(scores,0)>=0&&score(scores,0)<.35f))return new Command(Kind.UNKNOWN);
        if(new HashSet<>(names).size()!=1)return new Command(Kind.AMBIGUOUS);
        return new Command(kind,names.get(0));
    }
    static boolean isOpenRequest(String text){
        return NaturalCommands.openRequest(text);
    }
    /** Only for explicit app-open commands with no exact result. Never used
     * for calls, recordings, payments, or other actions. A unique near-match
     * may resolve a minor recognizer spelling error in an installed app. */
    static Command fuzzyInstalledApp(String text,List<Item> apps){
        String s=NaturalCommands.canonical(norm(text));
        if(!isOpenRequest(s)||has(s,"no","not","never","don't","dont","cancel","వద్దు","చేయకు","मत","नहीं","and","or","మరియు","और"))return new Command(Kind.UNKNOWN);
        String target=" "+s+" ";
        for(String w:new String[]{"open","launch","to","please","the","app","application","take me to","go to","switch to","bring up","ఓపెన్","ఓపెను","తెరువు","తెరవండి","తెరచు","తెరిచి పెట్టు","చెయ్","చేయి","చెయ్యి","చేయండి","खोलो","खोल दो","खोल","ओपन","करो","kholo","khol do","kholiye","kholna","teruvu","teravandi","terichey","terichi pettu","chey","cheyyi","karo","chayandi"}){
            target=target.replace(" "+norm(w)+" "," ");
        }
        String needle=compact(target);
        if(needle.length()<5||needle.length()>32)return new Command(Kind.UNKNOWN);
        int best=99;String winner="";boolean tie=false;
        int allowed=needle.length()>=9?2:1;
        for(Item item:apps){
            int local=99;
            for(String alias:item.aliases){
                String n=compact(norm(alias));
                if(n.length()<5||Math.abs(n.length()-needle.length())>allowed)continue;
                local=Math.min(local,distance(needle,n));
            }
            if(local<best){best=local;winner=item.id;tie=false;}
            else if(local==best&&!item.id.equals(winner))tie=true;
        }
        return best<=allowed&&!tie?new Command(Kind.OPEN,winner):new Command(tie&&best<=allowed?Kind.AMBIGUOUS:Kind.UNKNOWN);
    }
    private static String compact(String text){return text.replaceAll("[^\\p{L}\\p{M}\\p{N}]","");}
    private static int distance(String a,String b){
        int[] prev=new int[b.length()+1];for(int j=0;j<prev.length;j++)prev[j]=j;
        for(int i=1;i<=a.length();i++){
            int[] next=new int[b.length()+1];next[0]=i;
            for(int j=1;j<=b.length();j++)next[j]=Math.min(Math.min(next[j-1]+1,prev[j]+1),prev[j-1]+(a.charAt(i-1)==b.charAt(j-1)?0:1));
            prev=next;
        }
        return prev[b.length()];
    }
    private static Command messageDraft(String text,List<Item> contacts){
        java.util.regex.Matcher marker=java.util.regex.Pattern.compile("(?i)(?:\\bsaying\\b|\\bwith the message\\b|\\bmessage body\\b|\\bwith text\\b|\\bmessage that\\b|అని చెప్పు|అని మెసేజ్|लिखो|लिखकर भेजो)\\s*[:,-]?\\s*").matcher(text);
        if(!marker.find())return null;
        String header=norm(text.substring(0,marker.start())),body=text.substring(marker.end()).trim();
        if(!NaturalCommands.messageRequest(NaturalCommands.canonical(header)))return null;
        if(has(header,"don't","do not","not","cancel","వద్దు","పంపకు","मत","नहीं"))return new Command(Kind.STOP);
        List<Item> found=contactMatches(header,contacts);
        if(found.size()!=1||body.isEmpty())return new Command(found.size()>1?Kind.AMBIGUOUS:Kind.UNKNOWN);
        boolean wa=has(header,"whatsapp","whats app","వాట్సాప్","వాట్సప్","व्हाट्सऐप","वॉट्सऐप");
        return new Command(wa?Kind.WHATSAPP_DRAFT:Kind.SMS_DRAFT,found.get(0).id,false,body);
    }
    public static Command parse(String text,List<Item> apps,List<Item> contacts){
        String s=NaturalCommands.canonical(norm(text));
        Command draft=messageDraft(text==null?"":text,contacts);if(draft!=null)return draft;
        if(eq(s,"start","స్టార్ట్","మొదలు","शुरू","स्टार्ट","shuru"))return new Command(Kind.START);
        if(eq(s,"stop","no","cancel","vaddu","వద్దు","వద్దండి","ఆపు","రద్దు","मत करो","नहीं","रुको","बस","rehne do","रहने दो"))return new Command(Kind.STOP);
        if(eq(s,"repeat","malli cheppu","మళ్లీ చెప్పు","మళ్ళీ చెప్పు","మరోసారి చెప్పు","మళ్ళీ చెప్పండి","ఇంకోసారి చెప్పు","फिर से बोलो","फिर बोलो","dobara bolo"))return new Command(Kind.REPLAY);
        if(has(s,"don't","do not","dont","never","చేయకు","చెయ్యకు","తెరవకు","मत खोलो","मत लगाओ","मत करना","मत करो","నాకు వద్దు")&&!has(s,"actually","i mean","instead","కాదు"))
            return new Command(Kind.STOP);
        if(has(s,"stop recording","recording stop","recording aapu","రికార్డింగ్ ఆపు","రికార్డింగ్ ఆపేయ్","ఆడియో ఆపు","रिकॉर्डिंग बंद","रिकॉर्डिंग रोक","recording band"))return new Command(Kind.STOP_RECORD);
        if(has(s,"play recordings","my recordings","recordings chupinchu","రికార్డింగ్స్","రికార్డింగ్ చూపించు","रिकॉर्डिंग दिखाओ","रिकॉर्डिंग सुनाओ"))return new Command(Kind.PLAY_RECORDINGS);
        // Read-only queries such as "check whether there are fake messages or not"
        // are not cancellation commands.
        Command requested=NaturalCommands.parse(s);
        Command query=EverydayCommands.query(s);
        if(query!=null&&query.kind==Kind.SCAN_MESSAGES&&(requested==null||requested.kind!=Kind.SHOW_WARNINGS)&&has(s,"or not","లేదా","या नहीं"))return query;
        String active=correction(s);
        if(has(s,"don't","do not","dont","never","చేయకు","చెయ్యకు","తెరవకు","मत खोलो","मत लगाओ","मत करना","मत करो","నాకు వద్దు")
            ||has(active,"no","not","vaddu","వద్దు","వద్దండి","मत","nahi","नहीं","रहने दो","మానేయ్")
            ||s.endsWith(" కాదు")||s.endsWith(" नहीं")||s.endsWith(" nahi"))return new Command(Kind.STOP);
        // Look up private phone numbers locally before call, dialer,
        // contacts UI, web search or the conversational model.
        if(!NaturalCommands.messageRequest(s)){
            boolean numberRequest=PhoneNumberCommands.requested(s);
            if(numberRequest||PhoneNumberCommands.bareContactNumber(s)){
                List<Item> found=contactMatches(active,contacts,true);
                if(numberRequest&&PhoneNumberCommands.ownOnly(s)&&found.isEmpty())return new Command(Kind.OWN_NUMBER);
                if(numberRequest||!found.isEmpty()){
                    if(found.size()>1)return new Command(Kind.AMBIGUOUS);
                    return new Command(Kind.CONTACT_NUMBER,found.size()==1?found.get(0).id:"");
                }
            }
        }
        if(requested!=null&&(requested.kind==Kind.SHOW_WARNINGS||requested.kind==Kind.WEB_SEARCH||requested.kind==Kind.MAP_SEARCH))return requested;
        if(!has(active,"cancel")&&!NaturalCommands.messageRequest(s)&&!isCallRequest(s)&&!NotificationCommands.requested(s)){
            Command news=NewsCommands.parse(s);if(news!=null)return news;
        }
        if(!NaturalCommands.messageRequest(s)&&!has(s,"on youtube","from youtube","యూట్యూబ్‌లో","यूट्यूब पर")){
            Command clock=ClockCommands.manage(text,s);
            if(clock!=null)return isCallRequest(s)?new Command(Kind.AMBIGUOUS):clock;
        }
        if(has(active,"cancel"))return new Command(Kind.STOP);
        if(query!=null&&query.kind==Kind.SCAN_MESSAGES)return query;
        if(NotificationCommands.requested(s)&&requested==null)return new Command(Kind.CHECK_NOTIFICATIONS);
        if(query!=null)return query;
        if(requested==null&&ConversationRules.question(text))return new Command(Kind.ANSWER,"",false,text.trim());
        if(NaturalCommands.messageRequest(s)){
            List<Item> people=contactMatches(s,contacts);
            if(people.size()!=1)return new Command(people.size()>1?Kind.AMBIGUOUS:Kind.UNKNOWN);
            boolean wa=has(s,"whatsapp","whats app","వాట్సాప్","వాట్సప్","व्हाट्सऐप","वॉट्सऐप");
            // If no clear body delimiter was heard, open the named recipient's
            // composer without falsely claiming text was understood or sent.
            return new Command(wa?Kind.WHATSAPP_DRAFT:Kind.SMS_DRAFT,people.get(0).id,false,"");
        }
        Command routine=RoutineCommands.parse(text,s,apps);if(routine!=null)return routine;
        Command natural=requested;
        if(natural!=null&&(natural.kind==Kind.WEB_SEARCH||natural.kind==Kind.MAP_SEARCH))return natural;
        Command media=MediaCommands.parse(s,apps);if(media!=null)return media;
        if(VideoCatalog.exact(s)!=null)return new Command(Kind.MEDIA_VIDEO,MediaCommands.YOUTUBE,false,s);
        if(has(s,"take a photo","take photo","click a photo","click photo","capture photo","capture a photo","take a picture","click a picture","take picture","click picture","take a pic","take pic","click a pic","capture a picture","take my photo","click my photo","take a selfie","selfie","ఫోటో తీయి","ఫోటో తీయండి","ఫోటో తీయ్","ఫోటో క్లిక్","ఫోటో తీసి","ఫోటో తీసుకో","ఫోటో తీసుకోండి","ఫొటో తీయి","photo teeyi","photo tiyyi","photo teeyandi","photo theeyi","photo teesey","photo thisko","సెల్ఫీ","फोटो खींचो","फोटो लो","फोटो क्लिक","फ़ोटो खींचो","फ़ोटो लो","फोटो खींचिए","photo kheecho","photo lo","सेल्फी")){
            boolean front=has(s,"selfie","front camera","సెల్ఫీ","ఫ్రంట్ కెమెరా","सेल्फी","फ्रंट कैमरा");
            return new Command(Kind.PHOTO_CAPTURE,front?"front":"back");
        }
        if(has(s,"show photos","show my photos","show pictures","show my pictures","view photos","view pictures","open gallery","open photos","show gallery","ఫోటోలు చూపించు","ఫొటోలు చూపించు","ఫోటోలు చూడు","ఫోటోలు తెరువు","photos chupinchu","gallery chupinchu","గ్యాలరీ చూపించు","फोटो दिखाओ","गैलरी दिखाओ","मेरी फोटो दिखाओ","photos dikhao"))return new Command(Kind.SHOW_PHOTOS);
        if(has(s,"record audio","start recording","record my voice","record voice","record sound","record my audio","make a recording","start voice recording","start audio recording","record a voice note","audio record","record chey","recording start","ఆడియో రికార్డ్","ఆడియో రికార్డింగ్","వాయిస్ రికార్డ్","వాయిస్ రికార్డింగ్","మాటలు రికార్డ్","రికార్డింగ్ స్టార్ట్","రికార్డ్ చెయ్","రికార్డ్ చేయి","రికార్డింగ్ మొదలుపెట్టు","ఆవాజ్ రికార్డ్","रिकॉर्ड करो","रिकॉर्डिंग शुरू","आवाज़ रिकॉर्ड","ऑडियो रिकॉर्ड","voice record karo","recording shuru karo","आवाज रिकॉर्ड","audio record karo"))return new Command(Kind.RECORD);
        if(eq(s,"tell family","alert family","family ki cheppu","ఇంట్లో వాళ్లకి చెప్పు","ఇంట్లో వాళ్ళకి చెప్పు","ఫ్యామిలీకి చెప్పు","घर वालों को बता दो","घर वालों को बताओ"))return new Command(Kind.FAMILY_ALERT);
        boolean medicine=has(s,"bp tablet","bp medicine","బీపీ","బిపి","बीपी","blood pressure");
        boolean taken=has(s,"took","taken","vesukunna","vesukunnanu","teesukunna","వేసుకున్నా","వేసుకున్నాను","తీసుకున్నా","తీసుకున్నాను","खा ली","ले ली","ले लिया","खाई","kha li","le li");
        if(medicine&&taken&&!has(s,"not taken","maybe","not sure","వేసుకోలేదు","తీసుకోలేదు","नहीं ली","शायद")){
            List<Item> who=contactMatches(s,contacts);
            boolean tell=has(s,"tell","cheppu","చెప్పు","చెప్పండి","बता","बताओ");
            if(tell&&who.size()!=1)return new Command(Kind.AMBIGUOUS);
            return new Command(Kind.MEDICINE,tell?who.get(0).id:"",has(s,"remind","gurthu","gurtu","గుర్తు","రాత్రి","night","याद","रात"));
        }
        if(natural!=null&&natural.kind==Kind.SET_THEME)return natural;
        Command everyday=EverydayCommands.parse(text,s);
        if(everyday!=null)return everyday;
        if(natural!=null)return natural;
        if(isOpenRequest(s)||s.startsWith("start ")||s.startsWith("run ")){
            List<Item> found=matches(correction(s),apps);
            if(found.size()==1)return new Command(Kind.OPEN,found.get(0).id);
            if(found.isEmpty()&&has(s,"camera","కెమెరా","कैमरा"))return new Command(Kind.CAMERA);
            return new Command(found.isEmpty()?Kind.UNKNOWN:Kind.AMBIGUOUS);
        }
        if(isCallRequest(s)){
            // A conversation about a past/missed call is not a dial command.
            String command=correction(s);
            if(has(command,"missed call","got a call","received a call","incoming call","called me","call history","call log","call from","కాల్ వచ్చింది","కాల్ వచ్చిందా","మిస్డ్ కాల్","कॉल आया","मिस्ड कॉल","फोन आया"))
                return new Command(Kind.UNKNOWN);
            List<Item> found=contactMatches(correction(s),contacts);
            if(found.size()==1)return new Command(Kind.CALL,found.get(0).id);
            return new Command(found.isEmpty()?Kind.UNKNOWN:Kind.AMBIGUOUS);
        }
        // A bare exact installed app name is a low-risk open command.
        // A bare family nickname never initiates a phone call.
        List<Item> exactApps=new ArrayList<>();
        for(Item i:apps)if(eq(s,i.aliases.toArray(new String[0])))exactApps.add(i);
        if(exactApps.size()==1)return new Command(Kind.OPEN,exactApps.get(0).id);
        if(exactApps.size()>1)return new Command(Kind.AMBIGUOUS);
        return new Command(Kind.UNKNOWN);
    }

    /** Use a clear command from alternative recognition candidates, instead
     * of rejecting every transcript with a missing or low vendor score.
     * Different actionable interpretations are never guessed. */
    public static Command alternatives(List<String> texts,List<Item> apps,List<Item> contacts){
        LinkedHashMap<String,Command> valid=new LinkedHashMap<>();
        for(String text:texts){
            Command c=parse(text,apps,contacts);
            if(c.kind==Kind.AMBIGUOUS)return c;
            if(c.kind!=Kind.UNKNOWN)valid.putIfAbsent(c.key(),c);
        }
        if(valid.isEmpty())return new Command(Kind.UNKNOWN);
        if(valid.size()>1)return new Command(Kind.AMBIGUOUS);
        return valid.values().iterator().next();
    }
    /**
     * Choose a completed transcript, not a partial result. Highest-ranked
     * speech must agree with any credible conflicting alternative. Calls,
     * recordings and medicine logs must be explicit in the primary result,
     * and a reported very low confidence must not cause a side effect.
     */
    public static Command finalCommand(List<String> texts,float[] scores,List<Item> apps,List<Item> contacts){
        if(texts==null||texts.isEmpty())return new Command(Kind.UNKNOWN);
        Command first=parse(texts.get(0),apps,contacts);
        if(first.kind==Kind.STOP)return first;
        if(first.kind==Kind.AMBIGUOUS)return first;
        List<String> credible=new ArrayList<>();
        for(int i=0;i<texts.size();i++){
            if(i>0){
                Command alternative=parse(texts.get(i),apps,contacts);Kind candidate=alternative.kind;
                if((first.kind==Kind.ANSWER||first.kind==Kind.NEWS)&&candidate==Kind.ANSWER)continue;
                if((first.kind==Kind.MEDIA_VIDEO||first.kind==Kind.MEDIA_MUSIC)&&candidate==first.kind&&first.target.equals(alternative.target)&&!first.message.isEmpty())continue;
                // A clearly spoken recipe/tutorial wins over another
                // hypothesis that merely lost the topic word. Explicit
                // provider conflicts, cancel, calls and other actions stay ambiguous.
                if(first.kind==Kind.MEDIA_VIDEO&&candidate==Kind.MEDIA_MUSIC&&alternative.target.isEmpty()&&!first.message.isEmpty()&&MediaCommands.videoTopic(norm(texts.get(0)))&&!MediaCommands.explicitMusic(norm(texts.get(i))))continue;
                if((first.kind==Kind.SET_ALARM&&candidate==Kind.ALARM_TIME_NEEDED)||(first.kind==Kind.SET_TIMER&&candidate==Kind.TIMER_DURATION_NEEDED)
                    ||(first.kind==Kind.DISMISS_ALARM&&candidate==Kind.DISMISS_ALARM_TIME_NEEDED))continue;
            }
            if(credible(scores,i))credible.add(texts.get(i));
        }
        Command best=alternatives(credible,apps,contacts);
        if(best.kind==Kind.AMBIGUOUS)return best;
        if(best.kind==Kind.STOP&&first.kind!=Kind.STOP)return new Command(Kind.UNKNOWN);
        if(best.kind==Kind.CONTACT_NUMBER||best.kind==Kind.OWN_NUMBER||best.kind==Kind.CALL||best.kind==Kind.RECORD||best.kind==Kind.MEDICINE||best.kind==Kind.FAMILY_ALERT||best.kind==Kind.SET_ALARM||best.kind==Kind.SET_TIMER||best.kind==Kind.DISMISS_ALARM||best.kind==Kind.SNOOZE_ALARM||best.kind==Kind.DISMISS_EXPIRED_TIMERS||best.kind==Kind.FLASHLIGHT||best.kind==Kind.VOLUME||best.kind==Kind.SMS_DRAFT||best.kind==Kind.WHATSAPP_DRAFT||best.kind==Kind.PHOTO_CAPTURE||best.kind==Kind.ADD_ROUTINE||best.kind==Kind.SET_THEME||best.kind==Kind.WEB_SEARCH||best.kind==Kind.MAP_SEARCH||best.kind==Kind.ANSWER){
            if(!first.key().equals(best.key())||!primaryConfident(scores))return new Command(Kind.AMBIGUOUS);
        }
        if(first.kind!=Kind.UNKNOWN&&!first.key().equals(best.key()))return new Command(Kind.AMBIGUOUS);
        return best;
    }
    static boolean credible(float[] scores,int index){
        float top=score(scores,0),candidate=score(scores,index);
        return index==0||candidate<0||top<0||candidate>=Math.max(0.35f,top-0.25f);
    }
    static boolean primaryConfident(float[] scores){
        float top=score(scores,0);
        return top<0||top>=0.45f;
    }
    private static float score(float[] values,int index){
        if(values==null||index>=values.length||Float.isNaN(values[index])||values[index]<0||values[index]>1)return -1;
        return values[index];
    }

    public static boolean isReplay(String s){return parse(s,Collections.emptyList(),Collections.emptyList()).kind==Kind.REPLAY;}
}
