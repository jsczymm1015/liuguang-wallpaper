package cn.shijing.wallpaper;

import java.time.*;
import java.time.temporal.ChronoUnit;
import org.json.*;

final class Plan {
    static final String[] IDS = {"gpt-image-2.6-flare","gpt-image-2.6-sunburst",
        "gpt-image-2.5-flare","gpt-image-2.5-sunburst","gpt-image-2"};
    static final String[] QUALITY = {"low","medium","high","xhigh","max","auto"};
    static final String[] LEVEL = {"low","medium","high"};

    static long next(long start, long now, int count, int unit, ZoneId zone) {
        if (count<1 || count>999 || unit<0 || unit>3) throw new IllegalArgumentException();
        ZonedDateTime base=Instant.ofEpochMilli(start).atZone(zone);
        ZonedDateTime today=Instant.ofEpochMilli(now).atZone(zone);
        ChronoUnit step=new ChronoUnit[]{ChronoUnit.HOURS,ChronoUnit.DAYS,ChronoUnit.WEEKS,ChronoUnit.MONTHS}[unit];
        // Always advance from the original date, so Jan 31 -> Feb 28 -> Mar 31.
        long n=Math.max(1,step.between(base,today)/count);
        long candidate;
        do { candidate=base.plus(n++*count,step).toInstant().toEpochMilli(); } while(candidate<=now);
        return candidate;
    }
    static int[] size(int width,int height) {
        double scale=Math.min(1.0,Math.min(3840.0/height,Math.sqrt(8294400.0/width/height)));
        int h=Math.min(3840,Math.max(16,(int)Math.round(height*scale/16)*16));
        int w=Math.max((h+47)/48*16,(int)Math.round(width*scale/16)*16);
        while(w*h<655360) {
            h+=16;
            w=Math.max((h+47)/48*16,(int)Math.round((double)width/height*h/16)*16);
        }
        while(w*h>8294400) h-=16;
        return new int[]{w,h};
    }
    static JSONObject request(String prompt,int model,int quality,int complexity,int w,int h) throws JSONException {
        int[] s=size(w,h);
        JSONObject result=new JSONObject().put("model",IDS[model]).put("n",1)
            .put("prompt",prompt+"\n为 "+w+"×"+h+" 竖屏手机创作一幅满版壁纸。主体避开屏幕边缘，顶部留出时钟区域。除非明确要求，画面不含文字、边框、设备外壳或水印。")
            .put("size",s[0]+"x"+s[1]).put("quality",model==4&&quality==3?"auto":QUALITY[quality])
            .put("output_format","jpeg").put("output_compression",96);
        if(model<2) result.put("complexity",LEVEL[complexity]);
        return result;
    }
}
