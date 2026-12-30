package com.keepsake.journal.offline;

import android.app.Activity;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** A small floating panel over the launcher. Never starts the journal activity. */
public final class QuickEntry extends Activity {
    private final DeviceAuth auth=new DeviceAuth(this);
    private Skin skin;
    private boolean todo,milestone,allowed,busy;
    private EditText title,note;
    private LinearLayout tasks;
    private Button save;
    private String date;
    private int rate;

    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        setFinishOnTouchOutside(false);
        String type=getIntent().getAction();
        todo="todo".equals(type);milestone="milestone".equals(type);
        if(!todo&&!milestone&&!"journal".equals(type)){finish();return;}
        skin=new Skin(this);
        if(DeviceAuth.enabled(this)){
            setContentView(skin.cover(v->unlock()));
        }else launch();
        getWindow().setLayout(Math.min(skin.dp(420),getResources().getDisplayMetrics().widthPixels-skin.dp(24)),-2);
    }
    private void unlock(){
        if(auth.active())return;
        auth.prompt("Unlock KeepSake",error->{
            if(error==null)launch();else toast(error);
        });
    }
    @Override protected void onActivityResult(int code,int status,Intent data){
        super.onActivityResult(code,status,data);auth.handle(code,status);
    }
    @Override protected void onStop(){
        super.onStop();
        if(!auth.active()&&DeviceAuth.enabled(this)){allowed=false;finish();}
    }
    @Override protected void onDestroy(){auth.close();super.onDestroy();}
    private void toast(String message){Toast.makeText(this,message,Toast.LENGTH_SHORT).show();}
    private void launch(){
        allowed=true;
        SyncManager.local.execute(()->{
            try(Journal j=new Journal(this,false)){
                date=j.clock().getString("today");
                JSONArray list=todo?j.tasks.change(new JSONObject().put("day",date)):new JSONArray();
                runOnUiThread(()->{if(allowed&&!isFinishing()&&!isDestroyed())showPanel(list);});
            }catch(Exception e){runOnUiThread(()->{toast("Unable to open your journal.");finish();});}
        });
    }
    private LinearLayout column(){
        LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;
    }
    private EditText field(String hint,int limit,boolean multiline){
        EditText e=new EditText(this);e.setTextColor(skin.ink);e.setHintTextColor(skin.dim);
        e.setHint(hint);e.setTypeface(multiline?skin.body:skin.title);e.setTextSize(multiline?17:20);
        e.setSingleLine(!multiline);e.setMinLines(multiline?3:1);e.setMaxLines(multiline?7:1);
        e.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES|
                (multiline?InputType.TYPE_TEXT_FLAG_MULTI_LINE:0));
        e.setGravity(Gravity.START|Gravity.TOP);e.setBackground(null);e.setPadding(0,skin.dp(12),0,skin.dp(12));
        e.setFilters(new InputFilter[]{new InputFilter.LengthFilter(limit)});
        e.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        return e;
    }
    private void showPanel(JSONArray list){
        ScrollView scroll=new ScrollView(this);scroll.setBackground(skin.fill(skin.paper,skin.radius));
        LinearLayout card=column();int pad=skin.dp(20);card.setPadding(pad,pad,pad,pad);
        scroll.addView(card,new ScrollView.LayoutParams(-1,-2));
        String day=LocalDate.parse(date).format(DateTimeFormatter.ofPattern("EEE, d MMM"));
        TextView heading=skin.label(todo?"To-do":milestone?"Add a milestone":"Write my day",26,skin.ink,skin.title);
        heading.setGravity(Gravity.START);card.addView(heading);
        TextView sub=skin.label(day,14,skin.accent,skin.body);sub.setGravity(Gravity.START);
        sub.setPadding(0,skin.dp(3),0,skin.dp(10));card.addView(sub);
        View rule=new View(this);rule.setBackgroundColor(skin.line);card.addView(rule,-1,skin.dp(1));
        title=field(todo?"Add a task":milestone?"Milestone title":"Title (optional)",todo?500:240,false);
        card.addView(title,-1,-2);
        if(milestone)title.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_NEXT);
        if(!todo){
            note=field(milestone?"Details (optional)":"A thought, a feeling, a little detail…",30000,true);
            card.addView(note,-1,-2);
        }
        LinearLayout buttons=new LinearLayout(this);
        buttons.addView(skin.action("Close",false,v->finish()),new LinearLayout.LayoutParams(0,-2,1));
        buttons.addView(new View(this),skin.dp(10),1);
        save=skin.action(todo?"Add":"Save",true,v->{
            if(!todo&&!milestone&&valid())askMood(card,buttons);
            else commit(null);
        });
        buttons.addView(save,new LinearLayout.LayoutParams(0,-2,1.5f));
        card.addView(buttons,-1,-2);
        if(todo){
            title.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
            title.setOnEditorActionListener((v,action,event)->{commit(null);return true;});
            tasks=column();card.addView(tasks);renderTasks(list);
        }
        setContentView(scroll);
        EditText input=todo||milestone?title:note;
        input.requestFocus();
        // Data and authentication may finish after the dialog gets window focus.
        input.post(()->{
            if(input.isAttachedToWindow()&&input.hasFocus()&&allowed)
                getSystemService(android.view.inputmethod.InputMethodManager.class)
                    .showSoftInput(input,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
        });
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|
                WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
    }
    private boolean valid(){
        if(title.getText().toString().trim().isEmpty()&&(todo||milestone||note.getText().toString().trim().isEmpty())){
            toast(todo?"Enter a task.":milestone?"Give your milestone a title.":"Write something first.");return false;
        }
        return true;
    }
    private void askMood(LinearLayout card,LinearLayout buttons){
        LinearLayout block=column();TextView heading=skin.label("How was your day?",18,skin.ink,skin.title);
        heading.setGravity(Gravity.START);block.addView(heading);
        LinearLayout moods=new LinearLayout(this);moods.setPadding(0,skin.dp(8),0,skin.dp(12));
        String[] labels={"Rough","Low","Okay","Good","Lovely"};
        for(int i=0;i<5;i++){
            final int value=i+1;
            TextView option=skin.label(labels[i],12,skin.accent,skin.body);
            option.setOnClickListener(v->{
                rate=rate==value?0:value;
                for(int k=0;k<5;k++)moods.getChildAt(k).setBackground(k+1==rate?skin.fill(skin.tint,12):null);
            });
            moods.addView(option,new LinearLayout.LayoutParams(0,skin.dp(44),1));
        }
        block.addView(moods);card.addView(block,card.indexOfChild(buttons));
        save.setText("Save to Journal");save.setOnClickListener(v->commit(null));
        getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(note.getWindowToken(),0);
        save.post(()->save.requestRectangleOnScreen(new Rect(0,0,save.getWidth(),save.getHeight())));
    }
    private void renderTasks(JSONArray list){
        tasks.removeAllViews();
        for(int i=0;i<list.length();i++){
            JSONObject item=list.optJSONObject(i);
            boolean done=item.optBoolean("done");
            LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER_VERTICAL);row.setMinimumHeight(skin.dp(48));
            ImageView box=new ImageView(this);box.setImageBitmap(Widgets.box(skin,done));row.addView(box,skin.dp(22),skin.dp(22));
            TextView text=skin.label(item.optString("label"),16,done?skin.dim:skin.ink,skin.body);
            text.setGravity(Gravity.START);text.setPadding(skin.dp(10),skin.dp(8),0,skin.dp(8));
            if(done)text.setPaintFlags(text.getPaintFlags()|Paint.STRIKE_THRU_TEXT_FLAG);
            row.addView(text,-1,-2);row.setOnClickListener(v->commit(item));
            row.setContentDescription((done?"Reopen ":"Complete ")+text.getText());tasks.addView(row,-1,-2);
        }
    }
    static void saveNote(Journal j,String date,String name,String body,boolean milestone,int mood)throws Exception{
        // A quick note always creates a separate page, preserving existing rich text and media.
        JSONObject page=new JSONObject().put("day",date).put("title",name).put("plain",body)
            .put("html",TextUtils.htmlEncode(body).replace("\n","<br>"))
            .put("milestone",milestone).put("chapter",milestone?name:"")
            .put("rate",mood).put("tags",new JSONArray()).put("moodChosen",mood>0)
            .put("media",new JSONArray()).put("skin",j.prefs().optInt("skin")).put("sound","silent");
        j.save(page,false,false,"");
    }
    private void commit(JSONObject task){
        if(!allowed||busy||(task==null&&!valid()))return;
        busy=true;save.setEnabled(false);
        String name=title.getText().toString().trim(),body=todo?"":note.getText().toString().trim();
        int mood=rate;
        SyncManager.local.execute(()->{
            try(Journal j=new Journal(this,false)){
                if((todo||milestone)&&!date.equals(j.clock().getString("today")))
                    throw new IOException("The day has changed. Reopen this widget.");
                JSONArray list;
                if(todo){
                    JSONObject op=new JSONObject().put("day",date);
                    if(task==null)op.put("op","add").put("label",name);
                    else op.put("op","tick").put("id",task.getString("id")).put("done",!task.getBoolean("done"));
                    list=j.tasks.change(op);
                }else{
                    saveNote(j,date,name,body,milestone,mood);list=null;
                }
                SyncManager.edited(this);Widgets.refresh(this);
                runOnUiThread(()->{
                    if(isDestroyed()||isFinishing())return;
                    if(todo){
                        if(task==null&&title.getText().toString().trim().equals(name))title.setText("");
                        renderTasks(list);busy=false;save.setEnabled(true);
                        if(task==null)toast("Task saved");
                    }else{toast(milestone?"Milestone saved":"Saved to Journal");finish();}
                });
            }catch(Exception e){
                runOnUiThread(()->{busy=false;save.setEnabled(true);toast(e instanceof IOException?e.getMessage():"Couldn’t save this change.");});
            }
        });
    }
}
