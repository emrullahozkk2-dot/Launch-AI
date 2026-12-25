package com.emo.launchai;

import android.graphics.*;
import android.os.Build;
import android.accessibilityservice.AccessibilityService;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.*;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import java.util.*;

/** Bundled Latin OCR: works offline and never sends screenshots to an AI provider. */
final class ScreenOcr {
    static final class Label {final String text;final Rect bounds;Label(String t,Rect b){text=t;bounds=new Rect(b);}}
    interface Callback {void done(List<Label> labels,int width,int height,String error);}
    private final TextRecognizer recognizer=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
    private boolean closed;
    void read(Reader reader,Callback callback){
        ScreenCaptureService.Callback image=(bitmap,error)->{
            if(bitmap==null){callback.done(Collections.emptyList(),0,0,error);return;}
            if(closed){bitmap.recycle();callback.done(Collections.emptyList(),0,0,"Ekran yazı tanıma kapatıldı.");return;}
            int width=bitmap.getWidth(),height=bitmap.getHeight();
            try{recognizer.process(InputImage.fromBitmap(bitmap,0)).addOnSuccessListener(text->{
                List<Label> labels=new ArrayList<>();
                for(Text.TextBlock block:text.getTextBlocks()){
                    boolean equivalent=false;String joined=block.getText().replace('\n',' ');
                    for(Text.Line line:block.getLines())if(line.getBoundingBox()!=null&&!line.getText().trim().isEmpty()){
                        labels.add(new Label(line.getText(),line.getBoundingBox()));
                        if(NavigationPolicy.key(line.getText()).equals(NavigationPolicy.key(joined)))equivalent=true;
                    }
                    if(block.getLines().size()>1&&!equivalent&&block.getBoundingBox()!=null)labels.add(new Label(joined,block.getBoundingBox()));
                }
                bitmap.recycle();callback.done(labels,width,height,null);
            }).addOnFailureListener(e->{bitmap.recycle();callback.done(Collections.emptyList(),width,height,"Yerel ekran yazı tanıma başarısız.");});}catch(Exception e){bitmap.recycle();callback.done(Collections.emptyList(),width,height,"Yerel ekran yazı tanıma başlatılamadı.");}
        };
        if(Build.VERSION.SDK_INT>=30)screenshot(reader,image);
        else {ScreenCaptureService service=ScreenCaptureService.instance;if(service==null)image.done(null,"Android 10 ekran izleme izni gerekiyor.");else service.capture(image);}
    }
    @android.annotation.TargetApi(30)
    private void screenshot(Reader reader,ScreenCaptureService.Callback callback){
        try{reader.takeScreenshot(android.view.Display.DEFAULT_DISPLAY,reader.getMainExecutor(),new AccessibilityService.TakeScreenshotCallback(){
            public void onSuccess(AccessibilityService.ScreenshotResult result){
                android.hardware.HardwareBuffer buffer=result.getHardwareBuffer();Bitmap copy=null;
                try{Bitmap hw=Bitmap.wrapHardwareBuffer(buffer,result.getColorSpace());if(hw!=null){copy=hw.copy(Bitmap.Config.ARGB_8888,false);hw.recycle();}}catch(Exception ignored){}finally{buffer.close();}
                callback.done(copy,copy==null?"Ekran görüntüsü çözülemedi.":null);
            }
            public void onFailure(int code){callback.done(null,"Android ekran görüntüsüne izin vermedi ("+code+").");}
        });}catch(Exception e){callback.done(null,"Ekran görüntüsü alınamadı.");}
    }
    void close(){closed=true;recognizer.close();}
}
