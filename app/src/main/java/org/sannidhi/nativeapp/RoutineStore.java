package org.sannidhi.nativeapp;

import android.content.Context;
import org.json.*;
import java.util.*;

/** Local, explicitly configured daily routines. Only a matched-notification
 * timestamp is retained; raw notification text never enters storage. */
final class RoutineStore {
    static final Object LOCK=new Object();
    static final class Routine {
        String id,title,time,pkg,keyword,link; boolean enabled; long lastUpdate,lastDue,lastSpoken;
        Routine(String id,String title,String time,String pkg,String keyword,String link,boolean enabled){
            this.id=id;this.title=title;this.time=time;this.pkg=pkg;this.keyword=keyword;this.link=link;this.enabled=enabled;
        }
        int hour(){return Integer.parseInt(time.substring(0,2));}
        int minute(){return Integer.parseInt(time.substring(3));}
        int token(){return id.hashCode()&0x3fffffff;}
        boolean valid(){return id.matches("[a-zA-Z0-9_-]{1,80}")&&time.matches("([01][0-9]|2[0-3]):[0-5][0-9]")&&!title.trim().isEmpty();}
        JSONObject json()throws JSONException{return new JSONObject().put("id",id).put("title",title).put("time",time).put("pkg",pkg).put("keyword",keyword).put("link",link).put("enabled",enabled).put("lastUpdate",lastUpdate).put("lastDue",lastDue).put("lastSpoken",lastSpoken);}
        static Routine from(JSONObject j){
            Routine r=new Routine(j.optString("id"),j.optString("title"),j.optString("time"),j.optString("pkg"),j.optString("keyword"),j.optString("link"),j.optBoolean("enabled",true));
            r.lastUpdate=j.optLong("lastUpdate");r.lastDue=j.optLong("lastDue");r.lastSpoken=j.optLong("lastSpoken");return r;
        }
    }
    private final LocalData data;
    RoutineStore(Context c){data=new LocalData(c);}
    List<Routine> all(){
        synchronized(LOCK){
            List<Routine> rows=new ArrayList<>();
            try{JSONArray a=new JSONArray(data.get("daily_routines","[]"));for(int i=0;i<a.length();i++){Routine r=Routine.from(a.getJSONObject(i));if(r.valid())rows.add(r);}}catch(Exception ignored){}
            return rows;
        }
    }
    Routine get(String id){for(Routine r:all())if(r.id.equals(id))return r;return null;}
    private boolean write(List<Routine> rows){try{JSONArray a=new JSONArray();for(Routine r:rows)a.put(r.json());return data.p.edit().putString("daily_routines",a.toString()).commit();}catch(Exception e){return false;}}
    boolean save(Routine r){
        if(!r.valid())return false;
        synchronized(LOCK){List<Routine> rows=all();rows.removeIf(x->x.id.equals(r.id));if(rows.size()>=40)return false;rows.add(r);return write(rows);}
    }
    boolean remove(String id){synchronized(LOCK){List<Routine> rows=all();rows.removeIf(x->x.id.equals(id));return write(rows);}}
    void markUpdate(String pkg,List<String> contents,long when){
        synchronized(LOCK){
            List<Routine> rows=all();boolean changed=false;
            for(Routine r:rows)if(r.enabled&&!r.pkg.isEmpty()&&r.pkg.equals(pkg)&&when>r.lastUpdate&&RoutineRules.matches(r.keyword,contents)){
                r.lastUpdate=when;changed=true;
            }
            if(changed)write(rows);
        }
    }
    Routine markDue(String id,long when){
        synchronized(LOCK){Routine r=get(id);if(r==null||!r.enabled)return null;r.lastDue=when;return save(r)?r:null;}
    }
    void markSpoken(String id,long due){
        synchronized(LOCK){Routine r=get(id);if(r!=null&&r.lastDue==due){r.lastSpoken=due;save(r);}}
    }
}
