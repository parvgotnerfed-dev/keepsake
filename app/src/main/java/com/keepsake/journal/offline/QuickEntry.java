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
    private TextView priorityButton;
    private String priority="";
    private JSONObject editingTask;
    private void priorityLabel(){
        priorityButton.setText(priority.isEmpty()?"Priority":priority);
        GradientDrawable dot=null;
        if(!priority.isEmpty()){
            dot=new GradientDrawable();dot.setShape(GradientDrawable.OVAL);
            dot.setColor(Tasks.color(priority));
            int size=Math.round(priorityButton.getLineHeight()*.55f);
            dot.setSize(size,size);
        }
        priorityButton.setCompoundDrawablesRelativeWithIntrinsicBounds(dot,null,null,null);
    }
    private String date;
    private int rate;
    private String item;
    private JSONObject editing;
    private boolean deleting;


    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        getWindow().setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        setFinishOnTouchOutside(false);
        item=getIntent().getStringExtra("item");
        if(item==null)item="";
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
        super.onActivityResult(code,status,data);
        if(code==73&&status==RESULT_OK&&allowed){
            // Refresh the list after editing a row without losing an unfinished new milestone.
            String draft=title.getText().toString(),details=note.getText().toString();
            SyncManager.local.execute(()->{
                try(Journal j=new Journal(this,false)){
                    JSONArray marks=j.widgetMilestones(date);
                    runOnUiThread(()->{
                        if(!allowed||isFinishing()||isDestroyed())return;
                        showPanel(marks);title.setText(draft);note.setText(details);
                    });
                }catch(Exception e){runOnUiThread(this::finish);}
            });
        }else auth.handle(code,status);
    }
    @Override protected void onStop(){
        super.onStop();
        if(!auth.active()&&DeviceAuth.enabled(this)){allowed=false;finish();}
    }
    @Override protected void onDestroy(){auth.close();super.onDestroy();}
    private void toast(String message){Toast.makeText(this,message,Toast.LENGTH_SHORT).show();}
    private void launch(){
        allowed=true;
        if("settings".equals(item)){settings();return;}
        SyncManager.local.execute(()->{
            try(Journal j=new Journal(this,false)){
                date=j.clock().getString("today");
                JSONArray list=todo?j.tasks.change(new JSONObject().put("day",date)):
                        milestone?j.widgetMilestones(date):new JSONArray();
                if(milestone&&!item.isEmpty())editing=j.widgetPage(date,item);
                runOnUiThread(()->{if(allowed&&!isFinishing()&&!isDestroyed())showPanel(list);});
            }catch(Exception e){runOnUiThread(()->{toast(milestone?"Reopen today’s milestones.":"Unable to open your journal.");Widgets.refresh(this);finish();});}
        });
    }
    private void settings(){
        int id=getIntent().getIntExtra("widget",-1);
        if(id<0){finish();return;}
        LinearLayout card=column();int pad=skin.dp(20);
        card.setPadding(pad,pad,pad,pad);card.setBackground(skin.fill(skin.paper,skin.radius));
        card.addView(skin.label(todo?"To-do widget":"Milestone widget",23,skin.ink,skin.title));
        TextView value=skin.label("",16,skin.ink,skin.body);
        value.setPadding(0,pad,0,0);card.addView(value);
        SeekBar slider=new SeekBar(this);
        slider.setContentDescription("Background opacity");
        slider.setProgressTintList(android.content.res.ColorStateList.valueOf(skin.accent));
        slider.setThumbTintList(android.content.res.ColorStateList.valueOf(skin.accent));
        slider.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(skin.line));
        slider.setMax(100);slider.setProgress(Widgets.opacity(this,id));
        value.setText("Background opacity  "+slider.getProgress()+"%");
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int progress,boolean user){
                value.setText("Background opacity  "+progress+"%");
            }
            public void onStartTrackingTouch(SeekBar bar){}
            public void onStopTrackingTouch(SeekBar bar){}
        });
        card.addView(slider,-1,skin.dp(50));
        TextView hint=skin.label("Text stays readable even on a transparent background.",14,skin.dim,skin.body);
        hint.setPadding(0,0,0,pad);card.addView(hint);
        LinearLayout actions=new LinearLayout(this);
        actions.addView(skin.action("Cancel",false,v->finish()),new LinearLayout.LayoutParams(0,-2,1));
        actions.addView(new View(this),skin.dp(10),1);
        actions.addView(skin.action("Apply",true,v->{
            getSharedPreferences("widget_pages",0).edit().putInt("opacity"+id,slider.getProgress()).apply();
            Widgets.refresh(this);finish();
        }),new LinearLayout.LayoutParams(0,-2,1));
        card.addView(actions);
        ScrollView scroll=new ScrollView(this);scroll.addView(card);setContentView(scroll);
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
        TextView heading=skin.label(todo?"To-do":milestone?(editing==null?"Add a milestone":"Edit milestone"):"Write my day",26,skin.ink,skin.title);
        heading.setGravity(Gravity.START);card.addView(heading);
        TextView sub=skin.label(day,14,skin.accent,skin.body);sub.setGravity(Gravity.START);
        sub.setPadding(0,skin.dp(3),0,skin.dp(10));card.addView(sub);
        View rule=new View(this);rule.setBackgroundColor(skin.line);card.addView(rule,-1,skin.dp(1));
        title=field(todo?"Add a task":milestone?"Milestone title":"Title (optional)",todo?500:240,false);
        card.addView(title,-1,-2);
        if(todo){
            priorityButton=skin.label("",15,skin.accent,skin.body);
            priorityButton.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
            priorityButton.setMinHeight(skin.dp(44));
            priorityButton.setCompoundDrawablePadding(skin.dp(8));priorityLabel();
            priorityButton.setOnClickListener(v->{
                PopupMenu menu=new PopupMenu(this,v);
                for(String level:new String[]{"No priority","URGENT","HIGH","MEDIUM","LOW"})menu.getMenu().add(level);
                menu.setOnMenuItemClickListener(option->{
                    priority=option.getTitle().toString();
                    if(priority.equals("No priority"))priority="";
                    priorityLabel();return true;
                });
                menu.show();
            });
            card.addView(priorityButton,-1,-2);
        }
        if(milestone)title.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_NEXT);
        if(!todo){
            View divider=new View(this);divider.setBackgroundColor(skin.line);card.addView(divider,-1,skin.dp(1));
            note=field(milestone?"Details (optional)":"A thought, a feeling, a little detail…",30000,true);
            card.addView(note,-1,-2);
            if(editing!=null){
                String name=editing.optString("title"),plain=editing.optString("plain");
                title.setFilters(new InputFilter[0]);title.setText(name);title.setSelection(name.length());
                title.setFilters(new InputFilter[]{new InputFilter.LengthFilter(Math.max(240,name.length()))});
                note.setFilters(new InputFilter[0]);note.setText(plain);
                note.setFilters(new InputFilter[]{new InputFilter.LengthFilter(Math.max(30000,plain.length()))});
                if(hasRichContent(editing)){
                    note.setKeyListener(null);
                    TextView hint=skin.label("Edit the title here. Open KeepSake to change formatted details or attachments.",14,skin.dim,skin.body);
                    hint.setPadding(0,0,0,pad);card.addView(hint);
                }
            }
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
        if(milestone&&editing!=null){
            Button remove=skin.action("Delete milestone",false,v->confirmDelete());
            remove.setTextColor(skin.dark?0xffffb9bb:0xff93213b);
            card.addView(new View(this),1,skin.dp(10));card.addView(remove,-1,-2);
        }else if(milestone&&list.length()>0){
            TextView label=skin.label("Today’s milestones",18,skin.ink,skin.title);
            label.setPadding(0,pad,0,skin.dp(6));label.setGravity(Gravity.START);card.addView(label);
            for(int i=0;i<list.length();i++){
                JSONObject mark=list.optJSONObject(i);
                TextView row=skin.label(mark.optString("title"),16,skin.ink,skin.body);
                row.setMaxLines(2);row.setEllipsize(TextUtils.TruncateAt.END);
                row.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);row.setMinHeight(skin.dp(46));
                Drawable flag=getDrawable(R.drawable.mark_milestone).mutate();flag.setTint(skin.accent);
                row.setCompoundDrawablesRelativeWithIntrinsicBounds(flag,null,null,null);
                row.setCompoundDrawablePadding(skin.dp(9));
                row.setContentDescription("Edit "+row.getText());
                row.setOnClickListener(v->{
                    if(busy)return;
                    Intent edit=new Intent(this,QuickEntry.class).setAction("milestone").putExtra("item",mark.optString("id"));
                    startActivityForResult(edit,73);
                });
                card.addView(row,-1,-2);
            }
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
            int color=Tasks.color(item.optString("priority"));
            if(color!=0){
                ImageView dot=new ImageView(this);dot.setImageBitmap(Widgets.dot(color));
                int size=Math.round(text.getLineHeight()*.55f);
                LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(size,size);
                params.setMarginStart(skin.dp(10));row.addView(dot,params);
            }
            row.setOnLongClickListener(v->{
                if(busy)return true;
                if(title.length()>0&&editingTask==null){toast("Finish adding your task first.");return true;}
                editingTask=item;priority=item.optString("priority");priorityLabel();
                title.setText(item.optString("label"));title.requestFocus();title.setSelection(title.length());
                save.setText("Save");return true;
            });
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
    private void confirmDelete(){
        if(busy)return;
        android.app.AlertDialog dialog=new android.app.AlertDialog.Builder(this)
                .setTitle("Delete this milestone?")
                .setMessage("Restore it with its attachments in Settings → Connect to AI (MCP) → Recovery.")
                .setNegativeButton("Cancel",null)
                .setPositiveButton("Delete",(d,w)->{deleting=true;commit(null);}).create();
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);dialog.show();
    }
    private static boolean hasRichContent(JSONObject page){
        // A plain EditText cannot round-trip rich spans or embedded voice/photo links.
        return page.optJSONArray("media").length()>0||
                page.optString("html").replaceAll("(?i)<br\\s*/?>","").contains("<");
    }
    static void updateMilestone(Journal journal,String day,JSONObject original,String name,String body,boolean remove)throws Exception{
        String id=original.getString("id");
        JSONObject page=journal.widgetPage(day,id);
        if(!original.toString().equals(page.toString()))throw new IOException("This milestone changed. Reopen it to continue.");
        if(remove){journal.delete(id,false);return;}
        page.put("title",name).put("chapter",name);
        if(!hasRichContent(page)&&!body.equals(page.optString("plain"))){
            page.put("plain",body).put("html",TextUtils.htmlEncode(body).replace("\n","<br>"));
        }
        journal.save(page,false,false,"");
    }
    private void commit(JSONObject task){
        if(!allowed||busy||(task==null&&!deleting&&!valid()))return;
        busy=true;save.setEnabled(false);
        String name=title.getText().toString().trim(),body=todo?"":note.getText().toString().trim();
        if(editing!=null&&note.getText().toString().equals(editing.optString("plain"))) {
            // Keep whitespace and line breaks exactly as stored for a title-only change.
            body=editing.optString("plain");
        }
        final String details=body;
        boolean remove=deleting;
        int mood=rate;
        JSONObject original=editingTask;
        String level=priority;
        SyncManager.local.execute(()->{
            try(Journal j=new Journal(this,false)){
                if((todo||milestone)&&!date.equals(j.clock().getString("today")))
                    throw new IOException("The day has changed. Reopen this widget.");
                JSONArray list;
                if(todo){
                    JSONObject op=new JSONObject().put("day",date);
                    if(task==null){
                        op.put("op",original==null?"add":"edit").put("label",name).put("priority",level);
                        if(original!=null)op.put("id",original.getString("id")).put("previous",original.getString("label"))
                            .put("oldPriority",original.optString("priority"));
                    }
                    else op.put("op","tick").put("id",task.getString("id")).put("done",!task.getBoolean("done"));
                    list=j.tasks.change(op);
                }else{
                    if(editing!=null)updateMilestone(j,date,editing,name,details,remove);
                    else saveNote(j,date,name,details,milestone,mood);
                    list=null;
                }
                if(todo||milestone)SyncManager.edited(this);else SyncManager.driveEdited(this);
                Widgets.refresh(this);
                runOnUiThread(()->{
                    if(isDestroyed()||isFinishing())return;
                    if(todo){
                        if(task==null){
                            if(title.getText().toString().trim().equals(name))title.setText("");
                            editingTask=null;priority="";priorityLabel();save.setText("Add");
                        }
                        renderTasks(list);busy=false;save.setEnabled(true);
                        if(task==null)toast("Task saved");
                    }else{toast(remove?"Milestone deleted":milestone?"Milestone saved":"Saved to Journal");setResult(RESULT_OK);finish();}
                });
            }catch(Exception e){
                runOnUiThread(()->{deleting=false;busy=false;save.setEnabled(true);toast(e instanceof IOException?e.getMessage():"Couldn’t save this change.");});
            }
        });
    }
}
