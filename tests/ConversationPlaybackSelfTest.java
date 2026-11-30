package org.sannidhi.nativeapp;
import java.util.*;
import static org.sannidhi.nativeapp.VoiceRouter.Kind;

public final class ConversationPlaybackSelfTest {
    static int count;
    static final List<VoiceRouter.Item> APPS=AppAliases.knownItems();
    static final List<VoiceRouter.Item> CONTACTS=List.of(new VoiceRouter.Item("c","Chinna","చిన్నా","चिन्ना"));
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);count++;System.out.println("PASS "+name);}
    static VoiceRouter.Command parse(String s){return VoiceRouter.parse(s,APPS,CONTACTS);}
    static void kind(String s,Kind k){check(parse(s).kind==k,s+" -> "+k+" (got "+parse(s).kind+")");}
    public static void main(String[] args){
        kind("What is the capital of India",Kind.ANSWER);
        kind("Why is the sky blue",Kind.ANSWER);
        kind("Explain how the moon moves",Kind.ANSWER);
        kind("Tell me about a mango tree",Kind.ANSWER);
        kind("Tell me a joke",Kind.ANSWER);
        kind("Tell me a story",Kind.ANSWER);
        kind("How are you",Kind.ANSWER);
        kind("నమస్కారం",Kind.ANSWER);
        kind("ఆకాశం నీలంగా ఎందుకు ఉంటుంది",Kind.ANSWER);
        kind("భారతదేశ రాజధాని ఏమిటి",Kind.ANSWER);
        kind("भारत की राजधानी क्या है",Kind.ANSWER);
        kind("आसमान नीला क्यों है",Kind.ANSWER);
        kind("कहानी सुनाओ",Kind.ANSWER);
        kind("tell me more",Kind.ANSWER);
        kind("call Chinna",Kind.CALL);
        kind("open WhatsApp",Kind.OPEN);
        kind("take a photo",Kind.PHOTO_CAPTURE);
        kind("what time is it",Kind.TELL_TIME);
        kind("how much charge is left",Kind.BATTERY);
        kind("what is today's weather",Kind.WEB_SEARCH);
        kind("play paneer recipe",Kind.MEDIA_VIDEO);
        kind("how to make paneer",Kind.MEDIA_VIDEO);
        kind("set a reminder at 7 AM",Kind.SET_ALARM);
        kind("say stop",Kind.UNKNOWN);
        check(!ConversationRules.question("what is my bank balance"),"private balance question not forwarded");
        check(!ConversationRules.question("open WhatsApp"),"device action not classified as conversation");
        check(!ConversationRules.question("do not call Chinna"),"cancel not classified as conversation");
        check(!ConversationRules.localAnswer("what is the capital of India","te").isEmpty(),"offline Telugu common answer");
        check(!ConversationRules.localAnswer("why is the sky blue","hi").isEmpty(),"offline Hindi common answer");
        check(ConversationRules.localAnswer("why do airplanes fly","en").isEmpty(),"unknown local answer not fabricated");
        check(ConversationRules.prompt("Why?", "te", "").contains("Telugu"),"Telugu answer instruction");
        check(ConversationRules.prompt("Why?", "hi", "").contains("Hindi"),"Hindi answer instruction");
        check(ConversationRules.clean("**Hello**").equals("Hello"),"plain spoken answer");
        check(ConversationRules.clean("a".repeat(1000)).length()<=520,"bounded long answer");
        check(VoiceRouter.finalCommand(List.of("why is the sky blue","why the sky is blue"),null,APPS,CONTACTS).kind==Kind.ANSWER,"alternative phrasings answer once");
        check(VoiceRouter.finalCommand(List.of("how are you","call Chinna"),null,APPS,CONTACTS).kind==Kind.AMBIGUOUS,"question and call conflict never dial");
        kind("play Suprabhatam from YouTube",Kind.MEDIA_VIDEO);
        kind("play Subbubatham from YouTube",Kind.MEDIA_VIDEO);
        kind("Suprabhatam",Kind.MEDIA_VIDEO);
        check(VideoCatalog.exact("suprabhatam").id.equals("krGYd5tZe0A"),"verified MS Subbulakshmi rendition");
        check(VideoCatalog.exact("subbubatham").id.equals("krGYd5tZe0A"),"common transcription variant");
        check(VideoCatalog.exact("suprabhatham by MS Subbalak").id.equals("krGYd5tZe0A"),"spoken singer alias");
        check(VideoCatalog.exact("సుప్రభాతం").id.equals("krGYd5tZe0A"),"Telugu composition name");
        check(VideoCatalog.exact("suprabhatam by Anuradha Paudwal")==null,"do not substitute another singer");
        check(VideoCatalog.exact("Sai Baba suprabhatam")==null,"do not substitute another composition");
        check(VideoCatalog.exact("vishnu sahasranamam").id.equals("0tubv1OKDjg"),"verified second named track");
        check(VideoCatalog.exact("lag ja gale").id.equals("SXlzZLnUyis"),"verified Hindi track");
        check(VideoCatalog.regionalMatch("paneer recipe","te").id.equals("cPIYBUEAyxI"),"verified Telugu recipe video");
        check(VideoCatalog.regionalMatch("paneer recipe","hi")==null,"do not substitute language");
        kind("play songs",Kind.MEDIA_MUSIC);
        kind("resume music",Kind.MEDIA_CONTROL);
        check(VideoCatalog.generic(parse("play songs").message),"generic songs starts a new video");
        check(VideoCatalog.generic("some music"),"some music requests a fresh selection");
        check(!VideoCatalog.generic("suprabhatam"),"named song is not generic");
        check(VideoCatalog.useYouTubeForMusic("",true),"generic play uses YouTube");
        check(!VideoCatalog.useYouTubeForMusic("com.spotify.music",true),"explicit app remains preferred");
        check(!VideoCatalog.useYouTubeForMusic("",false),"saved provider switch off respected");
        check(!VideoCatalog.freshDefault("te",VideoCatalog.TELUGU.id).id.equals(VideoCatalog.TELUGU.id),"fresh generic selection avoids last video");
        check(VideoCatalog.validId(VideoCatalog.TELUGU.id),"valid video ID");
        check(!VideoCatalog.validId("https://example.com/"),"reject invented malformed ID");
        List<VideoRanking.Candidate> results=List.of(
                new VideoRanking.Candidate("aaaaaaaaaaa","Suprabhatam by MS Subbulakshmi","Saregama",100,1000,0),
                new VideoRanking.Candidate("bbbbbbbbbbb","Suprabhatam by MS Subbulakshmi","Music",150,900,1),
                new VideoRanking.Candidate("ccccccccccc","An unrelated music video","Other",100000,90000,2),
                new VideoRanking.Candidate("ddddddddddd","Suprabhatam by Anuradha Paudwal","Music",300,1300,3));
        check(VideoRanking.choose("suprabhatam by ms subbulakshmi",results,"",false).id.equals("bbbbbbbbbbb"),"rank matching singer by likes");
        check(VideoRanking.choose("suprabhatam",results,"",false).id.equals("ddddddddddd"),"choose most liked relevant version");
        check(VideoRanking.choose("suprabhatam",results,"ddddddddddd",true).id.equals("bbbbbbbbbbb"),"fresh play skips previous relevant video");
        check(VideoRanking.choose("paneer butter masala",results,"",false)==null,"never select unrelated video");
        System.out.println(count+" conversation and playback checks passed");
    }
}
