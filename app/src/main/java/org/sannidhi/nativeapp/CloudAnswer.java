package org.sannidhi.nativeapp;
import org.json.*;
import java.util.*;

/** Official Gemini Developer API. The caregiver supplies a free-tier key
 * and opts in; there is no paid default or secret distributed with the app. */
final class CloudAnswer {
    static final String[] MODELS={"gemini-2.5-flash-lite","gemini-3.1-flash-lite"};
    static String ask(String key,String model,String prompt)throws Exception{
        if(key.isEmpty())return "";
        if(!Arrays.asList(MODELS).contains(model))model=MODELS[0];
        JSONObject config=new JSONObject().put("temperature",.25).put("maxOutputTokens",400);
        if(model.equals(MODELS[0]))config.put("thinkingConfig",new JSONObject().put("thinkingBudget",0));
        JSONObject body=new JSONObject().put("contents",new JSONArray().put(new JSONObject().put("role","user").put("parts",new JSONArray().put(new JSONObject().put("text",prompt))))).put("generationConfig",config);
        JSONObject response=NetworkJson.request("https://generativelanguage.googleapis.com/v1beta/models/"+model+":generateContent",body.toString(),Collections.singletonMap("x-goog-api-key",key));
        JSONArray cand=response.optJSONArray("candidates");if(cand==null||cand.length()==0)return "";
        JSONObject content=cand.getJSONObject(0).optJSONObject("content");if(content==null)return "";
        JSONArray parts=content.optJSONArray("parts");if(parts==null)return "";
        StringBuilder answer=new StringBuilder();
        for(int i=0;i<parts.length();i++){JSONObject part=parts.optJSONObject(i);if(part!=null&&!part.optBoolean("thought",false))answer.append(part.optString("text")).append(' ');}
        return ConversationRules.clean(answer.toString());
    }
}
