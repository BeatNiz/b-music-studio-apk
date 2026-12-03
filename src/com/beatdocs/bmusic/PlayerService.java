package com.beatdocs.bmusic;

import android.app.*;
import android.content.*;
import android.media.*;
import android.os.*;
import android.view.KeyEvent;
import android.widget.RemoteViews;

public final class PlayerService extends Service {
    static PlayerService active;
    Playback playback;
    PowerManager.WakeLock lock;
    ComponentName keys;
    RemoteControlClient remote;
    AudioManager audio;
    private int immutable(){return Build.VERSION.SDK_INT>=23?PendingIntent.FLAG_IMMUTABLE:0;}
    private android.media.session.MediaSession session;
    public void onCreate(){
        super.onCreate();active=this;playback=Playback.get(this);audio=playback.engine.audio;
        lock=((PowerManager)getSystemService(POWER_SERVICE)).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"BMusic:Player");
        if(Build.VERSION.SDK_INT>=26){
            NotificationManager nm=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
            nm.createNotificationChannel(new NotificationChannel("practice","Reproducción",NotificationManager.IMPORTANCE_LOW));
        }
        if(Build.VERSION.SDK_INT>=21){
            session=new android.media.session.MediaSession(this,"BMS");
            session.setCallback(new android.media.session.MediaSession.Callback(){
                public void onPause(){playback.engine.pause();}
                public void onPlay(){playback.engine.play();}
                public void onSkipToNext(){playback.advance(true);}
            });session.setActive(true);return;
        }
        keys=new ComponentName(this,MediaKeys.class);
        audio.registerMediaButtonEventReceiver(keys);
        PendingIntent receiver=PendingIntent.getBroadcast(this,0,new Intent(Intent.ACTION_MEDIA_BUTTON).setComponent(keys),0);
        remote=new RemoteControlClient(receiver);
        remote.setTransportControlFlags(RemoteControlClient.FLAG_KEY_MEDIA_PAUSE|RemoteControlClient.FLAG_KEY_MEDIA_NEXT);
        audio.registerRemoteControlClient(remote);
    }
    public int onStartCommand(Intent intent,int flags,int id){
        if(intent!=null && "pause".equals(intent.getAction()))playback.engine.pause();
        if(intent!=null && "next".equals(intent.getAction()))playback.advance(true);
        if(playback.engine.playing){if(!lock.isHeld())lock.acquire();refresh();}else stopSelf();
        return START_NOT_STICKY;
    }
    void refresh(){
        Engine e=playback.engine;if(e.track==null||!e.playing)return;
        RemoteViews view=new RemoteViews(getPackageName(),id("player_note","layout"));
        view.setTextViewText(id("song","id"),e.track.title);
        for(String cmd:new String[]{"pause","next"}){
            PendingIntent action=PendingIntent.getService(this,0,new Intent(this,PlayerService.class).setAction(cmd),immutable());
            view.setOnClickPendingIntent(id(cmd,"id"),action);
        }
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,Studio.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),immutable());
        Notification.Builder builder=Build.VERSION.SDK_INT>=26?new Notification.Builder(this,"practice"):new Notification.Builder(this);
        Notification note=builder.setContentTitle(e.track.title).setSmallIcon(R.drawable.studio_status)
            .setContent(view).setContentIntent(open).setOngoing(true).getNotification();
        startForeground(1,note);
        if(Build.VERSION.SDK_INT>=21){
            session.setPlaybackState(new android.media.session.PlaybackState.Builder().setActions(518)
                .setState(android.media.session.PlaybackState.STATE_PLAYING,e.pos(),e.speed/100f).build());return;
        }
        remote.setPlaybackState(RemoteControlClient.PLAYSTATE_PLAYING);
        remote.editMetadata(true).putString(MediaMetadataRetriever.METADATA_KEY_TITLE,e.track.title)
            .putString(MediaMetadataRetriever.METADATA_KEY_ARTIST,e.track.artist).apply();
    }
    int id(String name,String type){return getResources().getIdentifier(name,type,getPackageName());}
    public IBinder onBind(Intent intent){return null;}
    public void onDestroy(){
        if(lock.isHeld())lock.release();
        if(Build.VERSION.SDK_INT>=21)session.release();
        else {
        remote.setPlaybackState(RemoteControlClient.PLAYSTATE_STOPPED);
        audio.unregisterRemoteControlClient(remote);audio.unregisterMediaButtonEventReceiver(keys);}
        stopForeground(true);active=null;super.onDestroy();
    }
}
