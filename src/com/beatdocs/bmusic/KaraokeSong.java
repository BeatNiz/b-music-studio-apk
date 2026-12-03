package com.beatdocs.bmusic;

import android.content.Context;
import android.net.Uri;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.zip.*;

/** Import one complete MIDI song or one matching MP3+G pair from a ZIP. */
final class KaraokeSong extends AudioJob {
    private final Context ctx;
    private final Uri uri;
    private byte[] graphics;
    private String lyrics;
    KaraokeSong(Context ctx,Uri uri){this.ctx=ctx;this.uri=uri;}
    private static String safeTitle(String filename){
        String leaf=filename.substring(Math.max(filename.lastIndexOf('/'),filename.lastIndexOf('\\'))+1);
        int dot=leaf.lastIndexOf('.');
        String s=(dot>0?leaf.substring(0,dot):leaf).replaceAll("[\\p{Cntrl}\\\\/:*?\"<>|]","_").replaceFirst("^[. ]+","").trim();
        return s.isEmpty()?"Karaoke":s.substring(0,Math.min(80,s.length()));
    }
    InputStream open()throws Exception{
        String filename=KaraokeFiles.name(ctx,uri),ext=KaraokeFiles.extension(filename);
        if(Arrays.asList("mid","midi","kar").contains(ext)){
            byte[] midi;
            try(InputStream in=ctx.getContentResolver().openInputStream(uri)){midi=KaraokeFiles.read(in,8*1024*1024);}
            lyrics=MidiLyrics.parse(midi);length=midi.length;name=safeTitle(filename)+".mid";return new ByteArrayInputStream(midi);
        }
        if(!ext.equals("zip"))throw new IOException("Elige un KAR, un MIDI con letra o un ZIP con MP3 y CDG.");
        File archive=File.createTempFile("karaoke-",".zip",ctx.getCacheDir());
        ZipFile zip=null;
        try{
            try(InputStream in=ctx.getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(archive)){
                if(in==null)throw new IOException("No se pudo abrir el ZIP.");
                byte[] buffer=new byte[65536];int n;long total=0;
                while((n=in.read(buffer))!=-1){
                    if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                    if((total+=n)>256L*1024*1024)throw new IOException("El ZIP supera 256 MiB.");
                    out.write(buffer,0,n);
                }
            }
            zip=new ZipFile(archive);Map<String,ZipEntry> songs=new HashMap<>(),pictures=new HashMap<>();
            if(zip.size()>1024)throw new IOException("Elige un ZIP de una sola canción.");
            Enumeration<? extends ZipEntry> entries=zip.entries();
            while(entries.hasMoreElements()){
                ZipEntry e=entries.nextElement();String path=e.getName().replace('\\','/').toLowerCase(Locale.ROOT);
                if(e.isDirectory()||path.startsWith("__macosx/")||path.contains("/._")||path.startsWith("._"))continue;
                if(path.endsWith(".mp3")||path.endsWith(".cdg")){
                    Map<String,ZipEntry> group=path.endsWith(".mp3")?songs:pictures;
                    if(group.put(path.substring(0,path.length()-4),e)!=null)throw new IOException("El ZIP contiene nombres repetidos.");
                }
            }
            songs.keySet().retainAll(pictures.keySet());
            if(songs.size()!=1)throw new IOException("El ZIP debe contener una pareja MP3 y CDG con el mismo nombre en la misma carpeta.");
            String id=songs.keySet().iterator().next();ZipEntry song=songs.get(id);
            length=song.getSize();if(length<=0||length>256L*1024*1024)throw new IOException("Tamaño del MP3 no admitido.");
            try(InputStream in=zip.getInputStream(pictures.get(id))){graphics=KaraokeFiles.read(in,CdgView.MAX);}
            name=safeTitle(song.getName())+".mp3";ZipFile handle=zip;InputStream audio=zip.getInputStream(song);
            zip=null;
            return new FilterInputStream(audio){
                public void close()throws IOException{try{super.close();}finally{try{handle.close();}finally{archive.delete();}}}
            };
        }finally{if(zip!=null){try{zip.close();}finally{archive.delete();}}else if(graphics==null)archive.delete();}
    }
    void attach(File audio)throws IOException{
        String ref=Uri.fromFile(audio).toString();
        if(graphics!=null){CdgView.install(CdgView.file(ctx,ref),graphics);KaraokeFiles.archive(ctx,ref,audio.getName().replaceFirst("(?i)\\.mp3$",".cdg"),graphics);graphics=null;}
        else if(!ctx.getSharedPreferences("practice",0).edit().putString("karaoke.lrc."+ref,lyrics).commit())throw new IOException("No se pudo guardar la letra MIDI.");
    }
    void disconnect(){}
}
