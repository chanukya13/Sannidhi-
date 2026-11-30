package org.sannidhi.nativeapp;

import java.util.*;
public class PhoneNumberSelfTest {
    private static final List<VoiceRouter.Item> APPS=Arrays.asList(new VoiceRouter.Item("dialer","Phone","call"),new VoiceRouter.Item("contacts","Contacts"));
    private static final List<VoiceRouter.Item> CONTACTS=Arrays.asList(
        new VoiceRouter.Item("chinna","Chinna","చిన్నా","చిన్న","चिन्ना","chyna"),
        new VoiceRouter.Item("ramesh","Ramesh","రమేష్","रमेश"),
        new VoiceRouter.Item("long","Ramesh Kumar","రమేష్ కుమార్","रमेश कुमार"));
    private static int checks=0;
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);checks++;}
    private static void expect(String raw,VoiceRouter.Kind kind,String id){
        VoiceRouter.Command c=VoiceRouter.parse(raw,APPS,CONTACTS);
        check(c.kind==kind&&c.target.equals(id),raw+" expected "+kind+"/"+id+" got "+c.key());
    }
    public static void main(String[] args){
        VoiceRouter.Kind contact=VoiceRouter.Kind.CONTACT_NUMBER,own=VoiceRouter.Kind.OWN_NUMBER;
        for(String q:new String[]{"tell me Chinna's phone number","check my phone number of Chinna","check the phone number of Chinna","tell Chinna's number","what is Chinna's number","show Chinna phone number","read out Chinna's mobile number","could you get Chinna's phone number","find Chinna contact number","Chinna number","phone number for Chinna","check Chyna phone number","tell me the call number for Chinna","Chinna number cheppu","చిన్నా ఫోన్ నంబర్ చెప్పు","చిన్నా నంబర్ చెప్పండి","చిన్నాగారి నంబర్ చెప్పు","చిన్నానంబర్ చెప్పు","చిన్నా నంబర్ ఏంటి","चिन्ना का फोन नंबर बताओ","चिन्ना का नंबर क्या है","चिन्नाका नंबर बताओ","chinna ka number batao","चिन्ना मोबाइल नंबर दिखाओ"})
            expect(q,contact,"chinna");
        for(String q:new String[]{"check my phone number","tell me my number","what is my mobile number","my own phone number","my number","what is the number of my phone","నా ఫోన్ నంబర్ చెప్పు","నా నంబర్ ఎంత","నా నెంబర్ చెప్పండి","నా మొబైల్ నంబర్","naa phone number cheppu","मेरा फोन नंबर बताओ","मेरा नंबर क्या है","मेरे मोबाइल का नंबर बताओ","mera number batao"})
            expect(q,own,"");
        expect("phone number of Ramesh Kumar",contact,"long");
        expect("tell me Ramesh Kumar's number",contact,"long");
        expect("phone number of an unknown person",contact,"");
        expect("tell me the phone number",contact,"");
        expect("check my phone number of a particular person",contact,"");
        expect("call Chinna",VoiceRouter.Kind.CALL,"chinna");
        expect("మనం చిన్నాకి ఫోన్ చెయ్",VoiceRouter.Kind.CALL,"chinna");
        check(!PhoneNumberCommands.hasNumberWord("మనం చిన్నాతో మాట్లాడదాం"),"Telugu word fragments are not number requests");
        expect("call Chinna's phone number",VoiceRouter.Kind.CALL,"chinna");
        expect("don't call Chinna",VoiceRouter.Kind.STOP,"");
        expect("do not read Chinna phone number",VoiceRouter.Kind.STOP,"");
        expect("open contacts",VoiceRouter.Kind.SHOW_CONTACTS,"");
        expect("what is a prime number",VoiceRouter.Kind.ANSWER,"");
        expect("what is a phone number",VoiceRouter.Kind.ANSWER,"");
        check(VoiceRouter.parse("tell me number of planets",APPS,CONTACTS).kind!=contact,"General number question");
        check(VoiceRouter.parse("show tracking number",APPS,CONTACTS).kind!=contact,"Tracking number is not a phone number");
        check(VoiceRouter.finalCommand(Arrays.asList("tell Chinna phone number","call Chinna"),new float[]{.9f,.87f},APPS,CONTACTS).kind==VoiceRouter.Kind.AMBIGUOUS,"Number vs call ambiguity blocked");
        check(VoiceRouter.finalCommand(Arrays.asList("tell Chinna phone number","tell Ramesh phone number"),new float[]{.9f,.85f},APPS,CONTACTS).kind==VoiceRouter.Kind.AMBIGUOUS,"Conflicting contacts blocked");
        check(VoiceRouter.finalCommand(Arrays.asList("tell Chinna phone number"),new float[]{.1f},APPS,CONTACTS).kind==VoiceRouter.Kind.AMBIGUOUS,"Low confidence lookup blocked");
        check(VoiceRouter.contactByName(Collections.singletonList("Chinna"),new float[]{.8f},CONTACTS,contact).kind==contact,"Name clarification never dials");
        check(VoiceRouter.contactByName(Collections.singletonList("stop"),new float[]{.9f},CONTACTS,contact).kind==VoiceRouter.Kind.STOP,"Clarification cancellation");
        List<VoiceRouter.Item> duplicates=Arrays.asList(new VoiceRouter.Item("a","Ramesh"),new VoiceRouter.Item("b","Ramesh"));
        check(VoiceRouter.parse("Ramesh number",APPS,duplicates).kind==VoiceRouter.Kind.AMBIGUOUS,"Duplicate saved names not guessed");
        check(!IntentInterpreter.eligible("tell me Chinna phone number",.95f),"No private number lookup to AI");
        check(!IntentInterpreter.eligible("check my phone number",.95f),"No own number lookup to AI");
        check(PhoneNumberCommands.spokenDigits("+910023","en").equals("plus, nine, one, zero, zero, two, three"),"English digits preserve all zeroes");
        check(PhoneNumberCommands.spokenDigits("+910023","te").equals("ప్లస్, తొమ్మిది, ఒకటి, సున్నా, సున్నా, రెండు, మూడు"),"Telugu digits preserve all zeroes");
        check(PhoneNumberCommands.spokenDigits("+910023","hi").equals("प्लस, नौ, एक, शून्य, शून्य, दो, तीन"),"Hindi digits preserve all zeroes");
        System.out.println("PASS: "+checks+" phone number lookup checks");
    }
}
