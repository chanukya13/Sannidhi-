package org.sannidhi.nativeapp;
import android.net.Uri;
import org.json.*;
import java.util.*;

/** Official Data API (optional free-quota key): search relevance then video
 * statistics. Results only become validated watch IDs, never scraped HTML. */
final class YouTubeService {
    static VideoRanking.Candidate find(String key,String query,String language,String previous,boolean fresh)throws Exception{
        if(key.isEmpty()||query.isEmpty())return null;
        String search="https://www.googleapis.com/youtube/v3/search?part=snippet&type=video&maxResults=12&order=relevance&safeSearch=strict&regionCode=IN&relevanceLanguage="+("te".equals(language)?"te":"hi".equals(language)?"hi":"en")+"&q="+Uri.encode(query)+"&key="+Uri.encode(key);
        JSONObject first=NetworkJson.request(search,null,Collections.emptyMap());
        JSONArray items=first.optJSONArray("items");if(items==null)return null;
        Map<String,Integer> ranks=new LinkedHashMap<>();
        for(int i=0;i<items.length();i++){
            JSONObject item=items.optJSONObject(i),id=item==null?null:item.optJSONObject("id");
            String candidate=id==null?"":id.optString("videoId");
            if(VideoCatalog.validId(candidate))ranks.putIfAbsent(candidate,i);
        }
        if(ranks.isEmpty())return null;
        String videos="https://www.googleapis.com/youtube/v3/videos?part=snippet,statistics,status,contentDetails&id="+Uri.encode(String.join(",",ranks.keySet()))+"&key="+Uri.encode(key);
        JSONArray details=NetworkJson.request(videos,null,Collections.emptyMap()).optJSONArray("items");if(details==null)return null;
        List<VideoRanking.Candidate> result=new ArrayList<>();
        for(int i=0;i<details.length();i++){
            JSONObject item=details.optJSONObject(i);if(item==null)continue;
            String id=item.optString("id");JSONObject snippet=item.optJSONObject("snippet"),stats=item.optJSONObject("statistics"),status=item.optJSONObject("status"),content=item.optJSONObject("contentDetails");
            if(!ranks.containsKey(id)||snippet==null||status==null||!"public".equals(status.optString("privacyStatus")))continue;
            if(!status.optString("uploadStatus","processed").equals("processed"))continue;
            if(content!=null&&content.optJSONObject("regionRestriction")!=null){
                JSONObject restrictions=content.optJSONObject("regionRestriction");JSONArray blocked=restrictions.optJSONArray("blocked"),allowed=restrictions.optJSONArray("allowed");
                if((blocked!=null&&blocked.toString().contains("\"IN\""))||(allowed!=null&&!allowed.toString().contains("\"IN\"")))continue;
            }
            result.add(new VideoRanking.Candidate(id,snippet.optString("title"),snippet.optString("channelTitle"),stats==null?-1:stats.optLong("likeCount",-1),stats==null?0:stats.optLong("viewCount",0),ranks.get(id)));
        }
        return VideoRanking.choose(query,result,previous,fresh);
    }
}
