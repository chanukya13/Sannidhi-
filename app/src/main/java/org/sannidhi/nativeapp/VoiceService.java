package org.sannidhi.nativeapp;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.content.pm.ServiceInfo;
import android.speech.RecognitionService;
import java.util.*;

/** Android's documented RecognitionService discovery only. Flow's official
 * app normally exposes dictation via its bubble; never assume that it
 * provides a callable speech service, and never call undocumented APIs. */
final class VoiceService {
    static final String WISPR_PACKAGE="com.wispr.flowapp";
    static ComponentName compatibleWispr(Context c){
        try{
            Intent request=new Intent(RecognitionService.SERVICE_INTERFACE).setPackage(WISPR_PACKAGE);
            List<ComponentName> candidates=new ArrayList<>();
            for(ResolveInfo info:c.getPackageManager().queryIntentServices(request,0)){
                ServiceInfo s=info.serviceInfo;
                if(s!=null&&WISPR_PACKAGE.equals(s.packageName)&&s.enabled&&s.exported&&"android.permission.BIND_SPEECH_RECOGNITION_SERVICE".equals(s.permission))
                    candidates.add(new ComponentName(s.packageName,s.name));
            }
            return candidates.size()==1?candidates.get(0):null;
        }catch(Exception ignored){return null;}
    }
}
