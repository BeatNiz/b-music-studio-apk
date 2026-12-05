package com.beatdocs.bmusic;
import android.app.*;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.media.AudioManager;
import android.media.audiofx.Equalizer;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;

public final class Studio extends Activity {
    final Karaoke karaoke=new Karaoke(this);
    Tutorial tutorial; SongFiles files; Skin skin; Desk desk; StudioSettings settings;
    final ArrayList<Track> tracks=new ArrayList<Track>(),shown=new ArrayList<Track>();
    SharedPreferences prefs; Engine e; ListView list; TextView title,artist,clock,marks,status;
    ImageButton play; Button loop,save,filter,eqButton,tempo,tone,lower,raise; SeekBar seek; boolean onlySaved,dragging; Handler h=new Handler();
    LibraryPanel browser; Playback playback; Practice practice; Mixer mixer; Vocal vocal; int clockSecond=-1,totalMs;
    int cachePercent=-1;
    final Runnable pulse=new Runnable(){public void run(){
        syncBack();desk.offerTrackHint();
        if(e.prepared&&!dragging){
            int at=e.pos(),second=at/1000;
            if(e.cached.job!=null){
                int percent=(int)(e.cached.job.position*100L/Math.max(1,totalMs));
                if(percent!=cachePercent){clock.setText("Preparando · "+percent+" %");cachePercent=percent;}
                clockSecond=-1;
            }else {
                if(second!=clockSecond||cachePercent>=0){
                    clock.setText(time(at)+"  /  "+time(totalMs));
                    clockSecond=second;cachePercent=-1;
                }
                if(seek.getProgress()!=at)seek.setProgress(at);
            }
            practice.showCue(at);karaoke.update(at);
        }
        int interval=e.playing && karaoke.stage!=null?100:e.playing && seek.isShown()?Math.max(80,Math.min(250,totalMs/Math.max(1,seek.getWidth()))):400;
        h.postDelayed(this,interval);
    }};
    int dp(int n){return (int)(getResources().getDisplayMetrics().density*n+.5);}
    LinearLayout box(int orientation){LinearLayout v=new LinearLayout(this);v.setOrientation(orientation);return v;}
    TextView label(String s,int size,int color){TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);v.setGravity(Gravity.CENTER_VERTICAL);return v;}
    Button button(LinearLayout row,String text,Runnable action){
        Button b=new Button(skin.context);b.setText(text);skin.button(b,skin.soft,skin.line,skin.text,8);
        b.setOnClickListener(v->action.run());
        boolean vertical=row.getOrientation()==LinearLayout.VERTICAL;
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(vertical?-1:-2,-2);
        if(vertical)p.topMargin=dp(5);else if(row.getChildCount()>0)p.leftMargin=dp(6);
        row.addView(b,p);return b;
    }
    void pad(View v,int n){int d=dp(n);v.setPadding(d,d,d,d);}
    static String time(int ms){int sec=ms/1000%60;return ms/60000+":"+(sec<10?"0":"")+sec;}
    private Runnable afterPermission;
    boolean permitted(String permission,Runnable retry){
        if(Build.VERSION.SDK_INT<23 || checkSelfPermission(permission)==0)return true;
        afterPermission=retry;requestPermissions(new String[]{permission},81);return false;
    }
    @Override public void onRequestPermissionsResult(int code,String[] perms,int[] results){
        super.onRequestPermissionsResult(code,perms,results);
        if(code==81){Runnable retry=afterPermission;afterPermission=null;
            if(results.length>0 && results[0]==0 && retry!=null)retry.run();
            else toast("Puedes habilitar el permiso en los ajustes de Android.");}
    }
    public void onCreate(Bundle state){
        prefs=getSharedPreferences("practice",0);
        boolean dark=prefs.getBoolean(StudioSettings.DARK,false);
        setTheme(dark?R.style.StudioNight:R.style.StudioTheme);
        super.onCreate(state);
        playback=Playback.get(this);e=playback.engine;practice=new Practice(this);
        mixer=new Mixer(this);vocal=new Vocal(this);browser=new LibraryPanel(this);queue=new QueuePanel(this);
        files=new SongFiles(this);files.restorePicker(state);karaoke.restorePicker(state);settings=new StudioSettings(this);setVolumeControlStream(AudioManager.STREAM_MUSIC);
        tutorial=new Tutorial(this,state);buildDesk(dark);
        if(Build.VERSION.SDK_INT>=35){
            View content=findViewById(android.R.id.content);
            content.setOnApplyWindowInsetsListener((v,insets)->{
                android.graphics.Insets bars=insets.getInsets(android.view.WindowInsets.Type.systemBars()|android.view.WindowInsets.Type.displayCutout()|android.view.WindowInsets.Type.ime());
                v.setPadding(bars.left,bars.top,bars.right,bars.bottom);return insets;
            });
            content.requestApplyInsets();
        }
        settings.applyDisplay();playback.screen=this;
        if(e.track!=null){displayTrack(e.track);if(e.prepared)ready();}
        tracks.add(Track.demo());refresh();browser.observe();browser.scan();
        if(state==null)sharedAudio(getIntent());
        tutorial.offer(getIntent());
    }
    private void buildDesk(boolean dark){
        skin=new Skin(this,dark);desk=new Desk(this);tutorial.bind();settings.applySounds(desk.root);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){dragging=true;}public void onProgressChanged(SeekBar s,int v,boolean user){if(user)clock.setText(time(v));}public void onStopTrackingTouch(SeekBar s){dragging=false;clockSecond=-1;e.seek(s.getProgress());tutorial.done(Lesson.SEEK);}});
    }
    void changeTheme(boolean dark){
        boolean pane=desk.showPlayer;boolean singing=karaoke.panel!=null;if(singing)karaoke.close();
        int first=list.getFirstVisiblePosition(),top=list.getChildCount()==0?0:list.getChildAt(0).getTop();
        int scrollY=desk.scroll.getScrollY();
        CharSequence cue=practice.lyric.getText();int cueVisibility=practice.lyric.getVisibility();
        android.graphics.drawable.Drawable cover=desk.sleeve.getDrawable();
        boolean offered=desk.resumeRehearsal.getVisibility()==View.VISIBLE;
        buildDesk(dark);if(offered)showLast();desk.pane(pane);refresh();list.setSelectionFromTop(first,top);
        if(e.track!=null){
            title.setText(e.track.title);artist.setText(e.track.artist);
            desk.sleeve.setImageDrawable(cover);browser.cover(e.track,desk.sleeve);
            if(e.prepared){totalMs=e.duration();seek.setMax(totalMs);seek.setProgress(e.pos());}
            practice.lyric.setText(cue);practice.lyric.setVisibility(cueVisibility);
            updateTransport();
        }
        clockSecond=-1;cachePercent=-1;
        if(singing)karaoke.show();
        final ScrollView scroll=desk.scroll;scroll.post(()->scroll.scrollTo(0,scrollY));
    }
    final Versions versions=new Versions(this);
    QueuePanel queue;
    @Override protected void onNewIntent(android.content.Intent intent){
        super.onNewIntent(intent);setIntent(intent);sharedAudio(intent);tutorial.offer(intent);
    }
    private void sharedAudio(android.content.Intent intent){
        if(android.content.Intent.ACTION_SEND_MULTIPLE.equals(intent.getAction())){
            skin.dialog().setTitle("Importar pistas compartidas").setMessage("¿Añadir los audios seleccionados a Mi biblioteca?")
                .setNegativeButton("Cancelar",null).setPositiveButton("Importar",(d,i)->files.selection(intent)).show();return;
        }
        android.os.Parcelable stream;
        if(android.content.Intent.ACTION_SEND.equals(intent.getAction()))stream=intent.getParcelableExtra(android.content.Intent.EXTRA_STREAM);
        else if(android.content.Intent.ACTION_VIEW.equals(intent.getAction()))stream=intent.getData();
        else return;
        if(stream instanceof android.net.Uri)skin.dialog().setTitle("Importar canción")
            .setMessage("¿Guardar una copia del audio compartido en tu biblioteca?")
            .setNegativeButton("Cancelar",null).setPositiveButton("Importar",(d,i)->files.receive((android.net.Uri)stream)).show();
    }
    protected void onActivityResult(int request,int result,android.content.Intent data){
        super.onActivityResult(request,result,data);
        if(request==AccountRoom.REQUEST){queue=new QueuePanel(this);browser.scan();return;}
        if(LibraryBackup.handles(request)){if(result==RESULT_OK&&data!=null&&data.getData()!=null)LibraryBackup.selected(this,request,data.getData());return;}
        if(request==Karaoke.READ_LYRICS || request==Karaoke.WRITE_LYRICS){
            karaoke.documentResult(request,result==RESULT_OK && data!=null?data.getData():null);return;
        }
        if(request==SongFiles.PICK_AUDIO && result==RESULT_OK && data!=null)files.selection(data);
        if(request==SongFiles.PICK_KARAOKE && result==RESULT_OK && data!=null && data.getData()!=null)files.remote(new KaraokeSong(this,data.getData()));
        if(request==SongFiles.SAVE_AUDIO)files.saveResult(result==RESULT_OK && data!=null?data.getData():null);
        if(request==VideoImport.REQUEST && result==RESULT_OK && data!=null && data.getData()!=null)VideoImport.receive(this,data.getData());
        if(request==47&&result==RESULT_OK&&data!=null&&data.getData()!=null)browser.video(data.getData());
    }
    final ArrayList<StudioDialog> popups=new ArrayList<StudioDialog>();
    private TextView notice;
    private final Runnable hideNotice=()->{
        if(notice!=null && notice.getParent() instanceof ViewGroup)
            ((ViewGroup)notice.getParent()).removeView(notice);
        notice=null;
    };
    void toast(String message){
        h.removeCallbacks(hideNotice);hideNotice.run();
        if(isFinishing() || skin==null)return;
        Window window=popups.isEmpty()?getWindow():popups.get(popups.size()-1).getWindow();
        View host=window.findViewById(android.R.id.content);
        if(!(host instanceof FrameLayout))return;
        FrameLayout frame=(FrameLayout)host;
        notice=label(message,15,skin.surface);notice.setGravity(Gravity.CENTER);
        notice.setBackgroundDrawable(skin.shape(skin.text,0,12));
        notice.setPadding(dp(18),dp(10),dp(18),dp(10));
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
        lp.setMargins(dp(12),0,dp(12),dp(12));frame.addView(notice,lp);
        notice.sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED);
        h.postDelayed(hideNotice,3200);
    }
    @Override protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);tutorial.save(state);files.savePicker(state);karaoke.savePicker(state);}
    private Runnable practiceOrigin;
    String rehearsalList="";
    void openFromList(Track t,String name,Runnable origin){
        openFrom(t,true,()->{rehearsalList="";refresh();origin.run();});
        rehearsalList=name;refresh();
    }
    private Object backCallback;
    void syncBack(){
        if(android.os.Build.VERSION.SDK_INT<33 || desk==null || isDestroyed())return;
        boolean needed=practiceOrigin!=null || karaoke.panel!=null || tutorial.active() || (!desk.wide() && desk.showPlayer);
        if(needed && backCallback==null){
            android.window.OnBackInvokedCallback cb=this::onBackPressed;
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT,cb);backCallback=cb;
        }else if(!needed && backCallback!=null){
            getOnBackInvokedDispatcher().unregisterOnBackInvokedCallback((android.window.OnBackInvokedCallback)backCallback);backCallback=null;
        }
    }
    void openFrom(Track track,boolean play,Runnable origin){open(track,play);practiceOrigin=origin;syncBack();}
    void openFromLibrary(Track track){
        if(!rehearsalList.isEmpty()){
            Runnable origin=practiceOrigin;String name=rehearsalList;boolean singing=karaoke.panel!=null;
            openFrom(track,settings.playOnSelect(),origin);rehearsalList=name;refresh();if(singing)karaoke.follow(track);return;
        }
        int first=list.getFirstVisiblePosition(),offset=list.getChildCount()==0?0:list.getChildAt(0).getTop();
        String anchor=first>=0&&first<shown.size()?shown.get(first).reference:"";
        boolean karaokeOpen=karaoke.panel!=null;
        openFrom(track,settings.playOnSelect(),()->{
            desk.pane(false);
            if(desk.wide()&&desk.collapsed){desk.collapsed=false;desk.visibility();}
            int index=first;for(int i=0;i<shown.size();i++)if(anchor.equals(shown.get(i).reference)){index=i;break;}
            list.setSelectionFromTop(index,offset);
        });
        if(karaokeOpen)karaoke.follow(track);
    }
    @Override public void onBackPressed(){
        if(karaoke.panel!=null){karaoke.close();return;}
        if(practiceOrigin!=null){Runnable back=practiceOrigin;practiceOrigin=null;desk.pane(false);back.run();syncBack();return;}
        if(tutorial.back())return;
        if(!desk.wide() && desk.showPlayer){desk.pane(false);return;}
        super.onBackPressed();
    }
    boolean valid(){if(!e.prepared)toast("Selecciona una pista primero.");return e.prepared;}
    public void onConfigurationChanged(android.content.res.Configuration c){super.onConfigurationChanged(c);desk.layout();if(karaoke.stage!=null)karaoke.stage.resize();tutorial.layoutChanged();}
    void refresh(){
        versions.rows.clear();
        if(!rehearsalList.isEmpty() && queue.lists.optJSONArray(rehearsalList)!=null){
            shown.clear();for(Track t:playback.available(queue.lists.optJSONArray(rehearsalList)))if(karaoke.panel==null||browser.karaokeTrack(t))shown.add(t);status.setText(shown.size()+" pistas");desk.filterChanged();return;
        }
        shown.clear();for(Track t:tracks)if((karaoke.panel==null||browser.karaokeTrack(t))&&browser.includes(t)&&(!onlySaved||prefs.getBoolean("star"+t.key,false)))shown.add(t);
        if(karaoke.panel!=null&&!onlySaved){
            for(Track t:browser.documents)if(browser.includes(t)&&!prefs.getBoolean("hidden:"+t.reference,false))shown.add(t);
            for(Track t:browser.videos)if(browser.includes(t))shown.add(t);
        }
        boolean grouped=prefs.getBoolean("library.grouped",true);
        shown.sort((a,b)->{int c=grouped?a.categoryName().compareToIgnoreCase(b.categoryName()):0;return c!=0?c:a.title.compareToIgnoreCase(b.title);});
        int files=shown.size();versions.collapse(shown);
        String fileCount=files+(files==1?" archivo":" archivos");
        status.setText(shown.size()==files?fileCount:shown.size()+(shown.size()==1?" canción · ":" canciones · ")+fileCount);desk.filterChanged();
    }
    void showLast(){
        LastRehearsal last=new LastRehearsal(prefs);
        boolean show=!last.reference.isEmpty() && !e.playing && (e.prepared || e.player==null);
        if(show)desk.resumeRehearsal.setText(last.label());
        desk.resumeRehearsal.setVisibility(show?View.VISIBLE:View.GONE);
    }
    void resumeLast(){
        LastRehearsal last=new LastRehearsal(prefs);
        Track t=playback.byReference.get(last.reference);
        if(t==null){toast("La pista aún no está en la biblioteca. Comprueba que esté disponible.");return;}
        practiceOrigin=null;rehearsalList="";
        playback.open(t,false,last);
        desk.pane(true);
    }
    void open(Track t){open(t,true);}
    void open(Track t,boolean startPlaying){practiceOrigin=null;rehearsalList="";playback.open(t,startPlaying);desk.pane(true);}
    void displayTrack(Track t){desk.resumeRehearsal.setVisibility(View.GONE);soundPanel.close();karaoke.close();clockSecond=-1;desk.sleeve.setImageResource(Skin.SLEEVES[Skin.sleeve(t)]);browser.cover(t,desk.sleeve);title.setText(t.title);artist.setText(t.artist);desk.update();seek.setProgress(0);practice.load();}
    void persist(){playback.remember();prefs.edit().putInt("A"+e.track.key,e.a).putInt("B"+e.track.key,e.b).apply();changed();}
    public void ready(){totalMs=e.duration();seek.setMax(totalMs);changed();karaoke.trackReady();}
    public void changed(){
        if(e.playing)desk.resumeRehearsal.setVisibility(View.GONE);
        updateTransport();soundPanel.playState();tutorial.transportChanged();
    }
    private void updateTransport(){
        tone.setText((e.semitones==0&&e.cents==0?"Original":(e.semitones>0?"+":"")+e.semitones)+(e.cents==0?"":" ("+(e.cents>0?"+":"")+e.cents+" ¢)"));
        if(e.semitones!=0 || e.cents!=0)tone.append(" · Restablecer");
        tempo.setText(e.speed==100?"Normal · 100 %":e.speed+" %");
        loop.setText(e.repeatAB?"Quitar repetición":"Repetir");desk.update();
    }
    public void error(String msg){clock.setText(msg);changed();toast(msg);}
    final EqualizerPanel soundPanel=new EqualizerPanel(this);
    void equalizer(){if(valid())soundPanel.show();}
    boolean visible;
    @Override protected void onStart(){super.onStart();showLast();}
    protected void onResume(){super.onResume();visible=true;h.post(()->AudioWork.deliver(this));h.post(pulse);}
    protected void onPause(){playback.remember();visible=false;vocal.latency.cancel();h.removeCallbacks(pulse);practice.cancelCount();mixer.stop();vocal.halt();vocal.compare.close();if(karaoke.partDesk!=null)karaoke.partDesk.dialog.dismiss();super.onPause();}
    protected void onDestroy(){karaoke.close();tutorial.detach();files.close();h.removeCallbacks(hideNotice);hideNotice.run();for(StudioDialog dialog:new ArrayList<StudioDialog>(popups))dialog.dismiss();browser.close();practice.cancelDetection();practice.cancelExport();mixer.stop();if(playback.screen==this){playback.screen=null;if(!e.playing){e.release();e.track=null;}}super.onDestroy();}
}
