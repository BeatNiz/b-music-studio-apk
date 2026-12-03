package com.beatdocs.bmusic;

/** In-place radix-2 FFT for the separator and beat tracker. */
final class RadixFft {
    private final int N;
    private final float[] cos,sin;
    private final int[] reverse;
    RadixFft(int size){
        N=size;cos=new float[N/2];sin=new float[N/2];reverse=new int[N];
        int shift=32-Integer.numberOfTrailingZeros(N);
        for(int i=0;i<N;i++){
            reverse[i]=Integer.reverse(i) >>> shift;
            if(i<N/2){double theta=2*Math.PI*i/N;cos[i]=(float)Math.cos(theta);sin[i]=(float)Math.sin(theta);}
        }
    }
    void transform(float[] r,float[] im,boolean inverse){
        for(int i=0;i<N;i++){
            int j=reverse[i];
            if(j>i){float v=r[i];r[i]=r[j];r[j]=v;v=im[i];im[i]=im[j];im[j]=v;}
        }
        for(int width=2;width<=N;width*=2){
            int half=width/2, step=N/width;
            for(int base=0;base<N;base+=width){
                for(int j=0;j<half;j++){
                    int left=base+j,right=left+half,k=j*step;
                    float c=cos[k],s=inverse?sin[k]:-sin[k];
                    float a=r[right]*c-im[right]*s,b=r[right]*s+im[right]*c;
                    r[right]=r[left]-a;im[right]=im[left]-b;r[left]+=a;im[left]+=b;
                }
            }
        }
    }
}
