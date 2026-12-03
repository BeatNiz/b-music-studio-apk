package com.beatdocs.bmusic;

import android.media.*;
import android.widget.*;
import java.io.*;
import java.util.concurrent.atomic.AtomicIntegerArray;

final class PartDesk {
    private final Studio ui;
    private final Track song;
    private final StemMix job;
    private final String[] names={"Voz","Batería","Bajo","Resto del acompañamiento"};
    private final AtomicIntegerArray gains=new AtomicIntegerArray(4);
    private final SeekBar[] sliders=new SeekBar[4];
    private final CheckBox[] muted=new CheckBox[4],solo=new CheckBox[4];
    private volatile boolean closed,playing;
    StudioDialog dialog;
    Button transport;
    TextView status;
    private Thread thread;
    private android.media.AudioManager.OnAudioFocusChangeListener focus;
    PartDesk(Studio ui,Track song,int a,int b){this.ui=ui;this.song=song;job=new StemMix(ui,song,0,100,a,b);}
    void show(){
        ui.e.pause();LinearLayout box=ui.box(1);ui.pad(box,12);
        status=ui.label("Preparando el tramo…",16,ui.skin.text);box.addView(status);
        for(int i=0;i<4;i++){
            LinearLayout row=ui.box(0);box.addView(row);TextView title=ui.label(names[i],15,ui.skin.text);
            row.addView(title,new LinearLayout.LayoutParams(0,-2,1));
            muted[i]=check(row,"Silenciar",i);solo[i]=check(row,"Solo",i);
            SeekBar bar=sliders[i]=new StudioSlider(ui,ui.skin.dark);bar.setMax(100);
            bar.setContentDescription("Volumen · "+names[i]);bar.setProgress(ui.prefs.getInt("partVolume."+i+song.reference,100));box.addView(bar);
            final int n=i;
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                public void onProgressChanged(SeekBar v,int p,boolean user){levels();}
                public void onStartTrackingTouch(SeekBar v){}
                public void onStopTrackingTouch(SeekBar v){ui.prefs.edit().putInt("partVolume."+n+song.reference,v.getProgress()).apply();}
            });
        }
        levels();
        AudioManager audio=ui.getSystemService(AudioManager.class);
        focus=change->{if(change<0)ui.runOnUiThread(()->{playing=false;transport.setText("Escuchar mezcla");});};
        transport=ui.button(box,"Escuchar mezcla",()->{
            if(!playing && audio.requestAudioFocus(focus,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED){
                ui.toast("La salida de audio está ocupada.");return;
            }
            playing=!playing;if(!playing)audio.abandonAudioFocus(focus);
            transport.setText(playing?"Pausar":"Escuchar mezcla");
        });
        transport.setEnabled(false);
        dialog=ui.skin.dialog().setTitle("Mezclar partes · "+song.title).setView(box).setNegativeButton("Cerrar",null).create();
        thread=new Thread(this::prepare,"BMS-partes");dialog.setOnDismissListener(d->{closed=true;audio.abandonAudioFocus(focus);thread.interrupt();job.disconnect();if(ui.karaoke.partDesk==this)ui.karaoke.partDesk=null;});
        dialog.show();ui.karaoke.partDesk=this;thread.start();
    }
    private CheckBox check(LinearLayout row,String text,int i){
        CheckBox c=new CheckBox(ui.skin.context);c.setText(text);c.setContentDescription(text+" "+names[i]);row.addView(c);c.setOnClickListener(v->levels());return c;
    }
    private void levels(){
        boolean isolated=false;for(CheckBox c:solo)if(c!=null && c.isChecked())isolated=true;
        for(int i=0;i<4;i++)if(sliders[i]!=null)gains.set(i,muted[i].isChecked()||(isolated&&!solo[i].isChecked())?0:sliders[i].getProgress());
    }
    private void prepare(){
        File dir=null;RandomAccessFile[] files=new RandomAccessFile[4];AudioTrack output=null;
        try{
            dir=NativeAudio.job(ui);File input=new File(dir,"source"),pcm=new File(dir,"stereo.pcm");
            job.stageTrack(input);job.decode(AndroidAudioEngine.prepare(ui),dir,input,pcm);
            if(dir.getUsableSpace()<pcm.length()*3+32L*1024*1024)throw new IOException("Falta espacio para las partes. Prueba un tramo más corto.");
            String hash=StemMix.fingerprint(input);long[] offsets=new long[4];
            files[0]=new RandomAccessFile(pcm,"r");
            job.progress=m->ui.runOnUiThread(()->{if(!closed)status.setText(m);});
            for(int i=0;i<3;i++){files[i+1]=job.openPart(dir,pcm,hash,i);offsets[i+1]=files[i+1].getFilePointer();}
            int buf=AudioTrack.getMinBufferSize(44100,AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_16BIT);
            output=new AudioTrack(AudioManager.STREAM_MUSIC,44100,AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_16BIT,Math.max(8192,buf),AudioTrack.MODE_STREAM);
            ui.runOnUiThread(()->{if(!closed){status.setText((job.excerpt()?"Tramo "+Studio.time(job.start)+" – "+Studio.time(job.end):"Canción completa")+" · en repetición");transport.setEnabled(true);}});
            byte[][] data=new byte[4][4096];int[] level=new int[4];long left=pcm.length();
            while(!closed){
                if(!playing){if(output.getPlayState()==AudioTrack.PLAYSTATE_PLAYING)output.pause();Thread.sleep(30);continue;}
                if(output.getPlayState()!=AudioTrack.PLAYSTATE_PLAYING)output.play();
                if(left==0){for(int i=0;i<4;i++)files[i].seek(offsets[i]);left=pcm.length();}
                int count=(int)Math.min(left,4096);
                for(int i=0;i<4;i++){files[i].readFully(data[i],0,count);level[i]=gains.get(i);}
                for(int j=0;j<count;j+=2){
                    int mix=level[3]*sample(data[0],j);
                    for(int i=0;i<3;i++)mix+=(level[i]-level[3])*sample(data[i+1],j);
                    int out=Math.max(-32768,Math.min(32767,mix/100));data[0][j]=(byte)out;data[0][j+1]=(byte)(out>>8);
                }
                for(int at=0;at<count&&!closed;){int n=output.write(data[0],at,count-at);if(n<=0)throw new IOException("Se interrumpió la salida de audio.");at+=n;}
                left-=count;
            }
        }catch(Exception|LinkageError e){ui.runOnUiThread(()->{if(!closed){transport.setEnabled(false);status.setText("No se pudo preparar el tramo. "+e.getMessage());}});}
        finally{if(output!=null)output.release();for(RandomAccessFile f:files)if(f!=null)try{f.close();}catch(IOException ignored){}if(dir!=null)AndroidAudioEngine.clean(dir);}
    }
    private static int sample(byte[] b,int i){return (b[i]&255)|(b[i+1]<<8);}
}
