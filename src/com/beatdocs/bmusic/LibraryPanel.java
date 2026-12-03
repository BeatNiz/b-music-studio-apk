package com.beatdocs.bmusic;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.provider.MediaStore;
import android.database.Cursor;
import android.widget.*;
import java.util.*;
import java.io.*;

final class LibraryPanel {
    final Studio ui;
    final TrackTools tools;
    int category;String group="",query="";
    boolean busy,scanAgain;
    final List<Track> videos=new ArrayList<>();
    final Set<String> graphics=new HashSet<>();
    boolean karaokeTrack(Track t){
        return t.document || t.video || "Karaokes".equals(t.categoryName()) || graphics.contains(t.reference)
            || !ui.prefs.getString("karaoke.lrc."+t.reference,"").isEmpty()
            || ui.prefs.contains("karaoke.draft."+t.reference)
            || !ui.prefs.getString("cues"+t.key,"[]").equals("[]");
    }
    final List<Track> documents=new ArrayList<>();
    final List<Track> imported=new ArrayList<Track>();
    final Set<String> genreSongs=new HashSet<String>();
    private final android.database.ContentObserver libraryObserver;
    private final Runnable rescan=this::scan;
    LibraryPanel(Studio ui){
        this.ui=ui;tools=new TrackTools(ui);
        libraryObserver=new android.database.ContentObserver(ui.h){
            @Override public void onChange(boolean selfChange){
                ui.h.removeCallbacks(rescan);ui.h.postDelayed(rescan,400);
            }
        };
    }
    void observe(){
        ui.getContentResolver().registerContentObserver(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,true,libraryObserver);
    }
    void close(){
        ui.getContentResolver().unregisterContentObserver(libraryObserver);
        ui.h.removeCallbacks(rescan);covers.shutdownNow();tools.close();
    }
    String groupOf(Track t){return category==1?t.artist:category==2?t.album:t.folder;}
    boolean includes(Track t){
        return (category==0 || (category==4?genreSongs.contains(t.key):group.equals(groupOf(t)))) &&
                (query.isEmpty() || (t.title+" "+t.artist).toLowerCase(Locale.ROOT).contains(query.toLowerCase(Locale.ROOT)));
    }
    void scan(){
        if(busy){scanAgain=true;return;}busy=true;
        new Thread(()->{
            List<Track> result;try{result=Track.scan(ui);}catch(RuntimeException ex){result=null;}
            final List<Track> found=result,docs=KaraokeFiles.companions(ui);
            Set<String> cdg=new HashSet<>();
            if(found!=null)for(Track t:found)if(CdgView.file(ui,t.reference).isFile())cdg.add(t.reference);
            if(CdgView.file(ui,Track.DEMO_ID).isFile())cdg.add(Track.DEMO_ID);
            List<Track> movies=new ArrayList<>();
            File[] stored=KaraokeVideo.folder(ui).listFiles(f->f.isFile()&&!f.isHidden()&&VideoImport.supported(f.getName()));
            if(stored!=null)for(File f:stored){
                Track movie=new Track(f.getName(),"Video de karaoke",Uri.fromFile(f));movie.video=true;movie.folder="Karaokes";movies.add(movie);
            }
            ui.runOnUiThread(()->{busy=false;if(ui.isFinishing() || ui.playback.screen!=ui)return;
                if(scanAgain){scanAgain=false;scan();}
                if(found==null){ui.toast("No se pudo leer la biblioteca");return;}
                graphics.clear();graphics.addAll(cdg);videos.clear();videos.addAll(movies);
                documents.clear();documents.addAll(docs);ui.tracks.clear();ui.tracks.add(Track.demo());imported.clear();imported.addAll(found);
                for(Track t:found)LibraryBackup.linkRecoveredSettings(ui.prefs,t);
                for(Track t:found)if(!ui.prefs.getBoolean("hidden:"+t.reference,false))ui.tracks.add(t);
                ui.playback.setLibrary(ui.tracks);ui.queue.migrateReferences();ui.mixer.libraryChanged();ui.refresh();
                android.util.Log.i("BMusic","library_count="+ui.tracks.size());
            });
        },"Biblioteca").start();
    }
    void clearFilter(){ui.rehearsalList="";
        category=0;group="";query="";ui.refresh();ui.tutorial.done(Lesson.CLEAR);
    }
    void search(){
        EditText entry=new EditText(ui.skin.context);
        entry.setSingleLine(true);entry.setHint("Título o artista");entry.setText(query);
        entry.selectAll();entry.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        Runnable apply=()->{ui.rehearsalList="";category=0;query=entry.getText().toString().trim();ui.refresh();
            ui.list.setSelection(0);if(query.length()>0)ui.tutorial.done(Lesson.SEARCH);};
        StudioDialog dialog=ui.skin.dialog().lesson(Lesson.SEARCH).setTitle("Buscar canción").setView(entry)
            .setPositiveButton("Buscar",(d,i)->apply.run()).setNegativeButton("Cancelar",null).create();
        entry.setOnEditorActionListener((v,id,event)->{
            if(id!=android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH)return false;
            dialog.dismiss();apply.run();return true;
        });
        dialog.show();entry.requestFocus();
        android.view.inputmethod.InputMethodManager keyboard=(android.view.inputmethod.InputMethodManager)
            ui.getSystemService(Context.INPUT_METHOD_SERVICE);
        entry.post(()->keyboard.showSoftInput(entry,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT));
    }
    void show(){
        ui.skin.dialog().lesson(Lesson.EXPLORE).setTitle("Explorar biblioteca").setItems(new String[]{"Todas las canciones","Artistas","Álbumes","Carpetas","Buscar","Actualizar biblioteca","Ver carátula","Abrir vídeo local","Géneros","Gestión de biblioteca"},(d,i)->{
            if(i==0){ui.onlySaved=false;clearFilter();}
            if(i>=1&&i<=3){
                TreeSet<String> groups=new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
                for(Track t:sectionFiles())groups.add(i==1?t.artist:i==2?t.album:t.folder);
                String[] options=groups.toArray(new String[0]);
                ui.skin.dialog().setTitle(new String[]{"","Artistas","Álbumes","Carpetas"}[i]).setItems(options,(d2,n)->{ui.rehearsalList="";category=i;group=options[n];query="";ui.refresh();}).show();
            }
            if(i==4)search();
            if(i==5)scan();
            if(i==6)art();
            if(i==8)genres();
            if(i==9)manage();
            if(i==7){Intent pick=new Intent(Intent.ACTION_GET_CONTENT);pick.setType("video/*");pick.addCategory(Intent.CATEGORY_OPENABLE);
                try{ui.startActivityForResult(pick,47);}catch(ActivityNotFoundException ex){ui.toast("No hay selector de vídeo disponible");}}
        }).show();
    }
    void manage(){
        ArrayList<String> names=new ArrayList<>();
        ArrayList<Track> files=new ArrayList<>(imported);files.addAll(documents);
        for(String folder:Track.FOLDERS){
            int count=0;for(Track t:files)if(t.categoryName().equals(folder))count++;
            names.add(folder+"   ·   "+count);
        }
        names.add("Importar archivos…");names.add("Papelera");names.add("Trabajos de audio");names.add("Respaldo portátil…");
        ui.skin.dialog().setTitle("Gestión de biblioteca").setItems(names.toArray(new String[0]),(d,i)->{
            if(i<Track.FOLDERS.length)browseFolder(Track.FOLDERS[i]);
            else if(i==Track.FOLDERS.length)ui.files.pick();else if(i==Track.FOLDERS.length+1)tools.trash();else if(i==Track.FOLDERS.length+2)AudioWork.show(ui);else LibraryBackup.menu(ui);
        }).setNegativeButton("Cerrar",null).show();
    }
    void browseFolder(String folder){browseFolder(folder,0,0);}
    void browseFolder(String folder,int first,int offset){
        ArrayList<Track> files=new ArrayList<>(imported);files.addAll(documents);
        files.removeIf(t->!folder.equals(t.categoryName()));
        files.sort((a,b)->filename(a).compareToIgnoreCase(filename(b)));
        String[] labels=new String[files.size()];
        for(int i=0;i<labels.length;i++){
            Track t=files.get(i);labels[i]=filename(t)+(ui.prefs.getBoolean("hidden:"+t.reference,false)?" · Oculto":"");
        }
        StudioDialog.Builder box=ui.skin.dialog().setTitle(folder).setNegativeButton("Carpetas",(d,i)->manage());
        if(files.isEmpty())box.setMessage("Esta carpeta está vacía.");
        else box.setItems(labels,(d,i)->{StudioDialog list=(StudioDialog)d;fileActions(files.get(i),()->browseFolder(folder,list.firstRow,list.rowOffset));});
        box.show().scrollToRow(first,offset);
    }
    String filename(Track t){return new File(Uri.parse(t.reference).getPath()).getName();}
    void fileActions(Track t){fileActions(t,()->browseFolder(t.categoryName()));}
    void fileActions(Track t,Runnable origin){
        boolean hidden=ui.prefs.getBoolean("hidden:"+t.reference,false);
        ArrayList<String> actions=new ArrayList<>();
        actions.add(t.document?"Aplicar a la canción abierta":"Abrir pista");actions.add(hidden?"Mostrar en biblioteca":"Ocultar de biblioteca");
        actions.add(t.document?"Mover a la papelera":"Editar o mover a la papelera");
        if(!t.document){actions.add("Cambiar nombre");actions.add("Mover a otra carpeta");}
        ui.skin.dialog().setTitle(filename(t)).setItems(actions.toArray(new String[0]),(d,i)->{
            if(i==0){
                if(!t.document){ui.openFrom(t,false,origin);return;}
                if(!ui.valid())return;
                ui.karaoke.show();ui.karaoke.documentSong=ui.e.track;ui.karaoke.documentResult(Karaoke.READ_LYRICS,t.uri);
            }else if(i==1){
                ui.prefs.edit().putBoolean("hidden:"+t.reference,!hidden).apply();if(!hidden&&t.equals(ui.e.track))ui.open(Track.demo(),false);scan();
            }else if(i==2){if(!t.document)tools.menu(t);else tools.confirmDocumentTrash(t);}
            else if(i==3){
                EditText field=new EditText(ui.skin.context);String n=filename(t);int dot=n.lastIndexOf('.');
                field.setSingleLine();field.setText(dot>0?n.substring(0,dot):n);field.selectAll();
                ui.skin.dialog().setTitle("Cambiar nombre").setView(field).setNegativeButton("Cancelar",null)
                    .setPositiveButton("Guardar",(w,j)->relocate(t,t.categoryName(),field.getText().toString().trim()+(dot>0?n.substring(dot):""))).show();
            }else{
                ArrayList<String> folders=new ArrayList<>(Arrays.asList(Track.FOLDERS));folders.remove(t.categoryName());
                ui.skin.dialog().setTitle("Mover a").setItems(folders.toArray(new String[0]),(w,j)->relocate(t,folders.get(j),filename(t))).show();
            }
        }).setNegativeButton("Volver",(d,i)->origin.run()).show();
    }
    private void relocate(Track t,String category,String name){
        try{
            File from=new File(Uri.parse(t.reference).getPath()),to=new File(Track.folder(category),name);
            if(name.startsWith(".")||name.contains("/")||name.contains("\\\\")||name.replaceFirst("\\.[^.]*$","").trim().isEmpty()||!Track.managed(from)||!Track.managed(to))throw new IOException("Elige un nombre válido.");
            if(from.equals(to))return;if(to.exists())throw new IOException("Ya existe un archivo con ese nombre.");
            android.content.ContentValues values=new android.content.ContentValues();
            values.put("_display_name",name);values.put("relative_path","Music/B-Music Studio/"+category+"/");
            if(ui.getContentResolver().update(t.uri,values,null,null)!=1)throw new IOException("Android no permitió mover el archivo.");
            try(Cursor cursor=ui.getContentResolver().query(t.uri,new String[]{"_data"},null,null,null)){
                if(cursor!=null&&cursor.moveToFirst())to=new File(cursor.getString(0));
            }
            String ref=Uri.fromFile(to).toString();
            android.content.SharedPreferences.Editor prefs=ui.prefs.edit();
            String takePrefix="takes."+t.reference+"|";
            for(Map.Entry<String,?> e:ui.prefs.getAll().entrySet()){
                String k=e.getKey();Object value=e.getValue();
                if(k.endsWith(t.reference) || k.startsWith(takePrefix)){
                    String target=k.startsWith(takePrefix)?"takes."+ref+"|"+k.substring(takePrefix.length()):
                        k.substring(0,k.length()-t.reference.length())+ref;
                    if(value instanceof String)prefs.putString(target,(String)value);
                    else if(value instanceof Boolean)prefs.putBoolean(target,(Boolean)value);
                    else if(value instanceof Integer)prefs.putInt(target,(Integer)value);
                    else if(value instanceof Float)prefs.putFloat(target,(Float)value);else continue;
                    prefs.remove(k);
                }
            }
            prefs.apply();Edition.updateLists(ui,t,ref);
            File cdg=CdgView.file(ui,t.reference);if(cdg.exists())java.nio.file.Files.move(cdg.toPath(),CdgView.file(ui,ref).toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            t.reference=ref;if(ui.e.track!=null&&t.equals(ui.e.track))ui.e.track.reference=ref;
            scan();ui.toast("Guardado en "+category+"/"+to.getName());
        }catch(Exception e){scan();ui.toast(e.getMessage()==null?"No se pudo mover el archivo.":e.getMessage());}
    }
    Cursor lookup(Uri uri,String[] columns,String order){
        try{return ui.getContentResolver().query(uri,columns,null,null,order);}
        catch(RuntimeException ex){return null;}
    }
    private ArrayList<Track> sectionFiles(){
        ArrayList<Track> files=new ArrayList<>(ui.tracks);
        if(ui.karaoke.panel!=null){
            files.removeIf(t->!karaokeTrack(t));
            for(Track t:documents)if(!ui.prefs.getBoolean("hidden:"+t.reference,false))files.add(t);
            files.addAll(videos);
        }
        return files;
    }
    void genres(){
        ArrayList<Track> visible=sectionFiles();
        new Thread(()->{
            TreeMap<String,Set<String>> genres=new TreeMap<String,Set<String>>(String.CASE_INSENSITIVE_ORDER);
            for(Track t:visible){
                if(t.uri==null || !"content".equals(t.uri.getScheme()))continue;
                Uri uri=MediaStore.Audio.Genres.getContentUriForAudioId("external",(int)ContentUris.parseId(t.uri));
                Cursor c=lookup(uri,new String[]{"name"},null);
                if(c!=null)try{while(c.moveToNext()){
                    String name=Track.label(c.getString(0),"Sin género");
                    if(!genres.containsKey(name))genres.put(name,new HashSet<String>());
                    genres.get(name).add(t.key);
                }}finally{c.close();}
            }
            ui.runOnUiThread(()->{
                if(ui.isFinishing())return;
                String[] names=genres.keySet().toArray(new String[0]);
                if(names.length==0){ui.toast("La biblioteca no tiene géneros registrados");return;}
                ui.skin.dialog().setTitle("Géneros").setItems(names,(d,i)->{
                    ui.rehearsalList="";category=4;group=names[i];query="";genreSongs.clear();genreSongs.addAll(genres.get(group));ui.refresh();
                }).show();
            });
        },"Géneros").start();
    }
    private Bitmap readCover(Track t,int limit){
        Uri uri=ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"),t.albumId);
            Bitmap image=null;
            try{
                BitmapFactory.Options options=new BitmapFactory.Options();options.inJustDecodeBounds=true;
                InputStream input=ui.getContentResolver().openInputStream(uri);
                try{BitmapFactory.decodeStream(input,null,options);}finally{input.close();}
                options.inSampleSize=1;
                while(Math.max(options.outWidth,options.outHeight)/options.inSampleSize>limit)options.inSampleSize*=2;
                options.inJustDecodeBounds=false;input=ui.getContentResolver().openInputStream(uri);
                try{image=BitmapFactory.decodeStream(input,null,options);}finally{input.close();}
            }catch(Exception ignored){}
        return image;
    }
    final java.util.concurrent.ThreadPoolExecutor covers=new java.util.concurrent.ThreadPoolExecutor(
        0,1,20,java.util.concurrent.TimeUnit.SECONDS,new java.util.concurrent.ArrayBlockingQueue<Runnable>(1),
        new java.util.concurrent.ThreadPoolExecutor.DiscardOldestPolicy());
    void cover(Track t,ImageView view){
        if(t.albumId<=0)return;
        covers.execute(()->{Bitmap image=readCover(t,192);
            if(image!=null)ui.runOnUiThread(()->{if(ui.playback.screen==ui&&t.equals(ui.e.track))view.setImageBitmap(image);});
        });
    }
    void art(){
        if(!ui.valid())return;
        Track t=ui.e.track;if(t.albumId<=0){ui.toast("Esta pista no tiene carátula");return;}
        new Thread(()->{
            Bitmap image=readCover(t,512);
            final Bitmap art=image;ui.runOnUiThread(()->{if(ui.isFinishing()||ui.playback.screen!=ui)return;if(art==null){ui.toast("Sin carátula disponible");return;}
                ImageView view=new ImageView(ui);view.setAdjustViewBounds(true);view.setImageBitmap(art);
                ui.skin.dialog().setTitle(t.title).setView(view).setPositiveButton("Cerrar",null).show();});
        },"Carátula").start();
    }
    void video(Uri uri){
        ui.skin.dialog().setTitle("Vídeo local").setItems(new String[]{"Reproducir vídeo","Escuchar solo el audio"},(d,i)->{
            if(i==1){Track t=new Track("Audio de vídeo","Vídeo local",uri);ui.open(t);return;}
            ui.e.pause();VideoView video=new VideoView(ui);MediaController controls=new MediaController(ui);
            video.setMediaController(controls);controls.setAnchorView(video);
            StudioDialog player=ui.skin.dialog().setTitle("Vídeo").setView(video).setNegativeButton("Cerrar",null).create();
            player.setOnDismissListener(closed->video.stopPlayback());player.show();video.setVideoURI(uri);video.start();
        }).show();
    }
}
