package com.beatdocs.bmusic;

import android.widget.*;
import android.text.InputType;
import org.json.*;
import java.util.*;

final class RehearsalRoutine {
    final Studio ui; final Track owner; final String key;
    JSONArray steps;
    RehearsalRoutine(Studio ui){
        this.ui=ui;owner=ui.e.track;key="routine."+owner.reference;
        try{steps=new JSONArray(ui.prefs.getString(key,"[]"));}catch(JSONException bad){steps=new JSONArray();}
    }
    void save(){ui.prefs.edit().putString(key,steps.toString()).apply();}
    void show(){
        if(!owner.equals(ui.e.track))return;
        List<String> items=new ArrayList<>();items.add("Añadir una sección…");
        for(int i=0;i<steps.length();i++){JSONObject s=steps.optJSONObject(i);if(s==null)return;
            items.add((i+1)+". "+s.optString("name")+" · "+s.optInt("reps")+" vueltas · "+s.optInt("speed")+" %"+(s.optInt("rise")>0?" (+"+s.optInt("rise")+")":""));}
        StudioDialog.Builder d=ui.skin.dialog().setTitle("Rutina · "+owner.title).setItems(items.toArray(new String[0]),(w,i)->{if(i==0)choose();else edit(i-1);}).setNegativeButton("Cerrar",null);
        if(ui.e.routine!=null)d.setPositiveButton("Detener rutina",(w,n)->{ui.e.pause();ui.e.exitLoop();});
        else if(steps.length()>0)d.setPositiveButton("Ensayar",(w,n)->{if(owner.equals(ui.e.track))ui.e.startRoutine(steps);});
        d.show();
    }
    void choose(){
        JSONObject fragments;try{fragments=new JSONObject(ui.prefs.getString("fragments."+owner.reference,"{}"));}catch(JSONException bad){ui.toast("No se pudieron leer los fragmentos.");return;}
        List<String> names=new ArrayList<>();fragments.keys().forEachRemaining(names::add);Collections.sort(names,String.CASE_INSENSITIVE_ORDER);names.add(0,"Tramo A–B actual");
        ui.skin.dialog().setTitle("Añadir sección").setItems(names.toArray(new String[0]),(d,i)->{
            JSONObject f=fragments.optJSONObject(names.get(i));try{
            JSONObject step=new JSONObject().put("name",names.get(i)).put("a",i==0?ui.e.a:f.getInt("start")).put("b",i==0?ui.e.b:f.getInt("end"))
                .put("speed",i==0?ui.e.speed:f.getInt("speed")).put("tone",i==0?ui.e.semitones:f.optInt("tone")).put("fine",i==0?ui.e.cents:f.optInt("fine")).put("reps",2).put("rise",0);
            values(steps.length(),step);
            }catch(JSONException invalid){ui.toast("Revisa los límites de este fragmento.");}
        }).show();
    }
    void edit(int at){
        String[] choices=at==0?new String[]{"Ajustar","Quitar de la rutina"}:new String[]{"Ajustar","Quitar de la rutina","Mover antes"};
        ui.skin.dialog().setTitle(steps.optJSONObject(at).optString("name")).setItems(choices,(d,i)->{
            if(i==0){values(at,steps.optJSONObject(at));return;}
            if(i==1)steps.remove(at);else try{Object previous=steps.get(at-1);steps.put(at-1,steps.get(at));steps.put(at,previous);}catch(JSONException bad){return;}
            save();show();
        }).show();
    }
    EditText number(LinearLayout box,String label,int value){
        box.addView(ui.label(label,16,ui.skin.text));EditText field=new EditText(ui.skin.context);field.setSingleLine(true);field.setInputType(InputType.TYPE_CLASS_NUMBER);field.setText(""+value);box.addView(field);return field;
    }
    void values(int at,JSONObject s){
        LinearLayout box=ui.box(1);ui.pad(box,12);EditText reps=number(box,"Vueltas (1–99)",s.optInt("reps")),speed=number(box,"Velocidad inicial (%)",s.optInt("speed")),rise=number(box,"Subir por vuelta hasta 100 % (0 para mantener)",s.optInt("rise"));
        StudioDialog dialog=ui.skin.dialog().setTitle(s.optString("name")).setView(box).setNegativeButton("Cancelar",null).create();
        ui.button(box,"Guardar sección",()->{
            try{int r=Integer.parseInt(reps.getText().toString()),v=Integer.parseInt(speed.getText().toString()),inc=Integer.parseInt(rise.getText().toString());
                if(r<1||r>99||v<25||v>250||inc>50 || (inc>0&&v>100))throw new NumberFormatException();
                steps.put(at,s.put("reps",r).put("speed",v).put("rise",inc));save();dialog.dismiss();show();
            }catch(Exception bad){ui.toast("Usa 1–99 vueltas, 25–250 % de velocidad y 0–50 de incremento. Para subir, empieza como máximo al 100 %.");}
        });dialog.show();
    }
}
