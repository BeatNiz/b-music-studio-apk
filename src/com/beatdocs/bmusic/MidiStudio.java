package com.beatdocs.bmusic;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.database.Cursor;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.text.InputType;
import android.util.AtomicFile;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.*;

public final class MidiStudio extends Activity {
    static final int IMPORT=1,EXPORT=2,CATALOG=3;
    private static final String[] KEYS={"Do","Do♯","Re","Mi♭","Mi","Fa","Fa♯","Sol","Sol♯","La","Si♭","Si"};
    static final String[] GM=("Piano de cola|Piano brillante|Piano eléctrico de cola|Piano de taberna|Piano eléctrico 1|Piano eléctrico 2|Clavecín|Clavicordio|Celesta|Glockenspiel|Caja de música|Vibráfono|Marimba|Xilófono|Campanas tubulares|Dulcémele|Órgano de barras|Órgano percusivo|Órgano de rock|Órgano de iglesia|Armonio|Acordeón|Armónica|Bandoneón|Guitarra de nailon|Guitarra de acero|Guitarra de jazz|Guitarra limpia|Guitarra apagada|Guitarra saturada|Guitarra distorsionada|Armónicos de guitarra|Bajo acústico|Bajo de dedos|Bajo de púa|Bajo sin trastes|Bajo slap 1|Bajo slap 2|Bajo sintético 1|Bajo sintético 2|Violín|Viola|Violonchelo|Contrabajo|Cuerdas en trémolo|Cuerdas pizzicato|Arpa|Timbales|Cuerdas 1|Cuerdas 2|Cuerdas sintéticas 1|Cuerdas sintéticas 2|Coro ah|Voces oh|Voz sintética|Golpe orquestal|Trompeta|Trombón|Tuba|Trompeta con sordina|Trompa|Sección de metales|Metales sintéticos 1|Metales sintéticos 2|Saxofón soprano|Saxofón alto|Saxofón tenor|Saxofón barítono|Oboe|Corno inglés|Fagot|Clarinete|Flautín|Flauta|Flauta dulce|Flauta de pan|Botella soplada|Shakuhachi|Silbato|Ocarina|Solista cuadrada|Solista sierra|Calíope|Solista chiff|Charang|Solista vocal|Quintas|Bajo y solista|Fantasía|Colchón cálido|Polisintetizador|Colchón coral|Cuerdas frotadas|Colchón metálico|Halo|Barrido|Lluvia|Banda sonora|Cristal|Atmósfera|Brillo|Duendes|Ecos|Ciencia ficción|Sitar|Banjo|Shamisen|Koto|Kalimba|Gaita|Fídula|Shanai|Campanillas|Agogó|Steel drums|Caja china|Taiko|Tom melódico|Tambor sintético|Platillo invertido|Trastes de guitarra|Respiración|Mar|Pájaros|Teléfono|Helicóptero|Aplausos|Disparo").split("\\|");
    MidiStorage store;MidiSound sound;MidiDocument song=new MidiDocument();
    String name="Mi canción",file="";int track,channel;boolean dirty;
    private int bg,card,ink,muted,accent;
    private LinearLayout root;private TextView title,summary,feedback;private Button play,trackButton,voice,tempo;
    private String notice="";private File pending;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private AtomicFile draft;
    private int dp(int n){return Math.round(getResources().getDisplayMetrics().density*n);}
    static void fitBars(View root){
        if(android.os.Build.VERSION.SDK_INT>=35)root.setOnApplyWindowInsetsListener((v,insets)->{
            android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());
            v.setPadding(bars.left,bars.top,bars.right,bars.bottom);return insets;
        });
    }
    @Override public void onCreate(Bundle state){
        boolean dark=getSharedPreferences("practice",0).getBoolean(StudioSettings.DARK,false);
        setTheme(dark?android.R.style.Theme_Material_NoActionBar:android.R.style.Theme_Material_Light_NoActionBar);
        super.onCreate(state);setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);
        bg=dark?0xff191a1c:0xfff1eee7;card=dark?0xff28292c:0xfffffcf6;ink=dark?0xfff6f0e5:0xff242320;
        muted=dark?0xffc9c3b8:0xff635f57;accent=dark?0xffedc17b:0xff795210;
        store=new MidiStorage(getFilesDir());sound=new MidiSound(this);draft=new AtomicFile(new File(getFilesDir(),"midi-draft"));
        if(state!=null){
            String filename=state.getString("pending","");
            if(filename.matches("midi-export-[0-9]+\\.mid"))pending=new File(getCacheDir(),filename);
            String last=state.getString("file","");
            if(!last.isEmpty()&&!draft.getBaseFile().exists())try{load(store.load(last),last);}catch(IOException ignored){}
        }
        restoreDraft();build();
    }
    private LinearLayout box(int direction){LinearLayout l=new LinearLayout(this);l.setOrientation(direction);return l;}
    private GradientDrawable surface(int color,int border){
        GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(12));if(border!=0)g.setStroke(dp(1),border);return g;
    }
    private TextView label(LinearLayout p,String text,int size,int color,boolean bold){
        TextView v=new TextView(this);v.setText(text);v.setTextSize(size);v.setTextColor(color);if(bold)v.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        p.addView(v);return v;
    }
    private Button button(LinearLayout p,String text,Runnable action){
        Button b=new Button(this);b.setAllCaps(false);b.setText(text);b.setTextColor(ink);b.setTextSize(15);b.setMinWidth(0);b.setMinimumWidth(0);
        b.setMinHeight(dp(46));b.setPadding(dp(7),dp(4),dp(7),dp(4));b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(card));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(p.getOrientation()==0?0:-1,-2,p.getOrientation()==0?1:0);
        p.addView(b,lp);b.setOnClickListener(v->action.run());return b;
    }
    private LinearLayout row(LinearLayout parent){LinearLayout r=box(0);parent.addView(r);return r;}
    private LinearLayout group(LinearLayout p,String heading,boolean side){
        LinearLayout g=box(1);g.setPadding(dp(12),dp(10),dp(12),dp(10));g.setBackground(surface(card,0));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(side?0:-1,-2,side?1:0);lp.setMargins(dp(4),dp(4),dp(4),dp(4));p.addView(g,lp);
        label(g,heading,18,accent,true);return g;
    }
    private void build(){
        root=box(1);root.setBackgroundColor(bg);setContentView(root);fitBars(root);
        LinearLayout bar=row(root);bar.setBackgroundColor(card);button(bar,"‹ BMS",this::onBackPressed);
        TextView heading=label(bar,"Estudio MIDI",20,ink,true);heading.setGravity(Gravity.CENTER);
        play=button(bar,"Escuchar",()->{if(sound.playing)sound.stop();else sound.play(song);});
        ScrollView scroll=new ScrollView(this);root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        boolean side=getResources().getConfiguration().screenWidthDp>=680*getResources().getConfiguration().fontScale;
        LinearLayout panels=box(side?0:1);panels.setPadding(dp(6),dp(6),dp(6),dp(6));scroll.addView(panels);
        LinearLayout lib=group(panels,"Biblioteca MIDI",side);
        LinearLayout r=row(lib);button(r,"Nueva canción",()->discard(()->nameDialog("Nueva canción","Mi canción",s->{load(new MidiDocument(),"");name=s;change();})));
        button(r,"Abrir guardada",()->library(false));
        r=row(lib);button(r,"Importar MIDI",()->discard(()->pick()));button(r,"SongParts ↗",()->discard(()->launch(new Intent(this,SongpartsBrowser.class),CATALOG)));
        button(lib,"Papelera MIDI",()->library(true));
        LinearLayout editor=group(panels,"Editor",side);title=label(editor,"",22,ink,true);summary=label(editor,"",15,muted,false);
        r=row(editor);trackButton=button(r,"Pista",this::chooseTrack);button(r,"Añadir pista",()->{
            if(song.tracks.size()>=128){say("Máximo 128 pistas.");return;}
            nameDialog("Nombre de la nueva pista","Pista "+(song.tracks.size()+1),s->{song.tracks.add(new ArrayList<>());track=song.tracks.size()-1;channel=track%16;song.nameTrack(track,s);change();});
        });
        bankButton=button(row(editor),FluidBank.selected(this)?"Banco · FluidR3Mono_GM":"Banco · Sonivox",this::chooseBank);
        r=row(editor);voice=button(r,"Sonido",this::chooseSound);button(r,"Canal MIDI",this::chooseChannel);
        r=row(editor);tempo=button(r,"Tempo",this::setTempo);button(r,"Probar sonido",this::audition);
        r=row(editor);button(r,"Añadir nota",()->noteDialog(null));button(r,"Editar notas",this::chooseNote);
        r=row(editor);button(r,"Guardar copia",()->nameDialog("Guardar copia",name,s->save(s,false)));
        button(r,"Guardar cambios",()->{if(file.isEmpty()){nameDialog("Guardar canción",name,s->save(s,false));return;}
            confirm("Guardar cambios en «"+file+"»","Se actualizará esta copia de tu biblioteca.",()->save(file,true));});
        button(editor,"Exportar .mid",this::exportFile);
        feedback=label(root,notice,15,muted,false);feedback.setPadding(dp(12),0,dp(12),dp(4));refresh();
    }
    @Override public void onConfigurationChanged(Configuration c){super.onConfigurationChanged(c);build();}
    void transport(){if(play!=null)play.setText(sound.playing?"■ Detener":"▶ Escuchar");}
    void say(String text){notice=text;if(feedback!=null){feedback.setText(text);feedback.announceForAccessibility(text);}}
    private void refresh(){
        if(title==null)return;title.setText(name+(dirty?"  •":""));trackButton.setText(song.trackName(track));
        voice.setText(channel==9?"Percusión":GM[song.program(track,channel)]);tempo.setText(decimal(song.bpm())+" BPM");
        int n=song.notes(track).size();summary.setText("Pista "+(track+1)+" de "+song.tracks.size()+" · Canal "+(channel+1)+" · "+n+" notas");
        transport();
    }
    private static String decimal(double n){return java.math.BigDecimal.valueOf(n).setScale(5,java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString();}
    private void change(){sound.stop();dirty=true;say("Cambios sin guardar");refresh();}
    private void load(MidiDocument doc,String item){
        sound.stop();song=doc;file=item;name=item.isEmpty()?"Mi canción":item.substring(0,item.length()-4);
        track=0;channel=song.channel(0);dirty=false;if(draft!=null)draft.delete();refresh();
    }
    interface Named {void run(String value);}
    private void nameDialog(String caption,String initial,Named callback){
        EditText field=new EditText(this);field.setSingleLine();field.setText(initial);field.selectAll();
        field.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(46)});
        new AlertDialog.Builder(this).setTitle(caption).setView(field).setNegativeButton("Cancelar",null).setPositiveButton("Aceptar",(d,i)->{
            if(field.getText().toString().trim().isEmpty()){say("Escribe un nombre.");return;}
            callback.run(MidiStorage.title(field.getText().toString()));
        }).show();
    }
    private void confirm(String caption,String msg,Runnable action){
        new AlertDialog.Builder(this).setTitle(caption).setMessage(msg).setNegativeButton("Cancelar",null).setPositiveButton("Continuar",(d,i)->action.run()).show();
    }
    private void discard(Runnable action){if(dirty)confirm("Cambiar de canción","Se descartarán los cambios si abres otra canción sin guardar.",action);else action.run();}
    private void library(boolean archived){
        String[] files=store.list(archived);if(files.length==0){say(archived?"La papelera está vacía.":"Aún no hay canciones MIDI guardadas.");return;}
        new AlertDialog.Builder(this).setTitle(archived?"Restaurar de la papelera":"Biblioteca MIDI").setItems(files,(d,i)->{
            if(archived){move(files[i],true);return;}
            new AlertDialog.Builder(this).setTitle(files[i]).setItems(new String[]{"Abrir en el editor","Mover a la papelera"},(w,k)->{
                if(k==0)discard(()->{try{load(store.load(files[i]),files[i]);say("Canción abierta.");}catch(IOException e){say(e.getMessage());}});
                else confirm("Mover a la papelera",files[i],()->move(files[i],false));
            }).show();
        }).setNegativeButton("Cerrar",null).show();
    }
    private void move(String item,boolean restore){
        try{String dest=store.move(item,restore);if(!restore&&item.equals(file)){file="";change();}say((restore?"Restaurada: ":"En la papelera: ")+dest);}
        catch(IOException e){say("No se pudo mover el archivo.");}
    }
    private void chooseTrack(){
        String[] items=new String[song.tracks.size()];for(int i=0;i<items.length;i++)items[i]=(i+1)+" · "+song.trackName(i);
        new AlertDialog.Builder(this).setTitle("Elegir pista").setSingleChoiceItems(items,track,(d,i)->{d.dismiss();track=i;channel=song.channel(i);refresh();})
            .setNeutralButton("Renombrar pista actual",(d,i)->nameDialog("Nombre de la pista",song.trackName(track),s->{song.nameTrack(track,s);change();}))
            .setNegativeButton("Cerrar",null).show();
    }
    private void chooseChannel(){
        String[] items=new String[16];for(int i=0;i<16;i++)items[i]="Canal "+(i+1)+(i==9?" · Percusión":"");
        new AlertDialog.Builder(this).setTitle("Canal para notas nuevas").setSingleChoiceItems(items,channel,(d,i)->{d.dismiss();channel=i;refresh();}).show();
    }
    private void chooseBank(){
        boolean fluid=FluidBank.selected(this);
        new AlertDialog.Builder(this).setTitle("Banco de sonidos MIDI")
            .setSingleChoiceItems(new String[]{"Sonivox · predeterminado",FluidBank.present(this)?"FluidR3Mono_GM":"Descargar FluidR3Mono_GM · 14 MB"},fluid?1:0,(dialog,index)->{
                dialog.dismiss();
                if(index==1 && !FluidBank.present(this)){
                    if(bankLoading){say("La descarga sigue en curso.");return;}
                    final int choice=++bankChoice;bankLoading=true;say("Descargando y verificando FluidR3Mono_GM…");
                    io.execute(()->{
                        try{FluidBank.install(this);runOnUiThread(()->{if(!isDestroyed() && choice==bankChoice)selectBank(true);});}
                        catch(Exception e){runOnUiThread(()->{if(!isDestroyed())say("Descarga incompleta. Revisa la conexión y vuelve a intentarlo.");});}
                        finally{runOnUiThread(()->bankLoading=false);}
                    });
                }else selectBank(index==1);
            }).setNegativeButton("Cerrar",null).show();
    }
    private boolean bankLoading;
    private int bankChoice;
    private Button bankButton;
    private void selectBank(boolean fluid){
        bankChoice++;sound.stop();getSharedPreferences("practice",0).edit().putBoolean("midi.fluid",fluid).apply();
        bankButton.setText(fluid?"Banco · FluidR3Mono_GM":"Banco · Sonivox");
        say("Usa Probar sonido para escuchar el instrumento.");
    }
    private void chooseSound(){
        if(channel==9){say("En el canal 10, cada nota corresponde a un golpe de percusión.");return;}
        String[] families={"Pianos","Percusión afinada","Órganos y acordeones","Guitarras","Bajos","Cuerdas solistas","Conjuntos y coros","Metales","Lengüetas","Flautas","Sintetizadores solistas","Colchones","Texturas","Instrumentos del mundo","Percusión","Efectos"};
        int current=song.program(track,channel);
        new AlertDialog.Builder(this).setTitle("Biblioteca de sonidos").setSingleChoiceItems(families,current/8,(family,f)->{
            family.dismiss();String[] voices=Arrays.copyOfRange(GM,f*8,f*8+8);
            new AlertDialog.Builder(this).setTitle(families[f]+" · Canal "+(channel+1))
                .setSingleChoiceItems(voices,current/8==f?current%8:-1,(d,i)->{
                    d.dismiss();song.program(track,channel,f*8+i);change();
                }).setNegativeButton("Cancelar",null).show();
        }).setNegativeButton("Cancelar",null).show();
    }
    private void audition(){
        MidiDocument one=new MidiDocument();one.program(0,channel,song.program(track,channel));one.note(0,null,0,480,channel==9?38:60,90,channel);sound.play(one);
    }
    private EditText number(LinearLayout p,String hint,String value,boolean integer){
        label(p,hint,14,muted,false);EditText v=new EditText(this);v.setSingleLine();
        v.setInputType(InputType.TYPE_CLASS_NUMBER|(integer?0:InputType.TYPE_NUMBER_FLAG_DECIMAL));v.setText(value);v.setSelectAllOnFocus(true);p.addView(v);return v;
    }
    private void setTempo(){
        LinearLayout p=box(1);p.setPadding(dp(14),dp(8),dp(14),0);EditText field=number(p,"Pulsos por minuto",decimal(song.bpm()),false);
        AlertDialog d=new AlertDialog.Builder(this).setTitle("Tempo inicial").setView(p).setNegativeButton("Cancelar",null).setPositiveButton("Aplicar",null).create();
        d.show();d.getButton(-1).setOnClickListener(v->{try{double bpm=value(field);if(bpm<4||bpm>999)throw new NumberFormatException();song.bpm(bpm);change();d.dismiss();}catch(NumberFormatException ex){field.setError("De 4 a 999 BPM");}});
    }
    private static double value(EditText field){double n=Double.parseDouble(field.getText().toString().replace(',','.'));if(!Double.isFinite(n))throw new NumberFormatException();return n;}
    static String noteName(int pitch){return KEYS[pitch%12]+(pitch/12-1);}
    private void chooseNote(){
        List<MidiDocument.Note> ns=song.notes(track);if(ns.isEmpty()){say("Esta pista aún no tiene notas. Toca Añadir nota.");return;}
        ArrayAdapter<MidiDocument.Note> list=new ArrayAdapter<MidiDocument.Note>(this,android.R.layout.simple_list_item_1,ns){
            @Override public View getView(int position,View old,ViewGroup parent){
                TextView t=(TextView)super.getView(position,old,parent);MidiDocument.Event e=ns.get(position).on;
                t.setText(noteName(e.a())+" · Pulso "+decimal(1+e.tick/(double)song.division)+" · Canal "+((e.op&15)+1));return t;
            }
        };
        new AlertDialog.Builder(this).setTitle("Editar notas").setAdapter(list,(d,i)->noteDialog(ns.get(i))).setNegativeButton("Cerrar",null).show();
    }
    private void noteDialog(MidiDocument.Note n){
        LinearLayout fields=box(1);fields.setPadding(dp(16),dp(6),dp(16),0);ScrollView scroll=new ScrollView(this);scroll.addView(fields);
        int last=0;if(n==null)for(MidiDocument.Note e:song.notes(track))last=Math.max(last,e.off.tick);
        label(fields,"Nota",14,muted,false);Spinner pitch=new Spinner(this);String[] labels=new String[128];
        for(int i=0;i<128;i++)labels[i]=noteName(i)+" · "+i;
        ArrayAdapter<String> options=new ArrayAdapter<>(this,android.R.layout.simple_spinner_dropdown_item,labels);pitch.setAdapter(options);
        pitch.setSelection(n==null?(channel==9?38:60):n.on.a());fields.addView(pitch);
        EditText start=number(fields,"Inicio (pulso 1 = comienzo)",decimal(1+(n==null?last:n.on.tick)/(double)song.division),false);
        EditText duration=number(fields,"Duración en negras",n==null?"1":decimal((n.off.tick-n.on.tick)/(double)song.division),false);
        EditText velocity=number(fields,"Intensidad (1–127)",n==null?"90":Integer.toString(n.on.b()),true);
        AlertDialog.Builder b=new AlertDialog.Builder(this).setTitle(n==null?"Añadir nota":"Editar nota").setView(scroll).setPositiveButton("Aplicar",null).setNegativeButton("Cancelar",null);
        if(n!=null)b.setNeutralButton("Quitar",(d,i)->confirm("Quitar nota",noteName(n.on.a()),()->{song.remove(track,n);change();}));
        AlertDialog dialog=b.create();dialog.show();dialog.getButton(-1).setOnClickListener(v->{
            try{
                long tick=Math.round((value(start)-1)*song.division),len=Math.round(value(duration)*song.division);
                if(tick<0||tick>MidiDocument.MAX_TICK||len<1||len>MidiDocument.MAX_TICK-tick)throw new IllegalArgumentException();
                song.note(track,n,(int)tick,(int)len,pitch.getSelectedItemPosition(),Integer.parseInt(velocity.getText().toString()),n==null?channel:n.on.op&15);
                change();dialog.dismiss();
            }catch(IllegalArgumentException ex){Toast.makeText(this,"Revisa el inicio, la duración y la intensidad (1–127).",Toast.LENGTH_LONG).show();}
        });
    }
    private void save(String target,boolean replace){
        try{String saved=store.save(target,song.encode(),replace);file=saved;name=saved.substring(0,saved.length()-4);dirty=false;draft.delete();refresh();say("Guardada: "+saved);}
        catch(IOException e){say("No se pudo guardar el MIDI: "+e.getMessage());}
    }
    void pick(){launch(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),IMPORT);}
    private void exportFile(){
        if(pending!=null)return;
        try{byte[] data=song.encode();pending=File.createTempFile("midi-export-",".mid",getCacheDir());Files.write(pending.toPath(),data);
            launch(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("audio/midi").putExtra(Intent.EXTRA_TITLE,MidiStorage.title(name)+".mid"),EXPORT);
        }catch(IOException e){if(pending!=null)pending.delete();pending=null;say("No se pudo preparar el MIDI.");}
    }
    private void launch(Intent intent,int req){try{startActivityForResult(intent,req);}catch(ActivityNotFoundException e){
        if(req==EXPORT&&pending!=null){pending.delete();pending=null;}say("No hay un selector de archivos disponible.");
    }}
    @Override protected void onActivityResult(int req,int code,Intent data){
        super.onActivityResult(req,code,data);File stage=req==EXPORT?pending:null;if(req==EXPORT)pending=null;
        if(code!=RESULT_OK||data==null){if(stage!=null)stage.delete();return;}
        if(req==CATALOG&&data.getBooleanExtra("pick",false)){pick();return;}
        io.execute(()->{
            try{
                Uri uri=data.getData();byte[] b;String source;
                if(req==EXPORT&&stage!=null){
                    try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){if(out==null)throw new IOException();Files.copy(stage.toPath(),out);}
                    runOnUiThread(()->say("Archivo MIDI exportado."));return;
                }
                if(req==CATALOG){
                    String id=data.getStringExtra("file");if(id==null||!id.matches("songparts-[0-9]+\\.mid"))throw new IOException();
                    File cached=new File(getCacheDir(),id);try{b=MidiStorage.read(new FileInputStream(cached));}finally{cached.delete();}source=data.getStringExtra("name");
                }else if(req==IMPORT&&uri!=null){
                    source="Canción";try(Cursor c=getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){if(c!=null&&c.moveToFirst())source=c.getString(0);}
                    b=MidiStorage.read(getContentResolver().openInputStream(uri));
                }else return;
                MidiDocument doc=MidiDocument.parse(b);String saved=store.save(source==null?"Canción":source,b,false);
                runOnUiThread(()->{if(!isDestroyed()){load(doc,saved);say("Importada: "+saved);}});
            }catch(Exception e){runOnUiThread(()->say("No se completó la transferencia. "+(e.getMessage()==null?"Comprueba el archivo.":e.getMessage())));}
            finally{if(stage!=null)stage.delete();}
        });
    }
    private void restoreDraft(){
        try(DataInputStream in=new DataInputStream(draft.openRead())){
            String oldName=in.readUTF(),oldFile=in.readUTF();int index=in.readInt(),ch=in.readInt();MidiDocument doc=MidiDocument.parse(MidiStorage.read(in));
            song=doc;file=oldFile;name=oldName;track=Math.max(0,Math.min(index,doc.tracks.size()-1));channel=Math.max(0,Math.min(ch,15));dirty=true;notice="Borrador recuperado.";
        }catch(IOException ignored){}
    }
    @Override protected void onStop(){super.onStop();if(!dirty)return;FileOutputStream stream=null;
        try{byte[] bytes=song.encode();stream=draft.startWrite();DataOutputStream out=new DataOutputStream(stream);
            out.writeUTF(name);out.writeUTF(file);out.writeInt(track);out.writeInt(channel);out.write(bytes);out.flush();draft.finishWrite(stream);
        }catch(IOException e){if(stream!=null)draft.failWrite(stream);say("Guarda una copia para conservar los cambios.");}
    }
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);b.putString("file",file);if(pending!=null)b.putString("pending",pending.getName());}
    @Override public void onBackPressed(){discard(()->{dirty=false;draft.delete();finish();});}
    @Override protected void onPause(){sound.stop();super.onPause();}
    @Override protected void onDestroy(){sound.close();io.shutdown();super.onDestroy();}
}
