package org.sannidhi.nativeapp;
import android.app.Notification;
import android.os.Bundle;
import android.provider.Telephony;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/** Optional local-only notification access. Normal messages and ordinary OTPs
 * are neither stored nor reproduced. Only a pending suspected-scam flag remains. */
public final class GuardianService extends NotificationListenerService {
    @Override public void onNotificationPosted(StatusBarNotification sbn){
        if(sbn==null)return;
        String pkg=sbn.getPackageName();
        String sms=Telephony.Sms.getDefaultSmsPackage(this);
        boolean supported=pkg.equals("com.whatsapp")||pkg.equals("com.whatsapp.w4b")||pkg.equals(sms);
        if(!supported)return;
        LocalData data=new LocalData(this);
        if(!data.flag("guardian_enabled",false))return;
        Notification notification=sbn.getNotification();
        if(notification==null||notification.extras==null)return;
        Bundle extras=notification.extras;
        CharSequence value=extras.getCharSequence(Notification.EXTRA_BIG_TEXT);
        if(value==null)value=extras.getCharSequence(Notification.EXTRA_TEXT);
        if(value==null||!SafetyRules.suspected(value.toString()))return;
        data.set("pending_alert",Long.toString(System.currentTimeMillis()));
        data.set("alert_source",pkg.startsWith("com.whatsapp")?"WhatsApp":"SMS");
        data.log("safety","suspected scam warning",data.get("alert_source",""));
        String lang=data.language();
        String title=lang.equals("te")?"జాగ్రత్త!":lang.equals("hi")?"सावधान!":"Safety warning";
        String message=lang.equals("te")?"మెసేజ్ మోసం కావొచ్చు. లింక్ నొక్కకండి.":lang.equals("hi")?"मैसेज संदिग्ध है। लिंक मत दबाइए।":"Suspicious message. Do not open links.";
        NativeNotifications.post(this,NativeNotifications.ALERT_CHANNEL,401,title,message);
    }
}
