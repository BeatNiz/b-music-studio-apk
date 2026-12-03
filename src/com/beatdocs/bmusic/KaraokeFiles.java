package com.beatdocs.bmusic;

import android.content.Context;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.database.Cursor;
import java.io.*;
import java.nio.*;
import java.nio.charset.*;
import java.util.*;
import java.util.regex.*;

final class KaraokeFiles {
    static File privateFolder(Context ctx){return new File(ctx.getFilesDir(),"Karaokes");}
    static boolean companion(File f){return Arrays.asList("cdg","txt","srt","lrc","vtt").contains(extension(f.getName()));}
    static void archive(Context ctx,String owner,String name,byte[] data)throws IOException{
        name=new File(name.replace('\\','/')).getName().replaceAll("[\\p{Cntrl}:/]","_");
        if(name.startsWith(".")||name.length()>140)name="Letra."+extension(name);
        if(!companion(new File(name)))return;
        File dir=Track.folder("Karaokes"),temp;
        try{TrackTrash.mkdir(dir);temp=File.createTempFile(".letra-","."+extension(name),dir);}
        catch(IOException denied){dir=privateFolder(ctx);TrackTrash.mkdir(dir);temp=File.createTempFile(".letra-",".tmp",dir);}
        try{java.nio.file.Files.write(temp.toPath(),data);File archived=SongFiles.publish(temp,dir,name,true);Versions.saved(ctx,owner,archived);}
        finally{temp.delete();}
    }
    static List<Track> companions(Context ctx){
        ArrayList<Track> result=new ArrayList<>();
        for(File dir:new File[]{Track.folder("Karaokes"),privateFolder(ctx)}){
            File[] files=dir.listFiles();if(files==null)continue;
            for(File f:files)if(f.isFile()&&!f.isHidden()&&companion(f)){
                Track t=new Track(f.getName(),"Archivo de karaoke",Uri.fromFile(f));t.document=true;t.folder="Karaokes";result.add(t);
            }
        }
        return result;
    }
    static String name(Context context,Uri uri){
        try(Cursor c=context.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(c!=null && c.moveToFirst() && c.getString(0)!=null)return c.getString(0);
        }catch(RuntimeException ignored){}
        return uri.getLastPathSegment()==null?"":uri.getLastPathSegment();
    }
    static String extension(String name){int dot=name.lastIndexOf('.');return dot<0?"":name.substring(dot+1).toLowerCase(Locale.ROOT);}
    static byte[] read(InputStream in,int limit)throws IOException{
        if(in==null)throw new IOException("No se pudo abrir el archivo.");
        ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] data=new byte[8192];int n;
        while((n=in.read(data))!=-1){
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            if(out.size()+n>limit)throw new IOException("El archivo de karaoke supera el tamaño admitido.");
            out.write(data,0,n);
        }
        return out.toByteArray();
    }
    static String decode(byte[] bytes){
        Charset charset=StandardCharsets.UTF_8;int skip=0;
        if(bytes.length>=2 && bytes[0]==-1 && bytes[1]==-2){charset=StandardCharsets.UTF_16LE;skip=2;}
        else if(bytes.length>=2 && bytes[0]==-2 && bytes[1]==-1){charset=StandardCharsets.UTF_16BE;skip=2;}
        else if(bytes.length>=3 && bytes[0]==-17 && bytes[1]==-69 && bytes[2]==-65)skip=3;
        try{return charset.newDecoder().decode(ByteBuffer.wrap(bytes,skip,bytes.length-skip)).toString();}
        catch(CharacterCodingException e){return new String(bytes,Charset.forName("windows-1252"));}
    }
    static String lyrics(byte[] bytes,String extension,int duration)throws IOException{
        if(extension.equals("kar")||extension.equals("mid")||extension.equals("midi"))return MidiLyrics.parse(bytes);
        String text=decode(bytes).replace("\r\n","\n").replace('\r','\n');
        if(text.indexOf(0)>=0)throw new IOException("Este archivo no contiene una letra de texto.");
        if(extension.equals("vtt")||extension.equals("srt")||text.startsWith("WEBVTT"))text=subtitles(text,duration);
        else if(!extension.isEmpty()&&!extension.equals("txt")&&!extension.equals("lrc"))throw new IOException("Elige una letra LRC, TXT, SRT o VTT, un MIDI karaoke o gráficos CDG.");
        if(text.trim().isEmpty() || text.length()>64000)throw new IOException("La letra debe contener de 1 a 64 000 caracteres.");
        return text;
    }
    private static final Pattern CUE=Pattern.compile("((?:\\d+:)?\\d{2}:\\d{2}[.,]\\d{3})\\s+-->\\s+((?:\\d+:)?\\d{2}:\\d{2}[.,]\\d{3})(?:\\s+.*)?");
    private static int time(String s)throws IOException{
        String[] parts=s.replace(',','.').split("[:.]");
        try{
            long ms=0;for(int i=0;i<parts.length-1;i++)ms=Math.addExact(Math.multiplyExact(ms,60),Long.parseLong(parts[i]));
            ms=Math.addExact(Math.multiplyExact(ms,1000),Long.parseLong(parts[parts.length-1]));
            if(ms>59999999)throw new ArithmeticException();return (int)ms;
        }catch(RuntimeException e){throw new IOException("Tiempo de subtítulo fuera de rango.");}
    }
    private static String subtitles(String text,int duration)throws IOException{
        TreeMap<Integer,String> cues=new TreeMap<>();int lastEnd=-1;
        for(String block:text.trim().split("\\n[ \\t]*\\n+")){
            String[] lines=block.split("\\n");int i=0;
            if(lines[0].startsWith("WEBVTT")||lines[0].startsWith("NOTE")||lines[0].equals("STYLE")||lines[0].equals("REGION"))continue;
            if(!lines[0].contains("-->"))i++;
            if(i>=lines.length)continue;
            Matcher m=CUE.matcher(lines[i].trim());if(!m.matches())throw new IOException("Revisa los tiempos de los subtítulos.");
            int start=time(m.group(1)),end=time(m.group(2));
            if(end<=start)throw new IOException("Un subtítulo termina antes de empezar.");
            StringBuilder line=new StringBuilder();
            while(++i<lines.length){
                String part=android.text.Html.fromHtml(lines[i],android.text.Html.FROM_HTML_MODE_LEGACY).toString().trim();
                if(!part.isEmpty()){if(line.length()>0)line.append(' ');line.append(part);}
            }
            if(line.length()==0)continue;
            if(lastEnd>=0 && lastEnd<start)cues.put(lastEnd,"");
            cues.put(start,line.toString());lastEnd=end;
        }
        if(cues.isEmpty())throw new IOException("No se encontraron subtítulos con tiempos.");
        if(lastEnd>=0 && lastEnd<duration)cues.put(lastEnd,"");
        return Karaoke.encode(cues);
    }
}
