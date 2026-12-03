package com.beatdocs.bmusic;

import android.content.Context;
import android.net.Uri;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.TimeUnit;

class NativeAudio extends AudioJob {
    enum Format { ORIGINAL, MP3, M4A, WAV }
    final Context context;
    final Track track;
    final String url;
    final Format format;
    private volatile Process running;
    private volatile boolean cancelled;
    private static boolean jobsChecked;

    NativeAudio(Context context, String url, Track track, Format format) {
        this.context=context.getApplicationContext();
        this.url=url;
        this.track=track;
        this.format=format;
    }

    static void convert(Studio ui, Track track) {
        Format[] formats = {Format.MP3, Format.M4A, Format.WAV};
        ui.skin.dialog().setTitle("Convertir formato de "+track.title)
            .setItems(new String[]{"MP3 · alta calidad","M4A · AAC","WAV · sin compresión"},
                (d,i)->ui.files.remote(new NativeAudio(ui,null,track,formats[i]))).show();
    }

    static String videoUrl(String input) {
        Uri uri = Uri.parse(input.trim());
        if (!"https".equalsIgnoreCase(uri.getScheme()) && !"http".equalsIgnoreCase(uri.getScheme())) return null;
        String host=uri.getHost();
        if(host==null || uri.getUserInfo()!=null || uri.getPort()!=-1)return null;
        List<String> parts=uri.getPathSegments();
        String id=null;
        if("youtu.be".equalsIgnoreCase(host) && parts.size()==1) id=parts.get(0);
        else if(Arrays.asList("youtube.com","www.youtube.com","m.youtube.com","music.youtube.com").contains(host.toLowerCase(Locale.ROOT))){
            if("/watch".equals(uri.getPath())) id=uri.getQueryParameter("v");
            else if(parts.size()==2 && Arrays.asList("shorts","embed","live").contains(parts.get(0))) id=parts.get(1);
        }
        return id!=null && id.matches("[a-zA-Z0-9_-]{11}") ? "https://www.youtube.com/watch?v="+id : null;
    }

    static void youtube(Studio ui, SongFiles files) {
        android.widget.LinearLayout box=ui.box(1);
        ui.pad(box,12);
        box.addView(ui.label("Enlace de YouTube",14,ui.skin.text));
        android.widget.EditText link=new android.widget.EditText(ui.skin.context);
        link.setSingleLine(true);
        link.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        box.addView(link);
        android.widget.CheckBox mp3=new android.widget.CheckBox(ui.skin.context);
        mp3.setText("Convertir a MP3 de alta calidad");box.addView(mp3);
        box.addView(ui.label("BMS guarda la mejor pista de audio disponible en Descargadas. Deja la casilla vacía para conservar su calidad original.",15,ui.skin.muted));
        StudioDialog dialog=ui.skin.dialog().setTitle("Audio de YouTube").setView(box).setNegativeButton("Cerrar",null).create();
        ui.button(box,"Descargar en la tablet",()->{
            String url=videoUrl(link.getText().toString());
            if(url==null){link.setError("Pega el enlace de un video de YouTube.");return;}
            dialog.dismiss();
            files.remote(new NativeAudio(ui,url,null,mp3.isChecked()?Format.MP3:Format.ORIGINAL));
        });
        dialog.show();
    }

    static synchronized File job(Context context) throws IOException {
        File root = new File(context.getCacheDir(),"audio-jobs");
        if (!jobsChecked) { AndroidAudioEngine.clean(root); jobsChecked=true; }
        Files.createDirectories(root.toPath());
        return Files.createTempDirectory(root.toPath(),"pista-").toFile();
    }

    private void check() throws InterruptedIOException {
        AndroidAudioEngine.check();
        if(cancelled) throw new InterruptedIOException();
    }

    final void run(File engine, File job, String exe, List<String> args) throws Exception {
        check();
        File log = new File(job,"operacion.log");
        Process p=AndroidAudioEngine.command(context,engine,job,exe,args).redirectOutput(log).start();
        running=p;
        try {
            long deadline=android.os.SystemClock.elapsedRealtime()+1800000;
            do {
                check();
                if(job.getUsableSpace()<24L*1024*1024)throw new IOException("Espacio insuficiente en la tablet.");
                if(android.os.SystemClock.elapsedRealtime()>deadline)throw new IOException("La operación tardó demasiado. Vuelve a intentarlo.");
            } while(!p.waitFor(250,TimeUnit.MILLISECONDS));
            if(p.exitValue()!=0){
                String tail;
                try(RandomAccessFile f=new RandomAccessFile(log,"r")){
                    int count=(int)Math.min(8192,f.length());f.seek(f.length()-count);
                    byte[] data=new byte[count];f.readFully(data);tail=new String(data,StandardCharsets.UTF_8).toLowerCase(Locale.ROOT);
                }
                if(tail.contains("bms_quality"))throw new IOException("La calidad elegida ya no está disponible. Consulta las calidades de nuevo.");
                if(tail.contains("bms_storage_limit"))throw new IOException("El archivo supera 512 MiB o falta espacio.");
                if(tail.contains("bms_live"))throw new IOException("Elige un video que haya terminado de emitirse.");
                if(tail.contains("sign in") || tail.contains("private video") || tail.contains("403"))
                    throw new IOException("YouTube restringió el acceso a este video. Prueba otro video público.");
                if(tail.contains("timed out") || tail.contains("network is unreachable") || tail.contains("name resolution"))
                    throw new IOException("Comprueba la conexión de la tablet y vuelve a intentarlo.");
                throw new IOException(exe.equals("libpython.so")?"YouTube no pudo entregar el contenido de este enlace.":"No se pudo convertir esta pista.");
            }
        } finally { if(p.isAlive())p.destroyForcibly();running=null; }
    }

    final void stageTrack(File dest) throws IOException {
        try(InputStream in=WaveFile.open(context,track);OutputStream out=new FileOutputStream(dest)){
            byte[] block=new byte[65536];
            int n;long count=0;
            while((n=in.read(block))!=-1){
                check();count+=n;
                if(count>512L*1024*1024 || dest.getUsableSpace()<32L*1024*1024)throw new IOException("La pista supera 512 MiB o falta espacio.");
                out.write(block,0,n);
            }
        }
    }

    InputStream open() throws Exception {
        progress("Preparando el motor de audio de la tablet…");
        File engine=AndroidAudioEngine.prepare(context);
        File job=job(context);
        try {
            check();
            File input;
            String title,codec="";
            if(track==null){
                progress("Descargando el audio de YouTube…");
                File script=new File(job,"fetch.py");
                try(InputStream in=context.getAssets().open("native_audio/fetch.py")){Files.copy(in,script.toPath());}
                String qjs=new File(context.getApplicationInfo().nativeLibraryDir,"libqjs.so").getPath();
                run(engine,job,"libpython.so",Arrays.asList(script.getPath(),url,qjs));
                JSONObject info=new JSONObject(new String(Files.readAllBytes(new File(job,"info.json").toPath()),StandardCharsets.UTF_8));
                String source=info.getString("file");
                if(!source.matches("source\\.[a-zA-Z0-9]{1,12}"))throw new IOException("Formato de descarga desconocido.");
                input=new File(job,source);title=info.getString("title");codec=info.getString("codec");
            }else{
                progress("Leyendo la pista…");
                input=new File(job,"source");stageTrack(input);title=track.title;
            }
            File result=produce(engine,job,input,title,codec);
            length=result.length();
            if(length==0)throw new IOException("El resultado está vacío.");
            return new FileInputStream(result){
                public void close() throws IOException {try{super.close();}finally{AndroidAudioEngine.clean(job);}}
            };
        }catch(Exception failure){AndroidAudioEngine.clean(job);throw failure;}
    }

    File produce(File engine,File job,File input,String title,String codec) throws Exception {
        progress(format==Format.ORIGINAL?"Guardando el audio original…":"Convirtiendo a "+format+"…");
        String ext,encoder;
        switch(format){
            case ORIGINAL:
                encoder="copy";
                if(codec.startsWith("mp4a") || codec.equals("aac"))ext="m4a";
                else if(codec.equals("opus") || codec.equals("vorbis"))ext="ogg";
                else if(codec.equals("mp3"))ext="mp3";
                else if(codec.equals("flac"))ext="flac";
                else throw new IOException("El formato original requiere conversión. Elige MP3.");
                break;
            case MP3: ext="mp3";encoder="libmp3lame";break;
            case M4A: ext="m4a";encoder="aac";break;
            default: ext="wav";encoder="pcm_s16le";
        }
        File result=new File(job,"resultado."+ext);
        List<String> args=new ArrayList<>(Arrays.asList("-nostdin","-hide_banner","-loglevel","error",
            "-protocol_whitelist","file,pipe","-format_whitelist","mov,mp3,wav,flac,ogg,aac,matroska,amr,asf,aiff,ac3",
            "-i",input.getPath(),"-map","0:a:0","-vn","-c:a",encoder));
        if(format==Format.MP3) Collections.addAll(args,"-q:a","0","-ac","2");
        if(format==Format.M4A) Collections.addAll(args,"-b:a","256k","-ac","2");
        args.add(result.getPath());
        run(engine,job,"libffmpeg.so",args);
        title=title.replaceAll("[\\p{Cntrl}\\\\/:*?\"<>|]","_").replaceAll("^[. ]+|[. ]+$","").trim();
        if(title.isEmpty())title="Pista";
        name=title.substring(0,Math.min(60,title.length()))+"."+ext;
        return result;
    }

    @Override void disconnect(){cancelled=true;Process p=running;if(p!=null)p.destroyForcibly();}
}
