package com.beatdocs.bmusic;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import java.io.*;
import java.nio.file.Files;
import java.util.Locale;

final class VideoImport {
    static final int REQUEST=694;
    static boolean supported(String name){return name.toLowerCase(Locale.ROOT).matches(".+\\.(mp4|m4v|3gp|webm|mkv|mov)");}
    static void pick(Studio ui){
        ui.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("video/*"),REQUEST);
    }
    static File copy(Studio ui,Uri uri)throws Exception{
        String name=uri.getLastPathSegment();
        try(Cursor c=ui.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(c!=null && c.moveToFirst() && !c.isNull(0))name=c.getString(0);
        }
        if(name==null || !supported(name))throw new IOException("Elige un video MP4, M4V, MOV, 3GP, MKV o WebM.");
        name=new File(name).getName().replaceAll("[\\p{Cntrl}\\\\/:*?\"<>|]","_");
        int dot=name.lastIndexOf('.');
        String base=name.substring(0,Math.min(80,dot)),ext=name.substring(dot);
        File dir=KaraokeVideo.folder(ui);Files.createDirectories(dir.toPath());
        File part=File.createTempFile(".import-",".partial",dir);
        try{
            try(InputStream in=ui.getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(part)){
                if(in==null)throw new IOException("El archivo no está disponible.");
                byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1){if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();out.write(buf,0,n);}
            }
            KaraokeVideo.verify(part);
            synchronized(VideoImport.class){
                File dest=new File(dir,base+ext);for(int i=2;dest.exists();i++)dest=new File(dir,base+" ("+i+")"+ext);
                Files.move(part.toPath(),dest.toPath());return dest;
            }
        }finally{part.delete();}
    }
    static void receive(Studio ui,Uri uri){
        StudioDialog wait=ui.skin.dialog().setTitle("Importar video").setMessage("Copiando a Videos de karaoke…").setNegativeButton("Cancelar",null).create();
        Thread worker=new Thread(()->{
            try{File f=copy(ui,uri);ui.runOnUiThread(()->{if(!wait.isShowing())return;wait.dismiss();
                ui.browser.scan();ui.skin.dialog().setTitle("Video importado").setMessage(f.getName()).setPositiveButton("Ensayar",(d,i)->VideoStage.play(ui,f)).setNegativeButton("Cerrar",null).show();});}
            catch(Exception e){ui.runOnUiThread(()->{if(wait.isShowing()){wait.dismiss();ui.toast("No se pudo importar el video. "+String.valueOf(e.getMessage()));}});}
        },"BMS-importar-video");wait.setOnDismissListener(d->worker.interrupt());wait.show();worker.start();
    }
}
