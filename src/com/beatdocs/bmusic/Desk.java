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
    LinearLayout playerContent;
    PracticeColumns practiceControls;
    final LinearLayout infoHome,seekHome,loopSeek,workTitle,singing,loopTools,actions;
    final Button loopPlay;
    boolean shortWindow, tallPractice;

    final LinearLayout playerTabs,heroCard;
    final Button[] sectionButtons=new Button[3];
    final Button headerMenu,resumeRehearsal;
    boolean pageMode,combinedPractice;
    int page;

    int playerY,viewportHeight;
    LinearLayout playerShortcuts,transport;
    final ImageView sleeve;
    final Button all,tabLibrary,tabPlayer,pointA,pointB,options;
    final TextView playerLabel,empty,scope,loopHelp;
    final LinearLayout filterSummary;
    final Button metronome,fragments,karaoke,midi;
    final CheckBox loopCount;
    final Songs adapter=new Songs();
    boolean showPlayer;
    boolean collapsed;
    final TextView libraryTitle,trackHint;
    static final String GESTURE="library.trackGesture";
    boolean hintPending;
    void importedAudio(){
        if(ui.prefs.getInt(GESTURE,0)!=0)return;
        ui.prefs.edit().putInt(GESTURE,1).apply();
        hintPending=true;
    }
    void offerTrackHint(){
        if(!hintPending || !ui.hasWindowFocus() || !ui.popups.isEmpty() || !ui.list.isShown() || ui.list.getChildCount()==0)return;
        hintPending=false;
        ui.prefs.edit().putInt(GESTURE,2).apply();
        trackHint.setVisibility(View.VISIBLE);
        trackHint.announceForAccessibility(trackHint.getText());
        trackHint.postDelayed(()->trackHint.setVisibility(View.GONE),10000);
    }
    Button lists,mix,voice,preferences,search,explore,importSong;

    Desk(Studio ui){
        this.ui=ui;skin=ui.skin;collapsed=ui.prefs.getBoolean("library.collapsed",false);
        root=new LinearLayout(ui){
            @Override protected void dispatchDraw(android.graphics.Canvas c){super.dispatchDraw(c);ui.tutorial.draw(c,this);}
        };root.setOrientation(LinearLayout.VERTICAL);root.setBackgroundColor(skin.background);ui.setContentView(root);
        header=row(root);header.setBackgroundColor(skin.surface);header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(d(22),d(8),d(22),d(8));
        ImageView mark=image(R.drawable.studio_mark);skin.roundArt(mark,9);header.addView(mark,lp(44,44));
        TextView brand=heading("B-Music Studio",24);brand.setPadding(d(10),0,0,0);ellipsis(brand,1);header.addView(brand,weight());
        toolbar=ui.box(0);header.addView(toolbar);
        lists=action(toolbar,"Listas",R.drawable.ic_queue,()->ui.queue.show());
        mix=action(toolbar,"Mezclador",R.drawable.ic_mix,()->{if(!ui.mixer.busy)ui.mixer.show();});
        preferences=action(toolbar,"Ajustes",R.drawable.ic_settings,()->ui.settings.show());
        for(Button tool:new Button[]{lists,mix,preferences})skin.button(tool,0,0,skin.muted,10);
        headerMenu=ui.button(header,"⋮",this::mainMenu);headerMenu.setContentDescription("Más herramientas");headerMenu.setTooltipText("Más herramientas");
        headerMenu.setPadding(0,0,0,0);headerMenu.setTextSize(24);headerMenu.setLayoutParams(lp(48,48));
        divider(root);
        nav=row(root);
        tabLibrary=ui.button(nav,"Biblioteca",this::toggleLibrary);
        tabPlayer=ui.button(nav,"Reproductor",()->selectPane(true));
        karaoke=ui.button(nav,"Karaoke",()->{
            if(ui.e.prepared)ui.karaoke.show();
            else ui.karaoke.openStage(ui.e.track==null?Track.demo():ui.e.track);
        });
        midi=ui.button(nav,"MIDI",()->{ui.e.pause();ui.startActivity(new android.content.Intent(ui,MidiStudio.class));});
        resumeRehearsal=ui.button(root,"Continuar ensayo",ui::resumeLast);
        resumeRehearsal.setVisibility(View.GONE);
        body=ui.box(0);root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        library=ui.box(1);library.setBackgroundDrawable(skin.shape(skin.surface,skin.line,14));ui.pad(library,14);
        LinearLayout libTitle=row(library);libraryTitle=heading("Biblioteca",20);libTitle.addView(libraryTitle,weight());
        importSong=ui.button(libTitle,"Importar / exportar",()->ui.files.pick());
        explore=ui.button(libTitle,"⋮",this::libraryMenu);
        explore.setContentDescription("Opciones de biblioteca");explore.setTooltipText("Opciones de biblioteca");
        explore.setTextSize(24);explore.setPadding(0,0,0,0);
        LinearLayout.LayoutParams menuSpace=lp(48,48);menuSpace.leftMargin=d(6);explore.setLayoutParams(menuSpace);
        ui.status=ui.label("…",13,skin.muted);
        LinearLayout filters=row(library);top(filters,10);
        all=ui.button(filters,"Todas",()->{ui.onlySaved=false;ui.browser.clearFilter();});
        ui.filter=ui.button(filters,"Repertorio",()->{ui.onlySaved=true;ui.browser.clearFilter();ui.tutorial.done(Lesson.SAVED);});
        search=action(filters,"Buscar",R.drawable.ic_search,()->ui.browser.search());
        filters.setGravity(Gravity.CENTER_VERTICAL);
        filterSummary=row(library);scope=ui.label("",15,skin.accent);ellipsis(scope,2);
        filterSummary.addView(scope,weight());ui.button(filterSummary,"Quitar filtro",()->ui.browser.clearFilter());
        ui.status.setPadding(d(4),d(6),d(4),0);library.addView(ui.status);
        hintPending=ui.prefs.getInt(GESTURE,0)==1;
        trackHint=ui.label("Mantén pulsada una pista para recortarla, exportarla o moverla a la papelera.",15,skin.text);
        library.addView(trackHint);trackHint.setVisibility(View.GONE);
        ui.list=new ListView(skin.context);ui.list.setCacheColorHint(0);ui.list.setDivider(new ColorDrawable(skin.line));ui.list.setDividerHeight(d(1));
        ui.list.setSelector(skin.states(0,0,skin.pressed,8));ui.list.setDrawSelectorOnTop(true);
        LinearLayout.LayoutParams libraryList=new LinearLayout.LayoutParams(-1,0,1);libraryList.topMargin=d(4);library.addView(ui.list,libraryList);
        empty=ui.label("",16,skin.muted);empty.setGravity(Gravity.CENTER);empty.setPadding(d(12),d(24),d(12),d(12));
        library.addView(empty);ui.list.setEmptyView(empty);ui.list.setAdapter(adapter);
        ui.list.setOnItemLongClickListener((parent,view,position,id)->{
            hintPending=false;trackHint.setVisibility(View.GONE);
            ui.prefs.edit().putInt(GESTURE,2).apply();
            ui.versions.open(adapter.getItem(position),true);return true;
        });
        ui.list.setOnItemClickListener((p,v,i,id)->ui.versions.open(adapter.getItem(i),false));
        scroll=new ScrollView(skin.context){
            @Override protected void onMeasure(int w,int h){
                viewportHeight=MeasureSpec.getSize(h)-getPaddingTop()-getPaddingBottom();
                super.onMeasure(w,h);
            }
        };scroll.setFillViewport(true);scroll.setVerticalScrollBarEnabled(true);
        LinearLayout desk=playerContent=new LinearLayout(ui){
            private int naturalHeight(View child,int w){
                measureChildWithMargins(child,w,0,MeasureSpec.UNSPECIFIED,0);
                LayoutParams p=(LayoutParams)child.getLayoutParams();
                return child.getMeasuredHeight()+p.topMargin+p.bottomMargin;
            }
            @Override protected void onMeasure(int w,int h){
                if(playerShortcuts!=null){
                    if(pageMode && page!=2){
                        boolean fits=naturalHeight(playerTabs,w)+naturalHeight(heroCard,w)+naturalHeight(controls,w)<=viewportHeight;
                        if(fits!=combinedPractice){combinedPractice=fits;selectPage(page);}
                    }
                    int natural=0;
                    for(int i=0;i<getChildCount();i++){
                        View child=getChildAt(i);
                        if(child==playerShortcuts || child.getVisibility()!=GONE){
                            natural+=naturalHeight(child,w);
                        }
                    }
                    playerShortcuts.setVisibility(natural<=viewportHeight?VISIBLE:GONE);
                }
                super.onMeasure(w,h);
            }
        };desk.setOrientation(LinearLayout.VERTICAL);scroll.addView(desk);
        playerTabs=row(desk);
        String[] pages={"Pista","Práctica","Tramo A–B"};
        for(int i=0;i<pages.length;i++){final int index=i;Button button=ui.button(playerTabs,pages[i],()->selectPage(index));sectionButtons[i]=button;button.setLayoutParams(weight());}
        LinearLayout hero=heroCard=card(desk,skin.player,skin.line,14);
        hero.setBackground(skin.playerPanel());
        PracticeColumns now=new PracticeColumns(ui,850,18,.46f,false){
            @Override boolean split(int width,float scale){return shortWindow&&width>=d(560)||super.split(width,scale);}
        };infoHome=now.left;hero.addView(now);hero.setGravity(Gravity.CENTER_VERTICAL);seekHome=now.right;
        LinearLayout info=row(now.left);info.setGravity(Gravity.CENTER_VERTICAL);
        sleeve=image(R.drawable.sleeve_0);sleeve.setScaleType(ImageView.ScaleType.CENTER_CROP);skin.roundArt(sleeve,12);info.addView(sleeve,lp(112,112));
        LinearLayout copy=ui.box(1);copy.setPadding(d(18),0,d(8),0);info.addView(copy,weight());
        playerLabel=ui.label("PISTA DE DEMOSTRACIÓN",12,skin.accent);bold(playerLabel);playerLabel.setLetterSpacing(.07f);copy.addView(playerLabel);
        Track demo=Track.demo();ui.title=ui.label(demo.title,30,skin.text);bold(ui.title);ellipsis(ui.title,2);copy.addView(ui.title);
        ui.artist=ui.label(demo.artist,16,skin.muted);ellipsis(ui.artist,2);copy.addView(ui.artist);
        ui.save=ui.button(info,"",()->{if(ui.valid()){String k="star"+ui.e.track.key;ui.prefs.edit().putBoolean(k,!ui.prefs.getBoolean(k,false)).apply();ui.refresh();ui.changed();if(ui.prefs.getBoolean(k,false))ui.tutorial.done(Lesson.SAVE);}});
        skin.button(ui.save,skin.surface,skin.line,skin.text,12);skin.icon(ui.save,R.drawable.ic_bookmark);
        ui.seek=new StudioSlider(ui,skin.dark);ui.seek.setContentDescription("Posición de reproducción");
        now.right.addView(ui.seek,lp(-1,48));
        media=new MediaTransport(ui,"Pista anterior","Pista siguiente",()->ui.playback.changeTrack(-1),()->ui.e.skipBy(-10000),
            this::togglePlayback,this::stopPlayback,()->ui.e.skipBy(10000),()->ui.playback.changeTrack(1));
        now.right.addView(media,lp(-1,-2));ui.play=media.play;
        transport=row(now.right);transport.setGravity(Gravity.CENTER_VERTICAL);
        ui.clock=ui.label("0:00  /  "+Studio.time(demo.durationMs),15,skin.muted);skin.numeric(ui.clock);ui.clock.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);LinearLayout.LayoutParams clockSpace=weight();clockSpace.height=d(48);transport.addView(ui.clock,clockSpace);
        ui.practice.lyric=ui.label("",17,skin.accent);ui.practice.lyric.setVisibility(View.GONE);hero.addView(ui.practice.lyric);
        controls=card(desk,skin.surface,skin.line,16);top(controls,10);
        PracticeColumns practice=practiceControls=new PracticeColumns(ui,716,16,.49f,false){
            @Override boolean split(int width,float scale){return !pageMode&&!tallPractice&&super.split(width,scale);}
        };controls.addView(practice);
        LinearLayout tools=practice.left;loopTools=practice.right;
        workTitle=row(tools);workTitle.setGravity(Gravity.CENTER_VERTICAL);workTitle.addView(heading("Practicar",23),weight());
        metronome=action(workTitle,"Metrónomo",R.drawable.ic_tempo,()->{if(ui.valid())ui.practice.rhythm();});
        options=action(workTitle,"Más opciones",R.drawable.ic_wave,()->{if(ui.valid())ui.practice.options();});
        singing=row(tools);top(singing,4);
        voice=action(singing,"Afinación y voz",R.drawable.ic_mic,()->ui.vocal.show());
        ui.eqButton=action(singing,"Ecualizador",R.drawable.ic_eq,ui::equalizer);
        settings=ui.box(0);tools.addView(settings);top(settings,6);
        speedCard=setting(settings,"Velocidad",R.drawable.ic_tempo);
        ui.tempo=ui.button(speedCard,"Normal · 100 %",()->{if(ui.valid())ui.practice.tempo();});styleValue(ui.tempo);skin.icon(ui.tempo,R.drawable.ic_chevron,true);
        pitchCard=setting(settings,"Tonalidad · semitonos",R.drawable.ic_pitch);LinearLayout pitch=row(pitchCard);
        ui.lower=ui.button(pitch,"− Bajar",()->{if(ui.valid()){int before=ui.e.semitones;ui.e.transpose(before-1);if(before!=ui.e.semitones)ui.tutorial.done(Lesson.PITCH);}});ui.lower.setContentDescription("Bajar un semitono");
        ui.tone=ui.button(pitch,"Original",()->{if(ui.valid()){ui.e.setTransform(ui.e.speed,0,0);if(ui.e.semitones==0 && ui.e.cents==0)ui.tutorial.done(Lesson.ORIGINAL);}});styleValue(ui.tone);
        ui.tone.setLayoutParams(weight());ui.tone.setContentDescription("Restablecer tonalidad original");
        ui.raise=ui.button(pitch,"Subir +",()->{if(ui.valid()){int before=ui.e.semitones;ui.e.transpose(before+1);if(before!=ui.e.semitones)ui.tutorial.done(Lesson.PITCH);}});ui.raise.setContentDescription("Subir un semitono");
        top(pitch,5);
        skin.numeric(ui.tempo);skin.numeric(ui.tone);

        LinearLayout loopHeader=row(loopTools);ui.marks=heading("Repetir un fragmento",19);loopHeader.addView(ui.marks,weight());
        loopHelp=ui.label("",15,skin.muted);loopTools.addView(loopHelp);top(loopHelp,3);
        loopSeek=row(loopTools);loopPlay=ui.button(loopSeek,"▶",()->ui.play.performClick());loopPlay.setContentDescription("Reproducir tramo");loopPlay.setLayoutParams(lp(48,48));
        loopRow=row(loopTools);top(loopRow,4);
        pointA=ui.button(loopRow,"Fijar A",()->{if(ui.valid()&&BeatMarks.mark(ui,true,ui.e.pos()))ui.tutorial.done(Lesson.START);});
        pointB=ui.button(loopRow,"Fijar B",()->{if(ui.valid()&&BeatMarks.mark(ui,false,ui.e.pos()))ui.tutorial.done(Lesson.END);});
        skin.numeric(pointA);skin.numeric(pointB);
        actions=row(loopTools);top(actions,4);
        ui.loop=action(actions,"Repetir",R.drawable.ic_loop,()->{if(ui.valid()){if(ui.e.repeatAB)ui.e.exitLoop();else ui.e.startLoop();ui.tutorial.done(ui.e.repeatAB?Lesson.REPEAT:Lesson.RELEASE);}});
        Button snap=ui.button(actions,"Ajustar a negras",()->{if(ui.valid())BeatMarks.show(ui);});
        actions.setBaselineAligned(false);ui.loop.setLayoutParams(weight());snap.setLayoutParams(weight());
        loopCount=new CheckBox(skin.context);loopCount.setText("Contar cuatro pulsos antes de cada vuelta");loopCount.setTextColor(skin.text);
        loopTools.addView(loopCount);
        loopCount.setOnClickListener(v->{
            ui.e.countBeforeLoop=loopCount.isChecked();
            if(!ui.e.countBeforeLoop && ui.e.counting)ui.e.finishCount();
            ui.playback.remember();
            if(ui.e.countBeforeLoop)ui.tutorial.done(Lesson.COUNT_IN);
        });
        fragments=ui.button(loopTools,"Mis fragmentos",()->{if(ui.valid())ui.practice.fragments.show();});
        playerShortcuts=row(desk);top(playerShortcuts,6);
        Button sections=ui.button(playerShortcuts,"Secciones y letras",()->{if(ui.valid())ui.practice.marks();});
        Button wave=ui.button(playerShortcuts,"Forma de onda",()->{if(ui.valid())ui.practice.waveform();});
        skin.actionIconWhenWide(sections,R.drawable.ic_queue);
        skin.actionIconWhenWide(wave,R.drawable.ic_wave);
        sections.setLayoutParams(weight());LinearLayout.LayoutParams waveSpace=weight();waveSpace.leftMargin=d(6);wave.setLayoutParams(waveSpace);
        ((LinearLayout.LayoutParams)heroCard.getLayoutParams()).weight=1;
        ((LinearLayout.LayoutParams)controls.getLayoutParams()).weight=1;
        controls.setGravity(Gravity.CENTER_VERTICAL);
        layout();update();applyAppearance();
    }
    final LinearLayout settings,speedCard,pitchCard,loopRow;
    private int d(int n){return ui.dp(n);}
    LinearLayout.LayoutParams lp(int w,int h){return new LinearLayout.LayoutParams(w<0?w:d(w),h<0?h:d(h));}
    LinearLayout.LayoutParams weight(){return new LinearLayout.LayoutParams(0,-2,1);}
    void bold(TextView v){v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);}
    TextView heading(String text,int size){TextView v=ui.label(text,size,skin.text);bold(v);v.setLetterSpacing(-.018f);return v;}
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
    boolean wide(){
        android.content.res.Configuration c=ui.getResources().getConfiguration();
        return c.screenWidthDp>=880 || (c.screenWidthDp>=740 && c.screenWidthDp>c.screenHeightDp);
    }
    void practiceContent(View content){
        if(content!=null)playerY=scroll.getScrollY();
        scroll.removeAllViews();scroll.addView(content==null?playerContent:content);
        int y=content==null?playerY:0;scroll.post(()->scroll.scrollTo(0,y));pane(true);ui.refresh();
    }
    private void mainMenu(){
        PopupMenu menu=new PopupMenu(skin.context,headerMenu);
        if(DisplayOption.LISTS.enabled(ui)||ui.tutorial.at(Lesson.LISTS))menu.getMenu().add(0,1,0,"Listas");
        if(DisplayOption.MIX.enabled(ui)||ui.tutorial.at(Lesson.MIX))menu.getMenu().add(0,2,1,"Mezclador");
        menu.getMenu().add(0,3,2,"Ajustes");
        menu.setOnMenuItemClickListener(item->{switch(item.getItemId()){
            case 1:lists.performClick();break;
            case 2:mix.performClick();break;
            case 3:preferences.performClick();break;
            default:return false;
        }return true;});menu.show();
    }
    void selectPage(int index){
        page=index;playerTabs.setVisibility(pageMode?View.VISIBLE:View.GONE);
        boolean pair=pageMode&&combinedPractice;
        sectionButtons[0].setText(pair?"Pista y práctica":"Pista");
        sectionButtons[1].setVisibility(pair?View.GONE:View.VISIBLE);
        heroCard.setVisibility(pageMode&&page!=0&&!(pair&&page==1)?View.GONE:View.VISIBLE);
        controls.setVisibility(pageMode&&page==0&&!pair?View.GONE:View.VISIBLE);
        practiceControls.left.setVisibility(pageMode&&page==2?View.GONE:View.VISIBLE);
        practiceControls.right.setVisibility(pageMode&&page!=2?View.GONE:View.VISIBLE);
        workTitle.getChildAt(0).setVisibility(pageMode?View.GONE:View.VISIBLE);
        ui.marks.setVisibility(pageMode?View.GONE:View.VISIBLE);
        showLoopHelp();
        boolean marking=pageMode&&page==2;
        loopSeek.setVisibility(marking?View.VISIBLE:View.GONE);
        LinearLayout dest=marking?loopSeek:seekHome;
        if(ui.seek.getParent()!=dest){
            ((ViewGroup)ui.seek.getParent()).removeView(ui.seek);
            if(marking)dest.addView(ui.seek,new LinearLayout.LayoutParams(0,d(48),1));
            else dest.addView(ui.seek,0,lp(-1,48));
        }
        loopPlay.setText(ui.e.playing?"Ⅱ":"▶");loopPlay.setContentDescription(ui.e.playing?"Pausar":"Reproducir");

        for(int i=0;i<sectionButtons.length;i++)styleTab(sectionButtons[i],i==(pair&&page==1?0:page));
        if(pageMode)scroll.scrollTo(0,0);
    }
    View revealControl(View v){
        if(headerMenu.isShown()&&(v==mix||v==preferences||v==lists))return headerMenu;
        if(pageMode){
            for(View target=v;target!=null && target.getParent() instanceof View;target=(View)target.getParent()){
                if(target==heroCard){selectPage(0);break;}
                if(target==practiceControls.left){selectPage(1);break;}
                if(target==practiceControls.right){selectPage(2);break;}
            }
        }
        return v;
    }
    private void libraryMenu(){
        PopupMenu menu=new PopupMenu(skin.context,explore);
        menu.getMenu().add(0,1,0,"Explorar colección");
        menu.getMenu().add(0,2,1,"Gestión de biblioteca");
        menu.getMenu().add(0,3,2,"Papelera").setIcon(R.drawable.ic_trash);
        menu.setForceShowIcon(true);
        menu.setOnMenuItemClickListener(item->{
            switch(item.getItemId()){
                case 1: ui.browser.show();break;
                case 2: ui.browser.manage();break;
                case 3: ui.browser.tools.trash();break;
                default:return false;
            }
            return true;
        });
        menu.show();
    }
    private void toggleLibrary(){
        if(wide()){
            collapsed=!collapsed;
            ui.prefs.edit().putBoolean("library.collapsed",collapsed).apply();
            layout();
        }else pane(!showPlayer);
    }
    private void selectPane(boolean player){
        boolean leftKaraoke=ui.karaoke.panel!=null;
        ui.karaoke.openingStage=null;
        ui.karaoke.close();
        pane(player);
        if(leftKaraoke && player)ui.tutorial.done(Lesson.KARAOKE);
    }
    void pane(boolean player){showPlayer=player;visibility();ui.syncBack();}
    void visibility(){
        boolean wide=wide();
        boolean expanded=wide?!collapsed:!showPlayer;
        tabLibrary.setStateDescription(expanded?"Abierta":"Cerrada");
        library.setVisibility((wide?!collapsed:!showPlayer)?View.VISIBLE:View.GONE);
        LinearLayout.LayoutParams playerSpace=(LinearLayout.LayoutParams)scroll.getLayoutParams();
        int gap=wide&&!collapsed?d(12):0;
        if(playerSpace.leftMargin!=gap){playerSpace.leftMargin=gap;scroll.setLayoutParams(playerSpace);}scroll.setVisibility(wide||showPlayer?View.VISIBLE:View.GONE);
        boolean singing=ui.karaoke.panel!=null;
        styleTab(tabLibrary,expanded);
        if(wide && expanded)skin.button(tabLibrary,skin.soft,skin.line,skin.text,14);
        styleTab(tabPlayer,!singing && (wide || showPlayer));
        styleTab(karaoke,singing);styleTab(midi,false);
        if(headerMenu.getVisibility()==View.VISIBLE){
            for(Button tab:new Button[]{tabLibrary,tabPlayer,karaoke,midi})tab.setPadding(d(4),0,d(4),0);
        }
    }
    private void styleTab(Button tab,boolean active){
        skin.tab(tab,active);
    }
    void layout(){
        int w=ui.getResources().getConfiguration().screenWidthDp;
        boolean wide=wide(),compact=w<600;int gutter=compact?8:14;
        int libraryWidth=Math.min(420,Math.max(304,w/3-20));
        libraryWidth=Math.min(w/2,Math.max(260,libraryWidth+(DisplayScale.WIDTH.read(ui)-1)*64));
        int playerWidth=w-2*gutter-(wide&&!collapsed?libraryWidth+12:0);
        float fontScale=Math.max(1f,ui.getResources().getConfiguration().fontScale);
        int innerWidth=playerWidth-32;
        int height=ui.getResources().getConfiguration().screenHeightDp;
        tallPractice=height>w && height>=Math.round(1080*fontScale) && innerWidth>=600*fontScale;
        LinearLayout clockHome=innerWidth<Math.round(410*fontScale)?seekHome:transport;
        if(ui.clock.getParent()!=clockHome){
            ((ViewGroup)ui.clock.getParent()).removeView(ui.clock);
            if(clockHome==seekHome)clockHome.addView(ui.clock,0,lp(-1,-2));
            else{LinearLayout.LayoutParams time=weight();time.height=d(48);clockHome.addView(ui.clock,time);}
        }
        boolean splitPractice=!tallPractice && innerWidth>=Math.round(716*fontScale);
        int toolsWidth=splitPractice?(int)((innerWidth-16)*.49f):innerWidth;
        boolean stack=toolsWidth<Math.round(550*fontScale);
        pageMode=height<635*fontScale || (innerWidth<716*fontScale && height<1060*fontScale);
        if(pageMode){stack=innerWidth<Math.round(550*fontScale);splitPractice=false;}
        shortWindow=height<500&&innerWidth>470;
        LinearLayout utilityHome=shortWindow&&innerWidth>=560?infoHome:seekHome;
        if(transport.getParent()!=utilityHome){
            ((ViewGroup)transport.getParent()).removeView(transport);utilityHome.addView(transport);
        }
        int targetHeight=d(tallPractice?Math.min(70,48+(height-1000)/6):48);
        for(Button b:new Button[]{ui.tempo,ui.tone,ui.lower,ui.raise,voice,metronome,options,pointA,pointB,ui.loop,fragments}){
            b.setMinHeight(targetHeight);b.setMinimumHeight(targetHeight);
        }
        ui.pad(heroCard,shortWindow?6:14);ui.pad(controls,shortWindow?6:12);
        top(controls,pageMode?4:8);
        boolean voiceInHeader=shortWindow;
        LinearLayout voiceDest=voiceInHeader?workTitle:singing;
        if(voice.getParent()!=voiceDest){
            ((ViewGroup)voice.getParent()).removeView(voice);
            LinearLayout.LayoutParams space=lp(-2,-2);if(voiceInHeader)space.leftMargin=d(6);voiceDest.addView(voice,space);
        }
        LinearLayout eqHome=shortWindow?workTitle:singing;
        if(ui.eqButton.getParent()!=eqHome){
            ((ViewGroup)ui.eqButton.getParent()).removeView(ui.eqButton);
            LinearLayout.LayoutParams space=lp(-2,-2);space.leftMargin=d(6);eqHome.addView(ui.eqButton,space);
        }
        singing.setVisibility(shortWindow?View.GONE:View.VISIBLE);
        LinearLayout repeatDest=shortWindow?loopRow:actions;
        if(ui.loop.getParent()!=repeatDest){((ViewGroup)ui.loop.getParent()).removeView(ui.loop);repeatDest.addView(ui.loop,shortWindow?repeatDest.getChildCount():0,weight());}
        LinearLayout countDest=shortWindow?actions:loopTools;
        if(loopCount.getParent()!=countDest){((ViewGroup)loopCount.getParent()).removeView(loopCount);countDest.addView(loopCount,shortWindow?0:loopTools.getChildCount(),shortWindow?weight():lp(-1,-2));}
        if(fragments.getParent()!=countDest){((ViewGroup)fragments.getParent()).removeView(fragments);countDest.addView(fragments,shortWindow?weight():lp(-1,-2));}
        loopCount.setText(countLabel());
        selectPage(page);
        boolean menuOnly=w<Math.round(630*fontScale);
        boolean singleHeader=!menuOnly || w>=Math.round(425*fontScale);
        toolbar.setVisibility(menuOnly?View.GONE:View.VISIBLE);
        headerMenu.setVisibility(menuOnly?View.VISIBLE:View.GONE);
        header.getChildAt(0).setVisibility(menuOnly&&singleHeader?View.GONE:View.VISIBLE);
        boolean fullHeader=w>=Math.round(1040*fontScale);
        header.getChildAt(1).setVisibility(!singleHeader||fullHeader?View.VISIBLE:View.GONE);
        if((nav.getParent()==header)!=singleHeader){
            ((ViewGroup)nav.getParent()).removeView(nav);
            if(singleHeader)header.addView(nav,header.indexOfChild(toolbar),new LinearLayout.LayoutParams(0,-2,1));
            else root.addView(nav,2,lp(-1,-2));
        }
        header.getChildAt(1).setLayoutParams(singleHeader?lp(-2,-2):weight());
        for(Button b:new Button[]{tabLibrary,tabPlayer,karaoke,midi})b.setMinWidth(d(48));
        nav.setGravity((singleHeader?Gravity.CENTER_HORIZONTAL:Gravity.START)|Gravity.CENTER_VERTICAL);
        int verticalGutter=shortWindow?3:compact?8:10;
        body.removeAllViews();body.setPadding(d(gutter),d(verticalGutter),d(gutter),d(verticalGutter));
        body.addView(library,wide?lp(libraryWidth,-1):lp(-1,-1));
        LinearLayout.LayoutParams right=wide?new LinearLayout.LayoutParams(0,-1,1):lp(-1,-1);
        if(wide)right.leftMargin=d(18);body.addView(scroll,right);
        boolean icons=compact||(singleHeader&&!fullHeader)||DisplayOption.ICONS.enabled(ui);
        lists.setText(icons?"":"Listas");mix.setText(icons?"":"Mezclador");
        preferences.setText(icons?"":"Ajustes");preferences.setContentDescription("Ajustes");
        lists.setContentDescription("Listas y reproducción");mix.setContentDescription("Mezclador");
        header.setPadding(d(compact?6:16),d(4),d(compact?6:16),d(4));nav.setPadding(d(8),0,d(8),0);
        settings.setOrientation(stack?1:0);
        speedCard.setLayoutParams(stack?lp(-1,-2):new LinearLayout.LayoutParams(0,-1,1));
        LinearLayout.LayoutParams p=stack?lp(-1,-2):new LinearLayout.LayoutParams(0,-1,1.4f);
        if(stack)p.topMargin=d(8);else p.leftMargin=d(10);pitchCard.setLayoutParams(p);
        int artSize=(shortWindow?40:compact?54:Math.min(200,Math.min(innerWidth/4,Math.max(64,(height-530)/3))))+(DisplayScale.ARTWORK.read(ui)-1)*(compact?12:24);
        sleeve.setLayoutParams(lp(artSize,artSize));ui.title.setTextSize(compact?21:28);
        ui.eqButton.setText(shortWindow?"":"Ecualizador");ui.eqButton.setContentDescription("Ecualizador");
        int loopWidth=splitPractice?innerWidth-toolsWidth-16:innerWidth;
        boolean narrowMarks=loopWidth<Math.round(310*fontScale);
        loopRow.setOrientation(narrowMarks?1:0);
        for(Button b:new Button[]{pointA,pointB}){
            LinearLayout.LayoutParams params=narrowMarks?lp(-1,-2):weight();params.rightMargin=narrowMarks?0:d(4);
            if(narrowMarks)params.topMargin=d(4);b.setLayoutParams(params);
        }
        visibility();
    }
    void applyAppearance(){
        guideAccess();
        sleeve.setVisibility(DisplayOption.COVER.enabled(ui)?View.VISIBLE:View.GONE);
        showLoopHelp();
        adapter.notifyDataSetChanged();
    }
    void guideAccess(){
        ui.eqButton.setVisibility(DisplayOption.EQ.enabled(ui)||ui.tutorial.teachingEq()?View.VISIBLE:View.GONE);
        mix.setVisibility(DisplayOption.MIX.enabled(ui)||ui.tutorial.at(Lesson.MIX)?View.VISIBLE:View.GONE);
        lists.setVisibility(DisplayOption.LISTS.enabled(ui)||ui.tutorial.at(Lesson.LISTS)?View.VISIBLE:View.GONE);
    }
    private void showLoopHelp(){loopHelp.setVisibility(!shortWindow&&DisplayOption.LOOP_HELP.enabled(ui)?View.VISIBLE:View.GONE);}
    private String countLabel(){return shortWindow?"Cuenta previa":"Contar cuatro pulsos antes de cada vuelta · "+ui.playback.beat.bpm+" BPM";}
    final MediaTransport media;
    private void stopPlayback(){ui.practice.cancelCount();ui.e.stopAtStart();media.playing(false);}
    private void togglePlayback(){
        if(ui.e.playing){Lesson step=ui.tutorial.at(Lesson.STOP)?Lesson.STOP:Lesson.PAUSE;ui.e.pause();ui.tutorial.done(step);}
        else if(ui.e.prepared)ui.e.play();
        else if(ui.e.player!=null){ui.e.autoStart=!ui.e.autoStart;media.playing(ui.e.autoStart);}
        else if(ui.e.track==null)ui.open(Track.demo());
        else ui.open(ui.e.track);
    }
    void updateTrackArrows(){
        boolean enabled=ui.playback.canChangeTrack();media.previous.setEnabled(enabled);media.next.setEnabled(enabled);
    }
    void update(){
        boolean ready=ui.e.prepared;
        for(View v:new View[]{ui.seek,ui.eqButton,ui.tempo,ui.tone,ui.save,pointA,pointB,ui.loop,options,metronome,fragments,loopCount})v.setEnabled(ready);
        loopCount.setChecked(ui.e.countBeforeLoop);
        loopCount.setText(countLabel());loopPlay.setText(ui.e.playing?"Ⅱ":"▶");loopPlay.setContentDescription(ui.e.playing?"Pausar":"Reproducir");
        boolean clickOn=ready && ui.playback.beat.enabled;
        metronome.setText(clickOn?"Metrónomo · "+ui.playback.beat.bpm+" BPM":"Metrónomo");
        ui.lower.setEnabled(ready&&ui.e.semitones>-12);ui.raise.setEnabled(ready&&ui.e.semitones<12);
        media.playing(ui.e.playing||(!ready&&ui.e.player!=null&&ui.e.autoStart));media.rewind.setEnabled(ready);media.forward.setEnabled(ready);
        media.stop.setEnabled(ui.e.track!=null);updateTrackArrows();
        boolean saved=ready&&ui.prefs.getBoolean("star"+ui.e.track.key,false);
        skin.icon(ui.save,saved?R.drawable.ic_saved:R.drawable.ic_bookmark);ui.save.setContentDescription(saved?"Quitar del repertorio":"Añadir al repertorio");
        ui.save.setText(saved?"En repertorio":"Guardar");
        playerLabel.setText(ui.e.track==null?"CANCIÓN DE MUESTRA":ui.e.playing?"EN REPRODUCCIÓN":ready?"EN PAUSA":"REPRODUCTOR");
        loopHelp.setText(!ready?"Para practicar, elige una canción o toca Reproducir.":
            ui.e.repeatAB?(ui.e.playing?"Repitiendo de ":"Repetición en pausa · de ")+Studio.time(ui.e.a)+" a "+Studio.time(ui.e.b)+"."
            :"Mueve la barra de la canción para marcar dónde empieza y termina el fragmento.");
        fragments.setText(ui.e.routine==null?"Mis fragmentos":"Rutina · "+ui.e.routineStatus());
        ((StudioSlider)ui.seek).setRange(ready?ui.e.a:0,ready?ui.e.b:0,ui.e.repeatAB);
        pointA.setText(ready?"A · Inicio  "+BeatMarks.time(ui.e.a):"Marcar inicio");pointB.setText(ready?"B · Fin  "+BeatMarks.time(ui.e.b):"Marcar fin");
        pointA.setContentDescription("Fijar inicio A en la posición actual");pointB.setContentDescription("Fijar final B en la posición actual");
        skin.button(ui.loop,ui.e.repeatAB?Skin.GOLD:skin.soft,skin.line,ui.e.repeatAB?Skin.INK:skin.text,8);adapter.notifyDataSetChanged();
    }
    void filterChanged(){
        updateTrackArrows();
        libraryTitle.setText(ui.karaoke.panel!=null?"Karaokes":"Audios");
        String activeFilter=!ui.rehearsalList.isEmpty()?"Lista · "+ui.rehearsalList:ui.browser.query.length()>0?"Búsqueda · "+ui.browser.query:ui.browser.category!=0?ui.browser.group:"";
        scope.setText(activeFilter);filterSummary.setVisibility(activeFilter.isEmpty()?View.GONE:View.VISIBLE);
        empty.setText(!activeFilter.isEmpty()?"Sin coincidencias. Toca Quitar filtro para volver.":ui.onlySaved?"Tu repertorio está vacío. Elige una canción en Todas y toca Guardar en el reproductor.":ui.karaoke.panel!=null?"Importa una canción de karaoke, un video o una letra para empezar.":"No hay canciones que coincidan. Cambia el filtro en Explorar.");
        int active=skin.dark?skin.accent:Skin.INK, onActive=skin.dark?Skin.INK:Skin.PAPER;
        skin.button(all,ui.onlySaved?skin.soft:active,0,ui.onlySaved?skin.text:onActive,8);
        skin.button(ui.filter,ui.onlySaved?active:skin.soft,0,ui.onlySaved?onActive:skin.text,8);
        all.setSelected(!ui.onlySaved);ui.filter.setSelected(ui.onlySaved);adapter.notifyDataSetChanged();
    }
    final class SongRow extends LinearLayout{
        final ImageView art;final TextView name,artist,duration,category;
        final View indicator;final android.graphics.drawable.Drawable highlight;
        SongRow(){
            super(ui);setGravity(Gravity.CENTER_VERTICAL);setPadding(d(8),d(4),d(8),d(4));setMinimumHeight(d(54));
            highlight=skin.shape(skin.selected,0,9);
            indicator=new View(ui);indicator.setBackground(skin.shape(skin.accent,0,2));
            LinearLayout.LayoutParams line=lp(3,24);line.rightMargin=d(6);addView(indicator,line);
            art=image(R.drawable.thumb_0);skin.roundArt(art,7);addView(art,lp(36,36));name=ui.label("",16,skin.text);
            LinearLayout labels=ui.box(1);labels.setPadding(d(11),0,d(6),0);addView(labels,weight());
            category=ui.label("",13,skin.accent);labels.addView(category);ellipsis(name,2);labels.addView(name);artist=ui.label("",14,skin.muted);ellipsis(artist,1);labels.addView(artist);duration=ui.label("",13,skin.muted);skin.numeric(duration);addView(duration);
        }
    }
    final class Songs extends BaseAdapter{
        public int getCount(){return ui.shown.size();}
        public Track getItem(int i){return ui.shown.get(i);}
        public long getItemId(int i){return i;}
        public View getView(int i,View convert,ViewGroup parent){
            SongRow r=convert instanceof SongRow?(SongRow)convert:new SongRow();Track t=getItem(i);boolean current=ui.versions.contains(t,ui.e.track);
            boolean heading=ui.rehearsalList.isEmpty()&&ui.prefs.getBoolean("library.grouped",true)&&(i==0||!getItem(i-1).categoryName().equals(t.categoryName()));r.category.setVisibility(heading?View.VISIBLE:View.GONE);if(heading)r.category.setText(t.categoryName());
            boolean compact=DisplayOption.COMPACT.enabled(ui);
            r.setMinimumHeight(d(compact?48:54));r.setPadding(d(8),d(compact?1:4),d(8),d(compact?1:4));ellipsis(r.name,compact?1:2);
            r.art.setVisibility(DisplayOption.ART.enabled(ui)?View.VISIBLE:View.GONE);
            r.duration.setVisibility(DisplayOption.DURATION.enabled(ui)?View.VISIBLE:View.GONE);
            r.art.setImageResource(Skin.THUMBS[Skin.sleeve(t)]);int versions=ui.versions.count(t);r.name.setText(t.title);r.duration.setText(t.durationMs>=1000?Studio.time(t.durationMs):t.durationMs>0?"<1 s":"");
            String detail=DisplayOption.ARTIST.enabled(ui)&&!"Artista desconocido".equals(t.artist)?t.artist:"";
            if(versions>1)detail+=(detail.isEmpty()?"":"  ·  ")+versions+" versiones";
            r.artist.setText(detail);r.artist.setVisibility(detail.isEmpty()?View.GONE:View.VISIBLE);
            r.name.setTextSize(16+(DisplayScale.NAMES.read(ui)-1)*3);
            r.name.setTypeface(Typeface.DEFAULT,current?Typeface.BOLD:Typeface.NORMAL);
            r.setBackground(current?r.highlight:null);r.indicator.setAlpha(current?1:0);r.setActivated(current);return r;
        }
    }
}
