package cn.shijing.wallpaper;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ScheduledFuture;
import okhttp3.*;
import org.json.*;

final class Transport implements AutoCloseable {
    static class Problem extends IOException {
        Problem(String message){super(message);}
    }
    private volatile Process core;
    private volatile Call active;
    private volatile boolean canceled;
    private static final String MODELS_URL="https://api.openai.com/v1/models/";
    private static final class HandshakeComplete extends IOException {}
    private final OkHttpClient.Builder builder=new OkHttpClient.Builder()
        .connectTimeout(25,TimeUnit.SECONDS).readTimeout(6,TimeUnit.MINUTES)
        .callTimeout(7,TimeUnit.MINUTES).retryOnConnectionFailure(false)
        .followRedirects(false).proxy(Proxy.NO_PROXY);

    void route(File binary,File dir,JSONObject node)throws Exception {
        route(binary,dir,node,"api.openai.com");
    }
    void route(File binary,File dir,JSONObject node,String... hosts)throws Exception {
        if(canceled)throw new InterruptedIOException();
        String secret=UUID.randomUUID().toString();
        InetAddress local=InetAddress.getByName("127.0.0.1");
        int port;
        try(ServerSocket temp=new ServerSocket(0,1,local)){port=temp.getLocalPort();}
        dir.mkdirs();
        String config=Nodes.config(node,port,"local:"+secret,hosts);
        try{
            core=new ProcessBuilder(binary.getAbsolutePath(),"-d",dir.getAbsolutePath(),"-f","-")
                .directory(dir).redirectErrorStream(true).start();
        }catch(IOException e){throw new Problem("内核启动失败");}
        // Silent during normal operation. Inspect a bounded error only AFTER
        // exit: a reader blocked on the live process pipe can block destroy().
        try(OutputStream pipe=core.getOutputStream()){pipe.write(config.getBytes(StandardCharsets.UTF_8));}
        catch(IOException e){throw startupProblem("内核读取失败");}
        InetSocketAddress address=new InetSocketAddress(local,port);
        for(int i=0;i<100&&!canceled&&core.isAlive();i++){
            try(Socket s=new Socket()){
                s.connect(address,120);
                builder.proxy(new Proxy(Proxy.Type.HTTP,address)).proxyAuthenticator((r,response)->{
                    if(response.request().header("Proxy-Authorization")!=null)return null;
                    return response.request().newBuilder().header("Proxy-Authorization",Credentials.basic("local",secret)).build();
                });
                return;
            }catch(IOException e){Thread.sleep(60);}
        }
        if(canceled)throw new InterruptedIOException();
        if(core.isAlive())throw new Problem("内核启动超时");
        throw startupProblem("内核退出 "+core.exitValue());
    }
    private Problem startupProblem(String fallback){
        try{
            InputStream in=core.getInputStream();
            int length=Math.min(8192,in.available());
            if(length>0){
                byte[] buf=new byte[length];
                int n=in.read(buf);
                if(n>0){
                    String safe=startupError(new String(buf,0,n,StandardCharsets.UTF_8));
                    if(safe!=null)return new Problem(safe);
                }
            }
        }catch(IOException ignored){}
        return new Problem(fallback);
    }
    static String startupError(String raw){
        String line=raw.toLowerCase(Locale.ROOT);
        if(line.contains("yaml:")||line.contains("unmarshal"))return "配置解析失败";
        if(line.contains("unsupported")||line.contains("not supported"))return "协议不支持";
        if(line.contains("address already in use"))return "端口占用";
        if(line.contains("permission denied"))return "权限受限";
        if(line.contains("proxy 0")||line.contains("proxy[0]"))return "节点参数错误";
        return null;
    }
    static String read(Response r,int max)throws IOException {
        return new String(readBytes(r,max),StandardCharsets.UTF_8);
    }
    private static byte[] readBytes(Response r,int max)throws IOException {
        if(r.body()==null||r.body().contentLength()>max)throw new Problem("返回内容为空或过大");
        try(InputStream in=r.body().byteStream(); ByteArrayOutputStream b=new ByteArrayOutputStream()){
            byte[] buf=new byte[16384]; int n;
            while((n=in.read(buf))!=-1){
                if(b.size()+n>max)throw new Problem("返回内容过大，请调低画质或精简订阅");
                b.write(buf,0,n);
            }
            return b.toByteArray();
        }
    }
    static JSONArray subscription(String link)throws Exception{
        HttpUrl url=HttpUrl.parse(link);
        if(url==null||!url.isHttps()||!url.username().isEmpty()||!url.password().isEmpty())
            throw new Problem("请输入有效的 HTTPS 订阅链接");
        OkHttpClient client=new OkHttpClient.Builder().proxy(Proxy.NO_PROXY)
            .followSslRedirects(false).callTimeout(40,TimeUnit.SECONDS).build();
        Request request=new Request.Builder().url(url).header("User-Agent","clash.meta/1.19.35").build();
        try(Response response=client.newCall(request).execute()){
            if(!response.isSuccessful())throw new Problem("订阅下载失败 · HTTP "+response.code());
            String yaml=read(response,2*1024*1024);
            try{return Nodes.parse(yaml);}
            catch(Exception e){throw new Problem("没有可用节点，请检查是否为含 proxies 列表的 Clash YAML");}
        }
    }
    // Connect through the same route as generation. The network interceptor runs
    // after hostname/certificate verification and before HTTP request bytes.
    private static final ScheduledThreadPoolExecutor TIMER=new ScheduledThreadPoolExecutor(1,r->{
        Thread t=new Thread(r,"probe-deadline");
        t.setDaemon(true);
        return t;
    });
    static {TIMER.setRemoveOnCancelPolicy(true);}
    private volatile boolean expired;
    long latency() throws IOException {
        ScheduledFuture<?> cutoff=TIMER.schedule(()->{
            expired=true;
            cancel();
        },11,TimeUnit.SECONDS);
        try{return handshake();}
        catch(IOException e){if(expired)throw new InterruptedIOException();throw e;}
        finally{cutoff.cancel(false);}
    }
    private long handshake() throws IOException {
        OkHttpClient client=diagnosticClient(9).addNetworkInterceptor(chain->{
            if(chain.connection()==null||chain.connection().handshake()==null)
                throw new Problem("TLS 未建立");
            throw new HandshakeComplete();
        }).build();
        Request target=new Request.Builder().url(MODELS_URL).head().build();
        long start=System.nanoTime();
        try(Response ignored=call(client,target)){
            throw new Problem("测速失败");
        }catch(HandshakeComplete ok){
            return elapsed(start);
        }finally{client.connectionPool().evictAll();}
    }
    private OkHttpClient.Builder diagnosticClient(int seconds){
        return builder.connectTimeout(seconds,TimeUnit.SECONDS).readTimeout(seconds,TimeUnit.SECONDS)
                .callTimeout(seconds,TimeUnit.SECONDS);
    }
    private static long elapsed(long start){
        return Math.max(1,TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start));
    }
    private Response call(OkHttpClient client,Request request)throws IOException{
        active=client.newCall(request);
        if(canceled)throw new InterruptedIOException();
        return active.execute();
    }
    void cancel(){
        canceled=true;
        Process process=core;
        if(process!=null&&process.isAlive())process.destroyForcibly();
        Call call=active;
        if(call!=null)call.cancel();
    }
    static Request modelRequest(String key,String model){
        return new Request.Builder().url(MODELS_URL+model).get()
            .header("Authorization","Bearer "+key).header("Connection","close").build();
    }
    long testApi(String key,String model)throws IOException{
        Request request=modelRequest(key,model);
        OkHttpClient client=diagnosticClient(18).build();
        long start=System.nanoTime();
        try(Response r=call(client,request)){
            checkModel(r.code(),read(r,128*1024),model);
            return elapsed(start);
        }finally{client.connectionPool().evictAll();}
    }
    static void checkModel(int status,String response,String model)throws Problem {
        if(status==200){
            try{
                JSONObject record=new JSONObject(response);
                if("model".equals(record.optString("object"))&&model.equals(record.optString("id")))return;
            }catch(JSONException ignored){}
            throw new Problem("响应异常，未能确认模型");
        }
        switch(status){
            case 401:throw new Problem("401 · 密钥验证失败，请检查 API Key");
            case 403:throw new Problem("403 · 无查询权限，请检查模型读取权限、组织或地区");
            case 404:throw new Problem("404 · 找不到模型或当前项目无权访问");
            case 429:throw new Problem(rateError(response));
            default:throw new Problem("模型查询失败 · HTTP "+status);
        }
    }
    static String rateError(String body){
        try{
            JSONObject e=new JSONObject(body).getJSONObject("error");
            String code=e.optString("code");
            if("insufficient_quota".equals(code)||"insufficient_quota".equals(e.optString("type"))
                    ||"billing_hard_limit_reached".equals(code))return "429 · 额度不足，请查看余额和账单";
            if("rate_limit_exceeded".equals(code))return "429 · 请求过于频繁，请稍后再试";
        }catch(JSONException ignored){}
        return "429 · 请求受限，请检查用量或稍后再试";
    }
    static String failure(Exception e){
        if(e instanceof Problem)return e.getMessage();
        if(e instanceof InterruptedIOException)return "超时";
        if(e instanceof javax.net.ssl.SSLException)return "TLS 验证失败";
        if(e instanceof UnknownHostException)return "域名解析失败";
        return "连接失败";
    }
    private ServiceProfile textService;
    void useText(ServiceProfile service){textService=service;}
    private String custom(ServiceProfile p,String key,JSONObject source)throws Problem{
        try{
            Request req=ModelApi.request(p,key,source);
            int timeout=source==null?18:p.image?420:85;
            OkHttpClient client=builder.build().newBuilder().callTimeout(timeout,TimeUnit.SECONDS).build();
            try(Response r=call(client,req)){
                ModelApi.check(r.code());
                return read(r,source==null?3*1024*1024:p.image?28*1024*1024:512*1024);
            }
        }catch(Problem e){throw e;}
        catch(Exception e){throw new Problem(p.name+" · "+failure(e));}
    }
    String testProfile(ServiceProfile p,String key)throws Problem{
        return ModelApi.test(p,custom(p,key,null));
    }
    ModelApi.Picture picture(ServiceProfile p,String key,JSONObject source)throws Problem{
        return ModelApi.picture(p,custom(p,key,source));
    }
    byte[] download(HttpUrl url)throws IOException{
        // A new request and a separate tunnel, without an API key or an authorization redirect.
        Request request=new Request.Builder().url(url).get().build();
        try(Response r=call(builder.build(),request)){
            if(!r.isSuccessful())throw new Problem("图片已生成，下载失败 · HTTP "+r.code());
            return readBytes(r,20*1024*1024);
        }
    }
    String expand(String key,JSONObject body)throws Problem{
        if(textService!=null)return ModelApi.text(textService,custom(textService,key,body));
        Request request=new Request.Builder().url("https://api.openai.com/v1/responses")
            .header("Authorization","Bearer "+key).header("Connection","close")
            .post(RequestBody.create(body.toString(),MediaType.get("application/json; charset=utf-8"))).build();
        OkHttpClient client=builder.build().newBuilder().callTimeout(85,TimeUnit.SECONDS).build();
        try(Response r=call(client,request)){
            return Inspiration.decode(r.code(),read(r,512*1024));
        }catch(Problem e){throw e;}
        catch(IOException e){throw new Problem("AI 扩写连接失败，未请求图片，请检查网络或节点");}
    }
    byte[] image(String key,JSONObject body)throws Exception{
        Request request=new Request.Builder().url("https://api.openai.com/v1/images/generations")
            .header("Authorization","Bearer "+key).header("Connection","close")
            .post(RequestBody.create(body.toString(),MediaType.get("application/json; charset=utf-8"))).build();
        try(Response r=builder.build().newCall(request).execute()){
            if(!r.isSuccessful()){
                switch(r.code()){
                    case 401:throw new Problem("API Key 无效，请在设置中更换");
                    case 403:throw new Problem("无访问权限，请检查账号验证、地区或模型权限");
                    case 404:throw new Problem("当前账号无法使用此模型，请尝试切换");
                    case 429:throw new Problem(rateError(read(r,128*1024)));
                    case 400:throw new Problem("请求被拒绝，请检查提示词、模型参数与账户余额");
                    default:throw new Problem("图片接口错误 · HTTP "+r.code());
                }
            }
            return decode(read(r,20*1024*1024));
        }
    }
    static byte[] decode(String json)throws Problem {
        try{return Base64.getDecoder().decode(new JSONObject(json).getJSONArray("data").getJSONObject(0).getString("b64_json"));}
        catch(Exception e){throw new Problem("接口未返回有效图片");}
    }
    public void close(){
        if(core!=null){
            // Every instance owns one ephemeral worker. A finished test/request
            // has no remaining traffic to flush or shared connections to retain.
            if(core.isAlive())core.destroyForcibly();
            try{core.waitFor(500,TimeUnit.MILLISECONDS);}
            catch(InterruptedException e){Thread.currentThread().interrupt();}
        }
    }
}
