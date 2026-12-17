package cn.shijing.wallpaper;

import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.concurrent.*;
import javax.net.ssl.*;
import okhttp3.*;
import org.json.*;

public class TlsTest {
    public static void main(String[] args)throws Exception {
        char[] password=System.getenv("TEST_STORE_PASSWORD").toCharArray();
        KeyStore keys=KeyStore.getInstance("PKCS12");
        try(InputStream input=new FileInputStream(args[0])){keys.load(input,password);}
        KeyManagerFactory km=KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        km.init(keys,password);
        TrustManagerFactory tm=TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tm.init(keys);
        SSLContext context=SSLContext.getInstance("TLS");
        context.init(km.getKeyManagers(),tm.getTrustManagers(),null);
        try(ServerSocket server=new ServerSocket(0,1,InetAddress.getByName("127.0.0.1"))){
            server.setSoTimeout(8000);
            Creative.Config config=new Creative.Config();
            config.mode=3;
            Creative.Pick base=new Creative.Pick("雨后","AI");
            String reviewKey=Inspiration.identity(config,base);
            String draft=null;
            ServiceProfile customText=ServiceProfile.create("t",false,0,"test text","https://text.example.org/v1","text-model","");
            ServiceProfile customImage=ServiceProfile.create("i",true,0,"test image","https://image.example.org/v2","image-model","1024x1536");
            HttpUrl file=null;
            for(int which=0;which<(args.length>1?16:8);which++){
                final boolean tunnel=which>=8;
                final int op=which%8;
                String host=op==4?"text.example.org":op==5||op==7?"image.example.org":op==6?"cdn.example.org":"api.openai.com";
                String credential=op==4?"test-credential-text":op==5||op==7?"test-credential-image":"test-credential";
                final boolean handshakeOnly=op==0;
                FutureTask<Boolean> peer=new FutureTask<>(()->{
                    try(Socket client=server.accept()){
                        client.setSoTimeout(7500);
                        if(tunnel){
                            BufferedReader connect=new BufferedReader(new InputStreamReader(client.getInputStream()));
                            String request=connect.readLine();
                            if(request==null||!request.startsWith("CONNECT "+host+":443 "))throw new AssertionError("CONNECT");
                            String header;
                            while((header=connect.readLine())!=null&&!header.isEmpty()){
                                if(header.contains("test-credential"))throw new AssertionError("credential in proxy headers");
                            }
                            client.getOutputStream().write("HTTP/1.1 200 Connection Established\r\n\r\n".getBytes(StandardCharsets.US_ASCII));
                        }
                        SSLSocket socket=(SSLSocket)context.getSocketFactory().createSocket(client,"localhost",server.getLocalPort(),true);
                        socket.setUseClientMode(false);
                        socket.setSoTimeout(4000);
                        socket.startHandshake();
                        BufferedReader reader=new BufferedReader(new InputStreamReader(socket.getInputStream(),StandardCharsets.ISO_8859_1));
                        if(handshakeOnly)return reader.read()==-1;
                        String first=reader.readLine(),line;
                        boolean auth=false;int length=0;
                        while((line=reader.readLine())!=null&&!line.isEmpty()){
                            if(line.startsWith("Content-Length: "))length=Integer.parseInt(line.substring(16));
                            if(line.equals("Authorization: Bearer "+credential))auth=true;
                            if(op==6&&line.toLowerCase().contains("authorization"))throw new AssertionError("credential on CDN request");
                        }
                        String body="{\"object\":\"model\",\"id\":\"gpt-image-2.6-flare\"}";
                        String expected="GET /v1/models/gpt-image-2.6-flare HTTP/1.1";
                        if(op==6){expected="GET /result.png HTTP/1.1";body="downloaded";auth=true;}
                        if(op==7){expected="GET /v2/models HTTP/1.1";body="{\"data\":[{\"id\":\"image-model\"}]}";}
                        if(op>=2&&op<=5){
                            if(length<=0||length>128*1024)throw new AssertionError("post size");
                            byte[] bytes=new byte[length];
                            for(int at=0;at<length;at++){
                                int value=reader.read();
                                if(value<0)throw new EOFException();
                                bytes[at]=(byte)value;
                            }
                            JSONObject payload=new JSONObject(new String(bytes,StandardCharsets.UTF_8));
                            if(op==4){
                                expected="POST /v1/chat/completions HTTP/1.1";
                                if(!payload.getString("model").equals("text-model")||payload.getJSONArray("messages").length()!=2)throw new AssertionError();
                                body="{\"choices\":[{\"message\":{\"content\":\"raindrops\"}}]}";
                            }else if(op==5){
                                expected="POST /v2/images/generations HTTP/1.1";
                                if(!payload.getString("model").equals("image-model")||!payload.getString("size").equals("1024x1536")
                                    ||!payload.getString("prompt").startsWith("raindrops")||payload.has("quality"))throw new AssertionError();
                                body="{\"data\":[{\"url\":\"https://cdn.example.org/result.png\"}]}";
                            }else if(op==2){
                                expected="POST /v1/responses HTTP/1.1";
                                if(payload.getBoolean("store")||!new JSONObject(payload.getString("input")).getString("direction").equals("雨后"))
                                    throw new AssertionError("text input");
                                body="{\"status\":\"completed\",\"output\":[{\"type\":\"message\",\"role\":\"assistant\",\"content\":[{\"type\":\"output_text\",\"text\":\"rain scene\"}]}]}";
                            }else{
                                expected="POST /v1/images/generations HTTP/1.1";
                                if(!payload.getString("prompt").startsWith("rain scene edited")||payload.getInt("n")!=1)
                                    throw new AssertionError("image input");
                                body="{\"data\":[{\"b64_json\":\"dGVzdA==\"}]}";
                            }
                        }
                        socket.getOutputStream().write(("HTTP/1.1 200 OK\r\nContent-Length: "+body.length()+
                            "\r\nConnection: close\r\n\r\n"+body).getBytes(StandardCharsets.US_ASCII));
                        return auth&&expected.equals(first);
                    }
                });
                new Thread(peer).start();
                try(Transport net=new Transport()){
                    // Only the test process replaces the URL and accepts the temporary localhost certificate.
                    java.lang.reflect.Field field=Transport.class.getDeclaredField("builder");
                    field.setAccessible(true);
                    OkHttpClient.Builder b=(OkHttpClient.Builder)field.get(net);
                    b.sslSocketFactory(context.getSocketFactory(),(X509TrustManager)tm.getTrustManagers()[0]);
                    if(tunnel){
                        org.json.JSONObject node=Nodes.parse("proxies: [{name: local, type: http, server: 127.0.0.1, port: "+server.getLocalPort()+"}]").getJSONObject(0);
                        net.route(new File(args[1]),new File("build/local-proxy"),node,host);
                    }else b.addInterceptor(chain->{
                            Request original=chain.request();
                            if(!host.equals(original.url().host()))throw new AssertionError("wrong target");
                            return chain.proceed(original.newBuilder().url(original.url().newBuilder()
                                .host("127.0.0.1").port(server.getLocalPort()).build()).build());
                        });
                    String token="test-credential";
                    if(op==0&&net.latency()<1)throw new AssertionError();
                    if(op==1&&net.testApi(token,Plan.IDS[0])<1)throw new AssertionError();
                    if(op==2){
                        draft=Inspiration.expand(net,token,config,base,new JSONArray());
                        if(!"rain scene".equals(draft))throw new AssertionError("expanded output");
                    }
                    if(op==3){
                        String approved=Inspiration.forImage(net,token,config,base,new JSONArray(),false,reviewKey,draft+" edited");
                        byte[] result=net.image(token,Plan.request(approved,0,0,1,1200,2608));
                        if(!new String(result,StandardCharsets.US_ASCII).equals("test"))throw new AssertionError("image");
                    }
                    if(op==4){
                        net.useText(customText);
                        draft=Inspiration.expand(net,credential,config,base,new JSONArray());
                        if(!draft.equals("raindrops"))throw new AssertionError();
                    }
                    if(op==5)file=net.picture(customImage,credential,Plan.request(draft,0,0,1,1200,2608)).url;
                    if(op==6&&!"downloaded".equals(new String(net.download(file),StandardCharsets.US_ASCII)))throw new AssertionError();
                    if(op==7&&!net.testProfile(customImage,credential).contains("成功"))throw new AssertionError();
                    if(!peer.get(5,TimeUnit.SECONDS))throw new AssertionError("bad TLS request");
                    String[] labels={"Handshake without request bytes","Authenticated model GET","Responses POST","Image POST","Custom text","Custom image","Unauthenticated CDN download","Custom model query"};
                    System.out.println((tunnel?"Mihomo CONNECT + ":"direct + ")+labels[op]+" passed");
                }
            }
        }
    }
}
