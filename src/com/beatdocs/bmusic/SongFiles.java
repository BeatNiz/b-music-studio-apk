package com.beatdocs.bmusic;

import android.content.*;
import android.database.Cursor;
import android.media.MediaPlayer;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.*;
import android.provider.OpenableColumns;
import android.webkit.MimeTypeMap;
import android.widget.LinearLayout;
import java.io.*;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/** Copy audio by streaming it into shared Music, then publish the completed file to Android. */
final class SongFiles {
    static final int PICK_AUDIO=48, SAVE_AUDIO=49, PICK_KARAOKE=50;
    private File pendingExport;
    private String exportName;
    private final Studio ui;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private Future<?> job;
    private int generation;
    private AudioJob remote;
    private boolean closed;

    SongFiles(Studio ui){this.ui=ui;}
    void close(){closed=true;cancel();io.shutdownNow();}
    private void cancel(){generation++;if(job!=null)job.cancel(true);job=null;if(remote!=null){final AudioJob old=remote;remote=null;new Thread(old::disconnect,"Cancelar descarga").start();}}
    private boolean active(){return !closed && !ui.isFinishing();}

    void pick(){
        ui.skin.dialog().setTitle("Importar / exportar").setItems(new String[]{
            "Añadir a mi biblioteca", "Exportar una pista", "Pasar mi biblioteca a otro equipo"
        },(dialog,i)->{
            if(i==0)addMenu();
            else if(i==1)exportMenu();
            else LibraryTransfer.menu(ui);
        }).show();
    }

    private void addMenu(){
        String lyrics=ui.e.prepared?"Letra o gráficos para «"+ui.e.track.title+"»":"Letra o gráficos para una pista";
        ui.skin.dialog().lesson(Lesson.IMPORT).setTitle("Añadir a mi biblioteca").setItems(new String[]{
            "Audio del dispositivo · uno o varios archivos", "Audio de YouTube", "Video de karaoke del dispositivo",
            lyrics, "Canción de karaoke · KAR, MIDI o ZIP (MP3+G)"
        },(dialog,i)->{
            if(i==1){NativeAudio.youtube(ui,this);return;}
            if(i==3){ui.karaoke.transfer(false);return;}
            boolean karaoke=i==4;
            try{
                if(i==2){VideoImport.pick(ui);return;}
                Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType(karaoke?"*/*":"audio/*")
                    .addCategory(Intent.CATEGORY_OPENABLE).putExtra(Intent.EXTRA_ALLOW_MULTIPLE,!karaoke);
                ui.startActivityForResult(intent,karaoke?PICK_KARAOKE:PICK_AUDIO);
            }catch(ActivityNotFoundException ex){ui.toast("No se pudo abrir el selector de archivos.");}
        }).setNegativeButton("Atrás",(dialog,i)->pick()).show();
    }

    void selection(Intent data){
        LinkedHashSet<Uri> uris=new LinkedHashSet<>();
        if(data.getData()!=null && "content".equals(data.getData().getScheme()))uris.add(data.getData());
        if(Intent.ACTION_SEND_MULTIPLE.equals(data.getAction())){
            ArrayList<?> shared=data.getParcelableArrayListExtra(Intent.EXTRA_STREAM);
            if(shared!=null)for(Object entry:shared){
                if(entry instanceof Uri && "content".equals(((Uri)entry).getScheme()))uris.add((Uri)entry);
            }
        }
        ClipData clips=data.getClipData();
        if(clips!=null)for(int i=0;i<clips.getItemCount();i++){
            Uri uri=clips.getItemAt(i).getUri();
            if(uri!=null && "content".equals(uri.getScheme()))uris.add(uri);
        }
        if(uris.size()==1){receive(uris.iterator().next());return;}
        if(!uris.isEmpty())batch(new ArrayList<>(uris));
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
    void exportMenu(){
        final Track t=ui.e.track==null?Track.demo():ui.e.track;
        boolean prepared=ui.e.prepared && ui.e.track!=null;
        List<String> choices=new ArrayList<>();
        choices.add("Pista de audio original");
        if(prepared){
            choices.add("Canción con velocidad y tono actuales · WAV");
            choices.add("Fragmento A–B · WAV");
            choices.add("Letra de karaoke · LRC o TXT");
        }
        ui.skin.dialog().guide(Tutorial.Panel.EXPORT_MENU).setTitle("Exportar · "+t.title).setItems(choices.toArray(new String[0]),(d,i)->{
            if(i==0){exportOriginal(t);return;}
            if(!t.equals(ui.e.track)||!ui.valid()){ui.toast("Vuelve a elegir la canción.");return;}
            if(i==3)ui.karaoke.transfer(true);
            else ui.practice.export(i==2);
        }).show();
    }

    File exportStage(){
        return new File(ui.getCacheDir(),"export-"+UUID.randomUUID()+".audio");
    }
    void exportOriginal(Track track){
        if(job!=null){ui.toast("Hay una transferencia en curso.");return;}
        int id=++generation;
        StudioDialog dialog=ui.skin.dialog().setTitle("Preparando el original").setMessage(track.title)
            .setNegativeButton("Cancelar",(d,i)->cancel()).create();
        dialog.setOnCancelListener(d->cancel());dialog.show();
        job=io.submit(()->{
            File stage=exportStage();
            try{
                String name=fileName(track.uri,track);
                try(InputStream in=WaveFile.open(ui,track);OutputStream out=new FileOutputStream(stage)){stream(in,out);}
                ui.runOnUiThread(()->{
                    if(!active()||id!=generation){stage.delete();return;}
                    job=null;dialog.dismiss();destination(stage,name);
                });
            }catch(Exception ex){
                stage.delete();ui.runOnUiThread(()->{if(active()&&id==generation){job=null;dialog.dismiss();ui.toast("No se pudo leer el original.");}});
            }
        });
    }
    private static void stream(InputStream in,OutputStream out)throws IOException{
        byte[] data=new byte[65536];int count;
        while((count=in.read(data))!=-1){
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            out.write(data,0,count);
        }
    }
    void saveEdition(File stage,String name,String source,Edition edition,String category){
        io.execute(()->{
            File temp=null;
            try{
                File dir=Track.folder(category);TrackTrash.mkdir(dir);temp=File.createTempFile(".bm-", ".wav",dir);
                try(InputStream in=new FileInputStream(stage);OutputStream out=new FileOutputStream(temp)){stream(in,out);}
                checkAudio(temp);
                File edited=publish(temp,dir,name.replaceAll("[\\p{Cntrl}\\\\/:*?\"<>|]","_"),false);
                Versions.saved(ui,source,edited);
                if(edition!=null)edition.apply(ui,edited);
                MediaScannerConnection.scanFile(ui,new String[]{edited.getPath()},null,(p,u)->ui.runOnUiThread(()->{if(active())ui.browser.scan();}));
                ui.runOnUiThread(()->{if(active())imported(edited,null,false);});
            }catch(Exception ex){ui.runOnUiThread(()->{if(active())ui.toast("No se completó el reemplazo: "+ex.getMessage());});}
            finally{if(temp!=null)temp.delete();stage.delete();}
        });
    }
    void destination(File stage,String name){
        pendingExport=stage;exportName=name;
        String mime=MimeTypeMap.getSingleton().getMimeTypeFromExtension(extensionOrSuffix(new File(name)));
        Intent picker=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType(mime==null?"audio/*":mime).putExtra(Intent.EXTRA_TITLE,name);
        try{ui.startActivityForResult(picker,SAVE_AUDIO);}
        catch(ActivityNotFoundException e){stage.delete();pendingExport=null;ui.toast("No hay un selector de destino disponible.");}
    }
    void savePicker(Bundle state){
        if(pendingExport!=null){state.putString("export.stage",pendingExport.getName());state.putString("export.name",exportName);}
    }
    void restorePicker(Bundle state){
        if(state==null)return;
        String file=state.getString("export.stage"),name=state.getString("export.name");
        if(file!=null && file.matches("export-[a-f0-9-]{36}\\.audio") && name!=null){
            pendingExport=new File(ui.getCacheDir(),file);exportName=name;
        }
    }
    void saveResult(Uri uri){
        File file=pendingExport;String name=exportName;pendingExport=null;exportName=null;
        if(file==null){if(uri!=null)ui.toast("Vuelve a exportar la pista.");return;}
        if(uri==null){file.delete();return;}
        StudioDialog dialog=ui.skin.dialog().setTitle("Guardando pista").setMessage(name).create();
        dialog.setCancelable(false);dialog.show();
        io.execute(()->{
            try(InputStream in=new FileInputStream(file)){
                try(OutputStream out=ui.getContentResolver().openOutputStream(uri,"wt")){
                    if(out==null)throw new IOException();
                    stream(in,out);
                }
                String savedName=displayName(uri,name);
                ui.runOnUiThread(()->{
                    dialog.dismiss();if(!active())return;
                    LinearLayout options=ui.box(1);ui.pad(options,12);
                    options.addView(ui.label(savedName,16,ui.skin.text));
                    final StudioDialog[] done=new StudioDialog[1];
                    ui.button(options,"Añadir a mi biblioteca",()->{done[0].dismiss();receive(uri);});
                    done[0]=ui.skin.dialog().setTitle("Pista exportada").setView(options)
                        .setNeutralButton("Compartir…",(d,i)->share(uri))
                        .setPositiveButton("Listo",null).show();
                });
            }catch(Exception e){ui.runOnUiThread(()->{dialog.dismiss();if(active())ui.toast("No se completó la copia. Comprueba el espacio y los permisos del destino.");});}
            finally{file.delete();}
        });
    }

    private static String extension(String name){
        int dot=name.lastIndexOf('.');
        if(dot<0)return null;
        String ext=name.substring(dot+1).toLowerCase(Locale.US);
        return Arrays.asList("mp3","wav","m4a","aac","ogg","oga","flac","amr","awb","mid","midi","wma","3ga").contains(ext)?ext:null;
    }
    private String displayName(Uri uri,String fallback){
        try(Cursor c=ui.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(c!=null && c.moveToFirst() && c.getString(0)!=null)return c.getString(0);
        }catch(RuntimeException ignored){}
        return fallback;
    }
    private String fileName(Uri uri,Track source) throws IOException {
        if(uri==null)return "Test track.wav";
        String name=null,mime=null;
        if("content".equals(uri.getScheme())){
            name=displayName(uri,null);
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

    private File outputFolder(AudioJob request){
        if(request instanceof KaraokeSong)return Track.folder("Karaokes");
        if(request instanceof NativeAudio)return Track.folder(((NativeAudio)request).track==null?"Descargadas":"Modificadas");
        return Track.importDirectory();
    }
    void remote(AudioJob request){
        if(request instanceof NativeAudio && !(request instanceof StemMix && ((StemMix)request).excerpt())){
            NativeAudio task=(NativeAudio)request;
            Edition.choose(ui,new Track[]{task.track},edition->AudioWork.begin(ui,task,edition));
        }
        else copy(null,request);
    }
    private void copy(Uri uri,AudioJob request){copy(uri,request,null);}
    private void copy(Uri uri,AudioJob request,Edition edition){
        if(job!=null){ui.toast("Ya hay una copia en curso.");return;}
        remote=request;
        StemMix mix=request instanceof StemMix?(StemMix)request:null;
        boolean preview=mix!=null && mix.excerpt();
        final int id=++generation;
        StudioDialog progress=ui.skin.dialog().setTitle(mix!=null?"Preparando acompañamiento":"Importando canción")
            .setMessage(request==null?"Copiando el archivo de audio…":mix!=null?"La tablet está preparando el acompañamiento. Puedes cancelar mientras se procesa.":"Preparando el archivo de audio en la tablet…").setNegativeButton("Cancelar",(d,i)->cancel()).create();
        if(request!=null)request.progress=message->ui.runOnUiThread(()->{
            if(active() && id==generation && progress.isShowing())progress.setMessage(message);
        });
        progress.setOnCancelListener(d->cancel());progress.show();
        job=io.submit(()->{
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
            File temp=null;
            try{
                File dir=preview?ui.getCacheDir():outputFolder(request);
                temp=copyAudio(uri,request,dir,preview);
                if(preview){
                    File sample=temp;
                    ui.runOnUiThread(()->{
                        if(!active() || id!=generation){sample.delete();return;}
                        job=null;remote=null;progress.dismiss();listen(sample,mix);
                    });
                    temp=null;
                    return;
                }
                File file=temp;temp=null;
                if(edition!=null)edition.apply(ui,file);
                String mime=MimeTypeMap.getSingleton().getMimeTypeFromExtension(extensionOrSuffix(file));
                ui.runOnUiThread(()->scanCopy(file,mime,id,progress));
            }catch(Exception ex){
                final String why=ex instanceof IOException && ex.getMessage()!=null?ex.getMessage():"El archivo no está disponible.";
                ui.runOnUiThread(()->{if(active() && id==generation){job=null;remote=null;progress.dismiss();
                    ui.skin.dialog().setTitle("No se pudo copiar la canción").setMessage(why)
                        .setPositiveButton("Cerrar",null).show();}});
            }finally{if(request!=null)request.disconnect();if(temp!=null)temp.delete();}
        });
    }
    private File copyAudio(Uri uri,AudioJob request,File dir,boolean preview)throws Exception{
        File temp=null;
        try{
            if(!dir.isDirectory() && !dir.mkdirs())throw new IOException("No se pudo abrir la carpeta de música.");
            String name=request==null?fileName(uri,null):null;
            temp=File.createTempFile(".bm-", android.os.Build.VERSION.SDK_INT>=30?".mp3":".partial",dir);
            try(InputStream in=request!=null?request.open():uri==null?ui.getAssets().open(Track.DEMO_ASSET):ui.getContentResolver().openInputStream(uri);
                OutputStream out=new FileOutputStream(temp)){
                if(in==null)throw new IOException("No se pudo abrir el archivo.");
                if(request!=null){
                    name=request.name;
                    if(dir.getUsableSpace()-16L*1024*1024<request.length)throw new IOException("Falta espacio para guardar el audio.");
                }
                byte[] buffer=new byte[32768];long size=0,nextCheck=0;int count;
                while((count=in.read(buffer))!=-1){
                    if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                    if(size>=nextCheck){
                        if(dir.getUsableSpace()<16L*1024*1024)throw new IOException("Falta espacio en la tablet.");
                        nextCheck=size+1024*1024;
                    }
                    if(request!=null && size+count>request.length)throw new IOException("El tamaño del audio no coincide.");
                    out.write(buffer,0,count);size+=count;
                }
                if(request!=null && size!=request.length)throw new IOException("La transferencia quedó incompleta.");
                if(size==0)throw new IOException("El archivo está vacío.");
            }
            checkAudio(temp);
            if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
            if(!preview){
                File file=publish(temp,dir,name,request==null);
                if(request instanceof KaraokeSong)try{((KaraokeSong)request).attach(file);}catch(IOException e){file.delete();throw e;}
                return file;
            }
            File ready=temp;temp=null;return ready;
        }finally{if(temp!=null)temp.delete();}
    }

    private void batch(List<Uri> uris){
        if(job!=null){ui.toast("Hay una transferencia en curso.");return;}
        int id=++generation;
        java.util.concurrent.atomic.AtomicInteger completed=new java.util.concurrent.atomic.AtomicInteger();
        Runnable stop=()->{cancel();ui.toast("Importación detenida. Pistas ya guardadas: "+completed.get());};
        StudioDialog progress=ui.skin.dialog().setTitle("Importando pistas").setMessage("Preparando…")
            .setNegativeButton("Detener",(d,i)->stop.run()).create();
        progress.setOnCancelListener(d->stop.run());progress.show();
        job=io.submit(()->{
            ArrayList<String> saved=new ArrayList<>(),failed=new ArrayList<>();
            try{
                for(Uri uri:uris){
                    if(Thread.currentThread().isInterrupted())break;
                    String label="Archivo "+(saved.size()+failed.size()+1);
                    try{
                        if(!"content".equals(uri.getScheme()))throw new IOException("Origen no disponible.");
                        label=displayName(uri,label);
                        String status=(saved.size()+failed.size()+1)+" de "+uris.size()+" · "+label;
                        ui.runOnUiThread(()->{if(id==generation)progress.setMessage(status);});
                        saved.add(copyAudio(uri,null,Track.importDirectory(),false).getAbsolutePath());
                        completed.incrementAndGet();
                    }catch(Exception ex){failed.add(label);}
                }
            }finally{
                if(!saved.isEmpty())MediaScannerConnection.scanFile(ui.getApplicationContext(),saved.toArray(new String[0]),null,
                    (path,indexed)->{if(path.equals(saved.get(saved.size()-1)))ui.runOnUiThread(()->{if(active())ui.browser.scan();});});
                ui.runOnUiThread(()->{
                    if(!active()||id!=generation)return;
                    job=null;progress.dismiss();
                    String result="Guardadas en Importadas: "+saved.size()+" de "+uris.size()+".";
                    if(!failed.isEmpty())result+="\n\nNo se pudieron importar:\n"+android.text.TextUtils.join("\n",failed);
                    StudioDialog.Builder done=ui.skin.dialog().setTitle("Importación terminada").setMessage(result);
                    if(!saved.isEmpty()){
                        ui.desk.importedAudio();
                        List<String> references=new ArrayList<>();
                        for(String path:saved)references.add(Uri.fromFile(new File(path)).toString());
                        done.setNeutralButton("Añadir a una lista",(d,n)->ui.queue.organize(references));
                    }
                    done.setPositiveButton("Listo",null).show();
                });
            }
        });
    }
    private void listen(File file,StemMix mix){
        MediaPlayer player=new MediaPlayer();
        try{
            player.setDataSource(file.getPath());
            player.prepare();
        }catch(Exception error){
            player.release();file.delete();ui.toast("No se pudo abrir la muestra.");return;
        }
        LinearLayout box=ui.box(1);ui.pad(box,12);
        box.addView(ui.label("Escucha el fragmento con el volumen elegido.",16,ui.skin.text));
        ui.button(box,"Escuchar desde el inicio",()->{
            if(ui.e.playing)ui.e.pause();
            player.seekTo(0);player.start();
        });
        StudioDialog dialog=ui.skin.dialog().setTitle("Muestra del acompañamiento").setView(box)
            .setNegativeButton("Cerrar",null).setPositiveButton("Guardar completa",(d,i)->remote(mix.complete())).create();
        dialog.setOnDismissListener(d->{player.release();file.delete();});
        dialog.show();
    }
    private void scanCopy(File file,String mime,int id,StudioDialog progress){
        // A file is already saved even if the device's media scanner is unavailable.
        Runnable delayed=()->finishCopy(file,null,id,progress);
        ui.h.postDelayed(delayed,8000);
        try{
            MediaScannerConnection.scanFile(ui.getApplicationContext(),new String[]{file.getPath()},new String[]{mime},
                (path,indexed)->ui.runOnUiThread(()->{
                    ui.h.removeCallbacks(delayed);
                    Playback p=Playback.shared;
                    if(p!=null && p.screen!=null)p.screen.browser.scan();
                    finishCopy(file,indexed,id,progress);
                }));
        }catch(RuntimeException ex){ui.h.removeCallbacks(delayed);delayed.run();}
    }
    private void finishCopy(File file,Uri indexed,int id,StudioDialog progress){
        if(!active() || id!=generation || job==null)return;
        boolean karaoke=remote instanceof KaraokeSong;
        job=null;remote=null;progress.dismiss();
        if(Track.importDirectory().equals(file.getParentFile()))ui.desk.importedAudio();
        imported(file,indexed,karaoke);
    }
    private static String extensionOrSuffix(File f){
        String name=f.getName();return name.substring(name.lastIndexOf('.')+1).toLowerCase(Locale.US);
    }
    static void checkAudio(File file) throws IOException {
        MediaPlayer probe=new MediaPlayer();
        try{
            probe.setDataSource(file.getPath());probe.prepare();
            if(probe.getDuration()<=0 || probe.getVideoWidth()>0)throw new IOException("La tablet no reconoce este archivo como una canción.");
        }catch(RuntimeException ex){throw new IOException("La tablet no pudo leer el audio.");}
        finally{probe.release();}
    }
    static boolean identical(File a,File b)throws IOException{
        if(!b.isFile()||a.length()!=b.length())return false;
        try(DataInputStream first=new DataInputStream(new FileInputStream(a));DataInputStream second=new DataInputStream(new FileInputStream(b))){
            byte[] left=new byte[32768],right=new byte[left.length];
            for(long remaining=a.length();remaining>0;remaining-=left.length){
                if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                int n=(int)Math.min(remaining,left.length);
                first.readFully(left,0,n);second.readFully(right,0,n);
                for(int i=0;i<n;i++)if(left[i]!=right[i])return false;
            }
            return true;
        }
    }

    static synchronized File publish(File temp,File dir,String name,boolean reuse)throws IOException{
        int dot=name.lastIndexOf('.');
        for(int i=1;;i++){
            String candidate=i==1?name:name.substring(0,dot)+" ("+i+")"+name.substring(dot);
            File dest=new File(dir,candidate);
            if(!dest.createNewFile()){
                if(reuse && identical(temp,dest))return dest;
                continue;
            }
            if(temp.renameTo(dest))return dest;
            dest.delete();throw new IOException("No se pudo terminar la copia.");
        }
    }
    void imported(File file,Uri indexed,boolean karaoke){
        StudioDialog.Builder done=ui.skin.dialog().setTitle("Canción importada")
                .setMessage("Guardada en Música/B-Music Studio/"+file.getParentFile().getName()+"/\n"+file.getName());
        done.setNeutralButton("Añadir a una lista",(d,n)->ui.queue.organize(Collections.singletonList(Uri.fromFile(file).toString())));
        done.setPositiveButton(karaoke?"Abrir karaoke":"Abrir canción",(d,n)->{
            ui.onlySaved=false;ui.browser.clearFilter();
            Track selected=new Track(file.getName(),"Canción importada",indexed==null?Uri.fromFile(file):indexed);
            selected.reference=Uri.fromFile(file).toString();
            for(Track track:ui.tracks)if(selected.reference.equals(track.reference)){selected=track;break;}
            if(karaoke)ui.karaoke.openStage(selected);else ui.open(selected,false);
        });
        done.setNegativeButton("Listo",null).show();
    }
    void exported(File file,Uri indexed){
        LinearLayout panel=ui.box(1);ui.pad(panel,14);
        panel.addView(ui.label("Guardada en\n"+file.getPath(),16,ui.skin.text));
        final StudioDialog[] window=new StudioDialog[1];
        ui.button(panel,"Guardar en otra carpeta…",()->{window[0].dismiss();exportOriginal(new Track(file.getName(),"",Uri.fromFile(file)));});
        ui.button(panel,"Añadir una copia a mi biblioteca",()->{window[0].dismiss();receive(indexed!=null?indexed:Uri.fromFile(file));});
        StudioDialog.Builder done=ui.skin.dialog().setTitle("Canción exportada").setView(panel)
                .setPositiveButton("Listo",null);
        done.setNeutralButton("Compartir…",(d,n)->shareExport(file,indexed));
        window[0]=done.create();window[0].show();
    }
    private void shareExport(File file,Uri indexed){
        if(indexed!=null){share(indexed);return;}
        MediaScannerConnection.scanFile(ui.getApplicationContext(),new String[]{file.getPath()},null,(p,uri)->ui.runOnUiThread(()->{
            if(!active())return;
            if(uri==null){ui.toast("El archivo está guardado. Puedes abrirlo desde Mis archivos.");return;}
            share(uri);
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
