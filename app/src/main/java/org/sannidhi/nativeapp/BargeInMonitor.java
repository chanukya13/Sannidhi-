package org.sannidhi.nativeapp;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.media.audiofx.AcousticEchoCanceler;
import android.media.audiofx.NoiseSuppressor;

/**
 * Best-effort interruption detector. Active only while TTS is playing in the
 * visible app. Echo cancellation is mandatory for this mode; without it use
 * tap-to-interrupt. Audio samples are never saved or sent anywhere.
 */
final class BargeInMonitor {
    private volatile boolean running;
    private AudioRecord recorder;
    private Thread worker;
    synchronized boolean start(Runnable interrupted){
        if(running||(worker!=null&&worker.isAlive())||!AcousticEchoCanceler.isAvailable())return false;
        int size=AudioRecord.getMinBufferSize(16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
        if(size<=0)return false;
        AcousticEchoCanceler echo=null;NoiseSuppressor noise=null;
        try{
            recorder=new AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION,16000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(size,3200));
            if(recorder.getState()!=AudioRecord.STATE_INITIALIZED)throw new IllegalStateException();
            echo=AcousticEchoCanceler.create(recorder.getAudioSessionId());
            if(echo==null||echo.setEnabled(true)!=0||!echo.getEnabled())throw new IllegalStateException();
            if(NoiseSuppressor.isAvailable()){noise=NoiseSuppressor.create(recorder.getAudioSessionId());if(noise!=null)noise.setEnabled(true);}
            recorder.startRecording();
            running=true;
            final AudioRecord input=recorder;
            final AcousticEchoCanceler aec=echo;final NoiseSuppressor ns=noise;
            worker=new Thread(()->{
                short[] frame=new short[320];int frames=0,streak=0;
                double floor=400.0;
                try{
                    while(running){
                        int n=input.read(frame,0,frame.length);
                        if(n<=0)break;
                        double energy=0;for(int i=0;i<n;i++){double x=frame[i];energy+=x*x;}
                        double rms=Math.sqrt(energy/n);frames++;
                        if(frames<=22){floor=.9*floor+.1*rms;continue;}
                        double threshold=Math.max(1200.0,floor*3.2);
                        if(rms>threshold)streak++;else{streak=0;floor=.98*floor+.02*Math.min(rms,threshold);}
                        if(streak>=9&&running){running=false;interrupted.run();break;}
                    }
                }catch(Exception ignored){}
                finally{
                    try{input.stop();}catch(Exception ignored){}
                    if(ns!=null)try{ns.release();}catch(Exception ignored){}
                    try{aec.release();input.release();}catch(Exception ignored){}
                }
            },"sannidhi-barge-in");worker.start();return true;
        }catch(Exception e){
            running=false;if(noise!=null)try{noise.release();}catch(Exception ignored){}if(echo!=null)try{echo.release();}catch(Exception ignored){}
            if(recorder!=null)try{recorder.release();}catch(Exception ignored){}recorder=null;return false;
        }
    }
    synchronized void stop(){
        running=false;AudioRecord r=recorder;recorder=null;
        if(r!=null)try{r.stop();}catch(Exception ignored){}
        Thread t=worker;
        if(t!=null&&t!=Thread.currentThread())try{t.join(200);}catch(InterruptedException ignored){}
        if(t==null||!t.isAlive())worker=null;
    }
}
