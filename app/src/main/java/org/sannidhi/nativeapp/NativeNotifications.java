package org.sannidhi.nativeapp;
import android.app.*;
import android.content.*;
import android.os.Build;

final class NativeNotifications {
    static final String ALERT_CHANNEL="sannidhi_safety", REMINDER_CHANNEL="sannidhi_medicine";
    static void setup(Context c){
        NotificationManager n=c.getSystemService(NotificationManager.class);
        n.createNotificationChannel(new NotificationChannel(ALERT_CHANNEL,"Safety warnings",NotificationManager.IMPORTANCE_HIGH));
        n.createNotificationChannel(new NotificationChannel(REMINDER_CHANNEL,"Medicine reminders",NotificationManager.IMPORTANCE_HIGH));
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
