package com.beatdocs.bmusic;
import android.app.*;import android.content.*;import android.os.*;import android.net.Uri;
import java.io.*;import java.nio.file.*;import java.util.*;
public class StageCheck extends Instrumentation{
 Bundle report=new Bundle();
 public void onCreate(Bundle b){super.onCreate(b);start();}
 public void onStart(){int code=0;try{
 for(String name:new String[]{"ensayo","reserva","nota","flat","sharp","standard","piano","piano_low","piano_high"}){Context ctx=getTargetContext();File f=File.createTempFile("chord-",".wav",ctx.getCacheDir());
 try(InputStream in=getContext().getAssets().open(name+".wav")){Files.copy(in,f.toPath(),StandardCopyOption.REPLACE_EXISTING);}
 try{long t=SystemClock.elapsedRealtime();TreeMap<Integer,String> marks=new ChordScan(ctx,new Track(name,"QA",Uri.fromFile(f))).scan();report.putString(name,marks.toString());report.putLong(name+"_ms",SystemClock.elapsedRealtime()-t);}finally{f.delete();}}
 code=-1;}catch(Throwable t){report.putString("error",android.util.Log.getStackTraceString(t));}finish(code,report);}
}

