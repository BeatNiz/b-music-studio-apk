package com.beatdocs.bmusic;

import android.widget.*;

/** Group controls by task, stacking the columns when the window or type size requires it. */
final class StudioPanel extends PracticeColumns {
    final Studio ui;
    StudioPanel(Studio ui){super(ui,670,12,.5f,false);this.ui=ui;ui.pad(this,12);}
    LinearLayout section(LinearLayout column,String title,int icon){
        LinearLayout card=ui.desk.card(column,ui.skin.soft,0,12);
        if(column.getChildCount()>1)ui.desk.top(card,8);
        TextView heading=ui.desk.heading(title,17);heading.setTextColor(ui.skin.accent);
        ui.skin.icon(heading,icon);card.addView(heading);return card;
    }
    Button action(LinearLayout box,String title,Runnable run){
        Button button=ui.button(box,title,run);
        ui.skin.button(button,ui.skin.surface,ui.skin.line,ui.skin.text,10);
        return button;
    }
}
