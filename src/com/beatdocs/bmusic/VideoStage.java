package com.beatdocs.bmusic;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.io.File;
import java.util.*;

public final class VideoStage extends Activity {
    private VideoView video;
    private int position;
    private boolean resume=true,loop,seeking,foreground;
    private int a,b,rate=100;
    private android.media.MediaPlayer player;
    private Button repeat,speed;
    private TextView range;
    private final android.os.Handler timer=new android.os.Handler();
    private void rewind(){
        seeking=true;player.seekTo(a,android.media.MediaPlayer.SEEK_CLOSEST);
    }
    private final Runnable watch=new Runnable(){public void run(){
        if(!foreground || player==null || !loop)return;
        int delay=250;
        if(!seeking && video.isPlaying()){
            int remaining=b-video.getCurrentPosition();
            if(remaining<=0)rewind();
            delay=(int)Math.max(30,Math.min(250,remaining*100L/rate));
        }
        timer.postDelayed(this,delay);
    }};
    private void watchLoop(){
        timer.removeCallbacks(watch);
        if(foreground && loop && player!=null)timer.post(watch);
    }
    private Button button(LinearLayout row,String text,Runnable action){
        Button btn=new Button(this);btn.setAllCaps(false);btn.setText(text);row.addView(btn);
        btn.setOnClickListener(v->{if(player!=null)action.run();});return btn;
    }
    private void labels(){
        repeat.setText(loop?"Salir del bucle":"Repetir A–B");
        speed.setText(rate+" %");
        range.setText("  A "+Studio.time(a)+"   B "+Studio.time(b));
    }
    private void tempo(int value){
        if(player==null)return;
        boolean playing=video.isPlaying();
        try{player.setPlaybackParams(player.getPlaybackParams().setPitch(1f).setSpeed(value/100f));rate=value;}
        catch(RuntimeException e){Toast.makeText(this,"Velocidad no disponible para este video.",Toast.LENGTH_SHORT).show();}
        if(!playing)video.pause();labels();
    }
    private void rehearsal(FrameLayout root){
        LinearLayout panel=new LinearLayout(this);panel.setOrientation(1);panel.setBackgroundColor(0xcd202326);
        root.addView(panel,new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.START));
        Button title=new Button(this);title.setText("Ensayar sección");title.setAllCaps(false);panel.addView(title);
        HorizontalScrollView scroll=new HorizontalScrollView(this);panel.addView(scroll);LinearLayout row=new LinearLayout(this);scroll.addView(row);
        range=new TextView(this);range.setTextColor(-1);panel.addView(range);
        button(row,"Inicio A",()->{int t=video.getCurrentPosition();if(t+250<=b)a=t;else Toast.makeText(this,"Marca el inicio antes del fin.",Toast.LENGTH_SHORT).show();labels();});
        button(row,"Fin B",()->{int t=video.getCurrentPosition();if(t>=a+250)b=t;else Toast.makeText(this,"Deja al menos un cuarto de segundo.",Toast.LENGTH_SHORT).show();labels();});
        repeat=button(row,"",()->{loop=!loop;if(loop){rewind();video.start();}watchLoop();labels();});
        speed=button(row,"",()->new android.app.AlertDialog.Builder(this).setTitle("Velocidad de ensayo")
            .setItems(new String[]{"50 %","75 %","90 %","100 %"},(d,i)->tempo(new int[]{50,75,90,100}[i])).show());
        labels();scroll.setVisibility(View.GONE);range.setVisibility(View.GONE);
        title.setOnClickListener(v->{int vis=scroll.isShown()?View.GONE:View.VISIBLE;scroll.setVisibility(vis);range.setVisibility(vis);});
    }

    static void library(Studio ui){
        File[] files=KaraokeVideo.folder(ui).listFiles(f->f.isFile()&&VideoImport.supported(f.getName()));
        if(files==null)files=new File[0];
        Arrays.sort(files,(a,b)->a.getName().compareToIgnoreCase(b.getName()));
        final File[] saved=files;
        String[] items=new String[files.length+2];items[0]="Descargar de YouTube…";
        items[1]="Importar video de la tablet…";
        for(int i=0;i<files.length;i++)items[i+2]=files[i].getName().replaceFirst("\\.mp4$","");
        ui.skin.dialog().setTitle("Videos de karaoke").setItems(items,(d,i)->{
            if(i==0)link(ui);else if(i==1)VideoImport.pick(ui);else play(ui,saved[i-2]);
        }).show();
    }
    private static void link(Studio ui){
        LinearLayout box=ui.box(1);ui.pad(box,12);
        EditText input=new EditText(ui.skin.context);input.setHint("Pega el enlace de YouTube");input.setSingleLine(true);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);box.addView(input);
        box.addView(ui.label("Elige un video que ya muestre la letra para cantar con él.",15,ui.skin.muted));
        StudioDialog dialog=ui.skin.dialog().setTitle("Video de YouTube").setView(box).setNegativeButton("Cerrar",null).create();
        ui.button(box,"Ver calidades disponibles",()->{
            String url=NativeAudio.videoUrl(input.getText().toString());
            if(url==null){input.setError("Pega el enlace a un video de YouTube.");return;}
            dialog.dismiss();qualities(ui,url);
        });
        dialog.show();
    }
    static void qualities(Studio ui,String url){
        KaraokeVideo task=new KaraokeVideo(ui,url,"list");
        StudioDialog wait=ui.skin.dialog().setTitle("Calidad de video").setMessage("Consultando las resoluciones disponibles…")
            .setNegativeButton("Cancelar",null).create();
        Thread query=new Thread(()->{
            try{
                Map<String,String> found=task.choices();
                ui.runOnUiThread(()->{
                    if(!wait.isShowing()||ui.isDestroyed())return;
                    wait.dismiss();
                    if(found.isEmpty()){ui.toast("Este video no ofrece una resolución compatible con la tablet.");return;}
                    String[] labels=found.keySet().toArray(new String[0]);
                    ui.skin.dialog().setTitle("Elige la resolución del video").setItems(labels,(d,i)->
                        AudioWork.begin(ui,new KaraokeVideo(ui,url,found.get(labels[i])),null)).show();
                });
            }catch(Exception e){ui.runOnUiThread(()->{
                if(!wait.isShowing()||ui.isDestroyed())return;
                wait.dismiss();ui.skin.dialog().setTitle("No se pudieron consultar las calidades")
                    .setMessage(e.getMessage()).setPositiveButton("Cerrar",null).show();
            });}
        },"BMS-calidades");
        wait.setOnDismissListener(d->{query.interrupt();task.disconnect();});wait.show();query.start();
    }
    static void play(Studio ui,File file){
        if(ui.e.playing)ui.e.pause();
        ui.startActivity(new Intent(ui,VideoStage.class).putExtra("file",file.getName()));
    }
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        String name=getIntent().getStringExtra("file");
        if(name==null||!new File(name).getName().equals(name)){finish();return;}
        File file=new File(KaraokeVideo.folder(this),name);
        if(!file.isFile()){finish();return;}
        if(state!=null){position=state.getInt("position");resume=state.getBoolean("playing");a=state.getInt("a");b=state.getInt("b");rate=state.getInt("rate",100);loop=state.getBoolean("loop");}
        FrameLayout root=new FrameLayout(this);root.setBackgroundColor(0xff000000);
        video=new VideoView(this);root.addView(video,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
        video.setContentDescription(name);setContentView(root);rehearsal(root);
        WindowInsetsController bars=getWindow().getInsetsController();
        if(bars!=null){bars.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);bars.hide(WindowInsets.Type.systemBars());}
        MediaController controls=new MediaController(this);video.setMediaController(controls);
        video.setOnPreparedListener(mp->{player=mp;seeking=false;mp.setOnSeekCompleteListener(m->{if(m==player)seeking=false;});if(b==0)b=mp.getDuration();tempo(rate);video.seekTo(position);if(resume && foreground)video.start();else if(foreground)controls.show();watchLoop();});
        video.getHolder().addCallback(new SurfaceHolder.Callback(){
            public void surfaceCreated(SurfaceHolder holder){}
            public void surfaceChanged(SurfaceHolder holder,int format,int width,int height){}
            public void surfaceDestroyed(SurfaceHolder holder){player=null;timer.removeCallbacks(watch);}
        });
        video.setOnErrorListener((mp,what,extra)->{Toast.makeText(this,"No se pudo reproducir el video.",Toast.LENGTH_LONG).show();finish();return true;});
        video.setOnCompletionListener(mp->{if(loop){rewind();video.start();return;}position=0;resume=false;controls.show(0);});
        video.setVideoPath(file.getPath());
    }
    @Override protected void onPause(){foreground=false;timer.removeCallbacks(watch);if(player!=null){position=video.getCurrentPosition();resume=video.isPlaying();video.pause();}super.onPause();}
    @Override protected void onResume(){super.onResume();foreground=true;if(player!=null && resume)video.start();watchLoop();}
    @Override protected void onSaveInstanceState(Bundle state){super.onSaveInstanceState(state);state.putInt("a",a);state.putInt("b",b);state.putInt("rate",rate);state.putBoolean("loop",loop);state.putInt("position",position);state.putBoolean("playing",resume);}
    @Override protected void onDestroy(){if(video!=null)video.stopPlayback();super.onDestroy();}
}
