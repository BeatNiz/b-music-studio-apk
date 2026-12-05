package com.beatdocs.bmusic;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/** A temporary download on one local subnet. Both BMS and a browser use the same form. */
final class LibraryLan implements Closeable {
    private static final SecureRandom RANDOM=new SecureRandom();
    private static final String FORM="<!doctype html><html lang=es><meta charset=utf-8><meta name=viewport content='width=device-width,initial-scale=1'><title>Biblioteca BMS</title><h1>Biblioteca BMS</h1><form method=post action='/biblioteca'><label>Código de la pantalla de BMS <input name=clave inputmode=numeric maxlength=8 required></label> <button>Descargar ZIP</button></form></html>";
    private final ServerSocket server;
    private final Inet4Address local;
    private final int prefix;
    final String code=String.format(Locale.ROOT,"%08d",RANDOM.nextInt(100000000));
    String address(){return local.getHostAddress()+":"+server.getLocalPort();}
    private volatile Socket active;
    private volatile boolean closed;
    private int failures;

    LibraryLan(Inet4Address local,int prefix)throws IOException{
        this.local=local;this.prefix=prefix;
        server=new ServerSocket();
        try{server.bind(new InetSocketAddress(local,0),3);server.setSoTimeout(1000);}
        catch(IOException e){server.close();throw e;}
    }
    static boolean onLink(InetAddress a,InetAddress b,int prefix){
        byte[] first=a.getAddress(),second=b.getAddress();
        if(first.length!=4||second.length!=4||prefix<1||prefix>32||b.isMulticastAddress()||b.isAnyLocalAddress())return false;
        for(int i=0;i<prefix;i++)if(((first[i/8]^second[i/8])&(128>>(i%8)))!=0)return false;
        return true;
    }
    static InetSocketAddress endpoint(String entered)throws IOException{
        String address=entered.trim().replaceFirst("^http://","").replaceFirst("/$","");
        if(!address.matches("([0-9]{1,3}\\.){3}[0-9]{1,3}:[0-9]{1,5}"))throw new IOException("Escribe la dirección y el puerto que muestra el emisor.");
        String[] parts=address.split(":");byte[] bytes=new byte[4];String[] numbers=parts[0].split("\\.");
        for(int i=0;i<4;i++){int n=Integer.parseInt(numbers[i]);if(n>255)throw new IOException("Dirección no válida.");bytes[i]=(byte)n;}
        int port=Integer.parseInt(parts[1]);if(port<1||port>65535)throw new IOException("Puerto no válido.");
        return new InetSocketAddress(InetAddress.getByAddress(bytes),port);
    }
    private static String line(InputStream in)throws IOException{
        ByteArrayOutputStream buffer=new ByteArrayOutputStream();
        while(buffer.size()<4096){
            int next=in.read();if(next==-1)throw new EOFException();
            if(next=='\n')return buffer.toString("US-ASCII").replaceFirst("\\r$","");
            buffer.write(next);
        }
        throw new IOException("Cabecera demasiado larga.");
    }
    private static long headers(InputStream in)throws IOException{
        long length=-1;
        for(int i=0;i<64;i++){
            String header=line(in);if(header.isEmpty())return length;
            if(header.regionMatches(true,0,"Content-Length:",0,15)){
                try{if(length>=0)throw new NumberFormatException();length=Long.parseLong(header.substring(15).trim());if(length<0)throw new NumberFormatException();}
                catch(NumberFormatException e){throw new IOException("Longitud no válida.");}
            }
        }
        throw new IOException("Demasiadas cabeceras.");
    }
    private static void ascii(OutputStream out,String text)throws IOException{out.write(text.getBytes(StandardCharsets.US_ASCII));}
    private static void reply(OutputStream out,String status,String body)throws IOException{
        byte[] bytes=body.getBytes(StandardCharsets.UTF_8);
        ascii(out,"HTTP/1.0 "+status+"\r\nContent-Type: text/html; charset=utf-8\r\nCache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\nContent-Length: "+bytes.length+"\r\nConnection: close\r\n\r\n");out.write(bytes);
    }
    private boolean serve(Socket peer,File archive)throws IOException{
        if(!onLink(local,peer.getInetAddress(),prefix))return false;
        peer.setSoTimeout(4000);
        InputStream in=new BufferedInputStream(peer.getInputStream());OutputStream out=peer.getOutputStream();
        String request=line(in);long length=headers(in);
        if(request.matches("GET / HTTP/1\\.[01]")){reply(out,"200 OK",FORM);return false;}
        if(!request.matches("POST /biblioteca HTTP/1\\.[01]")){reply(out,"404 Not Found","Revisa la dirección de BMS.");return false;}
        if(length!=14){reply(out,"400 Bad Request","Introduce los ocho dígitos.");return false;}
        byte[] body=new byte[14];new DataInputStream(in).readFully(body);
        if(!("clave="+code).equals(new String(body,StandardCharsets.US_ASCII))){
            failures++;reply(out,"403 Forbidden","Código incorrecto. Vuelve a la página anterior.");return false;
        }
        ascii(out,"HTTP/1.0 200 OK\r\nContent-Type: application/zip\r\nContent-Disposition: attachment; filename=\"Biblioteca-BMS.zip\"\r\nCache-Control: no-store\r\nContent-Length: "+archive.length()+"\r\nConnection: close\r\n\r\n");
        try(InputStream file=new BufferedInputStream(new FileInputStream(archive))){LibraryBackup.transfer(file,out,archive.length(),null);}
        out.flush();return true;
    }
    String send(File archive)throws IOException{
        long start=System.nanoTime();
        while(!closed&&System.nanoTime()-start<TimeUnit.MINUTES.toNanos(10)&&failures<6){
            Socket peer;
            try{peer=server.accept();}catch(SocketTimeoutException e){continue;}
            try(Socket connection=peer){
                active=connection;
                if(!closed&&serve(connection,archive))return "Se envió el ZIP. El otro dispositivo puede importar la biblioteca.";
            }catch(IOException ignored){/* The recipient can retry with the displayed code. */}
            finally{active=null;}
        }
        return failures>=6?"Se cerró el envío tras varios códigos incorrectos.":"El envío se cerró. Puedes iniciar otro.";
    }
    public void close(){
        closed=true;
        try{server.close();}catch(IOException ignored){}
        Socket peer=active;if(peer!=null)try{peer.close();}catch(IOException ignored){}
    }
    static void download(Socket socket,InetSocketAddress endpoint,String code,File output)throws IOException{
        if(!code.matches("[0-9]{8}"))throw new IOException("Introduce el código de ocho dígitos.");
        socket.connect(endpoint,8000);socket.setSoTimeout(30000);
        ascii(socket.getOutputStream(),"POST /biblioteca HTTP/1.0\r\nContent-Type: application/x-www-form-urlencoded\r\nContent-Length: 14\r\nConnection: close\r\n\r\nclave="+code);
        InputStream in=new BufferedInputStream(socket.getInputStream());String status=line(in);long length=headers(in);
        if(status.contains(" 403 "))throw new IOException("El código no coincide.");
        if(!status.matches("HTTP/1\\.[01] 200 .*")||length<=0)throw new IOException("El emisor no tiene una biblioteca disponible.");
        if(length>output.getAbsoluteFile().getParentFile().getUsableSpace()-16*1024*1024L)throw new IOException("No hay espacio para recibir la biblioteca.");
        try(OutputStream out=new BufferedOutputStream(new FileOutputStream(output))){
            if(LibraryBackup.transfer(in,out,length,null)!=length)throw new EOFException("El envío quedó incompleto. Vuelve a intentarlo.");
        }
    }
}
