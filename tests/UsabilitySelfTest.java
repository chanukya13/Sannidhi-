package org.sannidhi.nativeapp;
import java.util.*;

public final class UsabilitySelfTest {
    static int count;
    static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);count++;System.out.println("PASS "+label);}
    static VoiceRouter.Command parse(String s){return VoiceRouter.parse(s,AppAliases.knownItems(),Collections.emptyList());}
    private static void video(String input,String query){
        VoiceRouter.Command c=parse(input);
        check(c.kind==VoiceRouter.Kind.MEDIA_VIDEO&&c.target.equals(MediaCommands.YOUTUBE)&&c.message.equals(query),input+" -> YouTube query '"+query+"'");
    }
    public static void main(String[] args){
        video("play paneer recipe","paneer recipe");
        video("to play paneer recipe","paneer recipe");
        video("show me paneer recipe","paneer recipe");
        video("search for paneer recipe on YouTube","paneer recipe");
        video("play paneer recipe on youtube","paneer recipe");
        video("play paneer recipe video","paneer recipe video");
        video("how to make paneer","how to make paneer");
        video("play gardening tutorial","gardening tutorial");
        video("play news on YouTube","news");
        video("play Super Bottom from YouTube","super bottom");
        video("పనీర్ రెసిపీ చూపించు","పనీర్ రెసిపీ");
        video("పనీర్ రెసిపీ ప్లే చెయ్","పనీర్ రెసిపీ");
        video("पनीर रेसिपी दिखाओ","पनीर रेसिपी");
        video("पनीर कैसे बनाएं","पनीर कैसे बनाएं");
        check(parse("play music").kind==VoiceRouter.Kind.MEDIA_MUSIC&&parse("play music").message.isEmpty(),"generic music resumes");
        check(parse("play Telugu songs on Spotify").target.equals("com.spotify.music"),"music provider stays unchanged");
        check(parse("play songs on YouTube Music").target.equals(MediaCommands.YOUTUBE_MUSIC),"music separate from YouTube video");
        check(parse("show photos").kind==VoiceRouter.Kind.SHOW_PHOTOS,"gallery not mistaken for a video");
        check(parse("show call history").kind==VoiceRouter.Kind.SHOW_CALLS,"call history remains");
        check(parse("open WhatsApp").kind==VoiceRouter.Kind.OPEN,"opening app remains");
        check(parse("do not play paneer recipe").kind==VoiceRouter.Kind.STOP,"negated recipe does not launch");
        check(VoiceRouter.finalCommand(List.of("play paneer recipe","play paneer"),null,AppAliases.knownItems(),List.of()).kind==VoiceRouter.Kind.MEDIA_VIDEO,"explicit recipe cue wins incomplete alternate");
        check(VoiceRouter.finalCommand(List.of("play paneer recipe","play devotional songs on Spotify"),null,AppAliases.knownItems(),List.of()).kind==VoiceRouter.Kind.AMBIGUOUS,"explicit provider conflict not guessed");
        check(VoiceRouter.finalCommand(List.of("play paneer recipe","call Chinna"),null,AppAliases.knownItems(),List.of(new VoiceRouter.Item("c","Chinna"))).kind==VoiceRouter.Kind.AMBIGUOUS,"alternate call blocked");
        check(SpeechRecovery.videoSearch("play paneer recipe",2,true,AppAliases.knownItems())!=null,"stable ended video recovery");
        check(SpeechRecovery.videoSearch("play paneer recipe",2,false,AppAliases.knownItems())==null,"never act while person is speaking");
        check(SpeechRecovery.videoSearch("play paneer recipe",1,true,AppAliases.knownItems())==null,"single partial not actionable");
        check(SpeechRecovery.videoSearch("don't play paneer recipe",3,true,AppAliases.knownItems())==null,"cancelled partial blocked");
        check(SpeechRecovery.videoSearch("take a photo",3,true,AppAliases.knownItems())==null,"partial cannot capture photo");
        check(SpeechRecovery.videoSearch("play music",3,true,AppAliases.knownItems())==null,"partial cannot start music");
        check(SpeechRecovery.videoSearch("remind me daily at 7 PM for Zoom class",3,true,AppAliases.knownItems())==null,"partial cannot schedule");
        check(SpeechRecovery.alternateLocale("auto","te-IN",1,false,"").equals("te-IN"),"first Telugu model");
        check(SpeechRecovery.alternateLocale("auto","te-IN",2,false,"").equals("en-IN"),"fallback to Indian English");
        check(SpeechRecovery.alternateLocale("auto","hi-IN",1,false,"en-IN").equals("en-IN"),"reuse recently successful model");
        check(SpeechRecovery.alternateLocale("auto","hi-IN",2,false,"en-IN").equals("hi-IN"),"regional fallback after English");
        check(SpeechRecovery.alternateLocale("auto","te-IN",1,true,"en-IN").equals("te-IN"),"bilingual language detection");
        check(SpeechRecovery.alternateLocale("en-IN","te-IN",2,false,"").equals("en-IN"),"explicit setting respected");
        for(String id:ThemePalette.OPTIONS){
            ThemePalette t=ThemePalette.of(id);
            check(t.id.equals(id),id+" palette");
            check(ThemePalette.contrast(t.home,t.homeInk)>=4.5,id+" home text contrast");
            check(ThemePalette.contrast(t.home,t.homeAccent)>=4.5,id+" home cue contrast");
            check(ThemePalette.contrast(t.home,t.homeMuted)>=4.5,id+" secondary text contrast");
            check(ThemePalette.contrast(t.settings,t.ink)>=4.5,id+" settings text contrast");
            check(ThemePalette.contrast(t.card,t.ink)>=4.5,id+" menu card contrast");
            check(ThemePalette.contrast(t.field,t.ink)>=4.5,id+" input contrast");
            check(ThemePalette.contrast(t.primary,t.primaryInk)>=4.5,id+" primary button contrast");
            check(ThemePalette.contrast(t.accent,t.accentInk)>=4.5,id+" accent button contrast");
        }
        check(ThemePalette.of("bogus").id.equals("default"),"unknown theme defaults safely");
        System.out.println(count+" usability checks passed");
    }
}
