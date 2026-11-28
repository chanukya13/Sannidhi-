package org.sannidhi.nativeapp;
import android.content.Context;
import android.content.SharedPreferences;
import java.util.*;

final class LocalData {
    static final String PREFS="sannidhi_native";
    final SharedPreferences p;
    LocalData(Context context){p=context.getSharedPreferences(PREFS,Context.MODE_PRIVATE);}
    String get(String key,String fallback){return p.getString(key,fallback);}
    void set(String key,String value){p.edit().putString(key,value).apply();}
    boolean flag(String key,boolean fallback){return p.getBoolean(key,fallback);}
    void setFlag(String key,boolean value){p.edit().putBoolean(key,value).apply();}
    String language(){return get("language","te");}
    String locale(){return language().equals("hi")?"hi-IN":language().equals("en")?"en-IN":"te-IN";}
    String elder(){return get("elder","Lakshmi");}
    List<VoiceRouter.Item> contacts(){
        return Arrays.asList(
          new VoiceRouter.Item("chinna",get("name_chinna","Chinna"),"చిన్నా","చిన్న","చిన్నకి","చిన్నాకి","చిన్నకు","चिन्ना","chinna","chinnaki","chinnaku","chinna ki","chinna ku","छोटू",get("alias_chinna","")),
          new VoiceRouter.Item("ramesh",get("name_ramesh","Ramesh"),"రమేష్","రమేశ్","రమేష్ కి","रमेश","ramesh","rameshki",get("alias_ramesh","")),
          new VoiceRouter.Item("anjali",get("name_anjali","Anjali"),"అంజలి","अंजलि","anju","ammu","అమ్ము","अम्मू",get("alias_anjali","")));
    }
    String display(String id){
        if(language().equals("te")){
            if(id.equals("chinna")&&get("name_chinna","Chinna").equals("Chinna")) return "చిన్నా";
            if(id.equals("ramesh")&&get("name_ramesh","Ramesh").equals("Ramesh")) return "రమేష్";
            if(id.equals("anjali")&&get("name_anjali","Anjali").equals("Anjali")) return "అంజలి";
        } else if(language().equals("hi")){
            if(id.equals("chinna")&&get("name_chinna","Chinna").equals("Chinna")) return "चिन्ना";
            if(id.equals("ramesh")&&get("name_ramesh","Ramesh").equals("Ramesh")) return "रमेश";
            if(id.equals("anjali")&&get("name_anjali","Anjali").equals("Anjali")) return "अंजलि";
        }
        return get("name_"+id,id);
    }
    String phone(String id){
        String value=get("phone_"+id,"").replaceAll("[^+0-9]","");
        return value.matches("\\+?[0-9]{7,15}")?value:"";
    }
}
