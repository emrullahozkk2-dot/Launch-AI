package com.emo.launchai;
import java.util.*;
import android.os.SystemClock;
import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;

/** Fake UI transport only. The production ScreenNavigator is compiled unchanged against it. */
class Reader {
    static final class Item {AccessibilityNodeInfo node;String label;Rect bounds;Item(String t){label=t;node=new AccessibilityNodeInfo();bounds=new Rect();}Item(String t,Rect b,int w,int h,long epoch){label=t;bounds=b;}}
    interface ActionResult {void done(boolean ok);}
    static final class Prefs {boolean getBoolean(String key,boolean defaultValue){return defaultValue;}}
    static final class Job {final long time;final Runnable action;Job(long t,Runnable r){time=t;action=r;}}
    static final class Handler {final PriorityQueue<Job> queue=new PriorityQueue<>(Comparator.comparingLong(j->j.time));void postDelayed(Runnable r,long delay){queue.add(new Job(SystemClock.now+delay,r));}void drain(){int count=0;while(!queue.isEmpty()){if(++count>300)throw new AssertionError("unbounded navigation");Job job=queue.remove();SystemClock.now=job.time;job.action.run();}}}
    final Handler handler=new Handler();long screenEpoch;boolean observingOcr,foreground=true,changeAfterTap=true,rejectTap,password,clear;
    int touches,gestures,permissionRequests;String last="",status="";List<Item> nativeItems=new ArrayList<>();List<String> visual=new ArrayList<>();
    Prefs prefs(){return new Prefs();}void hidePanel(){}void navigationStatus(String text){status=text;}void speak(String text){last=text;}
    boolean clearPending(){return clear;}boolean openLaunch(){foreground=true;return true;}
    AccessibilityNodeInfo launchRoot(){return foreground?new AccessibilityNodeInfo():null;}
    boolean hasPassword(AccessibilityNodeInfo root,int depth){return password;}
    String screenFingerprint(AccessibilityNodeInfo root){StringBuilder text=new StringBuilder();for(Item item:nativeItems)text.append(item.label);return text.toString();}
    void collect(AccessibilityNodeInfo root,ArrayList<Item> items,AccessibilityNodeInfo ancestor,int depth){items.addAll(nativeItems);}
    String visibleText(AccessibilityNodeInfo root){return screenFingerprint(root);}
    void clickItem(Item item,boolean forceGesture,ActionResult callback){
        if(rejectTap){callback.done(false);return;}touches++;if(forceGesture)gestures++;
        if(changeAfterTap){nativeItems.clear();nativeItems.add(new Item("BMW"));visual.clear();visual.add("BMW");screenEpoch++;}
        callback.done(true);
    }
    void scrollLaunch(String command,ActionResult callback){callback.done(false);}
    void requestScreenCapture(){permissionRequests++;}void rememberOcr(List<Item> items){}
}
