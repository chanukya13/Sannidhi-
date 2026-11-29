package org.sannidhi.nativeapp;

import android.Manifest;
import android.app.Activity;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.hardware.camera2.*;
import android.hardware.camera2.params.StreamConfigurationMap;
import android.media.Image;
import android.media.ImageReader;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.util.Size;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;

/** Visible, foreground-only camera capture initiated by an explicit voice
 * command. Show a preview and a three-second countdown; never capture in
 * the background. API 29+ saves to the public Pictures collection. */
public final class VoiceCameraActivity extends Activity {
    private final Handler ui=new Handler(Looper.getMainLooper());
    private HandlerThread thread;private Handler worker;
    private TextureView preview;private TextView status;
    private CameraDevice camera;private CameraCaptureSession session;
    private ImageReader images;private Surface previewSurface;
    private String cameraId,language="te";
    private int sensorOrientation=90;
    private Size previewSize;
    private volatile boolean visible=false,finished=false,capturing=false,opening=false;
    private int generation=0;
    private final Object lock=new Object();
    private String l(String te,String hi,String en){return language.equals("te")?te:language.equals("hi")?hi:en;}
    @Override public void onCreate(Bundle state){
        ThemePalette palette=ThemePalette.of(new LocalData(this).theme());
        if(palette.id.equals("dark"))setTheme(R.style.AppThemeDark);
        super.onCreate(state);
        getWindow().setStatusBarColor(palette.home);getWindow().setNavigationBarColor(palette.home);
        if(palette.lightChrome)getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        language=getIntent().getStringExtra("language");if(language==null)language="te";
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(palette.home);
        status=new TextView(this);status.setTextColor(palette.homeAccent);status.setTextSize(24);status.setGravity(Gravity.CENTER);status.setPadding(12,20,12,20);
        status.setText(l("ఫోటోకి సిద్ధం అవ్వండి","फ़ोटो के लिए तैयार हो जाइए","Get ready for the photo"));
        root.addView(status,new LinearLayout.LayoutParams(-1,-2));
        preview=new TextureView(this);root.addView(preview,new LinearLayout.LayoutParams(-1,0,1));
        Button cancel=new Button(this);cancel.setText(l("ఆపు","रोकें","Cancel"));cancel.setTextSize(20);cancel.setOnClickListener(v->{finished=true;setResult(RESULT_CANCELED);finish();});root.addView(cancel,new LinearLayout.LayoutParams(-1,-2));
        setContentView(root);
        preview.setSurfaceTextureListener(new TextureView.SurfaceTextureListener(){
            @Override public void onSurfaceTextureAvailable(SurfaceTexture t,int w,int h){if(visible)open();}
            @Override public void onSurfaceTextureSizeChanged(SurfaceTexture t,int w,int h){transform();}
            @Override public boolean onSurfaceTextureDestroyed(SurfaceTexture t){closeCamera();return true;}
            @Override public void onSurfaceTextureUpdated(SurfaceTexture t){}
        });
    }
    @Override protected void onResume(){
        super.onResume();visible=true;generation++;
        if(checkSelfPermission(Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED){fail("Camera permission unavailable");return;}
        thread=new HandlerThread("sannidhi-camera");thread.start();worker=new Handler(thread.getLooper());
        if(preview.isAvailable())open();
    }
    private void open(){
        if(!visible||opening||camera!=null||!preview.isAvailable())return;
        opening=true;final int gen=generation;
        try{
            CameraManager manager=getSystemService(CameraManager.class);
            boolean front="front".equals(getIntent().getStringExtra("facing"));
            Integer preferred=front?CameraCharacteristics.LENS_FACING_FRONT:CameraCharacteristics.LENS_FACING_BACK;
            CameraCharacteristics selected=null;
            for(String id:manager.getCameraIdList()){
                CameraCharacteristics c=manager.getCameraCharacteristics(id);
                if(Objects.equals(c.get(CameraCharacteristics.LENS_FACING),preferred)&&c.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)!=null){cameraId=id;selected=c;break;}
            }
            if(selected==null){fail("Requested camera not available");return;}
            Integer orientation=selected.get(CameraCharacteristics.SENSOR_ORIENTATION);if(orientation!=null)sensorOrientation=orientation;
            StreamConfigurationMap map=selected.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP);
            Size jpeg=choose(map.getOutputSizes(ImageFormat.JPEG),2600);
            previewSize=choose(map.getOutputSizes(SurfaceTexture.class),1600);
            if(jpeg==null||previewSize==null){fail("Camera preview unavailable");return;}
            images=ImageReader.newInstance(jpeg.getWidth(),jpeg.getHeight(),ImageFormat.JPEG,2);
            images.setOnImageAvailableListener(reader->{
                try(Image image=reader.acquireNextImage()){
                    if(image==null||!visible||finished||gen!=generation||!capturing)return;
                    ByteBuffer buffer=image.getPlanes()[0].getBuffer();byte[] bytes=new byte[buffer.remaining()];buffer.get(bytes);
                    synchronized(lock){
                        if(!visible||finished||gen!=generation)return;
                        String location=savePhoto(bytes);
                        finished=true;
                        ui.post(()->{if(!isFinishing()){Intent result=new Intent();result.putExtra("photo_location",location);setResult(RESULT_OK,result);finish();}});
                    }
                }catch(Exception e){fail("Photo could not be saved");}
            },worker);
            preview.getSurfaceTexture().setDefaultBufferSize(previewSize.getWidth(),previewSize.getHeight());
            previewSurface=new Surface(preview.getSurfaceTexture());transform();
            manager.openCamera(cameraId,new CameraDevice.StateCallback(){
                @Override public void onOpened(CameraDevice device){
                    if(!visible||finished||gen!=generation){device.close();return;}
                    camera=device;opening=false;startPreview(gen);
                }
                @Override public void onDisconnected(CameraDevice device){device.close();fail("Camera disconnected");}
                @Override public void onError(CameraDevice device,int error){device.close();fail("Camera unavailable");}
            },worker);
        }catch(Exception e){fail("Camera could not open");}
    }
    private static Size choose(Size[] sizes,int limit){
        if(sizes==null||sizes.length==0)return null;
        Size best=null;
        for(Size s:sizes)if(Math.max(s.getWidth(),s.getHeight())<=limit&&(best==null||(long)s.getWidth()*s.getHeight()>(long)best.getWidth()*best.getHeight()))best=s;
        if(best!=null)return best;
        return Arrays.stream(sizes).min(Comparator.comparingLong(x->(long)x.getWidth()*x.getHeight())).orElse(sizes[0]);
    }
    private void transform(){
        if(previewSize==null||preview==null||preview.getWidth()==0||preview.getHeight()==0)return;
        // Camera buffers are landscape on most portrait phones.
        RectF viewRect=new RectF(0,0,preview.getWidth(),preview.getHeight());
        RectF buffer=new RectF(0,0,previewSize.getHeight(),previewSize.getWidth());
        float cx=viewRect.centerX(),cy=viewRect.centerY();
        buffer.offset(cx-buffer.centerX(),cy-buffer.centerY());
        Matrix m=new Matrix();m.setRectToRect(viewRect,buffer,Matrix.ScaleToFit.FILL);
        float scale=Math.max((float)preview.getHeight()/previewSize.getWidth(),(float)preview.getWidth()/previewSize.getHeight());
        m.postScale(scale,scale,cx,cy);
        m.postRotate(sensorOrientation==270?90:-90,cx,cy);
        preview.setTransform(m);
    }
    private void startPreview(int gen){
        try{
            CaptureRequest.Builder req=camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW);req.addTarget(previewSurface);
            req.set(CaptureRequest.CONTROL_MODE,CaptureRequest.CONTROL_MODE_AUTO);
            camera.createCaptureSession(Arrays.asList(previewSurface,images.getSurface()),new CameraCaptureSession.StateCallback(){
                @Override public void onConfigured(CameraCaptureSession configured){
                    if(!visible||finished||gen!=generation){configured.close();return;}
                    session=configured;
                    try{configured.setRepeatingRequest(req.build(),null,worker);ui.post(()->countdown(gen,3));}
                    catch(Exception e){fail("Camera preview failed");}
                }
                @Override public void onConfigureFailed(CameraCaptureSession configured){fail("Camera preview failed");}
            },worker);
        }catch(Exception e){fail("Camera preview failed");}
    }
    private void countdown(int gen,int seconds){
        if(!visible||finished||gen!=generation)return;
        if(seconds>0){status.setText(l("ఫోటో తీస్తున్నా… ","फ़ोटो ले रही हूँ… ","Taking photo… ")+seconds);ui.postDelayed(()->countdown(gen,seconds-1),1000);}
        else{status.setText(l("ఒక్క క్షణం…","एक पल…","Capturing…"));worker.post(()->capture(gen));}
    }
    private void capture(int gen){
        if(!visible||finished||capturing||gen!=generation||camera==null||session==null)return;
        capturing=true;
        try{
            CaptureRequest.Builder still=camera.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE);
            still.addTarget(images.getSurface());still.set(CaptureRequest.CONTROL_MODE,CaptureRequest.CONTROL_MODE_AUTO);
            still.set(CaptureRequest.JPEG_ORIENTATION,sensorOrientation);
            session.capture(still.build(),new CameraCaptureSession.CaptureCallback(){
                @Override public void onCaptureFailed(CameraCaptureSession s,CaptureRequest r,CaptureFailure f){fail("Photo capture failed");}
            },worker);
            ui.postDelayed(()->{if(visible&&!finished&&capturing&&gen==generation)fail("Camera timed out");},10000);
        }catch(Exception e){fail("Photo capture failed");}
    }
    private String savePhoto(byte[] bytes)throws IOException{
        String name="Sannidhi-"+System.currentTimeMillis()+".jpg";
        if(Build.VERSION.SDK_INT>=29){
            ContentValues values=new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME,name);values.put(MediaStore.Images.Media.MIME_TYPE,"image/jpeg");
            values.put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/Sannidhi");values.put(MediaStore.Images.Media.IS_PENDING,1);
            Uri uri=getContentResolver().insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values);
            if(uri==null)throw new IOException("MediaStore unavailable");
            try{
                try(OutputStream out=getContentResolver().openOutputStream(uri)){if(out==null)throw new IOException("No output stream");out.write(bytes);}
                ContentValues complete=new ContentValues();complete.put(MediaStore.Images.Media.IS_PENDING,0);getContentResolver().update(uri,complete,null,null);
                return "gallery";
            }catch(Exception e){getContentResolver().delete(uri,null,null);throw new IOException(e);}
        }
        File dir=new File(getFilesDir(),"photos");if(!dir.exists()&&!dir.mkdirs())throw new IOException("No photo directory");
        File f=new File(dir,name);try(OutputStream out=new FileOutputStream(f)){out.write(bytes);}return "private";
    }
    private void fail(String reason){
        if(finished)return;finished=true;
        ui.post(()->{if(!isFinishing()){setResult(RESULT_CANCELED,new Intent().putExtra("photo_error",reason));finish();}});
    }
    private void closeCamera(){
        opening=false;
        try{if(session!=null)session.close();}catch(Exception ignored){}session=null;
        try{if(camera!=null)camera.close();}catch(Exception ignored){}camera=null;
        try{if(images!=null)images.close();}catch(Exception ignored){}images=null;
        try{if(previewSurface!=null)previewSurface.release();}catch(Exception ignored){}previewSurface=null;
    }
    @Override protected void onPause(){
        super.onPause();synchronized(lock){visible=false;generation++;}
        ui.removeCallbacksAndMessages(null);closeCamera();
        if(thread!=null){thread.quitSafely();thread=null;worker=null;}
        if(!finished){finished=true;setResult(RESULT_CANCELED);finish();}
    }
}
