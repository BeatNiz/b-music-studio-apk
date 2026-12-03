package com.beatdocs.bmusic;

import android.content.res.AssetFileDescriptor;
import android.media.AudioManager;
import android.media.MediaPlayer;
import java.io.IOException;
import android.widget.*;
import java.util.Locale;

/** Listen to a reference, then match its pitch using the same input as the tuner. */
final class VoicePractice {
    private static final String TARGET="voice.practice.target";
    private final Vocal vocal;
    private final Studio ui;
    private int target;
    private long firstGood=-1;
    private boolean achieved;
    private StudioDialog dialog;
    private TextView feedback;
    private Button pitch,octave,listen,sing,lower,higher;
    private MediaPlayer reference;

    VoicePractice(Vocal vocal){
        this.vocal=vocal;ui=vocal.ui;
        target=Math.max(36,Math.min(83,ui.prefs.getInt(TARGET,60)));
    }
    boolean visible(){return dialog!=null && dialog.isShowing();}
    void show(){
        LinearLayout panel=ui.box(1);ui.pad(panel,14);
        panel.addView(ui.label("Elige una nota cómoda. Escúchala y después intenta sostenerla durante un segundo.",16,ui.skin.text));
        LinearLayout row=ui.box(0);panel.addView(row);
        pitch=ui.button(row,"",()->choose(false));octave=ui.button(row,"",()->choose(true));
        LinearLayout steps=ui.box(0);panel.addView(steps);
        lower=ui.button(steps,"Bajar un semitono",()->step(-1));higher=ui.button(steps,"Subir un semitono",()->step(1));
        feedback=ui.label("",20,Skin.PAPER);feedback.setBackgroundDrawable(ui.skin.shape(Skin.HERO,0,10));
        ui.pad(feedback,14);panel.addView(feedback);
        listen=ui.button(panel,"Escuchar el piano",this::playReference);
        sing=ui.button(panel,"Cantar la nota",()->{
            if(vocal.running){vocal.halt();return;}
            firstGood=-1;achieved=false;
            feedback.setText("Canta "+name()+" con una vocal que te resulte cómoda.");
            vocal.start(false,this);controls();
        });
        ui.skin.button(sing,Skin.GOLD,0,Skin.INK,10);
        panel.addView(ui.label("Piano Yamaha C5 · Salamander Grand Piano, Alexander Holm (CC BY 3.0).",13,ui.skin.muted));
        updateTarget();
        dialog=ui.skin.dialog().setTitle("Practicar entonación").setView(panel).setNegativeButton("Cerrar",null).create();
        dialog.setOnDismissListener(d->{stopReference();vocal.halt();});dialog.show();
    }
    private void step(int offset){
        target=Math.max(36,Math.min(83,target+offset));ui.prefs.edit().putInt(TARGET,target).apply();
        updateTarget();playReference();
    }
    String name(){return Vocal.NAMES[target%12]+(target/12-1);}
    private void choose(boolean range){
        String[] items=range?new String[]{"2 · Grave","3","4","5 · Aguda"}:Vocal.NAMES;
        ui.skin.dialog().setTitle(range?"Elegir octava":"Elegir nota")
            .setSingleChoiceItems(items,range?target/12-3:target%12,(d,i)->{
                d.dismiss();target=range?(i+3)*12+target%12:target-target%12+i;
                ui.prefs.edit().putInt(TARGET,target).apply();updateTarget();
            }).show();
    }
    private void updateTarget(){
        pitch.setText("Nota · "+Vocal.NAMES[target%12]);octave.setText("Octava · "+(target/12-1));
        feedback.setText(String.format(Locale.US,"Objetivo · %s (%.1f Hz)",name(),hz()));controls();
    }
    private double hz(){return 440*Math.pow(2,(target-69)/12.0);}
    private void controls(){
        boolean idle=reference==null && !vocal.running;
        lower.setEnabled(idle && target>36);higher.setEnabled(idle && target<83);pitch.setEnabled(idle);octave.setEnabled(idle);listen.setEnabled(idle);
        sing.setEnabled(reference==null);sing.setText(vocal.running?"Detener práctica":"Cantar la nota");
    }
    private void playReference(){
        if(reference!=null || vocal.running)return;
        ui.e.pause();
        try(AssetFileDescriptor file=ui.getAssets().openFd("piano/"+target+".ogg")){
            MediaPlayer piano=new MediaPlayer();reference=piano;
            piano.setAudioStreamType(AudioManager.STREAM_MUSIC);
            piano.setDataSource(file.getFileDescriptor(),file.getStartOffset(),file.getLength());
            piano.setOnPreparedListener(p->{if(reference==p)p.start();});
            piano.setOnCompletionListener(p->{if(reference==p)stopReference();});
            piano.setOnErrorListener((p,what,extra)->{
                if(reference==p){stopReference();feedback.setText("No se pudo reproducir el piano.");}
                return true;
            });
            controls();feedback.setText("Escucha "+name()+" en el piano…");piano.prepareAsync();
        }catch(IOException | RuntimeException e){stopReference();feedback.setText("No se pudo reproducir el piano.");}
    }
    void stopReference(){
        if(reference==null)return;
        reference.release();reference=null;
        feedback.setText("Ahora toca Cantar la nota e imita "+name()+".");controls();
    }
    void hear(double frequency,long sampleMs){
        if(!dialog.isShowing() || achieved)return;
        if(frequency<=0){firstGood=-1;feedback.setText("Canta una nota sostenida hacia "+name()+".");return;}
        int cents=(int)Math.round(1200*Math.log(frequency/hz())/Math.log(2));
        if(Math.abs(cents)>25){
            firstGood=-1;
            int heard=(int)Math.round(69+12*Math.log(frequency/440)/Math.log(2));
            feedback.setText((cents<0?"Sube":"Baja")+" la voz hacia "+name()+"\nSe oye "+Vocal.NAMES[heard%12]+(heard/12-1)
                +" · "+Math.abs(cents)+" ¢ del objetivo");
        }else{
            if(firstGood<0)firstGood=sampleMs;
            achieved=sampleMs-firstGood>=1000;
            feedback.setText(achieved?"¡Logrado! Sostuviste "+name()+" durante un segundo.":"Estás en "+name()+". Mantén la nota…");
            if(achieved)vocal.halt();
        }
    }
    void finished(String error){
        if(dialog==null || !dialog.isShowing())return;
        controls();
        if(error!=null)feedback.setText(error);
        else if(!achieved)feedback.setText("Práctica detenida. Puedes escuchar o volver a cantar "+name()+".");
    }
}
