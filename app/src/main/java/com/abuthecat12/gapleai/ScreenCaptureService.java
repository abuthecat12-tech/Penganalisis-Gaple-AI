package com.abuthecat12.gapleai;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.hardware.display.*;
import android.media.*;
import android.media.projection.*;
import android.os.*;
import android.util.DisplayMetrics;
import java.io.*;
import java.nio.ByteBuffer;

public class ScreenCaptureService extends Service {
    public static final String ACTION_START="com.abuthecat12.gapleai.START_CAPTURE";
    public static final String ACTION_STOP="com.abuthecat12.gapleai.STOP_CAPTURE";
    public static final String EXTRA_RESULT="resultCode";
    public static final String EXTRA_DATA="resultData";
    private MediaProjection projection;
    private VirtualDisplay display;
    private ImageReader reader;
    private Handler handler;
    private long lastFrame;

    @Override public void onCreate(){super.onCreate();handler= new Handler(Looper.getMainLooper());}
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent==null)return START_NOT_STICKY;
        if(ACTION_STOP.equals(intent.getAction())){stopSelf();return START_NOT_STICKY;}
        if(ACTION_START.equals(intent.getAction())){
            createChannel();
            Notification n=new Notification.Builder(this,"gaple_capture")
                .setContentTitle("Penganalisis Gaple AI")
                .setContentText("Berbagi layar aktif — ketuk untuk kembali ke aplikasi")
                .setSmallIcon(android.R.drawable.ic_menu_view)
                .setOngoing(true).build();
            if(Build.VERSION.SDK_INT>=29)startForeground(7,n,android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
            else startForeground(7,n);
            int code=intent.getIntExtra(EXTRA_RESULT,Activity.RESULT_CANCELED);
            Intent data=(Intent)intent.getParcelableExtra(EXTRA_DATA);
            if(data==null||code!=Activity.RESULT_OK){stopSelf();return START_NOT_STICKY;}
            try{
                MediaProjectionManager mgr=(MediaProjectionManager)getSystemService(MEDIA_PROJECTION_SERVICE);
                projection=mgr.getMediaProjection(code,data);
                projection.registerCallback(new MediaProjection.Callback(){@Override public void onStop(){stopSelf();}},handler);
                DisplayMetrics dm=getResources().getDisplayMetrics();
                int w=dm.widthPixels,h=dm.heightPixels,d=dm.densityDpi;
                reader=ImageReader.newInstance(w,h,PixelFormat.RGBA_8888,2);
                reader.setOnImageAvailableListener(this::onImage,handler);
                display=projection.createVirtualDisplay("GapleScreen",w,h,d,DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader.getSurface(),null,handler);
                MainActivity.notifyScreenState(true);
            }catch(Exception e){stopSelf();}
        }
        return START_NOT_STICKY;
    }
    private void onImage(ImageReader src){
        Image image=null;
        try{
            image=src.acquireLatestImage();if(image==null)return;
            long now=System.currentTimeMillis();if(now-lastFrame<8000)return;lastFrame=now;
            Image.Plane p=image.getPlanes()[0];ByteBuffer b=p.getBuffer();
            int w=image.getWidth(),h=image.getHeight(),pixel=p.getPixelStride(),row=p.getRowStride();
            Bitmap padded=Bitmap.createBitmap(row/pixel,h,Bitmap.Config.ARGB_8888);
            padded.copyPixelsFromBuffer(b);
            Bitmap cropped=Bitmap.createBitmap(padded,0,0,w,h);
            Bitmap scaled=Bitmap.createScaledBitmap(cropped,Math.min(w,1280),Math.round(h*(Math.min(w,1280)/(float)w)),true);
            ByteArrayOutputStream out=new ByteArrayOutputStream();scaled.compress(Bitmap.CompressFormat.JPEG,72,out);
            MainActivity.sendScreenFrame(android.util.Base64.encodeToString(out.toByteArray(),android.util.Base64.NO_WRAP));
            padded.recycle();cropped.recycle();scaled.recycle();
        }catch(Exception ignored){}finally{if(image!=null)image.close();}
    }
    private void createChannel(){if(Build.VERSION.SDK_INT>=26){NotificationChannel c=new NotificationChannel("gaple_capture","Berbagi layar Gaple",NotificationManager.IMPORTANCE_LOW);getSystemService(NotificationManager.class).createNotificationChannel(c);}}
    @Override public void onDestroy(){MainActivity.notifyScreenState(false);if(display!=null)display.release();if(reader!=null)reader.close();if(projection!=null)projection.stop();stopService(new Intent(this,AssistantOverlayService.class));stopForeground(true);super.onDestroy();}
    @Override public android.os.IBinder onBind(Intent i){return null;}
}