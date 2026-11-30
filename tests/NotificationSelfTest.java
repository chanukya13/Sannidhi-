package org.sannidhi.nativeapp;
import java.util.*;
import static org.sannidhi.nativeapp.VoiceRouter.Kind;
public final class NotificationSelfTest {
    static int count;
    static final List<VoiceRouter.Item> apps=AppAliases.knownItems();
    static final List<VoiceRouter.Item> contacts=List.of(new VoiceRouter.Item("c","Chinna"));
    static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);count++;System.out.println("PASS "+label);}
    static void route(String s,Kind expected){VoiceRouter.Command c=VoiceRouter.parse(s,apps,contacts);check(c.kind==expected,s+" => "+expected+" (got "+c.kind+")");}
    public static void main(String[] args){
        for(String s:List.of("Check my notifications","Can you please check my notifications","check notifications","check notification","check notificashuns","show my notifications","show all notifications","read my notifications","tell me my notifications","how many notifications do I have","do I have any notifications","what are my notifications","what notifications have arrived","notifications","open notification bar","open notification shade","నోటిఫికేషన్లు చూడు","నా నోటిఫికేషన్స్ చెక్ చెయ్","నోటిఫికేషన్లు వచ్చాయా","నోటిఫికేషన్లు ఉన్నాయా","నోటిఫికేషన్లు ఎన్ని ఉన్నాయి","notification check chey","notifications chudu","notification cheppu","मेरे नोटिफिकेशन देखो","नोटिफ़िकेशन पढ़कर बताओ","कितने नोटिफिकेशन आए हैं","मेरी सूचनाएं दिखाओ","notifications check karo","notification dikhao"))route(s,Kind.CHECK_NOTIFICATIONS);
        route("check fake messages",Kind.SCAN_MESSAGES);
        route("check suspicious notifications",Kind.SCAN_MESSAGES);
        route("do not check my notifications",Kind.STOP);
        route("నోటిఫికేషన్ చూడకు",Kind.UNKNOWN);
        route("नोटिफिकेशन मत देखो",Kind.STOP);
        route("what are notifications",Kind.ANSWER);
        route("show my messages",Kind.SHOW_MESSAGES);
        route("call Chinna",Kind.CALL);
        route("play Suprabhatam from YouTube",Kind.MEDIA_VIDEO);
        route("remind me every day at 7 PM to check notifications from Zoom",Kind.ADD_ROUTINE);
        check(!NotificationCommands.requested("turn off notifications"),"do not disable notifications");
        check(!NotificationCommands.requested("show notification settings"),"do not intercept settings");
        check(!ConversationRules.question("how many notifications do I have"),"notification counts never go to language model");
        check(VoiceRouter.finalCommand(List.of("check my notifications","show notifications"),null,apps,contacts).kind==Kind.CHECK_NOTIFICATIONS,"recognition alternatives agree");
        check(VoiceRouter.finalCommand(List.of("check my notifications","call Chinna"),null,apps,contacts).kind==Kind.AMBIGUOUS,"conflicting call not triggered");
        check(VoiceRouter.finalCommand(List.of("check my notifications","stop"),null,apps,contacts).kind==Kind.AMBIGUOUS,"cancel conflict blocked");
        check(new NotificationCommands.Summary(Collections.emptyMap()).total==0,"empty active notification set");
        Map<String,Integer> source=new HashMap<>();source.put("com.whatsapp",4);source.put("com.google.android.youtube",2);source.put("org.telegram.messenger",1);
        NotificationCommands.Summary summary=new NotificationCommands.Summary(source);
        check(summary.total==7,"sum notifications");check(summary.sources.get(0).getKey().equals("com.whatsapp"),"largest app count first");
        System.out.println(count+" notification checks passed");
    }
}
