package org.sannidhi.nativeapp;

/** Explicit read-only phone number queries. Nothing here dials a number,
 * searches the web or asks a model to invent personal information. */
final class PhoneNumberCommands {
    private static boolean has(String s,String... values){return VoiceRouter.has(s,values);}
    static boolean hasNumberWord(String raw){
        String s=VoiceRouter.norm(raw);
        return has(s,"number","numbers","num","phone no","mobile no","contact no","telephone no","cell no",
            "నంబర్","నెంబర్","నంబరు","నెంబరు","నంబర్స్","నెంబర్స్","नंबर","नम्बर","नंबर्स","नम्बर्स");
    }
    private static boolean own(String s){
        return has(s,"my phone number","my own phone number","my own mobile number","phone number of mine","number of my phone","number of my mobile","my mobile number","my telephone number","my cell number","my own number","my number","my sim number","my phone no","my mobile no","own phone number","own mobile number",
            "నా ఫోన్ నంబర్","నా ఫోన్ నెంబర్","నా నంబర్","నా నెంబర్","నా నంబరు","నా మొబైల్ నంబర్","నా మొబైల్ నెంబర్","నా ఫోన్ నంబరు","నా సిమ్ నంబర్","ఈ ఫోన్ నంబర్","ఈ ఫోన్ నెంబర్",
            "na phone number","naa phone number","na mobile number","naa mobile number","na number","naa number",
            "मेरा फोन नंबर","मेरा फ़ोन नंबर","मेरा मोबाइल नंबर","मेरा नंबर","मेरा नम्बर","मेरे फोन का नंबर","मेरे फ़ोन का नंबर","मेरे मोबाइल का नंबर","मेरी सिम का नंबर","इस फोन का नंबर","इस फ़ोन का नंबर","mera phone number","mera mobile number","mera number","mere phone ka number");
    }
    static boolean ownOnly(String raw){
        String s=VoiceRouter.norm(raw);
        // "my phone number of Chinna" is a lookup for Chinna, not oneself.
        return own(s)&&(!has(s,"number of","no of","number for","number belonging to","number for a person","number of a particular person")||has(s,"number of mine","number of my own","number of my phone","number of my mobile"));
    }
    static boolean requested(String raw){
        String s=NaturalCommands.canonical(VoiceRouter.norm(raw));
        if(!hasNumberWord(s))return false;
        if(has(s,"what is a phone number","what is a mobile number","what is a telephone number","what are phone numbers","how do phone numbers work","how many digits","how many numbers","number of digits","number of people","number of planets","number of days","number of months","number of years","phone number format",
            "ఫోన్ నంబర్ అంటే","ఫోన్ నెంబర్ అంటే","फोन नंबर क्या होता है","फ़ोन नंबर क्या होता है","मोबाइल नंबर क्या होता है"))return false;
        boolean read=has(s,"tell","tell me","read","read out","check","show","find","find out","look up","lookup","give","get","what is","what s","which is","say","say aloud","speak","speak out","let me know","need","want","please","number please",
            "చెప్పు","చెప్పండి","చెప్పవా","చూడు","చూడండి","చూసి","చెక్","చూపించు","చూపించండి","కావాలి","ఏంటి","ఎంత","ఏది","చదువు","చదవండి","తెలుసుకోవాలి","cheppu","cheppandi","chudu","choodandi","chupinchu","kavali","enti","entha","check chey",
            "बताओ","बताइए","बता दो","बताना","दिखाओ","दिखाइए","चेक","देखो","देखिए","निकालो","निकालिए","दो","चाहिए","क्या है","कौन सा","पढ़ो","पढ़कर","batao","bataiye","bata do","dikhao","dekho","chahiye","kya hai","check karo");
        boolean phone=has(s,"phone number","mobile number","contact number","telephone number","cell number","sim number","call number","phone no","mobile no","contact no",
            "ఫోన్ నంబర్","ఫోను నంబర్","ఫోన్ నెంబర్","ఫోన్ నంబరు","మొబైల్ నంబర్","మొబైల్ నెంబర్","కాంటాక్ట్ నంబర్","సిమ్ నంబర్",
            "फोन नंबर","फ़ोन नंबर","फोन नम्बर","फ़ोन नम्बर","मोबाइल नंबर","मोबाइल नम्बर","कॉन्टैक्ट नंबर","सिम नंबर");
        boolean possessive=has(s,"ka number","ki number","ke number","gari number","yokka number","s number","का नंबर","की नंबर","के नंबर","का नम्बर","గారి నంబర్","గారి నెంబర్","యొక్క నంబర్");
        // These are different commands: no redirect of explicit dialing or
        // changes to a contact unless the speaker actually asks to read.
        if(!read&&has(s,"call","dial","ring","phone pettu","phone chey","కాల్","ఫోన్ పెట్టు","ఫోన్ చెయ్","कॉल","फोन लगाओ","फ़ोन लगाओ","phone lagao"))return false;
        if(has(s,"save number","save phone number","add number","add phone number","change number","change phone number","delete number","delete phone number","edit number","update number","send number","share number","forward number","block number","phone number of digits"))return false;
        if(own(s)||phone||possessive)return read||phone||possessive||own(s);
        // Colloquial "Chinna number cheppu" and "tell Chinna's number".
        // Exclude ordinary number questions, not related to phone contacts.
        if(has(s,"random number","lucky number","serial number","order number","account number","aadhaar number","aadhar number","pin number","otp number","card number","tracking number","reference number","roll number","house number","bus number","page number","chapter number","vehicle number","train number","number of","number for","a number","any number","one number","number theory","prime number","even number","odd number"))return false;
        return read&&has(s,"number","num","నంబర్","నెంబర్","నంబరు","నెంబరు","नंबर","नम्बर")
            ||s.matches("^[\\p{L}\\p{M}]+(?: [\\p{L}\\p{M}]+)? (?:number|నంబర్|నెంబర్|నంబరు|नंबर|नम्बर)$");
    }
    static boolean bareContactNumber(String raw){
        String s=VoiceRouter.norm(raw);
        return hasNumberWord(s)&&!NaturalCommands.explicitCall(s)&&!has(s,"call","dial","ring","కాల్","कॉल","send","share","save","delete","change","add","update","edit","block","message","మెసేజ్","मैसेज","play","watch","song","video","alarm","timer","recipe","open","launch","search","record","ప్లే","అలారం","प्ले","अलार्म");
    }
    static String spokenDigits(String number,String lang){
        String[] words="te".equals(lang)?new String[]{"సున్నా","ఒకటి","రెండు","మూడు","నాలుగు","ఐదు","ఆరు","ఏడు","ఎనిమిది","తొమ్మిది"}:
            "hi".equals(lang)?new String[]{"शून्य","एक","दो","तीन","चार","पाँच","छह","सात","आठ","नौ"}:
            new String[]{"zero","one","two","three","four","five","six","seven","eight","nine"};
        java.util.StringJoiner out=new java.util.StringJoiner(", ");
        for(char c:number.toCharArray()){
            if(c=='+')out.add("te".equals(lang)?"ప్లస్":"hi".equals(lang)?"प्लस":"plus");
            else if(c>='0'&&c<='9')out.add(words[c-'0']);
        }
        return out.toString();
    }
}
