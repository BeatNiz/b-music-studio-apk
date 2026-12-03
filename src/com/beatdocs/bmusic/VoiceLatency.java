package com.beatdocs.bmusic;

import android.media.*;
import android.os.SystemClock;
import android.widget.*;
import java.io.IOException;
import java.util.Arrays;

final class VoiceLatency {
    static final int RATE=16000;
    static final int[] PULSES={6400,25280,43360,62880};
    static final class Route {
        final String name,key;
        Route(AudioDeviceInfo d)throws IOException{
            if(d==null)throw new IOException("Android no indicó la salida multimedia.");
            name=d.getProductName().toString();
            key="voice.latency."+d.getType()+"."+d.getAddress()+"."+name;
        }
    }
    static final class Reading {
        final Route route;final int ms;Reading(Route route,int ms){this.route=route;this.ms=ms;}
    }
    final Studio ui;volatile int generation;
    VoiceLatency(Studio ui){this.ui=ui;}
    void cancel(){generation++;}
    static AudioTrack output(short[] pcm)throws IOException{
        AudioTrack t=new AudioTrack(AudioManager.STREAM_MUSIC,RATE,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT,pcm.length*2,AudioTrack.MODE_STATIC);
        if(t.write(pcm,0,pcm.length)!=pcm.length){t.release();throw new IOException("No se pudo preparar la salida de prueba.");}return t;
    }
    static Route current()throws IOException{
        AudioTrack probe=output(new short[RATE/2]);
        try{probe.play();for(int i=0;i<20&&probe.getRoutedDevice()==null;i++)SystemClock.sleep(10);
            return new Route(probe.getRoutedDevice());}finally{probe.release();}
    }
    static short[] chirp(){
        short[] s=new short[1280];double phase=0;
        for(int i=0;i<s.length;i++){
            double f=850+2350.0*i/s.length;phase+=2*Math.PI*f/RATE;
            s[i]=(short)(12000*Math.sin(phase)*Math.pow(Math.sin(Math.PI*i/s.length),2));
        }return s;
    }
    static int estimate(short[] mic,short[] ref,int launch)throws IOException{
        int size=1;while(size<mic.length+ref.length)size*=2;
        float[] r=new float[size],i=new float[size],k=new float[size],j=new float[size];
        double[] sum=new double[mic.length+1];double energy=0;
        for(int n=0;n<mic.length;n++){r[n]=mic[n]/32768f;sum[n+1]=sum[n]+r[n]*r[n];}
        for(int n=0;n<ref.length;n++){k[ref.length-1-n]=ref[n]/32768f;energy+=k[ref.length-1-n]*k[ref.length-1-n];}
        RadixFft fft=new RadixFft(size);fft.transform(r,i,false);fft.transform(k,j,false);
        for(int n=0;n<size;n++){float re=r[n]*k[n]-i[n]*j[n];i[n]=r[n]*j[n]+i[n]*k[n];r[n]=re;}
        fft.transform(r,i,true);int[] lags=new int[PULSES.length];int valid=0;
        for(int pulse:PULSES){
            int target=pulse+launch*RATE/1000;double best=0;int peak=0;
            for(int n=Math.max(0,target-RATE/4);n<=Math.min(mic.length-ref.length,target+RATE*3/4);n++){
                double score=Math.abs(r[n+ref.length-1])/size/Math.sqrt(Math.max(1e-12,(sum[n+ref.length]-sum[n])*energy));
                if(score>best){best=score;peak=n;}
            }
            if(best>=.12)lags[valid++]=Math.round((peak-target)*1000f/RATE);
        }
        Arrays.sort(lags,0,valid);
        for(int n=0;n+2<valid;n++)if(lags[n+2]-lags[n]<=18)return lags[n+1];
        throw new IOException("No se distinguieron tres pulsos coincidentes. Acerca la tablet a la bocina y comprueba el volumen.");
    }
    Reading measure(int token)throws Exception{
        short[] ref=chirp(),sequence=new short[RATE*5],mic=new short[RATE*5];
        for(int t:PULSES)System.arraycopy(ref,0,sequence,t,ref.length);
        AudioTrack out=output(sequence);AudioRecord input=null;
        try{
            input=new AudioRecord(MediaRecorder.AudioSource.MIC,RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,Math.max(8192,AudioRecord.getMinBufferSize(RATE,16,2)));
            input.startRecording();long start=SystemClock.elapsedRealtime();int launch=(int)(SystemClock.elapsedRealtime()-start);out.play();
            Route route=null;
            for(int n=0;n<mic.length;){
                if(token!=generation)throw new IOException("Calibración cancelada.");
                int read=input.read(mic,n,Math.min(512,mic.length-n));if(read<=0)throw new IOException("Se interrumpió el micrófono.");n+=read;
                AudioDeviceInfo d=out.getRoutedDevice();if(d!=null){
                    Route here=new Route(d);if(route!=null&&!here.key.equals(route.key))throw new IOException("Cambió la salida. Repite la medición.");route=here;
                }
            }
            if(route==null)throw new IOException("No se pudo identificar la salida.");
            return new Reading(route,estimate(mic,ref,launch));
        }finally{if(input!=null)input.release();out.release();}
    }
    void show(){
        if(ui.vocal.running){ui.toast("Termina primero la grabación.");return;}
        final int token=++generation;
        new Thread(()->{try{Route route=current();ui.runOnUiThread(()->{if(token==generation&&ui.visible)settings(route);});}
            catch(Exception ex){ui.runOnUiThread(()->{if(token==generation)ui.toast(ex.getMessage());});}},"Salida de voz").start();
    }
    void settings(Route route){
        LinearLayout box=ui.box(1);ui.pad(box,12);int[] value={ui.prefs.getInt(route.key,0)};
        box.addView(ui.label("Salida · "+route.name,18,ui.skin.text));TextView amount=ui.label("",17,ui.skin.text);box.addView(amount);
        Runnable display=()->amount.setText("Compensación de las próximas tomas · "+value[0]+" ms");display.run();
        box.addView(ui.label("Para medir, acerca el micrófono de la tablet a la bocina. Sonarán cuatro pulsos. Para afinar el resultado después de escuchar una toma, ajusta en pasos de 10 ms.",15,ui.skin.muted));
        LinearLayout row=ui.box(0);box.addView(row);
        ui.button(row,"−10 ms",()->{value[0]=Math.max(-250,value[0]-10);display.run();});ui.button(row,"+10 ms",()->{value[0]=Math.min(750,value[0]+10);display.run();});
        StudioDialog dialog=ui.skin.dialog().setTitle("Calibrar tomas de voz").setView(box).setNegativeButton("Cancelar",null)
            .setPositiveButton("Guardar",(d,n)->ui.prefs.edit().putInt(route.key,value[0]).apply()).create();
        ui.button(box,"Medir con el micrófono",()->{dialog.dismiss();if(ui.permitted("android.permission.RECORD_AUDIO",this::runMeasurement))runMeasurement();});dialog.show();
    }
    void runMeasurement(){
        if(ui.vocal.running)return;ui.e.pause();final int token=++generation;
        StudioDialog wait=ui.skin.dialog().setTitle("Midiendo la salida de audio").setMessage("Escucha los cuatro pulsos…").setNegativeButton("Cancelar",(d,n)->cancel()).create();
        wait.setOnCancelListener(d->cancel());wait.show();
        new Thread(()->{try{Reading result=measure(token);ui.runOnUiThread(()->{wait.dismiss();if(token!=generation||!ui.visible)return;
                ui.prefs.edit().putInt(result.route.key,result.ms).apply();settings(result.route);});}
            catch(Exception ex){ui.runOnUiThread(()->{wait.dismiss();if(token==generation&&ui.visible)ui.toast(ex.getMessage());});}},"Calibrar voz").start();
    }
}
