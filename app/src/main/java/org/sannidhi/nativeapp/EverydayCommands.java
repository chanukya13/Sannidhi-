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
        {"two","రెండు","दो","rendu"},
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
    private static final String[] TENS={"","","twenty","thirty","forty","fifty"};
    private static final String BOUNDARY_START="(?<![\\p{L}\\p{M}\\p{N}])";
    private static final String BOUNDARY_END="(?![\\p{L}\\p{M}\\p{N}])";
    private static final Pattern CLOCK_NUMBERS=Pattern.compile(BOUNDARY_START+"([0-9]{1,2})"+BOUNDARY_END+"(?:\\s+([0-9]{1,2})"+BOUNDARY_END+")?");
    private static final Pattern LONG_NUMBER=Pattern.compile("[0-9]{3,}");
    private static String replaceWord(String source,String word,String replacement){
        return source.replaceAll(BOUNDARY_START+Pattern.quote(word)+BOUNDARY_END," "+replacement+" ");
    }
    private static String digits(String text){
        StringBuilder s=new StringBuilder();
        for(char ch:(text==null?"":text).toCharArray()){
            int d=Character.digit(ch,10);s.append(d>=0?(char)('0'+d):ch);
        }
        String out=VoiceRouter.norm(s.toString()).replaceAll("(?<=[0-9])(?=am\\b|pm\\b)"," ")
            .replaceAll("\\bdo(?=\\s+(?:hours?|minutes?|seconds?|minute|min|sec|ghante))","2");
        for(int tens=2;tens<=5;tens++){
            for(int ones=1;ones<=9;ones++){
                out=replaceWord(out,TENS[tens]+" "+NUMBERS[ones][0],Integer.toString(tens*10+ones));
            }
            out=replaceWord(out,TENS[tens],Integer.toString(tens*10));
        }
        out=replaceWord(replaceWord(replaceWord(replaceWord(out,"ముప్పై","30"),"तीस","30"),"నలభై ఐదు","45"),"पैंतालीस","45");
        for(int i=NUMBERS.length-1;i>=0;i--)for(String word:NUMBERS[i])
            out=replaceWord(out,word,Integer.toString(i));
        return out.replaceAll("\\s+"," ").trim();
    }
    static boolean has(String s,String... items){return VoiceRouter.has(s,items);}
    static VoiceRouter.Command cmd(Kind kind){return new VoiceRouter.Command(kind);}
    static VoiceRouter.Command cmd(Kind kind,String arg){return new VoiceRouter.Command(kind,arg);}
    static String time(String text){
        String teluguHours="(తొమ్మిది|ఎనిమిది|ఏడు|ఆరు|ఐదు|నాలుగు|మూడు|రెండు|పది|పదకొండు|పన్నెండు)";
        String prepared=VoiceRouter.norm(text).replaceAll(teluguHours+"న్నర(?:కు|కి)?"+BOUNDARY_END,"$1 30")
            .replaceAll(teluguHours+"(?:కి|కు)"+BOUNDARY_END,"$1 ")
            .replaceAll("(ముప్పై|నలభై ఐదు)(?:కి|కు)"+BOUNDARY_END,"$1 ")
            .replaceAll("(हटा|लगा|कर|बजा|बदल|रोक|दिखा|चला) दो"+BOUNDARY_END,"$1")
            .replaceAll("\\bthe one\\b(?= at| for)"," ");
        String s=digits(prepared).replaceAll("(?<![\\p{L}\\p{N}])([0-9]{1,2})\\s+(?:గంటల(?:కు|కి)?|घंटे|baje|बजकर|oh)\\s+(?=[0-9])","$1 ")
            .replaceAll("(?<![\\p{L}\\p{N}])(?:half past|साढ़े|साढ़े|साढे|saadhe)\\s+([0-9]{1,2})(?![0-9])","$1 30")
            .replaceAll("(?<![\\p{L}\\p{N}])(?:quarter past|सवा)\\s+([0-9]{1,2})(?![0-9])","$1 15");
        boolean am=has(s,"am","a m","morning","early morning","ఉదయం","పొద్దున","పొద్దుట","सुबह","subah","udayam","poddu");
        boolean pm=has(s,"pm","p m","afternoon","evening","night","tonight","మధ్యాహ్నం","సాయంత్రం","రాత్రి","दोपहर","शाम","रात","raat","evening");
        if(am&&pm)return "";
        if(Arrays.asList(s.split(" ")).stream().anyMatch(x->VoiceRouter.eq(x,"or","లేదా","या")))return "";
        if(has(s,"midnight","అర్ధరాత్రి","आधी रात"))return "00:00";
        if(has(s,"noon","మధ్యాహ్నం 12","दोपहर 12")&&!s.matches(".*\\b(?!12\\b)\\d+\\b.*"))return "12:00";
        // A number glued to a regional time suffix is common in ASR output.
        s=s.replaceAll("(?<=[0-9])(?=కి|కు|గంట|बजे|बजकर)"," ").replaceAll("\\s+"," ");
        Matcher m=CLOCK_NUMBERS.matcher(s);
        if(!m.find())return "";
        int hour=Integer.parseInt(m.group(1)),minute=m.group(2)==null?0:Integer.parseInt(m.group(2));
        if(m.find()||minute>59||hour>23||LONG_NUMBER.matcher(s).find())return "";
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
        boolean scam=has(s,"fake message","fake messages","fake notification","fake notifications","scam notification","scam notifications","suspicious notification","suspicious notifications","suspicious message","suspicious messages","dangerous message","dangerous messages","unwanted messages","scam sms","spam sms","fraud message","fraud messages","scam","scams","spam message","spam messages","fraud sms","fake sms","fraudulent message","ఫేక్ మెసేజ్","ఫేక్ మెసేజెస్","మోసం","మోసపు మెసేజ్","స్కామ్","స్పామ్ మెసేజ్","fake msg","scam message","फेक मैसेज","फर्जी मैसेज","नकली मैसेज","धोखाधड़ी","स्कैम","स्पैम मैसेज");
        boolean check=has(s,"check","scan","any","look for","are there","detect","identify","is this","is there","whether","tell","show","check chey","check cheyyi","chudu","choodandi","cheppu","unnaya","unnai","chudandi","చూడు","చూడండి","ఉన్నాయా","ఉందా","చెక్","చెప్పు","देखो","जाँच","चेक","बताओ","है क्या","हैं क्या");
        if(scam&&check&&!has(s,"don't check","do not check","చూడకు","मत देखो"))return cmd(Kind.SCAN_MESSAGES);
        if(has(s,"call history","call log","recent calls","missed calls","who called me","last call","last calls","missed call","call list","who phoned me","కాల్ హిస్టరీ","మిస్డ్ కాల్స్","कॉल हिस्ट्री","मिस्ड कॉल","कॉल लॉग"))return cmd(Kind.SHOW_CALLS);
        if(has(s,"activity history","show history","my activities","what have i done","show activities","activity log","my activity","యాక్టివిటీ హిస్టరీ","నా పనులు చూపించు","काम की हिस्ट्री"))return cmd(Kind.SHOW_HISTORY);
        if(has(s,"what time","current time","tell me the time","tell me time","time please","what is the time","clock time","what s the time","tell time","time now","time is it","టైం ఎంత","టైమ్ ఎంత","ఎన్ని గంటలు","సమయం ఎంత","time entha","time enta","time cheppu","time cheppandi","samayam entha","enni gantalu","कितने बजे","समय क्या","टाइम क्या","टाइम बताओ"))return cmd(Kind.TELL_TIME);
        if(has(s,"what date","today date","today s date","what day","tell the date","tell me date","tell me the date","what is the date","which day","which date","date today","date cheppu","today date cheppu","ee roju date","ivala date","తేదీ ఎంత","ఈరోజు తేదీ","ఈ రోజు ఏ వారం","ఈ రోజు ఏ రోజు","ఈరోజు ఏ రోజు","ఇవాళ తేదీ","తేదీ చెప్పు","आज तारीख","आज कौन सी तारीख","आज क्या तारीख","aaj ki date","aaj kya din hai","आज कौन सा दिन","तारीख बताओ"))return cmd(Kind.TELL_DATE);
        if(has(s,"battery","charge left","battery percentage","how much charge","remaining charge","charge percentage","charging percentage","charge entha","charging entha","బ్యాటరీ","చార్జింగ్ ఎంత","बैटरी","चार्ज कितना"))return cmd(Kind.BATTERY);
        return null;
    }
    static VoiceRouter.Command parse(String text,String s){
        boolean reminder=has(s,"remind me","set a reminder","set reminder","make a reminder","reminder at","reminder in","గుర్తు చెయ్","గుర్తు చేయి","గుర్తు పెట్టు","గుర్తు చేయండి","గుర్తు పెట్టండి","gurthu chey","gurthu cheyyi","gurtu chey","याद दिलाओ","याद दिलाना","याद दिला देना","reminder lagao","yaad dilao");
        if(reminder&&!has(s,"every day","everyday","daily","each day","ప్రతిరోజు","ప్రతి రోజు","రోజూ","हर दिन","रोज़","रोज")){
            int seconds=duration(text);
            if(seconds>0&&has(s,"in","after","later","తర్వాత","తరువాత","బాద్","बाद","में"))return cmd(Kind.SET_TIMER,Integer.toString(seconds));
            String local=time(text);return local.isEmpty()?cmd(Kind.ALARM_TIME_NEEDED):cmd(Kind.SET_ALARM,local);
        }
        boolean alarm=(has(s,ClockCommands.ALARM)&&ClockCommands.scheduleRequested(s))
            ||has(s,"wake me up","wake up at","wake me at","get me up at","నన్ను లేపు","లేపండి","లేపు","ఉదయం లేపు","nannu lepu","utha dena","उठा देना","जगा देना","जगाना");
        if(alarm){
            int seconds=duration(text);
            if(seconds>0&&has(s,"in","after","from now","తర్వాత","తరువాత","बाद","में"))return cmd(Kind.SET_TIMER,Integer.toString(seconds));
            String local=time(text);return local.isEmpty()?cmd(Kind.ALARM_TIME_NEEDED):cmd(Kind.SET_ALARM,local);
        }
        if(has(s,ClockCommands.TIMER)&&ClockCommands.scheduleRequested(s)){
            int seconds=duration(text);return seconds==0?cmd(Kind.TIMER_DURATION_NEEDED):cmd(Kind.SET_TIMER,Integer.toString(seconds));
        }
        boolean torch=has(s,"flashlight","flash light","torch","torchlight","torch light","టార్చ్","టార్చ్ లైట్","ఫ్లాష్ లైట్","లైట్","टॉर्च","फ्लैशलाइट");
        if(torch){
            if(has(s,"off","stop","turn off","ఆపు","ఆపేయ్","ఆపండి","ఆఫ్","off chey","off cheyyi","off karo","band karo","बंद","बुझा"))return cmd(Kind.FLASHLIGHT,"off");
            if(has(s,"on","turn on","switch on","వేయి","వెయ్యి","వేయండి","పెట్టు","ఆన్","వెలిగించు","on chey","on cheyyi","on karo","chalu karo","चालू","ऑन","जलाओ"))return cmd(Kind.FLASHLIGHT,"on");
        }
        if(has(s,"volume","sound","voice volume","వాల్యూమ్","సౌండ్","శబ్దం","ఆడియో","आवाज़","वॉल्यूम","वाल्यूम")){
            if(has(s,"up","increase","louder","raise","turn up","make louder","more volume","పెంచు","పెంచండి","ఎక్కువ","penchu","penchandi","badhao","बढ़ा","बढा","तेज़"))return cmd(Kind.VOLUME,"up");
            if(has(s,"down","decrease","reduce","lower","quieter","turn down","make quieter","less volume","తగ్గించు","తగ్గించండి","తక్కువ","tagginchu","tagginchandi","kam karo","कम","घटा"))return cmd(Kind.VOLUME,"down");
        }
        if(has(s,"wifi","wi fi","wi-fi","వైఫై","వై ఫై","वाईफाई","वाई फाई"))return cmd(Kind.WIFI_SETTINGS);
        if(has(s,"bluetooth","బ్లూటూత్","ब्लूटूथ"))return cmd(Kind.BLUETOOTH_SETTINGS);
        if(has(s,"mobile data","internet settings","data settings","network settings","మొబైల్ డేటా","मोबाइल डेटा"))return cmd(Kind.INTERNET_SETTINGS);
        if(has(s,"take a photo","take photo","ఫోటో తీయి","ఫోటో తీయండి","फोटो खींचो"))return cmd(Kind.CAMERA);
        if(has(s,"open messages","show messages","read messages","check messages","show sms","open sms","show my messages","read my messages","show new messages","new messages","show text messages","open text messages","check sms","read sms","messages chupinchu","message chudu","మెసేజెస్ చూపించు","మెసేజ్ లు చూడు","మెసేజ్ ఓపెన్","మెసేజ్లు చూపించు","మెసేజీలు చూపించు","మెసేజెస్ చదువు","మెసేజ్ చూపించు","మెసేజ్ చూడు","मैसेज दिखाओ","मैसेज पढ़ो","मेरे मैसेज दिखाओ","मैसेज खोलो","एसएमएस खोलो","message dikhao","message padho"))return cmd(Kind.SHOW_MESSAGES);
        if(has(s,"open settings","phone settings","show settings","settings open","change settings","open sannidhi settings","సెట్టింగ్స్ ఓపెన్","సెట్టింగ్స్ తెరువు","సెట్టింగ్స్ చూపించు","सेटिंग खोलो","सेटिंग्स खोलो","settings kholo","settings teruvu"))return cmd(Kind.SHOW_SETTINGS);
        return null;
    }
}
