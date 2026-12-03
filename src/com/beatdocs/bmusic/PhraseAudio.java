package com.beatdocs.bmusic;

import java.io.*;

/** Keeps the decoded A–B samples for the next pass. Only the audio worker touches the backing store. */
final class PhraseAudio implements Closeable {
    private static final int MEMORY_SAMPLES=512*1024;
    final int fromMs;
    private short[] memory;
    private RandomAccessFile file;
    private byte[] bytes;
    private File cache,backing;
    private int channels;
    private short[] lastFrame;
    private long samples,nextSpaceCheck;
    private long offsetFrames;
    private volatile long periodFrames;

    PhraseAudio(int fromMs){this.fromMs=fromMs;}

    void configure(TempoStream s)throws IOException{
        channels=s.channels;
        lastFrame=new short[channels];
        periodFrames=Math.max(1,Math.round((s.endMs-s.startMs)*(double)s.rate/(10*s.percent)));
        offsetFrames=Math.max(0,Math.min(periodFrames-1,Math.round((fromMs-s.startMs)*(double)s.rate/(10*s.percent))));
        cache=s.context.getCacheDir();
        long estimated=periodFrames*channels;
        if(estimated<=MEMORY_SAMPLES)memory=new short[(int)Math.min(MEMORY_SAMPLES,estimated+4096L*channels)];
        else openFile();
    }
    private void openFile()throws IOException{
        backing=File.createTempFile("ensayo-ab-",".pcm",cache);
        file=new RandomAccessFile(backing,"rw");
        // Keep only the open descriptor on Android, so process death also frees the space.
        if(backing.delete())backing=null;
        bytes=new byte[8192];
        if(memory!=null){
            for(int at=0;at<samples;){
                int count=(int)Math.min(samples-at,bytes.length/2);
                writeBytes(memory,at,count);at+=count;
            }
            memory=null;
        }
    }
    private void writeBytes(short[] pcm,int offset,int count)throws IOException{
        for(int i=0;i<count;i++){
            int v=pcm[offset+i];bytes[2*i]=(byte)v;bytes[2*i+1]=(byte)(v>>8);
        }
        file.write(bytes,0,2*count);
    }

    /** Return the number of samples to skip on the first pass when resuming inside the phrase. */
    int append(short[] pcm,int frames)throws IOException{
        int count=frames*channels;
        System.arraycopy(pcm,count-channels,lastFrame,0,channels);
        if(memory!=null && samples+count>memory.length)openFile();
        if(memory!=null)System.arraycopy(pcm,0,memory,(int)samples,count);
        else{
            if(samples>=nextSpaceCheck){
                if(cache.getUsableSpace()<16*1024*1024L)throw new IOException("Almacenamiento temporal insuficiente");
                nextSpaceCheck=samples+512*1024;
            }
            writeBytes(pcm,0,count);
        }
        int skip=(int)Math.min(count,Math.max(0,offsetFrames*channels-samples));
        samples+=count;return skip;
    }
    void repeat(TempoStream s)throws IOException{
        if(samples==0)throw new IOException("El tramo está vacío");
        periodFrames=samples/channels;
        while(!s.cancelled){
            if(file!=null)file.seek(0);
            for(long at=0;at<samples && !s.cancelled;){
                int count=(int)Math.min(samples-at,s.output.length);
                if(memory!=null && at!=0)s.writePcm(memory,(int)at,count);
                else{
                    if(memory!=null)System.arraycopy(memory,0,s.output,0,count);
                    else{
                        file.readFully(bytes,0,count*2);
                        for(int i=0;i<count;i++)s.output[i]=(short)((bytes[i*2]&255)|(bytes[i*2+1]<<8));
                    }
                    if(at==0)smoothJoin(s.output,Math.min(count/channels,s.rate/1000));
                    s.writePcm(s.output,0,count);
                }
                at+=count;
            }
        }
    }
    // Blend from the last sample into the first millisecond, keeping the exact period.
    private void smoothJoin(short[] pcm,int frames){
        for(int frame=0;frame<frames;frame++){
            for(int ch=0;ch<channels;ch++){
                int i=frame*channels+ch;
                pcm[i]=(short)(lastFrame[ch]+(pcm[i]-lastFrame[ch])*frame/frames);
            }
        }
    }
    int position(TempoStream s,long head){
        long period=periodFrames;
        if(period==0)return fromMs;
        long phase=(head+offsetFrames)%period;
        return s.startMs+(int)(phase*(double)(s.endMs-s.startMs)/period);
    }
    long laps(long head){long period=periodFrames;return period==0?0:(head+offsetFrames)/period;}
    public void close()throws IOException{
        try{if(file!=null)file.close();}
        finally{if(backing!=null)backing.delete();}
    }
}
