package com.beatdocs.bmusic;

import android.content.Context;
import android.media.*;
import android.os.Environment;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import org.json.*;

final class KaraokeVideo extends NativeAudio {
    final String quality;
    KaraokeVideo(Context ctx,String url,String quality){super(ctx,url,null,Format.ORIGINAL);this.quality=quality;}
    static File folder(Context ctx){
        File base=ctx.getExternalFilesDir(Environment.DIRECTORY_MOVIES);
        return new File(base==null?ctx.getFilesDir():base,"Karaokes");
    }
    private JSONObject fetch(File engine,File dir) throws Exception{
        File script=new File(dir,"video.py");
        try(InputStream in=context.getAssets().open("native_audio/video.py")){Files.copy(in,script.toPath());}
        File js=new File(context.getApplicationInfo().nativeLibraryDir,"libqjs.so");
        run(engine,dir,"libpython.so",Arrays.asList(script.getPath(),url,js.getPath(),quality));
        return new JSONObject(new String(Files.readAllBytes(new File(dir,"video.json").toPath()),"UTF-8"));
    }
    Map<String,String> choices() throws Exception{
        File engine=AndroidAudioEngine.prepare(context),dir=job(context);
        try{
            JSONArray streams=fetch(engine,dir).getJSONArray("formats");
            MediaCodecList codecs=new MediaCodecList(MediaCodecList.REGULAR_CODECS);
            TreeMap<Integer,String> resolutions=new TreeMap<>(Collections.reverseOrder());
            for(int i=0;i<streams.length();i++){
                JSONObject f=streams.getJSONObject(i);
                String codec=f.getString("vcodec");
                String mime=codec.startsWith("avc")?"video/avc":codec.startsWith("vp9")||codec.startsWith("vp09")?"video/x-vnd.on2.vp9":
                    codec.startsWith("av01")?"video/av01":codec.startsWith("hev")||codec.startsWith("hvc")?"video/hevc":null;
                if(mime==null)continue;
                int w=f.getInt("width"),h=f.getInt("height");
                MediaFormat mf=MediaFormat.createVideoFormat(mime,w,h);
                if(f.optDouble("fps",0)>0)mf.setFloat(MediaFormat.KEY_FRAME_RATE,(float)f.getDouble("fps"));
                if(codecs.findDecoderForFormat(mf)!=null)resolutions.put(Math.min(w,h),f.getString("format_id"));
            }
            Map<String,String> choices=new LinkedHashMap<>();
            for(Map.Entry<Integer,String> pair:resolutions.entrySet())choices.put(pair.getKey()+"p",pair.getValue());
            return choices;
        }finally{AndroidAudioEngine.clean(dir);}
    }
    @Override InputStream open() throws Exception{
        File engine=AndroidAudioEngine.prepare(context),dir=job(context);
        try{
            progress("Descargando el video y la mejor pista de audio disponible…");
            JSONObject data=fetch(engine,dir);
            List<String> args=new ArrayList<>(Arrays.asList("-nostdin","-v","error","-protocol_whitelist","file,pipe","-i","video.stream"));
            boolean separate=data.getBoolean("separate");
            if(separate)Collections.addAll(args,"-protocol_whitelist","file,pipe","-i","audio.stream");
            progress("Uniendo imagen y sonido…");
            Collections.addAll(args,"-map","0:v:0","-map",separate?"1:a:0":"0:a:0","-c","copy","resultado.mp4");
            run(engine,dir,"libffmpeg.so",args);
            File result=new File(dir,"resultado.mp4");length=result.length();
            if(length>512L*1024*1024)throw new IOException("El video completo supera 512 MiB.");
            verify(result);
            String title=data.getString("title").replaceAll("[^\\p{L}\\p{N} ._-]","").trim();
            if(title.isEmpty())title="Video de karaoke";
            name=title.substring(0,Math.min(70,title.length()))+".mp4";
            return new FileInputStream(result){public void close()throws IOException{try{super.close();}finally{AndroidAudioEngine.clean(dir);}}};
        }catch(Exception e){AndroidAudioEngine.clean(dir);throw e;}
    }
    static void verify(File f)throws IOException{
        MediaMetadataRetriever m=new MediaMetadataRetriever();
        try{
            m.setDataSource(f.getPath());
            if(!"yes".equals(m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO))||
               !"yes".equals(m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)))throw new IOException("El archivo necesita imagen y sonido.");
        }finally{m.release();}
    }
}
