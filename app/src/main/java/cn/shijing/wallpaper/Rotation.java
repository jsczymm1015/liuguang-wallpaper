package cn.shijing.wallpaper;

import android.app.job.*;
import android.content.*;
import android.os.*;

// A separate offline job. Generation settings, credentials and connectivity
// never gate local wallpaper rotation.
public final class Rotation extends JobService {
    private static final int A=6201,B=6202;
    private JobParameters active;
    private static int other(int id){return id==A?B:A;}
    private static boolean schedule(Context c,int id,long due){
        PersistableBundle data=new PersistableBundle();data.putLong("due",due);
        try{
            JobInfo job=new JobInfo.Builder(id,new ComponentName(c,Rotation.class))
                .setMinimumLatency(Math.max(1,due-System.currentTimeMillis()))
                .setExtras(data).setPersisted(true).build();
            return c.getSystemService(JobScheduler.class).schedule(job)==JobScheduler.RESULT_SUCCESS;
        }catch(RuntimeException e){return false;}
    }
    static String save(Context c,int after,int rotate,int count,int unit,boolean separate){
        if(!WallpaperPolicy.validSettings(after,rotate,count,unit))return "请选择更换目标，周期需为 1 至 999 的整数";
        SharedPreferences p=Schedule.prefs(c);
        SharedPreferences.Editor edit=p.edit().putInt("afterTarget",after).putInt("rotationTarget",rotate)
                .putInt("rotationCount",count).putInt("rotationUnit",unit).putBoolean("rotationSeparate",separate);
        JobScheduler jobs=c.getSystemService(JobScheduler.class);
        if(rotate==0){
            edit.remove("rotationDue").remove("rotationAnchor").apply();
            jobs.cancel(A);jobs.cancel(B);
        }else{
            int old=p.getInt("rotationJob",A);
            boolean changed=p.getInt("rotationTarget",0)==0||count!=p.getInt("rotationCount",0)
                    ||unit!=p.getInt("rotationUnit",-1)||!p.contains("rotationDue");
            if(changed||jobs.getPendingJob(old)==null){
                long now=System.currentTimeMillis();
                long due=changed?WallpaperPolicy.nextDue(now,now,count,unit):p.getLong("rotationDue",now);
                if(!schedule(c,other(old),due))return "无法注册轮播计划，请稍后重试";
                if(changed)edit.putLong("rotationAnchor",now);
                edit.putInt("rotationJob",other(old)).putLong("rotationDue",due).apply();
                jobs.cancel(old);
            }else edit.apply();
        }
        return null;
    }
    static void repair(Context c,boolean clockChanged){
        SharedPreferences p=Schedule.prefs(c);
        if(p.getInt("rotationTarget",0)==0)return;
        int id=p.getInt("rotationJob",A);
        if(!clockChanged&&c.getSystemService(JobScheduler.class).getPendingJob(id)!=null)return;
        if(!schedule(c,id,p.getLong("rotationDue",0)))fail(c);
    }
    private static void fail(Context c){
        Schedule.prefs(c).edit().putInt("rotationTarget",0)
            .putString("wallStatus","系统未能登记下次轮播，请重新启用").apply();
    }
    @Override public boolean onStartJob(JobParameters params){
        SharedPreferences p=Schedule.prefs(this);
        long due=p.getLong("rotationDue",0);
        if(p.getInt("rotationTarget",0)==0||params.getJobId()!=p.getInt("rotationJob",0)
                ||params.getExtras().getLong("due")!=due)return false;
        long now=System.currentTimeMillis();
        int id=other(params.getJobId());
        long next=now<due?due:WallpaperPolicy.nextDue(p.getLong("rotationAnchor",now),now,
                p.getInt("rotationCount",1),p.getInt("rotationUnit",1));
        if(!schedule(this,id,next)){fail(this);return false;}
        p.edit().putInt("rotationJob",id).putLong("rotationDue",next).apply();
        if(now<due)return false;
        active=params;
        new Thread(()->{
            try{WallpaperChanges.rotate(getApplicationContext(),next);}
            finally{
                new Handler(Looper.getMainLooper()).post(()->{
                    if(active==params){active=null;jobFinished(params,false);}
                });
            }
        },"local-wallpaper-rotation").start();
        return true;
    }
    @Override public boolean onStopJob(JobParameters params){
        if(active==params)active=null;
        return false;
    }
}
