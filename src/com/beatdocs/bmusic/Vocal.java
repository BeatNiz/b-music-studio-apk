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
    Button exercise,tune,rec,back,stopButton;
    VoicePractice practice;
    static final String[] NAMES={"Do","Do♯","Re","Re♯","Mi","Fa","Fa♯","Sol","Sol♯","La","La♯","Si"};
    StudioDialog dialog;
    Vocal(Studio ui){this.ui=ui;}
    void show(){
        if(running)return;
        LinearLayout panel=ui.box(1);ui.pad(panel,14);
        meter=ui.label("Micrófono en reposo",23,Skin.PAPER);meter.setBackgroundDrawable(ui.skin.shape(Skin.HERO,0,10));
        ui.pad(meter,14);panel.addView(meter);
        panel.addView(ui.label("Usa auriculares para grabar la voz con acompañamiento. La toma guarda solo el micrófono.",15,ui.skin.muted));
        exercise=ui.button(panel,"Practicar entonación",()->{practice=new VoicePractice(this);practice.show();});
        ui.skin.button(exercise,Skin.GOLD,0,Skin.INK,10);ui.skin.icon(exercise,R.drawable.ic_pitch);
        tune=ui.button(panel,"Abrir afinador",()->start(false,false));
        ui.skin.icon(tune,R.drawable.ic_pitch);
        rec=ui.button(panel,"Grabar voz",()->start(true,false));
        ui.skin.icon(rec,R.drawable.ic_mic);
        back=ui.button(panel,"Grabar con la canción seleccionada",()->{if(ui.valid())start(true,true);});
        back.setEnabled(ui.e.prepared);
        stopButton=ui.button(panel,"Detener",()->halt());stopButton.setEnabled(false);
        dialog=ui.skin.dialog().lesson(Lesson.VOICE).setTitle("Voz y afinación").setView(panel).setNegativeButton("Cerrar",null).create();
        dialog.setOnDismissListener(d->halt());dialog.show();
    }
    void halt(){if(practice!=null)practice.stopReference();if(running){stop=true;ui.e.pause();}}
    void start(boolean save,boolean backing){start(save,backing,null);}
    void start(boolean save,boolean backing,VoicePractice lesson){
        if(running)return;stopButton.setEnabled(true);running=true;stop=false;ui.e.pause();
        exercise.setEnabled(false);tune.setEnabled(false);rec.setEnabled(false);back.setEnabled(false);meter.setText("Abriendo micrófono…");
        new Thread(()->capture(save,backing,lesson),"Voz").start();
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
        try{
            int rate=16000;int min=AudioRecord.getMinBufferSize(rate,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
            mic=new AudioRecord(MediaRecorder.AudioSource.MIC,rate,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(8192,min));
            if(mic.getState()!=AudioRecord.STATE_INITIALIZED)throw new IOException("El micrófono no está disponible");
            if(save)file=new WaveFile.Writer(ui,"Voz",rate,1);
            short[] block=new short[1024];byte[] bytes=new byte[2048];double[] scores=new double[256];
            mic.startRecording();
            if(mic.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING)throw new IOException("No se pudo iniciar el micrófono");
            if(backing)ui.runOnUiThread(()->{if(!stop)ui.e.play();});
            int count=0;long samples=0;
            while(!stop){
                int n=mic.read(block,0,block.length);if(n<=0)throw new IOException("Se interrumpió la entrada del micrófono");
                if(save){WaveFile.encode(block,n,bytes);file.write(bytes,n*2);}
                samples+=n;
                if(++count%4==1){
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
            final String text=result,failure=error;ui.runOnUiThread(()->{running=false;if(backing)ui.e.pause();if(ui.isFinishing())return;
                if(lesson!=null)lesson.finished(failure);
                meter.setText(text);if(dialog.isShowing()){exercise.setEnabled(true);stopButton.setEnabled(false);tune.setEnabled(true);rec.setEnabled(true);back.setEnabled(ui.e.prepared);}
                else if(save)ui.toast(text);
            });
        }
    }
}
