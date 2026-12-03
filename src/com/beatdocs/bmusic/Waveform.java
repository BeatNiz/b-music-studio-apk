package com.beatdocs.bmusic;

import android.app.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;

/** Fixed-size peak overview and a bounded onset history for a conventional tempo estimate. */
final class Waveform {
    final short[] peaks=new short[2048];
    final TempoDetector tracker=new TempoDetector();
    final int duration;
    long frames;
    Waveform(int duration){this.duration=Math.max(1,duration);}
    void accept(short[] pcm,int count,int channels,int rate){
        tracker.accept(pcm,count,channels,rate);
        long total=Math.max(1,(long)duration*rate/1000);
        int left=0;
        while(left<count){
            int bin=(int)Math.min(peaks.length-1,frames*peaks.length/total);
            int n=(int)Math.min(count-left,Math.max(1,(bin+1L)*total/peaks.length-frames));
            if(bin==peaks.length-1)n=count-left;
            int peak=peaks[bin];
            for(int i=0;i<n;i++){
                int off=(i+left)*channels;
                int value=Math.abs((int)pcm[off]);
                if(channels==2)value=Math.max(value,Math.abs((int)pcm[off+1]));
                peak=Math.max(peak,value);

            }
            peaks[bin]=(short)Math.min(32767,peak);frames+=n;left+=n;
        }
    }
    void show(Studio ui){
        LinearLayout panel=ui.box(1);ui.pad(panel,10);
        TextView position=ui.label("",16,ui.skin.text);panel.addView(position);
        class Plot extends View{
            int zoom=1,at=ui.e.pos(),start=0;
            Paint paint=new Paint();Plot(){super(ui);}
            int span(){return Math.max(1,duration/zoom);}
            void center(){start=Math.max(0,Math.min(duration-span(),at-span()/2));refresh();}
            void refresh(){position.setText(Studio.time(at)+" · "+at+" ms    ×"+zoom);invalidate();}
            float x(long ms){return (ms-start)*(float)getWidth()/span();}
            protected void onDraw(Canvas c){
                int w=getWidth(),mid=getHeight()/2;c.drawColor(Skin.HERO);paint.setColor(0xfff4ce87);
                for(int x=0;x<w;x++){int lo=(int)((start+x*(long)span()/w)*peaks.length/duration);
                    int hi=(int)((start+(x+1L)*span()/w)*peaks.length/duration);
                    int amp=0;for(int j=Math.min(peaks.length-1,lo);j<=Math.min(peaks.length-1,hi);j++)amp=Math.max(amp,peaks[j]);
                    float extent=Math.max(1,amp*mid/32768f);c.drawLine(x,mid-extent,x,mid+extent,paint);}
                double beat=60000.0/ui.playback.beat.bpm;
                double grid=ui.playback.beat.anchor+Math.ceil((start-ui.playback.beat.anchor)/beat)*beat;
                paint.setColor(0xffa9a198);
                int step=Math.max(1,(int)Math.ceil(6*span()/Math.max(1,w)/beat));
                PulseMap map=ui.playback.beat.map;
                if(map!=null){
                    float previous=-10;
                    for(int i=map.firstAt(start,1);i<map.times.length && map.times[i]<=start+(long)span();i++){
                        float atX=x(map.times[i]);
                        if(atX-previous>=4){c.drawLine(atX,0,atX,mid/4,paint);previous=atX;}
                    }
                }else for(;grid<=start+(long)span();grid+=beat*step)c.drawLine(x((long)grid),0,x((long)grid),mid/4,paint);
                paint.setColor(Skin.GOLD);c.drawLine(x(ui.e.a),0,x(ui.e.a),2*mid,paint);c.drawLine(x(ui.e.b),0,x(ui.e.b),2*mid,paint);
                paint.setColor(Skin.PAPER);c.drawLine(x(at),0,x(at),2*mid,paint);
            }
            public boolean onTouchEvent(MotionEvent event){if(event.getAction()==MotionEvent.ACTION_DOWN || event.getAction()==MotionEvent.ACTION_MOVE || event.getAction()==MotionEvent.ACTION_UP){
                at=Math.max(0,Math.min(duration,start+Math.round(event.getX()*span()/Math.max(1,getWidth()))));refresh();return true;}return false;}
        }
        Plot plot=new Plot();panel.addView(plot,new LinearLayout.LayoutParams(-1,ui.dp(140)));plot.center();
        LinearLayout row=ui.box(0);panel.addView(row);
        ui.button(row,"− zoom",()->{plot.zoom=Math.max(1,plot.zoom/2);plot.center();});
        ui.button(row,"+ zoom",()->{plot.zoom=Math.min(64,plot.zoom*2);plot.center();});
        ui.button(row,"Fijar A",()->{if(BeatMarks.mark(ui,true,plot.at))plot.invalidate();});
        ui.button(row,"Fijar B",()->{if(BeatMarks.mark(ui,false,plot.at))plot.invalidate();});
        ui.button(panel,"Ajustar al pulso más cercano",()->{
            double beat=60000.0/ui.playback.beat.bpm;
            PulseMap map=ui.playback.beat.map;
            if(map!=null){
                int i=Math.min(map.times.length-1,map.firstAt(plot.at,1));
                if(i>0 && plot.at-map.times[i-1]<Math.abs(map.times[i]-plot.at))i--;
                plot.at=map.times[i];
            }else plot.at=(int)Math.max(0,Math.min(duration,Math.round(ui.playback.beat.anchor+Math.rint((plot.at-ui.playback.beat.anchor)/beat)*beat)));
            plot.center();
        });
        TempoDetector.Grid grid=tracker.result;
        if(grid!=null)ui.button(panel,"Usar pulso estimado · "+grid.bpm+" BPM",()->{ui.playback.beat.setGrid(grid.bpm,grid.origin);ui.desk.update();ui.toast("Pulso guardado");});
        else panel.addView(ui.label(ui.playback.beat.map==null?"Sin estimación fiable de BPM":"Mostrando las negras guardadas de esta canción",14,ui.skin.muted));
        ui.skin.dialog().lesson(Lesson.WAVE).setTitle("Forma de onda").setView(panel).setNegativeButton("Cerrar",null)
            .setPositiveButton("Ir a la posición",(d,i)->ui.e.seek(plot.at)).show();
    }
}
