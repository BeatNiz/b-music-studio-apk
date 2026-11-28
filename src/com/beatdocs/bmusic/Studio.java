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
    Tutorial tutorial; SongFiles files; StudioBluetooth bluetooth; Skin skin; Desk desk; StudioSettings settings;
    final ArrayList<Track> tracks=new ArrayList<Track>(),shown=new ArrayList<Track>();
    SharedPreferences prefs; Engine e; ListView list; TextView title,artist,clock,marks,status;
    Button play,loop,save,filter,eqButton,tempo,tone,lower,raise; SeekBar seek; boolean onlySaved,dragging; Handler h=new Handler();
    LibraryPanel browser; Playback playback; Practice practice; Mixer mixer; Vocal vocal; int clockSecond=-1,totalMs;
    int cachePercent=-1;
    final Runnable pulse=new Runnable(){public void run(){
        if(e.prepared&&!dragging){
            int at=e.pos(),second=at/1000;
            if(e.cached.job!=null){
                int percent=(int)(e.cached.job.position*100L/Math.max(1,totalMs));
                if(percent!=cachePercent){clock.setText("Preparando · "+percent+" %");cachePercent=percent;}
                clockSecond=-1;
            }else if(second!=clockSecond||cachePercent>=0){
                clock.setText(time(at)+"  /  "+time(totalMs));seek.setProgress(at);
                clockSecond=second;cachePercent=-1;
            }else if(!e.playing && seek.getProgress()!=at){seek.setProgress(at);}
            practice.showCue(at);
        }
        h.postDelayed(this,e.playing?250:400);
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
    public void onCreate(Bundle state){
        prefs=getSharedPreferences("practice",0);
        boolean dark=prefs.getBoolean(StudioSettings.DARK,false);
        setTheme(dark?R.style.StudioNight:R.style.StudioTheme);
        super.onCreate(state);
        playback=Playback.get(this);e=playback.engine;practice=new Practice(this);
        mixer=new Mixer(this);vocal=new Vocal(this);browser=new LibraryPanel(this);queue=new QueuePanel(this);
        files=new SongFiles(this);bluetooth=new StudioBluetooth(this);settings=new StudioSettings(this);setVolumeControlStream(AudioManager.STREAM_MUSIC);
        tutorial=new Tutorial(this,state);buildDesk(dark);settings.applyDisplay();playback.screen=this;
        if(e.track!=null){displayTrack(e.track);if(e.prepared)ready();}
        tracks.add(Track.demo());refresh();browser.observe();browser.scan();
        if(state==null){sharedAudio(getIntent());tutorial.offer(getIntent());}
    }
    private void buildDesk(boolean dark){
        skin=new Skin(this,dark);desk=new Desk(this);tutorial.bind();settings.applySounds(desk.root);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onStartTrackingTouch(SeekBar s){dragging=true;}public void onProgressChanged(SeekBar s,int v,boolean user){if(user)clock.setText(time(v));}public void onStopTrackingTouch(SeekBar s){dragging=false;clockSecond=-1;e.seek(s.getProgress());tutorial.done(Lesson.SEEK);}});
    }
    void changeTheme(boolean dark){
        boolean pane=desk.showPlayer;
        int first=list.getFirstVisiblePosition(),top=list.getChildCount()==0?0:list.getChildAt(0).getTop();
        int scrollY=desk.scroll.getScrollY();
        CharSequence cue=practice.lyric.getText();int cueVisibility=practice.lyric.getVisibility();
        android.graphics.drawable.Drawable cover=desk.sleeve.getDrawable();
        buildDesk(dark);desk.pane(pane);refresh();list.setSelectionFromTop(first,top);
        if(e.track!=null){
            title.setText(e.track.title);artist.setText(e.track.artist);
            desk.sleeve.setImageDrawable(cover);browser.cover(e.track,desk.sleeve);
            if(e.prepared){totalMs=e.duration();seek.setMax(totalMs);seek.setProgress(e.pos());}
            practice.lyric.setText(cue);practice.lyric.setVisibility(cueVisibility);
            updateTransport();
        }
        clockSecond=-1;cachePercent=-1;
        final ScrollView scroll=desk.scroll;scroll.post(()->scroll.scrollTo(0,scrollY));
    }
    QueuePanel queue;
    @Override protected void onNewIntent(android.content.Intent intent){
        super.onNewIntent(intent);sharedAudio(intent);
    }
    private void sharedAudio(android.content.Intent intent){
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
        if(request==SongFiles.PICK_AUDIO && result==RESULT_OK && data!=null)files.receive(data.getData());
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
    @Override protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);tutorial.save(state);}
    @Override public void onBackPressed(){
        if(tutorial.back())return;
        if(!desk.wide() && desk.showPlayer){desk.pane(false);return;}
        super.onBackPressed();
    }
    boolean valid(){if(!e.prepared)toast("Selecciona una pista primero.");return e.prepared;}
    public void onConfigurationChanged(android.content.res.Configuration c){super.onConfigurationChanged(c);desk.layout();tutorial.layoutChanged();}
    void refresh(){
        shown.clear();for(Track t:tracks)if(browser.includes(t)&&(!onlySaved||prefs.getBoolean("star"+t.key,false)))shown.add(t);
        status.setText(shown.size()+(shown.size()==1?" canción":" canciones"));desk.filterChanged();
    }
    void open(Track t){open(t,true);}
    void open(Track t,boolean startPlaying){playback.open(t,startPlaying);desk.pane(true);}
    void displayTrack(Track t){clockSecond=-1;desk.sleeve.setImageResource(Skin.SLEEVES[Skin.sleeve(t)]);browser.cover(t,desk.sleeve);title.setText(t.title);artist.setText(t.artist);desk.update();play.setText("Cargando…");seek.setProgress(0);practice.load();}
    void persist(){prefs.edit().putInt("A"+e.track.key,e.a).putInt("B"+e.track.key,e.b).apply();changed();}
    public void ready(){totalMs=e.duration();seek.setMax(totalMs);changed();}
    public void changed(){
        updateTransport();tutorial.transportChanged();
    }
    private void updateTransport(){
        tone.setText((e.semitones==0&&e.cents==0?"Original":(e.semitones>0?"+":"")+e.semitones)+(e.cents==0?"":" ("+(e.cents>0?"+":"")+e.cents+" ¢)"));
        if(e.semitones!=0 || e.cents!=0)tone.append(" · Restablecer");
        tempo.setText(e.speed==100?"Normal · 100 %":e.speed+" %");play.setText(e.cached.job!=null?"Cancelar":e.playing?"Pausar":"Reproducir");
        loop.setText(e.repeatAB?"Quitar repetición":"Repetir");desk.update();
    }
    public void error(String msg){clock.setText(msg);changed();toast(msg);}
    void applyPreset(int i){try{if(i>=0)e.eq.usePreset((short)i);e.eq.setEnabled(i>=0);prefs.edit().putInt("eq",i).apply();}catch(RuntimeException ex){toast("El dispositivo rechazó el ajuste.");}}
    static void restoreBands(Equalizer effect,SharedPreferences p){
        short[] bounds=effect.getBandLevelRange();for(short i=0;i<effect.getNumberOfBands();i++)
            effect.setBandLevel(i,(short)Math.max(bounds[0],Math.min(bounds[1],p.getInt("band"+i,0))));
        effect.setEnabled(true);
    }
    void bands(){
        final Equalizer fx=e.eq;if(fx==null)return;
        LinearLayout panel=box(1);pad(panel,12);short[] bounds=fx.getBandLevelRange();
        for(short i=0;i<fx.getNumberOfBands();i++){final short band=i;
            panel.addView(label((fx.getCenterFreq(i)/1000)+" Hz",15,skin.text));SeekBar bar=new StudioSlider(this,false);
            bar.setContentDescription((fx.getCenterFreq(i)/1000)+" Hz");bar.setMax(bounds[1]-bounds[0]);bar.setProgress(fx.getBandLevel(i)-bounds[0]);panel.addView(bar);
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
                public void onStartTrackingTouch(SeekBar s){}public void onStopTrackingTouch(SeekBar s){}
                public void onProgressChanged(SeekBar s,int n,boolean user){if(user&&e.eq==fx)try{
                    fx.setBandLevel(band,(short)(bounds[0]+n));fx.setEnabled(true);
                    SharedPreferences.Editor edit=prefs.edit().putInt("eq",-2);
                    for(short j=0;j<fx.getNumberOfBands();j++)edit.putInt("band"+j,fx.getBandLevel(j));edit.apply();
                }catch(RuntimeException ex){toast("No se pudo ajustar la banda");}}
            });
        }ScrollView scroll=new ScrollView(this);scroll.addView(panel);
        skin.dialog().setTitle("Ecualizador por bandas").setView(scroll).setPositiveButton("Listo",null).show();
    }
    void equalizer(){if(!valid())return;if(e.eq==null){toast("Esta salida no ofrece ecualizador.");return;}try{String[] labels=new String[2+e.eq.getNumberOfPresets()];labels[0]="Desactivado";labels[labels.length-1]="Personalizar bandas";for(short i=1;i<labels.length-1;i++)labels[i]=e.eq.getPresetName((short)(i-1));skin.dialog().lesson(Lesson.EQ).setTitle("Ecualizador").setSingleChoiceItems(labels,prefs.getInt("eq",-1)+1,(d,i)->{d.dismiss();if(i==labels.length-1)bands();else applyPreset(i-1);}).show();}catch(RuntimeException ex){toast("Ecualizador no disponible.");}}
    protected void onResume(){super.onResume();h.post(pulse);}
    protected void onPause(){h.removeCallbacks(pulse);practice.cancelCount();mixer.stop();vocal.halt();super.onPause();}
    protected void onDestroy(){tutorial.detach();files.close();h.removeCallbacks(hideNotice);hideNotice.run();for(StudioDialog dialog:new ArrayList<StudioDialog>(popups))dialog.dismiss();browser.close();practice.cancelDetection();practice.cancelExport();mixer.stop();if(playback.screen==this){playback.screen=null;if(!e.playing){e.release();e.track=null;}}super.onDestroy();}
}
