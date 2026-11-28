package org.sannidhi.nativeapp;

import java.text.Normalizer;
import java.util.*;

/** Pure local command parser. Only completed, unambiguous speech may
 * initiate a direct action; a partial transcript is never authorization. */
public final class VoiceRouter {
    public enum Kind { UNKNOWN, AMBIGUOUS, START, STOP, REPLAY, OPEN, CALL, RECORD,
        STOP_RECORD, MEDICINE, FAMILY_ALERT, CONFIRM, REJECT, PLAY_RECORDINGS }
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
        public Command(Kind kind){this(kind,"",false);}
        public Command(Kind kind,String target){this(kind,target,false);}
        public Command(Kind kind,String target,boolean remind){
            this.kind=kind; this.target=target; this.remind=remind;
        }
        String key(){return kind+"|"+target+"|"+remind;}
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
        // Prefer longer explicit app labels, e.g. Google Maps over Google.
        out.removeIf(item->out.size()>1&&item.label.equalsIgnoreCase("Google")&&
            out.stream().anyMatch(other->other!=item&&other.label.startsWith("Google ")));
        return out;
    }
    public static Command parse(String text,List<Item> apps,List<Item> contacts){
        String s=norm(text);
        if(eq(s,"start","స్టార్ట్","మొదలు","शुरू","स्टार्ट","shuru"))return new Command(Kind.START);
        if(eq(s,"stop","no","cancel","vaddu","వద్దు","వద్దండి","ఆపు","రద్దు","मत करो","नहीं","रुको","बस","rehne do","रहने दो"))return new Command(Kind.STOP);
        if(eq(s,"repeat","malli cheppu","మళ్లీ చెప్పు","మళ్ళీ చెప్పు","మరోసారి చెప్పు","फिर से बोलो","फिर बोलो","dobara bolo"))return new Command(Kind.REPLAY);
        if(has(s,"stop recording","recording stop","recording aapu","రికార్డింగ్ ఆపు","రికార్డింగ్ ఆపేయ్","ఆడియో ఆపు","रिकॉर्डिंग बंद","रिकॉर्डिंग रोक","recording band"))return new Command(Kind.STOP_RECORD);
        if(has(s,"play recordings","my recordings","recordings chupinchu","రికార్డింగ్స్","రికార్డింగ్ చూపించు","रिकॉर्डिंग दिखाओ","रिकॉर्डिंग सुनाओ"))return new Command(Kind.PLAY_RECORDINGS);
        String active=correction(s);
        if(has(s,"don't","do not","dont","never","చేయకు","చెయ్యకు","తెరవకు","मत खोलो","मत लगाओ","मत करना","मत करो","నాకు వద్దు")
            ||has(active,"no","not","cancel","vaddu","వద్దు","వద్దండి","मत","nahi","नहीं","रहने दो","మానేయ్")
            ||s.endsWith(" కాదు")||s.endsWith(" नहीं")||s.endsWith(" nahi"))return new Command(Kind.STOP);
        if(has(s,"record audio","start recording","record my voice","record voice","audio record","record chey","recording start","ఆడియో రికార్డ్","ఆడియో రికార్డింగ్","రికార్డింగ్ స్టార్ట్","రికార్డ్ చెయ్","రికార్డ్ చేయి","రికార్డింగ్ మొదలుపెట్టు","ఆవాజ్ రికార్డ్","रिकॉर्ड करो","रिकॉर्डिंग शुरू","आवाज़ रिकॉर्ड","आवाज रिकॉर्ड","audio record karo"))return new Command(Kind.RECORD);
        if(eq(s,"tell family","alert family","family ki cheppu","ఇంట్లో వాళ్లకి చెప్పు","ఇంట్లో వాళ్ళకి చెప్పు","ఫ్యామిలీకి చెప్పు","घर वालों को बता दो","घर वालों को बताओ"))return new Command(Kind.FAMILY_ALERT);
        boolean medicine=has(s,"bp tablet","bp medicine","బీపీ","బిపి","बीपी","blood pressure");
        boolean taken=has(s,"took","taken","vesukunna","vesukunnanu","teesukunna","వేసుకున్నా","వేసుకున్నాను","తీసుకున్నా","తీసుకున్నాను","खा ली","ले ली","ले लिया","खाई","kha li","le li");
        if(medicine&&taken&&!has(s,"not taken","maybe","not sure","వేసుకోలేదు","తీసుకోలేదు","नहीं ली","शायद")){
            List<Item> who=matches(s,contacts);
            boolean tell=has(s,"tell","cheppu","చెప్పు","చెప్పండి","बता","बताओ");
            if(tell&&who.size()!=1)return new Command(Kind.AMBIGUOUS);
            return new Command(Kind.MEDICINE,tell?who.get(0).id:"",has(s,"remind","gurthu","gurtu","గుర్తు","రాత్రి","night","याद","रात"));
        }
        if(has(s,"open","launch","ఓపెన్","ఓపెను","తెరువు","తెరవండి","खोलो","खोल दो","खोल","ओपन","kholo","khol do")){
            List<Item> found=matches(correction(s),apps);
            if(found.size()==1)return new Command(Kind.OPEN,found.get(0).id);
            return new Command(found.isEmpty()?Kind.UNKNOWN:Kind.AMBIGUOUS);
        }
        if(has(s,"call","phone","dial","కాల్","ఫోన్","कॉल","फोन","फ़ोन","call chey")){
            List<Item> found=matches(correction(s),contacts);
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
        float top=score(scores,0);
        List<String> credible=new ArrayList<>();
        for(int i=0;i<texts.size();i++){
            float v=score(scores,i);
            if(i==0||v<0||top<0||v>=Math.max(0.35f,top-0.25f))credible.add(texts.get(i));
        }
        Command best=alternatives(credible,apps,contacts);
        if(best.kind==Kind.AMBIGUOUS)return best;
        if(best.kind==Kind.CALL||best.kind==Kind.RECORD||best.kind==Kind.MEDICINE||best.kind==Kind.FAMILY_ALERT){
            if(!first.key().equals(best.key())||(top>=0&&top<0.45f))return new Command(Kind.AMBIGUOUS);
        }
        if(first.kind!=Kind.UNKNOWN&&!first.key().equals(best.key()))return new Command(Kind.AMBIGUOUS);
        return best;
    }
    private static float score(float[] values,int index){
        if(values==null||index>=values.length||Float.isNaN(values[index])||values[index]<0||values[index]>1)return -1;
        return values[index];
    }

    public static boolean isReplay(String s){return parse(s,Collections.emptyList(),Collections.emptyList()).kind==Kind.REPLAY;}
    public static Kind confirmation(String text,Kind pending){
        if(eq(text,"no","stop","cancel","vaddu","వద్దు","వద్దండి","ఆపు","కాల్ చేయకు","ఓపెన్ చేయకు","मत करो","नहीं","रहने दो","mat karo","no thanks"))return Kind.REJECT;
        boolean yes=false;
        if(pending==Kind.OPEN)yes=eq(text,"open","open it","open chey","open cheyyi","ఓపెన్ చెయ్","ఓపెన్ చేయి","ఓపెన్ చేయండి","తెరువు","खोल दो","खोलो","ओपन करो","khol do");
        if(pending==Kind.CALL)yes=eq(text,"call","call chey","call cheyyi","కాల్ చెయ్","కాల్ చేయి","కాల్ చెయ్యి","కాల్ చేయండి","phone chey","ఫోన్ చెయ్","ఫోన్ చేయి","फ़ोन लगा दो","कॉल करो","फोन करो","call karo");
        if(pending==Kind.RECORD)yes=eq(text,"record","record audio","start recording","రికార్డ్ చెయ్","రికార్డ్ చేయి","రికార్డింగ్ మొదలుపెట్టు","रिकॉर्ड करो","रिकॉर्डिंग शुरू करो","record karo");
        if(pending==Kind.MEDICINE||pending==Kind.FAMILY_ALERT)yes=eq(text,"confirm","save","save it","సేవ్ చెయ్","సేవ్ చేయి","నమోదు చెయ్","చెప్పు","save chey","सेव करो","बता दो","save karo","haan batao","ఇంట్లో వాళ్లకి చెప్పు","ఇంట్లో వాళ్ళకి చెప్పు","घर वालों को बता दो","tell family");
        return yes?Kind.CONFIRM:Kind.UNKNOWN;
    }
    public static Kind confirmAlternatives(List<String> texts,Kind pending){
        boolean positive=false,negative=false;
        for(String text:texts){
            Kind result=confirmation(text,pending);
            positive|=result==Kind.CONFIRM;negative|=result==Kind.REJECT;
        }
        // A possible "no" always cancels. Do not treat generic yes as consent.
        return negative?Kind.REJECT:positive?Kind.CONFIRM:Kind.UNKNOWN;
    }
}
