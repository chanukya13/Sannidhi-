package org.sannidhi.nativeapp;
import java.util.*;

/** Completed requests for a local summary, not notification settings,
 * cancellation, or general questions about what notifications mean. */
final class NotificationCommands {
    static boolean requested(String raw){
        String s=NaturalCommands.canonical(VoiceRouter.norm(raw));
        if(VoiceRouter.has(s,"don't","do not","dont","never","cancel","stop","disable","enable","turn off","turn on","clear","delete","dismiss","settings","permission","access","every day","everyday","daily","remind","వద్దు","చేయకు","చెయ్యకు","సెట్టింగ్స్","ఆఫ్","ఆన్","मत","नहीं","सेटिंग","बंद","चालू","रोज़"))return false;
        boolean topic=VoiceRouter.has(s,"notification","notifications","notificaton","notifictions","notificashuns","notificashan","notification bar","notification shade","నోటిఫికేషన్","నోటిఫికేషన్లు","నోటిఫికేషన్స్","నోటిఫికేషన్‌లు","నోటిఫికేషన్సు","నోటిఫికేషన్ లు","నోటిఫికేషన్ వచ్చాయా","నోటిఫికేషన్లు వచ్చాయా","నోటిఫికేషన్లు ఉన్నాయా","नोटिफिकेशन","नोटिफ़िकेशन","नोटिफिकेशन्स","नोटिफिकेशंस","सूचनाएँ","सूचनाएं","सूचना");
        if(!topic||NaturalCommands.messageRequest(s))return false;
        if(VoiceRouter.has(s,"what is a notification","what are notifications","what is notification","notifications mean","how do notifications work","what does notification mean","నోటిఫికేషన్ అంటే","నोटिफिकेशन क्या है","नोटिफिकेशन क्या होता है"))return false;
        return VoiceRouter.eq(s,"notification","notifications","my notifications","new notifications","నోటిఫికేషన్లు","నోటిఫికేషన్స్","नोटिफिकेशन","सूचनाएं")
            ||VoiceRouter.has(s,"check","check my","check all","show","show my","read","read out","tell me","open","see","look at","review","any","how many","what notifications","what notification","what are my notifications","what are the notifications","list","do i have","what s in","what is in","notification check","notifications check","చెక్","చూడు","చూడండి","చెప్పు","చెప్పండి","చూపించు","చూపించండి","చదువు","చదవండి","ఉన్నాయా","వచ్చాయా","ఎన్ని","chudu","choodandi","cheppu","chupinchu","unnaya","vachaya","देखो","देखिए","दिखाओ","दिखाइए","पढ़ो","पढ़कर बताओ","चेक","बताओ","बताइए","कितने","आई हैं","आए हैं","हैं क्या","dekho","dikhao","batao","check chey","check cheyyi","check karo");
    }
    static final class Summary {
        final int total;
        final List<Map.Entry<String,Integer>> sources;
        Summary(Map<String,Integer> counts){
            int n=0;for(int count:counts.values())n+=count;total=n;
            sources=new ArrayList<>(counts.entrySet());
            sources.sort(Comparator.<Map.Entry<String,Integer>>comparingInt(Map.Entry::getValue).reversed().thenComparing(Map.Entry::getKey));
        }
    }
}
