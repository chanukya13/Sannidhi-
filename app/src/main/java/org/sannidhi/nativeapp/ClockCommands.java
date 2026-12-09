package org.sannidhi.nativeapp;

import java.util.List;
import static org.sannidhi.nativeapp.EverydayCommands.*;
import static org.sannidhi.nativeapp.VoiceRouter.Kind;

/** Clock actions with distinct verbs, even when Android needs to show its own UI. */
final class ClockCommands {
    static final String[] ALARM={"alarm","alarms","అలారం","అలారమ్","अलार्म","अलारम","एलार्म"};
    static final String[] TIMER={"timer","timers","countdown","టైమర్","टाइमर"};
    private static final String[] REMINDER={"reminder","reminders","గుర్తు","रिमाइंडर","याद दिलाना"};
    private static final String[] REMOVE={"cancel","remove","dismiss","delete","clear","disable","turn off","switch off","stop","off",
        "ఆపు","ఆపేయ్","ఆపండి","తీసేయ్","తీసేయి","తీసేయండి","తీసివేయి","రద్దు","ఆఫ్","aapu","teesey","teeseyi",
        "हटाओ","हटा दो","हटाइए","बंद","रद्द","रोक","band karo","hata do"};
    private static final String[] SET={"set","keep","put","start","enable","turn on","పెట్టు","వెయ్యి","సెట్","ఆన్","pettandi","pettu","lagao","लगाओ","लगा दो","लगाइए","चालू"};
    private static final String[] CHANGE={"change","move","reschedule","edit","reset","restart","pause","resume","repeat","daily","every day",
        "మార్చు","మార్చండి","ప్రతిరోజు","రోజూ","बदल","बदलो","हर दिन","रोज","रोज़","dobara"};
    private static final String[] SHOW={"show","open","list","view","check","see","చూపించు","చూడు","తెరువు","दिखाओ","देखो","खोलो","chupinchu","dikhao"};

    static VoiceRouter.Command manage(String text,String words){
        boolean alarm=has(words,ALARM),timer=has(words,TIMER),reminder=has(words,REMINDER);
        if(!alarm&&!timer&&!reminder)return null;
        if((alarm||timer)&&statusQuestion(words))return cmd(alarm?Kind.SHOW_ALARMS:Kind.SHOW_TIMERS);
        if(reportedState(words))return cmd(alarm?Kind.SHOW_ALARMS:timer?Kind.SHOW_TIMERS:Kind.SHOW_ROUTINES);
        boolean remove=has(words,REMOVE),change=has(words,CHANGE),show=has(words,SHOW);
        boolean dated=has(words,"tomorrow","today","రేపు","ఈరోజు","कल","आज");
        boolean snooze=alarm&&has(words,"snooze","స్నూజ్","स्नूज़","स्नूज");
        if(!(remove||change||show||snooze||(alarm&&dated)))return null;
        if(!alarm&&!timer&&!remove&&!has(words,"change reminder","reschedule reminder","edit reminder","show reminders","show my reminders","list reminders","open reminders","గుర్తులు చూపించు","रिमाइंडर दिखाओ"))return null;
        if(has(words,"what is","what are","why does","how does","meaning","అంటే ఏమిటి","क्या होता है"))return null;
        if((alarm&&timer)||((remove||snooze)&&has(words,SET))||(remove&&snooze))return cmd(Kind.AMBIGUOUS);
        boolean manual=change||dated||has(words,"how to","how do i","all","every","అన్ని","सभी","सारे");
        if(alarm){
            if(manual)return cmd(Kind.MANAGE_ALARMS);
            if(snooze){
                int seconds=duration(text);
                if(!time(text).isEmpty()&&seconds==0)return cmd(Kind.MANAGE_ALARMS);
                return cmd(Kind.SNOOZE_ALARM,seconds>0&&seconds%60==0?Integer.toString(seconds/60):"");
            }
            if(remove){
                if(has(words,"next","upcoming","తర్వాతి","अगला","अगले")&&time(text).isEmpty())return cmd(Kind.DISMISS_ALARM,"next");
                String time=time(text);
                return time.isEmpty()?cmd(Kind.DISMISS_ALARM_TIME_NEEDED):cmd(Kind.DISMISS_ALARM,time);
            }
            return cmd(Kind.SHOW_ALARMS);
        }
        if(timer||duration(text)>0){
            if(timer&&remove&&!manual&&has(words,"expired","finished","completed","ముగిసిన","खत्म","समाप्त"))
                return cmd(Kind.DISMISS_EXPIRED_TIMERS);
            return cmd(remove||change?Kind.MANAGE_TIMERS:Kind.SHOW_TIMERS);
        }
        if(remove&&!manual&&has(words,"at","కి","కు","बजे")){
            String time=time(text);
            if(!time.isEmpty())return cmd(Kind.DISMISS_ALARM,time);
        }
        return cmd(Kind.SHOW_ROUTINES);
    }

    private static boolean statusQuestion(String words){
        return words.matches("^(?:what time|when (?:is|does|will)|which|do i have|have i set|did i set|(?:is|are|was) my|how much time).+")
            ||has(words,"ఎన్ని గంటలకు అలారం","అలారం ఉందా","कितने बजे का अलार्म","अलार्म लगा है","टाइमर कितना बाकी");
    }
    private static boolean reportedState(String words){
        return has(words,"alarm is set","alarm went off","alarm keeps going off","timer is already set","timer is running","timer went off");
    }
    static boolean scheduleRequested(String words){
        return !reportedState(words)&&(has(words,SET)||has(words,"need a timer","need an alarm","want a timer","want an alarm")
            ||words.matches("^(?:an? )?(?:alarm|timer|countdown) (?:at|for|in) .+"));
    }

    static VoiceRouter.Command parameter(Kind kind,List<String> transcripts,float[] scores,List<VoiceRouter.Item> apps,List<VoiceRouter.Item> contacts){
        Kind missing=kind==Kind.SET_ALARM?Kind.ALARM_TIME_NEEDED:kind==Kind.DISMISS_ALARM?Kind.DISMISS_ALARM_TIME_NEEDED:Kind.TIMER_DURATION_NEEDED;
        String target="";
        for(int i=0;i<transcripts.size();i++){
            if(!VoiceRouter.credible(scores,i))continue;
            String text=transcripts.get(i);
            VoiceRouter.Command reply=VoiceRouter.parse(text,apps,contacts);
            if(i==0&&reply.kind==Kind.STOP)return reply;
            if(reply.kind!=Kind.UNKNOWN&&reply.kind!=kind&&reply.kind!=missing)return cmd(Kind.AMBIGUOUS);
            String value=reply.kind==kind?reply.target:kind==Kind.SET_TIMER?Integer.toString(duration(text)):time(text);
            if(i==0){
                if(value.isEmpty()||value.equals("0")||!VoiceRouter.primaryConfident(scores))return cmd(Kind.UNKNOWN);
                target=value;
            }else if(!value.isEmpty()&&!value.equals("0")&&!value.equals(target))return cmd(Kind.AMBIGUOUS);
        }
        return target.isEmpty()?cmd(Kind.UNKNOWN):cmd(kind,target);
    }
}
