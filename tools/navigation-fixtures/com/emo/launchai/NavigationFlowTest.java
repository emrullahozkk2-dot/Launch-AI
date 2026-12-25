package com.emo.launchai;
import android.os.SystemClock;

public class NavigationFlowTest {
    static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
    static Reader reader(){SystemClock.now=0;ScreenCaptureService.instance=new ScreenCaptureService();return new Reader();}
    public static void main(String[] args){
        Reader nativeUi=reader();nativeUi.nativeItems.add(new Reader.Item("Local Diagnosis"));ScreenNavigator nav=new ScreenNavigator(nativeUi);nav.start("yerel tanılamaya gir");nativeUi.handler.drain();check(nativeUi.touches==1&&!nav.busy()&&nativeUi.last.contains("doğrulandı"),"reported menu command must tap and verify without an API");
        Reader stuck=reader();stuck.nativeItems.add(new Reader.Item("Local Diagnosis"));stuck.changeAfterTap=false;nav=new ScreenNavigator(stuck);nav.start("yerel tanılamaya gir");stuck.handler.drain();check(stuck.touches==2&&stuck.gestures==1&&!nav.busy()&&stuck.last.contains("doğrulanamadı"),"one gesture fallback and no false success");
        Reader canvas=reader();canvas.visual.add("Yerel Tanılama");nav=new ScreenNavigator(canvas);nav.start("yerel tanılamaya gir");canvas.handler.drain();check(canvas.touches==1&&canvas.last.contains("doğrulandı"),"Android 10 OCR target executes a real tap");
        Reader duplicate=reader();duplicate.nativeItems.add(new Reader.Item("BMW"));duplicate.nativeItems.add(new Reader.Item("BMW"));nav=new ScreenNavigator(duplicate);nav.start("BMW seç");duplicate.handler.drain();check(duplicate.touches==0&&duplicate.last.contains("Birden fazla"),"ambiguous targets require disambiguation");
        Reader cancel=reader();cancel.nativeItems.add(new Reader.Item("Local Diagnosis"));cancel.changeAfterTap=false;nav=new ScreenNavigator(cancel);nav.start("yerel tanılamaya gir");nav.cancel();cancel.handler.drain();check(cancel.touches==1&&!nav.busy(),"cancel prevents delayed fallback taps");
        Reader stale=reader();stale.nativeItems.add(new Reader.Item("BMW"));stale.rejectTap=true;nav=new ScreenNavigator(stale);nav.start("BMW seç");stale.handler.drain();check(stale.touches==0&&!nav.busy(),"stale target never taps");
        Reader permission=reader();ScreenCaptureService.instance=null;nav=new ScreenNavigator(permission);nav.start("yerel tanılamaya gir");permission.handler.drain();check(permission.permissionRequests==1&&permission.touches==0&&!nav.busy(),"capture consent is requested once and never bypassed");
        Reader protectedUi=reader();protectedUi.nativeItems.add(new Reader.Item("Local Diagnosis"));protectedUi.password=true;nav=new ScreenNavigator(protectedUi);nav.start("yerel tanılamaya gir");protectedUi.handler.drain();check(protectedUi.touches==0,"password screen never tapped");
        Reader erase=reader();erase.nativeItems.add(new Reader.Item("Clear codes"));nav=new ScreenNavigator(erase);nav.start("hata kodlarını sil");erase.handler.drain();check(erase.touches==0&&!nav.busy(),"generic navigator cannot clear vehicle codes");
        System.out.println("PASS: native/OCR navigation, verified transitions, fallback bound, ambiguity, cancellation, stale UI and Android 10 consent");
    }
}
