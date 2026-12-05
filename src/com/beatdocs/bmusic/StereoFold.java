package com.beatdocs.bmusic;

/** Retain the center mix unless the stereo channels would mostly cancel. */
final class StereoFold {
    static int sample(byte[] pcm,int i){return (short)((pcm[i]&255)|(pcm[i+1]<<8));}
    static double sideWeight(byte[] pcm,int frames){
        long mid=0,side=0;
        for(int i=0;i<frames*4;i+=4){
            int l=sample(pcm,i),r=sample(pcm,i+2);
            long sum=l+r,diff=l-r;
            mid+=sum*sum;side+=diff*diff;
        }
        return side==0?0:Math.max(0,1-4.0*mid/side);
    }
    static short mono(byte[] pcm,int i,double weight){
        int l=sample(pcm,i),r=sample(pcm,i+2);
        return (short)Math.round((l+r+(l-r)*weight)*.5);
    }
}
