package com.beatdocs.bmusic;

import java.io.*;
import java.util.*;

/** Read SMF types 0 and 1. All lyric tracks share the file's tempo map. */
final class MidiLyrics {
    private static final class Event {
        long tick; int tempo; String text;
        Event(long tick,int tempo,String text){this.tick=tick;this.tempo=tempo;this.text=text;}
    }
    private final byte[] data;
    private int at,end,eventCount;
    private final List<Event> tempos=new ArrayList<>(),lyrics=new ArrayList<>(),words=new ArrayList<>();
    private MidiLyrics(byte[] data){this.data=data;end=data.length;}
    static String parse(byte[] bytes)throws IOException{
        try{return new MidiLyrics(bytes).decode();}
        catch(ArithmeticException e){throw new IOException("Duración MIDI fuera de rango.");}
    }
    private IOException invalid(){return new IOException("Archivo MIDI karaoke incompleto o no compatible.");}
    private int octet()throws IOException{if(at>=end)throw invalid();return data[at++]&255;}
    private int number(int bytes)throws IOException{int v=0;while(bytes-->0)v=v<<8|octet();return v;}
    private int variable()throws IOException{int v=0;for(int i=0;i<4;i++){int b=octet();v=v<<7|b&127;if(b<128)return v;}throw invalid();}
    private void skip(int n)throws IOException{if(n<0||n>end-at)throw invalid();at+=n;}
    private String decode()throws IOException{
        if(number(4)!=0x4d546864)throw invalid();
        int size=number(4),format=number(2),tracks=number(2),division=number(2);
        if(format>1||tracks<1||division==0||size<6)throw invalid();skip(size-6);
        tempos.add(new Event(0,500000,null));
        for(int i=0;i<tracks;i++){
            end=data.length;
            if(number(4)!=0x4d54726b)throw invalid();
            int len=number(4);if(len<0||len>end-at)throw invalid();end=at+len;
            List<Event> lyric=new ArrayList<>(),plain=new ArrayList<>();
            int running=0;long tick=0;
            while(at<end){
                if(++eventCount>1000000)throw invalid();
                tick+=variable();int status=octet();
                if(status<128){if(running==0)throw invalid();at--;status=running;}
                if(status<240){running=status;skip((status&0xe0)==0xc0?1:2);continue;}
                running=0;
                if(status==0xf0 || status==0xf7){skip(variable());continue;}
                if(status!=0xff)throw invalid();
                int type=octet(),length=variable();int from=at;skip(length);
                if(type==0x51&&length==3){
                    int tempo=(data[from]&255)<<16|(data[from+1]&255)<<8|data[from+2]&255;
                    if(tempo>0)tempos.add(new Event(tick,tempo,null));
                }else if((type==1||type==5)&&length>0){
                    String text=KaraokeFiles.decode(Arrays.copyOfRange(data,from,at));
                    if(!text.startsWith("@") && (type==5||!text.trim().isEmpty()||text.contains("\r")||text.contains("\n")))
                        (type==5?lyric:plain).add(new Event(tick,0,text));
                }
            }
            if(lyric.size()>lyrics.size()){lyrics.clear();lyrics.addAll(lyric);}
            if(plain.size()>words.size()){words.clear();words.addAll(plain);}
        }
        List<Event> source=lyrics.isEmpty()?words:lyrics;
        if(source.isEmpty())throw new IOException("Este MIDI contiene música pero no se encontró letra.");
        tempos.sort(Comparator.comparingLong(e->e.tick));
        int index=0,tempo=500000;long tick=0,scaled=0;
        StringBuilder result=new StringBuilder();boolean newLine=true;
        for(Event e:source){
            long ms;
            if((division&0x8000)==0){
                while(index<tempos.size() && tempos.get(index).tick<=e.tick){
                    Event change=tempos.get(index++);scaled=Math.addExact(scaled,Math.multiplyExact(change.tick-tick,tempo));tick=change.tick;tempo=change.tempo;
                }
                ms=Math.addExact(scaled,Math.multiplyExact(e.tick-tick,tempo))/division/1000;
            }else{
                int fps=-(byte)(division>>8),sub=division&255;
                if(sub==0||!(fps==24||fps==25||fps==29||fps==30))throw invalid();
                ms=Math.round(e.tick*1000.0/((fps==29?30000.0/1001:fps)*sub));
            }
            if(ms>59999999)throw invalid();String stamp=Karaoke.stamp((int)ms);
            for(String fragment:e.text.replace('\\','\n').replace('/','\n').replace("\r\n","\n").replace('\r','\n').split("(?<=\\n)|(?=\\n)",-1)){
                if(fragment.equals("\n")){newLine=true;continue;}if(fragment.isEmpty())continue;
                if(newLine){if(result.length()>0)result.append('\n');result.append(stamp);newLine=false;}
                result.append(stamp.replace('[','<').replace(']','>')).append(fragment);
                if(result.length()>64000)throw new IOException("La letra MIDI supera los 64 000 caracteres.");
            }
        }
        if(result.length()==0)throw new IOException("No se encontró una letra cantable en este MIDI.");
        return result.toString();
    }
}
