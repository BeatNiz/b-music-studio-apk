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
        key=uri==null?DEMO_ID:uri.toString();reference=key;
    }
    public boolean equals(Object other){return other instanceof Track && key.equals(((Track)other).key);}
    public int hashCode(){return key.hashCode();}
    static final String DEMO_ID="demo-test-track";
    static final String DEMO_ASSET="test_track.wav";
    static Track demo(){Track demo=new Track("Test track","B-Music Studio",null);demo.durationMs=82026;return demo;}
    static final String[] FOLDERS={"Importadas","Descargadas","Fragmentos","Modificadas","Karaokes"};
    static java.io.File root(){return new java.io.File(android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_MUSIC),"B-Music Studio");}
    static java.io.File folder(String name){return new java.io.File(root(),name);}
    static java.io.File importDirectory(){return folder("Importadas");}
    static boolean managed(java.io.File file)throws java.io.IOException{
        String path=file.getCanonicalPath(),rootPath=root().getCanonicalPath()+java.io.File.separator;
        if(!path.startsWith(rootPath))return false;
        String rel=path.substring(rootPath.length());int slash=rel.indexOf('/');
        return slash>0 && Arrays.asList(FOLDERS).contains(rel.substring(0,slash)) && !rel.contains("/.");
    }
    boolean document,video;
    String categoryName(){
        if(uri==null)return "Demostración";
        if(document||video)return "Karaokes";
        String path=Uri.parse(reference).getPath();
        if(path!=null)for(String name:FOLDERS)if(path.startsWith(folder(name).getPath()+"/"))return name;
        return folder;
    }
    static List<Track> scan(Context context){
        List<Track> tracks=new ArrayList<Track>();
        Uri base=MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
        java.io.File dir=root();
        String canonical;
        try{canonical=dir.getCanonicalPath();}catch(java.io.IOException ex){return tracks;}
        Cursor c=context.getContentResolver().query(base,new String[]{"_id","title","artist","album","_data","album_id","mime_type","duration"},"duration > 0 AND (_data LIKE ? OR _data LIKE ?)",new String[]{dir.getPath()+"/%",canonical+"/%"},"title COLLATE NOCASE");
        if(c!=null)try{
            while(c.moveToNext()){
                String path=c.getString(4);
                try{
                    if(path==null || !new java.io.File(path).isFile() || !managed(new java.io.File(path)))continue;
                }catch(java.io.IOException ex){continue;}
                Track t=new Track(c.getString(1),c.getString(2),ContentUris.withAppendedId(base,c.getLong(0)));
                t.album=label(c.getString(3),"Sin álbum");
                if(path!=null && new java.io.File(path).isAbsolute())t.reference=Uri.fromFile(new java.io.File(path)).toString();
                t.folder=path==null?"Sin carpeta":label(new java.io.File(path).getParent(),"Sin carpeta");
                t.durationMs=c.getInt(7);t.albumId=c.getLong(5);t.mime=label(c.getString(6),"");tracks.add(t);
            }
        }finally{c.close();}
        return tracks;
    }
}
