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
    check(VoiceRouter.parse("వాట్సాప్",apps,contacts).target.equals("com.whatsapp"),"bare app name only proposes open");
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
    check(VoiceRouter.confirmAlternatives(List.of("yes"),VoiceRouter.Kind.OPEN)==VoiceRouter.Kind.UNKNOWN,"generic yes insufficient");
    check(VoiceRouter.confirmAlternatives(List.of("ఓపెన్ చెయ్"),VoiceRouter.Kind.OPEN)==VoiceRouter.Kind.CONFIRM,"explicit open");
    check(VoiceRouter.confirmAlternatives(List.of("కాల్ చెయ్","వద్దు"),VoiceRouter.Kind.CALL)==VoiceRouter.Kind.REJECT,"negative alternative cancels");
    check(VoiceRouter.parse("Morning BP tablet vesukunna Ramesh ki cheppu night malli gurthu chey",apps,contacts).kind==VoiceRouter.Kind.MEDICINE,"multi-intent medicine");
    System.out.println(count+" checks passed");
  }
}
