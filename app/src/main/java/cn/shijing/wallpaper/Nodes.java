package cn.shijing.wallpaper;

import java.util.*;
import org.json.*;
import org.yaml.snakeyaml.*;
import org.yaml.snakeyaml.constructor.SafeConstructor;

// Treat a subscription as untrusted records. Never give its rules or controller
// settings, file references, providers, DNS or listeners to the local process.
final class Nodes {
    private static final Set<String> TYPES=set("ss ssr vmess vless trojan hysteria hysteria2 tuic http socks5 anytls snell");
    private static final Set<String> KEYS=set("type server port cipher password username uuid alterId network tls udp servername sni alpn client-fingerprint fingerprint flow encryption packet-encoding packet-addr xudp ip-version skip-cert-verify reality-opts ws-opts grpc-opts http-opts h2-opts plugin plugin-opts obfs obfs-param protocol protocol-param up down auth-str auth token congestion-controller udp-relay-mode reduce-rtt version ports hop-interval obfs-password disable-sni tfo fast-open");
    private static final Set<String> NESTED=set("public-key short-id spider-x path headers Host host User-Agent method mode tls mux skip-cert-verify grpc-service-name max-early-data early-data-header-name password obfs");
    private static Set<String> set(String s){return new HashSet<>(Arrays.asList(s.split(" ")));}
    private static Object clean(Object v,int depth)throws Exception{
        if(depth>4 || v==null) throw new IllegalArgumentException();
        if(v instanceof Boolean || v instanceof Number || v instanceof String) return v;
        if(v instanceof Map){
            JSONObject o=new JSONObject();
            for(Map.Entry<?,?> e:((Map<?,?>)v).entrySet()){
                String k=String.valueOf(e.getKey());
                if((depth==0?KEYS:NESTED).contains(k))o.put(k,clean(e.getValue(),depth+1));
            }
            return o;
        }
        if(v instanceof List){
            JSONArray a=new JSONArray();
            for(Object item:(List<?>)v)a.put(clean(item,depth+1));
            return a;
        }
        throw new IllegalArgumentException();
    }
    static JSONArray parse(String yaml) throws Exception {
        LoaderOptions options=new LoaderOptions();
        options.setAllowDuplicateKeys(false);
        options.setMaxAliasesForCollections(64);
        options.setNestingDepthLimit(24);
        options.setCodePointLimit(2*1024*1024);
        Object root=new Yaml(new SafeConstructor(options)).load(yaml);
        if(!(root instanceof Map))throw new IllegalArgumentException();
        Object list=((Map<?,?>)root).get("proxies");
        if(!(list instanceof List))throw new IllegalArgumentException();
        JSONArray out=new JSONArray();
        Set<String> names=new HashSet<>();
        for(Object item:(List<?>)list){
            if(!(item instanceof Map))continue;
            Map<?,?> row=(Map<?,?>)item;
            if(!TYPES.contains(row.get("type"))||row.containsKey("dialer-proxy"))continue;
            String name=Objects.toString(row.get("name"),"").trim();
            if(name.isEmpty()||name.length()>180||names.contains(name))continue;
            JSONObject node;
            try{node=(JSONObject)clean(row,0);}catch(IllegalArgumentException e){continue;}
            if(node.optString("server").isEmpty()||node.optInt("port")<1||node.optInt("port")>65535)continue;
            if(node.has("plugin")&&!set("obfs v2ray-plugin shadow-tls").contains(node.optString("plugin")))continue;
            node.put("name",name);
            names.add(name);out.put(node);
            if(out.length()>=1500)break;
        }
        if(out.length()==0)throw new IllegalArgumentException();
        return out;
    }
    static String config(JSONObject selected,int port,String auth)throws Exception {
        return config(selected,port,auth,"api.openai.com");
    }
    static String config(JSONObject selected,int port,String auth,String... hosts)throws Exception {
        JSONArray rules=new JSONArray();
        for(String host:new LinkedHashSet<>(Arrays.asList(hosts))){
            if(host==null||host.length()>253||!host.matches("[A-Za-z0-9.-]+")||host.contains(".."))
                throw new IllegalArgumentException("invalid service domain");
            rules.put("DOMAIN,"+host+",outbound");
        }
        rules.put("MATCH,REJECT");
        JSONObject node=new JSONObject(selected.toString()).put("name","outbound");
        String config=new JSONObject().put("port",port).put("allow-lan",false).put("bind-address","127.0.0.1")
            .put("authentication",new JSONArray().put(auth)).put("mode","rule").put("log-level","silent")
            .put("proxies",new JSONArray().put(node))
            .put("rules",rules).toString();
        return forYaml(config);
    }

    // Android org.json escapes solidus, e.g. http\\/1.1. Mihomo parses YAML,
    // whose decoder rejects that optional JSON escape. Consume escape pairs
    // atomically so a literal backslash immediately before a slash survives.
    static String forYaml(String json){
        if(json.indexOf("\\/")<0)return json;
        StringBuilder out=new StringBuilder(json.length());
        for(int i=0;i<json.length();i++){
            char c=json.charAt(i);
            if(c=='\\'&&i+1<json.length()){
                char next=json.charAt(++i);
                if(next!='/')out.append(c);
                out.append(next);
            }else out.append(c);
        }
        return out.toString();
    }
}
