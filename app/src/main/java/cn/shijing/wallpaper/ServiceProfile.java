package cn.shijing.wallpaper;

import java.util.*;
import okhttp3.*;
import org.json.*;

// No plaintext credentials in model settings, JSON metadata, UI or request URLs.
final class ServiceProfile {
    static final int COMPAT=0, RESPONSES=1, GEMINI=2, SILICON=3, ARK=4, BAILIAN=5, CLAUDE=6;
    private static final String[] LABEL={"OpenAI 兼容","Responses","Gemini","硅基流动","火山方舟","阿里百炼","Claude"};
    private static final String[] BASE={"https://api.openai.com/v1","https://api.openai.com/v1",
        "https://generativelanguage.googleapis.com/v1beta","https://api.siliconflow.cn/v1",
        "https://ark.cn-beijing.volces.com/api/v3","https://dashscope.aliyuncs.com/api/v1","https://api.anthropic.com/v1"};
    static int[] kinds(boolean image){return image?new int[]{COMPAT,GEMINI,SILICON,ARK,BAILIAN}:
        new int[]{COMPAT,RESPONSES,GEMINI,SILICON,ARK,BAILIAN,CLAUDE};}
    static String label(int kind){return LABEL[kind];}
    static String defaultBase(int kind){return BASE[kind];}
    static String defaultSize(int kind){
        switch(kind){
            case GEMINI:return "9:16";
            case SILICON:return "768x1344";
            case ARK:return "1440x2560";
            case BAILIAN:return "928x1664";
            default:return "";
        }
    }
    static String help(int kind){
        switch(kind){
            case RESPONSES:return "文本扩写使用 /responses。";
            case GEMINI:return "使用 generateContent。生图请选择支持图片输出的 Gemini 模型，尺寸填写比例，如 9:16。";
            case SILICON:return "生图使用 image_size，文本使用 Chat Completions。模型 ID 可包含斜杠。";
            case ARK:return "支持 Seedream 同步生图与对话扩写。填写模型 ID 或推理接入点 ID。";
            case BAILIAN:return "使用百炼原生多模态接口，支持同步文生图及文本对话。";
            case CLAUDE:return "使用 Anthropic Messages 文本接口。";
            default:return "生图使用 /images/generations，文本使用 /chat/completions。尺寸留空由服务决定。";
        }
    }
    final String id,name,base,model,size,mask,cipher;
    final boolean image;
    final int kind;
    ServiceProfile(String id,boolean image,int kind,String name,String base,String model,String size,String mask,String cipher){
        this.id=id;this.image=image;this.kind=kind;this.name=name;this.base=base;
        this.model=model;this.size=size;this.mask=mask;this.cipher=cipher;
    }
    static String canonical(String raw)throws Transport.Problem{
        String url=raw.trim();
        HttpUrl parsed=HttpUrl.parse(url);
        if(parsed==null||!parsed.isHttps()||url.length()>500||url.contains("@")||url.contains("\\")
                ||parsed.query()!=null||parsed.fragment()!=null||!parsed.host().matches("[A-Za-z0-9.-]+")
                ||!parsed.encodedPath().matches("[A-Za-z0-9._~/-]*"))
            throw new Transport.Problem("请填写 HTTPS 服务根地址，不含账号、密钥、参数或片段");
        String result=parsed.toString().replaceAll("/+$","");
        if(result.matches(".*(/chat/completions|/images/generations|/responses|/models|/messages)$"))
            throw new Transport.Problem("请只填服务根地址，保留版本路径，去掉具体方法");
        return result;
    }
    static ServiceProfile create(String id,boolean image,int kind,String name,String base,String model,String size)throws Transport.Problem{
        boolean supported=false;
        for(int option:kinds(image))if(kind==option)supported=true;
        if(!supported)throw new Transport.Problem("请选择对应的接口类型");
        name=name.trim();model=model.trim();size=image?size.trim().replace('×','x').replace('*','x').replace('X','x'):"";
        if(name.isEmpty()||name.length()>48)throw new Transport.Problem("请填写 1–48 字的名称");
        if(!model.matches("[A-Za-z0-9][A-Za-z0-9_./:@+-]{0,191}")||model.contains("..")||model.endsWith("/")||model.contains("//"))
            throw new Transport.Problem("请填写平台提供的模型 ID");
        if(kind==GEMINI){
            if(model.startsWith("models/"))model=model.substring(7);
            if(!model.matches("[A-Za-z0-9._-]+"))throw new Transport.Problem("请输入 Gemini 模型 ID");
        }
        if(image&&size.isEmpty())size=defaultSize(kind);
        if(image&&!size.isEmpty()){
            if(kind==GEMINI){
                if(!size.matches("[1-9][0-9]?:[1-9][0-9]?"))throw new Transport.Problem("请填写宽高比，如 9:16");
            }else if(!size.matches("[1-9][0-9]{2,3}x[1-9][0-9]{2,3}")&&!(kind==ARK&&size.matches("[124]K")))
                throw new Transport.Problem("请按宽和高填写尺寸，如 1024x1536");
        }
        return new ServiceProfile(id,image,kind,name,canonical(base),model,size,"","");
    }
    String host(){return HttpUrl.get(base).host();}
    String field(){return "model.key."+id+"."+kind+"."+base;}
    ServiceProfile bind(String mask,String cipher){
        return new ServiceProfile(id,image,kind,name,base,model,size,mask,cipher);
    }
    boolean reusable(ServiceProfile old){
        return old!=null&&old.image==image&&old.field().equals(field())&&!old.cipher.isEmpty();
    }
    JSONObject json()throws JSONException{
        return new JSONObject().put("id",id).put("name",name).put("image",image).put("kind",kind)
            .put("base",base).put("model",model).put("size",size).put("cipher",cipher);
    }
    static List<ServiceProfile> read(String raw)throws Exception{
        List<ServiceProfile> list=new ArrayList<>();
        if(raw==null)return list;
        JSONArray arr=new JSONArray(raw);
        for(int i=0;i<arr.length();i++){
            JSONObject o=arr.getJSONObject(i);
            list.add(create(o.getString("id"),o.getBoolean("image"),o.getInt("kind"),o.getString("name"),
                o.getString("base"),o.getString("model"),o.getString("size")).bind("",o.getString("cipher")));
        }
        return list;
    }
    static String encode(List<ServiceProfile> all)throws JSONException{
        JSONArray array=new JSONArray();
        for(ServiceProfile p:all)array.put(p.json());
        return array.toString();
    }
    static String role(boolean image){return image?"imageService":"textService";}
    static ServiceProfile selected(Map<String,?> state,boolean image)throws Exception{
        String id=(String)state.get(role(image));
        if(id==null||id.isEmpty())return null;
        for(ServiceProfile p:read((String)state.get("profiles")))if(p.id.equals(id)&&image==p.image)return p;
        throw new Transport.Problem("所选模型配置不存在，请重新选择");
    }
}
