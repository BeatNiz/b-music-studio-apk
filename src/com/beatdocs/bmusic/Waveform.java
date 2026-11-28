package com.beatdocs.bmusic;

import android.app.*;
import android.graphics.*;
import android.view.*;
import android.widget.*;

/** Fixed-size peak overview and a bounded onset history for a conventional tempo estimate. */
final class Waveform {
    final short[] peaks=new short[2048];
    final float[] envelope=new float[6000]; // first two minutes, 50 measurements per second
    final int duration;
    long frames;
    int inWindow,windows,lastEnergy,windowPhase;
    long energy;
    Waveform(int duration){this.duration=Math.max(1,duration);}
    void accept(short[] pcm,int count,int channels,int rate){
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
                if(windows<envelope.length){energy+=value;
                    inWindow++;windowPhase+=50;if(windowPhase>=rate){windowPhase-=rate;int level=(int)(energy/inWindow);
                        envelope[windows++]=Math.max(0,level-lastEnergy);lastEnergy=level;energy=0;inWindow=0;}}
            }
            peaks[bin]=(short)Math.min(32767,peak);frames+=n;left+=n;
        }
    }
    int estimate(){
        if(windows<250)return 0;
        int lagBest=0;double best=.24;double[] correlation=new double[57];
        for(int lag=7;lag<=56;lag++){
            double cross=0,aa=0,bb=0,sa=0,sb=0;int count=windows-lag;
            for(int i=lag;i<windows;i++){double a=envelope[i],b=envelope[i-lag];
                cross+=a*b;aa+=a*a;bb+=b*b;sa+=a;sb+=b;}
            double corr=(cross-sa*sb/count)/Math.sqrt(Math.max(1,(aa-sa*sa/count)*(bb-sb*sb/count)));
            correlation[lag]=corr;
        }
        for(int lag=15;lag<=55;lag++){
            double subdivision=Math.max(correlation[lag/2],correlation[(lag+1)/2]);
            double score=correlation[lag]+.25*Math.max(0,subdivision);
            if(correlation[lag]>.24 && score>best){best=score;lagBest=lag;}
        }
        if(lagBest==0)return 0;
        // Repeated identical beats correlate at both the beat and the bar subdivision.
        // Prefer the shorter plausible period when the signal supports it equally.
        if(lagBest>=36){
            int half=correlation[lagBest/2]>=correlation[(lagBest+1)/2]?lagBest/2:(lagBest+1)/2;
            if(correlation[half]>=.86*correlation[lagBest])lagBest=half;
        }
        double l=correlation[lagBest-1],m=correlation[lagBest],r=correlation[lagBest+1];
        double adjustment=m>l&&m>r?.5*(l-r)/(l-2*m+r):0;
        return (int)Math.round(3000/(lagBest+adjustment));
    }
    int phase(int bpm){
        // Fold measured onsets over a beat and find the strongest 60 ms neighbourhood.
        final int bins=60;
        double period=60000.0/bpm;
        double[] weights=new double[bins];
        for(int i=0;i<windows;i++){
            int bin=(int)Math.round((i*20.0/period)*bins)%bins;
            weights[bin]+=envelope[i];
        }
        int best=0,radius=Math.max(1,(int)Math.round(30*bins/period));
        double maximum=-1;
        for(int i=0;i<bins;i++){
            double sum=0;
            for(int j=-radius;j<=radius;j++)sum+=weights[(i+j+bins)%bins]*(radius+1-Math.abs(j));
            if(sum>maximum){maximum=sum;best=i;}
        }
        return (int)Math.round(best*period/bins);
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
                for(;grid<=start+(long)span();grid+=beat*step)c.drawLine(x((long)grid),0,x((long)grid),mid/4,paint);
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
        ui.button(row,"Fijar A",()->{if(plot.at+250<=ui.e.b){ui.e.a=plot.at;ui.persist();plot.invalidate();}else ui.toast("A debe quedar antes de B");});
        ui.button(row,"Fijar B",()->{if(plot.at>=ui.e.a+250){ui.e.b=plot.at;ui.persist();plot.invalidate();}else ui.toast("Deja al menos 0,25 s entre A y B");});
        ui.button(panel,"Ajustar al pulso más cercano",()->{
            double beat=60000.0/ui.playback.beat.bpm;
            plot.at=(int)Math.max(0,Math.min(duration,Math.round(ui.playback.beat.anchor+Math.rint((plot.at-ui.playback.beat.anchor)/beat)*beat)));
            plot.center();
        });
        int bpm=estimate();
        if(bpm>0)ui.button(panel,"Usar pulso estimado · "+bpm+" BPM",()->{ui.playback.beat.setGrid(bpm,phase(bpm));ui.desk.update();ui.toast("Pulso guardado");});
        else panel.addView(ui.label("Sin estimación fiable de BPM",14,ui.skin.muted));
        ui.skin.dialog().lesson(Lesson.WAVE).setTitle("Forma de onda").setView(panel).setNegativeButton("Cerrar",null)
            .setPositiveButton("Ir a la posición",(d,i)->ui.e.seek(plot.at)).show();
    }
}
