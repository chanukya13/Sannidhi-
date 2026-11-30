package org.sannidhi.nativeapp;
import java.util.*;
public class IntentInterpreterSelfTest {
    private static int count;
    private static void eq(VoiceRouter.Kind expected,String result,String spoken,List<VoiceRouter.Item> apps){
        VoiceRouter.Kind actual=IntentInterpreter.decode(result,spoken,apps).kind;
        if(actual!=expected)throw new AssertionError(spoken+" expected "+expected+" got "+actual);count++;
    }
    public static void main(String[] a){
        List<VoiceRouter.Item> apps=Arrays.asList(new VoiceRouter.Item("github","GitHub","git hub","గిట్ హబ్"),new VoiceRouter.Item("youtube","YouTube","యూట్యూబ్"),new VoiceRouter.Item("music","YouTube Music","యూట్యూబ్ మ్యూజిక్"));
        eq(VoiceRouter.Kind.CHECK_NOTIFICATIONS,"ACTION: CHECK_NOTIFICATIONS","Did anything come in while I was asleep?",apps);
        eq(VoiceRouter.Kind.SHOW_PHOTOS,"ACTION: SHOW_PHOTOS","నిన్న తీసిన ఫోటోలు ఒకసారి",apps);
        eq(VoiceRouter.Kind.SHOW_CALLS,"ACTION: SHOW_CALLS","किस किस ने फ़ोन किया था",apps);
        eq(VoiceRouter.Kind.OPEN,"ACTION: OPEN","Take me over to GitHub please",apps);
        eq(VoiceRouter.Kind.OPEN,"ACTION: OPEN","యూట్యూబ్ మ్యూజిక్ లోకి వెళ్దాం",apps);
        eq(VoiceRouter.Kind.UNKNOWN,"ACTION: OPEN","get me a new app",apps);
        eq(VoiceRouter.Kind.UNKNOWN,"ACTION: OPEN","GitHub or YouTube",apps);
        eq(VoiceRouter.Kind.UNKNOWN,"ACTION: CALL","do something",apps);
        eq(VoiceRouter.Kind.UNKNOWN,"ACTION: RECORD","do something",apps);
        eq(VoiceRouter.Kind.UNKNOWN,"ACTION: SEND_SMS","tell me the time",apps);
        eq(VoiceRouter.Kind.UNKNOWN,"ACTION: CHECK_NOTIFICATIONS","don't check notifications",apps);
        eq(VoiceRouter.Kind.UNKNOWN,"ACTION: SHOW_MESSAGES","tell me my password",apps);
        eq(VoiceRouter.Kind.UNKNOWN,"ACTION: SHOW_PHOTOS | arbitrary payload","show pictures",apps);
        eq(VoiceRouter.Kind.UNKNOWN,"ACTION: OPEN and ACTION: CAMERA","GitHub",apps);
        eq(VoiceRouter.Kind.UNKNOWN,"ACTION: CHECK_NOTIFICATIONS. Done","check notifications",apps);
        eq(VoiceRouter.Kind.ANSWER,"ANSWER: New Delhi is the capital of India.","Capital of India?",apps);
        eq(VoiceRouter.Kind.MEDIA_VIDEO,"ACTION: MEDIA_VIDEO | paneer recipe","Could we watch a paneer recipe today",apps);
        eq(VoiceRouter.Kind.UNKNOWN,"ACTION: MEDIA_VIDEO | unrelated video","Could we watch a paneer recipe today",apps);
        eq(VoiceRouter.Kind.MEDIA_MUSIC,"ACTION: MEDIA_MUSIC","Some songs would be nice",apps);
        eq(VoiceRouter.Kind.SET_ALARM,"ACTION: SET_ALARM","Make sure I wake at 7:30 AM",apps);
        eq(VoiceRouter.Kind.UNKNOWN,"ACTION: SET_ALARM","wake me up sometime",apps);
        eq(VoiceRouter.Kind.SET_TIMER,"ACTION: SET_TIMER","I need a timer for 10 minutes",apps);
        eq(VoiceRouter.Kind.UNKNOWN,"ACTION: SET_TIMER","I need a timer",apps);
        if(IntentInterpreter.eligible("check notifications",.15f))throw new AssertionError("low confidence");count++;
        if(IntentInterpreter.eligible("call Chinna",.9f))throw new AssertionError("call fallback");count++;
        System.out.println("PASS: "+count+" AI interpretation and safety checks");
    }
}
