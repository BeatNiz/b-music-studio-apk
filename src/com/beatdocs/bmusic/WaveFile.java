package com.beatdocs.bmusic;

import android.content.Context;
import android.os.Environment;
import android.media.MediaScannerConnection;
import java.io.*;

final class WaveFile {
    static InputStream open(Context context, Track track) throws IOException {
        InputStream raw = track.uri == null ? context.getAssets().open(Track.DEMO_ASSET)
                : context.getContentResolver().openInputStream(track.uri);
        if (raw == null) throw new IOException("Archivo no disponible");
        return new BufferedInputStream(raw, 32768);
    }

    static final class Reader implements Closeable {
        final DataInputStream in;
        int channels, rate;
        long remaining;
        Reader(InputStream raw) throws IOException {
            in = new DataInputStream(raw);
            try { header(); } catch (IOException error) { in.close(); throw error; }
        }
        void header() throws IOException {
            if (in.readInt()!=0x52494646) throw new IOException("Se requiere WAV PCM de 16 bits");
            in.readInt();
            if (in.readInt()!=0x57415645) throw new IOException("Archivo WAV inválido");
            while (true) {
                int tag=in.readInt();
                long size=TempoStream.le32(in)&0xffffffffL;
                if (tag==0x666d7420) {
                    if (size<16 || TempoStream.le16(in)!=1) throw new IOException("Se requiere WAV PCM");
                    channels=TempoStream.le16(in); rate=TempoStream.le32(in);
                    in.readInt(); int align=TempoStream.le16(in);
                    if (TempoStream.le16(in)!=16 || (channels!=1 && channels!=2) ||
                            align!=channels*2 || rate<8000 || rate>48000)
                        throw new IOException("Usa WAV de 16 bits, mono o estéreo, de 8 a 48 kHz");
                    TempoStream.skip(in,size-16+(size&1));
                } else if (tag==0x64617461) {
                    if (channels==0 || size%(channels*2)!=0) throw new IOException("Cabecera WAV inválida");
                    remaining=size; return;
                } else TempoStream.skip(in,size+(size&1));
            }
        }
        int read(byte[] buffer, int frames) throws IOException {
            int count=(int)Math.min(remaining,frames*channels*2L);
            in.readFully(buffer,0,count); remaining-=count; return count/(channels*2);
        }
        public void close() throws IOException { in.close(); }
    }

    static final class Writer implements Closeable {
        final Context context;
        final File temp, target;
        final boolean publish;
        final RandomAccessFile file;
        final int rate, channels;
        long bytes,nextSpaceCheck;
        Writer(Context context, String prefix, int rate, int channels) throws IOException {
            this(context,prefix,rate,channels,null);
        }
        Writer(Context context, String prefix, int rate, int channels,File cache) throws IOException {
            this.context=context; this.rate=rate; this.channels=channels;
            File dir=cache==null?("Mezcla".equals(prefix)?Track.folder("Modificadas"):new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC),"B-Music Studio")):cache.getParentFile();
            if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("No se pudo abrir la carpeta de audio");
            temp=File.createTempFile((android.os.Build.VERSION.SDK_INT>=30?".":"")+prefix+"-"+Long.toString(System.currentTimeMillis(),36)+"-", android.os.Build.VERSION.SDK_INT>=30?".wav":".partial",dir);
            target=cache==null?new File(dir,temp.getName().replaceFirst("^\\.","").replace(".partial",".wav")):cache;
            publish=cache==null;
            file=new RandomAccessFile(temp,"rw");
            try { file.write(new byte[44]); } catch(IOException ex) { close(); throw ex; }
        }
        void write(byte[] data,int count)throws IOException {
            if(bytes+count>0xffffffffL-36)throw new IOException("La mezcla supera el límite WAV");
            if(bytes>=nextSpaceCheck){
                if(temp.getUsableSpace()<16L*1024*1024)throw new IOException("Espacio insuficiente para terminar el WAV");
                nextSpaceCheck=bytes+1024*1024;
            }
            file.write(data,0,count); bytes+=count;
        }
        void finish() throws IOException {
            file.seek(0);file.writeBytes("RIFF"); word((int)(36+bytes));file.writeBytes("WAVEfmt ");
            word(16);small(1);small(channels);word(rate);word(rate*channels*2);small(channels*2);
            small(16);file.writeBytes("data");word((int)bytes);file.close();
            if(target.exists() || !temp.renameTo(target))throw new IOException("No se pudo guardar el WAV");
            if(!publish)return;
            MediaScannerConnection.scanFile(context,new String[]{target.toString()},new String[]{"audio/wav"},(path,uri)->{
                new android.os.Handler(android.os.Looper.getMainLooper()).post(()->{Playback p=Playback.shared;
                    if(p!=null && p.screen!=null)p.screen.browser.scan();});
            });
        }
        void word(int n)throws IOException { file.writeInt(Integer.reverseBytes(n)); }
        void small(int n)throws IOException { file.writeShort(Short.reverseBytes((short)n)); }
        public void close()throws IOException { try{file.close();}finally{if(temp.exists())temp.delete();} }
    }
    static void encode(short[] pcm,int size,byte[] bytes){
        for(int i=0;i<size;i++){int v=pcm[i];bytes[2*i]=(byte)v;bytes[2*i+1]=(byte)(v>>8);}
    }
}
