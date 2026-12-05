package com.beatdocs.bmusic;

import android.content.*;
import android.content.res.AssetFileDescriptor;
import android.media.MediaDataSource;
import android.net.Uri;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.util.*;
import org.json.*;

final class ProjectedLibrary {
    final JSONArray tracks=new JSONArray();final JSONObject lists=new JSONObject();
    private final ArrayList<File> sources=new ArrayList<>();private final Map<String,Integer> ids=new HashMap<>();
    final Context ctx;
    ProjectedLibrary(Context ctx)throws Exception{
        this.ctx=ctx;SharedPreferences prefs=ctx.getSharedPreferences("practice",0);
        try(AssetFileDescriptor demo=ctx.getAssets().openFd(Track.DEMO_ASSET)){
            add(null,Track.DEMO_ID,"Test track","B-Music Studio","audio",demo.getLength());
        }
        for(Track t:Track.scan(ctx))if(!prefs.getBoolean("hidden:"+t.reference,false)){
            File f=new File(Uri.parse(t.reference).getPath());add(f,t.reference,t.title,t.artist,"audio",f.length());ids.put(t.key,sources.size()-1);
        }
        File[] movies=KaraokeVideo.folder(ctx).listFiles(f->f.isFile()&&!f.isHidden()&&VideoImport.supported(f.getName()));
        if(movies!=null)for(File f:movies){String ref=Uri.fromFile(f).toString();if(!prefs.getBoolean("hidden:"+ref,false))add(f,ref,f.getName(),"Karaoke","video",f.length());}
        MidiStorage midi=new MidiStorage(ctx.getFilesDir());
        for(String name:midi.list(false)){File f=new File(midi.root,name);add(f,Uri.fromFile(f).toString(),name,"MIDI","midi",f.length());}
        JSONObject stored=new JSONObject(prefs.getString("playlists","{}"));
        for(Iterator<String> it=stored.keys();it.hasNext();){
            String name=it.next();JSONArray src=stored.optJSONArray(name),items=new JSONArray();if(src==null)continue;
            for(int i=0;i<src.length();i++){Integer id=ids.get(src.optString(i));if(id!=null)items.put(id);}
            lists.put(name,items);
        }
    }
    private void add(File file,String ref,String title,String artist,String type,long length)throws JSONException{
        ids.put(ref,sources.size());sources.add(file);
        tracks.put(new JSONObject().put("title",title).put("artist",artist).put("type",type).put("size",length));
    }
    void ranges(AccountWire w,int id)throws Exception{
        if(id<0||id>=sources.size())throw new IOException("Pista fuera de la biblioteca.");
        File file=sources.get(id);
        try(AssetFileDescriptor asset=file==null?ctx.getAssets().openFd(Track.DEMO_ASSET):null;
            FileInputStream stream=asset==null?new FileInputStream(file):new FileInputStream(asset.getFileDescriptor())){
            long base=asset==null?0:asset.getStartOffset(),length=asset==null?stream.getChannel().size():asset.getLength();
            w.out.writeLong(length);w.out.flush();
            FileChannel channel=stream.getChannel();byte[] bytes=new byte[AccountWire.MAX_BLOCK];
            while(true){
                long pos=w.in.readLong();int count=w.in.readInt();
                if(pos<0||count<1||count>bytes.length)throw new IOException("Tramo no válido.");
                int read=pos>=length?-1:channel.read(ByteBuffer.wrap(bytes,0,(int)Math.min(count,length-pos)),base+pos);
                w.out.writeInt(read);if(read>0)w.out.write(bytes,0,read);w.out.flush();
            }
        }
    }
    static class RemoteAudio extends MediaDataSource {
        final AccountWire wire;final long length;
        private long start=-1;private int cached;private final byte[] block=new byte[AccountWire.MAX_BLOCK];
        RemoteAudio(AccountWire wire,String ticket,int id)throws IOException{
            this.wire=wire;
            try{wire.out.writeUTF("media");wire.out.writeUTF(ticket);wire.out.writeInt(id);wire.out.flush();length=wire.in.readLong();if(length<0)throw new IOException("Pista no disponible.");}
            catch(IOException e){wire.close();throw e;}
        }
        public long getSize(){return length;}
        public synchronized int readAt(long pos,byte[] buffer,int offset,int size)throws IOException{
            if(pos<0)throw new IOException("Posición no válida.");if(size==0)return 0;if(pos>=length)return -1;
            if(start<0||pos<start||pos>=start+cached){
                wire.out.writeLong(pos);wire.out.writeInt(block.length);wire.out.flush();int n=wire.in.readInt();
                if(n<=0||n>block.length)throw new EOFException("Se interrumpió la pista.");
                wire.in.readFully(block,0,n);start=pos;cached=n;
            }
            int from=(int)(pos-start),count=Math.min(size,cached-from);System.arraycopy(block,from,buffer,offset,count);return count;
        }
        public void close(){wire.close();}
    }
}
