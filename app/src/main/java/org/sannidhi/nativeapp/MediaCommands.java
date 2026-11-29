package org.sannidhi.nativeapp;

import java.util.*;
import static org.sannidhi.nativeapp.VoiceRouter.Kind;

/** Parse spoken entertainment commands without inventing video IDs or track titles. */
final class MediaCommands {
    static final String YOUTUBE="com.google.android.youtube";
    static final String YOUTUBE_MUSIC="com.google.android.apps.youtube.music";
    private static final Map<String,String[]> PROVIDERS=new LinkedHashMap<>();
    static{
        add(YOUTUBE_MUSIC,"YouTube Music","youtube music","you tube music","యూట్యూబ్ మ్యూజిక్","యూట్యూబ్ మ్యూజిక్ లో","यूट्यूब म्यूजिक","यूट्यूब म्यूज़िक");
        add(YOUTUBE,"YouTube","youtube","you tube","యూట్యూబ్","యూట్యూబు","यूट्यूब","यू ट्यूब");
        add("com.spotify.music","Spotify","spotify","స్పాటిఫై","स्पॉटिफाई","स्पॉटिफ़ाई");
        add("com.jio.media.jiobeats","JioSaavn","jio saavn","jiosaavn","saavn","జియో సావన్","जियो सावन");
        add("com.gaana","Gaana","gaana","గానా","गाना ऐप");
        add("com.amazon.mp3","Amazon Music","amazon music","అమెజాన్ మ్యూజిక్","अमेज़न म्यूजिक");
        add("com.apple.android.music","Apple Music","apple music","ఆపిల్ మ్యూజిక్","एप्पल म्यूजिक");
        add("com.soundcloud.android","SoundCloud","soundcloud","sound cloud");
        add("deezer.android.app","Deezer","deezer");
    }
    private static void add(String p,String... names){PROVIDERS.put(p,names);}
    static boolean isMusicProvider(String p){return PROVIDERS.containsKey(p)&&!p.equals(YOUTUBE);}
    static List<String> musicPackages(){ArrayList<String> p=new ArrayList<>(PROVIDERS.keySet());p.remove(YOUTUBE);return p;}
    static String label(String p){String[] names=PROVIDERS.get(p);return names==null?p:names[0];}
    private static boolean has(String s,String... q){return VoiceRouter.has(s,q);}
    private static String strip(String s,String phrase){
        String w=VoiceRouter.norm(phrase);
        String padded=" "+s+" ";
        return padded.replace(" "+w+" "," ").trim().replaceAll("\\s+"," ");
    }
    static boolean videoTopic(String s){
        return has(s,"recipe","recipes","receipe","recipie","cooking","cook","how to make","how to cook","how to prepare","tutorial","tutorials","video","videos","movie","serial","serials","news","news channel","class video","lesson","lectures","documentary","katha","pravachan","pravachanam","lesson video","exercise video","yoga video","bhajan video","vlog","documentary","watch","చూస్తా","వీడియో","సినిమా","వార్తలు","న్యూస్","సీరియల్","వంటలు","ప్రవచనం","రెసిపీ","రెసిపి","వంట","ఎలా చేయాలి","ఎలా చెయ్యాలి","ఎలా తయారు","రెసిపీ చూపించు","वीडियो","फिल्म","समाचार","न्यूज़","सीरियल","प्रवचन","रेसिपी","रेसिपि","बनाने की विधि","कैसे बनाएं","कैसे बनाए","खाना बनाना","ट्यूटोरियल","देखना है");
    }
    static boolean explicitMusic(String s){return has(s,"song","songs","music","audio songs","track","album","playlist","bhajan","bhajans","devotional songs","paatlu","paatalu","patlu","patalu","pata","paata","gana","gaana","gaane","పాట","పాటలు","సాంగ్","మ్యూజిక్","గానం","गाना","गाने","गीत","म्यूजिक","म्यूज़िक","संगीत","भजन","बजाओ");}
    static VoiceRouter.Command parse(String s,List<VoiceRouter.Item> apps){
        if(has(s,"pause music","pause song","pause video","pause playback","music pause","song pause","video pause","పాట ఆపు","పాటలు ఆపు","song aapu","music aapu","మ్యూజిక్ ఆపు","వీడియో ఆపు","गाना रोक","गाना बंद","म्यूजिक रोक","वीडियो रोक","रोक दो"))return new VoiceRouter.Command(Kind.MEDIA_CONTROL,"pause");
        if(has(s,"stop music","stop song","stop playing","stop video","music stop","song stop","video stop","పాట ఆపేయ్","మ్యూజిక్ ఆపేయ్","गाना बंद करो","म्यूजिक बंद करो"))return new VoiceRouter.Command(Kind.MEDIA_CONTROL,"pause");
        if(has(s,"next song","next track","next video","play next song","next paata","tarvata paata","skip song","next music","తర్వాతి పాట","ఇంకో పాట","నెక్స్ట్ సాంగ్","अगला गाना","अगला वीडियो","नेक्स्ट सॉन्ग"))return new VoiceRouter.Command(Kind.MEDIA_CONTROL,"next");
        if(has(s,"previous song","previous track","previous video","పోయిన పాట","ముందటి పాట","पिछला गाना","पिछला वीडियो"))return new VoiceRouter.Command(Kind.MEDIA_CONTROL,"previous");
        if(has(s,"resume music","resume song","resume video","continue song","play again","continue song","continue video","continue music","continue playing","పాట మళ్లీ ప్లే","మ్యూజిక్ మళ్లీ ప్లే","गाना फिर चलाओ","वीडियो फिर चलाओ"))return new VoiceRouter.Command(Kind.MEDIA_CONTROL,"play");
        String[] verbs={"play","playing","start playing","start music","watch","listen to","listen","want to listen to","want to watch","put on","put music","put song","put songs","show video","show me","show","search for","search","find","look up","ప్లే చెయ్","ప్లే చేయి","ప్లే చేయండి","ప్లే చెయ్యి","ప్లే","పాట పెట్టు","పాట వేయి","పాట వెయ్యి","పాటలు పెట్టు","వీడియో పెట్టు","వీడియో చూపించు","చూపించు","చూపించండి","వినిపించు","వెతుకు","వెతకండి","చూడు","చూడాలి","recipe chupinchu","chupinchu","chupinchey","chupinchandi","vinipinchu","vinu","chudu","play cheyyi","play cheyandi","play chay","play karo","play karna","play kijiye","pata pettu","paatlu pettu","paatalu pettu","songs pettu","song pettu","music pettu","చలావో","चलाओ","बजाओ","सुनाओ","दिखाओ","दिखाइए","ढूँढो","खोजो","प्ले करो","प्ले कीजिए","प्ले","चलाइए","बजाइए","सुनाइए","सुनना है","देखना है","lagao","bajao","chalao","dikhao","sunao","chala do","pettu","pettandi","veyyi","veyyandi","play chey"};
        boolean request=has(s,verbs)||has(s,"how to make","how to cook","how to prepare","ఎలా చేయాలి","ఎలా చెయ్యాలి","ఎలా తయారు","कैसे बनाएं","कैसे बनाए","बनाने की विधि");
        if(!request)return null;
        // Generic "show" or "చూపించు" must not steal settings/history commands.
        boolean mediaContext=videoTopic(s)||explicitMusic(s)||has(s,"music","song","songs","video","videos","movie","serial","news","bhajan","bhajans","devotional","పాట","పాటలు","సాంగ్","మ్యూజిక్","వీడియో","సినిమా","భక్తి","వార్తలు","गाना","गाने","गीत","म्यूजिक","संगीत","वीडियो","भजन","समाचार");
        String provider="",providerAlias="";
        for(Map.Entry<String,String[]> entry:PROVIDERS.entrySet())for(String alias:entry.getValue()){
            if(has(s,alias)&&VoiceRouter.norm(alias).length()>providerAlias.length()){provider=entry.getKey();providerAlias=VoiceRouter.norm(alias);}
        }
        // An unfamiliar installed music app can be named explicitly after
        // "on/from". Android decides whether that app supports media playback.
        if(provider.isEmpty())for(VoiceRouter.Item item:apps){
            String label=VoiceRouter.norm(item.label);
            if(label.length()>=3&&(has(s,"on "+label,"from "+label,"in "+label))&&label.length()>providerAlias.length()){
                provider=item.id;providerAlias=label;
            }
        }
        if(!mediaContext&&provider.isEmpty()&&!has(s,"play","playing","watch","listen","ప్లే","प्ले","चलाओ","बजाओ","సాంగ్"))return null;
        // Generic "show" or "search" without a media context stays with
        // the existing phone actions (photos, settings, call history, etc.).
        if(!videoTopic(s)&&!explicitMusic(s)&&provider.isEmpty()&&!has(s,"play","playing","watch","listen","ప్లే","प्ले","चलाओ","बजाओ"))return null;
        if(!mediaContext&&provider.isEmpty()&&has(s,"open","launch","తెరువు","settings","history","messages","contacts","సెట్టింగ్స్","మెసేజెస్","सेटिंग","मैसेज")&&!has(s,"play","watch","listen"))return null;
        boolean video=provider.equals(YOUTUBE)||videoTopic(s);
        if(!provider.isEmpty()&&!provider.equals(YOUTUBE))video=false;
        if(provider.isEmpty()&&video)provider=YOUTUBE;
        String query=s;
        if(!providerAlias.isEmpty()){
            query=strip(query,providerAlias);
            // Also strip matching short aliases of the selected provider.
            if(PROVIDERS.containsKey(provider))for(String alias:PROVIDERS.get(provider))query=strip(query,alias);
        }
        List<String> remove=new ArrayList<>(Arrays.asList(verbs));remove.sort(Comparator.comparingInt(String::length).reversed());
        for(String v:remove)query=strip(query,v);
        for(String w:new String[]{"please","can you","could you","would you","for me","from","on","app","lo","లో","నుంచి","में","से","पर","करो","chey","cheyyi"})query=strip(query,w);
        // A speech recognizer often begins with "to play". Remove only
        // command filler at the edges, not meaningful interior title words.
        query=query.replaceFirst("^(?:to|the|a) +","").replaceAll(" +(?:please|for me)$","").trim();
        if(VoiceRouter.eq(query,"music","songs","song","video","videos","paatlu","paatalu","patlu","patalu","pata","paata","gana","gaana","gaane","పాటలు","పాట","మ్యూజిక్","వీడియో","गाना","गाने","म्यूजिक","वीडियो"))query="";
        return new VoiceRouter.Command(video?Kind.MEDIA_VIDEO:Kind.MEDIA_MUSIC,provider,false,query);
    }
}
