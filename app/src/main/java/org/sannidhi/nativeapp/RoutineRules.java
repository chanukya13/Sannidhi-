package org.sannidhi.nativeapp;
import java.util.*;
import java.net.URI;

/** JVM-testable rules: matching is deliberately conservative, and links
 * must be user-supplied HTTPS destinations (never invented video IDs). */
final class RoutineRules {
    static long next(long now,int hour,int minute,TimeZone zone){
        Calendar c=Calendar.getInstance(zone);c.setTimeInMillis(now);
        c.set(Calendar.HOUR_OF_DAY,hour);c.set(Calendar.MINUTE,minute);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);
        if(c.getTimeInMillis()<=now)c.add(Calendar.DAY_OF_MONTH,1);
        return c.getTimeInMillis();
    }
    static boolean today(long now,long seen,TimeZone zone){
        if(seen<=0||seen>now)return false;
        Calendar a=Calendar.getInstance(zone),b=Calendar.getInstance(zone);a.setTimeInMillis(now);b.setTimeInMillis(seen);
        return a.get(Calendar.YEAR)==b.get(Calendar.YEAR)&&a.get(Calendar.DAY_OF_YEAR)==b.get(Calendar.DAY_OF_YEAR);
    }
    static boolean matches(String keyword,List<String> lines){
        if(keyword==null||keyword.trim().isEmpty())return true;
        String expected=VoiceRouter.norm(keyword);
        return !expected.isEmpty()&&lines.stream().filter(Objects::nonNull).anyMatch(s->VoiceRouter.has(VoiceRouter.norm(s),expected));
    }
    static boolean validLink(String link){
        if(link==null||link.trim().isEmpty())return true;
        try{URI u=new URI(link.trim());return "https".equalsIgnoreCase(u.getScheme())&&u.getHost()!=null&&u.getUserInfo()==null&&u.getPort()==-1&&link.length()<=2000;}catch(Exception e){return false;}
    }
    static String videoId(String link){
        if(!validLink(link)||link==null||link.isEmpty())return "";
        try{
            URI uri=new URI(link.trim());String host=uri.getHost().toLowerCase(Locale.ROOT),path=uri.getPath(),id="";
            if(host.equals("youtu.be"))id=path.substring(1);
            else if(Arrays.asList("youtube.com","www.youtube.com","m.youtube.com","music.youtube.com").contains(host)){
                if(path.startsWith("/shorts/")||path.startsWith("/live/")||path.startsWith("/embed/"))id=path.substring(path.lastIndexOf('/')+1);
                else if(path.equals("/watch")&&uri.getRawQuery()!=null)for(String p:uri.getRawQuery().split("&"))if(p.startsWith("v="))id=p.substring(2);
            }
            return id.matches("[A-Za-z0-9_-]{11}")?id:"";
        }catch(Exception e){return "";}
    }
}
