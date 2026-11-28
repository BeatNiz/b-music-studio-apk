package com.beatdocs.bmusic;

import java.io.IOException;

/** Match a slower stem to the faster stem's clock with linear interpolation. */
final class MixInput {
    final WaveFile.Reader source;
    final int outputRate,stride;
    final byte[] block;
    final int[] current=new int[2],next=new int[2];
    long left;
    int phase,available,index;
    boolean initialized;
    MixInput(WaveFile.Reader source,int outputRate){
        this.source=source;this.outputRate=outputRate;stride=source.channels*2;
        long inputFrames=source.remaining/stride;
        left=(inputFrames*outputRate+source.rate-1)/source.rate;
        block=new byte[1024*stride];
    }
    boolean frame(int[] dst)throws IOException{
        if(index==available){
            available=source.read(block,1024);index=0;
            if(available==0)return false;
        }
        for(int c=0;c<source.channels;c++){int at=index*stride+2*c;dst[c]=(block[at]&255)|(block[at+1]<<8);}
        index++;return true;
    }
    void advance()throws IOException{
        current[0]=next[0];current[1]=next[1];
        if(!frame(next)){next[0]=current[0];next[1]=current[1];}
    }
    int read(byte[] out,int frames)throws IOException{
        if(source.rate==outputRate)return source.read(out,frames);
        int n=(int)Math.min(frames,left);
        if(n==0)return 0;
        if(!initialized){
            frame(current);if(!frame(next)){next[0]=current[0];next[1]=current[1];}initialized=true;
        }
        for(int i=0;i<n;i++){
            for(int c=0;c<source.channels;c++){
                int value=current[c]+(int)((long)(next[c]-current[c])*phase/outputRate);
                int at=i*stride+2*c;out[at]=(byte)value;out[at+1]=(byte)(value>>8);
            }
            phase+=source.rate;if(phase>=outputRate){phase-=outputRate;advance();}
        }
        left-=n;return n;
    }
}
