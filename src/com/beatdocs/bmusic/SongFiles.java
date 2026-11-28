package com.beatdocs.bmusic;

import android.content.*;
import android.database.Cursor;
import android.media.MediaPlayer;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.webkit.MimeTypeMap;
import java.io.*;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Copy audio by streaming it into shared Music, then publish the completed file to Android. */
final class SongFiles {
    static final int PICK_AUDIO=48;
    private final Studio ui;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private Future<?> job;
    private int generation;
    private boolean closed;

    SongFiles(Studio ui){this.ui=ui;}
    void close(){closed=true;cancel();io.shutdownNow();}
    private void cancel(){generation++;if(job!=null)job.cancel(true);job=null;}
    private boolean active(){return !closed && !ui.isFinishing();}

    void pick(){
        ui.skin.dialog().lesson(Lesson.IMPORT).setTitle("Importar canción").setItems(new String[]{
            "Descargas","Música","Carpetas de la tablet","Elegir desde otra aplicación"},
            (dialog,i)->{
                File storage=Environment.getExternalStorageDirectory();
                if(i==3){
                    Intent intent=new Intent(Intent.ACTION_GET_CONTENT).setType("audio/*");
                    intent.addCategory(Intent.CATEGORY_OPENABLE);
                    try{ui.startActivityForResult(intent,PICK_AUDIO);}
                    catch(ActivityNotFoundException ex){ui.toast("Elige una carpeta de la tablet.");folder(storage,storage);}
                    return;
                }
                File dir=i==0?Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                        :i==1?Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC):storage;
                folder(dir,storage);
            }).show();
    }
    private void folder(File dir,File root){
        io.execute(()->{
            File[] entries=dir.listFiles(f->!f.isHidden() && (f.isDirectory() || extension(f.getName())!=null));
            ArrayList<String> labels=new ArrayList<String>();
            boolean parent=!dir.equals(root);
            if(parent)labels.add("↑  Subir una carpeta");
            if(entries!=null){
                Arrays.sort(entries,(a,b)->a.isDirectory()==b.isDirectory()
                        ?a.getName().compareToIgnoreCase(b.getName()):a.isDirectory()?-1:1);
                for(File f:entries)labels.add(f.isDirectory()?f.getName()+" /":f.getName());
            }
            ui.runOnUiThread(()->{
                if(!active())return;
                StudioDialog.Builder menu=ui.skin.dialog().setTitle(dir.equals(root)?"Carpetas de la tablet":dir.getName());
                if(entries==null || entries.length==0){
                    menu.setMessage("No se encontraron canciones ni carpetas disponibles aquí.")
                        .setPositiveButton("Elegir otra carpeta",(d,n)->folder(parent?dir.getParentFile():root,root));
                }else menu.setItems(labels.toArray(new String[0]),(d,n)->{
                    if(parent&&n==0){folder(dir.getParentFile(),root);return;}
                    File item=entries[n-(parent?1:0)];
                    if(item.isDirectory())folder(item,root);else receive(Uri.fromFile(item));
                });
                menu.setNegativeButton("Cancelar",null).show();
            });
        });
    }
    void receive(Uri uri){
        if(uri==null || !("content".equals(uri.getScheme()) || "file".equals(uri.getScheme()))){
            ui.toast("Elige un archivo de audio de la tablet.");return;
        }
        if("file".equals(uri.getScheme())){
            try{
                String path=new File(uri.getPath()).getCanonicalPath();
                File root=Environment.getExternalStorageDirectory();
                if(!path.startsWith(root.getCanonicalPath()+File.separator) &&
                    !path.startsWith(new File("/mnt/extSdCard").getCanonicalPath()+File.separator)){
                    ui.toast("Elige una canción del almacenamiento compartido.");return;
                }
            }catch(Exception ex){ui.toast("Ruta de audio no válida.");return;}
        }
        copy(uri,null);
    }
    void copyOriginal(Track t){copy(t.uri,t);}
    void exportMenu(){
        final Track t=ui.e.track==null?Track.demo():ui.e.track;
        boolean practice=ui.e.prepared && ui.e.track!=null;
        String[] choices=practice?new String[]{"Guardar el archivo original","Guardar con velocidad y tono actuales (WAV)"}
                :new String[]{"Guardar el archivo original"};
        ui.skin.dialog().lesson(Lesson.EXPORT).setTitle("Exportar · "+t.title).setItems(choices,(d,i)->{
            if(i==0)copyOriginal(t);
            else if(t.equals(ui.e.track)&&ui.valid())ui.practice.export();
            else ui.toast("La canción cambió. Vuelve a elegir la que quieres exportar.");
        }).show();
    }

    private static String extension(String name){
        int dot=name.lastIndexOf('.');
        if(dot<0)return null;
        String ext=name.substring(dot+1).toLowerCase(Locale.US);
        return Arrays.asList("mp3","wav","m4a","aac","ogg","oga","flac","amr","awb","mid","midi","wma","3ga").contains(ext)?ext:null;
    }
    private String fileName(Uri uri,Track source) throws IOException {
        if(uri==null)return "Estudio en La menor.wav";
        String name=null,mime=null;
        if("content".equals(uri.getScheme())){
            try(Cursor c=ui.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
                if(c!=null && c.moveToFirst())name=c.getString(0);
            }catch(RuntimeException ignored){}
            mime=ui.getContentResolver().getType(uri);
        }
        if(name==null || name.trim().length()==0)name=uri.getLastPathSegment();
        if(name==null)name="Canción";
        String ext=extension(name);
        if(ext==null){
            if(mime==null || !mime.startsWith("audio/"))throw new IOException("Elige un archivo de audio compatible.");
            ext=mime.contains("wav")?"wav":mime.equals("audio/mpeg")?"mp3":MimeTypeMap.getSingleton().getExtensionFromMimeType(mime);
            if(ext==null || !ext.matches("[a-zA-Z0-9]{1,8}"))throw new IOException("No se reconoce el formato de audio.");
            if(source!=null)name=source.title;
        }else name=name.substring(0,name.lastIndexOf('.'));
        name=name.replaceAll("[\\p{Cntrl}\\\\/:*?\"<>|]","_").replaceAll("^[. ]+|[. ]+$","").trim();
        if(name.length()>60)name=name.substring(0,60);
        return (name.isEmpty()?"Canción":name)+"."+ext;
    }

    private void copy(Uri uri,Track original){
        boolean importing=original==null;
        if(job!=null){ui.toast("Ya hay una copia en curso.");return;}
        final int id=++generation;
        StudioDialog progress=ui.skin.dialog().setTitle(importing?"Importando canción":"Exportando original")
            .setMessage("Copiando el archivo de audio…").setNegativeButton("Cancelar",(d,i)->cancel()).create();
        progress.setOnCancelListener(d->cancel());progress.show();
        job=io.submit(()->{
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
            File temp=null;
            try{
                File music=Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC);
                File dir=new File(music,"B-Music Studio/"+(importing?"Importadas":"Exportadas"));
                if(!dir.isDirectory() && !dir.mkdirs())throw new IOException("No se pudo abrir la carpeta de música.");
                String name=fileName(uri,original);
                temp=File.createTempFile(".bm-", ".partial",dir);
                try(InputStream in=uri==null?ui.getAssets().open("estudio.wav"):ui.getContentResolver().openInputStream(uri);
                    OutputStream out=new FileOutputStream(temp)){
                    if(in==null)throw new IOException("No se pudo abrir el archivo.");
                    byte[] buffer=new byte[32768];long size=0,nextCheck=0;int count;
                    while((count=in.read(buffer))!=-1){
                        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                        if(size>=nextCheck){
                            if(dir.getUsableSpace()<16L*1024*1024)throw new IOException("Falta espacio en la tablet.");
                            nextCheck=size+1024*1024;
                        }
                        out.write(buffer,0,count);size+=count;
                    }
                    if(size==0)throw new IOException("El archivo está vacío.");
                }
                if(importing)checkAudio(temp);
                if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                File file=publish(temp,dir,name);
                String mime=MimeTypeMap.getSingleton().getMimeTypeFromExtension(extensionOrSuffix(file));
                ui.runOnUiThread(()->scanCopy(file,mime,importing,id,progress));
            }catch(Exception ex){
                final String why=ex instanceof IOException && ex.getMessage()!=null?ex.getMessage():"El archivo no está disponible.";
                ui.runOnUiThread(()->{if(active() && id==generation){job=null;progress.dismiss();
                    ui.skin.dialog().setTitle("No se pudo copiar la canción").setMessage(why)
                        .setPositiveButton("Cerrar",null).show();}});
            }finally{if(temp!=null)temp.delete();}
        });
    }
    private void scanCopy(File file,String mime,boolean importing,int id,StudioDialog progress){
        // A file is already saved even if the device's media scanner is unavailable.
        Runnable delayed=()->finishCopy(file,null,importing,id,progress);
        ui.h.postDelayed(delayed,8000);
        try{
            MediaScannerConnection.scanFile(ui.getApplicationContext(),new String[]{file.getPath()},new String[]{mime},
                (path,indexed)->ui.runOnUiThread(()->{
                    ui.h.removeCallbacks(delayed);
                    Playback p=Playback.shared;
                    if(p!=null && p.screen!=null)p.screen.browser.scan();
                    finishCopy(file,indexed,importing,id,progress);
                }));
        }catch(RuntimeException ex){ui.h.removeCallbacks(delayed);delayed.run();}
    }
    private void finishCopy(File file,Uri indexed,boolean importing,int id,StudioDialog progress){
        if(!active() || id!=generation || job==null)return;
        job=null;progress.dismiss();
        if(importing)imported(file,indexed);else exported(file,indexed);
    }
    private static String extensionOrSuffix(File f){
        String name=f.getName();return name.substring(name.lastIndexOf('.')+1).toLowerCase(Locale.US);
    }
    private static void checkAudio(File file) throws IOException {
        MediaPlayer probe=new MediaPlayer();
        try{
            probe.setDataSource(file.getPath());probe.prepare();
            if(probe.getDuration()<=0 || probe.getVideoWidth()>0)throw new IOException("La tablet no reconoce este archivo como una canción.");
        }catch(RuntimeException ex){throw new IOException("La tablet no pudo leer el audio.");}
        finally{probe.release();}
    }
    private static File publish(File temp,File dir,String name)throws IOException{
        int dot=name.lastIndexOf('.');
        for(int i=1;;i++){
            String candidate=i==1?name:name.substring(0,dot)+" ("+i+")"+name.substring(dot);
            File dest=new File(dir,candidate);
            if(!dest.createNewFile())continue;
            if(temp.renameTo(dest))return dest;
            dest.delete();throw new IOException("No se pudo terminar la copia.");
        }
    }
    private void imported(File file,Uri indexed){
        StudioDialog.Builder done=ui.skin.dialog().setTitle("Canción importada")
                .setMessage("Guardada en Música/B-Music Studio/Importadas/\n"+file.getName());
        done.setPositiveButton("Abrir canción",(d,n)->{
            ui.onlySaved=false;ui.browser.clearFilter();
            for(Track track:ui.tracks)if(indexed!=null && indexed.equals(track.uri)){ui.open(track,false);return;}
            ui.open(new Track(file.getName(),"Canción importada",indexed==null?Uri.fromFile(file):indexed),false);
        });
        done.setNegativeButton("Listo",null).show();
    }
    void exported(File file,Uri indexed){
        StudioDialog.Builder done=ui.skin.dialog().setTitle("Canción exportada").setMessage("Guardada en\n"+file.getPath())
                .setPositiveButton("Listo",null);
        done.setNeutralButton("Compartir…",(d,n)->shareExport(file,indexed,false))
            .setNegativeButton("Bluetooth",(d,n)->shareExport(file,indexed,true)).show();
    }
    private void shareExport(File file,Uri indexed,boolean bluetooth){
        if(indexed!=null){if(bluetooth)ui.bluetooth.send(indexed);else share(indexed);return;}
        MediaScannerConnection.scanFile(ui.getApplicationContext(),new String[]{file.getPath()},null,(p,uri)->ui.runOnUiThread(()->{
            if(!active())return;
            if(uri==null){ui.toast("El archivo está guardado. Puedes abrirlo desde Mis archivos.");return;}
            if(bluetooth)ui.bluetooth.send(uri);else share(uri);
        }));
    }
    private void share(Uri uri){
        String mime=ui.getContentResolver().getType(uri);
        Intent send=new Intent(Intent.ACTION_SEND).setType(mime==null?"audio/*":mime);
        send.putExtra(Intent.EXTRA_STREAM,uri);send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try{ui.startActivity(Intent.createChooser(send,"Compartir canción"));}
        catch(ActivityNotFoundException ex){ui.toast("No hay una aplicación para compartir audio.");}
    }
}
