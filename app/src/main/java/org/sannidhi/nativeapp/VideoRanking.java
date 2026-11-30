package org.sannidhi.nativeapp;
import java.util.*;
/** Rank official YouTube search candidates by relevance first and publicly
 * provided likes; view counts break ties or substitute unavailable likes. */
final class VideoRanking {
    static final class Candidate {
        final String id,title,channel;final long likes,views;final int rank;
        Candidate(String id,String title,String channel,long likes,long views,int rank){this.id=id;this.title=title;this.channel=channel;this.likes=likes;this.views=views;this.rank=rank;}
    }
    private static Set<String> tokens(String s){
        Set<String> t=new LinkedHashSet<>(Arrays.asList(VideoCatalog.normalizeTopic(s).split(" ")));
        t.removeAll(Arrays.asList("","a","the","in","of","and","by","full","song","songs","video","music","popular","evergreen","original","official","lyrics","lyrical","on","from","some","any"));
        return t;
    }
    static Candidate choose(String query,List<Candidate> input,String previous,boolean avoidPrevious){
        List<Candidate> valid=new ArrayList<>();
        for(Candidate c:input)if(VideoCatalog.validId(c.id)&&!c.title.isEmpty())valid.add(c);
        if(valid.isEmpty())return null;
        Set<String> wanted=tokens(query);
        String normalized=VideoCatalog.normalizeTopic(query);int by=normalized.indexOf(" by ");
        Set<String> artist=by<0?Collections.emptySet():tokens(normalized.substring(by+4));
        List<Candidate> relevant=new ArrayList<>();
        for(Candidate c:valid){
            Set<String> has=tokens(c.title+" "+c.channel);int count=0;
            for(String x:wanted)if(has.contains(x))count++;
            if(has.containsAll(artist)&&(wanted.isEmpty()||count>=Math.max(1,(int)Math.ceil(wanted.size()*.55))))relevant.add(c);
        }
        // Don't use likes on unrelated results if title text doesn't even
        // approximately match. Official search ranking is the only fallback
        // for transliterations across scripts; don't randomly play another hit.
        if(relevant.isEmpty())return null;
        if(avoidPrevious&&relevant.size()>1)relevant.removeIf(c->c.id.equals(previous));
        if(relevant.isEmpty())return null;
        relevant.sort(Comparator.comparingLong((Candidate c)->Math.max(0,c.likes)).reversed()
            .thenComparing(Comparator.comparingLong((Candidate c)->c.views).reversed()).thenComparingInt(c->c.rank));
        return relevant.get(0);
    }
}
