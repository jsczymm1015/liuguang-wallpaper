package cn.shijing.wallpaper;
import android.graphics.Bitmap;
import java.io.ByteArrayOutputStream;
public class DeviceTest {
    public static void main(String[] args)throws Exception{
        Bitmap mock=Bitmap.createBitmap(1088,2400,Bitmap.Config.ARGB_8888);
        mock.eraseColor(0xffbb1377);
        ByteArrayOutputStream buf=new ByteArrayOutputStream();
        if(!mock.compress(Bitmap.CompressFormat.PNG,100,buf))throw new AssertionError();
        Bitmap fit=Album.fit(buf.toByteArray(),1080,2400);
        if(fit.getWidth()!=1080||fit.getHeight()!=2400||fit.getPixel(0,0)!=0xffbb1377)throw new AssertionError();
        System.out.println("Android bitmap crop passed");
        String hash=Album.fingerprint(fit);
        if(!Creations.similar(hash,Album.fingerprint(mock))||fit.isRecycled())throw new AssertionError("fingerprint");
        mock.eraseColor(0xffffffff);
        if(Creations.similar(hash,Album.fingerprint(mock)))throw new AssertionError("different colors");
        System.out.println("Android wallpaper fingerprint passed");
        CoreTest.main(args);
    }
}
