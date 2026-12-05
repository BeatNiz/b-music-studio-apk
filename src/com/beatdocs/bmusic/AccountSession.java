package com.beatdocs.bmusic;

import android.content.Context;
import android.os.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import javax.net.ssl.*;
import org.json.*;

final class AccountSession implements Closeable {
    interface Events{
        void verified(AccountSession session,String device);
        void advertised(AccountSession s,int port,String pin,String room);
        void projection(AccountSession s,JSONArray tracks,JSONObject lists);
        void message(AccountSession s,JSONObject msg);
        void result(AccountSession s,String text);
        void status(AccountSession s,String text);
    }
    final Context ctx;final LocalAccount account;final Events ui;final String mode;final boolean sender;
    private final Handler main=new Handler(Looper.getMainLooper());
    private final ExecutorService writers=Executors.newSingleThreadExecutor();
    private final Set<Socket> sockets=new HashSet<>();private final Semaphore slots=new Semaphore(6);
    final String room=AccountWire.nonce();
    private volatile SSLServerSocket listener;private volatile boolean closed;
    private volatile boolean projecting;private volatile AccountWire control;private volatile String ticket;private AccountDiscovery.Peer peer;
    private ProjectedLibrary catalog;
    private final Runnable heartbeat=new Runnable(){public void run(){if(!closed&&control!=null){send(packet("ping",0));main.postDelayed(this,4000);}}};
    AccountSession(Context c,LocalAccount account,String mode,boolean sender,Events ui){ctx=c.getApplicationContext();this.account=account;this.mode=mode;this.sender=sender;this.ui=ui;}
    static JSONObject packet(String op,int value){
        try{return new JSONObject().put("op",op).put("value",value);}catch(JSONException e){throw new IllegalArgumentException(e);}
    }
    private void post(Runnable action){main.post(()->{if(!closed)action.run();});}
    private void finish(String text){post(()->ui.result(this,text));}
    private static String cause(Exception e){String msg=e.getLocalizedMessage();return msg==null||msg.isEmpty()?"Se perdió la conexión con el otro equipo.":msg;}
    private synchronized void track(Socket s)throws IOException{if(closed){s.close();throw new IOException("Sesión cerrada.");}sockets.add(s);}
    private synchronized void untrack(Socket s){sockets.remove(s);}
    private static boolean cacheChecked;
    private static synchronized File archive(Context ctx,String prefix)throws IOException{
        File folder=new File(ctx.getCacheDir(),"transferencias-cuenta");
        if(!folder.isDirectory()&&!folder.mkdirs())throw new IOException("No se pudo abrir la caché de transferencias.");
        if(!cacheChecked){
            // A killed process may leave an interrupted transfer. This directory belongs only to this protocol.
            File[] stale=folder.listFiles(f->f.isFile()&&f.getName().endsWith(".zip"));
            if(stale!=null)for(File file:stale)file.delete();
            cacheChecked=true;
        }
        return File.createTempFile(prefix,".zip",folder);
    }
    void host(){
        new Thread(()->{
            File zip=null;
            try{
                AccountDiscovery.NetworkRoute route=AccountDiscovery.NetworkRoute.get(ctx,null);
                AccountWire.Identity identity=new AccountWire.Identity();
                if(mode.equals("copy")){
                    zip=archive(ctx,"salida-");LibraryBackup.writeLibrary(ctx,zip,true);
                }else if("cast".equals(mode))catalog=new ProjectedLibrary(ctx);
                final File archive=zip;
                try(SSLServerSocket server=(SSLServerSocket)identity.factory.createServerSocket()){
                    server.bind(new InetSocketAddress(route.address.getAddress(),0));listener=server;synchronized(this){if(closed)return;}
                    post(()->ui.advertised(this,server.getLocalPort(),identity.fingerprint,room));
                    while(!closed){
                        SSLSocket socket=(SSLSocket)server.accept();
                        if(!LibraryLan.onLink(route.address.getAddress(),socket.getInetAddress(),route.address.getPrefixLength())||!slots.tryAcquire()){socket.close();continue;}
                        track(socket);new Thread(()->{
                            try(AccountWire w=new AccountWire(socket)){
                                w.authenticate(account.key,room,identity.fingerprint);serve(w,archive);
                            }catch(Exception e){/* An unpaired or stale connection cannot take down the room. */}
                            finally{untrack(socket);slots.release();try{socket.close();}catch(IOException ignored){}}
                        },"BMS conexión local").start();
                    }
                }
            }catch(Exception e){finish(cause(e));}finally{if(zip!=null)zip.delete();}
        },"BMS emisor").start();
    }
    private void serve(AccountWire w,File archive)throws Exception{
        String kind=w.in.readUTF();
        if("media".equals(kind)){
            String request=w.in.readUTF();int id=w.in.readInt();String active=ticket;
            if(active!=null&&AccountWire.equal(active,request)&&catalog!=null){w.socket.setSoTimeout(0);catalog.ranges(w,id);}return;
        }
        if(!"join".equals(kind))return;
        String name=LocalAccount.label(w.in.readUTF(),"Receptor");
        synchronized(this){
            if(closed||control!=null){w.out.writeUTF("busy");w.out.flush();return;}
            control=w;ticket=AccountWire.nonce();
        }
        try{
            w.out.writeUTF(mode);w.out.flush();
            if("check".equals(mode)){
                if(!"confirmed".equals(w.in.readUTF()))throw new IOException("Falta la confirmación del otro equipo.");
                w.out.writeUTF("confirmed");w.out.flush();
                post(()->ui.verified(this,name));return;
            }
            if("copy".equals(mode)){
                post(()->ui.status(this,"Enviando biblioteca a "+name+"…"));w.out.writeLong(archive.length());
                try(InputStream in=new FileInputStream(archive)){LibraryBackup.transfer(in,w.out,archive.length(),null);}w.out.flush();
                w.socket.setSoTimeout(1800000);
                JSONObject receipt=w.read();if(!"ok".equals(receipt.optString("op")))throw new IOException("El receptor no confirmó la importación.");
                finish("Biblioteca recibida e importada en "+name+".");
            }else{
                w.out.writeUTF(ticket);w.send(new JSONObject().put("tracks",catalog.tracks).put("lists",catalog.lists));
                post(()->ui.projection(this,catalog.tracks,catalog.lists));readControls(w);
            }
        }catch(Exception e){finish(cause(e));}finally{ticket=null;}
    }
    void join(AccountDiscovery.Peer selected){
        peer=selected;new Thread(()->{
            File zip=null;
            try(AccountWire w=openPeer()){
                control=w;w.out.writeUTF("join");w.out.writeUTF(account.device);w.out.flush();String response=w.in.readUTF();
                if("busy".equals(response))throw new IOException("Este emisor ya está conectado con otro equipo.");
                if(!mode.equals(response))throw new IOException("El modo del emisor ha cambiado.");
                if("check".equals(mode)){
                    w.out.writeUTF("confirmed");w.out.flush();
                    if(!"confirmed".equals(w.in.readUTF()))throw new IOException("El emisor no confirmó la vinculación.");
                    post(()->ui.verified(this,selected.name));return;
                }
                if("copy".equals(mode)){
                    long bytes=w.in.readLong();File dir=ctx.getCacheDir();
                    if(bytes<1||bytes>dir.getUsableSpace()-16777216L)throw new IOException("Espacio insuficiente para recibir la biblioteca.");
                    zip=archive(ctx,"entrada-");byte[] block=new byte[65536];long total=0;
                    try(OutputStream out=new FileOutputStream(zip)){
                        int lastPercent=-10;while(total<bytes){int n=w.in.read(block,0,(int)Math.min(bytes-total,block.length));if(n<0)throw new EOFException("Transferencia incompleta.");out.write(block,0,n);total+=n;
                            int percent=(int)(100.0*total/bytes);if(percent-lastPercent>=10){lastPercent=percent;post(()->ui.status(this,"Recibiendo biblioteca · "+percent+" %"));}
                        }
                    }
                    if(closed)return;post(()->ui.status(this,"Verificando y combinando la biblioteca…"));
                    String result=LibraryBackup.restore(ctx,zip);
                    try{w.send(packet("ok",0));}catch(IOException ignored){}finish(result);
                }else{
                    ticket=w.in.readUTF();JSONObject library=w.read();JSONArray tracks=library.getJSONArray("tracks");JSONObject lists=library.getJSONObject("lists");
                    post(()->ui.projection(this,tracks,lists));readControls(w);
                }
            }catch(Exception e){finish(cause(e));}finally{if(zip!=null)zip.delete();}
        },"BMS receptor").start();
    }
    private AccountWire openPeer()throws Exception{
        AccountWire wire=peer.open(ctx,account);track(wire.socket);return wire;
    }
    ProjectedLibrary.RemoteAudio source(int id)throws Exception{
        AccountWire w=openPeer();
        try{return new ProjectedLibrary.RemoteAudio(w,ticket,id){@Override public void close(){super.close();untrack(w.socket);}};}
        catch(Exception e){untrack(w.socket);w.close();throw e;}
    }
    private void readControls(AccountWire w)throws Exception{
        projecting=true;w.socket.setSoTimeout(20000);post(heartbeat);
        while(!closed){JSONObject msg=w.read();String op=msg.optString("op");if("end".equals(op)){finish("Proyección finalizada.");return;}if(!"ping".equals(op))post(()->ui.message(this,msg));}
    }
    void send(JSONObject msg){
        if(closed)return;try{writers.execute(()->{try{AccountWire w=control;if(w!=null)w.send(msg);}catch(IOException e){finish(cause(e));}});}catch(RejectedExecutionException ignored){}
    }
    public synchronized void close(){
        if(closed)return;closed=true;main.removeCallbacks(heartbeat);writers.shutdownNow();
        if(listener!=null)try{listener.close();}catch(IOException ignored){}
        Socket[] active=sockets.toArray(new Socket[0]);
        AccountWire last=control;
        boolean ending=projecting&&last!=null;
        if(ending)new Thread(()->{try{last.send(packet("end",0));}catch(IOException ignored){}},"Finalizar proyección").start();
        new Thread(()->{if(ending)SystemClock.sleep(150);for(Socket s:active)try{s.close();}catch(IOException ignored){}},"Cerrar conexión BMS").start();
        sockets.clear();control=null;ticket=null;
    }
}
