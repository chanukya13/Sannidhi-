package org.sannidhi.nativeapp;
import com.google.mlkit.genai.common.FeatureStatus;
import com.google.mlkit.genai.common.DownloadCallback;
import com.google.mlkit.genai.common.GenAiException;
import com.google.mlkit.genai.prompt.Generation;
import com.google.mlkit.genai.prompt.GenerateContentRequest;
import com.google.mlkit.genai.prompt.GenerateContentResponse;
import com.google.mlkit.genai.prompt.TextPart;
import com.google.mlkit.genai.prompt.java.GenerativeModelFutures;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/** Free on-device Gemini Nano on phones whose Android AICore supports it. */
final class LocalNano {
    private static GenerativeModelFutures client(){return GenerativeModelFutures.from(Generation.INSTANCE.getClient());}
    static int status(){
        try{return client().checkStatus().get(4,TimeUnit.SECONDS);}
        catch(Throwable e){return FeatureStatus.UNAVAILABLE;}
    }
    static String answer(String prompt){
        try{
            GenerativeModelFutures m=client();
            if(m.checkStatus().get(4,TimeUnit.SECONDS)!=FeatureStatus.AVAILABLE)return "";
            GenerateContentRequest.Builder b=new GenerateContentRequest.Builder(new TextPart(prompt));
            b.setTemperature(.25f);b.setMaxOutputTokens(320);
            GenerateContentResponse result=m.generateContent(b.build()).get(12,TimeUnit.SECONDS);
            return result.getCandidates().isEmpty()?"":ConversationRules.clean(result.getCandidates().get(0).getText());
        }catch(Throwable e){return "";}
    }
    static void prepare(Consumer<Integer> callback){
        try{
            GenerativeModelFutures m=client();int status=m.checkStatus().get(5,TimeUnit.SECONDS);
            if(status!=FeatureStatus.DOWNLOADABLE){callback.accept(status);return;}
            callback.accept(FeatureStatus.DOWNLOADING);
            m.download(new DownloadCallback(){
                @Override public void onDownloadStarted(long size){}
                @Override public void onDownloadProgress(long bytes){}
                @Override public void onDownloadCompleted(){callback.accept(FeatureStatus.AVAILABLE);}
                @Override public void onDownloadFailed(GenAiException e){callback.accept(FeatureStatus.UNAVAILABLE);}
            });
        }catch(Throwable e){callback.accept(FeatureStatus.UNAVAILABLE);}
    }
}
