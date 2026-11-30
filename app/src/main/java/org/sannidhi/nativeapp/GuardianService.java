package org.sannidhi.nativeapp;
import android.app.Notification;
import android.os.Bundle;
import android.provider.Telephony;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import java.util.*;
import java.lang.ref.WeakReference;

/** Optional local-only defensive notification screening. Raw messages and OTPs
 * are never stored or sent. The active-notification scan is explicitly invoked
 * by the user's voice command, whether or not proactive warnings are enabled. */
public final class GuardianService extends NotificationListenerService {
    private static volatile WeakReference<GuardianService> connected=new WeakReference<>(null);
    static final class Scan {
        final boolean available;final int checked,suspected;
        Scan(boolean available,int checked,int suspected){this.available=available;this.checked=checked;this.suspected=suspected;}
    }
    @Override public void onListenerConnected(){super.onListenerConnected();connected=new WeakReference<>(this);}
    @Override public void onListenerDisconnected(){if(connected.get()==this)connected=new WeakReference<>(null);super.onListenerDisconnected();}
    @Override public void onDestroy(){if(connected.get()==this)connected=new WeakReference<>(null);super.onDestroy();}
    private String source(StatusBarNotification sbn){
        if(sbn==null)return "";
        String pkg=sbn.getPackageName(),sms=Telephony.Sms.getDefaultSmsPackage(this);
        if(pkg.equals("com.whatsapp")||pkg.equals("com.whatsapp.w4b"))return "WhatsApp";
        return pkg.equals(sms)?"SMS":"";
    }
    private List<String> content(StatusBarNotification sbn){
        if(sbn==null||sbn.getNotification()==null)return Collections.emptyList();
        Bundle extras=sbn.getNotification().extras;
        if(extras==null)return Collections.emptyList();
        List<String> words=new ArrayList<>();
        for(String k:new String[]{Notification.EXTRA_BIG_TEXT,Notification.EXTRA_TEXT}){
            CharSequence v=extras.getCharSequence(k);if(v!=null&&!v.toString().trim().isEmpty())words.add(v.toString());
        }
        try{
            android.os.Parcelable[] messages=extras.getParcelableArray(Notification.EXTRA_MESSAGES);
            if(messages!=null)for(android.os.Parcelable item:messages)if(item instanceof Bundle){
                CharSequence v=((Bundle)item).getCharSequence("text");if(v!=null&&!v.toString().trim().isEmpty())words.add(v.toString());
            }
        }catch(Exception ignored){}
        CharSequence[] lines=extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
        if(lines!=null)for(CharSequence line:lines)if(line!=null&&!line.toString().trim().isEmpty())words.add(line.toString());
        return words;
    }
    static Scan scan(){
        GuardianService service=connected.get();
        if(service==null)return new Scan(false,0,0);
        try{
            StatusBarNotification[] notifications=service.getActiveNotifications();
            if(notifications==null)return new Scan(false,0,0);
            int checked=0,suspected=0;
            for(StatusBarNotification n:notifications){
                if(service.source(n).isEmpty()||n.getNotification()==null||(n.getNotification().flags&Notification.FLAG_GROUP_SUMMARY)!=0)continue;
                List<String> text=service.content(n);
                if(text.isEmpty())continue;
                checked++;
                if(text.stream().anyMatch(SafetyRules::suspected))suspected++;
            }
            return new Scan(true,checked,suspected);
        }catch(Exception ignored){return new Scan(false,0,0);}
    }
    // The count and source labels come from the actual notification listener,
    // not the app's activity history. No private body/title is read or logged.
    static NotificationCommands.Summary notificationSummary(){
        GuardianService service=connected.get();if(service==null)return null;
        try{
            StatusBarNotification[] notifications=service.getActiveNotifications();
            if(notifications==null)return null;
            Map<String,Integer> counts=new LinkedHashMap<>();
            for(StatusBarNotification n:notifications){
                if(n==null||n.getNotification()==null||(n.getNotification().flags&Notification.FLAG_GROUP_SUMMARY)!=0)continue;
                String pkg=n.getPackageName();
                if(pkg==null||pkg.isEmpty())continue;
                counts.put(pkg,counts.getOrDefault(pkg,0)+1);
            }
            return new NotificationCommands.Summary(counts);
        }catch(Exception e){return null;}
    }
    static boolean available(){return connected.get()!=null;}
    private void routineUpdate(StatusBarNotification sbn){
        if(sbn==null||sbn.getNotification()==null||sbn.getPackageName().equals(getPackageName())||(sbn.getNotification().flags&Notification.FLAG_GROUP_SUMMARY)!=0)return;
        RoutineStore store=new RoutineStore(this);
        if(store.all().stream().noneMatch(r->r.enabled&&r.pkg.equals(sbn.getPackageName())))return;
        List<String> lines=new ArrayList<>(content(sbn));
        Bundle extras=sbn.getNotification().extras;
        if(extras!=null){CharSequence title=extras.getCharSequence(Notification.EXTRA_TITLE);if(title!=null)lines.add(title.toString());}
        store.markUpdate(sbn.getPackageName(),lines,sbn.getPostTime());
    }
    static void refreshRoutineUpdates(){
        GuardianService service=connected.get();if(service==null)return;
        try{StatusBarNotification[] values=service.getActiveNotifications();if(values!=null)for(StatusBarNotification sbn:values)service.routineUpdate(sbn);}catch(Exception ignored){}
    }
    @Override public void onNotificationPosted(StatusBarNotification sbn){
        // Only configured apps qualify; match a user-provided phrase in memory.
        routineUpdate(sbn);
        String source=source(sbn);
        if(source.isEmpty()||sbn.getNotification()==null)return;
        if((sbn.getNotification().flags&Notification.FLAG_GROUP_SUMMARY)!=0)return;
        LocalData data=new LocalData(this);
        if(!data.flag("guardian_enabled",false))return;
        List<String> messages=content(sbn);
        if(!messages.stream().anyMatch(SafetyRules::suspected))return;
        data.set("pending_alert",Long.toString(System.currentTimeMillis()));data.set("alert_source",source);
        data.log("safety","suspected scam warning",source);
        String lang=data.language();
        String title=lang.equals("te")?"జాగ్రత్త!":lang.equals("hi")?"सावधान!":"Safety warning";
        String message=lang.equals("te")?"మెసేజ్ మోసం కావొచ్చు. లింక్ నొక్కకండి.":lang.equals("hi")?"मैसेज संदिग्ध है। लिंक मत दबाइए।":"Suspicious message. Do not open links.";
        NativeNotifications.post(this,NativeNotifications.ALERT_CHANNEL,401,title,message);
    }
}
