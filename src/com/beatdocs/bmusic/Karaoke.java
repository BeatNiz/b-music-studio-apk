package com.beatdocs.bmusic;

import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import java.util.*;
import java.util.regex.*;

/** Song times always use the source timeline, even during tempo or pitch practice. */
final class Karaoke {
    private static final Pattern TIME=Pattern.compile("\\[(\\d{1,3}):([0-5]\\d)(?:[.:](\\d{1,3}))?\\]");
    private static final Pattern META=Pattern.compile("\\[(ar|al|ti|au|by|re|ve|length):.*\\]",Pattern.CASE_INSENSITIVE);
    private static final Pattern OFFSET=Pattern.compile("\\[offset:([+-]?\\d{1,8})\\]",Pattern.CASE_INSENSITIVE);
    final Studio ui;
    final TreeMap<Integer,String> lines=new TreeMap<Integer,String>(),draft=new TreeMap<Integer,String>();
    List<String> pending;
    LinearLayout panel;
    StudioDialog editor;
    KaraokeStage stage;
    static String plain(String line){return WORD.matcher(line).replaceAll("");}
    private void openStageView(){
        if(stage!=null || panel==null || pending!=null)return;
        stage=new KaraokeStage(this,graphics!=null && graphics.getVisibility()==View.VISIBLE?graphics:null);
        stage.show();
    }
    void togglePlayback(){
        if(ui.vocal.karaokeTake)return;
        if(ui.e.playing)ui.e.pause();
        else{ui.e.play();if(ui.e.playing)openStageView();}
        update(ui.e.pos());
    }
    void stopPlayback(){
        if(ui.vocal.karaokeTake)ui.vocal.halt();
        ui.e.stopAtStart();
        update(0);
    }
    void skip(int milliseconds){
        if(!ui.vocal.karaokeTake)ui.e.skipBy(milliseconds);
    }
    private EditText editorInput;
    private String originalText,editorKey;
    Track song;
    private CdgView graphics;
    private Button graphicsToggle;
    Track openingStage;
    FillingLyric current;
    TextView next,clock;
    KaraokeTransport transport;
    Button mark,repeat,record;
    SeekBar timeline;
    boolean scrubbing;
    TextView settingsSummary;
    Track documentSong;
    String documentText;
    static final int READ_LYRICS=281,WRITE_LYRICS=282;
    int activeTime,lastSecond,delay;

    boolean transportPlaying;
    SongChords chords;TextView chordLabel;PartDesk partDesk;
    LyricStyle lyricStyle;
    Karaoke(Studio ui){this.ui=ui;}
    StudioDialog wordEditor;
    void editStyle(){
        lyricStyle.edit(()->{
            lyricStyle.applyPreview(current,true);lyricStyle.applyPreview(next,false);
            activeTime=Integer.MIN_VALUE;update(ui.e.pos());
            if(stage!=null)stage.refreshStyle();
        });
    }
    String key(){return "karaoke.lrc."+song.reference;}
    static String stamp(int ms){
        return String.format(Locale.US,"[%02d:%02d.%03d]",ms/60000,ms/1000%60,ms%1000);
    }
    static String encode(Map<Integer,String> map){
        StringBuilder text=new StringBuilder();
        for(Map.Entry<Integer,String> e:map.entrySet())text.append(stamp(e.getKey())).append(e.getValue()).append('\n');
        return text.toString();
    }
    static final Pattern WORD=Pattern.compile("<(\\d{1,3}):([0-5]\\d)(?:[.:](\\d{1,3}))?>");
    private String phrase="";
    private final ArrayList<Integer> wordTimes=new ArrayList<Integer>(),wordStarts=new ArrayList<Integer>();
    private int lit=-2;
    private void prepareWords(String raw){
        Matcher tags=WORD.matcher(raw);StringBuilder text=new StringBuilder();int end=0;
        wordTimes.clear();wordStarts.clear();lit=-2;
        while(tags.find()){
            text.append(raw,end,tags.start());end=tags.end();String fraction=tags.group(3);
            int at=(Integer.parseInt(tags.group(1))*60+Integer.parseInt(tags.group(2)))*1000+
                (fraction==null?0:Integer.parseInt((fraction+"00").substring(0,3)));
            if(wordTimes.isEmpty()||at>=wordTimes.get(wordTimes.size()-1)){
                wordTimes.add(at);wordStarts.add(text.length());
            }
        }
        phrase=text.append(raw.substring(end)).toString();current.setText(phrase);
    }
    float fillOffset;
    private int phraseEnd;
    private void highlight(int position){
        if(lyricStyle.progressive() && activeTime>=0){
            int found=Collections.binarySearch(wordTimes,position);
            int word=found>=0?found:-found-2;
            while(word+1<wordTimes.size() && wordTimes.get(word+1)<=position)word++;
            int start=word<0?activeTime:wordTimes.get(word);
            int from=word<0?0:wordStarts.get(word);
            int end=word+1<wordTimes.size()?wordTimes.get(word+1):phraseEnd;
            int to=word+1<wordTimes.size()?wordStarts.get(word+1):phrase.length();
            float phase=Math.max(0f,Math.min(1f,(position-start)/(float)Math.max(1,end-start)));
            fillOffset=from+(to-from)*phase;current.fill(fillOffset);return;
        }
        fillOffset=0;current.fill(0);
        if(wordTimes.isEmpty())return;
        int found=Collections.binarySearch(wordTimes,position);
        int i=found>=0?found:-found-2;if(lit==i)return;lit=i;
        android.text.SpannableString text=new android.text.SpannableString(phrase);
        if(i>=0){int end=i+1<wordStarts.size()?wordStarts.get(i+1):phrase.length();
            if(end>wordStarts.get(i))text.setSpan(new android.text.style.ForegroundColorSpan(lyricStyle.advanceColor()),wordStarts.get(i),end,android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);}
        current.setText(text);
    }
    private String draftKey(){return "karaoke.draft."+song.reference;}
    private void saveDraft(){
        org.json.JSONArray marks=new org.json.JSONArray();
        for(int at:draft.keySet())marks.put(at);
        ui.prefs.edit().putString(draftKey(),new org.json.JSONArray().put(new org.json.JSONArray(pending)).put(marks).toString()).apply();ui.refresh();
    }
    private void restoreDraft(){
        String stored=ui.prefs.getString(draftKey(),null);if(stored==null)return;
        try{
            org.json.JSONArray all=new org.json.JSONArray(stored),words=all.getJSONArray(0),marks=all.getJSONArray(1);
            if(words.length()==0||marks.length()>=words.length())return;
            ArrayList<String> restored=new ArrayList<String>();
            for(int i=0;i<words.length();i++)restored.add(words.getString(i));
            for(int i=0;i<marks.length();i++)draft.put(marks.getInt(i),restored.get(i));pending=restored;
        }catch(org.json.JSONException invalid){draft.clear();}
    }
    static class Lyrics {
        final List<String> plain=new ArrayList<String>();
        final TreeMap<Integer,String> timed=new TreeMap<Integer,String>();
        Lyrics(String text,int duration){
            text=text.replace("\uFEFF","");
            if(text.length()>64000)throw new IllegalArgumentException("La letra supera los 64 000 caracteres.");
            int offset=0;
            for(String line:text.split("\n")){
                Matcher m=OFFSET.matcher(line.trim());
                if(m.matches())offset=Integer.parseInt(m.group(1));
            }
            for(String raw:text.split("\n")){
                String line=raw.trim();
                if(line.isEmpty()||META.matcher(line).matches()||OFFSET.matcher(line).matches())continue;
                Matcher m=TIME.matcher(line);
                ArrayList<Integer> times=new ArrayList<Integer>();int end=0;
                while(m.find(end)&&m.start()==end){
                    String f=m.group(3);
                    int ms=(Integer.parseInt(m.group(1))*60+Integer.parseInt(m.group(2)))*1000+
                        (f==null?0:Integer.parseInt((f+"00").substring(0,3)));
                    times.add(Math.max(0,ms-offset));end=m.end();
                }
                if(times.isEmpty()){
                    if(line.matches("^\\[\\d.*"))throw new IllegalArgumentException("Revisa las marcas de tiempo. Usa [mm:ss.xx].");
                    plain.add(line);
                }else for(int at:times){
                    if(at>=duration)throw new IllegalArgumentException("Hay una línea fuera de la duración de esta canción.");
                    String words=line.substring(end).trim();
                    if(offset!=0){
                        Matcher w=WORD.matcher(words);StringBuffer adjusted=new StringBuffer();
                        while(w.find()){
                            String frac=w.group(3);
                            int time=(Integer.parseInt(w.group(1))*60+Integer.parseInt(w.group(2)))*1000+
                                (frac==null?0:Integer.parseInt((frac+"00").substring(0,3)));
                            String tag=stamp(Math.max(0,time-offset)).replace('[','<').replace(']','>');
                            w.appendReplacement(adjusted,tag);
                        }
                        w.appendTail(adjusted);words=adjusted.toString();
                    }
                    String old=timed.get(at);
                    timed.put(at,old==null||old.isEmpty()?words:old+" "+words);
                }
            }
            if(plain.isEmpty()&&timed.isEmpty())throw new IllegalArgumentException("Escribe al menos una línea.");
            if(!plain.isEmpty()&&!timed.isEmpty())throw new IllegalArgumentException("Pon tiempo a todas las líneas o pega toda la letra sin tiempos.");
        }
    }
    void show(){
        if(!ui.valid())return;
        if(panel!=null && song==ui.e.track){ui.desk.pane(true);return;}
        if(panel!=null)close();
        transportPlaying=false;graphics=null;song=ui.e.track;delay=ui.prefs.getInt("karaoke.delay."+song.reference,0);pending=null;lines.clear();draft.clear();
        String saved=ui.prefs.getString(key(),"");
        if(saved.isEmpty())lines.putAll(ui.practice.cues);
        else try{lines.putAll(new Lyrics(saved,Integer.MAX_VALUE).timed);}catch(IllegalArgumentException ignored){}
        KaraokeWorkspace box=new KaraokeWorkspace(ui);
        LinearLayout stage=box.left, tools=box.right;
        ui.pad(stage,14);stage.setBackground(new StageLights(ui));
        restoreDraft();
        LinearLayout header=ui.desk.row(stage);
        TextView heading=ui.desk.heading(song.title,21);ui.desk.ellipsis(heading,2);
        ui.skin.icon(heading,R.drawable.ic_mic);header.addView(heading,ui.desk.weight());
        clock=ui.label("",15,ui.skin.muted);ui.skin.numeric(clock);header.addView(clock);
        chords=new SongChords(ui,song);chordLabel=ui.label("",17,ui.skin.accent);stage.addView(chordLabel);
        LinearLayout lyrics=ui.box(1);lyrics.setGravity(Gravity.CENTER_VERTICAL);
        stage.addView(lyrics,new LinearLayout.LayoutParams(-1,-2,1));
        current=new FillingLyric(ui);current.setTextColor(ui.skin.text);current.setGravity(Gravity.CENTER);current.setMinHeight(ui.dp(64));
        current.setTypeface(Typeface.DEFAULT,Typeface.BOLD);lyrics.addView(current);
        next=ui.label("",20,ui.skin.muted);next.setGravity(Gravity.CENTER);lyrics.addView(next);
        java.io.File cdg=CdgView.file(ui,song.reference);
        if(cdg.isFile())try{
            graphics=new CdgView(ui,cdg);
            lyrics.addView(graphics,new LinearLayout.LayoutParams(-1,ui.dp(160)));
            boolean visible=!ui.prefs.getBoolean("karaoke.textOnly."+song.reference,false);
            Runnable visibility=()->{
                boolean show=graphics.getVisibility()==View.VISIBLE;
                current.setVisibility(show?View.GONE:View.VISIBLE);next.setVisibility(show?View.GONE:View.VISIBLE);
            };
            graphics.setVisibility(visible?View.VISIBLE:View.GONE);visibility.run();
            Button toggle=graphicsToggle=ui.button(stage,visible?"Ver letra de texto":"Ver gráficos CD+G",()->{});
            toggle.setOnClickListener(v->{
                boolean toText=graphics.getVisibility()==View.VISIBLE;
                graphics.setVisibility(toText?View.GONE:View.VISIBLE);visibility.run();
                toggle.setText(toText?"Ver gráficos CD+G":"Ver letra de texto");
                ui.prefs.edit().putBoolean("karaoke.textOnly."+song.reference,toText).apply();
                if(!toText)graphics.seek(ui.e.pos());
            });
        }catch(java.io.IOException e){graphics=null;ui.toast(e.getMessage());}
        timeline=new StudioSlider(ui,ui.skin.dark);timeline.setMax(ui.e.duration());timeline.setContentDescription("Posición en la canción");
        stage.addView(timeline,new LinearLayout.LayoutParams(-1,ui.dp(48)));
        timeline.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar b){scrubbing=true;}
            public void onProgressChanged(SeekBar b,int n,boolean user){if(user)clock.setText(Studio.time(n));}
            public void onStopTrackingTouch(SeekBar b){scrubbing=false;ui.e.seek(b.getProgress());lastSecond=-1;}
        });scrubbing=false;
        transport=new KaraokeTransport(this);stage.addView(transport);
        LinearLayout session=ui.desk.row(stage);ui.desk.top(session,6);
        tile(session,"Pantalla de canto",R.drawable.tool_stage_screen,()->{
            if(pending==null)openStageView();else ui.toast("Termina de marcar las líneas para seguir la letra.");
        });
        repeat=tile(session,"Practicar una frase",R.drawable.ic_loop,()->{
            if(ui.e.repeatAB){ui.e.exitLoop();reset();return;}
            if(pending!=null || lines.isEmpty()){ui.toast("Sincroniza la letra antes de elegir una frase.");return;}
            final ArrayList<Integer> times=new ArrayList<Integer>(lines.keySet());
            String[] choices=new String[times.size()];
            for(int i=0;i<choices.length;i++)choices[i]=Studio.time(songTime(times.get(i)))+"  "+WORD.matcher(lines.get(times.get(i))).replaceAll("");
            ui.skin.dialog().setTitle("Elige la frase que quieres repetir").setItems(choices,(d,i)->{
                if(song!=ui.e.track||!ui.e.prepared)return;
                int a=songTime(times.get(i)),b=i+1<times.size()?songTime(times.get(i+1)):ui.e.duration();
                if(b-a<250){ui.toast("La frase es demasiado corta para repetirla.");return;}
                ui.e.pause();ui.e.a=a;ui.e.b=b;ui.persist();ui.e.startLoop();reset();
            }).show();
        });
        mark=ui.button(stage,"Marcar esta línea ahora",this::mark);
        ui.skin.button(mark,Skin.GOLD,0,Skin.INK,10);
        LinearLayout words=group(tools,"Letra",null);
        LinearLayout files=ui.desk.row(words);
        tile(files,"Importar letra",R.drawable.tool_inbox,()->document(false));
        tile(files,"Editar letra",R.drawable.tool_pencil,()->edit(ui.prefs.getString("karaoke.editor."+song.reference,pending==null?exportText():android.text.TextUtils.join("\n",pending))));
        LinearLayout wordActions=ui.desk.row(words);ui.desk.top(wordActions,4);
        tile(wordActions,"Tiempos por palabra",R.drawable.tool_clock_face,()->WordTimes.lines(this));
        tile(wordActions,"Opciones de letra",R.drawable.ic_settings,this::letterOptions);
        LinearLayout shortcuts=ui.desk.row(words);ui.desk.top(shortcuts,4);
        tile(shortcuts,"Estilo de letra",R.drawable.tool_type_size,this::editStyle);
        tile(shortcuts,"Exportar letra",R.drawable.tool_send_out,()->document(true));
        settingsSummary=ui.label("",13,ui.skin.muted);
        LinearLayout rehearsal=group(tools,"Ensayo",settingsSummary);
        LinearLayout music=ui.desk.row(rehearsal);
        tile(music,"Velocidad",R.drawable.ic_tempo,()->ui.practice.tempo());
        tile(music,"Tonalidad",R.drawable.ic_pitch,()->ui.practice.range("Semitonos",-12,12,ui.e.semitones,n->ui.e.transpose(n)));
        LinearLayout practice=ui.desk.row(rehearsal);ui.desk.top(practice,4);
        tile(practice,"Acordes",R.drawable.tool_chord,()->{ui.e.pause();chords.menu();});
        tile(practice,"Videos de karaoke",R.drawable.tool_video_frame,()->VideoStage.library(ui));
        LinearLayout voices=group(tools,"Voz y acompañamiento",null);
        LinearLayout takes=ui.desk.row(voices);
        record=tile(takes,"Grabar mi voz",R.drawable.ic_mic,()->{
            if(ui.vocal.karaokeTake){ui.vocal.halt();return;}
            final LinearLayout source=panel;
            ui.skin.dialog().setTitle("Grabar mi voz").setMessage("Usa audífonos para escuchar la pista mientras cantas. Se guardará el micrófono en un archivo WAV. Toca Detener toma al terminar.")
                .setNegativeButton("Cancelar",null).setPositiveButton("Grabar",(d,i)->ui.vocal.startKaraoke(this,source)).show();
        });
        tile(takes,"Comparar tomas",R.drawable.ic_wave,()->ui.vocal.compare.show());
        LinearLayout mix=ui.desk.row(voices);ui.desk.top(mix,4);
        Button backing=tile(mix,"Acompañamiento",R.drawable.ic_mix,this::accompaniment);backing.setContentDescription("Preparar acompañamiento");
        tile(mix,"Calibrar voz",R.drawable.ic_eq,()->ui.vocal.latency.show());
        lyricStyle=new LyricStyle(ui);lyricStyle.applyPreview(current,true);lyricStyle.applyPreview(next,false);
        box.bind(session,current,next,backing,shortcuts,words,rehearsal,voices);panel=box;ui.desk.practiceContent(box);ui.tutorial.layoutChanged();reset();
    }
    private LinearLayout group(LinearLayout parent,String title,TextView summary){
        LinearLayout card=ui.desk.card(parent,ui.skin.surface,ui.skin.line,10);
        if(parent.getChildCount()>1)ui.desk.top(card,6);
        LinearLayout header=ui.desk.row(card);TextView heading=ui.desk.heading(title,17);
        ui.skin.icon(heading,"Letra".equals(title)?R.drawable.ic_queue:"Ensayo".equals(title)?R.drawable.ic_tempo:R.drawable.ic_mic);header.addView(heading,ui.desk.weight());
        if(summary!=null)header.addView(summary);
        return card;
    }
    private Button tile(LinearLayout row,String label,int icon,Runnable action){
        Button button=ui.button(row,label,action);
        ui.skin.button(button,ui.skin.soft,0,ui.skin.text,10);
        ui.skin.actionIconWhenWide(button,icon);
        LinearLayout.LayoutParams lp=ui.desk.weight();
        if(row.getChildCount()>1)lp.leftMargin=ui.dp(6);button.setLayoutParams(lp);
        button.setPadding(ui.dp(6),ui.dp(3),ui.dp(6),ui.dp(3));return button;
    }
    private void letterOptions(){
        String offset=delay==0?"Sin desfase":(delay>0?"+":"")+delay+" ms";
        ui.skin.dialog().setTitle("Opciones de letra · "+offset).setItems(new String[]{
            "Estilo de letra","Adelantar 100 ms","Retrasar 100 ms","Exportar letra"
        },(d,i)->{switch(i){
            case 0:editStyle();break;
            case 1:adjust(-100);break;
            case 2:adjust(100);break;
            case 3:document(true);break;
        }}).show();
    }
    private void accompaniment(){
        ui.skin.dialog().setTitle("Preparar acompañamiento").setItems(new String[]{
            "Mezclar o quitar instrumentos","Reducir la voz central","Abrir X-Minus…"
        },(d,i)->{
            if(i==0)StemMix.show(ui,song);
            else if(i==1)ui.browser.tools.reduceVoice(song);
            else ui.skin.dialog().setTitle("Abrir X-Minus en el navegador")
                .setMessage("Cuando descargues la canción procesada, vuelve a Biblioteca y toca Importar.")
                .setNegativeButton("Cancelar",null).setPositiveButton("Abrir sitio",(w,n)->{
                    try{ui.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,android.net.Uri.parse("https://x-minus.pro/ai")));}
                    catch(android.content.ActivityNotFoundException ex){ui.toast("Instala un navegador para abrir X-Minus.");}
                }).show();
        }).show();
    }
    int songTime(int timestamp){return Math.max(0,Math.min(ui.e.duration(),timestamp+delay));}
    String exportText(){return (delay==0?"":"[offset:"+(-delay)+"]\n")+encode(lines);}
    private void adjust(int change){
        if(lines.isEmpty()||pending!=null){ui.toast("Termina de sincronizar la letra primero.");return;}
        delay=Math.max(-5000,Math.min(5000,delay+change));
        ui.prefs.edit().putInt("karaoke.delay."+song.reference,delay).apply();reset();
    }
    private Track waitingTrack;
    private boolean waitingWrite;
    void transfer(boolean write){
        if(ui.e.prepared && ui.e.track!=null){
            if(panel==null || song!=ui.e.track)show();
            document(write);return;
        }
        final ArrayList<Track> choices=new ArrayList<>(ui.tracks);
        if(choices.isEmpty()){ui.toast("Importa una pista de audio para asociarle una letra.");return;}
        String[] names=new String[choices.size()];
        for(int i=0;i<names.length;i++)names[i]=choices.get(i).title;
        ui.skin.dialog().setTitle("Elige la canción para esta letra").setItems(names,(d,i)->{
            waitingTrack=choices.get(i);waitingWrite=write;ui.open(waitingTrack,false);
        }).show();
    }
    void follow(Track track){openingStage=track;if(ui.e.prepared)trackReady();}
    void openStage(Track track){openingStage=track;ui.open(track,false);}
    void trackReady(){
        Track opening=openingStage;openingStage=null;
        if(opening!=null && opening.equals(ui.e.track)){show();return;}
        Track track=waitingTrack;waitingTrack=null;
        if(track!=null && track.equals(ui.e.track))transfer(waitingWrite);
    }

    private String plainText(){
        if(pending!=null)return android.text.TextUtils.join("\n",pending);
        ArrayList<String> text=new ArrayList<>();
        for(String line:lines.values())text.add(WORD.matcher(line).replaceAll(""));
        return android.text.TextUtils.join("\n",text);
    }

    private void document(boolean write){
        if(!write){pickDocument(null,null);return;}
        if(lines.isEmpty() && pending==null){ui.toast("Importa o escribe una letra para exportarla.");return;}
        if(pending!=null){pickDocument("txt",plainText());return;}
        ui.skin.dialog().setTitle("Exportar letra · "+song.title)
            .setItems(new String[]{"LRC · letra con tiempos","TXT · solo la letra"},(d,i)->{
                if(song!=ui.e.track){ui.toast("Vuelve a elegir la canción.");return;}
                pickDocument(i==0?"lrc":"txt",i==0?exportText():plainText());
            }).show();
    }
    private void pickDocument(String extension,String text){
        boolean write=extension!=null;
        android.content.Intent intent=new android.content.Intent(write?android.content.Intent.ACTION_CREATE_DOCUMENT:android.content.Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(android.content.Intent.CATEGORY_OPENABLE);
        intent.setType(!write?"*/*":"txt".equals(extension)?"text/plain":"application/octet-stream");
        if(write)intent.putExtra(android.content.Intent.EXTRA_TITLE,song.title.replace('/','_')+"."+extension);
        documentSong=song;documentText=text;
        try{ui.startActivityForResult(intent,write?WRITE_LYRICS:READ_LYRICS);}
        catch(android.content.ActivityNotFoundException e){documentSong=null;documentText=null;ui.toast("No hay un selector de documentos disponible.");}
    }
    void savePicker(android.os.Bundle state){
        if(documentSong==null)return;
        state.putString("lyrics.owner",documentSong.reference);state.putString("lyrics.title",documentSong.title);
        state.putParcelable("lyrics.uri",documentSong.uri);state.putString("lyrics.text",documentText);
    }
    void restorePicker(android.os.Bundle state){
        if(state==null||!state.containsKey("lyrics.owner"))return;
        documentSong=new Track(state.getString("lyrics.title"),null,state.getParcelable("lyrics.uri"));
        documentSong.reference=state.getString("lyrics.owner");documentText=state.getString("lyrics.text");
    }
    void documentResult(int request,android.net.Uri uri){
        final Track owner=documentSong;final String text=documentText;documentSong=null;documentText=null;
        if(owner==null||uri==null)return;
        final int duration=ui.e.prepared?ui.e.duration():Integer.MAX_VALUE;
        new Thread(()->{
            try{
                if(request==WRITE_LYRICS){
                    try(java.io.OutputStream out=ui.getContentResolver().openOutputStream(uri,"wt")){
                        if(out==null||text==null)throw new java.io.IOException();out.write(text.getBytes("UTF-8"));
                    }
                    ui.runOnUiThread(()->{if(!ui.isFinishing())ui.toast("Letra guardada en la ubicación elegida.");});
                }else{
                    String ext=KaraokeFiles.extension(KaraokeFiles.name(ui,uri));
                    String textValue=null;
                    try(java.io.InputStream in=ui.getContentResolver().openInputStream(uri)){
                        if(ext.equals("cdg")){byte[] bytes=KaraokeFiles.read(in,CdgView.MAX);CdgView.install(CdgView.file(ui,owner.reference),bytes);KaraokeFiles.archive(ui,owner.reference,KaraokeFiles.name(ui,uri),bytes);}
                        else{
                            int max=java.util.Arrays.asList("kar","mid","midi").contains(ext)?8*1024*1024:256*1024;
                            byte[] bytes=KaraokeFiles.read(in,max);textValue=KaraokeFiles.lyrics(bytes,ext,duration);
                            KaraokeFiles.archive(ui,owner.reference,KaraokeFiles.name(ui,uri),bytes);
                        }
                    }
                    ui.runOnUiThread(()->ui.browser.scan());
                    final String result=textValue;
                    ui.runOnUiThread(()->{if(ui.isFinishing())return;
                        if(!ui.e.prepared || !owner.reference.equals(ui.e.track.reference)){ui.toast("Abre «"+owner.title+"» para importar su letra.");return;}
                        if(result==null){
                            ui.prefs.edit().remove("karaoke.textOnly."+owner.reference).apply();
                            close();show();ui.toast("Gráficos CD+G asociados a «"+owner.title+"».");return;
                        }
                        if(panel==null)show();
                        edit(result);});
                }
            }catch(Exception e){ui.runOnUiThread(()->{if(!ui.isFinishing())ui.toast(e instanceof java.io.IOException && e.getMessage()!=null?e.getMessage():"No se pudo abrir o guardar la letra.");});}
        },"BMS-letra").start();
    }
    void recordState(){if(panel!=null)record.setText(ui.vocal.karaokeTake?"Detener toma":"Grabar mi voz");}
    void preserveEditor(){
        if(editor!=null && editor.isShowing() && editorInput!=null){
            String value=editorInput.getText().toString();
            if(!value.equals(originalText))ui.prefs.edit().putString(editorKey,value).apply();
        }
    }
    void close(){
        if(wordEditor!=null)wordEditor.dismiss();
        if(chords!=null)chords.cancel();
        if(partDesk!=null){partDesk.dialog.dismiss();partDesk=null;}
        preserveEditor();
        if(editor!=null)editor.dismiss();
        if(panel==null)return;
        if(stage!=null)stage.window.dismiss();
        if(graphics!=null)graphics.close();graphics=null;
        if(ui.vocal.karaokeTake)ui.vocal.halt();
        panel=null;pending=null;draft.clear();ui.desk.practiceContent(null);
        ui.tutorial.layoutChanged();
    }
    int displaySpeed,displayTone; boolean loopShown;
    void reset(){displaySpeed=-1;loopShown=!ui.e.repeatAB;activeTime=Integer.MIN_VALUE;lastSecond=-1;update(ui.e.pos());}
    void update(int pos){
        if(panel==null)return;
        if(song!=ui.e.track){close();return;}
        if(graphics!=null && graphics.getVisibility()==View.VISIBLE)graphics.seek(Math.max(0,pos-delay));
        boolean start=ui.e.playing && !transportPlaying;
        transportPlaying=ui.e.playing;
        if(start && pending==null && editor==null && wordEditor==null && panel.isShown())openStageView();
        if(!scrubbing && timeline.getProgress()!=pos)timeline.setProgress(pos);
        if(displaySpeed!=ui.e.speed||displayTone!=ui.e.semitones){displaySpeed=ui.e.speed;displayTone=ui.e.semitones;
            settingsSummary.setText(displaySpeed+" %  ·  "+(displayTone==0?"Tono original":(displayTone>0?"+":"")+displayTone+" semitonos"));}
        if(loopShown!=ui.e.repeatAB){loopShown=ui.e.repeatAB;repeat.setText(loopShown?"Salir del bucle":"Practicar una frase");}
        if(!scrubbing && lastSecond!=pos/1000){clock.setText(Studio.time(pos)+"  /  "+Studio.time(ui.totalMs));lastSecond=pos/1000;}
        transport.update(pos);
        chords.display(chordLabel,pos,ui.e.semitones);
        pos-=delay;Integer at=lines.floorKey(pos);int index=at==null?-1:at;
        if(activeTime==index){if(pending==null)highlight(pos);if(stage!=null)stage.update(pos+delay);return;}
        activeTime=index;
        mark.setVisibility(pending==null?View.GONE:View.VISIBLE);
        if(pending!=null){
            current.setOnClickListener(null);current.setClickable(false);current.setContentDescription(null);
            if(current.getTag()!=song){lyricStyle.applyPreview(current,true);current.setTag(song);}
            next.setVisibility(View.VISIBLE);fillOffset=0;current.fill(0);int n=draft.size();current.setText(pending.get(n));
            next.setText("Línea "+(n+1)+" de "+pending.size()+" · Toca Marcar cuando empieces a cantarla.");
            return;
        }
        Integer following=lines.higherKey(pos);
        phraseEnd=following==null?ui.e.duration()-delay:following;
        if(lines.isEmpty()){
            current.setTextSize(24);current.setMinHeight(ui.dp(48));current.setGravity(Gravity.CENTER);
            current.setOnClickListener(v->document(false));current.setContentDescription("Añadir letra de karaoke");
        }else{
            current.setOnClickListener(null);current.setClickable(false);current.setContentDescription(null);
            if(activeTime==Integer.MIN_VALUE||current.getTag()!=song)lyricStyle.applyPreview(current,true);
        }
        current.setTag(lines.isEmpty()?null:song);
        prepareWords(lines.isEmpty()?"Añade la letra":at==null?"Prepara tu entrada…":lines.get(at));highlight(pos);
        next.setVisibility(following==null || graphics!=null&&graphics.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE);
        next.setText(following==null?"":"Después · "+WORD.matcher(lines.get(following)).replaceAll(""));
        if(stage!=null)stage.update(pos+delay);
    }
    void jump(boolean ahead){
        if(pending!=null){
            if(!ahead&&!draft.isEmpty()){
                int time=draft.lastKey();draft.remove(time);saveDraft();ui.e.pause();ui.e.seek(time);reset();
            }
            return;
        }
        int pos=ui.e.pos()-delay;Integer at=lines.floorKey(pos);
        if(ahead)at=lines.higherKey(pos);
        else if(at!=null && pos-at<700){Integer previous=lines.lowerKey(at);if(previous!=null)at=previous;}
        if(at!=null)ui.e.seek(songTime(at));
    }
    void edit(String initial){
        ui.e.pause();
        LinearLayout box=ui.box(1);ui.pad(box,12);
        box.addView(ui.label("Pega una línea por frase y marca cuándo se canta. La letra se guarda al marcar la última línea. También puedes pegar una letra LRC con tiempos [mm:ss.xx].",16,ui.skin.text));
        EditText input=new EditText(ui.skin.context);input.setGravity(Gravity.TOP);input.setMinLines(4);input.setMaxLines(7);input.setText(initial);box.addView(input);
        final String rawKey="karaoke.editor."+song.reference;
        editor=ui.skin.dialog().setTitle("Letra de karaoke").setView(box).setNegativeButton("Cancelar",null)
            .setPositiveButton("Continuar",(d,i)->{
                if(panel==null||song!=ui.e.track)return;
                String text=input.getText().toString();
                try{
                    Lyrics lyrics=new Lyrics(text,ui.e.duration());
                    if(graphics!=null && graphics.getVisibility()==View.VISIBLE)graphicsToggle.performClick();
                    ui.prefs.edit().remove(rawKey).apply();
                    if(!lyrics.timed.isEmpty())save(lyrics.timed);
                    else{pending=lyrics.plain;draft.clear();saveDraft();if(!ui.e.repeatAB)ui.e.seek(0);reset();}
                }catch(IllegalArgumentException error){edit(text);ui.toast(error.getMessage());}
            }).create();
        editorInput=input;originalText=initial;editorKey=rawKey;
        final StudioDialog writing=editor;
        writing.guard=()->{
            String value=input.getText().toString();
            if(value.equals(initial))return false;
            ui.skin.dialog().setTitle("¿Guardar el borrador de la letra?").setMessage("Puedes retomarlo desde Editar letra.")
                .setNegativeButton("Seguir editando",null)
                .setNeutralButton("Descartar",(d,i)->writing.dismiss())
                .setPositiveButton("Guardar borrador",(d,i)->{ui.prefs.edit().putString(rawKey,value).apply();writing.dismiss();}).show();
            return true;
        };
        editor.setOnDismissListener(d->{if(editor==d){editor=null;editorInput=null;}});editor.show();
    }
    void mark(){
        if(pending==null)return;
        int at=ui.e.pos();
        if(!draft.isEmpty()&&at<=draft.lastKey()){ui.toast("Avanza la canción antes de marcar la siguiente línea.");return;}
        if(at>=ui.e.duration()){ui.toast("La canción terminó. Retrocede para marcar la línea.");return;}
        draft.put(at,pending.get(draft.size()));
        if(draft.size()==pending.size()){save(draft);ui.toast("Letra sincronizada y guardada.");}
        else {saveDraft();reset();}
    }
    private void save(Map<Integer,String> result){
        delay=0;lines.clear();lines.putAll(result);pending=null;draft.clear();
        ui.prefs.edit().putString(key(),encode(lines)).remove(draftKey()).remove("karaoke.delay."+song.reference).apply();ui.refresh();reset();
    }
}
