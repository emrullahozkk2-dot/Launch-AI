package com.emo.launchai;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.hardware.display.*;
import android.media.*;
import android.media.projection.*;
import android.os.*;
import android.util.DisplayMetrics;
import android.view.WindowManager;

/** Android 10 visual fallback. Capture is local, on demand, and visibly stoppable. */
public final class ScreenCaptureService extends Service {
    interface Callback {void done(Bitmap image,String error);}
    static volatile ScreenCaptureService instance;
    private MediaProjection projection;private VirtualDisplay display;private ImageReader images;
    private HandlerThread thread;private Handler worker;private final Handler main=new Handler(Looper.getMainLooper());
    private Callback pending;private Image latest;private int width,height;private boolean closing;
    @Override public IBinder onBind(Intent intent){return null;}
    @Override public int onStartCommand(Intent intent,int flags,int id){
        if(intent==null||"stop".equals(intent.getAction())){stopSelf();return START_NOT_STICKY;}
        if(projection!=null)return START_NOT_STICKY;
        NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
        nm.createNotificationChannel(new NotificationChannel("screen-control","Cudi ekran kontrolü",NotificationManager.IMPORTANCE_LOW));
        PendingIntent stop=PendingIntent.getService(this,91,new Intent(this,ScreenCaptureService.class).setAction("stop"),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        Notification notification=new Notification.Builder(this,"screen-control").setSmallIcon(android.R.drawable.ic_menu_view).setContentTitle("Cudi ekran kontrolü açık").setContentText("Yalnızca Launch ekranı yerelde okunur. Durdurmak için dokun.").setOngoing(true).setContentIntent(stop).addAction(new Notification.Action.Builder(null,"Durdur",stop).build()).build();
        if(Build.VERSION.SDK_INT>=29)startForeground(91,notification,android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);else startForeground(91,notification);
        try{
            Intent token=intent.getParcelableExtra("token");if(token==null)throw new IllegalStateException();
            thread=new HandlerThread("cudi-screen");thread.start();worker=new Handler(thread.getLooper());
            projection=((MediaProjectionManager)getSystemService(MEDIA_PROJECTION_SERVICE)).getMediaProjection(Activity.RESULT_OK,token);
            projection.registerCallback(new MediaProjection.Callback(){@Override public void onStop(){main.post(()->stopSelf());}},main);
            DisplayMetrics metrics=metrics();width=metrics.widthPixels;height=metrics.heightPixels;
            images=ImageReader.newInstance(width,height,PixelFormat.RGBA_8888,3);
            images.setOnImageAvailableListener(reader->{
                try{Image image=reader.acquireLatestImage();if(image==null)return;if(latest!=null)latest.close();latest=image;deliver();}
                catch(Exception e){failPending("Ekran görüntüsü okunamadı.");}
            },worker);
            display=projection.createVirtualDisplay("Cudi local OCR",width,height,metrics.densityDpi,DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,images.getSurface(),null,worker);
            instance=this;Providers.prefs(this).edit().putString("screen_capture_status","Android ekran paylaşımı açık; görüntüler yerelde işlenir.").apply();
            Reader r=Reader.instance;if(r!=null)r.screenCaptureReady();
        }catch(Exception e){Providers.prefs(this).edit().putString("screen_capture_status","Ekran paylaşımı başlatılamadı: "+e.getClass().getSimpleName()).apply();stopSelf();}
        return START_NOT_STICKY;
    }
    private DisplayMetrics metrics(){DisplayMetrics m=new DisplayMetrics();((WindowManager)getSystemService(WINDOW_SERVICE)).getDefaultDisplay().getRealMetrics(m);return m;}
    private void failPending(String error){Callback callback=pending;pending=null;if(callback!=null)main.post(()->callback.done(null,error));}
    private void deliver(){
        if(latest==null||pending==null)return;
        DisplayMetrics current=metrics();
        if(current.widthPixels!=width||current.heightPixels!=height){failPending("Ekran yönü değişti. Ekran izleme iznini yeniden başlat.");return;}
        try{
            Image.Plane plane=latest.getPlanes()[0];int stride=plane.getPixelStride(),padding=plane.getRowStride()-stride*width;
            Bitmap padded=Bitmap.createBitmap(width+padding/stride,height,Bitmap.Config.ARGB_8888);java.nio.ByteBuffer pixels=plane.getBuffer().duplicate();pixels.rewind();padded.copyPixelsFromBuffer(pixels);
            Bitmap bitmap=Bitmap.createBitmap(padded,0,0,width,height);if(bitmap!=padded)padded.recycle();Callback callback=pending;pending=null;main.post(()->callback.done(bitmap,null));
        }catch(Exception e){failPending("Ekran görüntüsü çözülemedi.");}
    }
    void capture(Callback callback){
        if(worker==null||closing){callback.done(null,"Ekran paylaşımı kapalı.");return;}
        worker.post(()->{
            if(pending!=null){main.post(()->callback.done(null,"Önceki ekran görüntüsü bekleniyor."));return;}
            pending=callback;
            // A static screen may not produce another frame. Retain the newest Image (no bitmap copies while idle).
            worker.postDelayed(()->{if(pending==callback)deliver();},120);
            worker.postDelayed(()->{if(pending==callback)failPending("Ekran görüntüsü zaman aşımına uğradı.");},2500);
        });
    }
    @Override public void onDestroy(){
        closing=true;instance=null;
        if(worker!=null){worker.post(()->{failPending("Ekran paylaşımı durduruldu.");if(display!=null)display.release();if(latest!=null)latest.close();if(images!=null)images.close();if(projection!=null)projection.stop();thread.quitSafely();});}
        Providers.prefs(this).edit().putString("screen_capture_status","Ekran paylaşımı kapalı.").apply();super.onDestroy();
    }
}
