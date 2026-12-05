package com.beatdocs.bmusic;

import java.io.IOException;

/** Streaming pitch transposition with latency compensation in source and output time. */
final class NaturalPitch implements AutoCloseable {
    static { System.loadLibrary("bmspitch"); }
    interface Sink {void accept(short[] data,int frames)throws IOException;}
    private static native long create(int rate,int channels,double shift,int[] latency);
    private static native void render(long handle,short[] data,int offset,int frames,short[] output,int count);
    private static native void destroy(long handle);
    private final int channels,speed;
    private final Sink sink;
    private final short[] block,silence;
    private long handle,input,generated,sent,skip;
    NaturalPitch(int rate,int channels,int speed,double shift,Sink sink)throws IOException{
        if(channels<1||channels>2||speed<25||speed>250)throw new IOException("Formato de práctica no compatible");
        this.channels=channels;this.speed=speed;this.sink=sink;
        block=new short[2048*channels];silence=new short[512*channels];
        int[] latency=new int[2];handle=create(rate,channels,shift,latency);
        if(handle==0)throw new IOException("No se pudo iniciar la transposición");
        skip=scale(latency[0])+latency[1];
    }
    private long scale(long frames){return (frames*100+speed/2)/speed;}
    void write(short[] data,int frames)throws IOException{
        for(int at=0;at<frames;at+=512){
            int n=Math.min(512,frames-at);step(data,at*channels,n,Long.MAX_VALUE);
        }
    }
    private void step(short[] data,int offset,int n,long limit)throws IOException{
        input+=n;long next=scale(input);int count=(int)(next-generated);generated=next;
        render(handle,data,offset,n,block,count);
        int trim=(int)Math.min(skip,count);skip-=trim;
        int keep=(int)Math.min(count-trim,limit-sent);
        if(keep>0){
            if(trim>0)System.arraycopy(block,trim*channels,block,0,keep*channels);
            sink.accept(block,keep);sent+=keep;
        }
    }
    void finish()throws IOException{
        long limit=scale(input);
        while(sent<limit)step(silence,0,512,limit);
    }
    public void close(){if(handle!=0){destroy(handle);handle=0;}}
}
