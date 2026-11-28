package com.beatdocs.bmusic;

import android.os.Debug;
import android.os.SystemClock;

/** Give other apps CPU time during offline render/analysis. */
final class WorkPacer {
    private long wall=SystemClock.elapsedRealtime(),cpu=Debug.threadCpuTimeNanos();
    void yieldIfNeeded(){
        long now=SystemClock.elapsedRealtime();
        if(now-wall<80)return;
        long used=(Debug.threadCpuTimeNanos()-cpu)/1000000L;
        long wait=used*3/2-(now-wall);
        if(wait>0)SystemClock.sleep(Math.min(100,wait));
        wall=SystemClock.elapsedRealtime();cpu=Debug.threadCpuTimeNanos();
    }
}
