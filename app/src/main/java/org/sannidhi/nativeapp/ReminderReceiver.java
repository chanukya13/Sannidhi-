package org.sannidhi.nativeapp;
import android.content.*;
public final class ReminderReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent intent){
        LocalData data=new LocalData(c);
        String lang=data.language();
        String title=lang.equals("te")?"మందుల గుర్తు":lang.equals("hi")?"दवा की याद":"Medicine reminder";
        String message=lang.equals("te")?"డాక్టరు చెప్పినట్టే మందులు వేసుకోండి.":lang.equals("hi")?"डॉक्टर के बताए अनुसार दवा लीजिए।":"Follow your prescribed medicine schedule.";
        data.set("pending_reminder",Long.toString(System.currentTimeMillis()));
        data.log("medicine","reminder shown","Scheduled reminder");
        NativeNotifications.post(c,NativeNotifications.REMINDER_CHANNEL,402,title,message);
    }
}
