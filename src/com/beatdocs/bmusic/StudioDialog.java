package com.beatdocs.bmusic;

import android.app.Dialog;
import android.content.DialogInterface.OnClickListener;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.os.Bundle;
import android.view.*;
import android.widget.*;

/** A floating Android window whose contents and controls belong to the studio. */
final class StudioDialog extends Dialog {
    static final class Builder {
        private final Skin skin;
        private Lesson lesson;
        Builder lesson(Lesson value){lesson=value;return this;}
        private String title, message;
        private View content;
        private String[] items;
        private boolean choices;
        private int checked;
        private OnClickListener select;
        private String positive, negative, neutral;
        private OnClickListener accept, reject, other;

        Builder(Skin skin){this.skin=skin;}
        Builder setTitle(String value){title=value;return this;}
        Builder setMessage(String value){message=value;return this;}
        Builder setView(View value){content=value;return this;}
        Builder setItems(String[] values,OnClickListener action){items=values;select=action;return this;}
        Builder setSingleChoiceItems(String[] values,int index,OnClickListener action){
            choices=true;checked=index;return setItems(values,action);
        }
        Builder setPositiveButton(String label,OnClickListener action){positive=label;accept=action;return this;}
        Builder setNegativeButton(String label,OnClickListener action){negative=label;reject=action;return this;}
        Builder setNeutralButton(String label,OnClickListener action){neutral=label;other=action;return this;}
        StudioDialog create(){return new StudioDialog(this);}
        StudioDialog show(){StudioDialog dialog=create();dialog.show();return dialog;}
    }

    private final Builder spec;
    private final Skin skin;
    private final Studio ui;
    private TextView message;
    private Lesson visited;

    private StudioDialog(Builder spec){
        super(spec.skin.ui,R.style.StudioPopup);
        this.spec=spec;skin=spec.skin;ui=skin.ui;
        setOwnerActivity(ui);
        setCanceledOnTouchOutside(true);
    }

    private LinearLayout.LayoutParams wrap(){return new LinearLayout.LayoutParams(-1,-2);}
    private void inset(View v,int x,int y){v.setPadding(ui.dp(x),ui.dp(y),ui.dp(x),ui.dp(y));}

    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        Window window=getWindow();
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                |WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        LinearLayout card=new LinearLayout(skin.context){
            @Override protected void onMeasure(int widthSpec,int heightSpec){
                View desk=ui.getWindow().getDecorView();
                int width=desk.getWidth()>0?desk.getWidth():ui.getResources().getDisplayMetrics().widthPixels;
                int height=desk.getHeight()>0?desk.getHeight():ui.getResources().getDisplayMetrics().heightPixels;
                int w=Math.min(MeasureSpec.getSize(widthSpec),Math.min(ui.dp(552),width-ui.dp(24)));
                int h=Math.min(MeasureSpec.getSize(heightSpec),height-ui.dp(20));
                super.onMeasure(MeasureSpec.makeMeasureSpec(Math.max(1,w),MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(Math.max(1,h),MeasureSpec.AT_MOST));
            }
        };
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackgroundDrawable(skin.shape(skin.surface,skin.line,16));
        card.setPadding(ui.dp(2),ui.dp(2),ui.dp(2),ui.dp(2));
        card.setFocusableInTouchMode(true);
        setContentView(card);
        window.setLayout(-2,-2);

        boolean actions=spec.positive!=null || spec.negative!=null || spec.neutral!=null;
        LinearLayout header=new LinearLayout(skin.context);
        header.setGravity(Gravity.CENTER_VERTICAL);inset(header,16,8);
        ImageView mark=new ImageView(skin.context);mark.setImageResource(R.drawable.studio_mark);
        header.addView(mark,new LinearLayout.LayoutParams(ui.dp(36),ui.dp(36)));
        String caption=spec.title!=null?spec.title:"B-Music Studio";
        setTitle(caption);
        TextView title=ui.label(caption,21,skin.text);title.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        title.setMaxLines(2);title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams name=new LinearLayout.LayoutParams(0,-2,1);name.leftMargin=ui.dp(12);
        header.addView(title,name);header.setMinimumHeight(ui.dp(64));
        if(!actions){
            Button close=new Button(skin.context);skin.button(close,skin.soft,0,skin.text,10);
            close.setText("×");close.setTextSize(23);close.setContentDescription("Cerrar");
            close.setOnClickListener(v->cancel());
            header.addView(close,new LinearLayout.LayoutParams(ui.dp(48),ui.dp(48)));
        }
        card.addView(header,wrap());line(card);

        String hint=ui.tutorial.hint(spec.lesson);
        if(hint!=null){
            TextView guide=ui.label(hint,16,skin.text);guide.setBackgroundColor(skin.selected);inset(guide,16,8);
            card.addView(guide,wrap());
            if(ui.tutorial.at(spec.lesson))visited=spec.lesson;
        }
        View body=spec.content;
        if(spec.items!=null)body=items();
        else if(body==null){
            message=ui.label(spec.message,17,skin.text);inset(message,18,16);body=message;
        }
        if(body instanceof EditText){
            LinearLayout field=new LinearLayout(skin.context);inset(field,16,12);
            field.addView(body,wrap());body=field;
        }
        if(!(body instanceof AbsListView || body instanceof ScrollView ||
                body instanceof ImageView || body instanceof VideoView)){
            ScrollView scroll=new ScrollView(skin.context);scroll.addView(body);body=scroll;
        }
        card.addView(body,new LinearLayout.LayoutParams(-1,-2,1));
        if(actions){
            line(card);
            LinearLayout bar=new LinearLayout(skin.context);inset(bar,12,9);
            bar.setGravity(Gravity.RIGHT|Gravity.CENTER_VERTICAL);
            action(bar,spec.neutral,BUTTON_NEUTRAL,spec.other);
            action(bar,spec.negative,BUTTON_NEGATIVE,spec.reject);
            action(bar,spec.positive,BUTTON_POSITIVE,spec.accept);
            card.addView(bar,wrap());
        }
    }

    private void line(LinearLayout box){
        View line=new View(skin.context);line.setBackgroundColor(skin.line);
        box.addView(line,new LinearLayout.LayoutParams(-1,ui.dp(1)));
    }
    private void action(LinearLayout bar,String label,int role,OnClickListener handler){
        if(label==null)return;
        Button btn=new Button(skin.context);boolean primary=role==BUTTON_POSITIVE;
        skin.button(btn,primary?Skin.GOLD:skin.soft,0,primary?Skin.INK:skin.text,9);
        btn.setText(label);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,-2);
        lp.leftMargin=ui.dp(5);bar.addView(btn,lp);
        btn.setOnClickListener(v->{dismiss();if(handler!=null)handler.onClick(this,role);});
    }

    private ListView items(){
        ListView list=new ListView(skin.context);
        list.setCacheColorHint(0);list.setDivider(new ColorDrawable(skin.line));list.setDividerHeight(ui.dp(1));
        list.setSelector(skin.states(0,0,skin.pressed,5));
        if(spec.choices)list.setChoiceMode(AbsListView.CHOICE_MODE_SINGLE);
        list.setAdapter(new BaseAdapter(){
            public int getCount(){return spec.items.length;}
            public Object getItem(int i){return spec.items[i];}
            public long getItemId(int i){return i;}
            public View getView(int i,View recycled,ViewGroup parent){
                CheckedTextView row=(CheckedTextView)recycled;
                if(row==null){
                    row=new CheckedTextView(skin.context);
                    row.setGravity(Gravity.CENTER_VERTICAL);row.setTextSize(16);row.setTextColor(skin.text);
                    inset(row,20,8);
                    if(spec.choices)row.setCheckMarkDrawable(R.drawable.choice_radio);
                    else skin.icon(row,R.drawable.ic_chevron,true);
                    row.setMinHeight(ui.dp(52));
                }
                row.setText(spec.items[i]);row.setChecked(spec.choices && i==spec.checked);
                return row;
            }
        });
        if(spec.choices && spec.checked>=0 && spec.checked<spec.items.length){
            list.setItemChecked(spec.checked,true);list.setSelection(spec.checked);
        }
        list.setOnItemClickListener((parent,v,i,id)->{
            if(spec.choices)spec.checked=i;else dismiss();
            spec.select.onClick(this,i);
        });
        return list;
    }
    void dismissWithoutAdvancingGuide(){visited=null;dismiss();}
    void setMessage(String value){
        spec.message=value;
        if(message!=null)message.setText(value);
    }
    @Override protected void onStart(){super.onStart();ui.settings.applySounds(getWindow().getDecorView());ui.popups.add(this);}
    @Override protected void onStop(){ui.popups.remove(this);super.onStop();ui.tutorial.visitClosed(visited);visited=null;}
}
