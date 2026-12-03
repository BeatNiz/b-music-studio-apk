package com.beatdocs.bmusic;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.*;
import org.json.JSONObject;
import java.io.*;
import java.nio.file.Files;
import java.util.UUID;

/** One foreground audio operation at a time, with an on-disk retry and publication record. */
public final class AudioWork extends Service {
    private static final String CHANNEL="audio-work";
    private static volatile AudioWork active;
    private volatile NativeAudio operation;
    private volatile Thread thread;
    private volatile boolean cancelled,interruptedBySystem;
    private final Handler main=new Handler(Looper.getMainLooper());
    private static SharedPreferences journal(Context c){return c.getSharedPreferences("audio-work",0);}
    private static Track source(JSONObject j){
        if(!j.has("ref"))return null;
        String ref=j.optString("ref");Track t=new Track(j.optString("title"),j.optString("artist"),(ref.equals("demo")||Track.DEMO_ID.equals(ref))?null:Uri.parse(ref));
        t.reference=ref;return t;
    }
    static void begin(Studio ui,NativeAudio task,Edition edition){
        SharedPreferences p=journal(ui);
        if(p.contains("spec")){show(ui);return;}
        try{
            JSONObject j=new JSONObject();j.put("id",UUID.randomUUID().toString());j.put("format",task.format.name());j.put("url",task.url);
            if(task instanceof KaraokeVideo)j.put("videoQuality",((KaraokeVideo)task).quality);
            Track t=task.track;
            if(t!=null){j.put("ref",t.reference);j.put("title",t.title);j.put("artist",t.artist);j.put("key",t.key);}
            if(task instanceof StemMix){StemMix mix=(StemMix)task;j.put("channel",mix.channel);j.put("level",mix.level);}
            if(edition!=null){j.put("size",edition.size);j.put("modified",edition.modified);}
            if(!p.edit().clear().putString("spec",j.toString()).putString("state","ready").commit())throw new IOException("Falta espacio.");
            launch(ui);
        }catch(Exception e){ui.toast("No se pudo iniciar: "+e.getMessage());}
    }
    private static File directory(Context c,JSONObject j){
        return j.has("videoQuality")?KaraokeVideo.folder(c):Track.folder(j.has("url")?"Descargadas":"Modificadas");
    }
    private static File partial(File dir,JSONObject j)throws Exception{
        return new File(dir,".bms-"+UUID.fromString(j.getString("id"))+(j.has("videoQuality")?".mp4":".mp3"));
    }
    static void launch(Studio ui){
        try{journal(ui).edit().putString("state","ready").putString("message","Preparando audio…").commit();ui.startForegroundService(new Intent(ui,AudioWork.class));ui.toast("Trabajo iniciado. Puedes salir de BMS.");}
        catch(RuntimeException e){journal(ui).edit().putString("state","error").putString("message","Android no permitió iniciar el trabajo.").commit();show(ui);}
    }
    static void show(Studio ui){
        SharedPreferences p=journal(ui);
        if(!p.contains("spec")){ui.toast("No hay trabajos pendientes.");return;}
        if("done".equals(p.getString("state",""))){deliver(ui);return;}
        StudioDialog.Builder box=ui.skin.dialog().setTitle("Trabajos de audio").setMessage(p.getString("message","Preparando audio…")).setNegativeButton("Cerrar",null);
        AudioWork running=active;
        if(running!=null){
            box.setPositiveButton("Cancelar trabajo",(d,i)->{if(active==running)running.cancelWork();});
            if(Build.VERSION.SDK_INT>=33 && ui.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=0)
                box.setNeutralButton("Activar notificaciones",(d,i)->ui.permitted(android.Manifest.permission.POST_NOTIFICATIONS,()->show(ui)));
        }
        else box.setPositiveButton("Reintentar",(d,i)->launch(ui)).setNeutralButton("Descartar",(d,i)->{
            if(active!=null)return;
            try{JSONObject spec=new JSONObject(p.getString("spec",""));
                partial(directory(ui,spec),spec).delete();
            }catch(Exception ignored){}
            p.edit().clear().commit();
        });
        StudioDialog dialog=box.create();dialog.show();
        if(running!=null)ui.h.post(new Runnable(){public void run(){
            if(!dialog.isShowing()||ui.isDestroyed())return;
            if(active!=running){dialog.dismiss();return;}
            dialog.setMessage(p.getString("message","Preparando audio…"));ui.h.postDelayed(this,750);
        }});
    }
    static void deliver(Studio ui){
        if(!ui.visible||ui.isFinishing()||ui.isDestroyed())return;
        SharedPreferences p=journal(ui);if(!"done".equals(p.getString("state","")))return;
        try{
            File file=new File(p.getString("output",""));JSONObject j=new JSONObject(p.getString("spec",""));
            if(!file.isFile())throw new IOException("La edición ya no está en la biblioteca.");
            if(j.has("videoQuality")){
                ui.browser.scan();
                p.edit().clear().commit();
                ui.skin.dialog().setTitle("Video guardado en Karaoke").setMessage(file.getName())
                    .setPositiveButton("Reproducir",(d,i)->VideoStage.play(ui,file)).setNegativeButton("Cerrar",null).show();
                return;
            }
            if(j.has("size")){
                Track t=source(j);File old=new File(Uri.parse(t.reference).getPath());
                if(old.isFile()&&old.length()==j.getLong("size")&&old.lastModified()==j.getLong("modified")){
                    Edition edit=new Edition(t,old);edit.apply(ui,file);
                }else ui.toast("El original cambió. Se guardó la edición como copia.");
            }
            p.edit().clear().commit();ui.browser.scan();ui.files.imported(file,null,false);
        }catch(Exception e){p.edit().clear().commit();ui.toast("Revisa la biblioteca: "+e.getMessage());}
    }
    private Notification notification(String text){
        PendingIntent open=PendingIntent.getActivity(this,711,new Intent(this,Studio.class),PendingIntent.FLAG_IMMUTABLE);
        PendingIntent cancel=PendingIntent.getService(this,712,new Intent(this,AudioWork.class).setAction("cancel"),PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this,CHANNEL).setSmallIcon(R.drawable.studio_status).setContentTitle("B-Music Studio · Trabajo de audio")
            .setContentText(text).setOnlyAlertOnce(true).setOngoing(true).setContentIntent(open).addAction(0,"Cancelar",cancel).build();
    }
    public int onStartCommand(Intent intent,int flags,int startId){
        if(intent!=null&&"cancel".equals(intent.getAction())){if(thread!=null)cancelWork();else stopSelf();return START_NOT_STICKY;}
        if(thread!=null)return START_NOT_STICKY;
        SharedPreferences p=journal(this);
        try{
            JSONObject j=new JSONObject(p.getString("spec",""));
            getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CHANNEL,"Trabajos de audio",NotificationManager.IMPORTANCE_LOW));
            int type=j.has("url")||Build.VERSION.SDK_INT<35?ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC:ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING;
            startForeground(711,notification("Preparando audio…"),type);
            active=this;thread=new Thread(()->execute(j,p),"BMS-trabajo");thread.start();
        }catch(Exception e){p.edit().putString("state","error").putString("message","No se pudo iniciar el trabajo.").commit();stopSelf();}
        return START_NOT_STICKY;
    }
    private synchronized void cancelWork(){cancelled=true;Thread t=thread;if(t!=null)t.interrupt();NativeAudio op=operation;if(op!=null)new Thread(op::disconnect).start();}
    private void execute(JSONObject j,SharedPreferences p){
        File dir=directory(this,j),temp=null;
        PowerManager.WakeLock wake=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"BMusic:AudioWork");
        String result="";boolean ok=false;
        try{
            wake.acquire(35*60*1000L);TrackTrash.mkdir(dir);temp=partial(dir,j);
            File dest=p.contains("output")?new File(p.getString("output","")):null;
            if(dest==null||!dest.isFile()||temp.exists()||!p.getString("digest","").equals(LibraryBackup.digest(dest))){
                Track t=source(j);
                operation=j.has("videoQuality")?new KaraokeVideo(this,j.getString("url"),j.getString("videoQuality")):j.has("channel")?new StemMix(this,t,j.getInt("channel"),j.getInt("level"),0,0):
                    new NativeAudio(this,j.optString("url",null),t,NativeAudio.Format.valueOf(j.getString("format")));
                operation.progress=m->{p.edit().putString("message",m).apply();getSystemService(NotificationManager.class).notify(711,notification(m));};
                try(InputStream in=operation.open();FileOutputStream out=new FileOutputStream(temp)){
                    byte[] buf=new byte[65536];int n;while((n=in.read(buf))!=-1){if(cancelled)throw new InterruptedIOException();out.write(buf,0,n);}
                    out.getFD().sync();
                }
                if(temp.length()!=operation.length)throw new IOException("Audio incompleto.");if(j.has("videoQuality"))KaraokeVideo.verify(temp);else SongFiles.checkAudio(temp);
                String name=new File(operation.name).getName();int dot=name.lastIndexOf('.');
                String hash=LibraryBackup.digest(temp);
                synchronized(this){
                    if(cancelled)throw new InterruptedIOException();
                    dest=new File(dir,name);
                    for(int i=2;dest.exists();i++)dest=new File(dir,name.substring(0,dot)+" ("+i+")"+name.substring(dot));
                    if(!p.edit().putString("output",dest.getPath()).putString("digest",hash).commit())throw new IOException("No se pudo registrar el destino.");
                    Files.move(temp.toPath(),dest.toPath());
                }
            }
            if(j.has("ref"))Versions.saved(this,j.getString("ref"),dest);
            if(!j.has("videoQuality"))MediaScannerConnection.scanFile(this,new String[]{dest.getPath()},null,null);ok=true;
        }catch(Exception e){result=cancelled?"Trabajo cancelado.":(e.getMessage()==null?"Trabajo interrumpido.":e.getMessage());}
        finally{
            if(operation!=null)operation.disconnect();if(temp!=null)temp.delete();if(wake.isHeld())wake.release();
            if(ok)p.edit().putString("state","done").commit();else if(interruptedBySystem)p.edit().putString("state","error").putString("message","Android interrumpió el trabajo. Puedes reintentarlo.").commit();else if(cancelled)p.edit().clear().commit();
            else p.edit().putString("state","error").putString("message",result).commit();
            main.post(()->{if(active==this)active=null;stopForeground(STOP_FOREGROUND_REMOVE);stopSelf();Playback player=Playback.shared;
                if(player!=null&&player.screen!=null&&player.screen.visible){if("done".equals(p.getString("state","")))deliver(player.screen);else if(p.contains("spec"))show(player.screen);}
            });
        }
    }
    @Override public void onTimeout(int startId,int type){interruptedBySystem=true;cancelWork();stopSelf();}
    @Override public void onDestroy(){if(active==this){interruptedBySystem=true;cancelWork();}super.onDestroy();}
    public IBinder onBind(Intent intent){return null;}
}
