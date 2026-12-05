package com.beatdocs.bmusic;

import ai.onnxruntime.*;
import android.content.Context;
import java.io.*;
import java.nio.FloatBuffer;
import java.util.*;

/** Streaming inference, with context on both sides of each internal block boundary. */
final class NeuralBeats implements PlatformAudio.Sink {
    private static final int RATE=22050, HOP=441;
    private static final int WINDOW=12*RATE, MARGIN=RATE;
    private final TempoStream job;
    private OrtEnvironment env;
    private OrtSession model;
    private final BeatFeatures features=new BeatFeatures();
    private final float[] window=new float[WINDOW];
    private final ArrayList<Integer> peaks=new ArrayList<>();
    private int used, offsetFrames, clock;
    private double sum;
    private NeuralBeats(TempoStream job){this.job=job;}
    static PulseMap analyse(TempoStream job)throws Exception{
        NeuralBeats run=new NeuralBeats(job);
        try{
            if(job.track.uri==null){
                try(WaveFile.Reader pcm=new WaveFile.Reader(WaveFile.open(job.context,job.track))){
                    byte[] block=new byte[2048*pcm.channels*2];
                    int frames;
                    while(run.active() && (frames=pcm.read(block,2048))>0)run.block(block,frames,pcm.rate,pcm.channels);
                }
            }else PlatformAudio.decode(job.context,job.track,0,run);
            if(job.cancelled)return null;
            run.infer(true);
            if(run.peaks.size()<4)return null;
            int[] positions=new int[run.peaks.size()];
            for(int i=0;i<positions.length;i++)positions[i]=run.peaks.get(i);
            return new PulseMap(positions);
        }finally{if(run.model!=null)run.model.close();}
    }
    private OrtSession open(Context ctx,String name,OrtSession.SessionOptions opts)throws Exception{
        try(InputStream in=ctx.getAssets().open("beat_this/"+name+".onnx");
            ByteArrayOutputStream buf=new ByteArrayOutputStream()){
            byte[] bytes=new byte[65536];int n;
            while((n=in.read(bytes))!=-1)buf.write(bytes,0,n);
            return env.createSession(buf.toByteArray(),opts);
        }
    }
    public boolean active(){return !job.cancelled;}
    public void block(byte[] pcm,int frames,int rate,int channels)throws Exception{
        double side=channels==2?StereoFold.sideWeight(pcm,frames):0;
        for(int f=0;f<frames && active();f++){
            int i=f*channels*2;
            int mono=(short)((pcm[i]&255)|(pcm[i+1]<<8));
            if(channels==2)mono=StereoFold.mono(pcm,i,side);
            int remaining=RATE;
            while(remaining>0){
                int step=Math.min(remaining,rate-clock);
                sum+=step*(double)mono;remaining-=step;clock+=step;
                if(clock==rate){
                    window[used++]=(float)(sum/(rate*32768.0));clock=0;sum=0;
                    if(used==WINDOW){
                        infer(false);
                        System.arraycopy(window,WINDOW-2*MARGIN,window,0,2*MARGIN);
                        used=2*MARGIN;offsetFrames+=(WINDOW-2*MARGIN)/HOP;
                    }
                }
            }
        }
    }
    private void infer(boolean last)throws Exception{
        if(used<2048 || !active())return;
        // Flat silence or stationary noise does not justify a metronome.
        double low=Double.MAX_VALUE,high=0;
        for(int start=0;start+HOP<=used;start+=HOP){
            double energy=0;
            for(int i=start;i<start+HOP;i++)energy+=window[i]*window[i];
            low=Math.min(low,energy);high=Math.max(high,energy);
        }
        if(high<.0001 || high<low*2)return;
        if(model==null){
            env=OrtEnvironment.getEnvironment();
            try(OrtSession.SessionOptions options=new OrtSession.SessionOptions()){
                // The graph optimizer uses unaligned native reads on 32-bit ARM.
                if(!android.os.Process.is64Bit())options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.NO_OPT);
                options.setIntraOpNumThreads(2);options.setInterOpNumThreads(1);
                options.setCPUArenaAllocator(false);options.setMemoryPatternOptimization(false);
                model=open(job.context,"beat_this_small0",options);
            }
        }
        float[] mel=features.compute(window,used);
        if(!active())return;
        try(OnnxTensor input=OnnxTensor.createTensor(env,FloatBuffer.wrap(mel),new long[]{1,mel.length/128,128});
            OrtSession.Result pred=model.run(Collections.singletonMap("mel",input),Collections.singleton("beat_logits"))){
            collect(((float[][])pred.get(0).getValue())[0],last);
        }
    }
    private void collect(float[] logits,boolean last){
        ArrayList<Integer> candidates=new ArrayList<>();
        for(int i=0;i<logits.length;i++){
            if(logits[i]<=0)continue;
            boolean peak=true;
            for(int j=Math.max(0,i-3);j<=Math.min(i+3,logits.length-1);j++)
                if(logits[j]>logits[i] || (j<i && logits[j]==logits[i])){peak=false;break;}
            if(peak)candidates.add(i);
        }
        if(candidates.size()<4)return;
        int[] gaps=new int[candidates.size()-1];
        for(int i=0;i<gaps.length;i++)gaps[i]=candidates.get(i+1)-candidates.get(i);
        Arrays.sort(gaps);
        int lo=0,hi=gaps.length;
        while(lo<hi && gaps[lo]<11)lo++;
        while(hi>lo && gaps[hi-1]>86)hi--;
        if(hi-lo<3)return;
        int typical=gaps[(lo+hi)/2];
        if(typical<11 || typical>86)return;
        ArrayList<Integer> distinct=new ArrayList<>();
        for(int i:candidates){
            int prev=distinct.size()-1;
            if(prev>=0 && i-distinct.get(prev)<Math.max(9,typical*.66)){
                if(logits[i]>logits[distinct.get(prev)])distinct.set(prev,i);
            }else distinct.add(i);
        }
        int regular=0;
        for(int j=1;j<distinct.size();j++){
            int gap=distinct.get(j)-distinct.get(j-1);
            if(gap>=typical*.65 && gap<=typical*1.45 || gap>=typical*1.85 && gap<=typical*2.15)regular++;
        }
        if(regular<3 || regular<(distinct.size()-1)*.7)return;
        // In sparse percussion, reject an inferred pulse train if its predicted
        // attacks mostly fall in silence (a common failure on irregular taps).
        double[] energy=new double[logits.length];double loudest=0;int quiet=0;
        for(int j=0;j<used;j++)energy[j/HOP]+=window[j]*window[j];
        for(double v:energy)loudest=Math.max(v,loudest);
        for(double v:energy)if(v<loudest*.001)quiet++;
        if(quiet>energy.length*.45){
            int supported=0;
            for(int i:distinct){
                double nearby=0;
                for(int j=Math.max(0,i-2);j<=Math.min(i+2,energy.length-1);j++)nearby=Math.max(nearby,energy[j]);
                if(nearby>=loudest*.025)supported++;
            }
            if(supported<distinct.size()*.68)return;
        }
        for(int i:distinct){
            if(offsetFrames>0 && i<MARGIN/HOP || !last && i>=(WINDOW-MARGIN)/HOP || i*HOP>=used)continue;
            int ms=(offsetFrames+i)*20;
            if(peaks.isEmpty() || ms-peaks.get(peaks.size()-1)>=180)peaks.add(ms);
        }
    }
}
