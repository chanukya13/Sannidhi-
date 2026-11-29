package org.sannidhi.nativeapp;
import android.content.Context;
import android.content.SharedPreferences;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.*;

final class LocalData {
    static final String PREFS="sannidhi_native";
    private static final String[] DEFAULT_IDS={"chinna","ramesh","anjali"};
    final SharedPreferences p;
    LocalData(Context context){p=context.getSharedPreferences(PREFS,Context.MODE_PRIVATE);}
    String get(String key,String fallback){return p.getString(key,fallback);}
    void set(String key,String value){p.edit().putString(key,value).apply();}
    boolean flag(String key,boolean fallback){return p.getBoolean(key,fallback);}
    void setFlag(String key,boolean value){p.edit().putBoolean(key,value).apply();}
    boolean saveSettings(Map<String,String> values,Map<String,Boolean> flags,List<String> ids){
        SharedPreferences.Editor edit=p.edit();
        for(Map.Entry<String,String> e:values.entrySet())edit.putString(e.getKey(),e.getValue());
        for(Map.Entry<String,Boolean> e:flags.entrySet())edit.putBoolean(e.getKey(),e.getValue());
        edit.putString("family_ids",String.join(",",ids));
        return edit.commit();
    }
    String theme(){return ThemePalette.of(get("theme","default")).id;}
    String listeningLanguage(){return get("listen_language","auto");}
    String language(){return get("language","te");}
    String locale(){return language().equals("hi")?"hi-IN":language().equals("en")?"en-IN":"te-IN";}
    String elder(){return get("elder","Lakshmi");}
    List<String> contactIds(){
        String stored=get("family_ids","");
        List<String> ids=!p.contains("family_ids")?new ArrayList<>(Arrays.asList(DEFAULT_IDS)):stored.isEmpty()?new ArrayList<>():new ArrayList<>(Arrays.asList(stored.split(",")));
        ids.removeIf(id->Arrays.asList(DEFAULT_IDS).contains(id)&&!p.contains("phone_"+id)&&!p.contains("alias_"+id)&&!p.contains("name_"+id));
        // Older versions saved demonstration names with empty numbers. Hide
        // those placeholders only; preserve any real nickname or phone.
        ids.removeIf(id->Arrays.asList(DEFAULT_IDS).contains(id)&&name(id).equals(defaultName(id))&&phone(id).isEmpty()&&get("alias_"+id,"").trim().isEmpty());
        return ids;
    }
    void saveContacts(List<String> ids){set("family_ids",String.join(",",ids));}
    String defaultName(String id){return id.equals("chinna")?"Chinna":id.equals("ramesh")?"Ramesh":id.equals("anjali")?"Anjali":"";}
    String name(String id){return get("name_"+id,defaultName(id));}
    List<VoiceRouter.Item> contacts(){
        List<VoiceRouter.Item> out=new ArrayList<>();
        for(String id:contactIds()){
            String name=name(id);if(name.trim().isEmpty())continue;
            List<String> names=new ArrayList<>(Arrays.asList(get("alias_"+id,"").split("[,;\\n]")));
            if(id.equals("chinna")&&name.equals("Chinna"))names.addAll(Arrays.asList("చిన్నా","చిన్న","చిన్నకి","చిన్నాకి","చిన్నకు","चिन्ना","chinna","chyna","china","chinnaki","chinnaku","chinna ki","chinna ku","छोटू"));
            if(id.equals("ramesh")&&name.equals("Ramesh"))names.addAll(Arrays.asList("రమేష్","రమేశ్","రమేష్ కి","रमेश","ramesh","rameshki"));
            if(id.equals("anjali")&&name.equals("Anjali"))names.addAll(Arrays.asList("అంజలి","अंजलि","anju","ammu","అమ్ము","अम्मू"));
            out.add(new VoiceRouter.Item(id,name,names.toArray(new String[0])));
        }
        return out;
    }
    String display(String id){
        String n=name(id);
        if(language().equals("te")){
            if(id.equals("chinna")&&n.equals("Chinna")) return "చిన్నా";
            if(id.equals("ramesh")&&n.equals("Ramesh")) return "రమేష్";
            if(id.equals("anjali")&&n.equals("Anjali")) return "అంజలి";
        } else if(language().equals("hi")){
            if(id.equals("chinna")&&n.equals("Chinna")) return "चिन्ना";
            if(id.equals("ramesh")&&n.equals("Ramesh")) return "रमेश";
            if(id.equals("anjali")&&n.equals("Anjali")) return "अंजलि";
        }
        return n;
    }
    String phone(String id){
        String value=get("phone_"+id,"").replaceAll("[^+0-9]","");
        return value.matches("\\+?[0-9]{7,15}")?value:"";
    }
    String familyTarget(){for(String id:contactIds())if(!phone(id).isEmpty())return id;return "";}
    static final Object EVENT_LOCK=new Object();
    JSONArray events(){try{return new JSONArray(get("activity_history","[]"));}catch(Exception e){return new JSONArray();}}
    // Keep only user-visible action metadata, not microphone recordings,
    // raw transcripts, phone numbers, private notifications, or OTP contents.
    void log(String category,String event,String label){
        synchronized(EVENT_LOCK){
            try{
                JSONObject row=new JSONObject().put("time",System.currentTimeMillis()).put("category",category).put("event",event).put("label",label);
                JSONArray old=events(),next=new JSONArray().put(row);
                for(int i=0;i<Math.min(old.length(),299);i++)next.put(old.getJSONObject(i));
                set("activity_history",next.toString());
            }catch(Exception ignored){}
        }
    }
}
