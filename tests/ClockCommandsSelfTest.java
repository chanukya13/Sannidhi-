package org.sannidhi.nativeapp;

import java.util.*;
import static org.sannidhi.nativeapp.VoiceRouter.Kind;

public final class ClockCommandsSelfTest {
    private static final List<VoiceRouter.Item> APPS=AppAliases.knownItems();
    private static final List<VoiceRouter.Item> CONTACTS=List.of(new VoiceRouter.Item("chinna","Chinna"));
    private static int checks;

    private static void check(boolean condition,String name){
        if(!condition)throw new AssertionError(name);
        checks++;
    }
    private static void command(String speech,Kind kind,String target){
        VoiceRouter.Command actual=VoiceRouter.parse(speech,APPS,CONTACTS);
        check(actual.kind==kind&&actual.target.equals(target),speech+" -> "+actual.key());
    }
    private static void alternatives(Kind kind,String... transcripts){
        VoiceRouter.Command actual=VoiceRouter.finalCommand(List.of(transcripts),null,APPS,CONTACTS);
        check(actual.kind==kind,Arrays.toString(transcripts)+" -> "+actual.key());
    }
    private static void followUp(Kind pending,Kind expected,String target,float[] scores,String... transcripts){
        VoiceRouter.Command result=ClockCommands.parameter(pending,List.of(transcripts),scores,APPS,CONTACTS);
        check(result.kind==expected&&result.target.equals(target),Arrays.toString(transcripts)+" -> "+result.key());
    }

    public static void main(String[] args){
        command("Keep alarm at 9:30",Kind.SET_ALARM,"09:30");
        command("Remove the alarm at 9:30",Kind.DISMISS_ALARM,"09:30");
        command("Cancel my alarm for nine thirty PM",Kind.DISMISS_ALARM,"21:30");
        command("Can you turn the 9:30pm alarm off?",Kind.DISMISS_ALARM,"21:30");
        command("Delete the quarter past eight alarm",Kind.DISMISS_ALARM,"08:15");
        command("Remove the alarm at nine forty seven",Kind.DISMISS_ALARM,"09:47");
        command("Remove the alarm at 00:00",Kind.DISMISS_ALARM,"00:00");
        command("Remove the alarm at 12 noon",Kind.DISMISS_ALARM,"12:00");
        command("ఉదయం తొమ్మిదిన్నరకు అలారం పెట్టు",Kind.SET_ALARM,"09:30");
        command("తొమ్మిదిన్నర అలారం తీసేయి",Kind.DISMISS_ALARM,"09:30");
        command("రాత్రి 9:30కి అలారం ఆపేయ్",Kind.DISMISS_ALARM,"21:30");
        command("ఉదయం తొమ్మిది గంటల ముప్పైకి అలారం తీసేయండి",Kind.DISMISS_ALARM,"09:30");
        command("alarm teesey at 9:30",Kind.DISMISS_ALARM,"09:30");
        command("साढ़े नौ बजे का अलार्म लगाओ",Kind.SET_ALARM,"09:30");
        command("साढ़े नौ का अलार्म हटा दो",Kind.DISMISS_ALARM,"09:30");
        command("रात ९:३०बजे का अलार्म बंद करो",Kind.DISMISS_ALARM,"21:30");
        command("saat baje alarm band karo",Kind.DISMISS_ALARM,"07:00");
        command("cancel next alarm",Kind.DISMISS_ALARM,"next");
        command("remove my alarm",Kind.DISMISS_ALARM_TIME_NEEDED,"");
        command("cancel the alarm at 9:99",Kind.DISMISS_ALARM_TIME_NEEDED,"");
        command("remove the alarm at 7 or 9",Kind.DISMISS_ALARM_TIME_NEEDED,"");
        command("What time is my alarm?",Kind.SHOW_ALARMS,"");
        command("Did I set an alarm at 9:30?",Kind.SHOW_ALARMS,"");
        command("My alarm is set for 9:30",Kind.SHOW_ALARMS,"");
        command("I think the alarm went off",Kind.SHOW_ALARMS,"");
        command("How much time is left on the timer?",Kind.SHOW_TIMERS,"");
        command("alarm at 9:30",Kind.SET_ALARM,"09:30");
        command("show my alarms",Kind.SHOW_ALARMS,"");
        command("delete all alarms",Kind.MANAGE_ALARMS,"");
        command("change my alarm from 9:30 to 10",Kind.MANAGE_ALARMS,"");
        command("cancel tomorrow's alarm at 9",Kind.MANAGE_ALARMS,"");
        command("snooze the alarm for five minutes",Kind.SNOOZE_ALARM,"5");
        command("snooze alarm",Kind.SNOOZE_ALARM,"");
        command("set a timer for five minutes",Kind.SET_TIMER,"300");
        command("set an alarm in ten minutes",Kind.SET_TIMER,"600");
        command("stop the five-minute timer",Kind.MANAGE_TIMERS,"");
        command("टाइमर बंद करो",Kind.MANAGE_TIMERS,"");
        command("టైమర్ ఆపు",Kind.MANAGE_TIMERS,"");
        command("pause my timer",Kind.MANAGE_TIMERS,"");
        command("restart my timer",Kind.MANAGE_TIMERS,"");
        command("show all timers",Kind.SHOW_TIMERS,"");
        command("clear expired timers",Kind.DISMISS_EXPIRED_TIMERS,"");
        command("cancel the reminder at 9:30",Kind.DISMISS_ALARM,"09:30");
        command("cancel my daily reminder",Kind.SHOW_ROUTINES,"");
        command("please don't remove the 9:30 alarm",Kind.STOP,"");
        command("cancel",Kind.STOP,"");
        command("call Chinna and remove the alarm",Kind.AMBIGUOUS,"");
        command("search Google for how to remove an alarm",Kind.WEB_SEARCH,"");
        command("play Stop Alarm on YouTube",Kind.MEDIA_VIDEO,MediaCommands.YOUTUBE);
        alternatives(Kind.DISMISS_ALARM,"remove the alarm at 9:30","remove the alarm");
        alternatives(Kind.AMBIGUOUS,"remove the alarm at 9:30","set the alarm at 9:30");
        alternatives(Kind.AMBIGUOUS,"remove the alarm at 9:30","remove the alarm at 9:40");
        alternatives(Kind.AMBIGUOUS,"remove the alarm at 9:30","cancel");
        alternatives(Kind.AMBIGUOUS,"keep alarm at 9:30","cancel the alarm");
        alternatives(Kind.AMBIGUOUS,"alarm went off","remove the alarm at 9:30");
        followUp(Kind.DISMISS_ALARM,Kind.DISMISS_ALARM,"21:30",null,"nine thirty PM","nine thirty pm");
        followUp(Kind.DISMISS_ALARM,Kind.AMBIGUOUS,"",null,"nine thirty","ten thirty");
        followUp(Kind.DISMISS_ALARM,Kind.AMBIGUOUS,"",null,"set alarm at 9:30");
        followUp(Kind.SET_ALARM,Kind.STOP,"",null,"cancel");
        followUp(Kind.SET_ALARM,Kind.UNKNOWN,"",new float[]{0.35f},"nine thirty");
        followUp(Kind.SET_TIMER,Kind.SET_TIMER,"300",null,"five minutes");
        check(SpeechRecovery.firstTranscript(Arrays.asList(null," ","remove alarm")).equals("remove alarm"),"ignore empty speech hypotheses");
        check(!SpeechRecovery.hasTranscript(List.of(" ","")), "blank final results are recognition errors");
        check(SpeechRecovery.commandLocale("auto","te-IN",2,true,"te-IN","en-IN").equals("en-IN"),"retry changes bilingual locale");
        check(SpeechRecovery.videoSearch("remove the alarm at 9:30",3,true,APPS)==null,"partial cannot dismiss an alarm");
        check(ConversationRules.cloudQuestion("How do rainbows form?"),"general question can use configured Gemini");
        check(!ConversationRules.cloudQuestion("What is my OTP 121 323?"),"private text stays off the relay");
        System.out.println(checks+" clock, speech, and answer routing checks passed");
    }
}
