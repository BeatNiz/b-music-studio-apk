package com.beatdocs.bmusic;

import android.content.res.Configuration;
import android.widget.*;
import android.view.*;

/** Keeps transport in view and switches tools by category when the full rack will not fit. */
final class KaraokeWorkspace extends PracticeColumns {
    private final Studio ui;
    private LinearLayout tabs,session;
    private LinearLayout[] groups;
    private Button[] selectors;
    private FillingLyric current;
    private TextView upcoming;
    private Button backing;
    private LinearLayout shortcuts;
    private int selected,mode=-1;
    private boolean compactLyrics;
    KaraokeWorkspace(Studio ui){super(ui,690,12,.51f,true);this.ui=ui;}
    void bind(LinearLayout session,FillingLyric current,TextView upcoming,Button backing,LinearLayout shortcuts,LinearLayout... groups){
        this.shortcuts=shortcuts;this.session=session;this.current=current;this.upcoming=upcoming;this.backing=backing;this.groups=groups;
        // Share extra landscape height between the real actions in each visible group.
        for(LinearLayout group:groups){
            ((LayoutParams)group.getLayoutParams()).weight=1;
            for(int i=1;i<group.getChildCount();i++){
                LinearLayout row=(LinearLayout)group.getChildAt(i);
                ((LayoutParams)row.getLayoutParams()).weight=1;
                for(int j=0;j<row.getChildCount();j++)row.getChildAt(j).getLayoutParams().height=LayoutParams.MATCH_PARENT;
            }
        }
        tabs=ui.box(HORIZONTAL);right.addView(tabs,0);
        String[] names={"Letra","Ensayo","Voz"};
        selectors=new Button[names.length];
        for(int i=0;i<names.length;i++){
            final int n=i;Button b=ui.button(tabs,names[i],()->{selected=n;updateGroups();});
            LinearLayout.LayoutParams lp=ui.desk.weight();if(i>0)lp.leftMargin=ui.dp(4);b.setLayoutParams(lp);
            b.setPadding(ui.dp(3),0,ui.dp(3),0);b.setContentDescription("Herramientas de "+names[i]);selectors[i]=b;
        }
    }
    @Override boolean split(int width,float scale){
        Configuration c=getResources().getConfiguration();
        if(c.screenHeightDp>c.screenWidthDp)return false;
        return width>=ui.dp(Math.round((c.screenHeightDp<680?530:690)*scale));
    }
    private void updateGroups(){
        boolean compact=mode!=0;
        tabs.setVisibility(compact?VISIBLE:GONE);
        for(int i=0;i<groups.length;i++){
            groups[i].setVisibility(!compact||i==selected?VISIBLE:GONE);
            boolean on=i==selected;Button b=selectors[i];b.setSelected(on);
            ui.skin.tab(b,on);
            b.setPadding(ui.dp(3),0,ui.dp(3),0);
            // The selector already names the active section. Keep tempo and tone visible.
            ((ViewGroup)groups[i].getChildAt(0)).getChildAt(0).setVisibility(compact?GONE:VISIBLE);
        }
    }
    @Override protected void onMeasure(int w,int h){
        Configuration c=getResources().getConfiguration();float scale=Math.max(1f,c.fontScale);
        int width=View.MeasureSpec.getSize(w);boolean side=split(width,scale);
        boolean shortSide=side && c.screenHeightDp<Math.round(500*scale);
        int next=shortSide?2:(side?c.screenHeightDp<Math.round(650*scale):c.screenHeightDp<Math.round(990*scale))?1:0;
        if(groups!=null){
            String label=(side?(width-ui.dp(12))*.49f:width)<ui.dp(Math.round(338*scale))?"Pista de apoyo":"Acompañamiento";
            if(!label.contentEquals(backing.getText()))backing.setText(label);
        }
        boolean compact=groups!=null && ui.karaoke.lyricStyle.compactPreview();
        if((mode!=next || compactLyrics!=compact) && groups!=null){
            if(compactLyrics!=compact){
                compactLyrics=compact;
                if(!ui.karaoke.lines.isEmpty())ui.karaoke.lyricStyle.applyPreview(current,true);
                ui.karaoke.lyricStyle.applyPreview(upcoming,false);
            }
            mode=next;for(LinearLayout group:groups)ui.pad(group,shortSide?6:10);updateGroups();LinearLayout dest=shortSide?right:left;
            if(session.getParent()!=dest){((ViewGroup)session.getParent()).removeView(session);dest.addView(session,shortSide?1:left.getChildCount());}
            current.setMinHeight(ui.dp(compact?32:shortSide?32:64));
            current.setMaxLines(shortSide?1:next==1?2:5);current.setEllipsize(android.text.TextUtils.TruncateAt.END);
            upcoming.setMaxLines(next==0?3:1);upcoming.setEllipsize(android.text.TextUtils.TruncateAt.END);
            int pad=ui.dp(shortSide||compact?6:14);left.setPadding(pad,pad,pad,pad);
        }
        if(shortcuts!=null){
            // Enable the extra direct actions only if normal-size controls still fit.
            boolean show=false;
            if(mode==0 && ui.desk.viewportHeight>0){
                shortcuts.measure(MeasureSpec.makeMeasureSpec(side?(int)((width-ui.dp(12))*.49f):width,MeasureSpec.AT_MOST),MeasureSpec.UNSPECIFIED);
                int extra=shortcuts.getMeasuredHeight()+ui.dp(8);
                super.onMeasure(w,MeasureSpec.UNSPECIFIED);
                int required=getMeasuredHeight()+(shortcuts.getVisibility()==GONE?extra:0);
                show=required<=ui.desk.viewportHeight;
            }
            shortcuts.setVisibility(show?VISIBLE:GONE);
        }
        super.onMeasure(w,h);
    }
}
