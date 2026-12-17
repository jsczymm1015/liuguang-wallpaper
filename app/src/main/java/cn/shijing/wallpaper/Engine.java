package cn.shijing.wallpaper;

import android.app.*;
import android.content.*;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.*;
import android.widget.*;
import java.io.File;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

public final class Engine implements SharedPreferences.OnSharedPreferenceChangeListener {
    public static final String[] MODELS={"GPT Image 2.6 Flare","GPT Image 2.6 Sunburst","GPT Image 2.5 Flare","GPT Image 2.5 Sunburst","GPT Image 2"};
    public static final String[] COMPLEXITIES={"低","中","高"};
    public static final String[] UNITS={"小时","天","周","月"};
    public static String[] qualities(int m){
        return m==4?new String[]{"低","中","高","自动"}:new String[]{"低","中","高","超高","最高","自动"};
    }
    public static boolean hasComplexity(int m){return m==0||m==1;}

    private final Activity activity;
    private final Runnable change;
    private final Diagnostics tests;
    private final SharedPreferences p;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService loader=Executors.newFixedThreadPool(2);
    private final ExecutorService catalog=Executors.newSingleThreadExecutor();
    private List<Uri> items=Collections.emptyList();
    private boolean closed;
    private static int revision;
    private static boolean downloading;
    private String[] names={"直连"};
    private String error="";
    public boolean subscriptionFailed(){return !error.isEmpty()||p.contains("proxyError");}
    private final Runnable publish=()->publishChange();
    private void publishChange(){if(!closed)change.run();}
    public Engine(Activity a,Runnable notify){
        activity=a;change=notify;p=Schedule.prefs(a);
        if(!p.contains("queueSeed"))p.edit().putLong("queueSeed",new Random().nextLong()).apply();
        tests=new Diagnostics(new File(a.getApplicationInfo().nativeLibraryDir,"libmihomo.so"),
            a.getCacheDir(),main::post);
        if(p.getBoolean("inFlight",false)&&!Generation.running)
            p.edit().putBoolean("inFlight",false).putString("status","上次生成中断，请先核对 API 用量").apply();
        Schedule.repair(a,false);
        Rotation.repair(a,false);
        readNames();
        p.registerOnSharedPreferenceChangeListener(this);
    }
    public void close(){
        if(profileProbe!=null)profileProbe.cancel();
        closed=true;if(previewNet!=null)previewNet.cancel();tests.close();p.unregisterOnSharedPreferenceChangeListener(this);
        loader.shutdownNow();catalog.shutdownNow();main.removeCallbacksAndMessages(null);
    }
    @Override public void onSharedPreferenceChanged(SharedPreferences prefs,String field){
        if("nodes".equals(field)){tests.reset();readNames();}
        if("key".equals(field)||"node".equals(field)||"model".equals(field))tests.resetApi();
        if("status".equals(field)&&!busy())refresh();
        main.removeCallbacks(publish);main.post(publish);
    }
    public String prompt(){return p.getString("prompt","雨后的未来东京，蓝紫夜空掠过绚丽流光，街道倒映青蓝与粉色霓虹，日系动画电影质感，构图简洁。");}
    public int model(){return p.getInt("model",0);}
    public int quality(){return p.getInt("quality",1);}
    public int complexity(){return p.getInt("complexity",1);}
    public boolean enabled(){return p.getBoolean("enabled",false);}
    public int interval(){return p.getInt("interval",1);}
    public int unit(){return p.getInt("unit",1);}
    public boolean busy(){return Generation.running||Generation.launching;}
    public String resolution(){int[] d=Generation.dimensions(activity);return d[0]+" × "+d[1];}
    public String status(){return p.getString("status","尚未生成壁纸");}
    public String nextRun(){
        if(!enabled())return "未开启";
        return DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm",Locale.CHINA).withZone(ZoneId.systemDefault())
            .format(Instant.ofEpochMilli(p.getLong("due",0)));
    }
    Creative.Config creative(){
        try{return Creative.Config.read(p.getString("creative",null));}
        catch(JSONException e){return new Creative.Config();}
    }
    String creationHistory(){return Creations.format(Creations.read(p.getString("creations",null)));}
    void clearCreationHistory(){
        synchronized(Creations.class){p.edit().remove("creations").apply();}
    }
    String upcoming(Creative.Config config){
        try{return Creative.upcoming(config,p.getString("libraryCursor",null),p.getLong("queueSeed",0L));}
        catch(Transport.Problem e){return e.getMessage();}
        catch(Exception e){return "请检查主题设置";}
    }
    private Creative.Pick plan(Creative.Config config,String direction)throws Exception{
        return Creative.plan(config,direction,p.getString("libraryCursor",null),
            config.mode==2?Creations.read(p.getString("creations",null)):new JSONArray(),p.getLong("queueSeed",0L));
    }
    String preview(Creative.Config config){
        try{
            Creative.Pick pick=plan(config,"");
            return pick.label+"\n\n"+pick.text;
        }catch(Transport.Problem e){return e.getMessage();}
        catch(Exception e){return "无法预览，请检查创作设置";}
    }
    public String save(String prompt,int model,int quality,int complexity,boolean enabled,int interval,int unit,Creative.Config config){
        prompt=prompt.trim();
        String encoded;
        try{config.validate(prompt);encoded=config.encode();}
        catch(Transport.Problem e){return e.getMessage();}
        catch(JSONException e){return "无法保存创作设置";}
        if(interval<1||interval>999||unit<0||unit>=UNITS.length)return "周期请输入 1 至 999 的整数";
        if(model<0||model>=MODELS.length||quality<0||quality>=qualities(model).length||complexity<0||complexity>2)
            return "请重新选择图像参数";
        if(enabled&&!imageReady())return "请先在设置中配置生图模型和密钥";
        if(enabled&&config.expands()&&!textReady())return "请先在设置中配置扩写模型和密钥";
        SharedPreferences.Editor edit=p.edit().putString("creative",encoded).putString("prompt",prompt).putInt("model",model)
            .putInt("quality",quality).putInt("complexity",complexity).putInt("unit",unit).putInt("interval",interval);
        if(enabled&&(!enabled()||unit!=unit()||interval!=interval())){
            long now=System.currentTimeMillis();
            if(!Schedule.arm(activity,edit.putLong("anchor",now),Schedule.next(now,now,interval,unit)))
                return "系统未能登记定时任务，请稍后再试";
        }else{
            edit.putBoolean("enabled",enabled).apply();
            if(!enabled)Schedule.cancel(activity);
        }
        return null;
    }
    private Transport previewNet;
    boolean previewing(){return previewNet!=null;}
    interface ReviewResult {void done(String text,String error);}
    Creative.Pick reviewPick(Creative.Config config,String direction)throws Transport.Problem{
        if(!config.review())throw new Transport.Problem("请选择 AI 创作或开启主题扩写");
        try{return plan(config,direction.trim());}
        catch(Transport.Problem e){throw e;}
        catch(Exception e){throw new Transport.Problem("无法读取创作方向");}
    }
    String expand(Creative.Config config,Creative.Pick pick,ReviewResult result){
        if(previewing()||busy())return "已有任务进行中，请稍后再试";
        if(!textReady())return "请先在设置中配置扩写模型和密钥";
        if(updating())return "请等待订阅更新完成";
        if(!config.expands())return "当前设置无需扩写";
        Context app=activity.getApplicationContext();
        Map<String,?> state=p.getAll();
        Transport net=new Transport();
        previewNet=net;
        new Thread(()->{
            String text=null,error=null;
            try(Transport client=net){
                ServiceProfile service=ServiceProfile.selected(state,false);
                Generation.connect(app,state,client,"route-preview",Generation.host(service));
                client.useText(service);
                String token=Generation.token(state,service);
                text=Inspiration.expand(client,token,config,pick,Creations.read(p.getString("creations",null)));
            }catch(Transport.Problem ex){error=ex.getMessage();}
            catch(Exception ex){error="扩写失败，请检查密钥、模型和网络";}
            String value=text,message=error;
            main.post(()->{
                previewNet=null;
                if(!closed)result.done(value,message);
            });
        },"prompt-preview").start();
        return null;
    }
    public String generate(String reviewKey,String edited){
        if(previewing())return "正在扩写，请稍后再试";
        if(busy())return "壁纸正在生成中";
        if(!imageReady())return "请先在设置中配置生图模型和密钥";
        if(updating())return "请等待订阅更新结束，确认节点后再生成";
        if(!p.contains("prompt"))return "请先保存提示词";
        Intent intent=new Intent(activity,Generation.class);
        Creative.Config config=creative();
        if(config.review()||reviewKey!=null||edited!=null){
            try{
                edited=Inspiration.confirmed(config,reviewPick(config,prompt()),reviewKey,edited);
            }catch(Transport.Problem e){return e.getMessage();}
            intent.putExtra("reviewKey",reviewKey).putExtra("edited",edited);
        }
        Generation.launching=true;
        try{activity.startForegroundService(intent);}
        catch(RuntimeException e){Generation.launching=false;return "无法启动生成服务，请在前台重试";}
        return null;
    }
    private String profileCacheKey;
    private List<ServiceProfile> profileCache=Collections.emptyList();
    private Transport profileProbe;
    List<ServiceProfile> profiles(){
        String json=p.getString("profiles","[]");
        if(!json.equals(profileCacheKey)){
            List<ServiceProfile> loaded=new ArrayList<>();
            try{
                for(ServiceProfile item:ServiceProfile.read(json)){
                    String mask;
                    try{mask=KeyMask.preview(Vault.open(item.field(),item.cipher));}
                    catch(Exception e){mask=KeyMask.HIDDEN;}
                    loaded.add(item.bind(mask,item.cipher));
                }
                profileCache=Collections.unmodifiableList(loaded);
                profileCacheKey=json;
            }catch(Exception e){return Collections.emptyList();}
        }
        return profileCache;
    }
    ServiceProfile findProfile(String id){
        if(!id.isEmpty())for(ServiceProfile service:profiles())if(service.id.equals(id))return service;
        return null;
    }
    String activeId(boolean image){return p.getString(ServiceProfile.role(image),"");}
    ServiceProfile active(boolean image){return findProfile(activeId(image));}
    String imageName(int builtIn){
        ServiceProfile service=active(true);
        return service==null?MODELS[builtIn]:service.name+" · "+service.model;
    }
    boolean imageReady(){return activeId(true).isEmpty()?hasKey():active(true)!=null;}
    boolean textReady(){return activeId(false).isEmpty()?hasKey():active(false)!=null;}
    static boolean requiresText(SharedPreferences prefs){
        try{return Creative.Config.read(prefs.getString("creative",null)).expands();}
        catch(JSONException invalid){return true;}
    }
    static boolean scheduledReady(SharedPreferences prefs){
        return prefs.contains("key")||(!prefs.getString("imageService","").isEmpty()
                &&(!requiresText(prefs)||!prefs.getString("textService","").isEmpty()));
    }
    String selectProfile(boolean image,String id){
        if(busy()||previewing())return "请在当前请求结束后切换模型";
        ServiceProfile selected=findProfile(id);
        if(!id.isEmpty()&&(selected==null||selected.image!=image))return "请重新选择模型";
        if(id.isEmpty()&&!hasKey()&&enabled()&&(image||requiresText(p)))
            return "定时任务正在使用此服务，请先填写 OpenAI 密钥或关闭定时生成";
        p.edit().putString(ServiceProfile.role(image),id).apply();
        return null;
    }
    String saveProfile(String id,boolean image,int kind,String name,String base,String model,String size,String rawKey){
        if(busy()||previewing())return "请在当前请求结束后修改模型";
        try{
            List<ServiceProfile> all=new ArrayList<>(ServiceProfile.read(p.getString("profiles",null)));
            ServiceProfile old=null;
            for(ServiceProfile item:all)if(item.id.equals(id))old=item;
            if(!id.isEmpty()&&(old==null||old.image!=image))return "原配置已变化，请重新打开";
            if(old==null&&all.size()>=40)return "最多保存 40 个模型";
            ServiceProfile next=ServiceProfile.create(old==null?UUID.randomUUID().toString():id,
                    image,kind,name,base,model,size);
            for(ServiceProfile item:all)if(item!=old&&item.image==image&&item.name.equals(next.name))
                return "同一用途下的显示名称不能重复";
            String key=rawKey.trim();
            if(key.isEmpty()){
                if(!next.reusable(old))return "新增模型或变更地址、协议后需填写对应密钥";
                next=next.bind("",old.cipher);
            }else{
                if(KeyMask.isMasked(key)||!key.matches("[!-~]{4,2048}"))return "请输入完整 API Key，不含星号掩码或空格";
                next=next.bind("",Vault.seal(next.field(),key));
            }
            if(old==null)all.add(next);else all.set(all.indexOf(old),next);
            p.edit().putString("profiles",ServiceProfile.encode(all)).apply();
            return null;
        }catch(Transport.Problem e){return e.getMessage();}
        catch(Exception e){return "模型保存失败，请检查本机密钥库或配置";}
    }
    String deleteProfile(String id){
        if(activeId(true).equals(id)||activeId(false).equals(id))return "请先切换到其他模型";
        try{
            List<ServiceProfile> all=ServiceProfile.read(p.getString("profiles",null));
            all.removeIf(item->item.id.equals(id));
            p.edit().putString("profiles",ServiceProfile.encode(all)).apply();
            return null;
        }catch(Exception e){return "无法读取模型配置";}
    }
    void testProfile(String id,java.util.function.Consumer<String> done){
        ServiceProfile service=findProfile(id);
        if(service==null||profileProbe!=null||updating()){done.accept("请等待当前测试或更新完成后再试");return;}
        Transport session=new Transport();profileProbe=session;
        Context app=activity.getApplicationContext();
        Map<String,?> state=p.getAll();
        new Thread(()->{
            String result;
            try(Transport net=session){
                Generation.connect(app,state,net,"route-test-service",service.host());
                result=net.testProfile(service,Generation.token(state,service));
            }catch(Exception ex){result="测试未通过 · "+Transport.failure(ex);}
            String status=result;
            main.post(()->{
                profileProbe=null;
                if(!closed)done.accept(status);
            });
        },"model-check").start();
    }
    public boolean hasKey(){return p.contains("key");}
    private String preview="",previewFor="";
    public String maskedKey(){
        String encrypted=p.getString("key","");
        if(encrypted.isEmpty())return "";
        if(!encrypted.equals(previewFor)){
            try{preview=KeyMask.preview(Vault.open("key",encrypted));}
            catch(Exception e){return KeyMask.HIDDEN;}
            previewFor=encrypted;
        }
        return preview;
    }
    public String setKey(String key){
        key=key.trim();
        if(key.isEmpty()){
            preview=previewFor="";
            boolean dependent=activeId(true).isEmpty()||(requiresText(p)&&activeId(false).isEmpty());
            SharedPreferences.Editor edit=p.edit().remove("key");
            if(dependent){edit.putBoolean("enabled",false);Schedule.cancel(activity);}
            edit.apply();return null;
        }
        if(KeyMask.isMasked(key))return "请填写完整密钥，不能保存星号掩码";
        if(!key.matches("[!-~]{12,1024}"))return "密钥长度不正确或含有空格";
        try{
            String encrypted=Vault.seal("key",key);
            preview=KeyMask.preview(key);previewFor=encrypted;
            p.edit().putString("key",encrypted).apply();
            return null;
        }
        catch(Exception e){return "无法使用系统密钥库，请检查设备安全设置";}
    }
    public void setDiagnosticsListener(Runnable listener){tests.listener=listener;}
    public void invalidateApiTest(){
        tests.resetApi();
        if(tests.listener!=null)tests.listener.run();
    }
    public String apiResult(){return tests.apiResult;}
    public boolean apiFailed(){return tests.apiFailed;}
    public boolean testingApi(){return tests.testingApi();}
    public boolean testingNodes(){return tests.testingNodes();}
    public String testSummary(){return tests.summary;}
    public String latency(int index){return tests.latency(index);}
    public int latencyState(int index){return tests.latencyState(index);}
    public void cancelTests(){tests.cancelTests();}
    private Callable<JSONArray> nodeReader(){
        String encrypted=p.getString("nodes","");
        return ()->new JSONArray(Vault.open("nodes",encrypted));
    }
    public String testNodes(int index,String filter){
        if(updating())return "请等待订阅更新完成";
        return tests.testNodes(names,index,filter,nodeReader());
    }
    public String testApi(String inputKey,int modelIndex){
        if(updating())return "请等待订阅更新完成";
        if(testingApi())return "连接测试正在进行";
        if(modelIndex<0||modelIndex>=MODELS.length)return "请重新选择图像模型";
        String raw=inputKey.trim();
        if(raw.isEmpty()&&!hasKey())return "请先填写 OpenAI API Key";
        if(KeyMask.isMasked(raw))return "请输入完整密钥，或留空使用已保存的密钥";
        if(!raw.isEmpty()&&!raw.matches("[!-~]{12,1024}"))return "密钥长度不正确或含有空格";
        String stored=p.getString("key","");
        int index=node();
        if(index<0||index>=names.length)return "请重新选择节点";
        String label=MODELS[modelIndex]+" · "+names[index]+(raw.isEmpty()?" · 已保存密钥":" · 输入的密钥");
        tests.testApi(()->raw.isEmpty()?Vault.open("key",stored):raw,Plan.IDS[modelIndex],label,index,nodeReader());
        return null;
    }
    public boolean hasSubscription(){return p.contains("subscription");}
    public boolean updating(){return downloading;}
    public int node(){return p.getInt("node",0);}
    public String[] nodes(){return names.clone();}
    private void readNames(){
        names=new String[]{"直连"};error="";
        if(!hasSubscription())return;
        try{
            JSONArray all=new JSONArray(Vault.open("nodes",p.getString("nodes","")));
            String[] arr=new String[all.length()+1];arr[0]="直连";
            for(int i=1;i<arr.length;i++)arr[i]=all.getJSONObject(i-1).getString("name");
            names=arr;
        }catch(Exception e){
            error="无法读取订阅，请重新导入";
            p.edit().putInt("node",0).putBoolean("enabled",false).apply();Schedule.cancel(activity);
        }
    }
    public String selectNode(int i){
        if(updating())return "请等待订阅更新完成";
        if(i<0||i>=names.length)return "节点不存在";
        p.edit().putInt("node",i).remove("proxyError").apply();return null;
    }
    public String proxyStatus(){
        if(updating())return "正在下载订阅…";
        if(!error.isEmpty())return error;
        String last=p.getString("proxyError","");
        if(!last.isEmpty())return last;
        return hasSubscription()?"已加载 "+(names.length-1)+" 个节点 · "+names[node()]:"未配置订阅 · 直连";
    }
    public void clearSubscription(){
        tests.reset();revision++;downloading=false;
        SharedPreferences.Editor edit=p.edit().remove("subscription").remove("nodes").remove("proxyError");
        if(node()!=0){edit.putBoolean("enabled",false);Schedule.cancel(activity);}
        edit.putInt("node",0).apply();
    }
    public void updateSubscription(String input){
        if(downloading)return;
        tests.cancelTests();tests.resetApi();
        int version=++revision;
        String value=input.trim(),prev=names[node()];
        boolean active=node()!=0;
        downloading=true;main.post(publish);
        new Thread(()->{
            try{
                String url=value.isEmpty()?Vault.open("subscription",p.getString("subscription","")):value;
                JSONArray rows=Transport.subscription(url);
                int index=0;
                if(active)for(int i=0;i<rows.length();i++)
                    if(prev.equals(rows.getJSONObject(i).getString("name")))index=i+1;
                final int current=index;
                String sealed=Vault.seal("nodes",rows.toString()),link=Vault.seal("subscription",url);
                main.post(()->{
                    if(version!=revision)return;
                    downloading=false;
                    SharedPreferences.Editor edit=p.edit().putString("subscription",link).putString("nodes",sealed)
                        .putInt("node",current).remove("proxyError");
                    if(active&&current==0){
                        edit.putBoolean("enabled",false).putString("proxyError","原节点已移除，定时已停用，请重新选择节点");
                        Schedule.cancel(activity);
                    }
                    edit.apply();
                });
            }catch(Exception e){
                String message=e instanceof Transport.Problem?e.getMessage():"更新失败，请检查 HTTPS 链接、网络和订阅有效期";
                main.post(()->{
                    if(version!=revision)return;
                    downloading=false;
                    p.edit().putString("proxyError",message).apply();publishChange();
                });
            }
        },"subscription").start();
    }

    public void refresh(){
        if(closed)return;
        catalog.execute(()->{
            try{
                List<Uri> uris=Album.list(activity);
                main.post(()->{if(!closed&&!uris.equals(items)){items=uris;change.run();}});
            }catch(RuntimeException e){main.post(()->toast("无法读取壁纸目录"));}
        });
    }
    public List<Uri> pictures(){return items;}
    public void load(Uri uri,ImageView target,boolean full){
        if(closed)return;
        Object ticket=new Object();target.setTag(R.id.request,ticket);target.setImageDrawable(null);
        loader.execute(()->{
            try{
                Bitmap image=Album.load(activity,uri,full);
                main.post(()->{if(!closed&&target.getTag(R.id.request)==ticket)target.setImageBitmap(image);});
            }catch(Exception|OutOfMemoryError e){if(full)main.post(()->toast("无法打开这张壁纸"));}
        });
    }
    public void share(Uri uri){
        Intent i=new Intent(Intent.ACTION_SEND).setType("image/jpeg").putExtra(Intent.EXTRA_STREAM,uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try{activity.startActivity(Intent.createChooser(i,"分享壁纸"));}
        catch(RuntimeException e){toast("没有可用的分享应用");}
    }
    public int afterTarget(){return p.getInt("afterTarget",0);}
    public int rotationTarget(){return p.getInt("rotationTarget",0);}
    public boolean rotationSeparate(){return p.getBoolean("rotationSeparate",false);}
    public int rotationCount(){return p.getInt("rotationCount",1);}
    public int rotationUnit(){return p.getInt("rotationUnit",1);}
    public String rotationNext(){
        if(rotationTarget()==0)return "未开启";
        return DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm",Locale.CHINA).withZone(ZoneId.systemDefault())
                .format(Instant.ofEpochMilli(p.getLong("rotationDue",0)));
    }
    public String wallpaperStatus(){return p.getString("wallStatus","暂无更换记录");}
    public String wallpaperSummary(){
        return WallpaperPolicy.summary(afterTarget(),rotationTarget(),rotationCount(),WallpaperPolicy.UNITS[rotationUnit()],rotationSeparate());
    }
    public String saveWallpaper(int after,int rotation,int count,int unit,boolean separate){
        return Rotation.save(activity,after,rotation,count,unit,separate);
    }
    private boolean settingWallpaper;
    public void applyWallpaper(Uri uri,int target){
        if(settingWallpaper){toast("正在设置壁纸");return;}
        settingWallpaper=true;
        Context app=activity.getApplicationContext();
        new Thread(()->{
            String result=WallpaperChanges.manual(app,uri,target);
            main.post(()->{settingWallpaper=false;toast(result);});
        },"manual-wallpaper").start();
    }
    public void wallpaper(Uri uri){
        try{activity.startActivity(WallpaperManager.getInstance(activity).getCropAndSetWallpaperIntent(uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));}
        catch(RuntimeException e){
            try{activity.startActivity(new Intent(Intent.ACTION_ATTACH_DATA).setDataAndType(uri,"image/jpeg")
                .putExtra("mimeType","image/jpeg").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));}
            catch(RuntimeException ex){toast("请在系统相册的流光壁纸目录中设置壁纸");}
        }
    }
    private void toast(String message){if(!closed)Toast.makeText(activity,message,Toast.LENGTH_LONG).show();}
}
