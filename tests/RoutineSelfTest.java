package org.sannidhi.nativeapp;
import java.util.*;
import java.time.*;

public final class RoutineSelfTest {
    static int count;
    static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);count++;System.out.println("PASS "+label);}
    static VoiceRouter.Command parse(String s){return VoiceRouter.parse(s,AppAliases.knownItems(),Collections.emptyList());}
    public static void main(String[] args){
        VoiceRouter.Command c=parse("Check every day at 8:00 and get a reminder to attend this class");
        check(c.kind==VoiceRouter.Kind.ADD_ROUTINE&&c.target.equals("08:00")&&c.message.equals("|class"),"user daily class needs app selection");
        c=parse("Remind me every day at 7 PM to attend my Zoom class");
        check(c.kind==VoiceRouter.Kind.ADD_ROUTINE&&c.target.equals("19:00")&&c.message.equals("us.zoom.videomeetings|class"),"daily Zoom class");
        c=parse("Remind me every day at 8 AM to check Telegram");
        check(c.kind==VoiceRouter.Kind.ADD_ROUTINE&&c.target.equals("08:00")&&c.message.startsWith("org.telegram.messenger|"),"daily Telegram update");
        c=parse("Check every day at 7 PM for my 1 hour Zoom class");
        check(c.kind==VoiceRouter.Kind.ADD_ROUTINE&&c.target.equals("19:00"),"duration is not time of day");
        c=parse("ప్రతి రోజు ఉదయం ఎనిమిది గంటలకు జూమ్ క్లాస్ గుర్తు చేయి");
        check(c.kind==VoiceRouter.Kind.ADD_ROUTINE&&c.target.equals("08:00")&&c.message.startsWith("us.zoom.videomeetings|"),"Telugu daily class");
        c=parse("हर दिन शाम सात बजे ज़ूम क्लास याद दिलाओ");
        check(c.kind==VoiceRouter.Kind.ADD_ROUTINE&&c.target.equals("19:00")&&c.message.startsWith("us.zoom.videomeetings|"),"Hindi daily class");
        check(parse("do not remind me every day at 8 AM to check Telegram").kind==VoiceRouter.Kind.STOP,"negated routine never saved");
        check(parse("I attend Zoom class every day").kind!=VoiceRouter.Kind.ADD_ROUTINE,"conversation is not a request");
        check(parse("open my class").kind==VoiceRouter.Kind.OPEN_ROUTINE,"voice opens saved class");
        check(parse("show routines").kind==VoiceRouter.Kind.SHOW_ROUTINES,"voice lists routines");
        check(parse("daily routines").kind==VoiceRouter.Kind.SHOW_ROUTINES,"daily routine list shortcut");
        check(parse("Remind me every day for Zoom class").target.isEmpty(),"missing time is not invented");
        check(VoiceRouter.finalCommand(List.of("Remind me every day at 7 PM to attend Zoom class","Remind me every day at 8 PM to attend Zoom class"),null,AppAliases.knownItems(),List.of()).kind==VoiceRouter.Kind.AMBIGUOUS,"conflicting routine times blocked");
        c=VoiceRouter.finalCommand(List.of("play Super Bottom from YouTube","play Super Batam from YouTube"),null,AppAliases.knownItems(),List.of());
        check(c.kind==VoiceRouter.Kind.MEDIA_VIDEO&&c.message.equals("super bottom"),"similar media transcripts do not trigger unnecessary retry");
        check(VoiceRouter.finalCommand(List.of("play Super Bottom from YouTube","call Chinna"),null,AppAliases.knownItems(),List.of(new VoiceRouter.Item("c","Chinna"))).kind==VoiceRouter.Kind.AMBIGUOUS,"conflicting call never guessed");
        check(parse("play songs").kind==VoiceRouter.Kind.MEDIA_MUSIC&&parse("play songs").message.isEmpty(),"generic songs resume mode");
        TimeZone tz=TimeZone.getTimeZone("Asia/Kolkata");
        long now=Instant.parse("2026-11-29T01:00:00Z").toEpochMilli(); // 06:30 IST
        long first=RoutineRules.next(now,8,0,tz);
        check(first==Instant.parse("2026-11-29T02:30:00Z").toEpochMilli(),"same-day 8 AM");
        check(RoutineRules.next(first,8,0,tz)==Instant.parse("2026-11-30T02:30:00Z").toEpochMilli(),"strictly next daily occurrence");
        check(RoutineRules.today(first,now,tz),"same local day");
        check(!RoutineRules.today(first,first-86400000L,tz),"yesterday not a new update");
        check(!RoutineRules.today(first,first+1,tz),"future timestamp not counted");
        check(RoutineRules.matches("book class",List.of("Book Class","Live tomorrow")),"match group title");
        check(!RoutineRules.matches("book class",List.of("Different group")),"unrelated group ignored");
        check(RoutineRules.matches("",List.of()),"generic app update");
        check(RoutineRules.videoId("https://www.youtube.com/watch?v=abcdefghijk").equals("abcdefghijk"),"save exact video ID");
        check(RoutineRules.videoId("https://youtu.be/abcdefghijk?si=abc").equals("abcdefghijk"),"short share link");
        check(RoutineRules.videoId("https://www.youtube.com/live/abcdefghijk").equals("abcdefghijk"),"livestream link");
        check(RoutineRules.videoId("https://youtube.com.evil.test/watch?v=abcdefghijk").isEmpty(),"not YouTube host");
        check(RoutineRules.videoId("https://youtube.com/results?search_query=abc").isEmpty(),"search is not an exact video");
        check(!RoutineRules.validLink("javascript:alert(1)"),"non-HTTPS link rejected");
        check(!RoutineRules.validLink("https://name:pass@example.com"),"embedded credentials rejected");
        check(RoutineRules.validLink("https://zoom.us/j/123456789"),"user-supplied class link permitted");
        System.out.println(count+" routine and media checks passed");
    }
}
