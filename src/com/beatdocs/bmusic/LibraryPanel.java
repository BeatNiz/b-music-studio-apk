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
    int category;String group="",query="";
    boolean busy,scanAgain;
    final Set<String> genreSongs=new HashSet<String>();
    private final android.database.ContentObserver libraryObserver;
    private final Runnable rescan=this::scan;
    LibraryPanel(Studio ui){
        this.ui=ui;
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
        ui.h.removeCallbacks(rescan);covers.shutdownNow();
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
            final List<Track> found=result;
            ui.runOnUiThread(()->{busy=false;if(ui.isFinishing() || ui.playback.screen!=ui)return;
                if(scanAgain){scanAgain=false;scan();}
                if(found==null){ui.toast("No se pudo leer la biblioteca");return;}
                ui.tracks.clear();ui.tracks.add(Track.demo());ui.tracks.addAll(found);
                ui.playback.setLibrary(ui.tracks);ui.queue.migrateReferences();ui.mixer.libraryChanged();ui.refresh();
                android.util.Log.i("BMusic","library_count="+ui.tracks.size());
            });
        },"Biblioteca").start();
    }
    void clearFilter(){
        category=0;group="";query="";ui.refresh();ui.tutorial.done(Lesson.CLEAR);
    }
    void search(){
        EditText entry=new EditText(ui.skin.context);
        entry.setSingleLine(true);entry.setHint("Título o artista");entry.setText(query);
        entry.selectAll();entry.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        Runnable apply=()->{category=0;query=entry.getText().toString().trim();ui.refresh();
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
        ui.skin.dialog().lesson(Lesson.EXPLORE).setTitle("Explorar biblioteca").setItems(new String[]{"Todas las canciones","Artistas","Álbumes","Carpetas","Buscar","Actualizar biblioteca","Ver carátula","Abrir vídeo local","Géneros"},(d,i)->{
            if(i==0){ui.onlySaved=false;clearFilter();}
            if(i>=1&&i<=3){
                TreeSet<String> groups=new TreeSet<String>(String.CASE_INSENSITIVE_ORDER);
                for(Track t:ui.tracks)groups.add(i==1?t.artist:i==2?t.album:t.folder);
                String[] options=groups.toArray(new String[0]);
                ui.skin.dialog().setTitle(new String[]{"","Artistas","Álbumes","Carpetas"}[i]).setItems(options,(d2,n)->{category=i;group=options[n];query="";ui.refresh();}).show();
            }
            if(i==4)search();
            if(i==5)scan();
            if(i==6)art();
            if(i==8)genres();
            if(i==7){Intent pick=new Intent(Intent.ACTION_GET_CONTENT);pick.setType("video/*");pick.addCategory(Intent.CATEGORY_OPENABLE);
                try{ui.startActivityForResult(pick,47);}catch(ActivityNotFoundException ex){ui.toast("No hay selector de vídeo disponible");}}
        }).show();
    }
    Cursor lookup(Uri uri,String[] columns,String order){
        try{return ui.getContentResolver().query(uri,columns,null,null,order);}
        catch(RuntimeException ex){return null;}
    }
    void genres(){
        new Thread(()->{
            ArrayList<String> names=new ArrayList<String>();ArrayList<Long> ids=new ArrayList<Long>();
            Cursor c=lookup(MediaStore.Audio.Genres.EXTERNAL_CONTENT_URI,new String[]{"_id","name"},"name");
            if(c!=null)try{while(c.moveToNext()){ids.add(c.getLong(0));names.add(Track.label(c.getString(1),"Sin género"));}}finally{c.close();}
            ui.runOnUiThread(()->{if(ui.isFinishing())return;if(names.isEmpty()){ui.toast("La biblioteca no tiene géneros registrados");return;}
                ui.skin.dialog().setTitle("Géneros").setItems(names.toArray(new String[0]),(d,i)->{
                    final long id=ids.get(i);
                    new Thread(()->{
                        Set<String> keys=new HashSet<String>();
                        Cursor m=lookup(MediaStore.Audio.Genres.Members.getContentUri("external",id),new String[]{"audio_id"},null);
                        if(m!=null)try{while(m.moveToNext())keys.add(ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,m.getLong(0)).toString());}finally{m.close();}
                        ui.runOnUiThread(()->{if(ui.isFinishing())return;category=4;group=names.get(i);query="";genreSongs.clear();genreSongs.addAll(keys);ui.refresh();});
                    },"Canciones por género").start();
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
