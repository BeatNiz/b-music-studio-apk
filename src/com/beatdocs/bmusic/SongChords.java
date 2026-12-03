package com.beatdocs.bmusic;
import android.view.View;
import android.widget.*;
import org.json.*;
import java.util.*;
import java.util.regex.*;

final class SongChords {
    private static final String[] NOTES={"C","C#","D","Eb","E","F","F#","G","Ab","A","Bb","B"};
    private static final Pattern SYMBOL=Pattern.compile("([A-G])([#b]?)([a-zA-Z0-9+#b()°ø-]{0,14})(?:/([A-G])([#b]?))?");
    final TreeMap<Integer,String> marks=new TreeMap<>();
    final Studio ui;
    final Track track;
    SongChords(Studio ui,Track t){
        this.ui=ui;track=t;
        try{JSONObject o=new JSONObject(ui.prefs.getString("chords."+track.reference,"{}"));for(Iterator<String> i=o.keys();i.hasNext();){String k=i.next();marks.put(Integer.parseInt(k),o.getString(k));}}catch(Exception ignored){}
    }
    void save(){JSONObject data=new JSONObject();
        try{for(Map.Entry<Integer,String> e:marks.entrySet())data.put(e.getKey().toString(),e.getValue());}
        catch(JSONException e){return;}ui.prefs.edit().putString("chords."+track.reference,data.toString()).apply();
        lastTone=999;
    }
    private static String note(String name,String accidental,int shift){
        int pitch="C D EF G A B".indexOf(name)+(accidental.equals("#")?1:accidental.equals("b")?-1:0);
        return NOTES[Math.floorMod(pitch+shift,12)];
    }
    static String transpose(String chord,int shift){
        Matcher m=SYMBOL.matcher(chord);if(shift%12==0||!m.matches())return chord;
        return note(m.group(1),m.group(2),shift)+m.group(3)+(m.group(4)==null?"":"/"+note(m.group(4),m.group(5),shift));
    }
    private int lastTone=999;private Integer lastAt,lastNext;private String caption="";
    void display(TextView view,int pos,int tone){
        Integer at=marks.floorKey(pos),next=marks.higherKey(pos);
        if(tone!=lastTone||!Objects.equals(at,lastAt)||!Objects.equals(next,lastNext)){
            lastAt=at;lastNext=next;lastTone=tone;
            caption=(at==null?"":"Acorde · "+transpose(marks.get(at),tone))+
                (next==null?"":(at==null?"":"     ")+"Sigue · "+transpose(marks.get(next),tone));
        }
        if(!caption.contentEquals(view.getText()))view.setText(caption);
        view.setVisibility(caption.isEmpty()?View.GONE:View.VISIBLE);
    }
    StudioDialog scanning;
    void cancel(){if(scanning!=null)scanning.dismiss();}
    void detect(){
        if(scanning!=null)return;
        ChordScan task=new ChordScan(ui,ui.e.track);
        StudioDialog wait=ui.skin.dialog().setTitle("Detectar acordes").setMessage("Leyendo la pista…")
            .setNegativeButton("Cancelar",null).create();
        scanning=wait;
        task.progress=m->ui.runOnUiThread(()->{if(wait.isShowing())wait.setMessage(m);});
        Thread worker=new Thread(()->{
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
            try{
                TreeMap<Integer,String> result=task.scan();
                ui.runOnUiThread(()->{
                    if(!wait.isShowing()||ui.karaoke.chords!=this)return;
                    wait.dismiss();if(result.isEmpty()){ui.toast("No se encontraron acordes estables. Puedes marcarlos a mano.");return;}
                    review(result);
                });
            }catch(Exception ex){ui.runOnUiThread(()->{if(wait.isShowing()){wait.dismiss();ui.toast("No se pudo analizar la pista: "+ex.getMessage());}});}
        },"BMS-acordes");
        wait.setOnDismissListener(d->{worker.interrupt();task.disconnect();scanning=null;});
        wait.show();worker.start();
    }
    private void review(TreeMap<Integer,String> draft){
        ArrayList<Integer> times=new ArrayList<>(draft.keySet());
        String[] labels=new String[times.size()];
        for(int i=0;i<labels.length;i++){int t=times.get(i);labels[i]=Studio.time(t)+" · "+draft.get(t);}
        String action=marks.isEmpty()?"Guardar acordes":"Reemplazar mis acordes";
        ui.skin.dialog().setTitle("Revisar sugerencias · "+labels.length)
            .setItems(labels,(d,i)->edit(times.get(i),draft))
            .setNegativeButton("Descartar",null).setPositiveButton(action,(d,i)->{marks.clear();marks.putAll(draft);save();ui.toast("Acordes guardados");}).show();
    }
    void menu(){
        String[] items=new String[marks.size()+2];items[0]="Marcar acorde aquí · "+Studio.time(ui.e.pos());
        items[1]="Detectar acordes de la pista";
        ArrayList<Integer> times=new ArrayList<>(marks.keySet());
        int now=ui.e.pos();
        for(int i=0;i<times.size();i++){int t=times.get(i);items[i+2]=Studio.time(t)+" · "+marks.get(t);}
        ui.skin.dialog().setTitle("Acordes de la canción").setItems(items,(d,i)->{if(i==1)detect();else edit(i==0?now:times.get(i-2),marks);}).show();
    }
    private void edit(int at,TreeMap<Integer,String> target){
        Runnable changed=()->{if(target==marks)save();else review(target);};
        EditText input=new EditText(ui.skin.context);input.setSingleLine();input.setHint("Por ejemplo, Am o G/B");
        input.setText(target.get(at));LinearLayout box=ui.box(1);ui.pad(box,12);
        box.addView(ui.label("Acorde en la tonalidad original",16,ui.skin.text));box.addView(input);
        Runnable backToDraft=()->{
            if(target!=marks && !ui.isFinishing() && !ui.isDestroyed() && ui.karaoke.chords==this)review(target);
        };
        StudioDialog.Builder builder=ui.skin.dialog().setTitle("Acorde · "+Studio.time(at)).setView(box)
            .setNegativeButton("Cancelar",(d,i)->backToDraft.run());
        if(target.containsKey(at))builder.setNeutralButton("Eliminar",(d,i)->{target.remove(at);changed.run();});
        StudioDialog dlg=builder.create();
        if(target!=marks)dlg.setOnCancelListener(d->backToDraft.run());
        ui.button(box,"Guardar acorde",()->{
            String s=input.getText().toString().trim().replace('♯','#').replace('♭','b');
            if(!s.equals("N.C.")&&!SYMBOL.matcher(s).matches()){input.setError("Usa A, B, C, D, E, F o G, por ejemplo Cmaj7.");return;}
            target.put(at,s);dlg.dismiss();changed.run();
        });dlg.show();
    }
}
