package org.sannidhi.nativeapp;

import android.content.Context;
import org.json.*;
import java.util.*;

/** App-owned HTTPS relay. Only public search text and eligible questions are sent. */
final class NativeServices {
    static boolean configured(Context context){
        return !context.getString(R.string.native_service_origin).isEmpty();
    }
    private static JSONObject request(Context context,String route,String text,String language)throws Exception{
        String origin=context.getString(R.string.native_service_origin);
        JSONObject body=new JSONObject().put("text",text).put("language",language);
        return NetworkJson.request(origin+"/api/native/"+route,body.toString(),Collections.emptyMap());
    }
    static String answer(Context context,String question,String language){
        if(!ConversationRules.cloudQuestion(question))return "";
        try{return ConversationRules.clean(request(context,"answer",question,language).optString("answer"));}
        catch(Exception e){return "";}
    }
    static VideoRanking.Candidate video(Context context,String query,String language,String previous,boolean fresh){
        if(query.isEmpty()||query.length()>180)return null;
        try{
            JSONArray items=request(context,"videos",query,language).optJSONArray("candidates");
            if(items==null)return null;
            List<VideoRanking.Candidate> candidates=new ArrayList<>();
            for(int i=0;i<Math.min(items.length(),12);i++){
                JSONObject item=items.optJSONObject(i);
                if(item==null)continue;
                candidates.add(new VideoRanking.Candidate(item.optString("id"),item.optString("title"),item.optString("channel"),
                    item.optLong("likes",-1),item.optLong("views",0),item.optInt("rank",i)));
            }
            return VideoRanking.choose(query,candidates,previous,fresh);
        }catch(Exception e){return null;}
    }
}
