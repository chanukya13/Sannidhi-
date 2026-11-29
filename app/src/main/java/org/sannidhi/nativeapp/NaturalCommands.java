package org.sannidhi.nativeapp;

import java.util.*;
import java.util.regex.*;
import static org.sannidhi.nativeapp.VoiceRouter.Kind;

/** Natural command phrasing with explicit bounded actions. The parser never
 * sends unknown transcripts to an external service and never guesses names,
 * phone numbers, private data, or a side-effecting action. */
final class NaturalCommands {
    enum Hint { MEDIA, MESSAGE, ALARM, SEARCH, APP, PHONE, GENERAL }
    private static boolean has(String s,String... values){return VoiceRouter.has(s,values);}
    static String canonical(String normalized){
        String s=normalized==null?"":normalized.trim();
        // Strip only leading/trailing politeness; preserve proper names and
        // meaningful words in the middle of a title or destination.
        for(int i=0;i<3;i++){
            String before=s;
            s=s.replaceFirst("^(?:hey sannidhi|hello sannidhi|ok sannidhi|okay sannidhi|sannidhi|సన్నిధి|सन्निधि|please|can you|could you|would you|will you|i want you to|i would like you to|i want to|i would like to|దయచేసి|कृपया|ज़रा|जरा) +","")
                .replaceFirst(" +(?:please|for me|దయచేసి|प्लीज|कृपया)$","").trim();
            if(before.equals(s))break;
        }
        s=s.replaceFirst("^(?:show me|show us) +","show ")
            .replaceFirst("^(?:go to|switch to|bring up|launch the|open up) +","open ")
            .replaceFirst("^open the +","open ");
        return s;
    }
    static boolean explicitCall(String raw){
        String s=canonical(VoiceRouter.norm(raw));
        if(has(s,"call","dial","కాల్","कॉल","call chey","ring up","ring me","ring him","ring her")||s.startsWith("ring ")&&!has(s,"ring tone","ring volume","ring settings"))return true;
        return has(s,"phone chey","phone cheyyi","phone pettu","phone cheyyandi","ఫోన్ చెయ్","ఫోన్ చేయి","ఫోన్ చెయ్యి","ఫోన్ చేయండి","ఫోన్ పెట్టు","ఫోన్ పెట్టండి","ఫోను చెయ్","फोन लगाओ","फ़ोन लगाओ","फोन मिलाओ","फ़ोन मिलाओ","phone lagao","phone milao")
            ||s.startsWith("phone ")&&!has(s,"settings","battery","brightness","volume","number","charge","screen","storage","app");
    }
    static boolean openRequest(String raw){
        String s=canonical(VoiceRouter.norm(raw));
        return has(s,"open","launch","take me to","ఓపెన్","ఓపెను","తెరువు","తెరవండి","తెరచు","తెరిచి పెట్టు","తెరిచి చూపించు","ఖోలో","खोलो","खोल दो","खोल","ओपन","खोलिए","kholo","khol do","kholiye","open chey","open cheyyi","teruvu","teravandi","terichey","terichi pettu","kholna");
    }
    static boolean messageRequest(String s){
        if(s.startsWith("play ")||s.startsWith("watch ")||s.startsWith("search ")||s.startsWith("find ")||s.startsWith("show "))return false;
        return has(s,"send a message","send message","send sms","send an sms","send text","text message","send a text","send a text message","send a whatsapp","send whatsapp","whatsapp message","message to","text to","message him","message her","మెసేజ్ పంపు","మెసేజ్ చేయి","మెసేజ్ చెయ్","మెసేజి పంపు","మెసేజ్ పెట్టు","వాట్సాప్ మెసేజ్","మెసేజ్ పంపండి","मैसेज भेजो","मैसेज भेज","संदेश भेजो","मैसेज करो","व्हाट्सऐप मैसेज","message pampu","message chey","message pettu","message bhejo","sms bhejo");
    }
    static VoiceRouter.Command parse(String s){
        if(VoiceRouter.eq(s,"help","help me","what can you do","what can i say","what can i ask","what commands can i use","show commands","voice commands","list commands","show supported commands","ఏం చేయగలవు","ఏం చెప్పాలి","ఏం చేస్తావు","సహాయం","కమాండ్స్ చూపించు","क्या कर सकती हो","क्या बोलूं","क्या बोलूँ","मदद","कमांड दिखाओ","em cheyagalavu","em cheppali","kya kar sakti ho"))
            return new VoiceRouter.Command(Kind.SHOW_HELP);
        if(has(s,"show all apps","which apps are installed","what apps are installed","what apps do i have","show my apps","show installed apps","list apps","list installed apps","installed applications","నా యాప్స్ చూపించు","యాప్స్ అన్నీ చూపించు","యాప్స్ చూపించు","सभी ऐप दिखाओ","मेरे ऐप दिखाओ","apps chupinchu"))
            return new VoiceRouter.Command(Kind.SHOW_APPS);
        if(has(s,"show contacts","open contacts","show my phone contacts","show all contacts","show my contacts","phone book","address book","కాంటాక్ట్స్ చూపించు","కాంటాక్ట్స్ తెరువు","నంబర్లు చూపించు","कॉन्टैक्ट दिखाओ","कॉन्टैक्ट खोलो","संपर्क दिखाओ","contacts chupinchu"))
            return new VoiceRouter.Command(Kind.SHOW_CONTACTS);
        if(has(s,"show safety warnings","show scam warnings","show suspicious messages","show scam history","show warnings","previous scam alerts","మెసేజ్ హెచ్చరికలు చూపించు","మోసపు మెసేజెస్ హిస్టరీ","चेतावनी दिखाओ","स्कैम हिस्ट्री","संदिग्ध मैसेज दिखाओ"))
            return new VoiceRouter.Command(Kind.SHOW_WARNINGS);
        if(has(s,"brightness","screen brightness","display settings","screen settings","font size","text size","screen text size","బ్రైట్‌నెస్","స్క్రీన్ వెలుతురు","అక్షరాల సైజు","ब्राइटनेस","स्क्रीन की रोशनी","फॉन्ट साइज","brightness penchu","brightness tagginchu"))
            return new VoiceRouter.Command(Kind.DISPLAY_SETTINGS);
        // An explicitly spoken, recognised theme name is safe and reversible.
        if(has(s,"theme","mode","థీమ్","మోడ్","थीम","मोड")&&has(s,"dark","light","default","డార్క్","లైట్","డిఫాల్ట్","डार्क","लाइट","डिफॉल्ट","डिफ़ॉल्ट")){
            if(!has(s,"show","open","settings","చూపించు","సెట్టింగ్స్","दिखाओ","सेटिंग")&&(has(s,"change","set","switch","enable","turn on","make","పెట్టు","మార్చు","చేయి","చెయ్","करो","लगाओ","बदल")||VoiceRouter.eq(s,"dark mode","light mode","default theme","dark theme","light theme","డార్క్ మోడ్","లైట్ మోడ్","डार्क मोड","लाइट मोड"))){
                boolean dark=has(s,"dark","డార్క్","डार्क"),light=has(s,"light","లైట్","लाइट"),def=has(s,"default","డిఫాల్ట్","डिफॉल्ट","डिफ़ॉल्ट");
                if((dark?1:0)+(light?1:0)+(def?1:0)==1)return new VoiceRouter.Command(Kind.SET_THEME,dark?"dark":light?"light":"default");
            }
        }
        if(has(s,"open camera","launch camera","camera open","start camera","కెమెరా తెరువు","కెమెరా ఓపెన్","कैमरा खोलो","camera teruvu","camera kholo"))
            return null; // preserve the installed-app route for camera.
        // Public information explicitly requested from the web. No broad
        // "unknown transcript => Google" fallback; private commands stay local.
        String web=extract(s,"^(?:search (?:google|the web|the internet)(?: for)?|google search(?: for)?|search on google(?: for)?|look up on google|google for|search online(?: for)?|వెబ్ లో వెతుకు|గూగుల్ లో వెతుకు|గూగుల్ లో సెర్చ్|गूगल पर खोजो|गूगल पर सर्च करो|इंटरनेट पर खोजो) +(.+)$");
        if(!web.isEmpty())return new VoiceRouter.Command(Kind.WEB_SEARCH,"",false,web);
        String trailing=extract(s,"^(.+?) +(?:search on google|google lo search chey|గూగుల్ లో వెతుకు|గూగుల్ లో సెర్చ్ చెయ్|गूगल पर खोजो|गूगल पर सर्च करो)$");
        if(!trailing.isEmpty())return new VoiceRouter.Command(Kind.WEB_SEARCH,"",false,trailing);
        if(has(s,"weather","temperature today","rain today","weather forecast","వాతావరణం","వాన పడుతుందా","मौसम","बारिश होगी","weather ela undi","mausam kaisa hai")&&!has(s,"body temperature","my temperature","fever","జ్వరం","बुखार"))
            return new VoiceRouter.Command(Kind.WEB_SEARCH,"",false,s);
        String place=extract(s,"^(?:find|show|search for|where is|directions to|navigate to|take me near|take me to|nearest|nearby) +(.+)$");
        boolean privateLookup=has(place,"bank account","account balance","my balance","my phone number","password","otp","pin number","my pin","my contacts","my messages");
        if(!place.isEmpty()&&!privateLookup&&(has(place,"near me","nearby","near my location","hospital","pharmacy","chemist","medical store","restaurant","atm","bank","temple","bus stop","railway station","park","market","shop")||s.startsWith("directions to ")||s.startsWith("navigate to ")||s.startsWith("nearest ")||s.startsWith("nearby ")))
            return new VoiceRouter.Command(Kind.MAP_SEARCH,s.startsWith("directions to ")||s.startsWith("navigate to ")||s.startsWith("take me to ")?"directions":"",false,place);
        if(has(s,"దగ్గరలో","దగ్గర ఉన్న","సమీపంలో","పక్కన ఉన్న","पास में","नज़दीकी","नजदीकी","आसपास")&&has(s,"హాస్పిటల్","ఆసుపత్రి","మెడికల్ షాప్","గుడి","బ్యాంక్","ఏటీఎం","हॉस्पिटल","अस्पताल","दवाई की दुकान","मंदिर","बैंक","एटीएम"))
            return new VoiceRouter.Command(Kind.MAP_SEARCH,"",false,s);
        return null;
    }
    private static String extract(String s,String regex){Matcher m=Pattern.compile(regex,Pattern.UNICODE_CASE).matcher(s);return m.matches()?m.group(1).trim():"";}
    static Hint hint(String raw){
        String s=canonical(VoiceRouter.norm(raw));
        if(messageRequest(s)||has(s,"message","messages","sms","whatsapp","మెసేజ్","मैसेज"))return Hint.MESSAGE;
        if(has(s,"alarm","timer","reminder","remind","wake","అలారం","గుర్తు","టైమర్","अलार्म","याद","टाइमर"))return Hint.ALARM;
        if(MediaCommands.videoTopic(s)||MediaCommands.explicitMusic(s)||has(s,"play","watch","listen","pause","youtube","ప్లే","చూపించు","प्ले","देखो"))return Hint.MEDIA;
        if(has(s,"search","find","google","వెతుకు","खोजो"))return Hint.SEARCH;
        if(openRequest(s))return Hint.APP;
        if(explicitCall(s)||has(s,"phone","ఫోన్","फोन","फ़ोन","mobile","torch","screen"))return Hint.PHONE;
        return Hint.GENERAL;
    }
    /** A fuzzy launch must never override a credible conflicting final
     * hypothesis such as a cancellation or a different app/action. */
    static VoiceRouter.Command recoverApp(List<String> values,float[] scores,List<VoiceRouter.Item> apps,List<VoiceRouter.Item> contacts){
        if(values==null||values.isEmpty()||!openRequest(values.get(0)))return new VoiceRouter.Command(Kind.UNKNOWN);
        float top=confidence(scores,0);
        if(top>=0&&top<.35f)return new VoiceRouter.Command(Kind.UNKNOWN);
        VoiceRouter.Command primary=VoiceRouter.fuzzyInstalledApp(values.get(0),apps);
        if(primary.kind!=Kind.OPEN)return primary;
        for(int i=1;i<values.size();i++){
            float score=confidence(scores,i);
            if(score>=0&&top>=0&&score<Math.max(.35f,top-.25f))continue;
            VoiceRouter.Command alt=VoiceRouter.parse(values.get(i),apps,contacts);
            if(alt.kind!=Kind.UNKNOWN&&!alt.key().equals(primary.key()))return new VoiceRouter.Command(Kind.AMBIGUOUS);
            if(alt.kind==Kind.UNKNOWN&&openRequest(values.get(i))){
                VoiceRouter.Command fuzzy=VoiceRouter.fuzzyInstalledApp(values.get(i),apps);
                if(fuzzy.kind!=Kind.UNKNOWN&&!fuzzy.key().equals(primary.key()))return new VoiceRouter.Command(Kind.AMBIGUOUS);
            }
        }
        return primary;
    }
    private static float confidence(float[] scores,int i){return scores!=null&&i<scores.length&&Float.isFinite(scores[i])&&scores[i]>=0&&scores[i]<=1?scores[i]:-1;}
}
