package cn.shijing.wallpaper;

import java.io.File;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

// All visible state lives on the UI executor. Worker replies from previous
// subscriptions, canceled runs or old keys are discarded by identity.
final class Diagnostics {
    private final File binary,cache;
    private final Executor ui;
    private final ExecutorService apiWorker=Executors.newSingleThreadExecutor();
    private final ExecutorService[] workers={
        Executors.newSingleThreadExecutor(),Executors.newSingleThreadExecutor()
    };
    Runnable listener;
    private Transport api;
    private Batch batch;
    private final Map<Integer,String> readings=new HashMap<>();
    private final Map<Integer,Integer> states=new HashMap<>();
    private static final String API_HINT="读取所选模型，使用输入的密钥或已保存密钥。不会生成图片。";
    private static final String TEST_HINT="测试到 OpenAI 的 HTTPS 延迟，无需密钥";
    String summary=TEST_HINT,apiResult=API_HINT;
    boolean apiFailed;

    Diagnostics(File binary,File cache,Executor ui){
        this.binary=binary;this.cache=cache;this.ui=ui;
    }
    private void notifyUi(){if(listener!=null)listener.run();}
    boolean testingApi(){return api!=null;}
    boolean testingNodes(){return batch!=null;}
    String latency(int i){return readings.getOrDefault(i,"测速");}
    int latencyState(int i){return states.getOrDefault(i,0);}

    void resetApi(){
        if(api!=null)api.cancel();
        api=null;apiResult=API_HINT;apiFailed=false;
    }
    void reset(){
        resetApi();
        stopBatch();
        readings.clear();states.clear();summary=TEST_HINT;
    }
    void close(){
        listener=null;reset();
        for(ExecutorService worker:workers)worker.shutdownNow();
        apiWorker.shutdownNow();
    }

    void testApi(Callable<String> key,String model,String title,int index,Callable<JSONArray> nodes){
        resetApi();
        Transport session=new Transport();
        api=session;
        apiResult="正在连接 · "+title;
        notifyUi();
        apiWorker.execute(()->{
            String result;boolean failed;
            try(Transport net=session){
                String token=key.call();
                if(index!=0)net.route(binary,new File(cache,"check-api"),nodes.call().getJSONObject(index-1));
                long ms=net.testApi(token,model);
                result="连接成功 · "+ms+" ms · 可读取模型";failed=false;
            }catch(Exception ex){result=Transport.failure(ex);failed=true;}
            final boolean error=failed;
            final String message=result+"\n"+title;
            ui.execute(()->{
                if(api!=session)return;
                api=null;apiFailed=error;apiResult=message;notifyUi();
            });
        });
    }

    static List<Integer> targets(String[] names,int index,String filter){
        List<Integer> out=new ArrayList<>();
        if(index>=0&&index<names.length){out.add(index);return out;}
        if(index!=-1)return out;
        String q=filter.trim().toLowerCase(Locale.ROOT);
        for(int i=1;i<names.length;i++)
            if(names[i].toLowerCase(Locale.ROOT).contains(q))out.add(i);
        return out;
    }

    private static final class Batch {
        final List<Integer> targets;
        final String[] names;
        final Transport[] active=new Transport[2];
        JSONArray nodes;
        int pos,done,success,best=-1;
        long min=Long.MAX_VALUE;
        Batch(List<Integer> targets,String[] names){this.targets=targets;this.names=names;}
        String progress(String label){
            return label+" "+done+"/"+targets.size()+" · 成功 "+success+
                (best>0?"\n最快 · "+names[best]+"  "+min+" ms":"");
        }
    }

    String testNodes(String[] names,int index,String filter,Callable<JSONArray> load){
        if(batch!=null)return "测速正在进行";
        List<Integer> indices=targets(names,index,filter);
        if(indices.isEmpty())return names.length==1?"请先更新订阅，或单独测试直连":"没有匹配的节点";
        Batch current=new Batch(indices,names);
        batch=current;
        for(int i:indices){readings.put(i,"等待");states.put(i,1);}
        summary=current.progress("测速中");notifyUi();
        workers[0].execute(()->{
            try{
                JSONArray nodes=index==0?new JSONArray():load.call();
                ui.execute(()->{
                    if(current!=batch)return;
                    current.nodes=nodes;
                    for(int slot=0;slot<workers.length;slot++)startNext(current,slot);
                    notifyUi();
                });
            }catch(Exception e){
                ui.execute(()->{
                    if(current!=batch)return;
                    stopBatch();summary="读取节点失败，请重新导入订阅";notifyUi();
                });
            }
        });
        return null;
    }
    private void startNext(Batch b,int slot){
        if(b.pos>=b.targets.size())return;
        int index=b.targets.get(b.pos++);
        readings.put(index,"测试中");
        Transport session=new Transport();
        b.active[slot]=session;
        JSONObject node=index==0?null:b.nodes.optJSONObject(index-1);
        workers[slot].execute(()->{
            long ms=-1;String label;
            try(Transport net=session){
                if(index>0){
                    if(node==null)throw new Transport.Problem("节点无效");
                    net.route(binary,new File(cache,"check-node-"+slot),node);
                }
                ms=net.latency();label=ms+" ms";
            }catch(Exception e){
                label=Transport.failure(e);
            }
            final String text=label;
            final long elapsed=ms;
            ui.execute(()->{
                if(batch!=b)return;
                b.active[slot]=null;b.done++;
                readings.put(index,text);states.put(index,elapsed<0?3:2);
                if(elapsed>=0){
                    b.success++;
                    if(elapsed<b.min){b.min=elapsed;b.best=index;}
                }
                if(b.done==b.targets.size()){batch=null;summary=b.progress("已完成");}
                else{summary=b.progress("测速中");startNext(b,slot);}
                notifyUi();
            });
        });
    }
    private void stopBatch(){
        if(batch==null)return;
        Batch old=batch;batch=null;
        for(Transport active:old.active)if(active!=null)active.cancel();
        for(int i:old.targets)if(latencyState(i)==1){states.remove(i);readings.remove(i);}
        summary=old.progress("已停止");
    }
    void cancelTests(){stopBatch();notifyUi();}
}
