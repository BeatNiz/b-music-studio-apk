package com.beatdocs.bmusic;

import android.media.audiofx.Equalizer;
import java.util.ArrayList;
import org.json.JSONArray;
import org.json.JSONException;

/** Immutable snapshot of the listening EQ. No AudioEffect handle crosses to the export worker. */
final class ExportEqualizer {
    private final double[] hz, db;
    final boolean flat;

    private ExportEqualizer(double[] hz, double[] db) {
        this.hz=hz; this.db=db;
        boolean zero=true;
        for(double gain:db) if(gain!=0) zero=false;
        flat=zero;
    }

    static ExportEqualizer capture(Equalizer effect) {
        if(effect==null) return null;
        try {
            int n=effect.getNumberOfBands();
            if(n<=0) return null;
            double[] hz=new double[n], db=new double[n];
            for(short i=0;i<n;i++){
                hz[i]=effect.getCenterFreq(i)/1000.0;
                if(hz[i]<=0 || (i>0 && hz[i]<=hz[i-1])) return null;
                db[i]=effect.getBandLevel(i)/100.0;
            }
            return new ExportEqualizer(hz,db);
        } catch(RuntimeException unavailable) {return null;}
    }

    // Store the native integer units so a round trip on the same output is exact.
    String serialize(){
        JSONArray pairs=new JSONArray();
        for(int i=0;i<hz.length;i++){
            pairs.put((int)Math.round(hz[i]*1000));
            pairs.put((int)Math.round(db[i]*100));
        }
        return pairs.toString();
    }
    static ExportEqualizer deserialize(String stored){
        if(stored==null)return null;
        try{
            JSONArray pairs=new JSONArray(stored);int n=pairs.length()/2;
            if(n==0 || pairs.length()%2!=0)return null;
            double[] hz=new double[n],db=new double[n];
            for(int i=0;i<n;i++){
                hz[i]=pairs.getInt(2*i)/1000.0;db[i]=pairs.getInt(2*i+1)/100.0;
                if(hz[i]<=0 || (i>0 && hz[i]<=hz[i-1]))return null;
            }
            return new ExportEqualizer(hz,db);
        }catch(JSONException invalid){return null;}
    }
    void applyTo(Equalizer fx){
        short[] range=fx.getBandLevelRange();
        for(short i=0;i<fx.getNumberOfBands();i++){
            double center=fx.getCenterFreq(i)/1000.0;
            int hi=java.util.Arrays.binarySearch(hz,center);
            double gain;
            if(hi>=0)gain=db[hi];
            else{
                hi=-hi-1;
                if(hi==0)gain=db[0];
                else if(hi==hz.length)gain=db[hi-1];
                else{
                    double weight=Math.log(center/hz[hi-1])/Math.log(hz[hi]/hz[hi-1]);
                    gain=db[hi-1]+weight*(db[hi]-db[hi-1]);
                }
            }
            fx.setBandLevel(i,(short)Math.max(range[0],Math.min(range[1],Math.round(gain*100))));
        }
    }

    /** Constant-Q peaking filters, with bandwidth taken from the logarithmic band spacing. */
    Processor forOutput(int rate,int channels) {
        if(flat) return null;
        ArrayList<Band> bands=new ArrayList<>();
        for(int i=0;i<hz.length;i++){
            if(db[i]==0 || hz[i]>=rate/2.0) continue;
            double lower=i>0?hz[i]/hz[i-1]:hz.length>1?hz[1]/hz[0]:2;
            double upper=i+1<hz.length?hz[i+1]/hz[i]:lower;
            double bandwidth=(Math.log(lower)+Math.log(upper))/(2*Math.log(2));
            double q=1/(2*Math.sinh(Math.log(2)*bandwidth/2));
            bands.add(new Band(rate,channels,hz[i],db[i],q));
        }
        return bands.isEmpty()?null:new Processor(bands.toArray(new Band[0]),rate,channels);
    }

    private static final class Band {
        final double b0,b1,b2,a1,a2;
        final double[] z1,z2;
        Band(int rate,int channels,double hz,double db,double q){
            double w=2*Math.PI*hz/rate, a=Math.pow(10,db/40);
            double alpha=Math.sin(w)/(2*q), norm=1+alpha/a;
            b0=(1+alpha*a)/norm; b1=-2*Math.cos(w)/norm; b2=(1-alpha*a)/norm;
            a1=b1; a2=(1-alpha/a)/norm;
            z1=new double[channels]; z2=new double[channels];
        }
        double sample(double input,int channel){
            double y=b0*input+z1[channel];
            z1[channel]=b1*input-a1*y+z2[channel]; z2[channel]=b2*input-a2*y;
            return y;
        }
    }

    static final class Processor {
        private final Band[] bands;
        private final double[] frame;
        private final double release;
        private double gain=1;
        Processor(Band[] bands,int rate,int channels){
            this.bands=bands; frame=new double[channels]; release=-Math.expm1(-1/(.05*rate));
        }
        void apply(short[] pcm,int count){
            for(int i=0;i<count;i+=frame.length){
                double peak=0;
                for(int ch=0;ch<frame.length;ch++){
                    double value=pcm[i+ch];
                    for(Band band:bands)value=band.sample(value,ch);
                    frame[ch]=value; peak=Math.max(peak,Math.abs(value));
                }
                // Reduce both channels together only when a boost would exceed 16-bit headroom.
                double ceiling=peak>32767?32767/peak:1;
                gain=Math.min(ceiling,gain+(1-gain)*release);
                for(int ch=0;ch<frame.length;ch++)pcm[i+ch]=(short)Math.round(frame[ch]*gain);
            }
        }
    }
}
