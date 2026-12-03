package com.beatdocs.bmusic;

import java.util.Arrays;

/** Beat This! frontend: 22.05 kHz, centered Hann frames and 128 Slaney mel bands. */
final class BeatFeatures {
    private static final int N=1024, BANDS=128, HOP=441;
    private final RadixFft fft=new RadixFft(N);
    private final float[] hann=new float[N],real=new float[N],imag=new float[N];
    private final int[] left=new int[N/2+1];
    private final float[] fraction=new float[left.length];
    BeatFeatures(){
        for(int i=0;i<N;i++)hann[i]=(float)(.5-.5*Math.cos(2*Math.PI*i/N));
        double low=.45, high=15+Math.log(11)*27/Math.log(6.4);
        double[] centers=new double[BANDS+2];
        for(int i=0;i<centers.length;i++){
            double m=low+(high-low)*i/(BANDS+1);
            centers[i]=m<15?m*200/3:1000*Math.exp((m-15)*Math.log(6.4)/27);
        }
        for(int k=0;k<left.length;k++){
            double hz=k*22050.0/N;int j=0;
            while(j+1<centers.length && centers[j+1]<=hz)j++;
            left[k]=j-1;
            if(hz<centers[0] || j>=centers.length-1){left[k]=-2;continue;}
            fraction[k]=(float)((hz-centers[j])/(centers[j+1]-centers[j]));
        }
    }
    float[] compute(float[] samples,int count){
        int frames=count/HOP+1;float[] mel=new float[frames*BANDS];
        for(int f=0;f<frames;f++){
            for(int j=0;j<N;j++){
                int i=f*HOP+j-N/2;
                if(i<0)i=-i;
                if(i>=count)i=2*count-i-2;
                real[j]=samples[i]*hann[j];
            }
            Arrays.fill(imag,0);fft.transform(real,imag,false);
            int row=f*BANDS;
            for(int k=0;k<left.length;k++){
                int m=left[k];if(m == -2)continue;
                float mag=(float)Math.sqrt(real[k]*real[k]+imag[k]*imag[k])/32;
                if(m>=0)mel[row+m]+=mag*(1-fraction[k]);
                if(m+1<BANDS)mel[row+m+1]+=mag*fraction[k];
            }
            for(int m=row;m<row+BANDS;m++)mel[m]=(float)Math.log1p(1000*mel[m]);
        }
        return mel;
    }
}
