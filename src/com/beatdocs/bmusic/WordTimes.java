package com.beatdocs.bmusic;

import android.widget.*;
import java.util.*;
import java.util.regex.*;

/** Edits enhanced LRC timestamps while preserving the text and tags outside the chosen word. */
final class WordTimes {
    final String raw,text;
    final int begin,end;
    final ArrayList<int[]> words=new ArrayList<>();
    final TreeMap<Integer,Integer> anchors=new TreeMap<>();
    WordTimes(String raw,int begin,int end){
        this.raw=raw;this.begin=begin;this.end=end;
        Matcher tags=Karaoke.WORD.matcher(raw);StringBuilder plain=new StringBuilder();int last=0;
        while(tags.find()){
            plain.append(raw,last,tags.start());String frac=tags.group(3);
            anchors.put(plain.length(),(Integer.parseInt(tags.group(1))*60+Integer.parseInt(tags.group(2)))*1000+(frac==null?0:Integer.parseInt((frac+"00").substring(0,3))));
            last=tags.end();
        }
        text=plain.append(raw.substring(last)).toString();
        Matcher m=Pattern.compile("\\S+").matcher(text);while(m.find())words.add(new int[]{m.start(),m.end()});
    }
    int timeAt(int pos){
        Map.Entry<Integer,Integer> left=anchors.floorEntry(pos),right=anchors.ceilingEntry(pos);
        if(left!=null&&left.getKey()==pos)return left.getValue();
        int lo=left==null?0:left.getKey(),hi=right==null?text.length():right.getKey();
        int a=left==null?begin:left.getValue(),b=right==null?end:right.getValue();
        return a+(int)Math.round((b-a)*(pos-lo)/(double)Math.max(1,hi-lo));
    }
    String change(int index,int start,int stop){
        int[] w=words.get(index);
        TreeMap<Integer,Integer> next=new TreeMap<>(anchors);
        for(int[] other:words)if(other!=w){
            next.putIfAbsent(other[0],timeAt(other[0]));next.putIfAbsent(other[1],timeAt(other[1]));
        }
        next.subMap(w[0],true,w[1],true).clear();next.put(w[0],start);next.put(w[1],stop);
        if(start<begin||stop<=start||stop>end)throw new IllegalArgumentException("La palabra debe quedar dentro de la frase y terminar después de empezar.");
        int previous=begin,last=0;StringBuilder result=new StringBuilder();
        for(Map.Entry<Integer,Integer> tag:next.entrySet()){
            if(tag.getValue()<previous)throw new IllegalArgumentException("La marca se cruza con otra palabra. Ajusta primero la palabra vecina.");
            result.append(text,last,tag.getKey()).append(Karaoke.stamp(tag.getValue()).replace('[','<').replace(']','>'));
            previous=tag.getValue();last=tag.getKey();
        }
        return result.append(text.substring(last)).toString();
    }
    static void lines(Karaoke k){
        ArrayList<Integer> times=new ArrayList<>();ArrayList<String> names=new ArrayList<>();
        for(Map.Entry<Integer,String> e:k.lines.entrySet())if(!Karaoke.plain(e.getValue()).trim().isEmpty()){
            times.add(e.getKey());names.add(Studio.time(e.getKey())+"   "+Karaoke.plain(e.getValue()));}
        if(names.isEmpty()){k.ui.toast("Importa o sincroniza una letra primero.");return;}
        k.ui.skin.dialog().setTitle("Elige la frase").setItems(names.toArray(new String[0]),(d,i)->choose(k,times.get(i))).show();
    }
    static void choose(Karaoke k,int at){
        Integer after=k.lines.higherKey(at);WordTimes line=new WordTimes(k.lines.get(at),at,after==null?k.ui.e.duration()-k.delay:after);
        String[] names=new String[line.words.size()];for(int i=0;i<names.length;i++){int[] w=line.words.get(i);names[i]=line.text.substring(w[0],w[1]);}
        k.ui.skin.dialog().setTitle("Toca la palabra que quieres ajustar").setItems(names,(d,i)->line.edit(k,i)).show();
    }
    private void edit(Karaoke k,int index){
        Studio ui=k.ui;Track owner=k.song;ui.e.pause();ui.e.exitLoop();
        int[] w=words.get(index),values={timeAt(w[0]),timeAt(w[1])};
        LinearLayout box=ui.box(1);ui.pad(box,12);
        ui.button(box,"Escuchar desde la frase",()->{ui.e.seek(Math.max(0,begin+k.delay-500));ui.e.play();});
        for(int i=0;i<2;i++){
            final int n=i;TextView label=ui.label("",17,ui.skin.text);box.addView(label);
            Runnable update=()->label.setText((n==0?"Inicio · ":"Fin · ")+BeatMarks.time(values[n]+k.delay));update.run();
            LinearLayout row=ui.box(0);box.addView(row);
            ui.button(row,"−50 ms",()->{values[n]=Math.max(begin,values[n]-50);update.run();});
            ui.button(row,"Marcar ahora",()->{values[n]=ui.e.pos()-k.delay;update.run();});
            ui.button(row,"+50 ms",()->{values[n]=Math.min(end,values[n]+50);update.run();});
        }
        StudioDialog dialog=ui.skin.dialog().setTitle(text.substring(w[0],w[1])).setView(box).setNegativeButton("Cancelar",null).create();
        ui.button(box,"Guardar palabra",()->{
            if(k.song!=owner||!raw.equals(k.lines.get(begin))){dialog.dismiss();return;}
            try{String changed=change(index,values[0],values[1]);k.lines.put(begin,changed);
                ui.prefs.edit().putString(k.key(),Karaoke.encode(k.lines)).apply();k.reset();dialog.dismiss();ui.e.seek(begin+k.delay);k.update(ui.e.pos());}
            catch(IllegalArgumentException bad){ui.toast(bad.getMessage());}
        });
        k.wordEditor=dialog;dialog.setOnDismissListener(d->{k.wordEditor=null;if(ui.e.track==owner)ui.e.pause();});dialog.show();
    }
}
