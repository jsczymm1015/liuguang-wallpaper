package cn.shijing.wallpaper;

import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.net.Uri;
import android.provider.MediaStore;
import android.util.Size;
import java.io.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

final class Album {
    static final String PATH="Pictures/流光壁纸/";
    private static final Uri TABLE=MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY);
    private static final String PREFIX="Liuguang_";

    static List<Uri> list(Context c){
        ArrayList<Uri> result=new ArrayList<>();
        try(Cursor cursor=c.getContentResolver().query(TABLE,new String[]{"_id"},
                "((relative_path=? AND _display_name LIKE ?) OR (relative_path=? AND _display_name LIKE ?)) AND is_pending=0",
                new String[]{PATH,PREFIX+"%","Pictures/Shijing/","Shijing_%"},
                "date_added DESC, _id DESC")){
            if(cursor!=null)while(cursor.moveToNext())result.add(ContentUris.withAppendedId(TABLE,cursor.getLong(0)));
        }
        return Collections.unmodifiableList(result);
    }

    static Bitmap fit(byte[] raw,int w,int h)throws IOException {
        BitmapFactory.Options o=new BitmapFactory.Options();
        o.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(raw,0,raw.length,o);
        if(o.outWidth<1||o.outHeight<1||(long)o.outWidth*o.outHeight>10000000)throw new IOException();
        Bitmap input=BitmapFactory.decodeByteArray(raw,0,raw.length);
        if(input==null)throw new IOException();
        if(input.getWidth()==w&&input.getHeight()==h)return input;
        Bitmap result=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        float scale=Math.max((float)w/input.getWidth(),(float)h/input.getHeight());
        float x=(w-input.getWidth()*scale)/2, y=(h-input.getHeight()*scale)/2;
        new Canvas(result).drawBitmap(input,null,new RectF(x,y,w-x,h-y),new Paint(Paint.FILTER_BITMAP_FLAG));
        input.recycle();
        return result;
    }
    static final class Saved {
        final Uri uri;
        final String hash;
        Saved(Uri uri,String hash){this.uri=uri;this.hash=hash;}
    }
    static String fingerprint(Bitmap source){
        Bitmap tiny=source;
        // Filter in stages so a few individual pixels cannot dominate a whole cell.
        for(int scale=32;scale>=1;scale/=2){
            Bitmap next=Bitmap.createScaledBitmap(tiny,9*scale,8*scale,true);
            if(tiny!=source&&tiny!=next)tiny.recycle();
            tiny=next;
        }
        int[] pixels=new int[72];
        tiny.getPixels(pixels,0,9,0,0,9,8);
        if(tiny!=source)tiny.recycle();
        return Creations.fingerprint(pixels);
    }
    static Saved save(Context c,byte[] raw,int w,int h)throws IOException {
        Bitmap output=fit(raw,w,h);
        ContentResolver resolver=c.getContentResolver();
        ContentValues values=new ContentValues();
        String stamp=LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS",Locale.US));
        values.put("_display_name",PREFIX+stamp+".jpg");
        values.put("mime_type","image/jpeg");
        values.put("relative_path",PATH);
        values.put("is_pending",1);
        Uri uri=resolver.insert(TABLE,values);
        if(uri==null)throw new IOException();
        boolean done=false;
        try{
            try(OutputStream stream=resolver.openOutputStream(uri)){
                if(stream==null||!output.compress(Bitmap.CompressFormat.JPEG,96,stream))throw new IOException();
            }
            values.clear();values.put("is_pending",0);
            if(resolver.update(uri,values,null,null)!=1)throw new IOException();
            done=true;
            String hash="";
            try{hash=fingerprint(output);}catch(RuntimeException ignored){}
            return new Saved(uri,hash);
        }finally{
            output.recycle();
            if(!done)resolver.delete(uri,null,null);
        }
    }

    static Bitmap load(Context c,Uri uri,boolean full)throws IOException {
        if(!full)return c.getContentResolver().loadThumbnail(uri,new Size(480,760),null);
        try(InputStream in=c.getContentResolver().openInputStream(uri)){
            return BitmapFactory.decodeStream(in);
        }
    }
}
