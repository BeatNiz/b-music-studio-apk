package com.beatdocs.bmusic;

import android.widget.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.security.MessageDigest;

final class StemMix extends NativeAudio {
    private static final String[] SOURCES = {"vocals", "drums", "bass"};
    private static final String[] LABELS = {"Voz", "Batería", "Bajo"};
    private final android.content.Context owner;
    private final Track song;
    final int channel, level, start, end;

    StemMix(android.content.Context ui, Track song, int channel, int level, int start, int end) {
        super(ui,null,song,Format.WAV);
        this.owner = ui.getApplicationContext();
        this.song = song;
        this.channel = channel;
        this.level = level;
        this.start = start;
        this.end = end;
        String title = song.title.replaceAll("[\\p{Cntrl}\\\\/:*?\"<>|]", "_").replaceFirst("^[. ]+", "");
        name = title.substring(0, Math.min(60, title.length())) + " - " + LABELS[channel] + " " + level + "%.wav";
    }

    StemMix complete() { return new StemMix(owner, song, channel, level, 0, 0); }
    boolean excerpt() { return end > start; }

    static void show(Studio ui, Track song) {
        if (song != ui.e.track || !ui.valid()) return;
        LinearLayout box = ui.box(1);
        ui.pad(box, 12);
        box.addView(ui.label("Elige qué parte quieres bajar. La tablet prepara una copia para practicar.",15,ui.skin.muted));
        box.addView(ui.label("Parte que quieres practicar", 16, ui.skin.text));
        Spinner channels = new Spinner(ui.skin.context);
        ArrayAdapter<String> choices = new ArrayAdapter<>(ui.skin.context, android.R.layout.simple_spinner_dropdown_item, LABELS);
        channels.setAdapter(choices);
        box.addView(channels);
        TextView amount = ui.label("Volumen de esa parte · 0 % (silenciada)", 16, ui.skin.text);
        box.addView(amount);
        SeekBar slider = new StudioSlider(ui, ui.skin.dark);
        slider.setMax(100);
        slider.setContentDescription("Volumen de la parte seleccionada");
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onStartTrackingTouch(SeekBar bar) {}
            public void onStopTrackingTouch(SeekBar bar) {}
            public void onProgressChanged(SeekBar bar, int value, boolean user) {
                amount.setText("Volumen de esa parte · " + value + " %" + (value == 0 ? " (silenciada)" : ""));
            }
        });
        box.addView(slider);
        int duration = ui.e.duration();
        int a = ui.e.a >= 0 && ui.e.a < duration ? ui.e.a : 0;
        int b = Math.min(a + 30000, ui.e.b > a ? Math.min(ui.e.b, duration) : duration);
        box.addView(ui.label("Muestra de " + Studio.time(a) + " a " + Studio.time(b) + ". Puedes marcar A y B en el reproductor para elegir otro pasaje.", 14, ui.skin.muted));
        StudioDialog dialog = ui.skin.dialog().setTitle("Preparar acompañamiento").setView(box).setNegativeButton("Cerrar", null).create();
        for (boolean preview : new boolean[]{true, false}) {
            ui.button(box, preview ? "Probar fragmento" : "Guardar canción completa", () -> {
                if (!preview && duration > 1800000) { ui.toast("El máximo por canción es de 30 minutos."); return; }
                dialog.dismiss();
                ui.files.remote(new StemMix(ui, song, channels.getSelectedItemPosition(), slider.getProgress(), preview ? a : 0, preview ? b : 0));
            });
        }
        ui.button(box, "Detectar tempo y activar metrónomo", () -> {
            dialog.dismiss();
            if (song.equals(ui.e.track)) ui.practice.detect(song, true, () -> {});
        });
        ui.button(box,"Mezclar las cuatro partes",()->{
            dialog.dismiss();
            ui.skin.dialog().setTitle("Elegir duración de la mezcla").setItems(
                new String[]{"Tramo de "+Studio.time(a)+" a "+Studio.time(b),"Canción completa · "+Studio.time(duration)},(d,i)->{
                    if(i==1 && duration>1800000){ui.toast("El máximo por canción completa es de 30 minutos.");return;}
                    new PartDesk(ui,song,i==0?a:0,i==0?b:0).show();
                }).show();
        });
        dialog.show();
    }

    static String fingerprint(File input) throws Exception {
        MessageDigest hash=MessageDigest.getInstance("SHA-256");
        try(InputStream in=new FileInputStream(input)){
            byte[] block=new byte[65536];int n;
            while((n=in.read(block))!=-1){AndroidAudioEngine.check();hash.update(block,0,n);}
        }
        StringBuilder key=new StringBuilder();
        for(byte value:hash.digest())key.append(String.format(Locale.ROOT,"%02x",value&255));
        return key.toString();
    }

    private static synchronized File cache(File folder,File stage,File destination)throws IOException{
        final long budget=256L*1024*1024;
        if(stage.length()>budget)return stage;
        File[] files=folder.listFiles((dir,name)->name.endsWith(".pcm"));
        if(files==null)return stage;
        Arrays.sort(files,Comparator.comparingLong(File::lastModified));
        long total=stage.length();
        for(File f:files)total+=f.length();
        for(File f:files){
            if(total<=budget)break;
            long size=f.length();if(f.delete())total-=size;
        }
        try{Files.move(stage.toPath(),destination.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);return destination;}
        catch(IOException ex){return stage;}
    }

    @Override File produce(File engine,File job,File input,String title,String codec)throws Exception{
        File pcm=new File(job,"stereo.pcm"),result=new File(job,"mezcla.wav");
        decode(engine,job,input,pcm);
        if(level==100){LocalSeparator.mix(context,pcm,null,level,result);return result;}
        try(RandomAccessFile part=openPart(job,pcm,fingerprint(input),channel)){
            progress("Guardando el acompañamiento…");
            LocalSeparator.mix(context,pcm,part,level,result);
        }
        return result;
    }
    void decode(File engine,File job,File input,File pcm)throws Exception{
        List<String> args=new ArrayList<>(Arrays.asList("-nostdin","-hide_banner","-loglevel","error","-protocol_whitelist","file,pipe",
            "-format_whitelist","mov,mp3,wav,flac,ogg,aac,matroska,amr,asf,aiff,ac3"));
        if(excerpt())Collections.addAll(args,"-ss",Double.toString(start/1000.0));
        Collections.addAll(args,"-i",input.getPath(),"-t",excerpt()?Double.toString((end-start)/1000.0):"1801",
            "-map","0:a:0","-vn","-ar","44100","-ac","2","-f","s16le",pcm.getPath());
        run(engine,job,"libffmpeg.so",args);
        if(pcm.length()==0 || pcm.length()>1800L*LocalSeparator.RATE*4)
            throw new IOException("Selecciona un fragmento con audio o una canción de hasta 30 minutos.");
    }
    RandomAccessFile openPart(File job,File pcm,String hash,int channel)throws Exception{
        String prefix=hash+"-"+SOURCES[channel]+"-";
        File root=new File(context.getCacheDir(),"partes-umxhq-v1");
        Files.createDirectories(root.toPath());
        File selected=new File(root,prefix+start+"-"+end+".pcm");
        File full=new File(root,prefix+"0-0.pcm");
        long offset=0;
        if(excerpt() && full.isFile() && full.length()>=Math.round(start*44.1)*4+pcm.length()){
            selected=full;offset=Math.round(start*44.1)*4;
        }else if(!selected.isFile() || selected.length()!=pcm.length()){
            File fresh=new File(job,"parte-"+channel+".pcm");
            try{
                new LocalSeparator().estimate(context,SOURCES[channel],pcm,fresh,
                    percent->progress("Separando "+LABELS[channel].toLowerCase(Locale.ROOT)+" en la tablet · "+percent+" %"));
            }catch(ai.onnxruntime.OrtException | LinkageError failure){
                throw new IOException("No se pudo iniciar la separación de pistas en esta tablet.",failure);
            }
            selected=cache(root,fresh,selected);
        }
        selected.setLastModified(System.currentTimeMillis());
        RandomAccessFile handle=new RandomAccessFile(selected,"r");
        handle.seek(offset);return handle;
    }
}
