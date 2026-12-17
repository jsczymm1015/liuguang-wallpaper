package cn.shijing.wallpaper;

import java.util.*;
import org.json.*;
import okhttp3.Request;
import static cn.shijing.wallpaper.ServiceProfile.*;
import static cn.shijing.wallpaper.CoreTest.check;

final class ServiceTest {
    static ServiceProfile profile(boolean image,int kind)throws Exception{
        return ServiceProfile.create(image?"image":"text",image,kind,"test",defaultBase(kind)+"/","example-id","");
    }
    static void run()throws Exception{
        for(String value:new String[]{"http://example.org/v1","https://user:key@example.org/v1","https://example.org/?key=txt",
                "https://example.org/#key","https://example.org/chat/completions","file:///etc/passwd","https://bad.example:99999"}){
            try{canonical(value);throw new AssertionError("unsafe address");}catch(Transport.Problem expected){}
        }
        ServiceProfile old=profile(true,COMPAT).bind("prefix********suffix","sealed");
        ServiceProfile same=profile(true,COMPAT);
        check(same.reusable(old),"same scope");
        check(!profile(true,GEMINI).reusable(old),"protocol change requires new key");
        check(!ServiceProfile.create("image",true,COMPAT,"test","https://other.example/v1","id","").reusable(old),"host changed");
        check(!ServiceProfile.create("image",true,COMPAT,"test","https://api.openai.com/custom","id","").reusable(old),"path changed");
        String encoded=encode(Arrays.asList(old,profile(false,GEMINI).bind("secret","second-blob")));
        check(!encoded.contains("prefix")&&!encoded.contains("secret"),"mask not persisted");
        Map<String,Object> state=new HashMap<>();
        state.put("profiles",encoded);
        check(selected(state,true)==null&&selected(state,false)==null,"default unchanged");
        state.put("imageService","image");state.put("textService","text");
        check(selected(state,true).cipher.equals("sealed")&&selected(state,false).cipher.equals("second-blob"),"separate tokens");
        state.put("imageService","text");
        try{selected(state,true);throw new AssertionError("mixed roles");}catch(Transport.Problem expected){}
        state.put("imageService","missing");
        try{selected(state,true);throw new AssertionError("unwanted fallback");}catch(Transport.Problem expected){}
        JSONObject img=Plan.request("竖屏",0,1,2,1200,2608);
        Creative.Config c=new Creative.Config();c.mode=3;
        JSONObject text=Inspiration.request(c,"今日方向",new JSONArray(),new Random(51));
        String sample="{\"choices\":[{\"message\":{\"content\":\"ok\"}}]}";
        for(boolean image:new boolean[]{true,false})for(int kind:kinds(image)){
            ServiceProfile p=profile(image,kind);
            JSONObject source=image?img:text;
            Request req=ModelApi.request(p,"test-token",source);
            check(req.method().equals("POST")&&req.url().host().equals(p.host())&&req.url().isHttps(),"service origin");
            check(!req.url().toString().contains("test-token"),"no credential in URL");
            check(kind==GEMINI?"test-token".equals(req.header("x-goog-api-key")):kind==CLAUDE?
                "test-token".equals(req.header("x-api-key")):"Bearer test-token".equals(req.header("Authorization")),"auth header");
            check(kind!=GEMINI&&kind!=CLAUDE||req.header("Authorization")==null,"auth exclusivity");
            Request info=ModelApi.request(p,"test-token",null);
            check("GET".equals(info.method())&&info.body()==null,"test no generation");
            check(ModelApi.test(p,kind==GEMINI?"{\"name\":\"models/example-id\"}":"{\"data\":[{\"id\":\"example-id\"}]}").contains("成功"),"test response");
            JSONObject body=ModelApi.body(p,source);
            check(!body.has("complexity")&&!body.has("quality")&&body.toString().contains(image?"竖屏":"今日方向"),"custom payload");
            if(image){
                String result="{\"data\":[{\"b64_json\":\"dGVzdA==\"}]}";
                if(kind==GEMINI)result="{\"candidates\":[{\"content\":{\"parts\":[{\"inlineData\":{\"data\":\"dGVzdA==\"}}]}}]}";
                if(kind==SILICON)result="{\"images\":[{\"url\":\"https://cdn.example.org/p.png\"}]}";
                if(kind==BAILIAN)result="{\"output\":{\"choices\":[{\"message\":{\"content\":[{\"image\":\"https://cdn.example.org/p.png\"}]}}]}}";
                ModelApi.Picture pic=ModelApi.picture(p,result);
                check((kind==BAILIAN||kind==SILICON)?"cdn.example.org".equals(pic.url.host()):Arrays.equals(pic.bytes,new byte[]{116,101,115,116}),"image decoding");
            }else{
                String result=sample;
                if(kind==GEMINI)result="{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"ok\"}]}}]}";
                if(kind==CLAUDE)result="{\"content\":[{\"type\":\"text\",\"text\":\"ok\"}]}";
                if(kind==BAILIAN)result="{\"output\":{\"choices\":[{\"message\":{\"content\":[{\"text\":\"ok\"}]}}]}}";
                if(kind==RESPONSES)result="{\"status\":\"completed\",\"output\":[{\"role\":\"assistant\",\"type\":\"message\",\"content\":[{\"type\":\"output_text\",\"text\":\"ok\"}]}]}";
                check("ok".equals(ModelApi.text(p,result)),"text parsing");
            }
        }
        for(String link:new String[]{"http://cdn.example.org/img","https://127.0.0.1/x","file:///tmp/a","https://a:b@example.org/x"}){
            try{ModelApi.picture(same,new JSONObject().put("data",new JSONArray().put(new JSONObject().put("url",link))).toString());throw new AssertionError("unsafe image URL");}
            catch(Transport.Problem expected){}
        }
        String route=Nodes.config(CoreTest.anytls(),34129,"local:fake","first.example.org","other.example.org");
        check(route.contains("DOMAIN,first.example.org,outbound")&&route.contains("DOMAIN,other.example.org,outbound")&&route.contains("MATCH,REJECT")&&!route.contains("api.openai.com"),"limit proxy destinations");
        try{Nodes.config(CoreTest.anytls(),34129,"local:fake","example.org,MATCH");throw new AssertionError("rule injection");}catch(IllegalArgumentException expected){}
    }
}
