package com.beatdocs.bmusic;

import android.content.Context;
import android.media.*;
import android.os.SystemClock;
import com.sun.jna.*;
import java.io.*;
import java.net.*;
import java.nio.ByteBuffer;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.List;

final class FluidBank {
    static final int RATE=44100, BLOCK=1024, BYTES=14563174;
    private static File file(Context c){return new File(c.getFilesDir(),"FluidR3Mono_GM.sf3");}
    static boolean present(Context c){return file(c).length()==BYTES;}
    static boolean selected(Context c){return c.getSharedPreferences("practice",0).getBoolean("midi.fluid",false)&&present(c);}
    static synchronized void install(Context c)throws Exception{
        if(present(c))return;
        File temp=File.createTempFile("soundfont-",".part",c.getFilesDir());
        HttpURLConnection conn=(HttpURLConnection)new URL("https://raw.githubusercontent.com/musescore/MuseScore/2.1/share/sound/FluidR3Mono_GM.sf3").openConnection();
        try{
            conn.setConnectTimeout(15000);conn.setReadTimeout(20000);
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            try(InputStream in=conn.getInputStream();OutputStream out=new FileOutputStream(temp)){
                byte[] buf=new byte[32768];int total=0,n;
                while((n=in.read(buf))!=-1){
                    if(Thread.currentThread().isInterrupted() || (total+=n)>BYTES)throw new IOException("Descarga interrumpida");
                    digest.update(buf,0,n);out.write(buf,0,n);
                }
            }
            StringBuilder hash=new StringBuilder();
            for(byte b:digest.digest())hash.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
            if(temp.length()!=BYTES || !"cfcd66d89e8386823400eca64934b14fbea7bf48ba1f00d21189af1262794ec2".contentEquals(hash))throw new IOException("Banco no válido");
            Files.move(temp.toPath(),file(c).toPath(),StandardCopyOption.REPLACE_EXISTING);
        }finally{conn.disconnect();temp.delete();}
    }

    public interface Api extends Library {
        Pointer new_fluid_settings();
        void delete_fluid_settings(Pointer s);
        int fluid_settings_setint(Pointer s,String key,int value);
        int fluid_settings_setnum(Pointer s,String key,double value);
        Pointer new_fluid_synth(Pointer settings);
        void delete_fluid_synth(Pointer synth);
        int fluid_synth_sfload(Pointer s,String path,int reset);
        int fluid_synth_write_s16(Pointer s,int frames,Pointer left,int lo,int ls,Pointer right,int ro,int rs);
        int fluid_synth_noteon(Pointer s,int ch,int key,int vel);
        int fluid_synth_noteoff(Pointer s,int ch,int key);
        int fluid_synth_cc(Pointer s,int ch,int ctrl,int value);
        int fluid_synth_program_change(Pointer s,int ch,int program);
        int fluid_synth_pitch_bend(Pointer s,int ch,int bend);
        int fluid_synth_channel_pressure(Pointer s,int ch,int pressure);
        int fluid_synth_key_pressure(Pointer s,int ch,int key,int pressure);
    }
    private static class Binding {static final Api api=Native.load("fluidsynth",Api.class);}
    private static void event(Api api,Pointer s,MidiDocument.Event e){
        int ch=e.op&15,a=e.a(),b=e.data.length>1?e.b():0;
        switch(e.op>>4){
        case 8:api.fluid_synth_noteoff(s,ch,a);break;
        case 9:if(b==0)api.fluid_synth_noteoff(s,ch,a);else api.fluid_synth_noteon(s,ch,a,b);break;
        case 10:api.fluid_synth_key_pressure(s,ch,a,b);break;
        case 11:api.fluid_synth_cc(s,ch,a,b);break;
        case 12:api.fluid_synth_program_change(s,ch,a);break;
        case 13:api.fluid_synth_channel_pressure(s,ch,a);break;
        case 14:api.fluid_synth_pitch_bend(s,ch,a+(b<<7));break;
        }
    }

    static void play(MidiSound owner,List<MidiDocument.Event> events,int ppq,int id){
        Api api=Binding.api;Pointer settings=api.new_fluid_settings(),synth=null;
        AudioTrack out=null;
        if(settings==null)throw new IllegalStateException("settings");
        try(Memory buf=new Memory(BLOCK*4)){
            api.fluid_settings_setnum(settings,"synth.sample-rate",RATE);
            api.fluid_settings_setint(settings,"synth.polyphony",64);
            api.fluid_settings_setint(settings,"synth.dynamic-sample-loading",1);
            synth=api.new_fluid_synth(settings);
            if(synth==null || api.fluid_synth_sfload(synth,file(owner.ui).getAbsolutePath(),1)<0)throw new IllegalStateException("SoundFont");
            if(owner.generation.get()!=id)return;
            int min=AudioTrack.getMinBufferSize(RATE,AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_16BIT);
            out=new AudioTrack(AudioManager.STREAM_MUSIC,RATE,AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_16BIT,Math.max(32768,min*2),AudioTrack.MODE_STREAM);
            boolean started=false;
            int last=0,tempo=500000;double target=0;long written=0;
            ByteBuffer pcm=buf.getByteBuffer(0,BLOCK*4);
            for(int i=0;i<=events.size();i++){
                MidiDocument.Event e=i<events.size()?events.get(i):null;
                if(e==null)target+=RATE/3;
                else{target+=(e.tick-last)*(double)tempo*RATE/(ppq*1000000.0);last=e.tick;}
                long end=Math.round(target);
                while(written<end){
                    if(owner.generation.get()!=id)return;
                    int n=(int)Math.min(BLOCK,end-written);
                    if(api.fluid_synth_write_s16(synth,n,buf,0,2,buf,1,2)!=0)throw new IllegalStateException("PCM");
                    pcm.clear();pcm.limit(n*4);
                    while(pcm.hasRemaining()){
                        if(out.write(pcm,pcm.remaining(),AudioTrack.WRITE_BLOCKING)<=0)throw new IllegalStateException("AudioTrack");
                    }
                    written+=n;
                    if(!started && written>=BLOCK*4){out.play();started=true;}
                }
                if(owner.generation.get()!=id)return;
                if(e!=null){if(e.isMeta(81))tempo=e.tempo();else if(e.op<240){event(api,synth,e);owner.messages++;}}
            }
            long deadline=SystemClock.elapsedRealtime()+1200;
            while(owner.generation.get()==id && Integer.toUnsignedLong(out.getPlaybackHeadPosition())<written && SystemClock.elapsedRealtime()<deadline)SystemClock.sleep(8);
            android.util.Log.i("BMS-MIDI","Fluid underruns="+out.getUnderrunCount());
        }finally{
            if(out!=null)out.release();
            if(synth!=null)api.delete_fluid_synth(synth);
            api.delete_fluid_settings(settings);
        }
    }
}
