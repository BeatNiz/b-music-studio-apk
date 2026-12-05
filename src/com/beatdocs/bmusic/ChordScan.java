package com.beatdocs.bmusic;

import android.content.Context;
import java.io.*;
import java.util.*;

/** Local chroma analysis. Only stable triads or open fifths are proposed. */
final class ChordScan extends NativeAudio {
    private static final int RATE=11025,N=4096,HOP=512;
    private final RadixFft fft=new RadixFft(N);
    private final float[] window=new float[N],real=new float[N],imag=new float[N],mag=new float[N/2];
    private final double[] chroma=new double[12],bass=new double[12];
    private static final String[] notes={"C","C#","D","Eb","E","F","F#","G","Ab","A","Bb","B"};
    ChordScan(Context c,Track track){
        super(c,null,track,Format.WAV);
        for(int i=0;i<N;i++)window[i]=(float)(.5-.5*Math.cos(2*Math.PI*i/(N-1)));
    }
    private double tuning;
    private double spectrum(short[] pcm){
        double energy=0;Arrays.fill(imag,0);
        for(int i=0;i<N;i++){real[i]=pcm[i]*window[i];energy+=real[i]*real[i];}
        if(energy/N<100)return 0;
        fft.transform(real,imag,false);
        for(int k=1;k<760;k++)mag[k]=(float)Math.hypot(real[k],imag[k]);
        float peak=0;
        for(int k=18;k<745;k++)peak=Math.max(peak,mag[k]);
        return peak;
    }
    private double frequency(int k){
        double a=Math.log(Math.max(.001,mag[k-1])),b=Math.log(mag[k]),c=Math.log(Math.max(.001,mag[k+1]));
        return (k+.5*(a-c)/(a-2*b+c))*RATE/N;
    }
    private void estimateTuning(RandomAccessFile in)throws IOException{
        short[] frame=new short[N];byte[] bytes=new byte[N*4];
        long span=in.length()/4-N;
        int frames=(int)Math.min(48,in.length()/(4*N));
        double x=0,y=0,mass=0;
        for(int i=0;i<frames;i++){
            AndroidAudioEngine.check();
            in.seek(4*(span*i/Math.max(1,frames-1)));in.readFully(bytes);
            double side=StereoFold.sideWeight(bytes,N);
            for(int j=0;j<N;j++)frame[j]=StereoFold.mono(bytes,j*4,side);
            double peak=spectrum(frame);if(peak==0)continue;
            for(int k=35;k<400;k++){
                double v=mag[k];if(v<peak*.22||v<=mag[k-1]||v<mag[k+1])continue;
                double angle=2*Math.PI*12*Math.log(frequency(k)/440)/Math.log(2);
                double w=v/peak;x+=w*Math.cos(angle);y+=w*Math.sin(angle);mass+=w;
            }
        }
        tuning=mass>5 && Math.hypot(x,y)>.65*mass?Math.atan2(y,x)/(2*Math.PI):0;
        in.seek(0);
    }
    private boolean clearChange;
    private String classify(short[] pcm,String current){
        clearChange=false;
        double peak=spectrum(pcm);if(peak==0)return "";
        Arrays.fill(chroma,0);Arrays.fill(bass,0);
        double fundamental=0,independentPeak=0;
        for(int k=18;k<745;k++){
            float v=mag[k];if(v<peak*.035 || v<=mag[k-1]||v<mag[k+1])continue;
            double hz=frequency(k),pitch=69+12*Math.log(hz/440)/Math.log(2)-tuning;
            int note=(int)Math.round(pitch);double weight=Math.pow(v/peak,.8)*(1-.6*Math.abs(pitch-note));
            // Harmonics of a single note can spell an apparent major triad.
            if(fundamental==0 && v>=peak*.12)fundamental=hz;
            if(fundamental>0){
                double ratio=hz/fundamental;
                int harmonic=Math.max(1,(int)Math.round(ratio));
                if(Math.abs(1200*Math.log(ratio/harmonic)/Math.log(2))>35)
                    independentPeak=Math.max(independentPeak,v/peak);
            }
            // Reduce upper partials explained by a strong lower peak. Keep a
            // floor because an actual chord voice can coincide with a partial.
            double explained=0;
            for(int h=2;h<=6;h++){
                int lower=(int)Math.round(hz*N/(RATE*h));
                if(lower<18)continue;
                double strength=Math.max(mag[lower],Math.max(mag[lower-1],mag[lower+1]));
                explained=Math.max(explained,strength/h);
            }
            weight*=Math.max(.18,1-explained/v);
            chroma[note%12]+=weight;
            if(hz<260)bass[note%12]+=weight;
        }
        if(independentPeak<.10)return "";
        double total=0;for(double v:chroma)total+=v;
        String winner="";double best=0,currentScore=0;
        for(int i=0;i<12;i++){
            double root=chroma[i],fifth=chroma[(i+7)%12],major=chroma[(i+4)%12],minor=chroma[(i+3)%12];
            double third=Math.max(major,minor);
            if(root<.10*total||fifth<.065*total||total<.01)continue;
            boolean open=third<.12*(root+fifth);
            double score=root+.90*fifth+(open?0:third)+.22*bass[i]-.65*Math.min(major,minor);
            if((root+fifth+third)/total<.55)continue;
            String chord=notes[i]+(open?"5":major>=minor?"":"m");
            if(chord.equals(current))currentScore=score;
            if(score>best){best=score;winner=chord;}
        }
        clearChange=best>currentScore*1.08;
        return winner;
    }
    TreeMap<Integer,String> scan()throws Exception{
        File engine=AndroidAudioEngine.prepare(context),dir=job(context);
        try{
            File source=new File(dir,"source"),pcm=new File(dir,"mono.pcm");
            stageTrack(source);
            run(engine,dir,"libffmpeg.so",Arrays.asList("-nostdin","-v","error","-protocol_whitelist","file,pipe","-i",source.getPath(),"-map","0:a:0","-vn","-ac","2","-ar","11025","-f","s16le",pcm.getPath()));
            TreeMap<Integer,String> out=new TreeMap<>();
            short[] frame=new short[N];byte[] bytes=new byte[N*4];String last="",candidate="";
            int count=0,clearVotes=0,start=0,previousPercent=-1;long offset=0;
            try(RandomAccessFile in=new RandomAccessFile(pcm,"r")){
                estimateTuning(in);
                int wanted=N;
                while(in.getFilePointer()<in.length()){
                    AndroidAudioEngine.check();int samples=(int)Math.min(wanted,(in.length()-in.getFilePointer())/4);
                    if(samples==0)break;in.readFully(bytes,0,samples*4);
                    if(wanted==HOP)System.arraycopy(frame,HOP,frame,0,N-HOP);
                    int first=N-wanted;
                    double side=StereoFold.sideWeight(bytes,samples);
                    for(int j=0;j<samples;j++)frame[first+j]=StereoFold.mono(bytes,j*4,side);
                    Arrays.fill(frame,first+samples,N,(short)0);
                    String found=classify(frame,last);
                    // A Hann window votes mostly with its center; the boundary is
                    // between the last vote for the old chord and the first new one.
                    int at=offset==0?0:(int)((offset+(N-HOP)/2)*1000/RATE);
                    if(!found.equals(candidate)){candidate=found;count=0;clearVotes=0;start=at;}
                    count++;
                    if(clearChange)clearVotes++;
                    // Closely related chords may trade places on a percussion accent.
                    // Keep the original onset when a marginal change persists.
                    int required=found.isEmpty()?10:clearVotes>=2?4:8;
                    if(count>=required&&!found.equals(last)){
                        out.put(start,found.isEmpty()?"N.C.":found);last=found;
                    }
                    int percent=(int)(in.getFilePointer()*100/in.length());
                    if(percent!=previousPercent){progress("Analizando acordes · "+percent+" %");previousPercent=percent;}
                    wanted=HOP;offset+=HOP;
                }
            }
            return out;
        }finally{AndroidAudioEngine.clean(dir);}
    }
}
