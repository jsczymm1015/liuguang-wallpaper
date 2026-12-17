package cn.shijing.wallpaper;

import android.app.*;
import android.content.*;
import android.os.*;
import android.graphics.Point;
import android.view.WindowManager;
import java.io.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import org.json.*;

public final class Generation extends Service {
    static boolean running;
    static boolean launching;
    static int[] dimensions(Context c){
        Point p=new Point();
        c.getSystemService(WindowManager.class).getDefaultDisplay().getRealSize(p);
        return new int[]{Math.min(p.x,p.y),Math.max(p.x,p.y)};
    }
    static void start(Context c,boolean scheduled,String reviewKey,String edited,Runnable finish){
        running=true;
        Context app=c.getApplicationContext();
        SharedPreferences p=Schedule.prefs(app);
        Map<String,?> state=p.getAll();
        String label=scheduled?"定时":"手动";
        p.edit().putString("status",label+"生成中…").putBoolean("inFlight",true).apply();
        new Thread(()->{
            String result;
            try{result=perform(app,state,scheduled,reviewKey,edited);}
            catch(Transport.Problem e){result=e.getMessage();}
            catch(OutOfMemoryError e){result="内存不足，请关闭其他应用后再试";}
            catch(Exception e){result="生成失败，请检查网络、密钥或订阅节点";}
            String message=LocalDateTime.now().format(DateTimeFormatter.ofPattern("MM-dd HH:mm",Locale.CHINA))
                +"  "+label+" · "+result;
            new Handler(Looper.getMainLooper()).post(()->{
                running=false;
                p.edit().putString("status",message).putBoolean("inFlight",false).apply();
                finish.run();
            });
        },"wallpaper-generate").start();
    }
    static String token(Map<String,?> state,ServiceProfile profile)throws Exception{
        return profile==null?Vault.open("key",(String)state.get("key")):Vault.open(profile.field(),profile.cipher);
    }
    static String host(ServiceProfile profile){return profile==null?"api.openai.com":profile.host();}
    static void connect(Context app,Map<String,?> state,Transport net,String folder,String... hosts)throws Transport.Problem{
        int index=state.containsKey("node")?(int)state.get("node"):0;
        if(index==0)return;
        try{
            JSONObject node=new JSONArray(Vault.open("nodes",(String)state.get("nodes"))).getJSONObject(index-1);
            net.route(new File(app.getApplicationInfo().nativeLibraryDir,"libmihomo.so"),
                new File(app.getCacheDir(),folder),node,hosts);
        }catch(Transport.Problem e){throw e;}
        catch(Exception e){throw new Transport.Problem("代理节点启动失败，请检查订阅和节点");}
    }
    static String perform(Context app,Map<String,?> state,boolean scheduled,String reviewKey,String edited)throws Exception{
        int[] d=dimensions(app);
        Creative.Config c=Creative.Config.read((String)state.get("creative"));
        SharedPreferences prefs=Schedule.prefs(app);
        JSONArray prior=Creations.read(prefs.getString("creations",null));
        Creative.Pick pick=Creative.plan(c,(String)state.get("prompt"),(String)state.get("libraryCursor"),prior,
                prefs.getLong("queueSeed",0L));
        ServiceProfile image=ServiceProfile.selected(state,true);
        boolean expand=scheduled&&c.expands();
        ServiceProfile text=expand?ServiceProfile.selected(state,false):null;
        String imageKey=token(state,image);
        String textKey=expand?token(state,text):null;
        int index=state.containsKey("node")?(int)state.get("node"):0;
        byte[] bytes;
        try(Transport net=new Transport()){
            connect(app,state,net,"route",host(image),expand?host(text):host(image));
            net.useText(text);
            if(scheduled&&c.expands())prefs.edit().putString("status","正在扩写提示词…").apply();
            pick.text=Inspiration.forImage(net,textKey,c,pick,prior,scheduled,reviewKey,edited);
            if(scheduled&&c.expands())prefs.edit().putString("status","已完成扩写，正在生成图片…").apply();
            JSONObject request=Plan.request(pick.text,(int)state.get("model"),
                    (int)state.get("quality"),(int)state.get("complexity"),d[0],d[1]);
            try{
                if(image==null)bytes=net.image(imageKey,request);
                else{
                    ModelApi.Picture result=net.picture(image,imageKey,request);
                    if(result.bytes!=null)bytes=result.bytes;
                    else try(Transport download=new Transport()){
                        connect(app,state,download,"route-picture",result.url.host());
                        bytes=download.download(result.url);
                    }
                }
            }
            catch(Transport.Problem e){throw e;}
            catch(IOException e){throw new Transport.Problem((index==0?"直连":"代理")+"请求未完成，请检查网络和 API 用量");}
        }
        Album.Saved saved;
        try{saved=Album.save(app,bytes,d[0],d[1]);}
        catch(Exception e){throw new Transport.Problem("图片已返回，写入失败，请检查存储空间");}
        String note="";
        synchronized(Creations.class){
            // Read again after the network call so a concurrent history clear stays effective.
            SharedPreferences.Editor edit=prefs.edit();
            if(pick.progress!=null)edit.putString("libraryCursor",pick.progress);
            try{
                JSONArray next=Creations.append(Creations.read(prefs.getString("creations",null)),
                        pick,saved.hash,saved.uri.toString());
                if(next.getJSONObject(0).has("similar"))note=" · 与近期图片可能相似";
                edit.putString("creations",next.toString());
            }catch(JSONException e){note=" · 未能记录创作历史";}
            edit.apply();
        }
        String change=WallpaperChanges.afterSave(app,saved.uri);
        return "已保存到相册"+note+(change.isEmpty()?"":" · "+change);
    }

    @Override public IBinder onBind(Intent i){return null;}
    @Override public int onStartCommand(Intent intent,int flags,int id){
        String channel="generation";
        getSystemService(NotificationManager.class).createNotificationChannel(
            new NotificationChannel(channel,"生成进度",NotificationManager.IMPORTANCE_LOW));
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),PendingIntent.FLAG_IMMUTABLE);
        startForeground(51,new Notification.Builder(this,channel).setContentTitle("流光壁纸正在生成壁纸")
            .setSmallIcon(R.drawable.ic_notice).setContentText("完成后将保存到 Pictures/流光壁纸").setContentIntent(open).build());
        launching=false;
        if(running){stopSelf();return START_NOT_STICKY;}
        if(intent==null){stopSelf();return START_NOT_STICKY;}
        start(this,false,intent.getStringExtra("reviewKey"),intent.getStringExtra("edited"),()->{stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();});
        return START_NOT_STICKY;
    }
    @Override public void onTimeout(int startId,int fgsType){stopSelf();}
}
