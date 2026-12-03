package com.beatdocs.bmusic;

import android.app.*;
import android.media.*;
import android.os.*;
import android.util.Log;
import android.widget.*;
import java.io.*;

/** Two aligned WAV stems, one stereo clock and one bounded block per input. */
final class Mixer implements AudioManager.OnAudioFocusChangeListener {
    final Studio ui;
    final Track[] stems=new Track[2];
    final Button[] select=new Button[2];
    final int[] volume=new int[2], pan=new int[2];
    final boolean[] muted=new boolean[2], solo=new boolean[2];
    volatile int gains;
    volatile boolean stopped=true;
    boolean busy;
    Button preview,export;
    StudioDialog dialog;
    TextView state;
    Mixer(Studio studio){ui=studio;}

    void show(){
        ui.e.pause();
        LinearLayout panel=ui.box(1);ui.pad(panel,12);
        panel.addView(ui.label("Elige las pistas que quieres escuchar juntas. Usa archivos WAV de 16 bits que empiecen en el mismo punto.",15,ui.skin.muted));
        StudioPanel channels=new StudioPanel(ui);panel.addView(channels);
        for(int i=0;i<2;i++){
            final int lane=i;
            resolveSelection(i);
            volume[i]=ui.prefs.getInt("vol"+i,50);pan[i]=ui.prefs.getInt("pan"+i,0);
            muted[i]=ui.prefs.getBoolean("mute"+i,false);solo[i]=ui.prefs.getBoolean("solo"+i,false);
            LinearLayout lanePanel=channels.section(i==0?channels.left:channels.right,"Pista "+(i+1),R.drawable.ic_wave);
            select[i]=channels.action(lanePanel,caption(i),()->choose(lane));
            select[i].setMaxLines(2);select[i].setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout row=ui.box(0);lanePanel.addView(row);
            CheckBox mute=new CheckBox(ui.skin.context),alone=new CheckBox(ui.skin.context);row.addView(mute,new LinearLayout.LayoutParams(0,-2,1));row.addView(alone,new LinearLayout.LayoutParams(0,-2,1));
            mute.setMinimumHeight(ui.dp(48));alone.setMinimumHeight(ui.dp(48));
            mute.setText("Silencio");alone.setText("Solo");mute.setChecked(muted[i]);alone.setChecked(solo[i]);
            mute.setOnCheckedChangeListener((v,on)->{muted[lane]=on;update();});
            alone.setOnCheckedChangeListener((v,on)->{solo[lane]=on;update();});
            slider(lanePanel,"Volumen",100,volume[i],value->{volume[lane]=value;update();},false);
            SeekBar balance=slider(lanePanel,"Balance",200,pan[i]+100,value->{pan[lane]=value-100;update();},true);
            channels.action(lanePanel,"Centrar balance",()->balance.setProgress(100));
        }
        update();state=ui.label("",15,ui.skin.accent);panel.addView(state);
        LinearLayout actions=ui.box(0);panel.addView(actions);
        preview=ui.button(actions,"Escuchar mezcla",()->{if(busy)stop();else start(false);});
        ui.skin.button(preview,Skin.GOLD,0,Skin.INK,24);ui.skin.icon(preview,R.drawable.ic_play);
        export=ui.button(actions,"Exportar WAV",()->start(true));
        ScrollView scroll=new ScrollView(ui);scroll.addView(panel);
        dialog=ui.skin.dialog().workspace(R.drawable.ic_mix).lesson(Lesson.MIX).setTitle("Mezclador de dos pistas").setView(scroll).setNegativeButton("Cerrar",null).create();
        dialog.setOnDismissListener(d->{stop();});dialog.show();
    }
    void libraryChanged(){
        for(int i=0;i<stems.length;i++){
            resolveSelection(i);
            if(dialog!=null && dialog.isShowing())select[i].setText(caption(i));
        }
    }
    private void resolveSelection(int lane){
        String pref="stem"+lane,id=ui.prefs.getString(pref,"");
        Track t=ui.playback.byReference.get(id);stems[lane]=t;
        if(t!=null && !id.equals(t.reference))ui.prefs.edit().putString(pref,t.reference).apply();
    }
    private boolean unavailable(int i){return stems[i]==null && !ui.prefs.getString("stem"+i,"").isEmpty();}
    String caption(int i){
        String label=stems[i]!=null?stems[i].title:unavailable(i)?"Pista no disponible":"Elegir archivo";
        return label;
    }
    private String level(String label,int value,boolean balance){
        if(!balance)return label+" · "+value+" %";
        return value==100?"Balance · Centro":(value<100?"Izq. ":"Der. ")+Math.abs(value-100)+" %";
    }
    interface Change{void set(int value);}
    SeekBar slider(LinearLayout panel,String name,int max,int initial,Change action,boolean centered){
        LinearLayout row=ui.box(0);row.setGravity(android.view.Gravity.CENTER_VERTICAL);panel.addView(row);
        TextView text=ui.label(level(name,initial,centered),14,ui.skin.text);
        row.addView(text,new LinearLayout.LayoutParams(ui.dp(124),-2));
        StudioSlider s=new StudioSlider(ui,false);s.setContentDescription(name);s.setMax(max);s.setProgress(initial);
        if(centered)s.setNeutral(max/2);
        row.addView(s,new LinearLayout.LayoutParams(0,ui.dp(48),1));
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int value,boolean user){text.setText(level(name,value,centered));action.set(value);}
            public void onStartTrackingTouch(SeekBar s){} public void onStopTrackingTouch(SeekBar s){}
        });return s;
    }
    void choose(int lane){
        java.util.ArrayList<Track> files=new java.util.ArrayList<Track>();
        for(Track t:ui.tracks)if(t.uri==null || t.mime.contains("wav") || t.title.toLowerCase(java.util.Locale.ROOT).endsWith(".wav"))files.add(t);
        String[] names=new String[files.size()+1];names[0]="Vacía";
        for(int i=1;i<names.length;i++)names[i]=files.get(i-1).title;
        ui.skin.dialog().setTitle("Pista "+(lane+1)+" · elige un WAV").setItems(names,(d,i)->{
            stems[lane]=i==0?null:files.get(i-1);
            ui.prefs.edit().putString("stem"+lane,stems[lane]==null?"":stems[lane].reference).apply();
            select[lane].setText(caption(lane));
        }).show();
    }
    void update(){
        int packed=0;
        android.content.SharedPreferences.Editor prefs=ui.prefs.edit();
        for(int i=0;i<2;i++){
            boolean active=!muted[i] && (!(solo[0]||solo[1]) || solo[i]);
            int level=active?volume[i]:0;
            int left=level*(100-Math.max(0,pan[i]))/100;
            int right=level*(100+Math.min(0,pan[i]))/100;
            packed|=(left|(right<<8))<<(16*i);
            prefs.putInt("vol"+i,volume[i]).putInt("pan"+i,pan[i]).putBoolean("mute"+i,muted[i])
                    .putBoolean("solo"+i,solo[i]);
        }
        gains=packed;prefs.apply();
    }
    void stop(){stopped=true;}
    public void onAudioFocusChange(int change){if(change<0)stop();}
    void start(boolean render){
        if(busy)return;
        if(unavailable(0)||unavailable(1)){state.setText("Una pista no está disponible. Reconéctala o elige Vacía en ese canal.");return;}
        if(stems[0]==null && stems[1]==null){state.setText("Elige al menos una pista WAV.");return;}
        final Track[] input=stems.clone();
        if(render)Edition.choose(ui,input,edition->startMix(input,true,edition));else startMix(input,false,null);
    }
    private void startMix(Track[] input,boolean render,Edition edition){
        if(busy)return;
        if(!render && ui.e.audio.requestAudioFocus(this,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED)return;
        final int exportGains=gains;stopped=false;busy=true;
        for(Button b:select)b.setEnabled(false);
        preview.setText("Detener");ui.skin.icon(preview,R.drawable.ic_stop);export.setEnabled(false);state.setText(render?"Guardando WAV…":"Reproduciendo");
        TempoStream.worker.execute(()->mix(input,render,exportGains,edition));
    }

    static int sample(byte[] data,int frame,int channel,int channels){
        int i=2*(frame*channels+(channels==1?0:channel));
        return (data[i]&255)|(data[i+1]<<8);
    }
    void mix(Track[] input,boolean render,int exportGains,Edition edition){
        final int block=1024; int rate=0,empty=0;long submitted=0;boolean playing=false,depleted=false;
        WaveFile.Reader[] wav=new WaveFile.Reader[2];
        WaveFile.Writer file=null;AudioTrack out=null;
        String message="Detenido";
        try{
            android.os.Process.setThreadPriority(render?android.os.Process.THREAD_PRIORITY_BACKGROUND:android.os.Process.THREAD_PRIORITY_AUDIO);
            for(int i=0;i<2;i++)if(input[i]!=null){
                wav[i]=new WaveFile.Reader(WaveFile.open(ui,input[i]));
                rate=Math.max(rate,wav[i].rate);
            }
            MixInput[] lanes=new MixInput[2];
            for(int i=0;i<2;i++)if(wav[i]!=null)lanes[i]=new MixInput(wav[i],rate);
            byte[][] data={new byte[block*4],new byte[block*4]};
            short[] output=new short[block*2];byte[] bytes=new byte[block*4];
            if(render)file=new WaveFile.Writer(ui,"Mezcla",rate,2,edition==null?null:ui.files.exportStage());
            else{
                int buffer=Math.max(Math.max(16384,rate),AudioTrack.getMinBufferSize(rate,AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_16BIT));
                buffer=(buffer+3)&~3;
                out=new AudioTrack(AudioManager.STREAM_MUSIC,rate,AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_16BIT,buffer,AudioTrack.MODE_STREAM);
                if(out.getState()!=AudioTrack.STATE_INITIALIZED)throw new IOException("Salida de audio no disponible");
            }
            WorkPacer pacer=render?new WorkPacer():null;
            while(!stopped){
                if(pacer!=null)pacer.yieldIfNeeded();
                int a=lanes[0]==null?0:lanes[0].read(data[0],block),b=lanes[1]==null?0:lanes[1].read(data[1],block);
                int length=Math.max(a,b);if(length==0)break;
                int packed=render?exportGains:gains;
                int aL=packed&255,aR=(packed>>>8)&255,bL=(packed>>>16)&255,bR=packed>>>24;
                for(int i=0;i<length;i++){
                    int l=0,r=0;
                    if(i<a){l=sample(data[0],i,0,wav[0].channels)*aL;r=sample(data[0],i,1,wav[0].channels)*aR;}
                    if(i<b){l+=sample(data[1],i,0,wav[1].channels)*bL;r+=sample(data[1],i,1,wav[1].channels)*bR;}
                    output[2*i]=(short)Math.max(-32768,Math.min(32767,l/100));
                    output[2*i+1]=(short)Math.max(-32768,Math.min(32767,r/100));
                }
                if(render){WaveFile.encode(output,length*2,bytes);file.write(bytes,length*4);}
                else{
                    if(playing){boolean now=(out.getPlaybackHeadPosition()&0xffffffffL)>=submitted;if(now&&!depleted)empty++;depleted=now;}
                    if(!playing && submitted>=2048){out.play();playing=true;}
                    for(int pos=0;pos<2*length;){
                        int n=out.write(output,pos,2*length-pos);if(n<=0)throw new IOException("Salida interrumpida");pos+=n;
                    }
                }
                submitted+=length;
            }
            if(!stopped && render){file.finish();if(edition!=null){final java.io.File stage=file.target;ui.runOnUiThread(()->{if(ui.isFinishing()||ui.isDestroyed())stage.delete();else ui.files.saveEdition(stage,edition.track.title+" - mezcla.wav",edition.track.reference,edition,"Modificadas");});message="Mezcla preparada";}else {Track source=input[0]!=null?input[0]:input[1];if(source!=null)Versions.saved(ui,source.reference,file.target);message="Guardado en "+file.target;}}
            if(!stopped && !render){
                if(!playing){out.play();playing=true;}
                while(!stopped && (out.getPlaybackHeadPosition()&0xffffffffL)<submitted)Thread.sleep(15);
                if(!stopped)message="Fin de la mezcla";
            }
        }catch(Exception ex){message=ex.getMessage();}
        finally{
            if(out!=null){if(playing)out.pause();out.release();}
            if(!render)ui.e.audio.abandonAudioFocus(this);
            if(file!=null)try{file.close();}catch(IOException ignore){}
            for(WaveFile.Reader r:wav)if(r!=null)try{r.close();}catch(IOException ignore){}
            Log.i("BMusic","mixer render="+render+" frames="+submitted+" hz="+rate+" emptyEvents="+empty);
            final String result=message;
            ui.runOnUiThread(()->{busy=false;stopped=true;if(ui.isFinishing())return;
                state.setText(result);preview.setText("Escuchar mezcla");ui.skin.icon(preview,R.drawable.ic_play);export.setEnabled(true);
                for(Button b:select)b.setEnabled(true);
            });
        }
    }
}
