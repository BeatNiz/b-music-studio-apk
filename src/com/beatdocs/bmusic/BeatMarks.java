package com.beatdocs.bmusic;

import android.widget.*;
import java.util.Locale;

/** Quarter notes are always expressed in source time, independently of playback speed. */
final class BeatMarks {
    static int beatAt(SongMetronome beat,int ms,int direction,int duration){
        if(!beat.known)return -1;
        int result;
        if(beat.map!=null){
            int[] times=beat.map.times;
            int i=beat.map.firstAt(ms,1);
            if(direction<0)i--;
            else if(direction>0 && i<times.length && times[i]==ms)i++;
            else if(direction==0 && i>0 && (i==times.length || ms-times[i-1]<=times[i]-ms))i--;
            if(i<0||i>=times.length)return -1;
            result=times[i];
            if(direction==0 && Math.abs(result-ms)>Math.max(250,45000/beat.bpm))return -1;
        }else{
            double step=60000.0/beat.bpm;
            long index=Math.round((ms-beat.anchor)/step);
            result=(int)Math.round(beat.anchor+index*step);
            if(direction<0 && result>=ms)index--;
            if(direction>0 && result<=ms)index++;
            result=(int)Math.round(beat.anchor+index*step);
        }
        return result>=0&&result<=duration?result:-1;
    }
    static boolean mark(Studio ui,boolean start,int at){
        Engine e=ui.e;
        if(ui.prefs.getBoolean("snap."+e.track.reference,false)){
            at=beatAt(ui.playback.beat,at,0,e.duration());
            if(at<0){ui.toast("No hay una negra cercana. Puedes marcar este punto en modo libre.");return false;}
        }
        if(start?at+250>e.b:at<e.a+250){ui.toast("Deja al menos 0,25 s entre A y B.");return false;}
        if(start)e.a=at;else e.b=at;
        ui.persist();return true;
    }
    static String time(int ms){return String.format(Locale.ROOT,"%02d:%02d.%03d",ms/60000,ms/1000%60,ms%1000);}
    static void show(Studio ui){
        Engine e=ui.e;Track owner=e.track;
        int[] points={e.a,e.b};
        LinearLayout panel=ui.box(1);ui.pad(panel,12);
        CheckBox snap=new CheckBox(ui.skin.context);snap.setText("Ajustar nuevas marcas a negras");panel.addView(snap);
        snap.setChecked(ui.prefs.getBoolean("snap."+owner.reference,false));
        SongMetronome grid=ui.playback.beat;
        if(!grid.known)panel.addView(ui.label("Detecta el pulso para alinear el tramo.",16,ui.skin.text));
        TextView[] labels=new TextView[2];
        for(int i=0;i<2;i++){
            final int k=i;labels[i]=ui.label("",17,ui.skin.text);panel.addView(labels[i]);
            LinearLayout row=ui.box(0);panel.addView(row);
            for(int dir=-1;dir<=1;dir++){
                final int shift=dir;
                ui.button(row,dir<0?"−1 negra":dir>0?"+1 negra":"Más cercana",()->{
                    int pos=beatAt(grid,points[k],shift,e.duration());
                    if(pos<0){ui.toast("No hay una negra disponible en esa dirección.");return;}
                    points[k]=pos;labels[k].setText((k==0?"Inicio A   ":"Fin B   ")+time(pos));
                }).setEnabled(grid.known);
            }
            labels[k].setText((k==0?"Inicio A   ":"Fin B   ")+time(points[k]));
        }
        StudioDialog.Builder dialog=ui.skin.dialog().setTitle("Ajustar A y B a las negras").setView(panel)
            .setNegativeButton("Cancelar",null).setPositiveButton("Aplicar",(d,n)->{
                if(e.track!=owner)return;
                if(snap.isChecked()&&!grid.known){ui.toast("Detecta primero el pulso de la canción.");return;}
                if(points[1]-points[0]<250){ui.toast("A debe preceder a B por al menos 0,25 s.");return;}
                e.a=points[0];e.b=points[1];ui.prefs.edit().putBoolean("snap."+owner.reference,snap.isChecked()).apply();ui.persist();
            });
        if(!grid.known)dialog.setNeutralButton("Detectar negras",(d,n)->ui.practice.detect(owner,false,()->{if(grid.known)show(ui);},true));
        dialog.show();
    }
}
