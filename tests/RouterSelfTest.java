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
    FlowCommandSession flow=new FlowCommandSession();
    flow.arm(100);check(flow.active()&&!flow.ready(5000,false),"Flow empty session does nothing");
    flow.update("Open GitHub",11,200);
    check(!flow.ready(1000,false),"Flow commit waits for stable text");
    check(!flow.ready(2000,true),"Flow composing text is never dispatched");
    check(flow.consume(2000,false).equals("Open GitHub"),"Flow completed transcript auto submits");
    check(flow.consume(4000,false).isEmpty()&&!flow.active(),"Flow transcript consumed exactly once");
    flow.arm(5000);flow.update("O",1,5100);flow.update("Op",1,5200);flow.update("Open",2,5300);flow.update("Open ",1,5400);flow.update("Open G",1,5500);flow.update("Open Gi",1,5600);
    check(!flow.ready(9000,false),"Flow manual incremental typing does not auto submit");
    check(flow.consumeExplicit("Open GitHub",9000).equals("Open GitHub"),"Flow keyboard Go is explicit");
    flow.arm(10000);flow.update("Call Chinna",11,11000);flow.update("Call Chinna.",1,11100);
    check(flow.consume(13000,false).equals("Call Chinna."),"Flow final punctuation preserves bulk insertion");
    flow.arm(14000);flow.update("Open GitHub",11,14100);flow.cancel();
    check(flow.consume(16000,false).isEmpty(),"Flow cancellation prevents stale action");
    flow.arm(17000);flow.update("Call Chinna",11,18000);
    check(flow.expired(17000+FlowCommandSession.MAX_MS)&&flow.consume(17000+FlowCommandSession.MAX_MS,false).isEmpty(),"Flow expired session cannot act");
    flow.arm(140000);flow.update("Open GitHub",11,140100);flow.update("",0,140200);
    check(!flow.ready(145000,false),"Flow cleared transcript does nothing");
    System.out.println(count+" checks passed");
  }
}
