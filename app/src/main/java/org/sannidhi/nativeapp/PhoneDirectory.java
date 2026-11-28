package org.sannidhi.nativeapp;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.icu.text.Transliterator;
import android.os.Build;
import java.util.*;

/** Read-only device contacts. Entries remain in memory and are never uploaded
 * or added to persisted activity transcripts. */
final class PhoneDirectory {
    static final class Person {
        final String id,name,number,label;
        final int priority;
        Person(String id,String name,String number,String label,int priority){
            this.id=id;this.name=name;this.number=number;this.label=label;this.priority=priority;
        }
    }
    private List<Person> people=Collections.emptyList();
    private Map<String,VoiceRouter.Item> voiceItems=Collections.emptyMap();
    synchronized void clear(){people=Collections.emptyList();voiceItems=Collections.emptyMap();}
    synchronized List<Person> people(){return new ArrayList<>(people);}
    synchronized Person get(String id){for(Person p:people)if(p.id.equals(id))return p;return null;}
    synchronized List<VoiceRouter.Item> items(){return new ArrayList<>(voiceItems.values());}
    static String cleanNumber(String input){
        String s=(input==null?"":input).replaceAll("[^+0-9]","");
        return s.matches("\\+?[0-9]{7,15}")?s:"";
    }
    static String numberKey(String number){
        String s=cleanNumber(number);if(s.startsWith("+91")&&s.length()==13)return s.substring(3);if(s.startsWith("91")&&s.length()==12)return s.substring(2);if(s.startsWith("0")&&s.length()==11)return s.substring(1);return s;
    }
    private static final ThreadLocal<Map<String,Transliterator>> TRANSLITERATORS=ThreadLocal.withInitial(HashMap::new);
    private static String transform(String rule,String value){
        Map<String,Transliterator> cache=TRANSLITERATORS.get();
        return cache.computeIfAbsent(rule,Transliterator::getInstance).transliterate(value);
    }
    static List<String> spellings(String name){
        LinkedHashSet<String> out=new LinkedHashSet<>();name=name.trim();
        if(name.isEmpty())return new ArrayList<>();out.add(name);
        if(Build.VERSION.SDK_INT<29)return new ArrayList<>(out);
        if(name.matches("(?s).*[\\u0900-\\u097F\\u0C00-\\u0C7F].*")){
            try{out.add(transform("Any-Latin; Latin-ASCII",name));}catch(Exception ignored){}
        }else{
            for(String lang:new String[]{"Latin-Telugu","Latin-Devanagari"}){
                try{out.add(transform(lang,name));}catch(Exception ignored){}
            }
        }
        return new ArrayList<>(out);
    }
    void load(Context c){
        if(c.checkSelfPermission(Manifest.permission.READ_CONTACTS)!=PackageManager.PERMISSION_GRANTED){clear();return;}
        Map<String,List<Person>> groups=new LinkedHashMap<>();
        String[] cols={Phone._ID,Phone.CONTACT_ID,Phone.DISPLAY_NAME,Phone.NUMBER,Phone.TYPE,Phone.LABEL,Phone.IS_SUPER_PRIMARY,Phone.IS_PRIMARY};
        try(Cursor cur=c.getContentResolver().query(Phone.CONTENT_URI,cols,null,null,Phone.DISPLAY_NAME+" COLLATE NOCASE ASC")){
            if(cur!=null)while(cur.moveToNext()){
                String name=cur.getString(2),number=cleanNumber(cur.getString(3));if(name==null||name.trim().isEmpty()||number.isEmpty())continue;
                String type=Phone.getTypeLabel(c.getResources(),cur.getInt(4),cur.getString(5)).toString();
                String id="device_"+cur.getLong(0);
                int priority=cur.getInt(6)!=0?2:cur.getInt(7)!=0?1:0;
                groups.computeIfAbsent(cur.getString(1),k->new ArrayList<>()).add(new Person(id,name,number,type,priority));
            }
        }catch(Exception ignored){clear();return;}
        // Prefer a single explicitly marked default phone number. Otherwise
        // preserve all distinct numbers, so an ambiguous name never dials.
        List<Person> all=new ArrayList<>();Map<String,VoiceRouter.Item> items=new LinkedHashMap<>();
        Map<String,Person> byNumber=new LinkedHashMap<>();Map<String,LinkedHashSet<String>> byAliases=new LinkedHashMap<>();
        for(List<Person> raw:groups.values()){
            Map<String,Person> distinct=new LinkedHashMap<>();
            for(Person p:raw){String key=numberKey(p.number);Person old=distinct.get(key);if(old==null||p.priority>old.priority)distinct.put(key,p);}
            List<Person> rows=new ArrayList<>(distinct.values());
            int highest=rows.stream().mapToInt(p->p.priority).max().orElse(0);
            long preferred=rows.stream().filter(p->p.priority==highest).count();
            for(Person p:rows){
                all.add(p);
                String key=numberKey(p.number);
                Person owner=byNumber.computeIfAbsent(key,k->p);
                LinkedHashSet<String> aliases=byAliases.computeIfAbsent(key,k->new LinkedHashSet<>());
                List<String> forms=spellings(p.name);
                String[] tokens=p.name.trim().split("\\s+");
                if(tokens.length>1&&tokens[0].length()>=3)forms.addAll(spellings(tokens[0]));
                if(rows.size()==1||(highest>0&&preferred==1&&p.priority==highest))aliases.addAll(forms);
                for(String name:forms){aliases.add(name+" "+p.label);}
                // Keep the target's full name for a unique number. A
                // multiple-number non-default entry gets a qualified label.
                if(rows.size()>1&&!(highest>0&&preferred==1&&p.priority==highest)){
                    if(preferred!=1||highest==0)aliases.addAll(forms);
                }
            }
        }
        for(Map.Entry<String,Person> e:byNumber.entrySet()){
            Person p=e.getValue();LinkedHashSet<String> aliases=byAliases.get(e.getKey());
            // The Item's display label is always an alias: use the number
            // type if a plain name was intentionally not selected.
            String label=aliases.contains(p.name)?p.name:p.name+" "+p.label;
            items.put(p.id,new VoiceRouter.Item(p.id,label,aliases.toArray(new String[0])));
        }
        synchronized(this){people=all;voiceItems=items;}
    }
}
