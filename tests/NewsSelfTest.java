package org.sannidhi.nativeapp;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import static org.sannidhi.nativeapp.VoiceRouter.Kind;

public final class NewsSelfTest {
    private static final List<VoiceRouter.Item> APPS=List.of(
        new VoiceRouter.Item("com.android.settings","Settings"),
        new VoiceRouter.Item("com.google.android.youtube","YouTube"),
        new VoiceRouter.Item("com.google.android.apps.magazines","Google News"));
    private static int checks;
    private static void check(boolean value,String useCase){
        if(!value)throw new AssertionError(useCase);
        checks++;
    }
    private static void route(String words,Kind kind,String target,String topic){
        VoiceRouter.Command command=VoiceRouter.parse(words,APPS,List.of());
        check(command.kind==kind&&command.target.equals(target)&&command.message.equals(topic),words+" -> "+command.key());
    }
    private static String item(String title,String publisher,String date,String id){
        return "<item><title>"+title+"</title><link>https://news.google.com/rss/articles/"+id+"</link>"+
            "<source>"+publisher+"</source><pubDate>"+date+"</pubDate></item>";
    }
    public static void main(String[] files)throws Exception{
        route("What is the latest news?",Kind.NEWS,"","");
        route("Any news on the latest news or any kind of news?",Kind.NEWS,"","");
        route("Show news",Kind.NEWS,"","");
        route("Tell me today's headlines",Kind.NEWS,"","");
        route("Read me the top headlines",Kind.NEWS,"","");
        route("What's happening today?",Kind.NEWS,"","");
        route("Latest news about cricket",Kind.NEWS,"","cricket");
        route("Any news about Telangana today?",Kind.NEWS,"","telangana");
        route("What's the latest news on privacy settings?",Kind.NEWS,"","privacy settings");
        route("What are the new Jivo that is passed on electric vehicles?",Kind.NEWS,"official","government order electric vehicles");
        route("What are the new G.O. that is passed on electric vehicles in Telangana?",Kind.NEWS,"official","government order electric vehicles in telangana");
        route("What is the latest electric vehicle policy in Telangana?",Kind.NEWS,"official","electric vehicle policy in telangana");
        route("ఈరోజు తాజా వార్తలు చెప్పు",Kind.NEWS,"","");
        route("ivala vaarthalu cheppu",Kind.NEWS,"","");
        route("తెలంగాణ గురించి తాజా వార్తలు చెప్పు",Kind.NEWS,"","తెలంగాణ");
        route("ఎలక్ట్రిక్ వాహనాల కొత్త జీవో చెప్పు",Kind.NEWS,"official","ఎలక్ట్రిక్ వాహనాల కొత్త జీవో");
        route("आज की ताज़ा ख़बरें सुनाओ",Kind.NEWS,"","");
        route("aaj ki taza khabrein batao",Kind.NEWS,"","");
        route("दिल्ली की ताज़ा खबरें बताओ",Kind.NEWS,"","दिल्ली की");
        route("What is fake news?",Kind.ANSWER,"","What is fake news?");
        route("Don't read the news",Kind.STOP,"","");
        route("Play news on YouTube",Kind.MEDIA_VIDEO,MediaCommands.YOUTUBE,"news");
        route("Open Google News",Kind.OPEN,"com.google.android.apps.magazines","");
        route("Open settings",Kind.SHOW_SETTINGS,"","");
        route("Search Google for the latest news",Kind.WEB_SEARCH,"","the latest news");
        check(VoiceRouter.finalCommand(List.of("latest news","what is new"),null,APPS,List.of()).kind==Kind.NEWS,
            "Recognized news wins over a generic AI alternative");
        check(VoiceRouter.finalCommand(List.of("latest news","open settings"),null,APPS,List.of()).kind==Kind.AMBIGUOUS,
            "Conflicting settings transcript cannot open settings");
        for(String answer:List.of("ACTION: SHOW_SETTINGS","ACTION: DISPLAY_SETTINGS","ACTION: OPEN","ANSWER: A new EV tax was passed")){
            check(IntentInterpreter.decode(answer,"what are the new Jivo that is passed on electric vehicles",APPS).kind==Kind.UNKNOWN,
                "News and policy cannot fall through to the model: "+answer);
        }
        check(IntentInterpreter.decode("ACTION: SHOW_SETTINGS","anything new",APPS).kind==Kind.UNKNOWN,"Settings requires deterministic routing");
        check(IntentInterpreter.decode("ACTION: OPEN","How do settings work?",APPS).kind==Kind.UNKNOWN,"The model cannot open Android Settings");
        check(SpeechRecovery.videoSearch("latest news",3,true,APPS)==null,"Incomplete news cannot become video playback");

        Instant now=Instant.parse("2026-12-09T14:00:00Z");
        String today="Wed, 09 Dec 2026 12:00:00 GMT",yesterday="Tue, 08 Dec 2026 12:00:00 GMT";
        String older="Sat, 05 Dec 2026 12:00:00 GMT",stale="Mon, 30 Nov 2026 12:00:00 GMT";
        String future="Thu, 10 Dec 2026 12:00:00 GMT";
        String feed="<rss><channel>"+
            item("Current story - Example News","Example News",today,"a")+
            item("Current story - A Second Outlet","A Second Outlet",today,"duplicate")+
            item("Old policy story","First Outlet",stale,"stale")+
            item("Future story","First Outlet",future,"future")+
            item("Undated story","First Outlet","","undated")+
            item("Unattributed story","",today,"unattributed")+
            item("Unsafe link","First Outlet",today,"unsafe").replace("news.google.com","news.google.com.example")+
            item("Second story","A Second Outlet",yesterday,"b")+
            item("Recent policy story","A Second Outlet",older,"c")+"</channel></rss>";
        List<NewsFeed.Headline> general=NewsFeed.parse(feed,now,true),topic=NewsFeed.parse(feed,now,false);
        check(general.size()==2,"General headlines skip even four-day-old articles");
        check(topic.size()==3,"Topic includes relevant stories from the last week");
        check(topic.get(0).title.equals("Current story")&&topic.get(0).publisher.equals("Example News"),
            "Attribution is retained and its duplicate suffix removed");
        check(topic.get(0).date("en-IN").equals("9 December"),"Readout publication date");
        check(topic.get(1).title.equals("Second story")&&topic.get(2).url.endsWith("/c"),"Duplicates and unknown links are skipped");
        String filled=feed.replace("</channel>",item("Extra story","Outlet",today,"extra")+"</channel>");
        check(NewsFeed.parse(filled,now,false).size()==3,"At most three spoken headlines");
        check(NewsFeed.parse("<rss><channel/></rss>",now,true).isEmpty(),"Empty feed gives no headlines");
        try{
            NewsFeed.parse("<!DOCTYPE rss [<!ENTITY probe SYSTEM 'file:///tmp/private'>]><rss>&probe;</rss>",now,true);
            throw new AssertionError("DTD accepted");
        }catch(java.io.IOException expected){checks++;}
        check(NewsFeed.feedUrl("telangana electric vehicles","en").contains("telangana+electric+vehicles+when%3A7d"),"Current-topic filter");
        check(NewsFeed.feedUrl("","te").contains("ceid=IN%3Ate"),"Telugu regional edition");
        check(NewsFeed.feedUrl("","hi").contains("ceid=IN%3Ahi"),"Hindi regional edition");
        check(NewsFeed.governmentUrl("electric vehicle order").contains("site%3Agov.in+OR+site%3Anic.in"),"Official government search scope");
        System.out.println(checks+" news, settings and feed checks passed");
        for(String file:files){
            List<NewsFeed.Headline> live=NewsFeed.parse(Files.readString(Path.of(file)),Instant.now(),!file.contains("ev"));
            if(live.isEmpty())throw new AssertionError(file+" had no dated headlines");
            System.out.println(file+" parsed "+live.size()+" recent headlines with publishers");
        }
    }
}
