package cn.shijing.wallpaper;

import java.util.Base64;
import okhttp3.*;
import org.json.*;
import static cn.shijing.wallpaper.ServiceProfile.*;

final class ModelApi {
    private static JSONObject msg(String role,Object content)throws JSONException{
        return new JSONObject().put("role",role).put("content",content);
    }
    private static JSONObject gemini(String prompt)throws JSONException{
        JSONArray parts=new JSONArray().put(new JSONObject().put("text",prompt));
        return new JSONObject().put("contents",new JSONArray().put(new JSONObject().put("role","user").put("parts",parts)));
    }
    private static JSONObject bailian(String model,String prompt)throws JSONException{
        JSONArray content=new JSONArray().put(new JSONObject().put("text",prompt));
        return new JSONObject().put("model",model).put("input",new JSONObject().put("messages",new JSONArray().put(msg("user",content))));
    }
    static JSONObject body(ServiceProfile p,JSONObject source)throws JSONException{
        JSONObject req=new JSONObject().put("model",p.model);
        if(p.image){
            String prompt=source.getString("prompt");
            switch(p.kind){
                case GEMINI:
                    return gemini(prompt).put("generationConfig",new JSONObject()
                        .put("responseModalities",new JSONArray().put("TEXT").put("IMAGE"))
                        .put("imageConfig",new JSONObject().put("aspectRatio",p.size)));
                case BAILIAN:
                    return bailian(p.model,prompt).put("parameters",new JSONObject().put("n",1).put("size",p.size.replace('x','*')));
                case SILICON:return req.put("prompt",prompt).put("image_size",p.size);
                case ARK:return req.put("prompt",prompt).put("size",p.size).put("response_format","b64_json");
                default:
                    if(!p.size.isEmpty())req.put("size",p.size);
                    return req.put("prompt",prompt).put("n",1);
            }
        }
        String instruction=source.getString("instructions"),input=source.getString("input");
        switch(p.kind){
            case RESPONSES:return req.put("instructions",instruction).put("input",input).put("store",false).put("max_output_tokens",1200);
            case GEMINI:return gemini(input).put("systemInstruction",new JSONObject()
                .put("parts",new JSONArray().put(new JSONObject().put("text",instruction))));
            case BAILIAN:return bailian(p.model,instruction+"\n"+input);
            case CLAUDE:return req.put("system",instruction).put("max_tokens",1200)
                .put("messages",new JSONArray().put(msg("user",input)));
            default:return req.put("messages",new JSONArray().put(msg("system",instruction)).put(msg("user",input)))
                .put("stream",false);
        }
    }
    static Request request(ServiceProfile p,String token,JSONObject source)throws JSONException{
        String path;
        if(source==null)path=p.kind==GEMINI?"/models/"+p.model:"/models";
        else if(p.kind==GEMINI)path="/models/"+p.model+":generateContent";
        else if(p.kind==BAILIAN)path="/services/aigc/multimodal-generation/generation";
        else if(p.kind==CLAUDE)path="/messages";
        else if(p.kind==RESPONSES)path="/responses";
        else path=p.image?"/images/generations":"/chat/completions";
        Request.Builder b=new Request.Builder().url(p.base+path).header("Connection","close");
        if(p.kind==GEMINI)b.header("x-goog-api-key",token);
        else if(p.kind==CLAUDE)b.header("x-api-key",token).header("anthropic-version","2023-06-01");
        else b.header("Authorization","Bearer "+token);
        if(source!=null)b.post(RequestBody.create(body(p,source).toString(),MediaType.get("application/json; charset=utf-8")));
        return b.build();
    }
    static void check(int status)throws Transport.Problem{
        if(status==200)return;
        switch(status){
            case 401:case 403:throw new Transport.Problem("请检查该服务的密钥和模型权限 · "+status);
            case 404:throw new Transport.Problem("未找到接口或模型，请检查服务地址和模型 ID");
            case 429:throw new Transport.Problem("请求受限，请检查服务额度或稍后再试");
            case 400:case 422:throw new Transport.Problem("服务拒绝参数，请核对模型、协议和尺寸");
            default:throw new Transport.Problem("模型服务请求失败 · HTTP "+status);
        }
    }
    static String test(ServiceProfile p,String response)throws Transport.Problem{
        try{
            JSONObject obj=new JSONObject(response);
            if(p.kind==GEMINI&&("models/"+p.model).equals(obj.optString("name")))return "模型信息读取成功";
            JSONArray data=obj.getJSONArray("data");
            for(int i=0;i<data.length();i++){
                JSONObject row=data.optJSONObject(i);
                if(row!=null&&p.model.equals(row.optString("id")))return "连接成功，模型在列表中";
            }
            return "已连接，列表中未找到该模型，请核对 ID";
        }catch(JSONException e){throw new Transport.Problem("未能读取模型列表，服务可能不支持查询");}
    }
    private static JSONArray parts(ServiceProfile p,JSONObject result)throws JSONException{
        if(p.kind==GEMINI)return result.getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts");
        if(p.kind==CLAUDE)return result.getJSONArray("content");
        return result.getJSONObject("output").getJSONArray("choices").getJSONObject(0).getJSONObject("message").getJSONArray("content");
    }
    static String text(ServiceProfile p,String raw)throws Transport.Problem{
        if(p.kind==RESPONSES)return Inspiration.decode(200,raw);
        try{
            JSONObject o=new JSONObject(raw);
            StringBuilder out=new StringBuilder();
            if(p.kind==GEMINI||p.kind==BAILIAN||p.kind==CLAUDE){
                if("max_tokens".equals(o.optString("stop_reason")))throw new JSONException("truncated");
                if(p.kind==GEMINI&&!"STOP".equals(o.getJSONArray("candidates").getJSONObject(0).optString("finishReason","STOP")))
                    throw new JSONException("incomplete");
                JSONArray a=parts(p,o);
                for(int i=0;i<a.length();i++){
                    JSONObject chunk=a.getJSONObject(i);
                    if(!chunk.optBoolean("thought")&&chunk.opt("text") instanceof String)out.append(chunk.getString("text"));
                }
            }else{
                JSONObject choice=o.getJSONArray("choices").getJSONObject(0);
                if(!"stop".equals(choice.optString("finish_reason","stop")))throw new JSONException("incomplete");
                Object content=choice.getJSONObject("message").opt("content");
                if(content instanceof String)out.append(content);
            }
            String value=out.toString().trim();
            if(!value.isEmpty()&&value.length()<=16000)return value;
        }catch(JSONException ignored){}
        throw new Transport.Problem("模型未返回完整扩写，未提交生图");
    }
    static final class Picture {
        final byte[] bytes;
        final HttpUrl url;
        Picture(byte[] bytes,HttpUrl url){this.bytes=bytes;this.url=url;}
    }
    static Picture picture(ServiceProfile p,String raw)throws Transport.Problem{
        try{
            JSONObject o=new JSONObject(raw);
            String b64="",url="";
            if(p.kind==GEMINI||p.kind==BAILIAN){
                JSONArray arr=parts(p,o);
                for(int i=0;i<arr.length();i++){
                    JSONObject part=arr.getJSONObject(i);
                    if(part.optBoolean("thought"))continue;
                    if(part.has("image")){url=part.getString("image");break;}
                    JSONObject inline=part.optJSONObject("inlineData");
                    if(inline==null)inline=part.optJSONObject("inline_data");
                    if(inline!=null){b64=inline.getString("data");break;}
                }
            }else{
                JSONObject first=o.getJSONArray(p.kind==SILICON?"images":"data").getJSONObject(0);
                b64=first.optString("b64_json","");
                url=first.optString("url","");
            }
            if(url.startsWith("data:image/")&&url.contains(";base64,"))b64=url.substring(url.indexOf(',')+1);
            if(!b64.isEmpty()&&!"null".equals(b64)){
                byte[] bytes=Base64.getDecoder().decode(b64.replace("\n","").replace("\r",""));
                if(bytes.length>0&&bytes.length<=20*1024*1024)return new Picture(bytes,null);
            }
            HttpUrl link=HttpUrl.parse(url);
            if(link!=null&&link.isHttps()&&link.username().isEmpty()&&link.password().isEmpty()
                    &&link.port()==443&&link.host().matches("[a-z0-9.-]+[.][a-z]{2,}"))
                return new Picture(null,link);
        }catch(JSONException|IllegalArgumentException ignored){}
        throw new Transport.Problem("未收到图片数据或有效的 HTTPS 图片链接，请检查协议与模型");
    }
}
