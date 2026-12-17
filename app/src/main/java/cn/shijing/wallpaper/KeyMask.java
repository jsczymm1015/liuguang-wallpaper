package cn.shijing.wallpaper;

/** Display-only preview. Never persist the preview or use it as a credential. */
final class KeyMask {
    static final String HIDDEN="************";
    static String preview(String key){
        if(key==null||key.isEmpty())return "";
        if(key.length()<12)return HIDDEN;
        int prefix=key.length()>=24?7:3;
        return key.substring(0,prefix)+HIDDEN+key.substring(key.length()-4);
    }
    static boolean isMasked(String value){return value.contains("***");}
}
