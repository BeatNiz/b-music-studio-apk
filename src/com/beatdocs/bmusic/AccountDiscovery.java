package com.beatdocs.bmusic;

import android.content.Context;
import android.net.*;
import android.net.nsd.*;
import android.os.Handler;
import android.os.Looper;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class AccountDiscovery implements Closeable {
    static final String TYPE="_bms-room._tcp.";
    interface Events {void peers(List<Peer> peers);void failed(String reason);}
    static final class NetworkRoute {
        final Network network;final LinkAddress address;
        NetworkRoute(Network n,LinkAddress a){network=n;address=a;}
        static NetworkRoute get(Context ctx,InetAddress destination)throws IOException{
            ConnectivityManager manager=ctx.getSystemService(ConnectivityManager.class);
            for(Network n:manager.getAllNetworks()){
                NetworkCapabilities c=manager.getNetworkCapabilities(n);LinkProperties p=manager.getLinkProperties(n);
                if(c==null||p==null||!(c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)||c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)))continue;
                for(LinkAddress a:p.getLinkAddresses())if(a.getAddress() instanceof Inet4Address&&a.getPrefixLength()>0&&(destination==null||LibraryLan.onLink(a.getAddress(),destination,a.getPrefixLength())))return new NetworkRoute(n,a);
            }
            throw new IOException("Conecta los equipos a la misma red Wi-Fi o Ethernet.");
        }
    }
    static final class Peer {
        final String name,mode,pin,session;final InetSocketAddress address;
        Peer(String name,String mode,String pin,String session,InetSocketAddress address){this.name=name;this.mode=mode;this.pin=pin;this.session=session;this.address=address;}
        AccountWire open(Context ctx,LocalAccount account)throws Exception{
            NetworkRoute route=NetworkRoute.get(ctx,address.getAddress());
            return AccountWire.connect(route.network.getSocketFactory().createSocket(),address,pin,account.key,session);
        }
    }
    final Context ctx;final LocalAccount account;final Events events;final NsdManager nsd;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final Map<String,Peer> peers=new LinkedHashMap<>();
    private final ArrayDeque<NsdServiceInfo> pending=new ArrayDeque<>();
    private final Set<String> present=new HashSet<>();
    private boolean checking,closed,resolving;private NsdManager.DiscoveryListener search;private NsdManager.RegistrationListener registration;
    AccountDiscovery(Context ctx,LocalAccount account,Events events){this.ctx=ctx;this.account=account;this.events=events;nsd=ctx.getSystemService(NsdManager.class);}
    private static String signature(LocalAccount a,String id,String session,String mode,String pin,String label)throws Exception{
        return AccountWire.mac(a.key,"room1|"+id+"|"+session+"|"+mode+"|"+pin+"|"+label);
    }
    private static String value(NsdServiceInfo info,String key){byte[] b=info.getAttributes().get(key);return b==null?"":new String(b,StandardCharsets.UTF_8);}
    void advertise(int port,String mode,String pin,String session)throws Exception{
        NsdServiceInfo info=new NsdServiceInfo();info.setServiceType(TYPE);info.setServiceName("BMS-"+session.substring(0,10));info.setPort(port);
        info.setAttribute("id",account.id);info.setAttribute("room",session);info.setAttribute("mode",mode);
        info.setAttribute("cert",pin);info.setAttribute("label",account.device);info.setAttribute("proof",signature(account,account.id,session,mode,pin,account.device));
        registration=new NsdManager.RegistrationListener(){
            public void onServiceRegistered(NsdServiceInfo s){}
            public void onServiceUnregistered(NsdServiceInfo s){}
            public void onRegistrationFailed(NsdServiceInfo s,int e){problem("La red no pudo anunciar este equipo.");}
            public void onUnregistrationFailed(NsdServiceInfo s,int e){}
        };
        nsd.registerService(info,NsdManager.PROTOCOL_DNS_SD,registration);
    }
    void discover(){discover(false);}
    void discover(boolean checking){
        this.checking=checking;
        search=new NsdManager.DiscoveryListener(){
            public void onDiscoveryStarted(String t){}public void onDiscoveryStopped(String t){}
            public void onStartDiscoveryFailed(String t,int e){problem("Android no pudo buscar emisores. Vuelve a intentarlo.");}
            public void onStopDiscoveryFailed(String t,int e){}
            public void onServiceFound(NsdServiceInfo s){main.post(()->{if(!closed){present.add(s.getServiceName());pending.add(s);next();}});}
            public void onServiceLost(NsdServiceInfo s){main.post(()->{if(!closed){present.remove(s.getServiceName());peers.remove(s.getServiceName());notifyPeers();}});}
        };
        nsd.discoverServices(TYPE,NsdManager.PROTOCOL_DNS_SD,search);
    }
    private void problem(String msg){main.post(()->{if(!closed)events.failed(msg);});}
    private void notifyPeers(){events.peers(new ArrayList<>(peers.values()));}
    private void next(){
        if(closed||resolving||pending.isEmpty())return;
        NsdServiceInfo s=pending.remove();resolving=true;
        try{nsd.resolveService(s,new NsdManager.ResolveListener(){
            public void onResolveFailed(NsdServiceInfo service,int error){main.post(()->{resolving=false;next();});}
            public void onServiceResolved(NsdServiceInfo found){main.post(()->{
                resolving=false;if(closed)return;
                try{
                    String id=value(found,"id"),session=value(found,"room"),mode=value(found,"mode"),pin=value(found,"cert"),label=value(found,"label");
                    InetAddress host=found.getHost();
                    if(android.os.Build.VERSION.SDK_INT>=34)for(InetAddress address:found.getHostAddresses())if(address instanceof Inet4Address){host=address;break;}
                    if(present.contains(s.getServiceName())&&!account.id.equals(id)&&(checking?"check".equals(mode):("copy".equals(mode)||"cast".equals(mode)))&&host instanceof Inet4Address&&found.getPort()>0&&
                        AccountWire.equal(value(found,"proof"),signature(account,id,session,mode,pin,label))){
                        NetworkRoute.get(ctx,host);
                        peers.put(s.getServiceName(),new Peer(label,mode,pin,session,new InetSocketAddress(host,found.getPort())));notifyPeers();
                    }
                }catch(Exception ignored){}next();
            });}
        });}catch(RuntimeException e){resolving=false;next();}
    }
    public void close(){
        closed=true;pending.clear();present.clear();peers.clear();
        if(registration!=null)try{nsd.unregisterService(registration);}catch(RuntimeException ignored){}
        if(search!=null)try{nsd.stopServiceDiscovery(search);}catch(RuntimeException ignored){}
    }
}
