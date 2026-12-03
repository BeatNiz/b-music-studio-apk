package com.beatdocs.bmusic;

import java.util.Arrays;
import org.json.JSONArray;
import org.json.JSONException;

/** Recorded beat positions in the source timeline; playback speed never changes them. */
final class PulseMap {
    final int[] times;
    final int bpm;
    PulseMap(int[] times) {
        this.times=times;
        int[] intervals=new int[times.length-1];
        for(int i=0;i<intervals.length;i++)intervals[i]=times[i+1]-times[i];
        Arrays.sort(intervals);
        // Estimate the reference tempo from a cluster of durations. Quantisation
        // to 20 ms frames and occasionally missing a beat skew a raw median.
        int[] histogram=new int[87];
        for(int ms:intervals){int bin=Math.round(ms/20f);if(bin>=10 && bin<histogram.length)histogram[bin]++;}
        double best=0,bestPeriod=intervals[intervals.length/2];
        for(int candidate=35;candidate<=240;candidate++){
            double period=60000.0/candidate,score=0,tolerance=Math.max(27,.09*period);
            for(int i=10;i<histogram.length;i++){
                double gap=i*20.0;
                double direct=Math.max(0,1-Math.pow((gap-period)/tolerance,2));
                double missed=Math.max(0,1-Math.abs(gap-2*period)/(2*tolerance));
                score+=histogram[i]*(direct+.32*missed);
            }
            if(score>best){best=score;bestPeriod=period;}
        }
        bpm=Math.max(35,Math.min(240,(int)Math.round(60000/bestPeriod)));
    }
    String encode(){
        JSONArray values=new JSONArray();
        for(int ms:times)values.put(ms);
        return values.toString();
    }
    static PulseMap decode(String text){
        if(text.isEmpty())return null;
        try{
            JSONArray values=new JSONArray(text);
            if(values.length()<4)return null;
            int[] times=new int[values.length()];
            for(int i=0;i<times.length;i++){
                times[i]=values.getInt(i);
                if(times[i]<0 || (i>0 && times[i]<=times[i-1]))return null;
            }
            return new PulseMap(times);
        }catch(JSONException invalid){return null;}
    }
    int tempoAt(int time){
        int right=Math.max(1,Math.min(times.length-1,firstAt(time,1)));
        int gap=times[right]-times[right-1];
        return gap<250 || gap>1700?bpm:Math.round(60000f/gap);
    }
    int size(int division){return (times.length-1)*division+1;}
    int position(int index,int division){
        int i=index/division;
        if(index%division==0)return times[i];
        int gap=times[i+1]-times[i];
        // Never insert an eighth note halfway through a rest.
        return gap>1800?times[i+1]:times[i]+gap/2;
    }
    int firstAt(int time,int division){
        int lo=0,hi=size(division);
        while(lo<hi){
            int mid=(lo+hi)>>>1;
            if(position(mid,division)<time)lo=mid+1;else hi=mid;
        }
        return lo;
    }
}
