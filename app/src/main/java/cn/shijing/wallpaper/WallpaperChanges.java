package cn.shijing.wallpaper;

import android.app.WallpaperManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.net.Uri;
import java.io.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

final class WallpaperChanges {
    private static final DateTimeFormatter STAMP=DateTimeFormatter.ofPattern("MM-dd HH:mm",Locale.CHINA);
    private static String record(Context c,String origin,String message){
        Schedule.prefs(c).edit().putString("wallStatus",LocalDateTime.now().format(STAMP)
                +" · "+origin+" · "+message).apply();
        return message;
    }

    static synchronized String manual(Context c,Uri uri,int target){
        return apply(c,uri,target,"手动");
    }
    static synchronized String afterSave(Context c,Uri uri){
        int target=Schedule.prefs(c).getInt("afterTarget",0);
        return target==0?"":apply(c,uri,target,"新图");
    }
    static synchronized void rotate(Context c,long slot){
        SharedPreferences prefs=Schedule.prefs(c);
        List<Uri> items;
        try{items=Album.list(c);}
        catch(RuntimeException ex){record(c,"轮播","无法读取画廊");return;}
        int target=prefs.getInt("rotationTarget",0);
        if(target==0||!WallpaperPolicy.valid(target)||prefs.getLong("rotationDue",0)!=slot)return;
        if(items.isEmpty()){record(c,"轮播","画廊暂无壁纸，本次跳过");return;}
        if(target==3&&prefs.getBoolean("rotationSeparate",false)){
            WallpaperPolicy.Pair<Uri> pair=WallpaperPolicy.randomPair(items,
                    Uri.parse(prefs.getString("lastWallpaper.1","")),
                    Uri.parse(prefs.getString("lastWallpaper.2","")),new Random());
            if(pair.home.equals(pair.lock)){
                apply(c,pair.home,3,"轮播 · 仅一张图");
                return;
            }
            String home=setImage(c,pair.home,1);
            // The first system write can take time. Respect a change of plan before the second.
            if(prefs.getInt("rotationTarget",0)!=3||!prefs.getBoolean("rotationSeparate",false)
                    ||prefs.getLong("rotationDue",0)!=slot){
                record(c,"轮播",home+"，计划已变更，已跳过锁屏");
                return;
            }
            String lock=setImage(c,pair.lock,2);
            record(c,"各自随机",home+"，"+lock);
            return;
        }
        String prev=prefs.getString("lastWallpaper."+target,"");
        Uri uri=WallpaperPolicy.next(items,prev.isEmpty()?null:Uri.parse(prev));
        apply(c,uri,target,"轮播");
    }

    // Called from a worker only. Do not silently widen a lock-only choice to both screens.
    private static String apply(Context c,Uri uri,int target,String origin){
        return record(c,origin,setImage(c,uri,target));
    }
    private static String setImage(Context c,Uri uri,int target){
        if(uri==null||!WallpaperPolicy.valid(target)||target==0)return "请选择壁纸和屏幕";
        String dest=WallpaperPolicy.label(target);
        int flags=target==1?WallpaperManager.FLAG_SYSTEM:target==2?WallpaperManager.FLAG_LOCK:
                WallpaperManager.FLAG_SYSTEM|WallpaperManager.FLAG_LOCK;
        try{
            WallpaperManager service=WallpaperManager.getInstance(c);
            if(!service.isWallpaperSupported()||!service.isSetWallpaperAllowed())
                return "系统限制设置"+dest+"，请检查主题或设备策略";
            try(InputStream in=c.getContentResolver().openInputStream(uri)){
                if(in==null)throw new FileNotFoundException();
                if(service.setStream(in,null,false,flags)<=0)
                    return dest+"设置未成功，请尝试系统裁剪";
            }
            SharedPreferences.Editor edit=Schedule.prefs(c).edit().putString("lastWallpaper."+target,uri.toString());
            if(target==3)edit.putString("lastWallpaper.1",uri.toString()).putString("lastWallpaper.2",uri.toString());
            edit.apply();
            return "已设置"+dest;
        }catch(FileNotFoundException e){return dest+"壁纸文件已移除，请刷新画廊";}
        catch(SecurityException e){return "系统拒绝设置"+dest+"，请检查主题或设备策略";}
        catch(IOException|RuntimeException e){return dest+"设置失败，请尝试系统裁剪";}
    }
}
