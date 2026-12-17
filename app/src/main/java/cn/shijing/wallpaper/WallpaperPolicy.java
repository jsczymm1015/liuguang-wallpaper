package cn.shijing.wallpaper;

import java.util.List;

final class WallpaperPolicy {
    // Values 0–3 are already persisted by installed versions.
    static final int MINUTES=4;
    static final String[] UNITS={"小时","天","周","月","分钟"};
    static long nextDue(long anchor,long now,int count,int unit){
        if(unit!=MINUTES)return Plan.next(anchor,now,count,unit,java.time.ZoneId.systemDefault());
        if(count<1||count>999)throw new IllegalArgumentException();
        long step=count*60000L;
        return anchor+(Math.max(0L,now-anchor)/step+1)*step;
    }
    private static final String[] LABELS={"关闭","桌面","锁屏","桌面和锁屏"};
    static boolean valid(int target){return target>=0&&target<LABELS.length;}
    static String label(int target){return valid(target)?LABELS[target]:LABELS[0];}
    static boolean validSettings(int after,int rotate,int count,int unit){
        return valid(after)&&valid(rotate)&&count>=1&&count<=999&&unit>=0&&unit<UNITS.length;
    }
    // An unfinished edit must never prevent the user from switching rotation off.
    static int parseInterval(String raw,int target,int saved){
        if(raw.matches("[0-9]{1,3}")){
            int n=Integer.parseInt(raw);
            if(n>0)return n;
        }
        return target==0?saved:0;
    }
    // Gallery order is newest first. A removed previous photo restarts at the newest.
    static <T> T next(List<T> gallery,T previous){
        if(gallery.isEmpty())return null;
        int i=previous==null?-1:gallery.indexOf(previous);
        return gallery.get((i+1)%gallery.size());
    }
    static String summary(int after,int rotate,int count,String unit){
        if(after==0&&rotate==0)return "未开启";
        String first=after==0?"":"新图 → "+label(after);
        String second=rotate==0?"":"每 "+count+" "+unit+" → "+label(rotate);
        return first+(after!=0&&rotate!=0?"  ·  ":"")+second;
    }
}
