package com.beatdocs.bmusic;
import android.content.*;
import android.view.KeyEvent;

public final class MediaKeys extends BroadcastReceiver {
    public void onReceive(Context context,Intent intent){
        KeyEvent key=intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT);
        if(key==null || key.getAction()!=KeyEvent.ACTION_DOWN || key.getRepeatCount()!=0)return;
        Playback p=Playback.shared;if(p==null)return;
        switch(key.getKeyCode()){
            case KeyEvent.KEYCODE_MEDIA_PLAY: p.engine.play();break;
            case KeyEvent.KEYCODE_MEDIA_PAUSE:case KeyEvent.KEYCODE_MEDIA_STOP:p.engine.pause();break;
            case KeyEvent.KEYCODE_HEADSETHOOK:case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:if(p.engine.playing)p.engine.pause();else p.engine.play();break;
            case KeyEvent.KEYCODE_MEDIA_NEXT:p.advance(true);break;
            default:return;
        }
        if(isOrderedBroadcast())abortBroadcast();
    }
}
