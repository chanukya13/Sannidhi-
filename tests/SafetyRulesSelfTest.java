package org.sannidhi.nativeapp;
public final class SafetyRulesSelfTest {
    public static void main(String[] args) {
        if(SafetyRules.suspected("OTP 123456. Never share it."))throw new AssertionError("ordinary OTP");
        if(!SafetyRules.suspected("₹10,000 credited. KYC update required. Tap the link immediately."))throw new AssertionError("KYC");
        if(!SafetyRules.suspected("Please share your OTP."))throw new AssertionError("OTP requested");
        System.out.println("PASS 3 safety checks");
    }
}
