package com.beatdocs.bmusic;

import java.io.*;
import java.util.UUID;

/** Keep the audio and its original relative path together across process restarts. */
final class TrackTrash {
    final File library, bin;
    TrackTrash(File library){
        this.library=library;
        bin=new File(library.getParentFile(),".papelera-bms");
    }
    static File audio(File entry){File legacy=new File(entry,"audio");return legacy.exists()?legacy:new File(entry,"audio.wav");}
    private static File meta(File entry){File legacy=new File(entry,"ruta");return legacy.exists()?legacy:new File(entry,"ruta.wav");}
    static File child(File parent,String path)throws IOException{
        File root=parent.getCanonicalFile(), file=new File(root,path).getCanonicalFile();
        if(!file.getPath().startsWith(root.getPath()+File.separator))throw new IOException("Ruta fuera de la carpeta.");
        return file;
    }
    static void mkdir(File dir)throws IOException{
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Carpeta no disponible.");
    }
    File move(File source)throws IOException{
        String root=library.getCanonicalPath()+File.separator;
        String path=source.getCanonicalPath();
        boolean categorized=library.equals(Track.importDirectory()) && Track.managed(source);
        if(!source.isFile()||(!categorized&&!path.startsWith(root)))throw new IOException("Solo se pueden retirar pistas importadas.");
        mkdir(bin);
        File entry=new File(bin,UUID.randomUUID().toString());
        if(!entry.mkdir())throw new IOException("No se pudo crear la entrada en la papelera.");
        File meta=meta(entry),audio=audio(entry);
        try{
            try(DataOutputStream out=new DataOutputStream(new FileOutputStream(meta))){
                out.writeUTF(categorized?"v2:"+Track.root().toPath().toRealPath().relativize(source.toPath().toRealPath()):path.substring(root.length()));out.flush();
            }
            if(!source.renameTo(audio))throw new IOException("No se pudo mover la pista.");
        }finally{if(!audio.exists()){meta.delete();entry.delete();}}
        return entry;
    }
    File destination(File entry)throws IOException{
        if(!bin.getCanonicalFile().equals(entry.getCanonicalFile().getParentFile()))
            throw new IOException("Entrada no válida.");
        try(DataInputStream in=new DataInputStream(new FileInputStream(meta(entry)))){
            String stored=in.readUTF();
            if(stored.startsWith("v2:") && library.equals(Track.importDirectory())){
                File dest=child(Track.root(),stored.substring(3));if(!Track.managed(dest))throw new IOException("Carpeta no válida.");return dest;
            }
            return child(library,stored);
        }
    }
    File restore(File entry)throws IOException{
        File dest=destination(entry);
        if(dest.exists())throw new IOException("Ya existe un archivo en esa ruta. Conservamos ambos. Mueve primero el que está en la biblioteca.");
        mkdir(dest.getParentFile());
        if(!audio(entry).renameTo(dest))throw new IOException("No se pudo restaurar la pista.");
        cleanup(entry);return dest;
    }
    void erase(File entry)throws IOException{
        destination(entry);
        if(!audio(entry).delete())throw new IOException("No se pudo eliminar el archivo.");
        cleanup(entry);
    }
    private void cleanup(File entry){meta(entry).delete();entry.delete();}
}
