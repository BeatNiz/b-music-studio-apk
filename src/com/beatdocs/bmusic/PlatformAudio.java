package com.beatdocs.bmusic;

import android.content.Context;
import android.media.*;
import java.io.*;
import java.nio.ByteBuffer;

/** Streaming platform decoder for MPEG-4, Ogg and FLAC audio. */
final class PlatformAudio {
    interface Sink {
        boolean active();
        void block(byte[] pcm,int frames,int rate,int channels)throws Exception;
    }
    static boolean recognizes(BufferedInputStream input)throws IOException {
        if(android.os.Build.VERSION.SDK_INT<21)return false;
        input.mark(8);
        try{
            DataInputStream data=new DataInputStream(input);
            int first=data.readInt();
            return first==0x4f676753 || first==0x664c6143 || data.readInt()==0x66747970;
        }
        finally{input.reset();}
    }
    static void decode(Context context,Track track,int startMs,Sink sink)throws Exception{
        MediaExtractor extractor=new MediaExtractor();
        MediaCodec codec=null;
        try{
            extractor.setDataSource(context,track.uri,null);
            MediaFormat format=null;
            for(int i=0;i<extractor.getTrackCount();i++){
                MediaFormat f=extractor.getTrackFormat(i);
                if(f.getString(MediaFormat.KEY_MIME).startsWith("audio/")){format=f;extractor.selectTrack(i);break;}
            }
            if(format==null)throw new IOException("El archivo no contiene audio.");
            codec=MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));
            format.setInteger("max-output-channel-count",2);
            codec.configure(format,null,null,0);codec.start();
            long from=startMs*1000L;
            if(from>0)extractor.seekTo(from,MediaExtractor.SEEK_TO_PREVIOUS_SYNC);
            MediaCodec.BufferInfo info=new MediaCodec.BufferInfo();
            boolean inputDone=false;
            byte[] bytes=new byte[0];
            int rate=0,channels=0;
            while(sink.active()&&!Thread.currentThread().isInterrupted()){
                if(!inputDone){
                    int slot=codec.dequeueInputBuffer(5000);
                    if(slot>=0){
                        ByteBuffer in=codec.getInputBuffer(slot);in.clear();
                        int size=extractor.readSampleData(in,0);
                        inputDone=size<0;
                        codec.queueInputBuffer(slot,0,Math.max(0,size),inputDone?0:extractor.getSampleTime(),inputDone?MediaCodec.BUFFER_FLAG_END_OF_STREAM:0);
                        if(!inputDone)extractor.advance();
                    }
                }
                int slot=codec.dequeueOutputBuffer(info,5000);
                if(slot==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED){
                    MediaFormat out=codec.getOutputFormat();rate=out.getInteger(MediaFormat.KEY_SAMPLE_RATE);channels=out.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                    if(channels<1 || channels>2 || (out.containsKey("pcm-encoding")&&out.getInteger("pcm-encoding")!=2))
                        throw new IOException("Este decodificador necesita una pista mono o estéreo para practicar.");
                }
                if(slot<0)continue;
                try{
                    if(info.size>0 && (info.flags&MediaCodec.BUFFER_FLAG_CODEC_CONFIG)==0){
                        if(rate<=0 || channels<=0)throw new IOException("Formato PCM desconocido.");
                        int stride=channels*2,frames=info.size/stride;
                        int skip=(int)Math.min(frames,Math.max(0,(from-info.presentationTimeUs)*rate/1000000L));
                        int size=(frames-skip)*stride;
                        if(size>0){
                            ByteBuffer out=codec.getOutputBuffer(slot);out.position(info.offset+skip*stride);
                            if(bytes.length<size)bytes=new byte[size];
                            out.get(bytes,0,size);sink.block(bytes,frames-skip,rate,channels);
                        }
                    }
                }finally{codec.releaseOutputBuffer(slot,false);}
                if((info.flags&MediaCodec.BUFFER_FLAG_END_OF_STREAM)!=0)break;
            }
        }finally{try{if(codec!=null)codec.release();}finally{extractor.release();}}
    }
}
