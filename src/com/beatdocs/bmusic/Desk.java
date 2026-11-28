package com.beatdocs.bmusic;

import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;

final class Desk {
    final Studio ui;
    final Skin skin;
    final LinearLayout root,header,toolbar,nav,body,library,controls;
    final ScrollView scroll;
    final ImageView sleeve;
    final Button all,tabLibrary,tabPlayer,pointA,pointB,options;
    final TextView playerLabel,empty,scope,loopHelp;
    final LinearLayout filterSummary;
    final Button metronome;
    final Songs adapter=new Songs();
    boolean showPlayer;
    Button lists,mix,voice,preferences,bluetooth,search,explore,importSong,exportSong;

    Desk(Studio ui){
        this.ui=ui;skin=ui.skin;
        root=new LinearLayout(ui){
            @Override protected void dispatchDraw(android.graphics.Canvas c){super.dispatchDraw(c);ui.tutorial.draw(c,this);}
        };root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(skin.background);ui.setContentView(root);
        header=row(root);header.setBackgroundColor(skin.surface);header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(d(22),d(8),d(22),d(8));
        ImageView mark=image(R.drawable.studio_mark);header.addView(mark,lp(44,44));
        TextView brand=heading("B-Music Studio",24);brand.setPadding(d(10),0,0,0);header.addView(brand,weight());
        toolbar=ui.box(0);header.addView(toolbar);
        ui.button(toolbar,"Tutorial",()->ui.tutorial.menu());
        bluetooth=action(toolbar,"Bluetooth",R.drawable.ic_bluetooth,()->ui.bluetooth.show());
        bluetooth.setContentDescription("Bluetooth");
        lists=action(toolbar,"Listas",R.drawable.ic_queue,()->ui.queue.show());
        mix=action(toolbar,"Mezclador",R.drawable.ic_mix,()->{if(!ui.mixer.busy)ui.mixer.show();});
        voice=action(toolbar,"Voz",R.drawable.ic_mic,()->ui.vocal.show());
        preferences=action(toolbar,"Ajustes",R.drawable.ic_settings,()->ui.settings.show());
        divider(root);
        nav=row(root);tabLibrary=ui.button(nav,"Biblioteca",()->pane(false));tabPlayer=ui.button(nav,"Reproductor",()->pane(true));
        body=ui.box(0);root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        library=ui.box(1);library.setBackgroundDrawable(skin.shape(skin.surface,skin.line,14));ui.pad(library,14);
        LinearLayout libTitle=row(library);libTitle.addView(heading("Mi biblioteca",24),weight());
        importSong=ui.button(libTitle,"Importar",()->ui.files.pick());
        explore=ui.button(libTitle,"Explorar",()->ui.browser.show());
        ui.status=ui.label("…",13,skin.muted);
        LinearLayout filters=row(library);top(filters,10);
        all=ui.button(filters,"Todas",()->{ui.onlySaved=false;ui.browser.clearFilter();});
        ui.filter=ui.button(filters,"Repertorio",()->{ui.onlySaved=true;ui.browser.clearFilter();ui.tutorial.done(Lesson.SAVED);});
        search=action(filters,"Buscar",R.drawable.ic_search,()->ui.browser.search());
        filters.setGravity(Gravity.CENTER_VERTICAL);
        filterSummary=row(library);scope=ui.label("",15,skin.accent);ellipsis(scope,2);
        filterSummary.addView(scope,weight());ui.button(filterSummary,"Quitar filtro",()->ui.browser.clearFilter());
        ui.status.setPadding(d(4),d(6),d(4),0);library.addView(ui.status);
        ui.list=new ListView(skin.context);ui.list.setCacheColorHint(0);ui.list.setDivider(new ColorDrawable(skin.line));ui.list.setDividerHeight(d(1));
        ui.list.setSelector(skin.states(0,0,skin.pressed,8));ui.list.setDrawSelectorOnTop(true);
        LinearLayout.LayoutParams libraryList=new LinearLayout.LayoutParams(-1,0,1);libraryList.topMargin=d(4);library.addView(ui.list,libraryList);
        empty=ui.label("",16,skin.muted);empty.setGravity(Gravity.CENTER);empty.setPadding(d(12),d(24),d(12),d(12));
        library.addView(empty);ui.list.setEmptyView(empty);ui.list.setAdapter(adapter);
        ui.list.setOnItemClickListener((p,v,i,id)->{ui.queue.active="";ui.queue.save();ui.open(ui.shown.get(i),ui.settings.playOnSelect());});
        scroll=new ScrollView(skin.context);scroll.setFillViewport(false);scroll.setVerticalScrollBarEnabled(true);
        LinearLayout desk=ui.box(1);scroll.addView(desk);
        LinearLayout hero=card(desk,Skin.HERO,0,18);hero.setBackgroundResource(R.drawable.player_card);ui.pad(hero,18);
        LinearLayout info=row(hero);info.setGravity(Gravity.CENTER_VERTICAL);
        sleeve=image(R.drawable.sleeve_0);sleeve.setScaleType(ImageView.ScaleType.CENTER_CROP);info.addView(sleeve,lp(112,112));
        LinearLayout copy=ui.box(1);copy.setPadding(d(18),0,d(8),0);info.addView(copy,weight());
        playerLabel=ui.label("PISTA DE DEMOSTRACIÓN",12,Skin.GOLD);bold(playerLabel);copy.addView(playerLabel);
        Track demo=Track.demo();ui.title=ui.label(demo.title,30,Skin.PAPER);bold(ui.title);ellipsis(ui.title,2);copy.addView(ui.title);
        ui.artist=ui.label(demo.artist,16,Skin.PALE);ellipsis(ui.artist,2);copy.addView(ui.artist);
        ui.save=ui.button(info,"",()->{if(ui.valid()){String k="star"+ui.e.track.key;ui.prefs.edit().putBoolean(k,!ui.prefs.getBoolean(k,false)).apply();ui.refresh();ui.changed();if(ui.prefs.getBoolean(k,false))ui.tutorial.done(Lesson.SAVE);}});
        skin.button(ui.save,Skin.HERO_2,0,Skin.PAPER,12);skin.icon(ui.save,R.drawable.ic_bookmark);
        ui.seek=new StudioSlider(ui,true);ui.seek.setContentDescription("Posición de reproducción");
        hero.addView(ui.seek,lp(-1,48));
        LinearLayout transport=row(hero);transport.setGravity(Gravity.CENTER_VERTICAL);
        ui.play=ui.button(transport,"Reproducir",()->{if(ui.e.track==null)ui.open(ui.tracks.get(0));else if(ui.e.playing){Lesson paused=ui.tutorial.at(Lesson.STOP)?Lesson.STOP:Lesson.PAUSE;ui.e.pause();ui.tutorial.done(paused);}else if(ui.e.prepared)ui.e.play();else ui.open(ui.e.track);});
        skin.button(ui.play,Skin.GOLD,0,Skin.INK,24);skin.icon(ui.play,R.drawable.ic_play);
        ui.eqButton=ui.button(transport,"Ecualizador",()->ui.equalizer());skin.button(ui.eqButton,Skin.HERO_2,0,Skin.PAPER,24);skin.icon(ui.eqButton,R.drawable.ic_eq);
        exportSong=ui.button(transport,"Exportar",()->ui.files.exportMenu());
        skin.button(exportSong,Skin.HERO_2,0,Skin.PAPER,24);
        ui.clock=ui.label("0:00  /  "+Studio.time(demo.durationMs),15,Skin.PALE);ui.clock.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);LinearLayout.LayoutParams clockSpace=weight();clockSpace.height=d(48);transport.addView(ui.clock,clockSpace);
        ui.practice.lyric=ui.label("",17,Skin.GOLD);ui.practice.lyric.setVisibility(View.GONE);hero.addView(ui.practice.lyric);
        controls=card(desk,skin.surface,skin.line,16);top(controls,14);
        LinearLayout workTitle=row(controls);workTitle.setGravity(Gravity.CENTER_VERTICAL);workTitle.addView(heading("Practicar",23),weight());
        metronome=action(workTitle,"Metrónomo",R.drawable.ic_tempo,()->{if(ui.valid())ui.practice.rhythm();});
        options=action(workTitle,"Más opciones",R.drawable.ic_wave,()->{if(ui.valid())ui.practice.options();});
        settings=ui.box(0);controls.addView(settings);top(settings,12);
        speedCard=setting(settings,"Velocidad",R.drawable.ic_tempo);
        ui.tempo=ui.button(speedCard,"Normal · 100 %",()->{if(ui.valid())ui.practice.tempo();});styleValue(ui.tempo);skin.icon(ui.tempo,R.drawable.ic_chevron,true);
        pitchCard=setting(settings,"Tonalidad · semitonos",R.drawable.ic_pitch);LinearLayout pitch=row(pitchCard);
        ui.lower=ui.button(pitch,"− Bajar",()->{if(ui.valid()){int before=ui.e.semitones;ui.e.transpose(before-1);if(before!=ui.e.semitones)ui.tutorial.done(Lesson.PITCH);}});ui.lower.setContentDescription("Bajar un semitono");
        ui.tone=ui.button(pitch,"Original",()->{if(ui.valid()){ui.e.setTransform(ui.e.speed,0,0);if(ui.e.semitones==0 && ui.e.cents==0)ui.tutorial.done(Lesson.ORIGINAL);}});styleValue(ui.tone);
        ui.tone.setLayoutParams(weight());ui.tone.setContentDescription("Restablecer tonalidad original");
        ui.raise=ui.button(pitch,"Subir +",()->{if(ui.valid()){int before=ui.e.semitones;ui.e.transpose(before+1);if(before!=ui.e.semitones)ui.tutorial.done(Lesson.PITCH);}});ui.raise.setContentDescription("Subir un semitono");
        top(pitch,5);
        top(divider(controls),14);
        LinearLayout loopHeader=row(controls);top(loopHeader,10);ui.marks=heading("Repetir un fragmento",19);loopHeader.addView(ui.marks,weight());
        loopHelp=ui.label("",15,skin.muted);controls.addView(loopHelp);top(loopHelp,3);
        loopRow=row(controls);top(loopRow,8);
        pointA=ui.button(loopRow,"Fijar A",()->{if(ui.valid()){int pos=ui.e.pos();if(pos+250>ui.e.b){ui.toast("Marca el inicio antes del final del fragmento.");return;}ui.e.a=pos;ui.persist();ui.tutorial.done(Lesson.START);}});
        pointB=ui.button(loopRow,"Fijar B",()->{if(ui.valid()){int pos=ui.e.pos();if(pos<ui.e.a+250){ui.toast("Avanza un poco más allá del inicio y marca el final.");return;}ui.e.b=pos;ui.persist();ui.tutorial.done(Lesson.END);}});
        ui.loop=action(loopRow,"Repetir",R.drawable.ic_loop,()->{if(ui.valid()){ui.e.repeatAB=!ui.e.repeatAB;if(ui.e.repeatAB){ui.e.seek(ui.e.a);if(!ui.e.playing)ui.e.play();}ui.playback.changed();ui.tutorial.done(ui.e.repeatAB?Lesson.REPEAT:Lesson.RELEASE);}});
        layout();update();
    }
    final LinearLayout settings,speedCard,pitchCard,loopRow;
    private int d(int n){return ui.dp(n);}
    LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w<0?w:d(w),h<0?h:d(h));}
    LinearLayout.LayoutParams weight(){return new LinearLayout.LayoutParams(0,-2,1);}
    void bold(TextView v){v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);}
    TextView heading(String text,int size){TextView v=ui.label(text,size,skin.text);bold(v);return v;}
    void ellipsis(TextView v,int lines){v.setMaxLines(lines);v.setEllipsize(TextUtils.TruncateAt.END);}
    LinearLayout row(LinearLayout parent){LinearLayout r=ui.box(0);r.setGravity(Gravity.CENTER_VERTICAL);parent.addView(r,lp(-1,-2));return r;}
    View divider(LinearLayout parent){View v=new View(ui);v.setBackgroundColor(skin.line);parent.addView(v,lp(-1,1));return v;}
    void top(View v,int gap){LinearLayout.LayoutParams p=(LinearLayout.LayoutParams)v.getLayoutParams();p.topMargin=d(gap);v.setLayoutParams(p);}
    ImageView image(int id){ImageView v=new ImageView(ui);v.setImageResource(id);v.setScaleType(ImageView.ScaleType.FIT_CENTER);return v;}
    LinearLayout card(LinearLayout p,int fill,int stroke,int padding){LinearLayout c=ui.box(1);c.setBackgroundDrawable(skin.shape(fill,stroke,14));ui.pad(c,padding);p.addView(c,lp(-1,-2));return c;}
    Button action(LinearLayout row,String label,int icon,Runnable run){Button b=ui.button(row,label,run);skin.icon(b,icon);return b;}
    void iconOnly(Button b,String desc){b.setText("");b.setContentDescription(desc);b.setPadding(d(14),0,d(14),0);b.setCompoundDrawablePadding(0);}
    LinearLayout setting(LinearLayout parent,String name,int icon){
        LinearLayout panel=ui.box(1);panel.setBackgroundDrawable(skin.shape(skin.soft,0,10));ui.pad(panel,10);
        parent.addView(panel);TextView h=ui.label(name,14,skin.muted);skin.icon(h,icon);panel.addView(h);return panel;
    }
    void styleValue(Button b){skin.button(b,skin.surface,skin.line,skin.text,8);b.setTextSize(18);}
    boolean wide(){return ui.getResources().getConfiguration().screenWidthDp>=880;}
    void pane(boolean player){showPlayer=player;visibility();}
    void visibility(){
        boolean wide=wide();nav.setVisibility(wide?View.GONE:View.VISIBLE);
        library.setVisibility(wide||!showPlayer?View.VISIBLE:View.GONE);scroll.setVisibility(wide||showPlayer?View.VISIBLE:View.GONE);
        tabLibrary.setSelected(!showPlayer);tabPlayer.setSelected(showPlayer);
        skin.button(tabLibrary,!showPlayer?Skin.GOLD:skin.surface,skin.line,!showPlayer?Skin.INK:skin.text,8);skin.button(tabPlayer,showPlayer?Skin.GOLD:skin.surface,skin.line,showPlayer?Skin.INK:skin.text,8);
    }
    void layout(){
        int w=ui.getResources().getConfiguration().screenWidthDp;
        boolean wide=wide(),compact=w<600;int gutter=compact?8:20;
        body.removeAllViews();body.setPadding(d(gutter),d(compact?8:16),d(gutter),d(compact?8:16));
        body.addView(library,wide?lp(Math.min(420,Math.max(304,w/3-20)),-1):lp(-1,-1));
        LinearLayout.LayoutParams right=wide?new LinearLayout.LayoutParams(0,-1,1):lp(-1,-1);
        if(wide)right.leftMargin=d(18);body.addView(scroll,right);
        bluetooth.setText(w<880?"":"Bluetooth");
        lists.setText(compact?"":"Listas");mix.setText(compact?"":"Mezclador");voice.setText(compact?"":"Voz");
        preferences.setText(compact?"":"Ajustes");preferences.setContentDescription("Ajustes");
        lists.setContentDescription("Listas y reproducción");mix.setContentDescription("Mezclador");voice.setContentDescription("Voz y afinación");
        header.setPadding(d(compact?6:22),d(8),d(compact?6:22),d(8));nav.setPadding(d(8),0,d(8),0);
        settings.setOrientation(compact?1:0);
        speedCard.setLayoutParams(compact?lp(-1,-2):new LinearLayout.LayoutParams(0,-1,1));
        LinearLayout.LayoutParams p=compact?lp(-1,-2):new LinearLayout.LayoutParams(0,-1,1.4f);
        if(compact)p.topMargin=d(8);else p.leftMargin=d(10);pitchCard.setLayoutParams(p);
        sleeve.setLayoutParams(lp(compact?60:140,compact?60:140));ui.title.setTextSize(compact?21:33);
        ui.eqButton.setText(compact?"":"Ecualizador");ui.eqButton.setContentDescription("Ecualizador");
        loopRow.setOrientation(w<430?1:0);
        for(Button b:new Button[]{pointA,pointB}){
            LinearLayout.LayoutParams params=w<430?lp(-1,-2):weight();params.rightMargin=w<430?0:d(8);
            if(w<430)params.topMargin=d(4);b.setLayoutParams(params);
        }
        visibility();
    }
    int previousPlayIcon;
    void update(){
        boolean ready=ui.e.prepared;
        for(View v:new View[]{ui.seek,ui.eqButton,ui.tempo,ui.tone,ui.save,pointA,pointB,ui.loop,options,metronome})v.setEnabled(ready);
        boolean clickOn=ready && ui.playback.beat.enabled;
        metronome.setText(clickOn?"Metrónomo · "+ui.playback.beat.bpm+" BPM":"Metrónomo");
        ui.lower.setEnabled(ready&&ui.e.semitones>-12);ui.raise.setEnabled(ready&&ui.e.semitones<12);
        int playIcon=ui.e.cached.job!=null?R.drawable.ic_stop:ui.e.playing?R.drawable.ic_pause:R.drawable.ic_play;
        if(playIcon!=previousPlayIcon){skin.icon(ui.play,playIcon);previousPlayIcon=playIcon;}
        boolean saved=ready&&ui.prefs.getBoolean("star"+ui.e.track.key,false);
        skin.icon(ui.save,saved?R.drawable.ic_saved:R.drawable.ic_bookmark);ui.save.setContentDescription(saved?"Quitar del repertorio":"Añadir al repertorio");
        ui.save.setText(saved?"En repertorio":"Guardar");
        playerLabel.setText(ui.e.track==null?"CANCIÓN DE MUESTRA":ui.e.playing?"EN REPRODUCCIÓN":ready?"EN PAUSA":"REPRODUCTOR");
        if(ui.e.track==null)ui.play.setText("Probar demo");
        loopHelp.setText(!ready?"Para practicar, elige una canción o toca Probar demo.":
            ui.e.repeatAB?(ui.e.playing?"Repitiendo de ":"Repetición en pausa · de ")+Studio.time(ui.e.a)+" a "+Studio.time(ui.e.b)+"."
            :"Mueve la barra de la canción para marcar dónde empieza y termina el fragmento.");
        pointA.setText(ready? "Marcar inicio · "+Studio.time(ui.e.a):"Marcar inicio");pointB.setText(ready? "Marcar fin · "+Studio.time(ui.e.b):"Marcar fin");
        pointA.setContentDescription("Fijar inicio A en la posición actual");pointB.setContentDescription("Fijar final B en la posición actual");
        skin.button(ui.loop,ui.e.repeatAB?Skin.GOLD:skin.soft,skin.line,ui.e.repeatAB?Skin.INK:skin.text,8);adapter.notifyDataSetChanged();
    }
    void filterChanged(){
        String activeFilter=ui.browser.query.length()>0?"Búsqueda · "+ui.browser.query:ui.browser.category!=0?ui.browser.group:"";
        scope.setText(activeFilter);filterSummary.setVisibility(activeFilter.isEmpty()?View.GONE:View.VISIBLE);
        empty.setText(!activeFilter.isEmpty()?"Sin coincidencias. Toca Quitar filtro para volver.":ui.onlySaved?"Tu repertorio está vacío. Elige una canción en Todas y toca Guardar en el reproductor.":"No hay canciones que coincidan. Cambia el filtro en Explorar.");
        int active=skin.dark?skin.accent:Skin.INK, onActive=skin.dark?Skin.INK:Skin.PAPER;
        skin.button(all,ui.onlySaved?skin.soft:active,0,ui.onlySaved?skin.text:onActive,8);
        skin.button(ui.filter,ui.onlySaved?active:skin.soft,0,ui.onlySaved?onActive:skin.text,8);
        all.setSelected(!ui.onlySaved);ui.filter.setSelected(ui.onlySaved);adapter.notifyDataSetChanged();
    }
    final class SongRow extends LinearLayout{
        final ImageView art;final TextView name,artist,duration;
        SongRow(){
            super(ui);setGravity(Gravity.CENTER_VERTICAL);setPadding(d(8),d(4),d(8),d(4));setMinimumHeight(d(54));
            art=image(R.drawable.thumb_0);addView(art,lp(36,36));name=ui.label("",16,skin.text);
            LinearLayout labels=ui.box(1);labels.setPadding(d(11),0,d(6),0);addView(labels,weight());
            ellipsis(name,2);labels.addView(name);artist=ui.label("",14,skin.muted);ellipsis(artist,1);labels.addView(artist);duration=ui.label("",13,skin.muted);addView(duration);
        }
    }
    final class Songs extends BaseAdapter{
        public int getCount(){return ui.shown.size();}
        public Track getItem(int i){return ui.shown.get(i);}
        public long getItemId(int i){return i;}
        public View getView(int i,View convert,ViewGroup parent){
            SongRow r=convert instanceof SongRow?(SongRow)convert:new SongRow();Track t=getItem(i);boolean current=t.equals(ui.e.track);
            r.art.setImageResource(Skin.THUMBS[Skin.sleeve(t)]);r.name.setText(t.title);r.duration.setText(t.durationMs>=1000?Studio.time(t.durationMs):t.durationMs>0?"<1 s":"");
            r.artist.setText(t.artist);r.artist.setVisibility("Artista desconocido".equals(t.artist)?View.GONE:View.VISIBLE);
            r.name.setTypeface(Typeface.DEFAULT,current?Typeface.BOLD:Typeface.NORMAL);
            r.setBackgroundColor(current?skin.selected:skin.surface);r.setActivated(current);return r;
        }
    }
}
