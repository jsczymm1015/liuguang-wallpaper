package cn.shijing.wallpaper;

import java.util.*;
import java.util.regex.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import org.json.*;

// Pure planning code. Only the caller that successfully saves an image commits the proposed cursor.
final class Creative {
    static final String MODEL="gpt-6.1-terra";
    static final String[] MODES={"固定","主题轮换","动态变量","AI 创作"};
    static final int LIMIT=10;
    static final class Entry {
        final String name,text;
        final int weight;
        Entry(String name,String text,int weight){this.name=name.trim();this.text=text.trim();this.weight=weight;}
        JSONObject json()throws JSONException{return new JSONObject().put("name",name).put("text",text).put("weight",weight);}
    }
    static final class Config {
        int mode=0,order=1,strength=75;
        boolean unique=true,expandLibrary=false;
        String textModel=MODEL;
        String template="日系动画电影风格，{发色}少女穿着{服装}，置身{场景}，{时间}，{天气}，{构图}，自然柔和的光影。";
        String variables="发色=银发|黑发|浅粉发|蓝发\n服装=白色连衣裙|针织衫|浅色风衣|浴衣\n场景=海边车站|林间神社|花田|湖畔小镇\n时间=清晨|黄昏|深夜|午后\n天气=晴空|细雨|薄雾|飘雪\n构图=侧面近景|环境远景|俯视构图|低角度仰拍";
        ArrayList<Entry> entries=new ArrayList<>(Arrays.asList(
            new Entry("海风","日系动画电影画面，白裙少女站在临海车站，海风吹动裙摆，远方的蓝天与积雨云。",1),
            new Entry("雪夜","日系手绘，山间小镇的冬夜，橙色路灯照亮飘落的雪，远处列车驶过高架桥。",1),
            new Entry("星河","水彩插画，露营地上空的银河，杉林和宁静湖面的星光倒影，深蓝与银紫色。",1)));
        JSONArray library()throws JSONException{
            JSONArray a=new JSONArray();
            for(Entry e:entries)a.put(e.json());
            return a;
        }
        String encode()throws JSONException{
            return new JSONObject().put("mode",mode).put("order",order).put("unique",unique).put("expandLibrary",expandLibrary)
                .put("strength",strength).put("textModel",textModel.trim()).put("template",template)
                .put("variables",variables).put("entries",library()).toString();
        }
        static Config read(String raw)throws JSONException{
            Config c=new Config();
            if(raw==null||raw.isEmpty())return c;
            JSONObject o=new JSONObject(raw);
            c.mode=o.getInt("mode");c.order=o.getInt("order");c.unique=o.getBoolean("unique");
            c.expandLibrary=o.optBoolean("expandLibrary",false);
            c.strength=o.getInt("strength");c.textModel=o.getString("textModel");
            c.template=o.getString("template");c.variables=o.getString("variables");
            c.entries.clear();
            JSONArray a=o.getJSONArray("entries");
            for(int i=0;i<a.length();i++){
                JSONObject e=a.getJSONObject(i);
                c.entries.add(new Entry(e.getString("name"),e.getString("text"),e.getInt("weight")));
            }
            return c;
        }
        boolean review(){return mode==3||(mode==1&&expandLibrary);}
        boolean expands(){return review()&&strength>0;}
        void validate(String prompt)throws Transport.Problem{
            if(mode<0||mode>3||order<0||order>2||strength<0||strength>100)throw invalid("创作选项无效");
            if((mode==0||mode==3)&&prompt.trim().isEmpty())throw invalid("请填写提示词或创作方向");
            if(prompt.length()>16000||template.length()>16000||variables.length()>32000)
                throw invalid("提示词或模板最多 16000 字，变量列表最多 32000 字");
            if(entries.size()>100)throw invalid("主题库最多 100 条");
            if(mode==1&&entries.isEmpty())throw invalid("请先添加一条提示词");
            Set<String> texts=new HashSet<>();
            int size=0;
            for(Entry e:entries){
                size+=e.text.length();
                if(e.name.isEmpty()||e.name.length()>80||e.text.isEmpty()||e.text.length()>16000
                        ||e.weight<1||e.weight>100)throw invalid("请检查库条目名称、提示词和 1–100 的权重");
                if(mode==1&&!texts.add(e.text))throw invalid("主题库中有重复内容，请合并后调整权重");
            }
            if(size>160000)throw invalid("主题库总长度不能超过 16 万字");
            if(mode==2)new Template(this);
            if(textModel.length()>128||expands()&&!textModel.trim().matches("[A-Za-z0-9][A-Za-z0-9_.:-]{0,127}"))
                throw invalid("请填写有效的文本模型 ID");
        }
    }
    static Transport.Problem invalid(String msg){return new Transport.Problem(msg);}
    static final class Pick {
        String text,label,progress,theme;
        JSONObject choices;
        Pick(String text,String label){this.text=text;this.label=label;}
    }
    static Pick choose(Config c,String prompt,String cursor,JSONArray history,Random random)throws Exception{
        c.validate(prompt);
        if(c.mode==1)return library(c,cursor,random);
        if(c.mode==2)return new Template(c).select(history,random);
        return new Pick(prompt.trim(),c.expands()?"AI 创作 "+c.strength+"%":MODES[0]);
    }
    static String digest(String text){
        try{return Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));}
        catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
    private static Pick library(Config c,String cursor,Random random)throws JSONException{
        String id=digest(c.order+"-"+c.unique+"-"+c.library().toString());
        JSONObject state=new JSONObject();
        if(cursor!=null)try{state=new JSONObject(cursor);}catch(JSONException ignored){}
        if(!id.equals(state.optString("id")))state=new JSONObject().put("id",id);
        int n=c.entries.size(),last=state.optInt("last",-1),index=(last+1)%n;
        if(c.order!=1){
            JSONArray used=state.optJSONArray("used");
            if(used==null||used.length()>=n||!c.unique)used=new JSONArray();
            Set<Integer> skip=new HashSet<>();
            for(int i=0;i<used.length();i++)skip.add(used.getInt(i));
            if(c.unique&&n>1&&used.length()==0)skip.add(last);
            int total=0;
            for(int i=0;i<n;i++)if(!skip.contains(i)){
                int weight=c.order==2?c.entries.get(i).weight:1;
                total+=weight;
                if(random.nextInt(total)<weight)index=i;
            }
            if(c.unique)state.put("used",used.put(index));
        }
        Entry e=c.entries.get(index);
        Pick pick=new Pick(e.text,"主题轮换 · "+e.name+(c.expands()?" · AI "+c.strength+"%":""));
        pick.theme=e.name;
        // A reproducible draw lets the queue and the job agree even across restarts.
        state.put("roll",Integer.toString(random.nextInt()));
        pick.progress=state.put("last",index).toString();
        return pick;
    }

    static Pick plan(Config c,String prompt,String cursor,JSONArray history,long seed)throws Exception{
        Random rng=new Random();
        if(c.mode==1){
            int roll=0;
            if(cursor!=null)try{roll=new JSONObject(cursor).optInt("roll",0);}catch(JSONException ignored){}
            rng.setSeed(seed^((long)roll*0x9e3779b97f4a7c15L));
        }
        return choose(c,prompt,cursor,history,rng);
    }
    static String upcoming(Config c,String cursor,long seed)throws Exception{
        if(c.mode!=1||c.entries.isEmpty())return "添加主题后即可轮换";
        StringBuilder queue=new StringBuilder();
        for(int i=0;i<Math.min(3,c.entries.size());i++){
            Pick item=plan(c,"",cursor,new JSONArray(),seed);
            if(i>0)queue.append(" → ");
            queue.append(item.theme);
            cursor=item.progress;
        }
        return queue.toString();
    }

    private static final Pattern FIELD=Pattern.compile("\\{([^{}\\r\\n]+)\\}");
    private static final class Template {
        final String format;
        final Map<String,List<String>> values=new LinkedHashMap<>();
        Template(Config c)throws Transport.Problem{
            format=c.template.trim();
            Map<String,List<String>> all=new HashMap<>();
            for(String raw:c.variables.split("\n")){
                String line=raw.trim();
                if(line.isEmpty())continue;
                int eq=line.indexOf('=');
                if(eq<1)throw invalid("变量每行填写 名称=选项1|选项2");
                String name=line.substring(0,eq).trim();
                if(name.isEmpty()||name.length()>40||name.matches(".*[{}|].*")||all.containsKey(name))
                    throw invalid("变量名称无效或重复，请检查变量列表");
                Set<String> list=new LinkedHashSet<>();
                for(String s:line.substring(eq+1).split("\\|",-1)){
                    String v=s.trim();
                    if(v.isEmpty()||v.contains("{")||v.contains("}"))throw invalid("请检查「"+name+"」的选项，不能留空或嵌套");
                    list.add(v);
                }
                all.put(name,new ArrayList<>(list));
            }
            String literal=FIELD.matcher(format).replaceAll("");
            if(literal.contains("{")||literal.contains("}"))throw invalid("模板中的花括号需要成对，并填入变量名");
            int max=literal.length(),occurrences=0;
            Matcher m=FIELD.matcher(format);
            while(m.find()){
                String name=m.group(1).trim();
                if(!all.containsKey(name))throw invalid("请先定义变量 {"+name+"}");
                if(++occurrences>80)throw invalid("模板最多插入 80 处变量");
                values.put(name,all.get(name));
                int width=0;
                for(String s:all.get(name))width=Math.max(width,s.length());
                max+=width;
            }
            if(max>16000)throw invalid("变量组合后可能超过 16000 字，请缩短模板或选项");
            if(values.isEmpty())throw invalid("请在模板中插入 {场景} 等变量");
        }
        Pick select(JSONArray history,Random random)throws JSONException{
            // Sample candidate combinations and penalize the most recently used values first.
            Pick best=null;
            int low=Integer.MAX_VALUE;
            int combinations=1;
            for(List<String> options:values.values())combinations=Math.min(37,combinations*options.size());
            int offset=random.nextInt(combinations);
            for(int attempt=0;attempt<Math.min(36,combinations);attempt++){
                int slot=(offset+attempt)%combinations;
                JSONObject choices=new JSONObject();
                int penalty=0;
                for(Map.Entry<String,List<String>> field:values.entrySet()){
                    String key=field.getKey();
                    List<String> pool=field.getValue();
                    // Exhaust small templates. For larger ones guarantee at least one
                    // candidate that changes every variable with alternatives.
                    int index=combinations<=36?slot%pool.size():random.nextInt(pool.size());
                    slot/=pool.size();
                    if(combinations>36&&attempt==0&&history.length()>0&&pool.size()>1){
                        JSONObject prev=history.getJSONObject(0).optJSONObject("choices");
                        if(prev!=null&&pool.get(index).equals(prev.optString(key)))index=(index+1)%pool.size();
                    }
                    String value=pool.get(index);
                    choices.put(key,value);
                    for(int i=0;i<history.length();i++){
                        JSONObject prev=history.getJSONObject(i).optJSONObject("choices");
                        if(prev!=null&&value.equals(prev.optString(key)))penalty+=i==0?100:LIMIT-i;
                    }
                }
                Matcher m=FIELD.matcher(format);
                StringBuffer out=new StringBuffer();
                while(m.find())m.appendReplacement(out,Matcher.quoteReplacement(choices.getString(m.group(1).trim())));
                String text=m.appendTail(out).toString();
                for(int i=0;i<history.length();i++)if(text.equals(history.getJSONObject(i).optString("text")))
                    penalty+=i==0?100000:10000;
                if(penalty<low){
                    best=new Pick(text,MODES[2]);best.choices=choices;low=penalty;
                    if(low==0)break;
                }
            }
            return best;
        }
    }
}
