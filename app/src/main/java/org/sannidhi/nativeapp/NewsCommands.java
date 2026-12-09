package org.sannidhi.nativeapp;

import java.util.regex.Pattern;
import static org.sannidhi.nativeapp.VoiceRouter.has;

/** Current public information goes to dated sources before conversational AI. */
final class NewsCommands {
    private static final Pattern SPOKEN_ENGLISH_ORDER=Pattern.compile("\\b(?:jivo|jivoh|givo|jee oh|g o)\\b|\\bgo(?=\\s+(?:that|for|on|about)\\b)");
    private static final Pattern ASK_PREFIX=Pattern.compile(
        "^(?:(?:what (?:are|is|were|was|s)|what happened|what s happening|what|which|tell me|read me|read out|give me|show|say|check|any|i want to know)\\s+)+");
    private static final Pattern NEWS_WORDS=Pattern.compile(
        "\\b(?:breaking news|top headlines|news updates?|news|headlines|current affairs|latest|current|recent|today s|today|kind of|some|any|aaj ki|taza|khabrein|khabar|samachar|ivala|varthalu|vaarthalu|vaartalu)\\b|తాజా వార్తలు|వార్తలు|న్యూస్|ముఖ్యాంశాలు|आज की|ताज़ा|ताजा|ख़बरें|खबरें|ख़बर|खबर|समाचार|सुर्खियाँ|न्यूज़|न्यूज");
    private static final Pattern QUERY_FILLER=Pattern.compile(
        "^(?:(?:the|a|an|me|on|of|about|or|for|in|and)\\s+)+|(?:\\s+(?:the|on|of|about|or|for|in|and))+$");

    static VoiceRouter.Command parse(String words){
        if(words.isEmpty()||words.length()>350||has(words,"password","otp","my phone number","bank account","aadhaar","pin number"))return null;
        if(has(words,"on youtube","from youtube","news channel","news video","watch the news","వార్తల వీడియో","యూట్యూబ్","न्यूज़ चैनल","यूट्यूब")
            ||words.startsWith("watch ")||words.startsWith("open google news")||words.startsWith("launch google news"))return null;
        boolean ev=has(words,"electric vehicle","electric vehicles","ev","evs","electric scooter","electric scooters","electric car","electric cars",
            "battery vehicles","ఎలక్ట్రిక్ వాహన","ఎలక్ట్రిక్ వెహికల్","ఎలక్ట్రిక్ స్కూటర్","ईवी","इलेक्ट्रिक वाहन","इलेक्ट्रिक गाड़ी");
        boolean government=has(words,"government order","government orders","government notification","official order","gazette","new rule","new rules",
            "new law","new laws","new policy","new regulation","new regulations","ప్రభుత్వ ఉత్తర్వు","కొత్త నిబంధన","सरकारी आदेश","नया नियम","नए नियम")
            ||ev&&has(words,"latest","new","recent","announced")&&has(words,"policy","rules","subsidy","registration","tax exemption");
        boolean spokenOrder=ev&&(SPOKEN_ENGLISH_ORDER.matcher(words).find()||has(words,"జీవో","జి ఓ","जी ओ","जीओ","जी वो"));
        if(government||spokenOrder){
            String request=spokenOrder?SPOKEN_ENGLISH_ORDER.matcher(words).replaceAll("government order"):words;
            String subject=ASK_PREFIX.matcher(request).replaceFirst("").replaceFirst("^(?:the )?(?:new|latest) ","")
                .replaceAll("\\b(?:that (?:is|was)|has been|was|is) (?:passed|issued|released)(?: on| for| about)?\\b"," ");
            return new VoiceRouter.Command(VoiceRouter.Kind.NEWS,"official",false,cleanSubject(subject));
        }
        boolean headlines=has(words,"news","headlines","current affairs","varthalu","vaarthalu","vaartalu","khabar","khabrein","samachar",
            "వార్తలు","న్యూస్","ముఖ్యాంశాలు","ख़बर","खबर","समाचार","सुर्खियाँ","न्यूज़","न्यूज");
        boolean roundup=VoiceRouter.eq(words,"what s happening today","what is happening today","what happened today","what s going on today");
        if(!headlines&&!roundup)return null;
        if(has(words,"what is the meaning of","what does news mean","what is fake news","avoid fake news","write a news article"))return null;
        String subject=cleanSubject(ASK_PREFIX.matcher(words).replaceFirst(""));
        return new VoiceRouter.Command(VoiceRouter.Kind.NEWS,"",false,roundup?"":subject);
    }
    private static String cleanSubject(String words){
        String subject=NEWS_WORDS.matcher(words).replaceAll(" ")
            .replaceAll("\\b(?:updates?|cheppu|cheppandi|batao|bataiye|sunao)\\b"," ")
            .replaceAll("చెప్పండి|చెప్పు|చూపించు|వినిపించు|ఏంటి|ఏమిటి|ఏమైనా|ఈరోజు|గురించి|बताइए|बताओ|सुनाइए|सुनाओ|दिखाओ|क्या है|क्या हैं|के बारे में|आज"," ")
            .replaceAll("\\s+"," ").trim();
        subject=QUERY_FILLER.matcher(subject).replaceAll("").trim();
        return subject.matches("(?:the|a|an|me|on|of|about|or|for|in|and)(?:\\s+(?:the|a|an|me|on|of|about|or|for|in|and))*")?"":subject;
    }
}
