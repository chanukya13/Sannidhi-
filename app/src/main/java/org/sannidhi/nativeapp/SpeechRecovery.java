package org.sannidhi.nativeapp;

import java.util.*;

/** An ended, repeated partial may open only a low-risk video search after
 * an engine error. Never make calls, capture audio/photos, send messages,
 * alter settings, schedule reminders, or start playback from partial data. */
final class SpeechRecovery {
    static String firstTranscript(List<String> values){
        if(values!=null)for(String value:values)if(value!=null&&!value.trim().isEmpty())return value.trim();
        return "";
    }
    static boolean hasTranscript(List<String> values){return !firstTranscript(values).isEmpty();}
    static VoiceRouter.Command videoSearch(String transcript,int repetitions,boolean ended,List<VoiceRouter.Item> apps){
        if(!ended||repetitions<2||transcript==null)return null;
        VoiceRouter.Command c=VoiceRouter.parse(transcript,apps,Collections.emptyList());
        if(c.kind!=VoiceRouter.Kind.MEDIA_VIDEO||!MediaCommands.YOUTUBE.equals(c.target)||c.message.length()<4)return null;
        if(VoiceRouter.has(VoiceRouter.norm(transcript),"cancel","stop","no","not","don't","do not","never","వద్దు","ఆపు","मत","नहीं","रुको"))return null;
        return c;
    }
    static String alternateLocale(String selected,String regional,int attempts,boolean bilingual,String lastSuccessful){
        if(Arrays.asList("en-IN","te-IN","hi-IN").contains(selected))return selected;
        if(selected.equals("regional"))return regional;
        if(regional.equals("en-IN"))return "en-IN";
        if(bilingual)return regional;
        String preferred=(lastSuccessful.equals("en-IN")||lastSuccessful.equals(regional))?lastSuccessful:regional;
        if(attempts<=1)return preferred;
        return preferred.equals(regional)?"en-IN":regional;
    }
    /** Auto prefers mixed Indian English on a fresh session if separate
     * regional models cannot switch together; a successful recent locale is
     * remembered, and a detected language can guide the single retry. */
    static String commandLocale(String selected,String regional,int attempts,boolean bilingual,String lastSuccessful,String detected){
        if(!selected.equals("auto")||regional.equals("en-IN"))
            return alternateLocale(selected,regional,attempts,bilingual,lastSuccessful);
        String preferred=(lastSuccessful.equals("en-IN")||lastSuccessful.equals(regional))?lastSuccessful:bilingual?regional:"en-IN";
        if(attempts<=1)return preferred;
        String code=Locale.forLanguageTag(detected).getLanguage();
        String hint=code.isEmpty()?"":code+"-IN";
        if((hint.equals(regional)||hint.equals("en-IN"))&&!hint.equals(preferred))return hint;
        return preferred.equals(regional)?"en-IN":regional;
    }
}
