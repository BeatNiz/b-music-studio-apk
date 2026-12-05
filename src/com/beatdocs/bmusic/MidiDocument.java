package com.beatdocs.bmusic;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** SMF 0/1 with absolute ticks in memory. Meta events and SysEx keep their original payloads. */
final class MidiDocument {
    static final int MAX=2*1024*1024, MAX_TICK=0x0fffffff, MAX_EVENTS=120000;
    static final class Event {
        int tick,op,meta;
        byte[] data;
        Event(int tick,int op,int meta,byte[] data){this.tick=tick;this.op=op;this.meta=meta;this.data=data;}
        int a(){return data[0]&255;}
        int b(){return data[1]&255;}
        boolean isMeta(int id){return op==255&&meta==id;}
        int tempo(){return (a()<<16)|(b()<<8)|(data[2]&255);}
        byte[] message(){byte[] msg=new byte[data.length+1];msg[0]=(byte)op;System.arraycopy(data,0,msg,1,data.length);return msg;}
    }
    static final class Note {
        final Event on,off;
        Note(Event on,Event off){this.on=on;this.off=off;}
    }
    final List<List<Event>> tracks=new ArrayList<>();
    int division=480,format=0;
    MidiDocument(){tracks.add(new ArrayList<>());}
    private static IOException invalid(){return new IOException("Archivo MIDI incompleto o no compatible.");}
    private static int var(DataInputStream in)throws IOException{
        int n=0;for(int i=0;i<4;i++){int b=in.readUnsignedByte();n=(n<<7)|(b&127);if(b<128)return n;}throw invalid();
    }
    private static byte[] bytes(DataInputStream in,int n)throws IOException{
        if(n<0||n>in.available())throw invalid();byte[] b=new byte[n];in.readFully(b);return b;
    }
    static MidiDocument parse(byte[] input)throws IOException{
        if(input.length>MAX)throw new IOException("El límite por MIDI es 2 MiB.");
        DataInputStream in=new DataInputStream(new ByteArrayInputStream(input));MidiDocument doc=new MidiDocument();doc.tracks.clear();
        if(in.readInt()!=0x4d546864)throw invalid();
        int header=in.readInt();doc.format=in.readUnsignedShort();int count=in.readUnsignedShort();doc.division=in.readUnsignedShort();
        if(header<6||header>input.length-8||doc.format>1||count<1||count>128||(doc.format==0&&count!=1)||doc.division<1||doc.division>32767)
            throw new IOException("Elige un MIDI tipo 0 o 1 con división musical PPQ (hasta 128 pistas).");
        bytes(in,header-6);int total=0;
        for(int t=0;t<count;t++){
            if(in.readInt()!=0x4d54726b)throw invalid();
            DataInputStream tr=new DataInputStream(new ByteArrayInputStream(bytes(in,in.readInt())));
            int tick=0,running=0;List<Event> events=new ArrayList<>();doc.tracks.add(events);
            while(tr.available()>0){
                if(++total>MAX_EVENTS)throw new IOException("Se admiten hasta 120 000 eventos.");
                int delta=var(tr);if(delta>MAX_TICK-tick)throw invalid();tick+=delta;
                tr.mark(1);int op=tr.readUnsignedByte(),meta=-1;
                if(op<128){if(running==0)throw invalid();op=running;tr.reset();}
                byte[] payload;
                if(op<240){
                    running=op;int kind=op>>4;payload=bytes(tr,kind==12||kind==13?1:2);
                    for(byte b:payload)if(b<0)throw invalid();
                }else{
                    running=0;if(op==255)meta=tr.readUnsignedByte();else if(op!=240&&op!=247)throw invalid();
                    payload=bytes(tr,var(tr));
                }
                Event e=new Event(tick,op,meta,payload);
                if(e.isMeta(81)&&(payload.length!=3||e.tempo()==0))throw invalid();
                if(e.isMeta(47)&&payload.length!=0)throw invalid();events.add(e);
            }
        }
        return doc;
    }
    private static void emitVar(DataOutputStream out,int n)throws IOException{
        int shift=21;while(shift>0&&(n>>>shift)==0)shift-=7;
        while(shift>0){out.writeByte((n>>>shift)|128);shift-=7;}out.writeByte(n&127);
    }
    static List<Event> ordered(List<Event> track){
        List<Event> sorted=new ArrayList<>(track);sorted.sort(Comparator.comparingInt(e->e.tick));return sorted;
    }
    byte[] encode()throws IOException{
        ByteArrayOutputStream data=new ByteArrayOutputStream();DataOutputStream out=new DataOutputStream(data);
        out.writeInt(0x4d546864);out.writeInt(6);out.writeShort(tracks.size()>1?1:format);out.writeShort(tracks.size());out.writeShort(division);
        int count=0;
        for(List<Event> track:tracks){
            ByteArrayOutputStream part=new ByteArrayOutputStream();DataOutputStream tr=new DataOutputStream(part);
            int previous=0,end=0;
            for(Event e:ordered(track)){
                end=e.tick;if(e.isMeta(47))continue;
                if(++count>MAX_EVENTS-tracks.size())throw invalid();
                emitVar(tr,e.tick-previous);previous=e.tick;tr.writeByte(e.op);
                if(e.op==255)tr.writeByte(e.meta);if(e.op>=240)emitVar(tr,e.data.length);tr.write(e.data);
            }
            emitVar(tr,end-previous);tr.writeByte(255);tr.writeByte(47);tr.writeByte(0);
            out.writeInt(0x4d54726b);out.writeInt(part.size());part.writeTo(data);
            if(data.size()>MAX)throw new IOException("El MIDI supera los 2 MiB.");
        }
        return data.toByteArray();
    }
    List<Note> notes(int index){
        List<Note> result=new ArrayList<>();Map<Integer,ArrayDeque<Event>> pending=new HashMap<>();
        for(Event e:ordered(tracks.get(index))){
            int cmd=e.op>>4;if(cmd!=9&&cmd!=8)continue;int key=(e.op&15)*128+e.a();
            if(cmd==9&&e.b()>0)pending.computeIfAbsent(key,k->new ArrayDeque<>()).add(e);
            else{ArrayDeque<Event> q=pending.get(key);if(q!=null&&!q.isEmpty())result.add(new Note(q.remove(),e));}
        }
        result.sort(Comparator.comparingInt(n->n.on.tick));return result;
    }
    String trackName(int i){
        for(Event e:tracks.get(i))if(e.isMeta(3)){
            String text=new String(e.data,StandardCharsets.UTF_8);
            if(text.indexOf('\ufffd')>=0)text=new String(e.data,StandardCharsets.ISO_8859_1);
            if(!text.trim().isEmpty())return text;
        }
        return "Pista "+(i+1);
    }
    void nameTrack(int i,String n){List<Event> tr=tracks.get(i);tr.removeIf(e->e.isMeta(3)&&e.tick==0);tr.add(0,new Event(0,255,3,n.getBytes(StandardCharsets.UTF_8)));}
    int channel(int i){for(Event e:tracks.get(i))if(e.op<240)return e.op&15;return i%16;}
    int program(int i,int ch){int p=0;for(Event e:tracks.get(i))if(e.tick==0&&e.op==(192|ch))p=e.a();return p;}
    void program(int i,int ch,int p){List<Event> tr=tracks.get(i);tr.removeIf(e->e.tick==0&&e.op==(192|ch));tr.add(0,new Event(0,192|ch,-1,new byte[]{(byte)p}));}
    double bpm(){int us=500000;for(List<Event> tr:tracks)for(Event e:tr)if(e.tick==0&&e.isMeta(81))us=e.tempo();return 60000000.0/us;}
    void bpm(double bpm){int us=(int)Math.round(60000000/bpm);for(List<Event> tr:tracks)tr.removeIf(e->e.tick==0&&e.isMeta(81));
        tracks.get(0).add(0,new Event(0,255,81,new byte[]{(byte)(us>>16),(byte)(us>>8),(byte)us}));}
    void note(int i,Note old,int tick,int duration,int pitch,int velocity,int ch){
        if(tick<0||duration<1||duration>MAX_TICK-tick||pitch<0||pitch>127||velocity<1||velocity>127||ch<0||ch>15)throw new IllegalArgumentException();
        if(old!=null)remove(i,old);
        tracks.get(i).add(new Event(tick,144|ch,-1,new byte[]{(byte)pitch,(byte)velocity}));
        List<Event> events=tracks.get(i);Event off=new Event(tick+duration,128|ch,-1,new byte[]{(byte)pitch,old==null?0:old.off.data[1]});
        // At a shared boundary, release this note before the next attack on the same key.
        int index=0;for(;index<events.size();index++){Event e=events.get(index);if(e.tick==off.tick&&e.op==(144|ch)&&e.a()==pitch&&e.b()>0)break;}
        events.add(index,off);
    }
    void remove(int i,Note n){tracks.get(i).remove(n.on);tracks.get(i).remove(n.off);}
}
