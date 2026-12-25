package com.emo.launchai;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import java.util.ArrayList;
import java.util.Locale;

final class LaunchTarget {
    static boolean recognized(String pkg,String label){
        if(pkg==null||pkg.isEmpty())return false;
        String p=pkg.toLowerCase(Locale.ROOT);
        String n=label==null?"":label.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]","");
        return p.equals("com.cnlaunch")||p.startsWith("com.cnlaunch.")||n.contains("x431")||n.equals("launch")||n.startsWith("launchx431")||n.startsWith("launchpro")||n.startsWith("launchdiagnos");
    }
    static String selected(Context c){return Providers.prefs(c).getString("launch_pkg","");}
    static ArrayList<ResolveInfo> candidates(Context c){
        PackageManager pm=c.getPackageManager();Intent q=new Intent(Intent.ACTION_MAIN);q.addCategory(Intent.CATEGORY_LAUNCHER);
        ArrayList<ResolveInfo> result=new ArrayList<>();
        for(ResolveInfo a:pm.queryIntentActivities(q,0)){
            String pkg=a.activityInfo.packageName;
            if(pkg.equals(c.getPackageName()))continue;
            if(recognized(pkg,String.valueOf(a.loadLabel(pm))))result.add(a);
        }
        return result;
    }
    static boolean allowed(Context c,String pkg){
        if(pkg==null||pkg.isEmpty()||pkg.equals(c.getPackageName()))return false;
        String selected=selected(c);
        if(!selected.isEmpty())return selected.equals(pkg);
        for(ResolveInfo a:candidates(c))if(a.activityInfo.packageName.equals(pkg))return true;
        return false;
    }
    static boolean open(Context c,ResolveInfo a){
        if(a==null||!recognized(a.activityInfo.packageName,String.valueOf(a.loadLabel(c.getPackageManager()))))return false;
        Intent launch=new Intent(Intent.ACTION_MAIN);launch.addCategory(Intent.CATEGORY_LAUNCHER);
        launch.setClassName(a.activityInfo.packageName,a.activityInfo.name);launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try{c.startActivity(launch);Providers.prefs(c).edit().putString("launch_pkg",a.activityInfo.packageName).apply();return true;}catch(Exception e){return false;}
    }
}
