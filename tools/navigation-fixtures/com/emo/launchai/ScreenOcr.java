package com.emo.launchai;
import java.util.*;
import android.graphics.Rect;
final class ScreenOcr {
    static final class Label {final String text;final Rect bounds=new Rect();Label(String t){text=t;}}
    interface Callback {void done(List<Label> labels,int w,int h,String error);}
    void read(Reader reader,Callback callback){List<Label> labels=new ArrayList<>();for(String text:reader.visual)labels.add(new Label(text));callback.done(labels,800,600,null);}
    void close(){}
}
