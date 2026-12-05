package com.beatdocs.bmusic;

import android.media.MediaScannerConnection;
import android.net.Uri;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

final class TrackTools {
    private final Studio ui;
    private final TrackTrash bin;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private Future<?> editing;
    private int generation;
    private boolean closed;

    TrackTools(Studio ui){this.ui=ui;bin=new TrackTrash(Track.importDirectory());}
    void close(){closed=true;cancel();worker.shutdownNow();}
    private void cancel(){generation++;if(editing!=null)editing.cancel(true);editing=null;}
    void menu(Track track){
        if(track==null)return;
        String[] tools=track.uri==null?new String[]{"Recortar pista","Normalizar volumen","Reducir voz central","Convertir formato…","Añadir a una lista"}:
                new String[]{"Recortar pista","Normalizar volumen","Reducir voz central","Convertir formato…","Añadir a una lista","Mover a la papelera","Exportar archivo…"};
        int organize=tools.length;tools=Arrays.copyOf(tools,organize+1);tools[organize]="Organizar versiones";
        ui.skin.dialog().lesson(Lesson.TRACK_MENU).setTitle(track.title).setItems(tools,(dialog,i)->{
            if(i==organize)ui.versions.organize(track);
            else if(i==0)trim(track);
            else if(i==1)ui.skin.dialog().setTitle("Normalizar volumen")
                .setMessage("Ajusta toda la pista hasta que el pico alcance −1 dB. El resultado se guarda en WAV.")
                .setNegativeButton("Cancelar",null).setPositiveButton("Continuar",(d,n)->render(track,0,-1,true)).show();
            else if(i==2)reduceVoice(track);
            else if(i==3)NativeAudio.convert(ui,track);
            else if(i==4)ui.queue.organize(Collections.singletonList(track.reference));
            else if(i==6)ui.files.exportOriginal(track);
            else ui.skin.dialog().setTitle("Mover a la papelera")
                .setMessage("¿Retirar «"+track.title+"» de la biblioteca? Podrás restaurarla desde Opciones de biblioteca (⋮) → Papelera.")
                .setNegativeButton("Cancelar",null).setPositiveButton("Mover",(d,n)->move(track)).show();
        }).show();
    }
    private SeekBar point(LinearLayout box,String name,int max,int initial){
        TextView label=ui.label("",16,ui.skin.text);box.addView(label);
        SeekBar slider=new StudioSlider(ui,false);slider.setMax(max);slider.setProgress(initial);box.addView(slider);
        slider.setContentDescription(name);
        Runnable update=()->{
            int ms=slider.getProgress();
            label.setText(String.format(Locale.ROOT,"%s · %d:%02d.%03d",name,ms/60000,(ms/1000)%60,ms%1000));
        };
        update.run();slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){}
            public void onStopTrackingTouch(SeekBar s){}
            public void onProgressChanged(SeekBar s,int pos,boolean user){update.run();}
        });return slider;
    }
    private void trim(Track track){
        LinearLayout box=ui.box(1);ui.pad(box,12);
        SeekBar start=point(box,"Inicio",track.durationMs,0);
        SeekBar end=point(box,"Fin",track.durationMs,track.durationMs);
        ui.skin.dialog().setTitle("Recortar · "+track.title).setView(box)
            .setNegativeButton("Cancelar",null).setPositiveButton("Continuar",(d,n)->{
                if(end.getProgress()<=start.getProgress()){ui.toast("El fin debe quedar después del inicio.");return;}
                render(track,start.getProgress(),end.getProgress()==track.durationMs?-1:end.getProgress(),false);
            }).show();
    }
    void reduceVoice(Track track){
        ui.skin.dialog().setTitle("Reducir voz central").setMessage("Genera un WAV a partir de la diferencia entre los canales estéreo. También se atenúan los instrumentos del centro. Las voces laterales pueden seguir oyéndose.")
            .setNegativeButton("Cancelar",null).setPositiveButton("Continuar",(d,i)->render(track,0,-1,false,true)).show();
    }
    private void render(Track track,int start,int end,boolean normalize){render(track,start,end,normalize,false);}
    private void render(Track track,int start,int end,boolean normalize,boolean vocal){
        Edition.choose(ui,new Track[]{track},edition->render(track,start,end,normalize,vocal,edition));
    }
    private void render(Track track,int start,int end,boolean normalize,boolean vocal,Edition edition){
        if(editing!=null){ui.toast("Hay otra edición en curso.");return;}
        int id=++generation;
        StudioDialog progress=ui.skin.dialog().setTitle(vocal?"Reduciendo voz central":normalize?"Normalizando volumen":"Recortando pista")
            .setMessage("Preparando una copia WAV…").setNegativeButton("Cancelar",(d,n)->cancel()).create();
        progress.setOnCancelListener(d->cancel());progress.show();
        editing=worker.submit(()->{
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
            File dir=Track.folder(vocal||normalize?"Modificadas":"Fragmentos");
            String message;
            try{
                TrackTrash.mkdir(dir);
                String name=track.title.replaceAll("[^\\p{L}\\p{N} ._-]","_");
                if(name.length()>48)name=name.substring(0,48);
                name=name+(vocal?" - voz reducida":normalize?" - normalizada":" - recorte");
                File target=new File(dir,name+".wav");
                for(int i=2;target.exists();i++)target=new File(dir,name+" ("+i+").wav");
                Track source=track;
                if(track.uri!=null){
                    Uri uri=Uri.parse(track.reference);
                    if(!"file".equals(uri.getScheme()))throw new IOException("Vuelve a elegir la pista desde la biblioteca.");
                    File file=new File(uri.getPath()).getCanonicalFile();
                    if(!file.isFile()||!Track.managed(file))
                        throw new IOException("La pista importada ya no está disponible.");
                    String lower=file.getName().toLowerCase(Locale.US);
                    if(!lower.endsWith(".mp3")&&!lower.endsWith(".wav")&&!(android.os.Build.VERSION.SDK_INT>=21&&lower.endsWith(".m4a")))
                        throw new IOException("La edición admite MP3 y WAV PCM de 16 bits.");
                    source=new Track(track.title,track.artist,Uri.fromFile(file));
                }
                new TrackEdit(ui.getApplicationContext(),source,start,end).render(target,normalize,vocal);
                Versions.saved(ui,track.reference,target);
                if(edition!=null)edition.apply(ui,target);
                scan(target);message="Guardada en tu biblioteca: "+target.getName();
            }catch(Exception ex){
                message="No se pudo guardar la edición. "+(ex instanceof IOException?ex.getMessage():"Usa MP3 o WAV PCM de 16 bits.");
            }
            final String result=message;
            ui.runOnUiThread(()->{if(!closed && id==generation){
                editing=null;progress.dismiss();ui.skin.dialog().setTitle("Edición de pista").setMessage(result)
                    .setPositiveButton("Listo",null).show();
            }});
        });
    }
    private void scan(File file){
        MediaScannerConnection.scanFile(ui.getApplicationContext(),new String[]{file.getPath()},null,
            (path,uri)->ui.runOnUiThread(()->{if(!closed)ui.browser.scan();}));
    }
    private void move(Track track){
        try{
            Uri uri=Uri.parse(track.reference);
            if(!"file".equals(uri.getScheme()))throw new IOException("No se pudo localizar la copia importada.");
            File file=new File(uri.getPath());File entry=bin.move(file);
            if(track.equals(ui.e.track))ui.open(Track.demo(),false);
            ui.browser.scan();scan(file);offerUndo(bin,entry,track.title);
        }catch(IOException ex){ui.toast(ex.getMessage());}
    }
    private void offerUndo(TrackTrash box,File entry,String name){
        ui.skin.dialog().setTitle("Pista en la papelera").setMessage(name)
            .setPositiveButton("Deshacer",(d,i)->restore(box,entry))
            .setNegativeButton("Listo",null).show();
    }
    private void restore(TrackTrash box,File entry){
        try{File file=box.restore(entry);scan(file);ui.browser.scan();ui.toast("Pista restaurada.");}
        catch(IOException ex){ui.toast(ex.getMessage());}
    }
    private TrackTrash docsBin(){return new TrackTrash(KaraokeFiles.privateFolder(ui));}
    void confirmDocumentTrash(Track t){
        File file=new File(t.uri.getPath());
        ui.skin.dialog().setTitle("Mover a la papelera").setMessage(file.getName())
            .setNegativeButton("Cancelar",null).setPositiveButton("Mover",(d,i)->{
                try{TrackTrash box=file.getParentFile().equals(KaraokeFiles.privateFolder(ui))?docsBin():bin;File entry=box.move(file);ui.browser.scan();offerUndo(box,entry,file.getName());}
                catch(IOException e){ui.toast(e.getMessage());}
            }).show();
    }
    void trash(){
        ArrayList<File> entries=new ArrayList<File>();ArrayList<String> names=new ArrayList<String>();
        for(TrackTrash box:new TrackTrash[]{bin,docsBin()}){
        File[] contents=box.bin.listFiles();
        if(contents!=null){
            Arrays.sort(contents,(a,b)->a.lastModified()==b.lastModified()?0:(a.lastModified()<b.lastModified()?1:-1));
            for(File entry:contents)try{
                if(TrackTrash.audio(entry).isFile()){
                    File dest=box.destination(entry);entries.add(entry);names.add(dest.getName());
                }
            }catch(IOException ignored){}
        }
        }
        StudioDialog.Builder dialog=ui.skin.dialog().setTitle("Papelera");
        if(entries.isEmpty())dialog.setMessage("La papelera está vacía.");
        else dialog.setItems(names.toArray(new String[0]),(d,n)->{
            File entry=entries.get(n);String name=names.get(n);TrackTrash box=entry.getParentFile().equals(bin.bin)?bin:docsBin();
            ui.skin.dialog().setTitle(name).setMessage("La pista se conserva aquí hasta que la restaures o la borres.")
                .setPositiveButton("Restaurar",(dd,i)->restore(box,entry)).setNegativeButton("Volver",(dd,i)->trash()).setNeutralButton("Borrar…",(dd,i)->
                    ui.skin.dialog().setTitle("Borrar definitivamente").setMessage("¿Borrar «"+name+"»? Esta acción es irreversible.")
                        .setNegativeButton("Cancelar",null).setPositiveButton("Borrar definitivamente",(ddd,j)->{
                            try{box.erase(entry);trash();}catch(IOException ex){ui.toast(ex.getMessage());}
                        }).show()).show();
        });
        if(!entries.isEmpty())dialog.setNeutralButton("Vaciar papelera…",(d,i)->{
            ui.skin.dialog().setTitle("Vaciar papelera").setMessage("Se eliminarán definitivamente "+entries.size()+" archivos. Esta acción es irreversible.")
                .setNegativeButton("Cancelar",(dd,j)->trash()).setPositiveButton("Vaciar papelera",(dd,j)->{
                    int failed=0;
                    for(File entry:entries){
                        TrackTrash box=entry.getParentFile().equals(bin.bin)?bin:docsBin();
                        try{box.erase(entry);}catch(IOException ex){failed++;}
                    }
                    trash();
                    if(failed>0)ui.toast("Archivos que no se pudieron eliminar: "+failed);
                }).show();
        });
        dialog.setNegativeButton("Cerrar",null).show();
    }
}

