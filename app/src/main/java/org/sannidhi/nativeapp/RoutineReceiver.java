package org.sannidhi.nativeapp;
import android.app.*;
import android.content.*;
import android.net.Uri;
import android.os.Build;
import java.util.*;

public final class RoutineReceiver extends BroadcastReceiver {
    static final String FIRE="org.sannidhi.nativeapp.DAILY_ROUTINE";
    static final String ROUTINE_ID="routine_id";
    static PendingIntent operation(Context c,RoutineStore.Routine r){
        Intent intent=new Intent(c,RoutineReceiver.class).setAction(FIRE).setData(Uri.parse("sannidhi://routine/"+r.id)).putExtra(ROUTINE_ID,r.id);
        return PendingIntent.getBroadcast(c,r.token(),intent,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    static boolean exact(Context c){
        AlarmManager am=c.getSystemService(AlarmManager.class);
        return am!=null&&(Build.VERSION.SDK_INT<31||am.canScheduleExactAlarms());
    }
    static void schedule(Context c,RoutineStore.Routine r){
        AlarmManager am=c.getSystemService(AlarmManager.class);if(am==null)return;
        PendingIntent pi=operation(c,r);am.cancel(pi);if(!r.enabled)return;
        long next=RoutineRules.next(System.currentTimeMillis(),r.hour(),r.minute(),TimeZone.getDefault());
        try{if(exact(c)){am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,pi);return;}}catch(SecurityException ignored){}
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,next,pi);
    }
    static void cancel(Context c,RoutineStore.Routine r){AlarmManager am=c.getSystemService(AlarmManager.class);if(am!=null)am.cancel(operation(c,r));}
    static void reschedule(Context c){for(RoutineStore.Routine r:new RoutineStore(c).all())schedule(c,r);}
    static String message(Context c,RoutineStore.Routine r){
        LocalData d=new LocalData(c);String lang=d.language();
        String base=lang.equals("te")?r.title+" టైమైంది.":lang.equals("hi")?r.title+" का समय हो गया।":"It's time for "+r.title+".";
        if(r.pkg.isEmpty())return base;
        if(!GuardianService.available())return base+" "+(lang.equals("te")?"యాప్ అప్‌డేట్ చూడడానికి పర్మిషన్ కావాలి.":lang.equals("hi")?"ऐप की सूचना देखने की अनुमति चाहिए।":"Notification access is needed to check updates.");
        if(RoutineRules.today(System.currentTimeMillis(),r.lastUpdate,TimeZone.getDefault()))return base+" "+(lang.equals("te")?"ఈరోజు యాప్ నుంచి సమాచారం వచ్చింది.":lang.equals("hi")?"आज ऐप से सूचना आई है।":"A matching app notification arrived today.");
        return base+" "+(lang.equals("te")?"ఇప్పటివరకు కొత్త సమాచారం కనిపించలేదు. క్లాస్ ఉందో లేదో తెలియదు.":lang.equals("hi")?"अभी कोई नई सूचना नहीं मिली। क्लास है या नहीं, पता नहीं।":"No matching update found; the event status is unknown.");
    }
    @Override public void onReceive(Context c,Intent intent){
        if(!FIRE.equals(intent.getAction())){reschedule(c);return;}
        String id=intent.getStringExtra(ROUTINE_ID);if(id==null)return;
        RoutineStore store=new RoutineStore(c);RoutineStore.Routine r=store.get(id);
        if(r==null||!r.enabled)return;
        schedule(c,r);
        long now=System.currentTimeMillis();
        if(RoutineRules.today(now,r.lastDue,TimeZone.getDefault()))return;
        GuardianService.refreshRoutineUpdates();
        r=store.markDue(id,now);if(r==null)return;
        String lang=new LocalData(c).language();
        String title=lang.equals("te")?"రోజువారీ గుర్తు":lang.equals("hi")?"रोज़ की याद":"Daily reminder";
        String body=message(c,r);
        NativeNotifications.postRoutine(c,r,title,body);
        new LocalData(c).log("routine","daily reminder",r.title);
    }
}
