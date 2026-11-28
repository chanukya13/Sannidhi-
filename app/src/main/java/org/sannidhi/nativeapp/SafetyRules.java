package org.sannidhi.nativeapp;
import java.util.Locale;

/** Defensive indicator only. Never claims a sender is authenticated. */
final class SafetyRules {
    static boolean suspected(String text){
        String s=(text==null?"":text).toLowerCase(Locale.ROOT);
        boolean link=s.matches("(?s).*(https?://|www\\.|\\blink\\b|లింక్|लिंक).*");
        boolean pressure=s.matches("(?s).*(urgent|immediately|blocked|suspend|final notice|వెంటనే|तुरंत).*");
        boolean action=s.matches("(?s).*(verify|update|confirm|download|install|submit|enter|అప్‌డేట్|अपडेट).*");
        boolean kyc=s.matches("(?s).*(\\bkyc\\b|కేవైసీ|केवाईसी).*");
        boolean credit=s.matches("(?s).*(credited|credit received|జమ|जमा).*");
        boolean money=s.matches("(?s).*(₹\\s*[0-9,]+|inr\\s*[0-9,]+|rs\\.?\\s*[0-9,]+).*");
        boolean otpShare=s.matches("(?s).*(share|send|forward|tell).{0,35}(otp|one.time password).*")&&!s.matches("(?s).*(do not share|never share|don't share|do not send).*");
        return otpShare||(kyc&&(link||pressure||action))||(credit&&money&&(link||pressure||action))||(link&&pressure&&action);
    }
}
