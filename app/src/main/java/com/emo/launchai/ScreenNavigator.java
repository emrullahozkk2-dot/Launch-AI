package com.emo.launchai;

import android.graphics.Rect;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.*;

/** Bounded observe -> match -> act -> verify loop, independent of all cloud providers. */
final class ScreenNavigator {
    final Reader reader;final ScreenOcr ocr=new ScreenOcr();
    private long run,deadline,clickedAt;private int step,scrolls,actions,stale;
    private String[] steps;private String baseline="",clickedLabel="";private Reader.Item clicked;
    private boolean running,checking,gestureTried,advance,opened,captureRequested;
    private List<Reader.Item> choices=Collections.emptyList();private String choicesScreen="";
    ScreenNavigator(Reader r){reader=r;}
    boolean busy(){return running;}
    void cancel(){run++;running=false;checking=false;clicked=null;}
    void close(){cancel();ocr.close();}
    void start(String command){
        cancel();steps=NavigationPolicy.steps(command);step=0;scrolls=0;actions=0;stale=0;opened=false;captureRequested=false;
        for(String s:steps)if(MenuPolicy.blocked(s)){reader.speak("Bu komut araca yazan veya veri silen bir işlem içeriyor. Motor kodlarını silmek için onaylı ‘hata kodlarını sil’ komutunu kullan.");return;}
        running=true;deadline=SystemClock.elapsedRealtime()+45000;reader.hidePanel();reader.navigationStatus("Komut alındı: "+command);poll(run);
        final long id=run;reader.handler.postDelayed(()->{if(running&&id==run)finish("Ekran işlemi zaman aşımına uğradı. Bekleyen dokunmalar iptal edildi.");},45000);
    }
    void ready(){if(running){opened=true;reader.openLaunch();reader.handler.postDelayed(()->poll(run),800);}}
    private void later(long id,long delay){reader.handler.postDelayed(()->poll(id),delay);}
    private void finish(String message){cancel();reader.navigationStatus(message);reader.speak(message);}
    private void next(long id){
        clicked=null;checking=false;scrolls=0;stale=0;
        if(advance)step++;
        if(step>=steps.length){finish(clickedLabel+" seçildi; ekran değişimi doğrulandı.");return;}
        later(id,350);
    }
    private void poll(long id){
        if(!running||id!=run||checking)return;
        if(reader.observingOcr){later(id,150);return;}
        if(SystemClock.elapsedRealtime()>deadline||actions>=10){finish("Menü araması süre veya adım sınırına ulaştı. Son ekranı okuyabilirim; hedefin tam adını söyle.");return;}
        if(reader.clearPending()){finish("Silme onayı açıkken başka bir ekran işlemi yapmıyorum.");return;}
        AccessibilityNodeInfo root=reader.launchRoot();
        if(root==null){
            if(!opened){opened=true;if(!reader.openLaunch()){cancel();return;}}
            later(id,600);return;
        }
        if(reader.hasPassword(root,0)){finish("Parola alanı içeren bu ekranda otomatik dokunmayı durdurdum.");return;}
        String screen=reader.screenFingerprint(root);
        if(clicked!=null){
            if(!screen.equals(baseline)){next(id);return;}
            long elapsed=SystemClock.elapsedRealtime()-clickedAt;
            if(elapsed>1400&&!gestureTried&&clicked.node!=null){
                gestureTried=true;checking=true;reader.clickItem(clicked,true,(ok)->{checking=false;if(!running||id!=run)return;if(!ok){finish("Dokunma Android tarafından tamamlanamadı.");return;}later(id,500);});return;
            }
            if(elapsed>4500){
                // Custom canvas screens can change without changing the accessibility tree.
                if(clicked.node==null){verifyOcr(id);return;}
                finish("Dokunma gönderildi fakat ekran değişimi doğrulanamadı. İşlemi olmuş gibi bildirmiyorum.");return;
            }
            later(id,350);return;
        }
        String command=steps[step],action=VoiceCommands.localAction(command);
        if(action.equals("open_launch")){advance=true;clickedLabel="Launch";next(id);return;}
        ArrayList<Reader.Item> items=new ArrayList<>();reader.collect(root,items,null,0);
        if(select(id,command,items,screen))return;
        if(!reader.prefs().getBoolean("local_screen_ocr",true)){notFound(id,command,items);return;}
        if(android.os.Build.VERSION.SDK_INT<30&&ScreenCaptureService.instance==null){
            if(!captureRequested){captureRequested=true;reader.requestScreenCapture();}
            later(id,1000);return;
        }
        checking=true;long epoch=reader.screenEpoch;long captured=SystemClock.elapsedRealtime();
        ocr.read(reader,(labels,width,height,error)->{
            checking=false;if(!running||id!=run)return;
            AccessibilityNodeInfo current=reader.launchRoot();
            if(current==null||reader.screenEpoch!=epoch||SystemClock.elapsedRealtime()-captured>4000){if(++stale>4){finish("Ekran görüntü okunurken sürekli değişti. Yeni komut için ekranın durulmasını bekliyorum.");return;}later(id,400);return;}
            if(error!=null){finish(error);return;}
            ArrayList<Reader.Item> visual=new ArrayList<>();
            for(ScreenOcr.Label label:labels)visual.add(new Reader.Item(label.text,label.bounds,width,height,epoch));
            reader.rememberOcr(visual);
            if(!select(id,command,visual,screen))notFound(id,command,items);
        });
    }
    private boolean select(long id,String command,List<Reader.Item> items,String screen){
        List<Reader.Item> hits=new ArrayList<>();int ordinal=NavigationPolicy.ordinal(command);
        if(ordinal>=0){
            if(!screen.equals(choicesScreen)||ordinal>=choices.size()){finish("Numaralı seçim için önce menünün adını söyle; aynı ekrandaki eşleşmeleri numaralandırayım.");return true;}
            Reader.Item chosen=choices.get(ordinal);
            for(Reader.Item item:items)if(item.label.equals(chosen.label)&&item.bounds.equals(chosen.bounds))hits.add(item);
        }else for(Reader.Item item:items)if(NavigationPolicy.matches(command,item.label)&&NavigationPolicy.allowed(command,item.label,reader.visibleText(reader.launchRoot())))hits.add(item);
        if(hits.isEmpty())return false;
        if(hits.size()>1){
            choices=new ArrayList<>(hits);choicesScreen=screen;StringBuilder message=new StringBuilder("Birden fazla eşleşme var. ");
            for(int i=0;i<Math.min(hits.size(),8);i++)message.append(i+1).append(" numara ").append(hits.get(i).label).append(". ");
            finish(message.append("Numarasını söyle; örneğin ikinci düğmeye bas.").toString());return true;
        }
        act(id,hits.get(0),screen,true);return true;
    }
    private void act(long id,Reader.Item item,String screen,boolean advanceStep){
        if(!NavigationPolicy.allowed(steps[step],item.label,reader.visibleText(reader.launchRoot()))){finish("Bu düğme araca yazma veya silme onayı olabilir; otomatik basılmadı.");return;}
        checking=true;advance=advanceStep;baseline=screen;clickedLabel=item.label;gestureTried=item.node==null;
        reader.navigationStatus("Hedef bulundu: "+item.label+(item.node==null?" • yerel OCR":" • Android ekran ağacı"));
        reader.clickItem(item,false,ok->{
            checking=false;if(!running||id!=run)return;
            if(!ok){finish("Düğme değişti, gizlendi veya Android dokunmayı reddetti; yeniden ekran kontrolü gerekiyor.");return;}
            clicked=item;clickedAt=SystemClock.elapsedRealtime();actions++;later(id,450);
        });
    }
    private void verifyOcr(long id){
        checking=true;long epoch=reader.screenEpoch;
        ocr.read(reader,(labels,w,h,error)->{
            checking=false;if(!running||id!=run)return;
            if(error!=null||labels.isEmpty()||reader.launchRoot()==null){finish("Dokunma sonrası ekran doğrulanamadı.");return;}
            boolean stillThere=false;for(ScreenOcr.Label label:labels)if(VoiceCommands.fold(label.text).equals(VoiceCommands.fold(clickedLabel)))stillThere=true;
            if(!stillThere){next(id);return;}
            finish("Dokunma tamamlandı; hedef yazısı hâlâ ekranda. Menü geçişi doğrulanamadı.");
        });
    }
    private void notFound(long id,String command,List<Reader.Item> items){
        // Enter the known read-only diagnosis hub to reach a requested brand/system.
        if(!VoiceCommands.localDiagnosis(command))for(Reader.Item item:items)if(VoiceCommands.localLabel(item.label)){
            if(actions==0){act(id,item,reader.screenFingerprint(reader.launchRoot()),false);return;}
        }
        if(scrolls<3){scrolls++;checking=true;reader.scrollLaunch("aşağı kaydır",ok->{checking=false;if(!running||id!=run)return;if(ok)later(id,700);else finish("Hedef bu ekranda bulunamadı: "+NavigationPolicy.target(command)+". Ekrandaki seçenekleri sesli okuyabilirim.");});return;}
        finish("Görünen ekranlarda hedef eşleşmedi: "+NavigationPolicy.target(command)+". Ekran metnini okuyarak tam menü adını belirleyebiliriz.");
    }
}
