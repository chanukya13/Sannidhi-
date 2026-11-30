package org.sannidhi.nativeapp;

import android.content.Context;
import android.os.Build;
import com.google.mediapipe.tasks.genai.llminference.LlmInference;
import com.google.mlkit.genai.common.FeatureStatus;
import java.io.*;
import java.net.*;
import java.security.MessageDigest;
import java.util.concurrent.*;
import java.util.function.Consumer;

/** Keyless on-device assistant. Prefer device Nano, otherwise install one
 * fixed, verified open model. No conversation leaves the phone. */
final class DefaultAssistant {
    private static final String MODEL_URL="https://huggingface.co/litert-community/Qwen2.5-0.5B-Instruct/resolve/main/Qwen2.5-0.5B-Instruct_multi-prefill-seq_q8_ekv1280.task";
    private static final String SHA256="e608953f169aeb1bd7b9155fec2559825e08453fc209b84eda3a781ed0452fd2";
    private static final long MAX_BYTES=560_000_000L, MIN_BYTES=530_000_000L;
    private static final ScheduledExecutorService DOWNLOAD=Executors.newSingleThreadScheduledExecutor();
    private static volatile int nano=-1, progress=-1;
    private static volatile boolean installing=false,failed=false;
    private static volatile int setupAttempt=0;
    private static final java.util.concurrent.atomic.AtomicBoolean busy=new java.util.concurrent.atomic.AtomicBoolean();
    private static LlmInference engine;
    private static File file(Context c){return new File(c.getFilesDir(),"sannidhi-qwen25-05b.task");}
    static void probe(){nano=LocalNano.status();}
    static boolean ready(Context c){return nano==FeatureStatus.AVAILABLE||file(c).length()>=MIN_BYTES;}
    static boolean installing(){return installing;}
    static boolean failed(){return failed;}
    static boolean compatible(){return Build.SUPPORTED_64_BIT_ABIS.length>0;}
    static int progress(){return progress;}
    static String name(Context c){return nano==FeatureStatus.AVAILABLE?"Gemini Nano":file(c).length()>=MIN_BYTES?"Qwen 2.5 · 0.5B":"On-device AI";}
    static synchronized void prepare(Context c,Consumer<Integer> callback){
        if(installing)return;
        installing=true;failed=false;progress=0;final int attempt=++setupAttempt;
        Context app=c.getApplicationContext();
        DOWNLOAD.execute(()->{
            try{
                probe();
                if(nano==FeatureStatus.AVAILABLE){finish(true,callback);return;}
                if(nano==FeatureStatus.DOWNLOADABLE||nano==FeatureStatus.DOWNLOADING){
                    // AICore owns its model. Poll as well as listening for
                    // completion: a pre-existing download may have no callback.
                    if(nano==FeatureStatus.DOWNLOADABLE)LocalNano.prepare(state->{
                        if(attempt==setupAttempt&&installing)nano=state;
                    });
                    pollNano(app,callback,attempt,0);return;
                }
                if(file(app).length()>=MIN_BYTES){finish(true,callback);return;}
                download(app,callback);
            }catch(Throwable e){finish(false,callback);}
        });
    }
    private static void pollNano(Context app,Consumer<Integer> callback,int attempt,int checks){
        if(!installing||setupAttempt!=attempt)return;
        nano=LocalNano.status();
        if(nano==FeatureStatus.AVAILABLE){finish(true,callback);return;}
        if(nano==FeatureStatus.UNAVAILABLE||checks>=60||(checks>=3&&nano==FeatureStatus.DOWNLOADABLE)){
            // If system provisioning stalls, use the same keyless fallback
            // that the user approved rather than leaving setup stuck.
            if(file(app).length()>=MIN_BYTES)finish(true,callback);else download(app,callback);
            return;
        }
        progress=Math.min(95,checks);
        DOWNLOAD.schedule(()->pollNano(app,callback,attempt,checks+1),10,TimeUnit.SECONDS);
    }
    private static void finish(boolean ok,Consumer<Integer> callback){
        failed=!ok;progress=ok?100:-1;installing=false;
        if(callback!=null)callback.accept(progress);
    }
    private static void download(Context app,Consumer<Integer> callback){
        File target=file(app),part=new File(app.getFilesDir(),"sannidhi-model.part");
        HttpURLConnection conn=null;
        try{
            if(!compatible()||app.getFilesDir().getUsableSpace()<MAX_BYTES+100_000_000L)throw new IOException("Storage or architecture unavailable");
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            conn=(HttpURLConnection)new URL(MODEL_URL).openConnection();
            conn.setConnectTimeout(20000);conn.setReadTimeout(30000);conn.setInstanceFollowRedirects(true);
            if(conn.getResponseCode()!=200)throw new IOException("Model download unavailable");
            long total=conn.getContentLengthLong(),n=0;
            if(total>MAX_BYTES)throw new IOException("Invalid size");
            try(InputStream in=new BufferedInputStream(conn.getInputStream());OutputStream out=new BufferedOutputStream(new FileOutputStream(part))){
                byte[] buffer=new byte[65536];int count;
                while((count=in.read(buffer))!=-1){
                    n+=count;if(n>MAX_BYTES)throw new IOException("Model too large");
                    digest.update(buffer,0,count);out.write(buffer,0,count);
                    progress=(int)Math.min(99,100*n/(total>0?total:MAX_BYTES));
                }
            }
            StringBuilder h=new StringBuilder();for(byte b:digest.digest())h.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
            if(n<MIN_BYTES||!SHA256.equals(h.toString()))throw new IOException("Model checksum mismatch");
            if(!part.renameTo(target))throw new IOException("Could not install model");
            finish(true,callback);
        }catch(Throwable e){part.delete();finish(false,callback);}
        finally{if(conn!=null)conn.disconnect();}
    }
    static String generate(Context context,String prompt){
        if(!busy.compareAndSet(false,true))return "";
        try{
            if(nano==-1)probe();
            if(nano==FeatureStatus.AVAILABLE){
                String answer=LocalNano.answer(prompt);
                if(!answer.isEmpty())return answer;
            }
            if(file(context).length()<MIN_BYTES)return "";
            if(engine==null){
                LlmInference.LlmInferenceOptions options=LlmInference.LlmInferenceOptions.builder()
                    .setModelPath(file(context).getAbsolutePath()).setMaxTokens(1280).build();
                engine=LlmInference.createFromOptions(context.getApplicationContext(),options);
            }
            // The task bundle contains the tokenizer and chat template.
            return ConversationRules.clean(engine.generateResponse(prompt).replace("<|im_end|>","").replace("<|endoftext|>",""));
        }catch(Throwable e){
            try{if(engine!=null)engine.close();}catch(Throwable ignored){}
            engine=null;failed=true;return "";
        }finally{busy.set(false);}
    }
}
