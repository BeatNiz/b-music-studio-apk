package com.beatdocs.bmusic;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.concurrent.*;

/** A CD+G graphics plane follows source-audio time, including seeks and A–B repeats. */
final class CdgView extends View {
    static final int MAX=32*1024*1024;
    static File file(Context ctx,String reference){
        try{
            byte[] digest=MessageDigest.getInstance("SHA-256").digest(reference.getBytes("UTF-8"));
            String id=new java.math.BigInteger(1,digest).toString(16);
            return new File(new File(ctx.getFilesDir(),"cdg"),id+".cdg");
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    static void install(File target,byte[] bytes)throws IOException{
        if(bytes.length<24 || bytes.length%24!=0)throw new IOException("El archivo de gráficos CDG está incompleto.");
        boolean found=false;
        for(int at=0;at<bytes.length;at+=24)if((bytes[at]&63)==9){found=true;break;}
        if(!found)throw new IOException("No se encontraron gráficos CDG.");
        Files.createDirectories(target.toPath().getParent());
        Path temp=Files.createTempFile(target.toPath().getParent(),"graficos-",".tmp");
        try{Files.write(temp,bytes);Files.move(temp,target.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
        finally{Files.deleteIfExists(temp);}
    }

    private static final int W=300,H=216;
    final Bitmap bitmap=Bitmap.createBitmap(W,H,Bitmap.Config.ARGB_8888);
    private final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final byte[] plane=new byte[W*H],scratch=new byte[W*H];
    private final int[] palette=new int[16],pixels=new int[W*H];
    private final ByteBuffer data;
    private final Rect crop=new Rect(6,12,294,204);
    private int xOffset,yOffset,cursor,target=-1;
    private boolean scheduled,closed;
    CdgView(Context ctx,File source)throws IOException{
        super(ctx);setContentDescription("Pantalla de karaoke CD+G");
        try(FileInputStream in=new FileInputStream(source)){
            if(source.length()==0||source.length()>MAX)throw new IOException("Tamaño CDG no válido.");
            data=in.getChannel().map(FileChannel.MapMode.READ_ONLY,0,source.length());
        }
        reset();
    }
    private void reset(){cursor=0;xOffset=0;yOffset=0;Arrays.fill(plane,(byte)0);Arrays.fill(palette,0xff000000);}
    synchronized void seek(int ms){
        int next=(int)Math.min(data.limit()/24,Math.max(0L,(long)ms*3/10+1));
        if(closed||next==target)return;
        target=next;if(!scheduled){scheduled=true;worker.execute(this::drawFrames);}
    }
    private void drawFrames(){
        for(;;){
            int end;synchronized(this){if(closed)return;end=target;}
            if(end<cursor)reset();
            boolean dirty=cursor==0;
            while(cursor<end && !Thread.currentThread().isInterrupted())dirty|=packet(cursor++*24);
            if(Thread.currentThread().isInterrupted())return;
            if(dirty){
                for(int i=0;i<pixels.length;i++)pixels[i]=palette[plane[i]];
                synchronized(bitmap){bitmap.setPixels(pixels,0,W,0,0,W,H);crop.set(6+xOffset,12+yOffset,294+xOffset,204+yOffset);}
                postInvalidate();
            }
            synchronized(this){if(target==end||closed){scheduled=false;return;}}
        }
    }
    private int value(int at){return data.get(at)&63;}
    private boolean packet(int at){
        if(value(at)!=9)return false;
        int op=value(at+1),p=at+4,color=value(p)&15;
        if(op==1){if((value(p+1)&15)==0)Arrays.fill(plane,(byte)color);}
        else if(op==2){
            for(int y=0;y<H;y++){
                if(y<12||y>=H-12)Arrays.fill(plane,y*W,(y+1)*W,(byte)color);
                else{Arrays.fill(plane,y*W,y*W+6,(byte)color);Arrays.fill(plane,(y+1)*W-6,(y+1)*W,(byte)color);}
            }
        }else if(op==6||op==38){
            int y=(value(p+2)&31)*12,x=value(p+3)*6,other=value(p+1)&15;
            if(x+6>W||y+12>H)return false;
            for(int row=0;row<12;row++){
                int bits=value(p+4+row),pos=(y+row)*W+x;
                for(int col=0;col<6;col++){int c=(bits&(32>>col))==0?color:other;
                    plane[pos+col]=(byte)(op==38?(plane[pos+col]^c):c);}
            }
        }else if(op==30||op==31){
            for(int i=0;i<8;i++){
                int rgb=value(p+2*i)*64+value(p+2*i+1);
                palette[(op==30?0:8)+i]=0xff000000|((rgb>>8)*17<<16)|((rgb>>4&15)*17<<8)|(rgb&15)*17;
            }
        }else if(op==20||op==24){
            int h=value(p+1),v=value(p+2);xOffset=Math.min(5,h&7);yOffset=Math.min(11,v&15);
            int dx=(h>>4)==1?6:(h>>4)==2?-6:0,dy=(v>>4)==1?12:(v>>4)==2?-12:0;
            if(dx!=0||dy!=0){
                System.arraycopy(plane,0,scratch,0,plane.length);
                for(int y=0;y<H;y++)for(int x=0;x<W;x++){
                    int sx=x-dx,sy=y-dy;
                    plane[y*W+x]=(op==20&&(sx<0||sx>=W||sy<0||sy>=H))?(byte)color:scratch[((sy+H)%H)*W+(sx+W)%W];
                }
            }
        }else return false;
        return true;
    }
    synchronized void close(){closed=true;worker.shutdownNow();}
    @Override protected void onDraw(Canvas canvas){
        canvas.drawColor(0xff000000);
        float scale=Math.min(getWidth()/288f,getHeight()/192f);
        float x=(getWidth()-288*scale)/2,y=(getHeight()-192*scale)/2;
        synchronized(bitmap){canvas.drawBitmap(bitmap,crop,new RectF(x,y,getWidth()-x,getHeight()-y),paint);}
    }
}
