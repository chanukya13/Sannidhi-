package org.sannidhi.nativeapp;
import java.util.*;

/** Installed app names in the elder's everyday vocabulary. No guessed
 * package launches: these names are attached only to a discovered app. */
public final class AppAliases {
    private static final Map<String,String[]> NAMES=new LinkedHashMap<>();
    static{
        add("com.whatsapp","WhatsApp","వాట్సాప్","व्हाट्सऐप","whats app","what's app","watsapp","whatsup","వాట్సప్","వాట్సాపు","వాట్స్యాప్","వాట్స్ అప్","వాట్స్అప్","व्हाट्सएप","वॉट्सऐप","व्हाट्स अप");
        add("com.whatsapp.w4b","WhatsApp Business","వాట్సాప్ బిజినెస్","व्हाट्सऐप बिज़नेस");
        add("com.instagram.android","Instagram","ఇన్‌స్టాగ్రామ్","इंस्टाग्राम","insta","insta gram","instagram app","ఇన్స్టాగ్రామ్","ఇన్ స్టాగ్రామ్","ఇన్స్టాగ్రాం","ఇస్టాగ్రామ్","ఇన్స్టా","ఇన్‌స్టా","इन्स्टाग्राम","इंस्टा","इंस्टाग्राम ऐप");
        add("com.instagram.lite","Instagram Lite","ఇన్స్టాగ్రామ్ లైట్","इंस्टाग्राम लाइट","insta lite");
        add("com.facebook.katana","Facebook","ఫేస్‌బుక్","फेसबुक","face book","ఫేస్ బుక్","ఫేస్బుక్","फेस बुक");
        add("com.facebook.lite","Facebook Lite","ఫేస్‌బుక్ లైట్","फेसबुक लाइट");
        add("com.google.android.youtube","YouTube","యూట్యూబ్","यूट्यूब","you tube","యూట్యూబు","యూటూబ్","यू ट्यूब");
        add("com.google.android.apps.maps","Google Maps","మ్యాప్స్","मैप्स","maps","మాప్స్","గూగుల్ మ్యాప్స్","गूगल मैप्स");
        add("com.google.android.gm","Gmail","జీమెయిల్","जीमेल","g mail","జిమెయిల్");
        add("com.google.android.apps.photos","Google Photos","ఫోటోలు","फ़ोटो","photos","ఫొటోలు","गूगल फ़ोटो","फोटो");
        add("com.android.chrome","Chrome","క్రోమ్","क्रोम","browser","బ్రౌజర్","ब्राउज़र");
        add("org.telegram.messenger","Telegram","టెలిగ్రామ్","टेलीग्राम","టెలీగ్రామ్","टेलिग्राम");
        add("com.snapchat.android","Snapchat","స్నాప్‌చాట్","स्नैपचैट","snap chat","స్నాప్ చాట్");
        add("com.google.android.apps.youtube.music","YouTube Music","యూట్యూబ్ మ్యూజిక్","यूट्यूब म्यूज़िक","youtube music","you tube music","यूट्यूब म्यूजिक");
        add("com.jio.media.jiobeats","JioSaavn","జియో సావన్","जियो सावन","jio saavn","saavn");
        add("com.gaana","Gaana","గానా","गाना ऐप","gaana");
        add("com.amazon.mp3","Amazon Music","అమెజాన్ మ్యూజిక్","अमेज़न म्यूजिक");
        add("com.apple.android.music","Apple Music","ఆపిల్ మ్యూజిక్","एप्पल म्यूजिक");
        add("com.soundcloud.android","SoundCloud","సౌండ్‌క్లౌడ్","साउंडक्लाउड");
        add("com.spotify.music","Spotify","స్పాటిఫై","स्पॉटिफ़ाई","स्पॉटिफाई");
        add("com.netflix.mediaclient","Netflix","నెట్‌ఫ్లిక్స్","नेटफ्लिक्स");
        add("com.amazon.mShop.android.shopping","Amazon","అమెజాన్","अमेज़न","अमेजन");
        add("com.flipkart.android","Flipkart","ఫ్లిప్‌కార్ట్","फ्लिपकार्ट");
        add("com.phonepe.app","PhonePe","ఫోన్‌పే","फोनपे","phone pe","ఫోన్ పే","फ़ोन पे");
        add("com.google.android.apps.nbu.paisa.user","Google Pay","గూగుల్ పే","गूगल पे","gpay","g pay","జీపే","जीपे");
        add("net.one97.paytm","Paytm","పేటీఎం","पेटीएम","pay tm");
        add("com.openai.chatgpt","ChatGPT","చాట్ జీపీటీ","चैट जीपीटी","chat gpt","chatgpt","chat g p t","chat gpt app","chat gpt ai","chat gbt","chat g p tea","chat gptt","చాట్ జిపిటి","చాట్ జీ పీ టీ","చాట్ జి పి టి","చాట్ జిపిటి","చాట్‌జీపీటీ","చాట్ జి పి టీ","చాట్ జిపిటీ","चैट जी पी टी","चैट जीपीट","चैट जिपिटी","चैट जी पी टी ऐप");
        add("com.github.android","GitHub","గిట్‌హబ్","गिटहब","git hub","git-hub","github app","get hub","gethub","git hab","githab","git hup","గిట్ హబ్","గిట్హబ్","గిట్ హబు","గిట్ హాబ్","గెట్ హబ్","గిట్ హప్","गिट हब","गिट हब ऐप","गिटहब ऐप","गेट हब","गिट हब खोलो");
        add("com.linkedin.android","LinkedIn","లింక్డ్‌ఇన్","लिंक्डइन","linked in","లింక్డిన్","लिंक्ड इन");
        add("us.zoom.videomeetings","Zoom","జూమ్","ज़ूम","zoom meeting","zoom class","जूम");
        add("com.google.android.apps.meetings","Google Meet","గూగుల్ మీట్","गूगल मीट","meet");
        add("com.microsoft.teams","Teams","టీమ్స్","टीम्स","microsoft teams");
        add("com.microsoft.emmx","Microsoft Edge","ఎడ్జ్","एज","edge");
        add("com.google.android.apps.docs","Google Drive","గూగుల్ డ్రైవ్","गूगल ड्राइव","drive");
        add("com.google.android.apps.messaging","Messages","మెసేజ్‌లు","मैसेज","sms","మెసేజెస్","संदेश");
        add("com.google.android.dialer","Phone","ఫోన్","फ़ोन","dialer","డయలర్","डायलर");
        add("com.google.android.contacts","Contacts","కాంటాక్ట్స్","कॉन्टैक्ट्स","contacts");
        add("com.android.settings","Settings","సెట్టింగ్స్","सेटिंग्स","settings");
    }
    private static void add(String pack,String... labels){NAMES.put(pack.toLowerCase(Locale.ROOT),labels);}
    static Set<String> knownPackages(){return Collections.unmodifiableSet(NAMES.keySet());}
    static List<VoiceRouter.Item> knownItems(){
        List<VoiceRouter.Item> items=new ArrayList<>();
        for(Map.Entry<String,String[]> e:NAMES.entrySet())items.add(new VoiceRouter.Item(e.getKey(),e.getValue()[0],e.getValue()));
        return items;
    }
    static ArrayList<String> publicBiasWords(){
        ArrayList<String> words=new ArrayList<>();
        for(String[] names:NAMES.values()){for(int i=0;i<Math.min(names.length,3);i++)words.add(names[i]);}
        words.addAll(Arrays.asList("Git Hub","GitHub","Chat GPT","Open GitHub","Open ChatGPT","Get Hub"));
        return words;
    }
    static String[] aliases(String pack,String label){
        String[] named=NAMES.get(pack.toLowerCase(Locale.ROOT));if(named!=null)return named.clone();
        String n=label.toLowerCase(Locale.ROOT);
        if(n.contains("camera"))return new String[]{"camera","కెమెరా","कैमरा"};
        if(n.contains("gallery"))return new String[]{"gallery","గ్యాలరీ","गैलरी"};
        if(n.contains("calculator"))return new String[]{"calculator","కాలిక్యులేటర్","कैलकुलेटर"};
        if(n.equals("clock"))return new String[]{"clock","గడియారం","घड़ी","alarm"};
        if(n.equals("contacts"))return new String[]{"contacts","కాంటాక్ట్స్","कॉन्टैक्ट्स"};
        if(n.equals("messages"))return new String[]{"messages","మెసేజ్‌లు","मैसेज","sms"};
        if(n.equals("settings"))return new String[]{"settings","సెట్టింగ్స్","सेटिंग्स"};
        return new String[0];
    }
    static String regionalLabel(String pack,String fallback,String language){
        String[] named=NAMES.get(pack.toLowerCase(Locale.ROOT));
        if(named==null||named.length<3)return fallback;
        return named[language.equals("te")?1:language.equals("hi")?2:0];
    }
}
