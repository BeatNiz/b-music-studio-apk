package com.beatdocs.bmusic;

import android.media.MediaPlayer;
import android.widget.*;
import java.io.*;

final class TakeCompare {
    final Studio ui;
    StudioDialog listening;
    TakeCompare(Studio ui){this.ui=ui;}

    String section(){
        Engine e=ui.e;
        return "takes."+e.track.reference+"|"+e.a+"|"+e.b+"|"+e.speed+"|"+e.semitones+"|"+e.cents;
    }
    void remember(String key,File file,double level,int lead){
        android.content.SharedPreferences.Editor edit=ui.prefs.edit();
        edit.putString(key+".1",ui.prefs.getString(key+".2",""));
        edit.putFloat(key+".level1",ui.prefs.getFloat(key+".level2",0));
        edit.putInt(key+".lead1",ui.prefs.getInt(key+".lead2",0));
        edit.putString(key+".2",file.getName()).putFloat(key+".level2",(float)level).putInt(key+".lead2",lead).apply();
    }
    private File take(String key,int n){
        String name=ui.prefs.getString(key+"."+n,"");
        return name.startsWith("Voz-") && name.equals(new File(name).getName())?new File(Track.root(),name):null;
    }
    void show(){
        Engine e=ui.e;
        if(!e.prepared||ui.vocal.running)return;
        String key=section();
        LinearLayout box=ui.box(1);ui.pad(box,12);
        box.addView(ui.label("Tramo "+Studio.time(e.a)+" – "+Studio.time(e.b)+" · "+e.speed+" %",18,ui.skin.text));
        File first=take(key,1),second=take(key,2);
        boolean pair=first!=null && first.isFile() && second!=null && second.isFile();
        box.addView(ui.label(pair?"Alterna entre las dos últimas tomas de este tramo.":"Graba dos veces este tramo con audífonos. Cada toma comienza en A y se detiene al terminar el tramo.",16,ui.skin.muted));
        StudioDialog dialog=ui.skin.dialog().setTitle("Comparar mis tomas").setView(box).setNegativeButton("Cerrar",null).create();
        ui.button(box,"Grabar toma del tramo",()->{dialog.dismiss();ui.vocal.recordSection(key);});
        ui.button(box,"Comparar las dos tomas",()->{dialog.dismiss();listen(key,first,second);}).setEnabled(pair);
        dialog.show();
    }
    void close(){if(listening!=null)listening.dismiss();}
    void listen(String key,File first,File second){
        ui.e.pause();
        MediaPlayer[] players=new MediaPlayer[2];int[] lead=new int[2];
        try{
            for(int i=0;i<2;i++){
                players[i]=new MediaPlayer();players[i].setDataSource((i==0?first:second).getPath());players[i].prepare();
                lead[i]=ui.prefs.getInt(key+".lead"+(i+1),0);
            }
            float a=ui.prefs.getFloat(key+".level1",0),b=ui.prefs.getFloat(key+".level2",0);
            if(Math.min(a,b)>0){players[0].setVolume(Math.min(1,b/a),Math.min(1,b/a));players[1].setVolume(Math.min(1,a/b),Math.min(1,a/b));}
            int end=Math.min(players[0].getDuration()-lead[0],players[1].getDuration()-lead[1]);
            if(end<100)throw new IOException();
            LinearLayout box=ui.box(1);ui.pad(box,12);
            TextView label=ui.label("Elige una toma para escucharla.",16,ui.skin.text);box.addView(label);
            int[] active={-1};boolean[] play={false};int[] cursor={0};
            Runnable pause=()->{if(active[0]>=0){MediaPlayer m=players[active[0]];if(m.isPlaying()){cursor[0]=Math.max(0,m.getCurrentPosition()-lead[active[0]]);m.pause();}}play[0]=false;};
            android.os.Handler clock=new android.os.Handler();
            Runnable stopAtEnd=new Runnable(){public void run(){
                if(active[0]>=0 && players[active[0]].isPlaying() && players[active[0]].getCurrentPosition()-lead[active[0]]>=end){
                    pause.run();cursor[0]=0;label.setText("Fin del tramo");
                }clock.postDelayed(this,50);
            }};
            for(int i=0;i<2;i++){
                final int n=i;
                players[i].setOnCompletionListener(m->{if(active[0]==n){play[0]=false;cursor[0]=0;label.setText("Fin del tramo");}});
                players[i].setOnSeekCompleteListener(m->{if(active[0]==n && play[0])m.start();});
                ui.button(box,"Toma "+(i+1),()->{
                    pause.run();active[0]=n;play[0]=true;
                    if(cursor[0]>=end)cursor[0]=0;
                    players[n].seekTo(cursor[0]+lead[n],MediaPlayer.SEEK_CLOSEST);
                    label.setText("Escuchando la toma "+(n+1));
                });
            }
            ui.button(box,"Pausar",()->{pause.run();label.setText("En pausa");});
            ui.button(box,"Volver al inicio",()->{pause.run();cursor[0]=0;label.setText("Elige una toma para empezar de nuevo.");});
            listening=ui.skin.dialog().setTitle("Escuchar el mismo pasaje").setView(box).setNegativeButton("Cerrar",null).create();
            listening.setOnDismissListener(d->{clock.removeCallbacks(stopAtEnd);for(MediaPlayer m:players)m.release();listening=null;});
            listening.show();clock.post(stopAtEnd);
        }catch(Exception ex){for(MediaPlayer m:players)if(m!=null)m.release();ui.toast("No se pudieron abrir las dos tomas de este tramo.");}
    }
}
