package com.beatdocs.bmusic;

import android.content.Context;
import java.io.*;
import javazoom.jl.decoder.*;

/** Decode in small blocks; a single gain for both channels keeps the stereo balance. */
final class TrackEdit {
    private final Context context;
    private final Track source;
    private final int startMs,endMs;
    private final WorkPacer pacer=new WorkPacer();
    private int peak,rate,channels;
    private double gain=1;
    private long position;
    private WaveFile.Writer output;
    private File target;
    private boolean measure,reduceVoice;
    TrackEdit(Context context,Track source,int startMs,int endMs){
        this.context=context;this.source=source;this.startMs=startMs;this.endMs=endMs;
    }
    void render(File target,boolean normalize)throws Exception{
        render(target,normalize,false);
    }
    void render(File target,boolean normalize,boolean reduceVoice)throws Exception{
        this.reduceVoice=reduceVoice;this.target=target;
        try{
            if(normalize){
                measure=true;decode();
                if(peak==0)throw new IOException("La pista está en silencio.");
                gain=29204.0/peak; // -1 dBFS, including low-level material.
            }
            measure=false;decode();
            if(output==null||output.bytes==0)throw new IOException("El intervalo está vacío.");
            check();output.finish();
        }finally{if(output!=null)output.close();}
    }
    private static void check()throws IOException{
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("Edición cancelada.");
    }
    private void decode()throws Exception{
        position=0;
        try(BufferedInputStream in=new BufferedInputStream(WaveFile.open(context,source))){
            if(source.uri!=null && android.os.Build.VERSION.SDK_INT>=21 && PlatformAudio.recognizes(in)){
                PlatformAudio.decode(context,source,0,new PlatformAudio.Sink(){
                    boolean more=true;
                    public boolean active(){return more;}
                    public void block(byte[] pcm,int frames,int hz,int ch)throws IOException{
                        if(position>0&&(rate!=hz||channels!=ch))throw new IOException("La pista cambia de formato.");
                        rate=hz;channels=ch;more=TrackEdit.this.block(pcm,frames);
                    }
                });return;
            }
            in.mark(4);int tag=new DataInputStream(in).readInt();in.reset();
            if(tag==0x52494646){
                WaveFile.Reader wav=new WaveFile.Reader(in);rate=wav.rate;channels=wav.channels;
                byte[] data=new byte[4096*channels];int n;
                while((n=wav.read(data,2048))>0 && block(data,n)){}
            }else{
                Bitstream stream=new Bitstream(in);Decoder decoder=new Decoder();
                byte[] data=new byte[9216];Header header;
                while((header=stream.readFrame())!=null){
                    SampleBuffer pcm=(SampleBuffer)decoder.decodeFrame(header,stream);
                    if(position!=0&&(rate!=pcm.getSampleFrequency()||channels!=pcm.getChannelCount()))
                        throw new IOException("El formato cambia dentro de la pista.");
                    rate=pcm.getSampleFrequency();channels=pcm.getChannelCount();
                    int size=pcm.getBufferLength();WaveFile.encode(pcm.getBuffer(),size,data);
                    stream.closeFrame();if(!block(data,size/channels))break;
                }
            }
        }
    }
    private boolean block(byte[] data,int frames)throws IOException{
        check();pacer.yieldIfNeeded();
        long end=endMs<0?Long.MAX_VALUE:endMs*(long)rate/1000;
        int first=(int)Math.min(frames,Math.max(0,startMs*(long)rate/1000-position));
        int last=(int)Math.min(frames,Math.max(0,end-position));
        position+=frames;
        int stride=channels*2, count=0;
        if(reduceVoice){
            if(channels!=2)throw new IOException("Se necesita una grabación estéreo.");
            for(int frame=first;frame<last;frame++){
                int i=frame*4;
                int left=(data[i]&255)|(data[i+1]<<8),right=(data[i+2]&255)|(data[i+3]<<8);
                int side=(left-right)/2;
                data[count++]=(byte)side;data[count++]=(byte)(side>>8);
            }
        }else for(int i=first*stride;i<last*stride;i+=2){
            int sample=(data[i]&255)|(data[i+1]<<8);
            if(measure)peak=Math.max(peak,Math.abs(sample));
            else{
                int value=(int)Math.max(-32768,Math.min(32767,Math.round(sample*gain)));
                data[count++]=(byte)value;data[count++]=(byte)(value>>8);
            }
        }
        if(count>0){
            if(output==null)output=new WaveFile.Writer(context,"Edicion",rate,reduceVoice?1:channels,target);
            output.write(data,count);
        }
        return position<end;
    }
}
