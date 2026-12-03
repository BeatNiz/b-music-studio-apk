package com.beatdocs.bmusic;

import android.app.*;
import android.media.*;
import android.os.*;
import android.widget.*;
import java.io.*;
import java.util.Locale;

final class Vocal {
    final Studio ui;
    volatile boolean stop;
    boolean running;
    TextView meter;
    Button exercise,tune,rec,stopButton;
    VoicePractice practice;
    static final String[] NAMES={"Do","Do♯","Re","Re♯","Mi","Fa","Fa♯","Sol","Sol♯","La","La♯","Si"};
    StudioDialog dialog;
    final TakeCompare compare;
    final VoiceLatency latency;
    private String sectionKey;
    private int sectionMs;
    private volatile int leadMs;
    Vocal(Studio ui){this.ui=ui;compare=new TakeCompare(ui);latency=new VoiceLatency(ui);}
    void recordSection(String key){
        if(running||!ui.e.prepared||!compare.section().equals(key)||ui.karaoke.panel==null)return;
        if(!ui.permitted("android.permission.RECORD_AUDIO",()->recordSection(key)))return;
        Engine e=ui.e;
        if(e.b-e.a<250){ui.toast("Marca primero el inicio y fin del tramo.");return;}
        e.pause();e.exitLoop();e.seek(e.a);
        sectionKey=key;sectionMs=(int)((e.b-e.a)*100L/e.speed);leadMs=0;
        captureId++;tailMs=0;karaokeTake=true;running=true;stop=false;ui.karaoke.recordState();
        new Thread(()->capture(true,true,null),"BMS-toma-tramo").start();
    }
    void show(){
        if(running)return;
        LinearLayout panel=ui.box(1);ui.pad(panel,14);
        meter=ui.label("Micrófono en reposo",23,Skin.PAPER);meter.setBackgroundDrawable(ui.skin.shape(Skin.HERO,0,10));
        ui.pad(meter,14);panel.addView(meter);
        panel.addView(ui.label("Puedes practicar sin elegir una canción. Para grabarte con una pista, abre Karaoke y toca Grabar mi voz.",15,ui.skin.muted));
        exercise=ui.button(panel,"Practicar entonación",()->{practice=new VoicePractice(this);practice.show();});
        ui.skin.button(exercise,Skin.GOLD,0,Skin.INK,10);ui.skin.icon(exercise,R.drawable.ic_pitch);
        ui.button(panel,"Calibrar tomas de voz",latency::show);
        tune=ui.button(panel,"Abrir afinador",()->start(false,null));
        ui.skin.icon(tune,R.drawable.ic_pitch);
        rec=ui.button(panel,"Grabar ejercicio",()->start(true,null));
        ui.skin.icon(rec,R.drawable.ic_mic);
        stopButton=ui.button(panel,"Detener",()->halt());stopButton.setEnabled(false);
        dialog=ui.skin.dialog().lesson(Lesson.VOICE).setTitle("Afinación y voz").setView(panel).setNegativeButton("Cerrar",null).create();
        dialog.setOnDismissListener(d->halt());dialog.show();
    }
    private volatile int tailMs;
    private int captureId;
    void playbackEnded(){
        if(sectionKey!=null)return;
        int id=captureId;
        ui.h.postDelayed(()->{if(id==captureId&&karaokeTake)halt();},Math.max(0,tailMs));
    }
    void halt(){if(practice!=null)practice.stopReference();if(running){stop=true;ui.e.pause();}}
    boolean karaokeTake;
    void startKaraoke(Karaoke owner,LinearLayout source){
        if(source==null || owner.panel!=source || !source.isShown() || ui.e.track!=owner.song || running)return;
        if(!ui.permitted("android.permission.RECORD_AUDIO",()->startKaraoke(owner,source)))return;
        captureId++;tailMs=0;karaokeTake=true;running=true;stop=false;ui.e.pause();owner.recordState();
        new Thread(()->capture(true,true,null),"Karaoke-voz").start();
    }
    void start(boolean save,VoicePractice lesson){
        if(dialog==null || !dialog.isShowing() || (lesson!=null && !lesson.visible()))return;
        if(!ui.permitted("android.permission.RECORD_AUDIO",()->start(save,lesson)))return;
        if(running)return;stopButton.setEnabled(true);running=true;stop=false;ui.e.pause();
        exercise.setEnabled(false);tune.setEnabled(false);rec.setEnabled(false);meter.setText("Abriendo micrófono…");
        new Thread(()->capture(save,false,lesson),"Voz").start();
    }
    // Normalized autocorrelation over a decimated mono window. Use the first strong local peak.
    static double frequency(short[] pcm,int size,int rate,double[] scores){
        int n=size/2;
        // Allow flat singing below the lowest target C2, down to A1 (55 Hz).
        int min=Math.max(2,rate/2/1000);
        int max=Math.min(scores.length-2,Math.min(n/2-1,(int)Math.ceil(rate/(2.0*55))));
        if(max<=min || n<200)return 0;
        double mean=0;for(int i=0;i<n;i++)mean+=pcm[i*2];mean/=n;
        double energy=0;for(int i=0;i<n;i++){double v=pcm[2*i]-mean;energy+=v*v;}
        if(energy<n*60.0*60)return 0;
        for(int lag=min-1;lag<=max+1;lag++){
            double cross=0,aa=0,bb=0;
            for(int i=0;i<n-max-1;i++){
                double a=pcm[2*i]-mean,b=pcm[2*(i+lag)]-mean;
                cross+=a*b;aa+=a*a;bb+=b*b;
            }
            scores[lag]=cross/Math.sqrt(1+aa*bb);
            if(lag>min && scores[lag-1]>.88 && scores[lag-1]>=scores[lag] && scores[lag-1]>scores[lag-2]){
                double l=scores[lag-2],m=scores[lag-1],r=scores[lag];
                return rate*.5/(lag-1+.5*(l-r)/(l-2*m+r));
            }
        }return 0;
    }
    static String note(double hz){
        if(hz==0)return "Esperando una nota sostenida";
        double midi=69+12*Math.log(hz/440)/Math.log(2);int key=(int)Math.round(midi);
        return String.format(Locale.US,"%s%d   %.1f Hz   %+d ¢",NAMES[key%12],key/12-1,hz,(int)Math.round((midi-key)*100));
    }
    void capture(boolean save,boolean backing,VoicePractice lesson){
        AudioRecord mic=null;WaveFile.Writer file=null;String result="Micrófono en reposo",error=null;
        double energy=0;long measured=0;
        try{
            int rate=16000;int min=AudioRecord.getMinBufferSize(rate,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
            mic=new AudioRecord(MediaRecorder.AudioSource.MIC,rate,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(8192,min));
            if(mic.getState()!=AudioRecord.STATE_INITIALIZED)throw new IOException("El micrófono no está disponible");
            if(save)file=new WaveFile.Writer(ui,"Voz",rate,1);
            short[] block=new short[1024];byte[] bytes=new byte[2048];double[] scores=new double[256];
            int compensation=0;
            if(backing){try{compensation=ui.prefs.getInt(VoiceLatency.current().key,0);}catch(IOException unavailable){compensation=0;}}
            if(backing)tailMs=compensation;
            mic.startRecording();
            if(mic.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IOException("No se pudo iniciar el micrófono");
            long micStart=SystemClock.elapsedRealtime();
            java.util.concurrent.CountDownLatch launched=new java.util.concurrent.CountDownLatch(1);
            if(backing){
                ui.runOnUiThread(()->{try{if(!stop){leadMs=(int)(SystemClock.elapsedRealtime()-micStart);ui.e.play();if(!ui.e.playing)stop=true;}}finally{launched.countDown();}});
                if(!launched.await(2,java.util.concurrent.TimeUnit.SECONDS))throw new IOException("No se pudo iniciar el acompañamiento.");
            }
            int shift=backing?(leadMs+compensation)*rate/1000:0;
            int skip=Math.max(0,shift),pad=Math.max(0,-shift);
            long written=0,target=sectionKey==null?Long.MAX_VALUE:(long)sectionMs*rate/1000;
            while(pad>0&&written<target){int n=(int)Math.min(Math.min(pad,block.length),target-written);file.write(bytes,n*2);written+=n;pad-=n;}
            int count=0;long samples=0;
            while(!stop && written<target){
                int n=mic.read(block,0,block.length);if(n<=0)throw new IOException("Se interrumpió la entrada del micrófono");
                samples+=n;
                int discard=Math.min(skip,n);skip-=discard;n-=discard;
                if(n==0)continue;
                if(discard>0)System.arraycopy(block,discard,block,0,n);
                n=(int)Math.min(n,target-written);
                if(save){WaveFile.encode(block,n,bytes);file.write(bytes,n*2);written+=n;}
                if(sectionKey!=null){
                    for(int j=0;j<n;j++)energy+=(double)block[j]*block[j];measured+=n;
                }
                if(!karaokeTake && ++count%4==1){
                    final double hz=frequency(block,n,rate,scores);
                    final long sampleMs=samples*1000/rate;
                    ui.runOnUiThread(()->{
                        if(stop)return;
                        if(lesson!=null)lesson.hear(hz,sampleMs);else meter.setText(note(hz));
                    });
                }
            }
            if(file!=null){file.finish();result="Guardado en "+file.target;}
        }catch(Exception ex){error=ex.getMessage()==null?"No se pudo abrir el micrófono.":ex.getMessage();result=error;}
        finally{
            if(mic!=null){if(mic.getRecordingState()==AudioRecord.RECORDSTATE_RECORDING)mic.stop();mic.release();}
            if(file!=null)try{file.close();}catch(IOException ignore){}
            final java.io.File take=file!=null && error==null?file.target:null;
            final double level=measured==0?0:Math.sqrt(energy/measured);
            final String text=result,failure=error;ui.runOnUiThread(()->{running=false;if(backing)ui.e.pause();
                if(sectionKey!=null){if(take!=null)compare.remember(sectionKey,take,level,0);sectionKey=null;}
                if(karaokeTake){karaokeTake=false;if(!ui.isFinishing()){ui.karaoke.recordState();if(take!=null)ui.files.exported(take,null);else ui.toast(text);}return;}
                if(ui.isFinishing())return;
                if(lesson!=null)lesson.finished(failure);
                meter.setText(text);if(dialog.isShowing()){exercise.setEnabled(true);stopButton.setEnabled(false);tune.setEnabled(true);rec.setEnabled(true);}
                else if(save)ui.toast(text);
            });
        }
    }
}
