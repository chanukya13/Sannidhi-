package org.sannidhi.nativeapp;
import java.util.*;

/** Published watch IDs verified in the official YouTube listings. No
 * invented IDs, scraping, downloads, or automated clicking in other apps. */
final class VideoCatalog {
    static final class Entry {
        final String id,title;
        Entry(String id,String title){this.id=id;this.title=title;}
    }
    static final Entry SUPRABHATAM=new Entry("krGYd5tZe0A","Sri Venkateswara Suprabhatham — M. S. Subbulakshmi (Saregama Telugu)");
    static final Entry VISHNU=new Entry("0tubv1OKDjg","Vishnu Sahasranamam — M. S. Subbulakshmi (Saregama Carnatic)");
    static final Entry TELUGU=new Entry("jYz91Pe-Vlk","Ghantasala — Top 100 Telugu Songs (Saregama)");
    static final Entry TELUGU2=new Entry("KsLhpuSCtF8","Golden Hits of Ghantasala (Saregama)");
    static final Entry HINDI=new Entry("SXlzZLnUyis","Lag Ja Gale Se — Lata Mangeshkar (Saregama)");
    static final Entry PANEER=new Entry("cPIYBUEAyxI","17 Paneer Recipes (Vismai Food)");
    static final Entry HINDI2=new Entry("aS_NfWJzPN8","Lata Mangeshkar evergreen songs (Saregama)");
    private static boolean has(String s,String... q){return VoiceRouter.has(s,q);}
    static boolean generic(String q){
        return VoiceRouter.eq(q,"","song","songs","some songs","some music","music","any song","any songs","a song","random song","new song","popular songs","songs please","పాటలు","పాట","మ్యూజిక్","గానాలు","గిట్టిన పాట","పాత పాటలు","गाना","गाने","संगीत","म्यूजिक","कोई गाना","कोई भी गाना","कुछ गाने","paatlu","paatalu","gana","gaane");
    }
    static String normalizeTopic(String raw){
        String s=VoiceRouter.norm(raw);
        s=s.replaceAll("(?i)\\b(?:subbubatham|subbubathum|subrubatham|suprabatham|suprabhatham|suprabhatam|suprabhatam|suprabhathum|suprabhatam|subrabatam|subrapatham|subrabhatam|suprabatam|supra bhatam)\\b","suprabhatam")
             .replace("సుప్రభాతం","suprabhatam").replace("సుప్రభాతము","suprabhatam").replace("सुप्रभातम","suprabhatam").replace("सुप्रभातम्","suprabhatam")
             .replaceAll("(?i)\\b(?:ms subbalak|ms subbulakshmi|m s subbulakshmi|m s subbalakshmi|ms subbalakshmi|ms subalakshmi)\\b","ms subbulakshmi");
        return s.replaceAll("\\s+"," ").trim();
    }
    static Entry exact(String raw){
        String s=normalizeTopic(raw);
        // Only the Venkateswara composition or generic name; never replace
        // a different specified temple, composer, or singer by the default.
        if(has(s,"suprabhatam")){
            String rest=(" "+s+" ").replaceAll("(?i)\\b(?:suprabhatam|sri|shri|venkateswara|venkateshwara|venkatesa|venkatesha|balaji|tirupati|tirumala|swamy|swami|ms|subbulakshmi|by|saregama|telugu|original|full|version|song|video|devotional|lyrics|lyrical|morning|prayer|from|in|sairam|sairamma|youtube|you|tube)\\b"," ").replace("శ్రీ","").replace("వెంకటేశ్వర","").replace("స్వామి","").replace("తెలుగు","").replace("ఎం ఎస్ సుబ్బులక్ష్మి","").trim().replaceAll("\\s+"," ");
            if(rest.isEmpty())return SUPRABHATAM;
        }
        if(VoiceRouter.eq(s,"vishnu sahasranamam","vishnu sahasranama","ms subbulakshmi vishnu sahasranamam","vishnu sahasranamam by ms subbulakshmi","విష్ణు సహస్రనామం","विष्णु सहस्रनाम"))return VISHNU;
        if(VoiceRouter.eq(s,"lag ja gale","lag ja gale se","lag ja gale by lata mangeshkar","लग जा गले","लग जा गले से"))return HINDI;
        if(VoiceRouter.eq(s,"old telugu songs","ghantasala songs","telugu old songs","పాత తెలుగు పాటలు","ఘంటసాల పాటలు","telugu classic songs"))return TELUGU;
        if(VoiceRouter.eq(s,"old hindi songs","lata mangeshkar songs","hindi old songs","पुराने हिंदी गाने","लता मंगेशकर के गाने"))return HINDI2;
        return null;
    }
    static Entry regionalMatch(String raw,String language){
        Entry e=exact(raw);if(e!=null)return e;
        if("te".equals(language)&&VoiceRouter.eq(normalizeTopic(raw),"paneer recipe","paneer recipes","how to make paneer","పనీర్ రెసిపీ","paneer recipe telugu","paneer recipe video"))return PANEER;
        return null;
    }
    static boolean useYouTubeForMusic(String provider,boolean enabled){return enabled&&(provider==null||provider.isEmpty());}
    static Entry freshDefault(String language,String previous){
        Entry[] choices="te".equals(language)?new Entry[]{TELUGU,TELUGU2}:new Entry[]{HINDI,HINDI2};
        return choices[0].id.equals(previous)?choices[1]:choices[0];
    }
    static String defaultQuery(String language){return "te".equals(language)?"popular evergreen Telugu songs": "hi".equals(language)?"popular evergreen Hindi songs":"popular evergreen Indian songs";}
    static boolean validId(String s){return s!=null&&s.matches("[A-Za-z0-9_-]{11}");}
}
