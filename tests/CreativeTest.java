package cn.shijing.wallpaper;

import java.util.*;
import org.json.*;
import static cn.shijing.wallpaper.CoreTest.check;

final class CreativeTest {
    static final Random rng=new Random(74991);
    static void invalid(Creative.Config c)throws Exception{
        try{c.validate("");throw new AssertionError("accepted invalid config");}
        catch(Transport.Problem expected){}
    }
    static void run()throws Exception{
        Creative.Config c=Creative.Config.read(null);
        JSONArray history=new JSONArray();
        check(!c.expands()&&c.mode==0,"upgrade is fixed");
        check(Creative.choose(c,"{原文}",null,history,rng).text.equals("{原文}"),"fixed untouched");
        invalid(c);
        check(!c.review(),"ordinary modes do not need AI");
        c.mode=1;
        JSONObject legacy=new JSONObject(c.encode());
        legacy.remove("expandLibrary");
        check(!Creative.Config.read(legacy.toString()).expands(),"no paid opt-in on upgrade");
        for(int policy=0;policy<=2;policy++){
            c.order=policy;
            String cursor=null;
            for(int cycle=0;cycle<5;cycle++){
                String before=Creative.upcoming(c,cursor,2525L);
                StringBuilder actual=new StringBuilder();
                for(int step=0;step<3;step++){
                    Creative.Pick preview=Creative.plan(c,"",cursor,history,2525L);
                    Creative.Pick restored=Creative.plan(Creative.Config.read(c.encode()),"",cursor,history,2525L);
                    check(preview.progress.equals(restored.progress)&&preview.text.equals(restored.text),"stable preview across restart");
                    if(step!=0)actual.append(" → ");
                    actual.append(restored.theme);
                    cursor=restored.progress;
                }
                check(before.equals(actual.toString()),"queue matches successful draws");
            }
        }
        c.expandLibrary=true;
        check(Creative.Config.read(c.encode()).expands(),"library AI saved");
        Creative.Pick theme=Creative.plan(c,"",null,history,27L);
        String id=Inspiration.identity(c,theme);
        check("edited".equals(Inspiration.forImage(null,null,c,theme,history,false,id," edited ")),"confirmed prompt bypasses expansion");
        Creative.Pick advanced=Creative.plan(c,"",theme.progress,history,27L);
        try{Inspiration.confirmed(c,advanced,id,"edited");throw new AssertionError("accepted stale queue item");}
        catch(Transport.Problem expected){}
        c.expandLibrary=false;
        check(!c.review()&&!c.expands(),"library optional AI");
        check(theme.text.equals(Inspiration.forImage(null,null,c,theme,history,true,null,null)),"ordinary scheduled library");
        c.mode=3;
        Creative.Pick ai=new Creative.Pick("sunset","AI");
        String signature=Inspiration.identity(c,ai);
        for(String text:new String[]{null,"","   "}){
            try{Inspiration.forImage(null,null,c,ai,history,false,signature,text);throw new AssertionError("empty review");}
            catch(Transport.Problem expected){}
        }
        try{Inspiration.forImage(null,null,c,ai,history,false,null,"unreviewed");throw new AssertionError("missing approval");}
        catch(Transport.Problem expected){}
        check("approved".equals(Inspiration.forImage(null,null,c,ai,history,false,signature,"approved")),"no second text request");
        c.strength=0;
        check(c.review()&&!c.expands()&&"sunset".equals(Inspiration.forImage(null,null,c,ai,history,true,null,null)),"zero percent skips expansion");
        check(!signature.equals(Inspiration.identity(c,ai)),"strength invalidates preview");
        c.strength=75;c.mode=1;
        for(int order=0;order<=2;order++){
            c.order=order;
            String progress=null,prev=null;
            Set<String> seen=new HashSet<>();
            for(int i=0;i<30;i++){
                Creative.Pick p=Creative.choose(Creative.Config.read(c.encode()),"",progress,history,rng);
                if(order==1)check(c.entries.get(i%3).text.equals(p.text),"sequential cursor");
                if(i%3==0)seen.clear();
                check(!p.text.equals(prev)&&seen.add(p.text),"round uniqueness");
                prev=p.text;progress=p.progress;
            }
        }
        c.order=1;
        Creative.Pick first=Creative.choose(c,"",null,history,rng);
        check(Creative.choose(c,"",null,history,rng).text.equals(first.text),"preview does not advance");
        c.entries.remove(0);
        check(Creative.choose(c,"",first.progress,history,rng).text.equals(c.entries.get(0).text),"library change resets");
        c.entries.clear();invalid(c);
        c.entries.add(new Creative.Entry("one","single",1));
        c.order=0;
        check(Creative.choose(c,"",null,history,rng).text.equals("single"),"single");
        c.entries.add(new Creative.Entry("copy","single",1));invalid(c);
        c.entries.set(1,new Creative.Entry("two","heavy",99));
        c.unique=false;c.order=2;
        int heavy=0;
        for(int i=0;i<300;i++)if(Creative.choose(c,"",null,history,rng).text.equals("heavy"))heavy++;
        check(heavy>275,"weights");
        c.mode=2;c.template="{风格}里的{场景}，{风格}";
        c.variables="风格=漫画|水彩\n场景=海边|雪山";
        Set<String> seen=new HashSet<>();
        for(int i=0;i<4;i++){
            Creative.Pick p=Creative.choose(c,"",null,history,rng);
            check(p.text.substring(0,2).equals(p.text.substring(p.text.length()-2)),"repeated token");
            check(seen.add(p.text),"small template alternatives");
            history=Creations.append(history,p,"","local");
        }
        c.template="{测试}";
        for(String bad:new String[]{"场景=雪","测试=雨|","测试=雨\n测试=雪","测试={测试}","测试="}){
            c.variables=bad;invalid(c);
        }
        c.variables="测试=$1|$1";
        check("$1".equals(Creative.choose(c,"",null,history,rng).text),"literal replacement");
        c.template="无变量";invalid(c);
        c.template="{测试";invalid(c);
        c=new Creative.Config();c.mode=2;
        Creative.Pick a=Creative.choose(c,"",null,history,rng);
        history=Creations.append(history,a,"","local");
        Creative.Pick b=Creative.choose(c,"",null,history,rng);
        for(Iterator<String> it=a.choices.keys();it.hasNext();){
            String k=it.next();check(!a.choices.getString(k).equals(b.choices.getString(k)),"vary recent values");
        }
        int[] colors=new int[72];
        String black=Creations.fingerprint(colors);
        Arrays.fill(colors,0xffffffff);
        String white=Creations.fingerprint(colors);
        check(!Creations.similar(black,white)&&Creations.similar(white,white),"color gate");
        check(!Creations.similar("","")&&!Creations.similar("garbage",white),"bad hash");
        check(Creations.similar("ffffffffffffffff-35-20-60","fffffffffffffff0-37-28-59"),"unsigned hash");
        check(!Creations.similar("0-35-20-60","fffffffffffffff0-37-28-59"),"different structures");
        for(int i=0;i<14;i++)history=Creations.append(history,new Creative.Pick("image "+i,"固定"),white,"private");
        check(history.length()==10&&history.getJSONObject(0).has("similar")&&Creations.format(history).contains("可能相似"),"history limit");
        c.mode=3;c.strength=0;
        check(!c.expands()&&Creative.choose(c,"方向",null,history,rng).text.equals("方向"),"0% no extra call");
        c.strength=75;
        JSONObject payload=Inspiration.request(c,"海边",history,rng);
        JSONObject user=new JSONObject(payload.getString("input"));
        check(c.expands()&&!payload.getBoolean("store")&&user.getJSONArray("recent").length()==10,"history for expansion");
        check(!payload.toString().contains("private")&&!payload.toString().contains(white)&&user.getString("direction").equals("海边"),"text only");
        check(payload.getString("instructions").contains("75%")&&payload.getString("model").equals(Creative.MODEL),"model and strength");
        c.textModel="custom";
        check(!Inspiration.request(c,"text",history,rng).has("reasoning"),"custom model");
        JSONObject chunk=new JSONObject().put("type","output_text").put("text","新图");
        JSONObject msg=new JSONObject().put("type","message").put("role","assistant").put("content",new JSONArray().put(chunk));
        JSONObject resp=new JSONObject().put("status","completed").put("output",new JSONArray().put(new JSONObject().put("type","reasoning")).put(msg));
        check("新图".equals(Inspiration.decode(200,resp.toString())),"message parsing");
        for(String status:new String[]{"failed","incomplete","queued"}){
            try{Inspiration.decode(200,resp.put("status",status).toString());throw new AssertionError(status);}
            catch(Transport.Problem expected){}
        }
        resp.put("status","completed");
        chunk.put("type","refusal");
        try{Inspiration.decode(200,resp.toString());throw new AssertionError("refusal");}catch(Transport.Problem expected){}
        for(int code:new int[]{200,400,401,403,404,429,500}){
            try{Inspiration.decode(code,"private-raw");throw new AssertionError("error");}
            catch(Transport.Problem expected){check(!expected.getMessage().contains("private-raw"),"safe error");}
        }
    }
}
