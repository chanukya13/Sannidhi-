package org.sannidhi.nativeapp;
import android.app.*;
import android.content.*;
import android.os.Build;

final class NativeNotifications {
    static final String ALERT_CHANNEL="sannidhi_safety", REMINDER_CHANNEL="sannidhi_medicine", ROUTINE_CHANNEL="sannidhi_daily";
    static void setup(Context c){
        NotificationManager n=c.getSystemService(NotificationManager.class);
        String lang=new LocalData(c).language();
        n.createNotificationChannel(new NotificationChannel(ALERT_CHANNEL,lang.equals("te")?"భద్రత":lang.equals("hi")?"सुरक्षा":"Safety warnings",NotificationManager.IMPORTANCE_HIGH));
        n.createNotificationChannel(new NotificationChannel(REMINDER_CHANNEL,lang.equals("te")?"మందుల గుర్తు":lang.equals("hi")?"दवा की याद":"Medicine reminders",NotificationManager.IMPORTANCE_HIGH));
        n.createNotificationChannel(new NotificationChannel(ROUTINE_CHANNEL,lang.equals("te")?"రోజువారీ గుర్తు":lang.equals("hi")?"रोज़ की याद":"Daily reminders",NotificationManager.IMPORTANCE_HIGH));
    }
    static void postRoutine(Context c,RoutineStore.Routine r,String title,String body){
        setup(c);
        Intent open=new Intent(c,MainActivity.class).setData(android.net.Uri.parse("sannidhi://routine/"+r.id)).putExtra(RoutineReceiver.ROUTINE_ID,r.id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent target=PendingIntent.getActivity(c,r.token(),open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification notice=new Notification.Builder(c,ROUTINE_CHANNEL)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle(title).setContentText(body)
            .setStyle(new Notification.BigTextStyle().bigText(body)).setContentIntent(target)
            .setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build();
        try{c.getSystemService(NotificationManager.class).notify("routine:"+r.id,r.token(),notice);}catch(SecurityException ignored){}
    }
    static void post(Context c,String channel,int id,String title,String body){
        setup(c);
        Intent open=new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent target=PendingIntent.getActivity(c,id,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification notice=new Notification.Builder(c,channel)
          .setSmallIcon(android.R.drawable.ic_dialog_alert).setContentTitle(title).setContentText(body)
          .setStyle(new Notification.BigTextStyle().bigText(body)).setContentIntent(target)
          .setAutoCancel(true).setVisibility(Notification.VISIBILITY_PRIVATE).build();
        try{c.getSystemService(NotificationManager.class).notify(id,notice);}catch(SecurityException ignored){}
    }
}
