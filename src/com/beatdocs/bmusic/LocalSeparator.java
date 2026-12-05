package com.beatdocs.bmusic;

import ai.onnxruntime.*;
import android.content.Context;
import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;

/** Stereo STFT and weighted overlap-add for the quantized Open-Unmix HQ masks. */
final class LocalSeparator {
    static final int RATE=44100;
    private static final int N=4096, HOP=1024, BINS=N/2+1, FRAMES=128, CONTEXT=16;
    private static final int CORE=(FRAMES-2*CONTEXT)*HOP;
    private static final long[] SHAPE={FRAMES,2,BINS};
    private final float[] window=new float[N];
    private final RadixFft transform=new RadixFft(N);
    private final float[][] real=new float[2*FRAMES][N], imag=new float[2*FRAMES][N];
    private final byte[] input=new byte[4*((FRAMES-1)*HOP+N)];
    private final float[][] output=new float[2][CORE];
    private final FloatBuffer magnitudes=buffer(), masks=buffer();

    LocalSeparator(){
        for(int i=0;i<N;i++){
            double theta=2*Math.PI*i/N;
            window[i]=(float)(0.5-0.5*Math.cos(theta));
        }
    }
    private static FloatBuffer buffer(){
        return ByteBuffer.allocateDirect(FRAMES*2*BINS*4).order(ByteOrder.nativeOrder()).asFloatBuffer();
    }
    private static int sample(byte[] bytes,int at){return (bytes[at]&255)|(bytes[at+1]<<8);}
    private static void put(byte[] bytes,int at,int value){
        int clipped=Math.min(32767,Math.max(-32768,value));bytes[at]=(byte)clipped;bytes[at+1]=(byte)(clipped>>8);
    }

    private boolean analyse(RandomAccessFile pcm,long first,long total) throws IOException{
        Arrays.fill(input,(byte)0);
        long from=Math.max(0,first),to=Math.min(total,first+input.length/4);
        pcm.seek(from*4);
        pcm.readFully(input,(int)((from-first)*4),(int)((to-from)*4));
        boolean silent=true;
        for(byte value:input)if(value!=0){silent=false;break;}
        if(silent)return false;
        magnitudes.clear();
        for(int frame=0;frame<FRAMES;frame++){
            for(int c=0;c<2;c++){
                float[] r=real[frame*2+c],im=imag[frame*2+c];
                Arrays.fill(im,0f);
                for(int k=0;k<N;k++)r[k]=sample(input,(frame*HOP+k)*4+2*c)*window[k]/32768f;
                transform.transform(r,im,false);
                for(int k=0;k<BINS;k++)magnitudes.put((float)Math.sqrt(r[k]*r[k]+im[k]*im[k]));
            }
        }
        magnitudes.rewind();return true;
    }
    private void synthesise(int count,byte[] bytes){
        for(float[] channel:output)Arrays.fill(channel,0,count,0f);
        for(int frame=CONTEXT-1;frame<FRAMES-CONTEXT+2;frame++){
            int begin=(frame-CONTEXT)*HOP-N/2;
            int low=Math.max(0,-begin),high=Math.min(N,count-begin);
            if(high<=low)continue;
            for(int c=0;c<2;c++){
                int lane=frame*2+c;
                float[] r=real[lane],im=imag[lane];
                for(int k=0;k<BINS;k++){
                    float m=masks.get(lane*BINS+k);
                    r[k]*=m;im[k]*=m;
                    if(k>0 && k<N/2){r[N-k]=r[k];im[N-k]=-im[k];}
                }
                transform.transform(r,im,true);
                // Four periodic Hann windows spaced by N/4 sum to 1.5 when squared.
                for(int k=low;k<high;k++)output[c][begin+k]+=r[k]*window[k]*(32768f/(1.5f*N));
            }
        }
        for(int i=0;i<count;i++)for(int c=0;c<2;c++)put(bytes,4*i+2*c,Math.round(output[c][i]));
    }

    void estimate(Context ctx,String source,File pcm,File stem,java.util.function.IntConsumer progress) throws Exception{
        OrtEnvironment env=OrtEnvironment.getEnvironment();
        byte[] model;
        try(InputStream in=ctx.getAssets().open("umxhq/"+source+".onnx");ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] block=new byte[65536];int n;while((n=in.read(block))!=-1)out.write(block,0,n);model=out.toByteArray();
        }
        try(OrtSession.SessionOptions options=new OrtSession.SessionOptions()){
            // The graph optimizer uses unaligned native reads on 32-bit ARM.
            if(!android.os.Process.is64Bit())options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.NO_OPT);
            options.setIntraOpNumThreads(2);options.setInterOpNumThreads(1);
            try(OrtSession session=env.createSession(model,options);
                OnnxTensor x=OnnxTensor.createTensor(env,magnitudes,SHAPE);
                OnnxTensor y=OnnxTensor.createTensor(env,masks,SHAPE);
                RandomAccessFile raw=new RandomAccessFile(pcm,"r");
                OutputStream out=new BufferedOutputStream(new FileOutputStream(stem))){
                long total=raw.length()/4;
                byte[] bytes=new byte[CORE*4];
                Map<String,OnnxTensor> feeds=Collections.singletonMap("magnitude",x);
                Map<String,OnnxTensor> outputs=Collections.singletonMap("mask",y);
                int lastPercent=-1;
                for(long pos=0;pos<total;pos+=CORE){
                    AndroidAudioEngine.check();
                    int percent=(int)(pos*100/total);
                    if(percent!=lastPercent){progress.accept(percent);lastPercent=percent;}
                    if(stem.getUsableSpace()<32L*1024*1024)throw new IOException("Falta espacio en la tablet.");
                    if(!analyse(raw,pos-CONTEXT*HOP-N/2,total)){
                        int count=(int)Math.min(CORE,total-pos)*4;
                        Arrays.fill(bytes,0,count,(byte)0);out.write(bytes,0,count);continue;
                    }
                    try(OrtSession.Result result=session.run(feeds,outputs)){
                        int count=(int)Math.min(CORE,total-pos);
                        synthesise(count,bytes);out.write(bytes,0,count*4);
                    }
                }
            }
        }
    }
    static void mix(Context ctx,File pcm,RandomAccessFile part,int level,File target)throws IOException{
        try(InputStream original=new BufferedInputStream(new FileInputStream(pcm));
            WaveFile.Writer out=new WaveFile.Writer(ctx,"mezcla",RATE,2,target)){
            byte[] bytes=new byte[32768],estimate=new byte[bytes.length];
            int count;
            while((count=original.read(bytes))!=-1){
                AndroidAudioEngine.check();
                if(part!=null){
                    part.readFully(estimate,0,count);
                    for(int i=0;i<count;i+=2)put(bytes,i,sample(bytes,i)-Math.round(sample(estimate,i)*(100-level)/100f));
                }
                out.write(bytes,count);
            }
            out.finish();
        }
    }
}
