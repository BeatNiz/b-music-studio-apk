package com.beatdocs.bmusic;

import android.content.Intent;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import android.view.accessibility.AccessibilityEvent;
import android.widget.*;

final class Tutorial {
    private static final Lesson[] STEPS=Lesson.values();
    private static final String POSITION="guide.step", FINISHED="guide.finished", INVITED="guide.invited";
    private final Studio ui;
    private Lesson step;
    enum Panel {PROFILE_MENU, PROFILE_FORM, EXPORT_MENU}
    private boolean active,needsDemo,sawProfileForm;
    boolean exporting(){return at(Lesson.EXPORT) || at(Lesson.EXPORT_AB);}
    boolean teachingEq(){return at(Lesson.EQ) || at(Lesson.EQ_PROFILE);}
    private LinearLayout banner;
    private TextView caption,body;
    private Button previous,next,demo;
    private StudioDialog welcome;
    private View target;
    private final Rect bounds=new Rect();
    private final int[] location=new int[2];
    private final Paint ring=new Paint(Paint.ANTI_ALIAS_FLAG);

    Tutorial(Studio ui,Bundle state){
        this.ui=ui;
        try{step=Lesson.valueOf(ui.prefs.getString(POSITION,"DEMO"));}
        catch(IllegalArgumentException e){String old=ui.prefs.getString(POSITION,"");step=("BLUETOOTH".equals(old)||"RECEIVE".equals(old))?Lesson.SETTINGS:Lesson.DEMO;}
        active=state!=null && state.getBoolean("guide.visible");
    }
    void detach(){active=false;target=null;}
    void save(Bundle state){state.putBoolean("guide.visible",active);}
    void offer(Intent intent){
        if(active || welcome!=null || ui.e.playing || ui.prefs.getBoolean(INVITED,false) ||
                !Intent.ACTION_MAIN.equals(intent.getAction()))return;
        welcome=ui.skin.dialog().setTitle("Bienvenido a B-Music Studio")
            .setMessage("Empieza con una canción de muestra. La guía te indicará dónde tocar para escucharla, repetir un fragmento y guardarlo para otro ensayo. También puedes ir directamente a Ecualizador y perfiles o Exportar canciones y fragmentos. Puedes salir y continuar desde Ajustes → Tutorial.")
            .setNeutralButton("Elegir un tema",(d,i)->{ui.prefs.edit().putBoolean(INVITED,true).apply();topics();})
            .setNegativeButton("Ahora no",(d,i)->ui.prefs.edit().putBoolean(INVITED,true).apply())
            .setPositiveButton("Empezar",(d,i)->start(Lesson.DEMO)).create();
        welcome.setOnDismissListener(d->welcome=null);
        welcome.show();
    }
    void menu(){
        ui.skin.dialog().setTitle("Tutorial").setItems(new String[]{
            active?"Volver al paso actual":ui.prefs.getBoolean(FINISHED,false)?"Repetir el recorrido":
                ui.prefs.contains(POSITION)?"Continuar · "+step.title:"Empezar con la demo",
            "Elegir un tema", active?"Pausar la guía":"Volver al reproductor"},(d,i)->{
                if(i==0)start(!active && ui.prefs.getBoolean(FINISHED,false)?Lesson.DEMO:step);
                if(i==1)topics();
                if(i==2 && active)pause();
            }).show();
    }
    private void topics(){
        Lesson.Topic[] topics=Lesson.Topic.values();
        String[] titles=new String[topics.length];
        for(int i=0;i<topics.length;i++)titles[i]=topics[i].title;
        ui.skin.dialog().setTitle("Elegir un tema").setItems(titles,(d,i)->{
            for(Lesson lesson:STEPS)if(lesson.topic==topics[i]){start(lesson);return;}
        }).show();
    }
    void bind(){
        banner=null;target=null;
        if(active)render();
    }
    void restart(){start(Lesson.DEMO);}
    private void start(Lesson lesson){
        step=lesson;active=true;sawProfileForm=false;ui.desk.guideAccess();
        ui.prefs.edit().putBoolean(INVITED,true).putString(POSITION,step.name()).putBoolean(FINISHED,false).apply();
        render();
    }
    private void pause(){
        active=false;target=null;ui.desk.guideAccess();
        if(banner!=null)banner.setVisibility(View.GONE);
        ui.desk.root.invalidate();
        ui.toast("Guía en pausa. Abre Ajustes → Tutorial para continuar.");
    }
    boolean active(){return active;}
    boolean back(){if(!active)return false;menu();return true;}
    boolean at(Lesson lesson){return active && step==lesson;}
    private boolean demoReady(){return ui.e.prepared && ui.e.track!=null && ui.e.track.uri==null;}
    private boolean requiresDemo(){
        return step==Lesson.DEMO || (step.demoExercise()?!demoReady():step.needsTrack()&&!ui.e.prepared);
    }
    void transportChanged(){
        if(!active)return;
        if(at(Lesson.DEMO) && demoReady()){advance();return;}
        if(at(Lesson.PLAY) && demoReady() && ui.e.playing){advance();return;}
        if(needsDemo!=requiresDemo() || step==Lesson.STOP || step==Lesson.PLAY)render();
    }
    void done(Lesson lesson){
        if(at(lesson) && (!lesson.demoExercise() || demoReady()))advance();
    }
    private void advance(){
        if(step.ordinal()+1<STEPS.length){start(STEPS[step.ordinal()+1]);return;}
        active=false;target=null;ui.desk.guideAccess();banner.setVisibility(View.GONE);ui.desk.root.invalidate();
        ui.prefs.edit().putBoolean(FINISHED,true).remove(POSITION).apply();step=Lesson.DEMO;
        ui.desk.root.post(()->{if(!ui.isFinishing())ui.skin.dialog().setTitle("Fin del recorrido")
            .setMessage("Ya puedes elegir tu propia canción. Desde Ajustes → Tutorial puedes volver a practicar cualquier tema.")
            .setNegativeButton("Ver temas",(d,i)->topics()).setPositiveButton("Listo",null).show();});
    }
    private void createBanner(){
        banner=ui.box(0);banner.setGravity(Gravity.CENTER_VERTICAL);
        banner.setBackgroundColor(ui.skin.selected);banner.setPadding(ui.dp(14),ui.dp(6),ui.dp(14),ui.dp(6));
        ui.desk.root.addView(banner,1,new LinearLayout.LayoutParams(-1,-2));
        LinearLayout words=ui.box(1);banner.addView(words);
        caption=ui.label("",16,ui.skin.accent);caption.setTypeface(Typeface.DEFAULT,Typeface.BOLD);words.addView(caption);
        body=ui.label("",16,ui.skin.text);words.addView(body);
        LinearLayout actions=ui.box(0);banner.addView(actions);
        demo=ui.button(actions,"Abrir demo",()->{ui.open(Track.demo(),false);});
        ui.skin.button(demo,Skin.GOLD,0,Skin.INK,8);
        previous=ui.button(actions,"Anterior",()->{if(step.ordinal()>0)start(STEPS[step.ordinal()-1]);});
        next=ui.button(actions,"Saltar",()->advance());
        ui.button(actions,"Salir",()->pause()).setContentDescription("Pausar la guía y guardar este paso");
    }
    private void render(){
        if(!active)return;
        if(banner==null)createBanner();
        needsDemo=requiresDemo();
        boolean small=ui.getResources().getConfiguration().screenWidthDp<880;
        banner.setOrientation(small?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        banner.getChildAt(0).setLayoutParams(small?new LinearLayout.LayoutParams(-1,-2):new LinearLayout.LayoutParams(0,-2,1));
        banner.setVisibility(View.VISIBLE);
        caption.setText("Tutorial "+(step.ordinal()+1)+"/"+STEPS.length+"  ·  "+step.title);
        boolean saved=step==Lesson.SAVE && ui.e.track!=null && ui.prefs.getBoolean("star"+ui.e.track.key,false);
        boolean countReady=step==Lesson.COUNT_IN && !needsDemo && ui.e.countBeforeLoop;
        String instruction=step.instruction;
        if(countReady)instruction="La cuenta ya está activada. Toca Siguiente para escuchar el fragmento.";
        if(needsDemo && step!=Lesson.DEMO)instruction="Toca Abrir demo para preparar la muestra y practicar este paso.";
        else if(saved)instruction="Esta canción ya está en tu repertorio. Toca Siguiente para encontrarla en la biblioteca.";
        else if(step==Lesson.PLAY && ui.e.playing)instruction="Toca Pausar y después Reproducir para probar el control de escucha.";
        boolean inKaraoke=ui.karaoke.panel!=null && !needsDemo;
        if(inKaraoke)instruction=step==Lesson.KARAOKE?
                "En Letra puedes importar o sincronizar las palabras. Pantalla de canto amplía la letra. Toca Reproductor para continuar el recorrido.":
                "Toca Reproductor para volver al ensayo y seguir con este paso.";
        body.setText(instruction);
        previous.setEnabled(step.ordinal()>0);
        next.setText(countReady || saved || (step==Lesson.STOP&&!ui.e.playing)?"Siguiente":"Saltar");
        demo.setVisibility(needsDemo?View.VISIBLE:View.GONE);
        if(step.library() && ui.desk.wide())ui.desk.collapsed=false;
        ui.desk.pane(!step.library());
        target=needsDemo?demo:inKaraoke?ui.desk.tabPlayer:control();
        if(target!=null){
            target=ui.desk.revealControl(target);final View v=target;
            v.post(()->{if(v==target && active){Rect r=new Rect(0,0,v.getWidth(),v.getHeight());v.requestRectangleOnScreen(r,true);ui.desk.root.invalidate();}});
        }
        ui.desk.root.invalidate();
        caption.sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
    }
    void layoutChanged(){if(active)render();}
    private View control(){
        Desk d=ui.desk;
        switch(step){
            case PLAY:case PAUSE:case STOP:return ui.play;
            case SEEK:return ui.seek;
            case SLOW:case NORMAL:return ui.tempo;
            case PITCH:return ui.raise;
            case ORIGINAL:return ui.tone;
            case START:return d.pointA;
            case END:return d.pointB;
            case COUNT_IN:return d.loopCount;
            case SAVE_FRAGMENT:case OPEN_FRAGMENT:return d.fragments;
            case TRACK_MENU:return ui.list;
            case KARAOKE:return d.karaoke;
            case REPEAT:case RELEASE:return ui.loop;
            case SEARCH:return d.search;
            case CLEAR:return d.filterSummary.isShown()?d.filterSummary:d.all;
            case SAVE:return ui.save;
            case SAVED:return ui.filter;
            case EXPLORE:return d.explore;
            case LISTS:return d.lists;
            case BEAT:return d.metronome;
            case MARKS:case WAVE:case OPTIONS:return d.options;
            case EQ:case EQ_PROFILE:return ui.eqButton;
            case IMPORT:return d.importSong;
            case EXPORT:case EXPORT_AB:return d.options;
            case MIX:return d.mix;
            case VOICE:return d.voice;
            case SETTINGS:return d.preferences;
            default:return null;
        }
    }
    void draw(Canvas canvas,View root){
        if(!active || target==null || !target.isShown() || !target.getGlobalVisibleRect(bounds))return;
        root.getLocationOnScreen(location);bounds.offset(-location[0],-location[1]);
        ring.setStyle(Paint.Style.STROKE);ring.setStrokeWidth(ui.dp(3));ring.setColor(ui.skin.accent);
        canvas.drawRect(bounds.left+2,bounds.top+2,bounds.right-2,bounds.bottom-2,ring);
    }
    String hint(Lesson dialog,Panel panel){
        if(!active || needsDemo)return null;
        if(at(Lesson.EQ_PROFILE)){
            if(panel==Panel.PROFILE_MENU)return "Toca Guardar perfil con nombre… Si ya tienes uno, Vincular un perfil guardado… permite reutilizarlo con otra canción.";
            if(panel==Panel.PROFILE_FORM){
                sawProfileForm=true;
                return "Ponle un nombre y deja marcada Asociar a esta canción para recuperar la curva al volver. Puedes tocar Cancelar para probar sin guardarla. Después cierra el ecualizador con Listo.";
            }
            if(dialog==Lesson.EQ){
                sawProfileForm=false;
                return "Toca Perfiles por canción y luego Guardar perfil con nombre… Si después modificas una banda vinculada, el cambio quedará solo en esta canción.";
            }
        }
        if(exporting()){
            if(panel==Panel.EXPORT_MENU)return at(Lesson.EXPORT)?
                    "Elige Canción con velocidad y tono actuales · WAV. Pista de audio original guarda el archivo de origen.":
                    "Elige Fragmento A–B · WAV para guardar solo el pasaje marcado.";
            if(dialog==step)return step.tip;
        }
        if(dialog==null)return null;
        if(dialog==step || (dialog==Lesson.SLOW && step==Lesson.NORMAL))return step.guidedVisit()?step.tip+" Cierra el panel para continuar.":step.tip;
        if(dialog==Lesson.OPTIONS && (step==Lesson.MARKS || step==Lesson.WAVE || exporting()))return step.instruction;
        return null;
    }
    Lesson visit(Lesson dialog){
        if(dialog==Lesson.EQ && at(Lesson.EQ_PROFILE))return Lesson.EQ_PROFILE;
        return dialog!=null && at(dialog)?dialog:null;
    }
    void visitClosed(Lesson visited){
        if(visited==Lesson.EQ_PROFILE && sawProfileForm && !ui.isFinishing()){done(visited);return;}
        if(visited!=null && visited.guidedVisit() && !ui.isFinishing())done(visited);
    }
}
