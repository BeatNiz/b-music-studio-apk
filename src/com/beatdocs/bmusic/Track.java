package com.beatdocs.bmusic;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.provider.MediaStore;
import java.util.*;

final class Track {
    final String title, artist, key;
    final Uri uri;
    String reference; // Stable file URI for saved lists and mixer channels.
    String album="Sin álbum", folder="Demo",mime="audio/wav";
    long albumId; int durationMs;
    static String label(String text,String fallback){return text==null||text.trim().length()==0||"<unknown>".equals(text)?fallback:text;}
    Track(String title,String artist,Uri uri){
        this.title=label(title,"Sin título"); this.artist=label(artist,"Artista desconocido"); this.uri=uri;
        key=uri==null?"demo":uri.toString();reference=key;
    }
    public boolean equals(Object other){return other instanceof Track && key.equals(((Track)other).key);}
    public int hashCode(){return key.hashCode();}
    static Track demo(){Track demo=new Track("Estudio en La menor","B-Music Studio · 96 BPM",null);demo.durationMs=20000;return demo;}
    static List<Track> scan(Context context){
        List<Track> tracks=new ArrayList<Track>();
        Uri base=MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
        Cursor c=context.getContentResolver().query(base,new String[]{"_id","title","artist","album","_data","album_id","mime_type","duration"},"duration > 0",null,"title COLLATE NOCASE");
        if(c!=null)try{
            while(c.moveToNext()){
                Track t=new Track(c.getString(1),c.getString(2),ContentUris.withAppendedId(base,c.getLong(0)));
                t.album=label(c.getString(3),"Sin álbum");String path=c.getString(4);
                if(path!=null && new java.io.File(path).isAbsolute())t.reference=Uri.fromFile(new java.io.File(path)).toString();
                t.folder=path==null?"Sin carpeta":label(new java.io.File(path).getParent(),"Sin carpeta");
                t.durationMs=c.getInt(7);t.albumId=c.getLong(5);t.mime=label(c.getString(6),"");tracks.add(t);
            }
        }finally{c.close();}
        return tracks;
    }
}
