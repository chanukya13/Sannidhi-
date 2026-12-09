package org.sannidhi.nativeapp;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.*;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

/** Reads attributed, dated headlines. No model fills gaps in a live feed. */
final class NewsFeed {
    private static final String GOOGLE_NEWS="https://news.google.com";
    private static final int MAX_BYTES=512_000, MAX_HEADLINES=3;
    private static final ZoneId INDIA=ZoneId.of("Asia/Kolkata");

    static final class Headline {
        final String title,publisher,url;
        final Instant published;
        Headline(String title,String publisher,String url,Instant published){
            this.title=title;this.publisher=publisher;this.url=url;this.published=published;
        }
        String date(String locale){
            return DateTimeFormatter.ofPattern("d MMMM",Locale.forLanguageTag(locale)).withZone(INDIA).format(published);
        }
    }

    static String feedUrl(String query,String language){return googleUrl(query,language,true);}
    static String searchUrl(String query,String language){return googleUrl(query,language,false);}
    private static String googleUrl(String query,String language,boolean feed){
        String edition="te".equals(language)||"hi".equals(language)?language:"en";
        String locale=edition.equals("en")?"en-IN":edition;
        String path=feed?"/rss":"";
        String parameters="hl="+locale+"&gl=IN&ceid=IN%3A"+edition;
        if(query.isEmpty())return GOOGLE_NEWS+path+"?"+parameters;
        return GOOGLE_NEWS+path+"/search?q="+encode(query+(feed?" when:7d":""))+"&"+parameters;
    }
    static String governmentUrl(String query){
        return "https://www.google.com/search?q="+encode(query+" (site:gov.in OR site:nic.in)");
    }
    private static String encode(String value){
        try{return URLEncoder.encode(value,StandardCharsets.UTF_8.name());}
        catch(UnsupportedEncodingException impossible){throw new IllegalStateException(impossible);}
    }

    static List<Headline> fetch(String query,String language)throws Exception{
        HttpsURLConnection connection=(HttpsURLConnection)new URL(feedUrl(query,language)).openConnection();
        connection.setConnectTimeout(3500);
        connection.setReadTimeout(4300);
        connection.setInstanceFollowRedirects(false);
        connection.setRequestProperty("Accept","application/rss+xml, application/xml");
        try{
            if(connection.getResponseCode()!=200)throw new IOException("News feed unavailable");
            try(InputStream in=connection.getInputStream();ByteArrayOutputStream body=new ByteArrayOutputStream()){
                byte[] buffer=new byte[4096];
                for(int size;(size=in.read(buffer))!=-1;){
                    if(body.size()+size>MAX_BYTES)throw new IOException("News feed too large");
                    body.write(buffer,0,size);
                }
                return parse(new String(body.toByteArray(),StandardCharsets.UTF_8),Instant.now(),query.isEmpty());
            }
        }finally{connection.disconnect();}
    }

    static List<Headline> parse(String xml,Instant now,boolean general)throws Exception{
        if(xml.length()>MAX_BYTES||xml.contains("<!DOCTYPE")||xml.contains("<!ENTITY"))throw new IOException("Invalid news feed");
        DocumentBuilderFactory factory=DocumentBuilderFactory.newInstance();
        factory.setExpandEntityReferences(false);
        var parser=factory.newDocumentBuilder();
        parser.setEntityResolver((publicId,systemId)->{throw new SAXException("External XML is unavailable");});
        Document feed=parser.parse(new InputSource(new StringReader(xml)));
        if(!feed.getDocumentElement().getTagName().equals("rss"))throw new IOException("Invalid news feed");
        NodeList items=feed.getElementsByTagName("item");
        List<Headline> headlines=new ArrayList<>();
        Set<String> seenTitles=new HashSet<>();
        Instant cutoff=now.minus(Duration.ofDays(general?3:7)),latest=now.plus(Duration.ofMinutes(5));
        for(int i=0;i<items.getLength()&&headlines.size()<MAX_HEADLINES;i++){
            Element item=(Element)items.item(i);
            String title=value(item,"title"),publisher=value(item,"source"),url=value(item,"link");
            if(title.isEmpty()||title.length()>280||publisher.isEmpty()||publisher.length()>80||!storyUrl(url))continue;
            Instant published;
            try{published=ZonedDateTime.parse(value(item,"pubDate"),DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();}
            catch(DateTimeException error){continue;}
            if(published.isBefore(cutoff)||published.isAfter(latest))continue;
            String attribution=" - "+publisher;
            if(title.endsWith(attribution))title=title.substring(0,title.length()-attribution.length()).trim();
            String key=VoiceRouter.norm(title);
            if(!key.isEmpty()&&seenTitles.add(key))headlines.add(new Headline(title,publisher,url,published));
        }
        return headlines;
    }
    private static String value(Element item,String name){
        for(Node child=item.getFirstChild();child!=null;child=child.getNextSibling()){
            if(child.getNodeType()==Node.ELEMENT_NODE&&child.getNodeName().equals(name)){
                return child.getTextContent().replaceAll("[\\p{Cntrl}\\s]+"," ").trim();
            }
        }
        return "";
    }
    private static boolean storyUrl(String value){
        try{
            URI url=URI.create(value);
            return "https".equals(url.getScheme())&&"news.google.com".equals(url.getRawAuthority())
                &&url.getPath().startsWith("/rss/articles/")&&value.length()<=2400;
        }catch(IllegalArgumentException|NullPointerException invalid){return false;}
    }
}
