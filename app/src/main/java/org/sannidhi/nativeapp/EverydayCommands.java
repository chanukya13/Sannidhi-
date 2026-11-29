package org.sannidhi.nativeapp;

import java.util.*;
import java.util.regex.*;
import static org.sannidhi.nativeapp.VoiceRouter.Kind;

/** Local multilingual parsing for common phone operations. A time or duration
 * is never invented when a user hasn't supplied it. */
final class EverydayCommands {
    private static final String[][] NUMBERS={
        {"zero","సున్నా","शून्य","जीरो"},
        {"one","ఒకటి","ఒక్క","ఒక","एक","ek","okka","okati"},
        {"two","రెండు","दो","do","rendu"},
        {"three","మూడు","तीन","teen","moodu"},
        {"four","నాలుగు","चार","char","nalugu"},
        {"five","ఐదు","पाँच","पांच","paanch","aidu"},
        {"six","ఆరు","छह","छः","chhe","aaru"},
        {"seven","ఏడు","सात","saat","edu"},
        {"eight","ఎనిమిది","आठ","aath","enimidi"},
        {"nine","తొమ్మిది","नौ","nau","tommidi"},
        {"ten","పది","दस","das","padi"},
        {"eleven","పదకొండు","ग्यारह","gyarah","padakondu"},
        {"twelve","పన్నెండు","बारह","barah","pannendu"},
        {"thirteen","పదమూడు","तेरह"},
        {"fourteen","పద్నాలుగు","चौदह"},
        {"fifteen","పదిహేను","पंद्रह"},
        {"sixteen","పదహారు","सोलह"},
        {"seventeen","పదిహేడు","सत्रह"},
        {"eighteen","పద్దెనిమిది","अठारह"},
        {"nineteen","పంతొమ్మిది","उन्नीस"},
        {"twenty","ఇరవై","बीस"},
        {"twenty one","ఇరవై ఒకటి","इक्कीस"},
        {"twenty two","ఇరవై రెండు","बाईस"},
        {"twenty three","ఇరవై మూడు","तेईस"},
        {"twenty four","ఇరవై నాలుగు","चौबीस"}
    };
    private static String digits(String text){
        StringBuilder s=new StringBuilder();
        for(char ch:(text==null?"":text).toCharArray()){
            int d=Character.digit(ch,10);s.append(d>=0?(char)('0'+d):ch);
        }
        String out=VoiceRouter.norm(s.toString());
        for(int i=NUMBERS.length-1;i>=0;i--)for(String word:NUMBERS[i])
            out=out.replaceAll("(?<![\\p{L}\\p{M}\\p{N}])"+Pattern.quote(word)+"(?![\\p{L}\\p{M}\\p{N}])"," "+i+" ");
        out=out.replaceAll("(?<![\\p{L}\\p{M}\\p{N}])(thirty|ముప్పై|तीस)(?![\\p{L}\\p{M}\\p{N}])"," 30 ")
            .replaceAll("(?<![\\p{L}\\p{M}\\p{N}])(forty five|నలభై ఐదు|पैंतालीस)(?![\\p{L}\\p{M}\\p{N}])"," 45 ");
        return out.replaceAll("\\s+"," ").trim();
    }
    static boolean has(String s,String... items){return VoiceRouter.has(s,items);}
    static VoiceRouter.Command cmd(Kind kind){return new VoiceRouter.Command(kind);}
    static VoiceRouter.Command cmd(Kind kind,String arg){return new VoiceRouter.Command(kind,arg);}
    static String time(String text){
        String s=digits(text);
        boolean am=has(s,"am","a m","morning","early morning","ఉదయం","పొద్దున","పొద్దుట","सुबह","subah","udayam","poddu");
        boolean pm=has(s,"pm","p m","afternoon","evening","night","tonight","మధ్యాహ్నం","సాయంత్రం","రాత్రి","दोपहर","शाम","रात","raat","evening");
        if(am&&pm)return "";
        if(Arrays.asList(s.split(" ")).stream().anyMatch(x->VoiceRouter.eq(x,"or","లేదా","या")))return "";
        if(has(s,"midnight","అర్ధరాత్రి","आधी रात"))return "00:00";
        if(has(s,"noon","మధ్యాహ్నం 12","दोपहर 12")&&!s.matches(".*\\b(?!12\\b)\\d+\\b.*"))return "12:00";
        Matcher m=Pattern.compile("(?<![\\p{L}\\p{N}])([0-9]{1,2})(?![0-9])(?:\\s+([0-9]{1,2})(?![0-9]))?").matcher(s);
        if(!m.find())return "";
        int hour=Integer.parseInt(m.group(1)),minute=m.group(2)==null?0:Integer.parseInt(m.group(2));
        if(m.find()||minute>59||hour>23)return "";
        if((am||pm)&&(hour<1||hour>12))return "";
        if(am&&hour==12)hour=0;else if(pm&&hour<12)hour+=12;
        return String.format(Locale.ROOT,"%02d:%02d",hour,minute);
    }
    static int duration(String text){
        String s=digits(text);
        Matcher m=Pattern.compile("(?<![\\p{L}\\p{N}])([0-9]{1,4})\\s*(hours?|hrs?|గంట(?:లు)?|घंट[ेा]|घण्ट[ेा]|minutes?|mins?|నిమిష(?:ం|ాలు)?|मिनट|seconds?|secs?|సెకన్లు?|सेकंड|सेकेण्ड)").matcher(s);
        long total=0;boolean found=false;
        while(m.find()){
            found=true;long n=Long.parseLong(m.group(1));String unit=m.group(2);
            if(unit.startsWith("h")||unit.startsWith("గంట")||unit.startsWith("घ"))n*=3600;
            else if(unit.startsWith("m")||unit.startsWith("నిమిష")||unit.startsWith("मिनट"))n*=60;
            total+=n;
        }
        return found&&total>=1&&total<=86400?(int)total:0;
    }
    static VoiceRouter.Command query(String s){
        boolean scam=has(s,"fake message","fake messages","fraud message","fraud messages","scam","scams","spam message","spam messages","fraud sms","fake sms","fraudulent message","ఫేక్ మెసేజ్","ఫేక్ మెసేజెస్","మోసం","మోసపు మెసేజ్","స్కామ్","స్పామ్ మెసేజ్","fake msg","scam message","फेक मैसेज","फर्जी मैसेज","नकली मैसेज","धोखाधड़ी","स्कैम","स्पैम मैसेज");
        boolean check=has(s,"check","scan","any","are there","is there","whether","tell","show","check chey","chudu","cheppu","చూడు","చూడండి","ఉన్నాయా","ఉందా","చెక్","చెప్పు","देखो","जाँच","चेक","बताओ","है क्या","हैं क्या");
        if(scam&&check&&!has(s,"don't check","do not check","చూడకు","मत देखो"))return cmd(Kind.SCAN_MESSAGES);
        if(has(s,"call history","call log","recent calls","missed calls","కాల్ హిస్టరీ","మిస్డ్ కాల్స్","कॉल हिस्ट्री","मिस्ड कॉल","कॉल लॉग"))return cmd(Kind.SHOW_CALLS);
        if(has(s,"activity history","show history","my activities","యాక్టివిటీ హిస్టరీ","काम की हिस्ट्री"))return cmd(Kind.SHOW_HISTORY);
        if(has(s,"what time","current time","tell me the time","tell time","time now","time is it","టైం ఎంత","టైమ్ ఎంత","ఎన్ని గంటలు","సమయం ఎంత","time entha","कितने बजे","समय क्या","टाइम क्या","टाइम बताओ"))return cmd(Kind.TELL_TIME);
        if(has(s,"what date","today date","today s date","what day","tell the date","తేదీ ఎంత","ఈరోజు తేదీ","ఈ రోజు ఏ వారం","आज तारीख","आज कौन सा दिन","तारीख बताओ"))return cmd(Kind.TELL_DATE);
        if(has(s,"battery","charge left","battery percentage","బ్యాటరీ","చార్జింగ్ ఎంత","बैटरी","चार्ज कितना"))return cmd(Kind.BATTERY);
        return null;
    }
    static VoiceRouter.Command parse(String text,String s){
        boolean alarm=has(s,"alarm","alarms","అలారం","అలారమ్","అలారంం","अलार्म","एलार्म","wake me up","wake up at","నన్ను లేపు","उठा देना");
        if(alarm){
            if(has(s,"show","open","list","cancel","dismiss","delete","off","చూపించు","ఆపు","తీసేయ్","दिखाओ","बंद","हटाओ"))return cmd(Kind.SHOW_ALARMS);
            String local=time(text);return local.isEmpty()?cmd(Kind.ALARM_TIME_NEEDED):cmd(Kind.SET_ALARM,local);
        }
        if(has(s,"timer","టైమర్","टाइमर")){
            if(has(s,"show","open","stop","cancel","ఆపు","बंद","रोक"))return cmd(Kind.SHOW_TIMERS);
            int seconds=duration(text);return seconds==0?cmd(Kind.TIMER_DURATION_NEEDED):cmd(Kind.SET_TIMER,Integer.toString(seconds));
        }
        boolean torch=has(s,"flashlight","flash light","torch","టార్చ్","ఫ్లాష్ లైట్","లైట్","टॉर्च","फ्लैशलाइट");
        if(torch){
            if(has(s,"off","stop","turn off","ఆపు","ఆపేయ్","ఆఫ్","बंद","बुझा"))return cmd(Kind.FLASHLIGHT,"off");
            if(has(s,"on","turn on","switch on","వేయి","వెయ్యి","ఆన్","వెలిగించు","चालू","ऑन","जलाओ"))return cmd(Kind.FLASHLIGHT,"on");
        }
        if(has(s,"volume","sound","వాల్యూమ్","సౌండ్","आवाज़","वॉल्यूम","वाल्यूम")){
            if(has(s,"up","increase","louder","raise","పెంచు","ఎక్కువ","बढ़ा","बढा","तेज़"))return cmd(Kind.VOLUME,"up");
            if(has(s,"down","decrease","reduce","lower","quieter","తగ్గించు","తక్కువ","कम","घटा"))return cmd(Kind.VOLUME,"down");
        }
        if(has(s,"wifi","wi fi","వైఫై","వై ఫై","वाईफाई","वाई फाई"))return cmd(Kind.WIFI_SETTINGS);
        if(has(s,"bluetooth","బ్లూటూత్","ब्लूटूथ"))return cmd(Kind.BLUETOOTH_SETTINGS);
        if(has(s,"mobile data","internet settings","మొబైల్ డేటా","मोबाइल डेटा"))return cmd(Kind.INTERNET_SETTINGS);
        if(has(s,"take a photo","take photo","ఫోటో తీయి","ఫోటో తీయండి","फोटो खींचो"))return cmd(Kind.CAMERA);
        if(has(s,"open messages","show messages","read messages","check messages","show sms","open sms","మెసేజెస్ చూపించు","మెసేజ్ లు చూడు","మెసేజ్ ఓపెన్","मैसेज दिखाओ","मैसेज पढ़ो","एसएमएस खोलो"))return cmd(Kind.SHOW_MESSAGES);
        if(has(s,"open settings","phone settings","సెట్టింగ్స్ ఓపెన్","సెట్టింగ్స్ చూపించు","सेटिंग खोलो","सेटिंग्स खोलो"))return cmd(Kind.SHOW_SETTINGS);
        return null;
    }
}
