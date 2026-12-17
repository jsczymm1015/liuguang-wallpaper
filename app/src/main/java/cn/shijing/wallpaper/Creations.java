package cn.shijing.wallpaper;

import org.json.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

final class Creations {
    static JSONArray read(String json){
        if(json!=null)try{return new JSONArray(json);}catch(JSONException ignored){}
        return new JSONArray();
    }
    // 64 horizontal gradients plus mean color. This is a similarity hint, never a billing trigger.
    static String fingerprint(int[] pixels){
        int red=0,green=0,blue=0,prev=0;
        long bits=0;
        for(int i=0;i<72;i++){
            int p=pixels[i],r=(p>>>16)&255,g=(p>>>8)&255,b=p&255;
            int lum=299*r+587*g+114*b;
            if(i%9!=0)bits=(bits<<1)|(lum>prev?1:0);
            prev=lum;red+=r;green+=g;blue+=b;
        }
        return Long.toHexString(bits)+"-"+(red/72)+"-"+(green/72)+"-"+(blue/72);
    }
    static boolean similar(String a,String b){
        try{
            String[] x=a.split("-"),y=b.split("-");
            if(x.length!=4||y.length!=4)return false;
            if(Long.bitCount(Long.parseUnsignedLong(x[0],16)^Long.parseUnsignedLong(y[0],16))>6)return false;
            int diff=0;
            for(int i=1;i<=3;i++)diff+=Math.abs(Integer.parseInt(x[i])-Integer.parseInt(y[i]));
            return diff<=90;
        }catch(NumberFormatException e){return false;}
    }
    static JSONArray append(JSONArray prior,Creative.Pick pick,String hash,String uri)throws JSONException{
        String stamp=LocalDateTime.now().format(DateTimeFormatter.ofPattern("MM-dd HH:mm",Locale.CHINA));
        JSONObject item=new JSONObject().put("time",stamp).put("text",pick.text).put("label",pick.label)
                .put("uri",uri).put("hash",hash);
        if(pick.choices!=null)item.put("choices",pick.choices);
        JSONArray next=new JSONArray().put(item);
        for(int i=0;i<Math.min(Creative.LIMIT,prior.length());i++){
            JSONObject old=prior.getJSONObject(i);
            if(!item.has("similar")&&similar(hash,old.optString("hash")))item.put("similar",old.optString("time"));
            if(i<Creative.LIMIT-1)next.put(old);
        }
        return next;
    }
    static String format(JSONArray items){
        StringBuilder result=new StringBuilder();
        for(int i=0;i<items.length();i++){
            JSONObject row=items.optJSONObject(i);
            if(row==null)continue;
            if(i>0)result.append("\n\n");
            result.append(row.optString("time")).append("  ·  ").append(row.optString("label"));
            if(row.has("similar"))result.append("\n与 ").append(row.optString("similar")).append(" 的图片可能相似");
            result.append("\n").append(row.optString("text"));
        }
        return result.length()==0?"还没有创作记录。新图保存后会在这里显示实际使用的提示词。":result.toString();
    }
}
