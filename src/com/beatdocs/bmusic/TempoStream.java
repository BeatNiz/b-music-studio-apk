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
    NaturalPitch pitch;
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
    PhraseAudio phrase;
    Runnable outputStarted;
    boolean exporting;
    ExportEqualizer exportCurve;
    private ExportEqualizer.Processor equalizer;
    Waveform analysis;
    TempoDetector detector;
    PulseMap detectedPulses;
    Runnable neuralStarted;
    boolean neuralOnly;
    int endMs;
    long inputFrames;
    private int acceptFrames(int frames){
        if(endMs==0)return frames;
        long limit=(endMs-startMs)*(long)rate/1000;
        int accepted=(int)Math.min(frames,Math.max(0,limit-inputFrames));inputFrames+=accepted;return accepted;
    }
    boolean analysisComplete(){return (endMs>0 && rate>0 && inputFrames>=(endMs-startMs)*(long)rate/1000) || detector!=null && detector.complete();}
    WaveFile.Writer writer;
    File savedFile,cacheTarget;
    byte[] encoded;
    WorkPacer pacer;
    void start(){
        if(phrase==null)worker.execute(this);
        else new Thread(this,"BMS-repetición").start();
    }
    synchronized void cancel(){
        cancelled=true;
        if(phrase!=null && started && out!=null){out.pause();out.flush();}
    }
    void configure(int hz,int ch) throws IOException {
        if(hz<8000||hz>96000||(ch!=1&&ch!=2))throw new IOException("Formato PCM incompatible");
        rate=hz;channels=ch;
        if (detector!=null) return;
        if (analysis!=null) {
            // No output device is needed for the offline overview.
        } else if (exporting) {
            if(exportCurve!=null)equalizer=exportCurve.forOutput(hz,ch);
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
        if(phrase!=null)phrase.configure(this);
        if(semitones!=0 || cents!=0){
            pitch=new NaturalPitch(hz,ch,percent,semitones+cents/100.0,this::deliver);
        }else{
            sonic=new Sonic(hz,ch);sonic.setSpeed(percent/100f);
        }
        output=new short[2048*ch];
    }
    synchronized int audiblePosition(){
        if(!started || out==null)return -1;
        return phrase==null?startMs+(int)(head()*1000L*percent/(rate*100L)):phrase.position(this,head());
    }
    synchronized long phraseLaps(){return started && out!=null?phrase.laps(head()):0;}
    private long previousHead,headBase;
    synchronized long head(){
        long value=out.getPlaybackHeadPosition() & 0xffffffffL;
        if(previousHead-value>0x80000000L)headBase+=1L<<32;
        previousHead=value;return headBase+value;
    }
    void drain() throws IOException {
        if(pacer!=null)pacer.yieldIfNeeded();
        int frames;
        while(!cancelled && (frames=sonic.readShortFromStream(output,2048))>0){
            deliver(output,frames);
        }
    }
    private void deliver(short[] pcm,int frames)throws IOException{
        if(analysis!=null){analysis.accept(pcm,frames,channels,rate);submitted+=frames;return;}
        if(exporting){
            if(equalizer!=null)equalizer.apply(pcm,frames*channels);
            WaveFile.encode(pcm,frames*channels,encoded);
            writer.write(encoded,frames*channels*2);submitted+=frames;
            position=(int)(submitted*1000L*percent/(rate*100L));return;
        }
        int skip=phrase==null?0:phrase.append(pcm,frames);
        writePcm(pcm,skip,frames*channels-skip);
    }
    private void transform(short[] pcm,int frames)throws IOException{
        if(pitch!=null){
            if(pacer!=null)pacer.yieldIfNeeded();
            pitch.write(pcm,frames);
        }else{sonic.writeShortToStream(pcm,frames);drain();}
    }
    void writePcm(short[] data,int offset,int count)throws IOException{
        if(started){
            long played=head();
            position=phrase==null?startMs+(int)(played*1000L*percent/(rate*100L)):phrase.position(this,played);
            boolean depleted=played>=submitted;
            if(depleted&&!empty)emptyEvents++;
            if(phrase==null && (emptyEvents>=3 || sustainedLoad())){needsCache=true;cancelled=true;return;}
            empty=depleted;
        }
        int end=offset+count;
        while(offset<end && !cancelled){
            if(!started && submitted+(end-offset)/channels>=capacity/2){
                synchronized(this){
                    if(cancelled)return;
                    out.play();started=true;
                    if(outputStarted!=null)ui.post(outputStarted);
                }
            }
            int n=out.write(data,offset,end-offset);
            if(n<=0){if(cancelled)return;throw new IOException("Error de salida PCM "+n);}
            offset+=n;submitted+=n/channels;
        }
    }
    private short[] decoded = new short[0];
    private void acceptBytes(byte[] bytes,int frames) throws IOException {
        if(detector==null && pitch==null){sonic.writeBytesToStream(bytes,acceptFrames(frames)*channels*2);drain();return;}
        int size=frames*channels;
        if(decoded.length<size)decoded=new short[size];
        for(int i=0;i<size;i++)decoded[i]=(short)((bytes[i*2]&255)|(bytes[i*2+1]<<8));
        if(detector!=null)detector.accept(decoded,frames,channels,rate);
        else transform(decoded,acceptFrames(frames));
    }
    void mp3(InputStream input) throws Exception {
        Bitstream bits=new Bitstream(input); Decoder decoder=new Decoder();double elapsed=0;
        Header header;
        while(!cancelled && !analysisComplete() && (header=bits.readFrame())!=null){
            double next=elapsed+header.ms_per_frame();
            if(next>=startMs-500){
                SampleBuffer pcm=(SampleBuffer)decoder.decodeFrame(header,bits);
                if(next>=startMs){
                    if(rate==0)configure(pcm.getSampleFrequency(),pcm.getChannelCount());
                    int count=pcm.getBufferLength()/channels;
                    int skip=Math.min(count,Math.max(0,(int)((startMs-elapsed)*rate/1000)));
                    short[] samples=pcm.getBuffer();
                    if(skip>0)System.arraycopy(samples,skip*channels,samples,0,(count-skip)*channels);
                    if(detector!=null)detector.accept(samples,count-skip,channels,rate);
                    else transform(samples,acceptFrames(count-skip));
                }
            }
            elapsed=next;bits.closeFrame();
        }
    }
    private static boolean isMp3(BufferedInputStream in) throws IOException {
        in.mark(4);
        try {
            int prefix=new DataInputStream(in).readInt();
            return (prefix>>>8)==0x494433 || (prefix & 0xffe00000)==0xffe00000;
        } finally { in.reset(); }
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
            acceptBytes(bytes,frames);
        }
    }
    private void decodeInput() throws Exception {
        InputStream raw=track.uri==null?context.getAssets().open(Track.DEMO_ASSET):context.getContentResolver().openInputStream(track.uri);
        try(BufferedInputStream in=new BufferedInputStream(raw,65536)){
            in.mark(4);boolean riff=new DataInputStream(in).readInt()==0x52494646;in.reset();
            boolean platform=track.uri!=null && android.os.Build.VERSION.SDK_INT>=21 &&
                    ((phrase!=null && !riff) || PlatformAudio.recognizes(in) || ((detector!=null || analysis!=null) && isMp3(in)));
            if(platform){
                PlatformAudio.decode(context,track,startMs,new PlatformAudio.Sink(){
                    public boolean active(){return !cancelled&&!analysisComplete();}
                    public void block(byte[] pcm,int frames,int hz,int ch)throws Exception{
                        if(rate==0)configure(hz,ch);
                        if(hz!=rate||ch!=channels)throw new IOException("La pista cambia de formato.");
                        acceptBytes(pcm,frames);
                    }
                });
            }else{
            if(riff)wav(in);else mp3(in);
            }
        }
    }
    public void run(){
        String failure=null;
        try{
            android.os.Process.setThreadPriority((exporting || analysis!=null || detector!=null)?android.os.Process.THREAD_PRIORITY_BACKGROUND:android.os.Process.THREAD_PRIORITY_AUDIO);
            if(cancelled)return;
            if(exporting||analysis!=null)pacer=new WorkPacer();
            if(!neuralOnly)decodeInput();
            if(!cancelled && detector!=null){
                detector.finish();
                if(detector.result==null && !cancelled){
                    if(neuralStarted!=null)ui.post(neuralStarted);
                    detectedPulses=NeuralBeats.analyse(this);
                }
            }
            else if(!cancelled){
                if(pitch==null && sonic==null)throw new IOException("El tempo requiere MP3 o WAV PCM de 16 bits");
                if(pitch!=null)pitch.finish();else{sonic.flushStream();drain();}
                if(analysis!=null){analysis.tracker.finish();}
                else if(exporting){if(!cancelled){writer.finish();savedFile=writer.target;}}
                else if(phrase!=null){if(!cancelled)phrase.repeat(this);}
                else {if(!started){out.play();started=true;}
                    while(!cancelled&&head()<submitted){Thread.sleep(15);}}
            }
        }catch(Exception ex){failure="Tempo no disponible: "+ex.getMessage();Log.w("BMusic","tempo",ex);}
        finally{
            if(pitch!=null)pitch.close();
            if(phrase!=null)try{phrase.close();}catch(IOException ignored){}
            if(writer!=null)try{writer.close();}catch(IOException ignored){}
            synchronized(this){if(out!=null){if(started)out.pause();out.flush();out.release();out=null;}}
            Log.i("BMusic","tempo="+percent+" outputFrames="+submitted+" rate="+rate+" emptyEvents="+emptyEvents+" pitch="+semitones+" cancelled="+cancelled);
            final String err=failure;ui.post(()->result.done(this,err));
        }
    }
}
