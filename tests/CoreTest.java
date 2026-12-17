package cn.shijing.wallpaper;
import java.io.*;
import java.time.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

public class CoreTest {
    static int tests;
    static void check(boolean b,String s){if(!b)throw new AssertionError(s);tests++;}
    static long ms(String s){return Instant.parse(s+"T00:00:00Z").toEpochMilli();}
    public static void main(String[] args)throws Exception{
        long start=ms("2028-01-31");
        ZoneId utc=ZoneId.of("UTC");
        check(Plan.next(start,start,1,3,utc)==ms("2028-02-29"),"leap");
        check(Plan.next(start,ms("2028-02-29"),1,3,utc)==ms("2028-03-31"),"restore day");
        check(Plan.next(start,start+100000,3,0,utc)==start+10800000,"hour");
        check(Plan.next(start,start+3600000*40L,3,0,utc)==start+3600000*42L,"skip");
        check(Plan.next(start,start,3,1,utc)==ms("2028-02-03"),"day");
        check(Plan.next(start,start,2,2,utc)==ms("2028-02-14"),"week");
        check(Plan.next(ms("2026-03-08"),ms("2026-03-08"),1,1,ZoneId.of("America/New_York"))==ms("2026-03-09")-3600000,"DST");
        for(int w=240;w<=3300;w+=37)for(int h=w;h<=5700;h+=89){
            int[] xy=Plan.size(w,h);
            int a=xy[0],b=xy[1];
            check(a%16==0&&b%16==0&&a<=3840&&b<=3840&&a*3>=b&&a*b>=655360&&a*b<=8294400,"size "+w+" "+h);
        }
        for(int m=0;m<5;m++)for(int q=0;q<(m==4?4:6);q++){
            JSONObject request=Plan.request("海边",m,q,2,1200,2608);
            check(request.getString("size").equals("1200x2608")&&request.getInt("n")==1,"phone");
            check(request.has("complexity")==(m<2),"complexity");
            check(request.getString("quality").equals(m==4&&q==3?"auto":Plan.QUALITY[q]),"quality");
            check(request.getString("prompt").startsWith("海边")&&request.getString("model").equals(Plan.IDS[m]),"params");
        }
        check(Arrays.equals(Transport.decode("{\"data\":[{\"b64_json\":\"dGVzdA==\"}]}"),"test".getBytes()),"base64");
        try{Transport.decode("{}");throw new AssertionError();}catch(Transport.Problem expected){}
        String yaml="external-controller: 0.0.0.0:1234\nproxies:\n"
            +"  - {name: 东京, type: vmess, server: example.invalid, port: 443, uuid: abc, ws-opts: {path: /ws, headers: {Host: example.invalid}}, file: evil}\n"
            +"  - {name: 香港, type: ss, server: local, port: 444, password: '00123', cipher: aes-128-gcm}\n"
            +"  - {name: fail, type: direct, server: localhost, port: 123}\n";
        JSONArray a=Nodes.parse(yaml);
        check(a.length()==2&&a.getJSONObject(1).getString("password").equals("00123"),"nodes");
        String conf=Nodes.config(a.getJSONObject(0),55555,"user:pass");
        check(!conf.contains("external-controller")&&!conf.contains("evil")&&conf.contains("ws-opts")&&conf.contains("MATCH,REJECT"),"config");
        for(String bad:new String[]{"proxies: []","<html>","!!java.util.Date {}","proxy-providers: {}"}){
            try{Nodes.parse(bad);throw new AssertionError(bad);}catch(Exception expected){}
        }
        try{Transport.subscription("http://example.invalid");throw new AssertionError();}catch(Transport.Problem expected){}
        String preview=KeyMask.preview("fixture-example123456789DEMO");
        check(preview.equals("fixture************DEMO"),"mask long key");
        check(KeyMask.preview("abc123456789").equals("abc************6789"),"mask short key");
        check(KeyMask.preview("tiny").equals(KeyMask.HIDDEN),"malformed key");
        check(KeyMask.preview("").isEmpty(),"cleared key");
        check(KeyMask.isMasked(preview)&&!KeyMask.isMasked("fixture-example123456789DEMO"),"reject preview");
        List<String> images=Arrays.asList("new","middle","old");
        check("new".equals(WallpaperPolicy.next(images,null)),"first wallpaper");
        check("middle".equals(WallpaperPolicy.next(images,"new")),"advance");
        check("new".equals(WallpaperPolicy.next(images,"old")),"wrap");
        check("new".equals(WallpaperPolicy.next(images,"removed")),"removed item");
        check(WallpaperPolicy.next(Collections.emptyList(),null)==null,"empty gallery");
        check("one".equals(WallpaperPolicy.next(Collections.singletonList("one"),"one")),"single wallpaper");
        check(!WallpaperPolicy.validSettings(1,2,0,1)&&!WallpaperPolicy.validSettings(1,2,1000,0),"invalid rotation interval");
        check(!WallpaperPolicy.validSettings(-1,1,3,1)&&!WallpaperPolicy.validSettings(2,4,3,1),"invalid target");
        check("未开启".equals(WallpaperPolicy.summary(0,0,1,"天",false)),"off by default");
        for(int after=0;after<4;after++)for(int b=0;b<4;b++)for(int unit=0;unit<5;unit++)
            check(WallpaperPolicy.validSettings(after,b,999,unit),"independent rotation targets");
        for(String bad:new String[]{"","-1","0","1000","1.5","99999999999999999"}){
            check(WallpaperPolicy.parseInterval(bad,1,8)==0,"invalid active interval");
            check(WallpaperPolicy.parseInterval(bad,0,8)==8,"always allow disabling rotation");
        }
        check(WallpaperPolicy.parseInterval("999",3,1)==999,"max interval");
        check(WallpaperPolicy.parseInterval("1",2,8)==1,"min interval");
        check(WallpaperPolicy.summary(1,2,8,"小时",false).equals("新图 → 桌面  ·  每 8 小时 → 锁屏"),"different targets");
        check(WallpaperPolicy.UNITS[4].equals("分钟")&&WallpaperPolicy.UNITS[0].equals("小时"),"stored units");
        check(!WallpaperPolicy.validSettings(0,1,1,5),"invalid rotation unit");
        check(WallpaperPolicy.nextDue(start,start,1,4)==start+60000L,"one minute");
        check(WallpaperPolicy.nextDue(start,start+17*60000L,5,4)==start+20*60000L,"skip missed minutes");
        check(WallpaperPolicy.nextDue(start,start+120000L,2,4)==start+240000L,"exact boundary");
        check(WallpaperPolicy.nextDue(start,start,999,4)==start+999*60000L,"max minutes");
        for(int u=0;u<4;u++)check(WallpaperPolicy.nextDue(start,start,1,u)==Plan.next(start,start,1,u,ZoneId.systemDefault()),"old rotation interval");
        try{Plan.next(start,start,1,4,utc);throw new AssertionError("minute units not for paid jobs");}
        catch(IllegalArgumentException expected){}
        testDualRotation();
        CreativeTest.run();
        ServiceTest.run();
        slashRegression();
        testDiagnostics();
        System.out.println("Core checks passed: "+tests);
        if(args.length>0)route(args[0]);
    }

    static void testDualRotation(){
        Random rng=new Random(161L);
        check(WallpaperPolicy.randomPair(Collections.emptyList(),null,null,rng)==null,"random empty");
        for(List<String> one:Arrays.asList(Collections.singletonList("x"),Arrays.asList("x","x"))){
            WallpaperPolicy.Pair<String> pair=WallpaperPolicy.randomPair(one,"x",null,rng);
            check("x".equals(pair.home)&&"x".equals(pair.lock),"share only image");
        }
        List<String> two=Arrays.asList("a","b");
        WallpaperPolicy.Pair<String> swapped=WallpaperPolicy.randomPair(two,"a","b",rng);
        check("b".equals(swapped.home)&&"a".equals(swapped.lock),"swap both images");
        for(int size=2;size<=5;size++){
            List<String> album=Collections.unmodifiableList(Arrays.asList("a","b","c","d","e").subList(0,size));
            List<String> history=new ArrayList<>(album);
            history.add(null);
            history.add("removed");
            Set<String> seen=new HashSet<>();
            for(String home:history)for(String lock:history){
                for(int i=0;i<12;i++){
                    WallpaperPolicy.Pair<String> pair=WallpaperPolicy.randomPair(album,home,lock,rng);
                    check(album.contains(pair.home)&&album.contains(pair.lock)&&!pair.home.equals(pair.lock),"different local images");
                    int repeats=(pair.home.equals(home)?1:0)+(pair.lock.equals(lock)?1:0);
                    int unavoidable=size==2&&album.contains(home)&&home.equals(lock)?1:0;
                    check(repeats==unavoidable,"avoid previous image on each screen");
                    if(home==null&&lock==null)seen.add(pair.home+pair.lock);
                }
            }
            check(seen.size()>=size,"varied random pairs");
        }
        check(WallpaperPolicy.summary(0,3,5,"分钟",false).endsWith("（同一张图）"),"shared summary");
        check(WallpaperPolicy.summary(0,3,5,"分钟",true).endsWith("（各自随机）"),"random summary");
        for(int target=0;target<3;target++)
            check(WallpaperPolicy.summary(3,target,5,"分钟",true).equals(WallpaperPolicy.summary(3,target,5,"分钟",false)),"dual mode only");
    }

    static JSONObject anytls()throws Exception{
        return Nodes.parse("proxies: [{name: local, type: anytls, server: 127.0.0.1, port: 443, password: 'a/b==', alpn: [h2, http/1.1], sni: example.org, udp: true}]").getJSONObject(0);
    }
    static void slashRegression()throws Exception{
        String config=Nodes.config(anytls(),32132,"local:fake");
        check(config.contains("http/1.1")&&config.contains("a/b=="),"Android YAML escape");
        check(Nodes.forYaml("http\\/1.1").equals("http/1.1"),"escaped slash");
        JSONObject sample=new JSONObject().put("ws-opts",new JSONObject().put("path","/proxy/abc?u=1"))
            .put("password","a\\/b/\"/\n/c").put("name","test");
        String input=sample.toString();
        JSONObject roundtrip=new JSONObject(Nodes.forYaml(input));
        check(roundtrip.getString("password").equals(sample.getString("password")),"literal backslash");
        check(roundtrip.getJSONObject("ws-opts").getString("path").equals("/proxy/abc?u=1"),"WebSocket path");
        check(Nodes.forYaml("\\\\/").equals("\\\\/"),"preserve backslash before raw slash");
        check(Nodes.forYaml("\\\\\\/").equals("\\\\/"),"preserve backslash before escaped slash");
        check("配置解析失败".equals(Transport.startupError("yaml: found unknown escape character private-value")),"no log disclosure");
    }
    static void testDiagnostics()throws Exception{
        String[] names={"直连","Tokyo 🇯🇵","香港 01","Tokyo 2"};
        check(Diagnostics.targets(names,-1,"").equals(Arrays.asList(1,2,3)),"batch excludes direct");
        check(Diagnostics.targets(names,-1," tOKYo ").equals(Arrays.asList(1,3)),"filtered latency");
        check(Diagnostics.targets(names,-1,"lost").isEmpty(),"not found");
        check(Diagnostics.targets(names,0,"").equals(Arrays.asList(0)),"direct");
        check(Diagnostics.targets(names,4,"").isEmpty(),"invalid index");
        for(String model:Plan.IDS){
            okhttp3.Request r=Transport.modelRequest("dummy",model);
            check(r.url().toString().equals("https://api.openai.com/v1/models/"+model)
                &&r.method().equals("GET")&&r.body()==null&&"Bearer dummy".equals(r.header("Authorization")),"model GET");
            Transport.checkModel(200,new JSONObject().put("object","model").put("id",model).toString(),model);
        }
        for(int status:new int[]{200,401,403,404,429,503}){
            try{Transport.checkModel(status,"private-content","model");throw new AssertionError("bad model");}
            catch(Transport.Problem e){check(!e.getMessage().contains("private-content"),"sensitive text");}
        }
        check(Transport.rateError("{\"error\":{\"code\":\"insufficient_quota\"}}").contains("额度不足"),"billing");
        check(Transport.rateError("{\"error\":{\"code\":\"rate_limit_exceeded\"}}").contains("过于频繁"),"rate");
        BlockingQueue<Runnable> ui=new LinkedBlockingQueue<>();
        Diagnostics d=new Diagnostics(new File("."),new File("."),ui::add);
        try{
            check(d.testNodes(names,-1,"Tokyo",JSONArray::new)==null&&d.testingNodes(),"start test");
            check(d.latencyState(1)==1&&d.latencyState(2)==0,"waiting");
            Runnable old=ui.poll(4,TimeUnit.SECONDS);
            d.cancelTests();
            old.run();
            check(!d.testingNodes()&&d.latencyState(1)==0&&d.summary.contains("已停止"),"late reply");
            d.testNodes(names,-1,"",JSONArray::new);
            for(int i=0;i<4;i++)ui.poll(4,TimeUnit.SECONDS).run();
            check(!d.testingNodes()&&d.latencyState(2)==3&&d.summary.contains("3/3"),"error completion");
            d.testApi(()->{throw new IOException("secret-value");},"model","fake",0,JSONArray::new);
            ui.poll(4,TimeUnit.SECONDS).run();
            check(!d.testingApi()&&d.apiFailed&&!d.apiResult.contains("secret-value"),"api error safe");
            d.reset();
            check(!d.apiFailed&&d.latencyState(2)==0,"reset");
        }finally{d.close();}
    }
    static void route(String core)throws Exception{
        try(Transport probe=new Transport()){
            probe.route(new File(core),new File("build/local-proxy"),anytls());
            System.out.println("AnyTLS with ALPN http/1.1 loaded by Mihomo");
        }
        try(ServerSocket upstream=new ServerSocket(0,1,InetAddress.getByName("127.0.0.1"));Transport proxy=new Transport()){
            upstream.setSoTimeout(10000);
            FutureTask<String> capture=new FutureTask<>(()->{
                try(Socket request=upstream.accept()){
                    request.setSoTimeout(3500);
                    BufferedReader r=new BufferedReader(new InputStreamReader(request.getInputStream()));
                    StringBuilder s=new StringBuilder();String line;
                    while((line=r.readLine())!=null&&!line.isEmpty())s.append(line).append("\n");
                    request.getOutputStream().write("HTTP/1.1 403 Forbidden\r\nContent-Length: 0\r\n\r\n".getBytes());
                    return s.toString();
                }
            });
            new Thread(capture).start();
            JSONObject node=Nodes.parse("proxies: [{name: local, type: http, server: 127.0.0.1, port: "+upstream.getLocalPort()+"}]").getJSONObject(0);
            proxy.route(new File(core),new File("build/local-proxy"),node);
            try{proxy.image("fake-test-value",new JSONObject());throw new AssertionError("unexpected success");}
            catch(IOException expected){}
            String headers=capture.get(12,TimeUnit.SECONDS);
            check(headers.contains("CONNECT api.openai.com:443")&&!headers.contains("fake-test-value"),"route");
            System.out.println("Local proxy test passed (Mihomo -> local HTTP mock, no external API call)");
        }
    }
}
