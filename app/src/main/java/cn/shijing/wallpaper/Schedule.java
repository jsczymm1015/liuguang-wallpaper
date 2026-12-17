package cn.shijing.wallpaper;

import android.app.job.*;
import android.content.*;
import android.os.*;
import java.time.ZoneId;

public final class Schedule extends JobService {
    private static final int FIRST=6101,SECOND=6102;
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("shijing",Context.MODE_PRIVATE);}
    static long next(long anchor,long now,int count,int unit){
        return Plan.next(anchor,now,count,unit,ZoneId.systemDefault());
    }
    static void cancel(Context c){
        JobScheduler jobs=c.getSystemService(JobScheduler.class);
        jobs.cancel(FIRST);jobs.cancel(SECOND);
    }
    static boolean schedule(Context c,int id,long due){
        PersistableBundle data=new PersistableBundle();data.putLong("due",due);
        JobInfo job=new JobInfo.Builder(id,new ComponentName(c,Schedule.class))
            .setMinimumLatency(Math.max(0,due-System.currentTimeMillis()))
            .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).setExtras(data).build();
        try{return c.getSystemService(JobScheduler.class).schedule(job)==JobScheduler.RESULT_SUCCESS;}
        catch(RuntimeException e){return false;}
    }
    static int other(int id){return id==FIRST?SECOND:FIRST;}
    static boolean arm(Context c,SharedPreferences.Editor edit,long due){
        int old=prefs(c).getInt("job",FIRST),id=other(old);
        if(!schedule(c,id,due))return false;
        edit.putLong("due",due).putInt("job",id).putBoolean("enabled",true).apply();
        c.getSystemService(JobScheduler.class).cancel(old);
        return true;
    }
    static void repair(Context c,boolean clockChanged){
        SharedPreferences p=prefs(c);
        if(!p.getBoolean("enabled",false))return;
        int id=p.getInt("job",FIRST);
        if(!clockChanged&&c.getSystemService(JobScheduler.class).getPendingJob(id)!=null)return;
        if(!schedule(c,id,p.getLong("due",0)))fail(c);
    }
    private static void fail(Context c){
        prefs(c).edit().putBoolean("enabled",false).putString("status","定时任务注册失败，请重新启用").apply();
    }
    public static final class Restore extends BroadcastReceiver {
        @Override public void onReceive(Context c,Intent intent){repair(c,true);Rotation.repair(c,true);}
    }
    private JobParameters active;
    @Override public boolean onStartJob(JobParameters params){
        SharedPreferences p=prefs(this);
        long due=p.getLong("due",0);
        if(!p.getBoolean("enabled",false)||params.getJobId()!=p.getInt("job",0)
            ||params.getExtras().getLong("due")!=due)return false;
        long now=System.currentTimeMillis();
        boolean ready=now>=due;
        long next=ready?next(p.getLong("anchor",now),now,p.getInt("interval",1),p.getInt("unit",1)):due;
        int id=other(params.getJobId());
        if(!schedule(this,id,next)){fail(this);return false;}
        p.edit().putLong("due",next).putInt("job",id).apply();
        if(!ready)return false;
        if(Generation.running||Generation.launching)return false;
        if(!p.contains("prompt")||!Engine.scheduledReady(p)){fail(this);return false;}
        active=params;
        Generation.start(this,true,null,null,()->{
            if(active==params){active=null;jobFinished(params,false);}
        });
        return true;
    }
    @Override public boolean onStopJob(JobParameters params){
        active=null;
        // The next slot is already registered. Never repeat a possibly billed request.
        return false;
    }
}
