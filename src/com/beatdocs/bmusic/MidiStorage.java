package com.beatdocs.bmusic;
import java.io.*;
import java.nio.file.*;
import java.util.*;

final class MidiStorage {
    final File root,trash;
    MidiStorage(File parent){root=new File(parent,"MIDI");trash=new File(root,"Papelera");trash.mkdirs();}
    static String title(String name){
        String clean=name.replaceFirst("(?i)\\.(mid|midi|kar)$","").replaceAll("[\\p{Cntrl}\\\\/:*?\"<>|]"," ").trim();
        if(clean.isEmpty()||clean.equals(".")||clean.equals(".."))clean="Mi canción";
        return clean.substring(0,Math.min(46,clean.length()));
    }
    static byte[] read(InputStream raw)throws IOException{
        if(raw==null)throw new IOException("No se pudo abrir el archivo.");
        try(InputStream in=raw;ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buffer=new byte[16384];int n;while((n=in.read(buffer))!=-1){
                if(out.size()+n>MidiDocument.MAX)throw new IOException("El límite por MIDI es 2 MiB.");out.write(buffer,0,n);}
            return out.toByteArray();
        }
    }
    String[] list(boolean archived){
        String[] names=(archived?trash:root).list((d,n)->n.endsWith(".mid"));if(names==null)return new String[0];
        Arrays.sort(names,String.CASE_INSENSITIVE_ORDER);return names;
    }
    private File entry(File dir,String name)throws IOException{
        File f=new File(dir,name).getCanonicalFile();if(!dir.getCanonicalFile().equals(f.getParentFile())||!name.endsWith(".mid"))throw new IOException("Nombre no válido.");return f;
    }
    private File available(File dir,String title)throws IOException{
        String base=title(title);File dest=entry(dir,base+".mid");
        for(int n=2;dest.exists();n++)dest=entry(dir,base+" ("+n+").mid");return dest;
    }
    MidiDocument load(String name)throws IOException{return MidiDocument.parse(read(new FileInputStream(entry(root,name))));}
    synchronized String save(String name,byte[] bytes,boolean replace)throws IOException{
        File dest=replace?entry(root,name):available(root,name);
        if(replace&&!dest.isFile())throw new IOException("La canción ya no está en la biblioteca.");
        File temp=File.createTempFile("midi-", ".tmp",root);
        try{
            try(FileOutputStream out=new FileOutputStream(temp)){out.write(bytes);out.getFD().sync();}
            if(replace)Files.move(temp.toPath(),dest.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            else Files.move(temp.toPath(),dest.toPath());
            return dest.getName();
        }finally{temp.delete();}
    }
    synchronized String move(String name,boolean restore)throws IOException{
        File src=entry(restore?trash:root,name),dest=available(restore?root:trash,name);
        Files.move(src.toPath(),dest.toPath());return dest.getName();
    }
}
