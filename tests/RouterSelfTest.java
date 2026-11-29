package org.sannidhi.nativeapp;
import java.util.*;
public class RouterSelfTest {
  static int count;
  static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);count++;System.out.println("PASS " + name);}
  public static void main(String[] args){
    List<VoiceRouter.Item> apps=List.of(
      new VoiceRouter.Item("com.whatsapp","WhatsApp","whats app","watsapp","వాట్సాప్","వాట్సప్","व्हाट्सऐप","वॉट्सऐप"),
      new VoiceRouter.Item("maps","Google Maps","maps","మ్యాప్స్"),
      new VoiceRouter.Item("google","Google","గూగుల్"),
      new VoiceRouter.Item("camera","Camera","కెమెరా"));
    List<VoiceRouter.Item> contacts=List.of(new VoiceRouter.Item("chinna","Chinna","చిన్నా","చిన్న","चिन्ना"),new VoiceRouter.Item("ramesh","Ramesh","రమేష్","रमेश"));
    check(VoiceRouter.parse("వాట్సప్ ఓపెన్ చెయ్",apps,contacts).target.equals("com.whatsapp"),"Telugu WhatsApp");
    check(VoiceRouter.parse("వాట్సాప్",apps,contacts).target.equals("com.whatsapp"),"bare exact app name");
    check(VoiceRouter.parse("Open Whats App",apps,contacts).target.equals("com.whatsapp"),"code switching");
    check(VoiceRouter.parse("व्हाट्सऐप खोल दो",apps,contacts).target.equals("com.whatsapp"),"Hindi WhatsApp");
    check(VoiceRouter.parse("Open Google Maps",apps,contacts).target.equals("maps"),"specific app name");
    check(VoiceRouter.parse("open camera",apps,contacts).target.equals("camera"),"installed app");
    check(VoiceRouter.parse("రమేష్ కాదు చిన్నాకి కాల్ చెయ్",apps,contacts).target.equals("chinna"),"self correction");
    check(VoiceRouter.parse("Ramesh actually no Chinna call",apps,contacts).target.equals("chinna"),"roman self correction");
    check(VoiceRouter.parse("don't open whatsapp",apps,contacts).kind==VoiceRouter.Kind.STOP,"negation");
    check(VoiceRouter.parse("ఆడియో రికార్డ్ చెయ్",apps,contacts).kind==VoiceRouter.Kind.RECORD,"record");
    check(VoiceRouter.parse("రికార్డింగ్ ఆపు",apps,contacts).kind==VoiceRouter.Kind.STOP_RECORD,"stop recording");
    check(VoiceRouter.alternatives(List.of("unrecognised","whatsapp open chey"),apps,contacts).target.equals("com.whatsapp"),"alternate transcript");
    check(VoiceRouter.alternatives(List.of("open whatsapp","open camera"),apps,contacts).kind==VoiceRouter.Kind.AMBIGUOUS,"ambiguous alternatives");
    check(VoiceRouter.finalCommand(List.of("yes"),null,apps,contacts).kind==VoiceRouter.Kind.UNKNOWN,"generic yes performs nothing");
    check(VoiceRouter.finalCommand(List.of("ఓపెన్ చెయ్"),null,apps,contacts).kind==VoiceRouter.Kind.UNKNOWN,"unnamed action performs nothing");
    check(VoiceRouter.finalCommand(List.of("కాల్ చెయ్","వద్దు"),null,apps,contacts).kind==VoiceRouter.Kind.UNKNOWN,"unnamed call with negation performs nothing");
    check(VoiceRouter.parse("Morning BP tablet vesukunna Ramesh ki cheppu night malli gurthu chey",apps,contacts).kind==VoiceRouter.Kind.MEDICINE,"multi-intent medicine");
    check(VoiceRouter.finalCommand(List.of("చిన్నాకి కాల్ చెయ్"),null,apps,contacts).target.equals("chinna"),"Telugu direct call");
    check(VoiceRouter.finalCommand(List.of("चिन्ना को कॉल करो"),new float[]{.9f},apps,contacts).target.equals("chinna"),"Hindi direct call");
    check(VoiceRouter.finalCommand(List.of("call Chinna"),null,apps,contacts).kind==VoiceRouter.Kind.CALL,"English direct call without score");
    check(VoiceRouter.finalCommand(List.of("call Chinna"),new float[]{.1f},apps,contacts).kind==VoiceRouter.Kind.AMBIGUOUS,"low confidence blocks call");
    check(VoiceRouter.finalCommand(List.of("hello","call Chinna"),null,apps,contacts).kind==VoiceRouter.Kind.AMBIGUOUS,"alternate alone cannot initiate call");
    check(VoiceRouter.finalCommand(List.of("call Chinna","call Ramesh"),new float[]{.9f,.85f},apps,contacts).kind==VoiceRouter.Kind.AMBIGUOUS,"conflicting names cannot dial");
    check(VoiceRouter.finalCommand(List.of("call Chinna","call Ramesh"),new float[]{.9f,.1f},apps,contacts).target.equals("chinna"),"weak conflicting alt ignored");
    check(VoiceRouter.finalCommand(List.of("call Chinna","వద్దు"),null,apps,contacts).kind==VoiceRouter.Kind.AMBIGUOUS,"negative alternative blocks direct call");
    check(VoiceRouter.finalCommand(List.of("call Chinna no"),null,apps,contacts).kind==VoiceRouter.Kind.STOP,"English negation");
    check(VoiceRouter.finalCommand(List.of("చిన్నాకి కాల్ వద్దు"),null,apps,contacts).kind==VoiceRouter.Kind.STOP,"Telugu negation");
    check(VoiceRouter.finalCommand(List.of("चिन्ना को कॉल मत करो"),null,apps,contacts).kind==VoiceRouter.Kind.STOP,"Hindi negation");
    check(VoiceRouter.finalCommand(List.of("Chinna"),null,apps,contacts).kind==VoiceRouter.Kind.UNKNOWN,"bare nickname never calls");
    check(VoiceRouter.finalCommand(List.of(),null,apps,contacts).kind==VoiceRouter.Kind.UNKNOWN,"silence never calls");
    check(VoiceRouter.finalCommand(List.of("Ramesh actually no Chinna call"),null,apps,contacts).target.equals("chinna"),"self correction direct call");
    check(VoiceRouter.finalCommand(List.of("వాట్సాప్ ఓపెన్ చెయ్"),null,apps,contacts).target.equals("com.whatsapp"),"direct Telugu app launch");
    check(VoiceRouter.finalCommand(List.of("make a call to Chinna"),null,apps,contacts).target.equals("chinna"),"English make a call executes directly");
    check(VoiceRouter.finalCommand(List.of("చిన్నాకి ఫోన్ చెయ్"),null,apps,contacts).target.equals("chinna"),"Telugu regional wording calls directly");
    check(VoiceRouter.finalCommand(List.of("चिन्ना को फोन लगाओ"),null,apps,contacts).target.equals("chinna"),"Hindi regional wording calls directly");
    check(VoiceRouter.finalCommand(List.of("I got a call from Chinna"),null,apps,contacts).kind==VoiceRouter.Kind.UNKNOWN,"past call conversation does not dial");
    check(VoiceRouter.finalCommand(List.of("ఇంట్లో వాళ్లకి చెప్పు"),null,apps,contacts).kind==VoiceRouter.Kind.FAMILY_ALERT,"family warning is standalone action");
    check(VoiceRouter.finalCommand(List.of("background sound","no"),null,apps,contacts).kind==VoiceRouter.Kind.UNKNOWN,"alternate stop never replies");
    List<VoiceRouter.Item> custom=List.of(new VoiceRouter.Item("n1","వెంకట్","పెద్దబ్బాయి","venkat","babu"),new VoiceRouter.Item("n2","రవి","రాజు","ravi"));
    check(VoiceRouter.parse("పెద్దబ్బాయికి ఫోన్ చెయ్",apps,custom).target.equals("n1"),"custom Telugu nickname with suffix");
    check(VoiceRouter.parse("call babu",apps,custom).target.equals("n1"),"custom Roman nickname");
    check(VoiceRouter.parse("రావికి కాల్ చెయ్",apps,custom).kind==VoiceRouter.Kind.UNKNOWN,"unmatched nickname never calls");
    check(VoiceRouter.parse("రవి రాజు కాదు పెద్దబ్బాయికి కాల్ చెయ్యి",apps,custom).target.equals("n1"),"custom nickname self-correction");
    List<VoiceRouter.Item> moreApps=List.of(
      new VoiceRouter.Item("com.instagram.android","Instagram",AppAliases.aliases("com.instagram.android","Instagram")),
      new VoiceRouter.Item("com.instagram.lite","Instagram Lite",AppAliases.aliases("com.instagram.lite","Instagram Lite")),
      new VoiceRouter.Item("com.facebook.katana","Facebook",AppAliases.aliases("com.facebook.katana","Facebook")),
      new VoiceRouter.Item("org.telegram.messenger","Telegram",AppAliases.aliases("org.telegram.messenger","Telegram")),
      new VoiceRouter.Item("com.spotify.music","Spotify",AppAliases.aliases("com.spotify.music","Spotify")),
      new VoiceRouter.Item("camera","Camera",AppAliases.aliases("camera","Camera")),
      new VoiceRouter.Item("gallery","Gallery",AppAliases.aliases("gallery","Gallery")),
      new VoiceRouter.Item("com.some.app","My Notes",AppAliases.aliases("com.some.app","My Notes")));
    check(VoiceRouter.finalCommand(List.of("open Instagram"),null,moreApps,contacts).target.equals("com.instagram.android"),"Instagram English");
    check(VoiceRouter.finalCommand(List.of("ఇన్ స్టాగ్రామ్ ఓపెన్ చెయ్"),null,moreApps,contacts).target.equals("com.instagram.android"),"Instagram Telugu");
    check(VoiceRouter.finalCommand(List.of("इंस्टाग्राम खोलो"),null,moreApps,contacts).target.equals("com.instagram.android"),"Instagram Hindi");
    check(VoiceRouter.finalCommand(List.of("insta"),null,moreApps,contacts).target.equals("com.instagram.android"),"Instagram casual nickname");
    check(VoiceRouter.finalCommand(List.of("open Instagram Lite"),null,moreApps,contacts).target.equals("com.instagram.lite"),"specific Lite app");
    check(VoiceRouter.finalCommand(List.of("ఫేస్ బుక్ ఓపెన్ చెయ్"),null,moreApps,contacts).target.equals("com.facebook.katana"),"Facebook Telugu");
    check(VoiceRouter.finalCommand(List.of("टेलीग्राम खोलो"),null,moreApps,contacts).target.equals("org.telegram.messenger"),"Telegram Hindi");
    check(VoiceRouter.finalCommand(List.of("open Spotify"),null,moreApps,contacts).target.equals("com.spotify.music"),"Spotify");
    check(VoiceRouter.finalCommand(List.of("కెమెరా తెరువు"),null,moreApps,contacts).target.equals("camera"),"camera Telugu");
    check(VoiceRouter.finalCommand(List.of("गैलरी खोलो"),null,moreApps,contacts).target.equals("gallery"),"Gallery Hindi");
    check(VoiceRouter.finalCommand(List.of("open My Notes"),null,moreApps,contacts).target.equals("com.some.app"),"other installed label");
    check(VoiceRouter.finalCommand(List.of("open Instagram and Spotify"),null,moreApps,contacts).kind==VoiceRouter.Kind.AMBIGUOUS,"two different apps never guessed");
    check(VoiceRouter.isOpenRequest("open not installed app"),"missing app request detected");
    check(AppAliases.regionalLabel("com.instagram.android","Instagram","te").equals("ఇన్‌స్టాగ్రామ్"),"localized app audio label");
    List<VoiceRouter.Item> gpt=List.of(new VoiceRouter.Item("com.openai.chatgpt","ChatGPT",AppAliases.aliases("com.openai.chatgpt","ChatGPT")));
    check(VoiceRouter.finalCommand(List.of("open chat g p t"),null,gpt,contacts).target.equals("com.openai.chatgpt"),"ChatGPT acronym spacing");
    check(VoiceRouter.finalCommand(List.of("చాట్ జిపిటి ఓపెన్ చెయ్"),null,gpt,contacts).target.equals("com.openai.chatgpt"),"ChatGPT Telugu");
    check(VoiceRouter.finalCommand(List.of("चैट जी पी टी खोलो"),null,gpt,contacts).target.equals("com.openai.chatgpt"),"ChatGPT Hindi");
    check(VoiceRouter.finalCommand(List.of("open ChatGPT"),null,AppAliases.knownItems(),contacts).target.equals("com.openai.chatgpt"),"known app fallback target");
    List<VoiceRouter.Item> phone=List.of(
      new VoiceRouter.Item("d1","Ravi Kumar","Ravi","రవి కుమార్","రవి"),
      new VoiceRouter.Item("d2","Ravi Reddy","Ravi","రవి రెడ్డి","రవి"),
      new VoiceRouter.Item("d3","Chyna","చిన్నా","चिन्ना"),
      new VoiceRouter.Item("d4","Anita mobile","Anita"),
      new VoiceRouter.Item("d5","Anita work","Anita"));
    check(VoiceRouter.finalCommand(List.of("call Ravi Kumar"),null,apps,phone).target.equals("d1"),"full real contact name");
    check(VoiceRouter.finalCommand(List.of("call Ravi"),null,apps,phone).kind==VoiceRouter.Kind.AMBIGUOUS,"multiple same first names");
    check(VoiceRouter.finalCommand(List.of("రవి రెడ్డికి కాల్ చెయ్"),null,apps,phone).target.equals("d2"),"Telugu full contact name");
    check(VoiceRouter.finalCommand(List.of("make a call to Chyna"),null,apps,phone).target.equals("d3"),"direct Chyna call");
    check(VoiceRouter.contactByName(List.of("Ravi Kumar"),null,phone).target.equals("d1"),"clarification only name");
    check(VoiceRouter.contactByName(List.of("Ravi"),null,phone).kind==VoiceRouter.Kind.AMBIGUOUS,"ambiguous clarification still safe");
    check(VoiceRouter.contactByName(List.of("no"),null,phone).kind==VoiceRouter.Kind.STOP,"explicit cancellation");
    check(VoiceRouter.contactByName(List.of("Anita work"),null,phone).target.equals("d5"),"qualified work contact");
    check(VoiceRouter.contactByName(List.of("yes"),null,phone).kind==VoiceRouter.Kind.UNKNOWN,"yes never calls");
    List<VoiceRouter.Item> github=List.of(new VoiceRouter.Item("com.github.android","GitHub",AppAliases.aliases("com.github.android","GitHub")),new VoiceRouter.Item("other","GitLab","git lab"));
    check(VoiceRouter.finalCommand(List.of("to open GitHub"),null,github,contacts).target.equals("com.github.android"),"requested GitHub phrase");
    check(VoiceRouter.finalCommand(List.of("open git hub"),null,github,contacts).target.equals("com.github.android"),"GitHub spaced spelling");
    check(VoiceRouter.finalCommand(List.of("open get hub"),null,github,contacts).target.equals("com.github.android"),"GitHub common transcription");
    check(VoiceRouter.finalCommand(List.of("గిట్ హబ్ ఓపెన్ చెయ్"),null,github,contacts).target.equals("com.github.android"),"GitHub Telugu");
    check(VoiceRouter.finalCommand(List.of("गिट हब खोलो"),null,github,contacts).target.equals("com.github.android"),"GitHub Hindi");
    check(VoiceRouter.finalCommand(List.of("open GitHub"),null,AppAliases.knownItems(),contacts).target.equals("com.github.android"),"GitHub hidden app fallback");
    check(VoiceRouter.fuzzyInstalledApp("open githb",github).target.equals("com.github.android"),"unique spelling mistake");
    check(VoiceRouter.fuzzyInstalledApp("don't open githb",github).kind==VoiceRouter.Kind.UNKNOWN,"fuzzy negative command blocked");
    check(VoiceRouter.fuzzyInstalledApp("call githb",github).kind==VoiceRouter.Kind.UNKNOWN,"fuzzy never calls");
    check(VoiceRouter.fuzzyInstalledApp("open something else",github).kind==VoiceRouter.Kind.UNKNOWN,"unrelated app not guessed");
    check(VoiceRouter.finalCommand(List.of("Open GitHub."),null,github,contacts).target.equals("com.github.android"),"completed voice input triggers app");
    check(VoiceRouter.finalCommand(List.of("Call Chinna."),null,github,contacts).target.equals("chinna"),"completed voice input triggers call");
    check(VoiceRouter.finalCommand(Collections.emptyList(),null,github,contacts).kind==VoiceRouter.Kind.UNKNOWN,"empty listening session performs nothing");
    check(VoiceRouter.finalCommand(List.of("stop"),null,github,contacts).kind==VoiceRouter.Kind.STOP,"voice cancellation");
    check(VoiceRouter.parse("set an alarm at 12:00",apps,contacts).target.equals("12:00"),"user alarm phrase");
    check(VoiceRouter.parse("Set an alarm at twelve o'clock",apps,contacts).target.equals("12:00"),"English spoken hour");
    check(VoiceRouter.parse("set alarm at 6 30 pm",apps,contacts).target.equals("18:30"),"PM alarm");
    check(VoiceRouter.parse("set alarm at 12 am",apps,contacts).target.equals("00:00"),"midnight alarm");
    check(VoiceRouter.parse("ఉదయం ఆరు గంటలకు అలారం పెట్టు",apps,contacts).target.equals("06:00"),"Telugu morning alarm");
    check(VoiceRouter.parse("रात नौ बजे अलार्म लगाओ",apps,contacts).target.equals("21:00"),"Hindi night alarm");
    check(VoiceRouter.parse("set alarm at 12:99",apps,contacts).kind==VoiceRouter.Kind.ALARM_TIME_NEEDED,"invalid time never guessed");
    check(VoiceRouter.parse("set an alarm",apps,contacts).kind==VoiceRouter.Kind.ALARM_TIME_NEEDED,"missing time asks once");
    check(VoiceRouter.finalCommand(List.of("set alarm at 12:00","set alarm"),null,apps,contacts).target.equals("12:00"),"clear alarm not blocked by incomplete alternate");
    check(VoiceRouter.finalCommand(List.of("set alarm at 12:00","set alarm at 2:00"),null,apps,contacts).kind==VoiceRouter.Kind.AMBIGUOUS,"different alarm times blocked");
    check(VoiceRouter.parse("check whether any fake messages are there or not",apps,contacts).kind==VoiceRouter.Kind.SCAN_MESSAGES,"user fake message phrase");
    check(VoiceRouter.parse("ఫేక్ మెసేజెస్ ఉన్నాయా చూడు",apps,contacts).kind==VoiceRouter.Kind.SCAN_MESSAGES,"Telugu scam check");
    check(VoiceRouter.parse("फर्जी मैसेज हैं क्या चेक करो",apps,contacts).kind==VoiceRouter.Kind.SCAN_MESSAGES,"Hindi scam check");
    check(VoiceRouter.parse("do not check fake messages",apps,contacts).kind==VoiceRouter.Kind.STOP,"negated scam check");
    check(VoiceRouter.parse("set timer for five minutes",apps,contacts).target.equals("300"),"spoken duration");
    check(VoiceRouter.parse("set timer for 1 hour 5 minutes",apps,contacts).target.equals("3900"),"compound duration");
    check(VoiceRouter.parse("ఐదు నిమిషాల టైమర్ పెట్టు",apps,contacts).target.equals("300"),"Telugu timer");
    check(VoiceRouter.parse("पाँच मिनट का टाइमर लगाओ",apps,contacts).target.equals("300"),"Hindi timer");
    check(VoiceRouter.parse("what time is it",apps,contacts).kind==VoiceRouter.Kind.TELL_TIME,"time");
    check(VoiceRouter.parse("what is the battery percentage",apps,contacts).kind==VoiceRouter.Kind.BATTERY,"battery");
    check(VoiceRouter.parse("turn on flashlight",apps,contacts).target.equals("on"),"torch on");
    check(VoiceRouter.parse("turn off flashlight",apps,contacts).target.equals("off"),"torch off");
    check(VoiceRouter.parse("increase volume",apps,contacts).target.equals("up"),"volume");
    check(VoiceRouter.parse("open wifi settings",apps,contacts).kind==VoiceRouter.Kind.WIFI_SETTINGS,"Wi-Fi settings");
    check(VoiceRouter.parse("show alarm",apps,contacts).kind==VoiceRouter.Kind.SHOW_ALARMS,"show alarm");
    check(VoiceRouter.parse("show messages",apps,contacts).kind==VoiceRouter.Kind.SHOW_MESSAGES,"messages");
    check(VoiceRouter.parse("show missed calls",apps,contacts).kind==VoiceRouter.Kind.SHOW_CALLS,"call history");
    VoiceRouter.Command sms=VoiceRouter.parse("Send a message to Chinna saying I am home",apps,contacts);
    check(sms.kind==VoiceRouter.Kind.SMS_DRAFT&&sms.target.equals("chinna")&&sms.message.equals("I am home"),"SMS draft spoken body");
    VoiceRouter.Command wa=VoiceRouter.parse("Send a WhatsApp message to Chinna saying Please call me",apps,contacts);
    check(wa.kind==VoiceRouter.Kind.WHATSAPP_DRAFT&&wa.message.equals("Please call me"),"WhatsApp draft body not call action");
    check(VoiceRouter.parse("Do not send a message to Chinna saying I am home",apps,contacts).kind==VoiceRouter.Kind.STOP,"negated message does not draft");
    VoiceRouter.Command video=VoiceRouter.parse("Play Super Batam from YouTube",apps,contacts);
    check(video.kind==VoiceRouter.Kind.MEDIA_VIDEO&&video.message.equals("super batam"),"user YouTube title request");
    VoiceRouter.Command music=VoiceRouter.parse("Play music",apps,contacts);
    check(music.kind==VoiceRouter.Kind.MEDIA_MUSIC&&music.target.isEmpty(),"generic music uses preference");
    VoiceRouter.Command ytMusic=VoiceRouter.parse("Play devotional songs on YouTube Music",apps,contacts);
    check(ytMusic.kind==VoiceRouter.Kind.MEDIA_MUSIC&&ytMusic.target.equals(MediaCommands.YOUTUBE_MUSIC)&&ytMusic.message.equals("devotional songs"),"YouTube Music distinct provider");
    VoiceRouter.Command spotify=VoiceRouter.parse("Play old Telugu songs on Spotify",apps,contacts);
    check(spotify.kind==VoiceRouter.Kind.MEDIA_MUSIC&&spotify.target.equals("com.spotify.music")&&spotify.message.equals("old telugu songs"),"Spotify song search");
    check(VoiceRouter.parse("యూట్యూబ్ లో సూపర్ బాటమ్ ప్లే చెయ్",apps,contacts).kind==VoiceRouter.Kind.MEDIA_VIDEO,"Telugu video");
    check(VoiceRouter.parse("यूट्यूब म्यूजिक पर भजन बजाओ",apps,contacts).kind==VoiceRouter.Kind.MEDIA_MUSIC,"Hindi devotional music");
    check(VoiceRouter.parse("pause music",apps,contacts).target.equals("pause"),"pause music");
    check(VoiceRouter.parse("next song",apps,contacts).target.equals("next"),"next track");
    check(VoiceRouter.parse("resume music",apps,contacts).target.equals("play"),"resume music");
    check(VoiceRouter.parse("play music from JioSaavn",apps,contacts).target.equals("com.jio.media.jiobeats"),"alternate music provider");
    check(VoiceRouter.parse("don't play music",apps,contacts).kind==VoiceRouter.Kind.STOP,"negated music");
    check(VoiceRouter.parse("click a photo from my camera",apps,contacts).kind==VoiceRouter.Kind.PHOTO_CAPTURE,"user photo capture phrase");
    check(VoiceRouter.parse("take a selfie",apps,contacts).target.equals("front"),"front camera selfie");
    check(VoiceRouter.parse("ఫోటో తీయి",apps,contacts).kind==VoiceRouter.Kind.PHOTO_CAPTURE,"Telugu automatic photo");
    check(VoiceRouter.parse("फोटो खींचो",apps,contacts).kind==VoiceRouter.Kind.PHOTO_CAPTURE,"Hindi automatic photo");
    check(VoiceRouter.parse("show my photos",apps,contacts).kind==VoiceRouter.Kind.SHOW_PHOTOS,"show gallery");
    check(VoiceRouter.finalCommand(List.of("hello","take a photo"),null,apps,contacts).kind==VoiceRouter.Kind.AMBIGUOUS,"alternate alone cannot capture photo");
    check(VoiceRouter.parse("do not take a photo",apps,contacts).kind==VoiceRouter.Kind.STOP,"negated photo");
    check(VoiceRouter.parse("play recordings",apps,contacts).kind==VoiceRouter.Kind.PLAY_RECORDINGS,"recordings preserved");
    System.out.println(count+" checks passed");
  }
}
