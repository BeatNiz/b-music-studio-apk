package com.beatdocs.bmusic;

import android.content.Context;
import android.media.*;
import android.os.*;
import android.util.Log;
import java.io.*;
import javazoom.jl.decoder.*;
import sonic.Sonic;

/** One playback generation. Only the worker writes or releases its AudioTrack. */
final class TempoStream implements Runnable {
    interface Result { void done(TempoStream stream, String error); }
    final Context context;
    final Track track;
    final int percent, semitones, cents, startMs, session;
    final Result result;
    final Handler ui=new Handler(Looper.getMainLooper());
    volatile boolean cancelled;
    volatile int position;
    AudioTrack out;
    Sonic sonic;
    int rate, channels, capacity, emptyEvents;
    long submitted;
    volatile boolean started;
    boolean empty,needsCache;
    long loadStart,loadCpu;
    int highLoadWindows;
    boolean sustainedLoad(){
        long now=SystemClock.elapsedRealtime();
        if(loadStart==0){loadStart=now;loadCpu=Debug.threadCpuTimeNanos();return false;}
        if(now-loadStart<2000)return false;
        long cpu=Debug.threadCpuTimeNanos();
        if(cpu-loadCpu>(now-loadStart)*880000L)highLoadWindows++;else highLoadWindows=0;
        loadStart=now;loadCpu=cpu;return highLoadWindows>=2;
    }
    short[] output;
    TempoStream(Context c,Track t,int percent,int semitones,int cents,int start,int session,Result r){
        context=c;track=t;this.percent=percent;this.semitones=semitones;this.cents=cents;position=startMs=start;this.session=session;result=r;
    }
    static final java.util.concurrent.ExecutorService worker=java.util.concurrent.Executors.newSingleThreadExecutor();
    boolean exporting;
    Waveform analysis;
    int analysisSeconds;
    boolean analysisComplete(){return analysisSeconds>0 && rate>0 && submitted>=rate*(long)analysisSeconds;}
    WaveFile.Writer writer;
    File savedFile,cacheTarget;
    byte[] encoded;
    WorkPacer pacer;
    void start(){worker.execute(this);}
    void cancel(){cancelled=true;}
    void configure(int hz,int ch) throws IOException {
        if(hz<8000||hz>96000||(ch!=1&&ch!=2))throw new IOException("Formato PCM incompatible");
        rate=hz;channels=ch;
        if (analysis!=null) {
            // No output device is needed for the offline overview.
        } else if (exporting) {
            writer=new WaveFile.Writer(context,"Practica",hz,ch,cacheTarget);
            encoded=new byte[2048*ch*2];
        } else {
        int mask=ch==1?AudioFormat.CHANNEL_OUT_MONO:AudioFormat.CHANNEL_OUT_STEREO;
        int bytes=Math.max(AudioTrack.getMinBufferSize(hz,mask,AudioFormat.ENCODING_PCM_16BIT),hz*ch/2);
        bytes=(bytes+2*ch-1)/(2*ch)*(2*ch);
        capacity=bytes/(2*ch);
        out=new AudioTrack(AudioManager.STREAM_MUSIC,hz,mask,AudioFormat.ENCODING_PCM_16BIT,bytes,AudioTrack.MODE_STREAM,session);
        if(out.getState()!=AudioTrack.STATE_INITIALIZED)throw new IOException("Salida PCM no disponible");
        }
        sonic=new Sonic(hz,ch);sonic.setSpeed(percent/100f);
        sonic.setPitch((float)Math.pow(2.0,(semitones+cents/100.0)/12.0));
        output=new short[2048*ch];
    }
    synchronized int audiblePosition(){
        if(!started || out==null)return -1;
        return startMs+(int)(head()*1000L*percent/(rate*100L));
    }
    long head(){return out.getPlaybackHeadPosition() & 0xffffffffL;}
    void drain() throws IOException {
        if(pacer!=null)pacer.yieldIfNeeded();
        int frames;
        while(!cancelled && (frames=sonic.readShortFromStream(output,2048))>0){
            if(analysis!=null){analysis.accept(output,frames,channels,rate);submitted+=frames;continue;}
            if(exporting){
                WaveFile.encode(output,frames*channels,encoded);
                writer.write(encoded,frames*channels*2); submitted+=frames;position=(int)(submitted*1000L*percent/(rate*100L));continue;
            }
            if(started){
                long played=head();position=startMs+(int)(played*1000L*percent/(rate*100L));
                boolean depleted=played>=submitted;
                if(depleted&&!empty)emptyEvents++;
                if(emptyEvents>=3 || sustainedLoad()){needsCache=true;cancelled=true;return;}
                empty=depleted;
            }
            int count=frames*channels, offset=0;
            while(offset<count && !cancelled){
                // Start before a blocking write can fill the buffer.
                if(!started && submitted+frames>=capacity/2){out.play();started=true;}
                int n=out.write(output,offset,count-offset);
                if(n<=0)throw new IOException("Error de salida PCM "+n);
                offset+=n;submitted+=n/channels;
            }
        }
    }
    void mp3(InputStream input) throws Exception {
        Bitstream bits=new Bitstream(input); Decoder decoder=new Decoder();double elapsed=0;
        Header header;
        while(!cancelled && !analysisComplete() && (header=bits.readFrame())!=null){
            double next=elapsed+header.ms_per_frame();
            if(next>=startMs-500){
                SampleBuffer pcm=(SampleBuffer)decoder.decodeFrame(header,bits);
                if(next>=startMs){
                    if(sonic==null)configure(pcm.getSampleFrequency(),pcm.getChannelCount());
                    int count=pcm.getBufferLength()/channels;
                    int skip=Math.min(count,Math.max(0,(int)((startMs-elapsed)*rate/1000)));
                    short[] samples=pcm.getBuffer();
                    if(skip>0)System.arraycopy(samples,skip*channels,samples,0,(count-skip)*channels);
                    sonic.writeShortToStream(samples,count-skip);drain();
                }
            }
            elapsed=next;bits.closeFrame();
        }
    }
    static int le32(DataInputStream d)throws IOException{return Integer.reverseBytes(d.readInt());}
    static int le16(DataInputStream d)throws IOException{return Short.reverseBytes(d.readShort())&65535;}
    static void skip(DataInputStream d,long n)throws IOException{while(n>0){long k=d.skip(n);if(k==0){d.readByte();k=1;}n-=k;}}
    void wav(InputStream input)throws Exception {
        WaveFile.Reader reader=new WaveFile.Reader(input);
        configure(reader.rate,reader.channels);
        int stride=channels*2;
        long seek=Math.min(reader.remaining,(long)startMs*rate/1000*stride);
        skip(reader.in,seek);reader.remaining-=seek;
        byte[] bytes=new byte[2048*stride];
        int frames;
        while(!cancelled && !analysisComplete() && (frames=reader.read(bytes,2048))>0){
            sonic.writeBytesToStream(bytes,frames*stride);drain();
        }
    }
    public void run(){
        String failure=null;
        try{
            android.os.Process.setThreadPriority((exporting || analysis!=null)?android.os.Process.THREAD_PRIORITY_BACKGROUND:android.os.Process.THREAD_PRIORITY_AUDIO);
            if(cancelled)return;
            if(exporting||analysis!=null)pacer=new WorkPacer();
            InputStream raw=track.uri==null?context.getAssets().open("estudio.wav"):context.getContentResolver().openInputStream(track.uri);
            try(BufferedInputStream in=new BufferedInputStream(raw,65536)){
                in.mark(4);int tag=new DataInputStream(in).readInt();in.reset();
                if(tag==0x52494646)wav(in);else mp3(in);
            }
            if(!cancelled){
                if(sonic==null)throw new IOException("El tempo requiere MP3 o WAV PCM de 16 bits");
                sonic.flushStream();drain();
                if(analysis!=null){/* peaks complete */}
                else if(exporting){if(!cancelled){writer.finish();savedFile=writer.target;}}
                else {if(!started){out.play();started=true;}
                    while(!cancelled&&head()<submitted){Thread.sleep(15);}}
            }
        }catch(Exception ex){failure="Tempo no disponible: "+ex.getMessage();Log.w("BMusic","tempo",ex);}
        finally{
            if(writer!=null)try{writer.close();}catch(IOException ignored){}
            synchronized(this){if(out!=null){if(started)out.pause();out.flush();out.release();out=null;}}
            Log.i("BMusic","tempo="+percent+" outputFrames="+submitted+" rate="+rate+" emptyEvents="+emptyEvents+" pitch="+semitones+" cancelled="+cancelled);
            final String err=failure;ui.post(()->result.done(this,err));
        }
    }
}
