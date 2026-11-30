package org.sannidhi.nativeapp;

import android.Manifest;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import android.telephony.SubscriptionManager;
import android.telephony.TelephonyManager;

/** Reads only the device's default voice subscription. A carrier can leave
 * this blank; no number is invented and no additional permission is needed. */
final class OwnPhoneNumber {
    static String read(Context context){
        if(context.checkSelfPermission(Manifest.permission.READ_PHONE_NUMBERS)!=PackageManager.PERMISSION_GRANTED)return "";
        try{
            int sub=SubscriptionManager.getDefaultVoiceSubscriptionId();
            if(sub<0)sub=SubscriptionManager.getDefaultSubscriptionId();
            if(Build.VERSION.SDK_INT>=33){
                SubscriptionManager manager=context.getSystemService(SubscriptionManager.class);
                if(manager==null||sub<0)return "";
                return PhoneDirectory.cleanNumber(manager.getPhoneNumber(sub));
            }
            TelephonyManager manager=context.getSystemService(TelephonyManager.class);
            if(manager==null)return "";
            if(sub>=0)manager=manager.createForSubscriptionId(sub);
            return PhoneDirectory.cleanNumber(manager.getLine1Number());
        }catch(RuntimeException ignored){return "";}
    }
}
