package org.sannidhi.nativeapp;

import java.util.*;
import java.util.regex.*;
import static org.sannidhi.nativeapp.VoiceRouter.Kind;

/** Only explicitly requested daily routines are saved. Never interpret a
 * conversation about someone's schedule as permission to create one. */
final class RoutineCommands {
    static VoiceRouter.Command parse(String text,String s,List<VoiceRouter.Item> apps){
        boolean daily=VoiceRouter.has(s,"every day","everyday","daily","each day","ప్రతి రోజు","ప్రతిరోజు","రోజూ","రోజు రోజూ","हर दिन","रोज़","रोज","प्रतिदिन");
        boolean action=VoiceRouter.has(s,"remind","reminder","check","notify","tell me","alert","గుర్తు","చెక్","చూడు","చెప్పు","याद","चेक","देखो","बताओ");
        if(VoiceRouter.has(s,"today routines","today's routines","daily routines","show routines","my routines","రోజువారీ పనులు","నా రోజువారీ పనులు","रोज़ के काम","मेरे रोज के काम") )
            return new VoiceRouter.Command(Kind.SHOW_ROUTINES);
        if(!daily&&VoiceRouter.has(s,"open my class","open class","join my class","join class","attend class","క్లాస్ తెరువు","క్లాసు తెరువు","క్లాస్ ఓపెన్","क्लास खोलो","क्लास शुरू करो","क्लास में चलो"))return new VoiceRouter.Command(Kind.OPEN_ROUTINE);
        if(!daily||!action)return null;
        boolean medicine=VoiceRouter.has(s,"medicine","tablet","dose","మందు","మాత్ర","దవా","दवा","गोली");
        if(medicine&&VoiceRouter.has(s,"took","taken","vesukunna","వేసుకున్నా","వేసుకున్నాను","తీసుకున్నా","खा ली","ले ली"))return null;
        String time=time(text);
        Set<String> matched=new LinkedHashSet<>();
        List<VoiceRouter.Item> combined=new ArrayList<>(apps);
        for(VoiceRouter.Item item:AppAliases.knownItems())if(combined.stream().noneMatch(a->a.id.equals(item.id)))combined.add(item);
        int longest=0;
        for(VoiceRouter.Item item:combined)for(String alias:item.aliases){
            String norm=VoiceRouter.norm(alias);
            if(VoiceRouter.has(s,norm)&&norm.length()>=longest){
                if(norm.length()>longest){longest=norm.length();matched.clear();}
                matched.add(item.id);
            }
        }
        if(matched.size()>1)return new VoiceRouter.Command(Kind.AMBIGUOUS);
        String pack=matched.isEmpty()?"":matched.iterator().next();
        boolean classType=VoiceRouter.has(s,"class","classes","lesson","school","meeting","study","క్లాస్","క్లాసు","పాఠం","మీటింగ్","क्लास","कक्षा","मीटिंग","पढ़ाई");
        // A bare "every day at 8" uses 08:00; if PM is intended the elder
        // can say "8 PM"/evening or select a time on the setup screen.
        return new VoiceRouter.Command(Kind.ADD_ROUTINE,time,false,pack+"|"+(classType?"class":medicine?"medicine":"event"));
    }
    static String time(String text){
        String s=VoiceRouter.norm(text);
        // Ignore duration clauses, e.g. "one hour every day at 7 PM".
        s=s.replaceAll("(?iu)(?:[0-9]+|one|two|three|four|five|six|seven|eight|nine|ten|ఒక|రెండు|మూడు|एक|दो|तीन)\\s+(?:hours?|hrs?|minutes?|mins?|గంటలు?|నిమిషాలు?|घंटे?|मिनट)\\b"," ");
        return EverydayCommands.time(s);
    }
}
