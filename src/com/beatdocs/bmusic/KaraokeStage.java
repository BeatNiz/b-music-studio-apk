package com.beatdocs.bmusic;

import android.app.Dialog;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.util.ArrayList;
import java.util.Collections;

/** A second view of the running transport; the audio and lyric clock stay in Karaoke. */
final class KaraokeStage {
    private final Karaoke owner;
    private final Studio ui;
    final Dialog window;
    final LinearLayout root;
    private final StageLights lights;
    private final TextView time,chord;
    private final Button size;
    private final KaraokeTransport transport;
    private final SeekBar seek;
    private final ListView lyrics;
    private final ArrayList<Integer> times;
    private final ArrayList<String> phrases=new ArrayList<>();
    private final Rows rows=new Rows();
    private final CdgView graphic;
    private ViewGroup graphicParent;
    private ViewGroup.LayoutParams graphicParams;
    private int graphicIndex;
    private boolean expanded,dragging;
    private int active=-2,second=-1;
    private CharSequence highlighted;

    KaraokeStage(Karaoke owner,CdgView graphic){
        this.owner=owner;ui=owner.ui;this.graphic=graphic;
        times=new ArrayList<>(owner.lines.keySet());
        for(String phrase:owner.lines.values())phrases.add(Karaoke.plain(phrase));
        window=new Dialog(ui);
        window.requestWindowFeature(Window.FEATURE_NO_TITLE);
        root=ui.box(1);ui.pad(root,16);lights=new StageLights(ui);root.setBackground(lights);
        LinearLayout top=ui.box(0);top.setGravity(Gravity.CENTER_VERTICAL);root.addView(top);
        top.addView(MediaTransport.icon(ui,R.drawable.media_return,"Volver al ensayo",false,()->window.dismiss()),new LinearLayout.LayoutParams(ui.dp(48),ui.dp(48)));
        TextView title=ui.label(owner.song.title,19,ui.skin.text);title.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        ui.skin.icon(title,R.drawable.ic_mic);title.setSingleLine();title.setEllipsize(TextUtils.TruncateAt.END);
        top.addView(title,new LinearLayout.LayoutParams(0,-2,1));
        if(graphic==null && !times.isEmpty())ui.button(top,"Estilo de letra",owner::editStyle);
        size=ui.button(top,"Maximizar",()->{expanded=!expanded;resize();});
        lyrics=new ListView(ui.skin.context);
        if(graphic!=null){
            graphicParent=(ViewGroup)graphic.getParent();graphicIndex=graphicParent.indexOfChild(graphic);
            graphicParams=graphic.getLayoutParams();graphicParent.removeView(graphic);
            root.addView(graphic,new LinearLayout.LayoutParams(-1,0,1));
        }else if(times.isEmpty()){
            TextView empty=ui.label("Esta canción aún no tiene letra sincronizada.",22,ui.skin.text);
            empty.setGravity(Gravity.CENTER);root.addView(empty,new LinearLayout.LayoutParams(-1,0,1));
        }else{
            lyrics.setVerticalFadingEdgeEnabled(true);lyrics.setFadingEdgeLength(ui.dp(34));lyrics.setDivider(null);lyrics.setClipToPadding(false);lyrics.setVerticalScrollBarEnabled(false);
            lyrics.setContentDescription("Letra sincronizada");lyrics.setAdapter(rows);
            root.addView(lyrics,new LinearLayout.LayoutParams(-1,0,1));
            lyrics.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
                if(b-t!=ob-ot){int inset=(b-t)/3;lyrics.setPadding(ui.dp(8),inset,ui.dp(8),inset);center(false);}
            });
            lyrics.setOnItemClickListener((p,v,i,id)->ui.e.seek(owner.songTime(times.get(i))));
        }
        chord=ui.label("",20,ui.skin.accent);root.addView(chord,1);
        time=ui.label("",14,ui.skin.muted);root.addView(time);time.setVisibility(DisplayOption.CLOCK.enabled(ui)?View.VISIBLE:View.GONE);
        seek=new StudioSlider(ui,ui.skin.dark);seek.setMax(ui.e.duration());seek.setContentDescription("Posición de karaoke");
        root.addView(seek,new LinearLayout.LayoutParams(-1,ui.dp(42)));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar v){dragging=true;}
            public void onProgressChanged(SeekBar v,int n,boolean user){if(user)time.setText(Studio.time(n));}
            public void onStopTrackingTouch(SeekBar v){dragging=false;second=-1;ui.e.seek(v.getProgress());}
        });
        transport=new KaraokeTransport(owner);root.addView(transport);
        window.setContentView(root);window.getWindow().setBackgroundDrawable(new ColorDrawable(0));
        window.setCanceledOnTouchOutside(false);
        window.setOnDismissListener(d->{
            lights.stop();
            if(graphic!=null){root.removeView(graphic);graphicParent.addView(graphic,graphicIndex,graphicParams);}
            if(owner.stage==this)owner.stage=null;
        });
    }
    void show(){expanded=DisplayOption.FULL.enabled(ui);window.show();resize();update(ui.e.pos());}
    void resize(){
        Window w=window.getWindow();android.graphics.Rect bounds=ui.getWindowManager().getCurrentWindowMetrics().getBounds();
        size.setText(expanded?"Contraer":"Maximizar");
        w.setGravity(expanded?Gravity.TOP|Gravity.LEFT:Gravity.CENTER);
        w.setLayout(expanded?-1:Math.min(ui.dp(920),bounds.width()-ui.dp(20)),
                    expanded?-1:Math.min(ui.dp(780),(int)(bounds.height()*.82)));
        WindowInsetsController bars=w.getInsetsController();
        if(bars!=null){
            bars.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            if(expanded)bars.hide(WindowInsets.Type.systemBars());else bars.show(WindowInsets.Type.systemBars());
        }
    }
    void refreshStyle(){rows.notifyDataSetChanged();center(false);}
    private void center(boolean animate){
        if(active<0)return;
        if(animate)lyrics.smoothScrollToPositionFromTop(active,0,220);
        else lyrics.setSelectionFromTop(active,0);
    }
    void update(int pos){
        if(DisplayOption.CHORDS.enabled(ui))owner.chords.display(chord,pos,ui.e.semitones);else chord.setVisibility(View.GONE);
        if(!dragging){
            seek.setProgress(pos);
            if(second!=pos/1000){second=pos/1000;time.setText(Studio.time(pos)+"  /  "+Studio.time(ui.e.duration()));}
        }
        transport.update(pos);
        if(graphic!=null || times.isEmpty())return;
        int index=Collections.binarySearch(times,pos-owner.delay);
        if(index<0)index=-index-2;
        CharSequence text=owner.current.getText();
        if(index!=active){
            boolean animate=active>=0 && index==active+1 && ui.e.playing;
            lights.phrase(index,animate);
            active=index;highlighted=text;rows.notifyDataSetChanged();center(animate);
        }else if(active>=0){
            View row=lyrics.getChildAt(active-lyrics.getFirstVisiblePosition());
            if(row instanceof FillingLyric){
                if(highlighted!=text)((TextView)row).setText(text);
                ((FillingLyric)row).fill(owner.fillOffset);
            }
            highlighted=text;
        }
    }
    private final class Rows extends BaseAdapter {
        public int getCount(){return times.size();}
        public Object getItem(int i){return phrases.get(i);}
        public long getItemId(int i){return times.get(i);}
        public View getView(int i,View convert,ViewGroup parent){
            FillingLyric line=convert instanceof FillingLyric?(FillingLyric)convert:new FillingLyric(ui);
            boolean selected=i==active;
            owner.lyricStyle.apply(line,selected);line.fill(selected?owner.fillOffset:0);
            if(selected){
                int[] colors=ui.skin.dark?new int[]{0xff354147,0xff2b3031,0xff443b2e}:
                    new int[]{0xffe2e9e9,0xfffffbf2,0xfff5e7ce};
                android.graphics.drawable.GradientDrawable band=new android.graphics.drawable.GradientDrawable(
                    android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,colors);
                band.setCornerRadius(ui.dp(16));band.setStroke(ui.dp(1),ui.skin.dark?0xff968360:0xffb69a68);
                line.setBackground(band);
            }else line.setBackground(null);
            line.setText(selected?highlighted:phrases.get(i));return line;
        }
    }
}
