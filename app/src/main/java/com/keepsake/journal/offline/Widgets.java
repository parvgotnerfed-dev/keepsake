package com.keepsake.journal.offline;

import android.app.PendingIntent;
import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.view.View;
import android.widget.*;
import org.json.*;

/** Only unlocked task labels and public milestone titles are rendered by the launcher. */
public abstract class Widgets extends AppWidgetProvider {
    public static final class MyDay extends Widgets {}
    public static final class Milestone extends Widgets {}
    public static final class Todo extends Widgets {}
    private static final String TICK="com.keepsake.journal.offline.TICK";
    private static final String MORE="com.keepsake.journal.offline.MORE";
    private static final int FLAGS=PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE;

    @Override public void onReceive(Context c,Intent intent){
        PendingResult result=goAsync();
        SyncManager.local.execute(()->{
            try{update(c,intent);}
            catch(Exception ex){notice(c,"Unable to refresh the widget.");}
            finally{result.finish();}
        });
    }
    static void refresh(Context context){
        Context c=context.getApplicationContext();
        SyncManager.local.execute(()->{
            try{update(c,new Intent());}catch(Exception ignored){}
        });
    }
    private static void notice(Context c,String text){
        new android.os.Handler(c.getMainLooper()).post(()->Toast.makeText(c,text,Toast.LENGTH_SHORT).show());
    }
    private static PendingIntent entry(Context c,String type,int id,String item){
        Uri uri=new Uri.Builder().scheme("keepsake").authority("quick").appendPath(""+id).appendPath(item).build();
        Intent open=new Intent(c,QuickEntry.class).setAction(type).setData(uri).putExtra("widget",id).putExtra("item",item)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_MULTIPLE_TASK);
        return PendingIntent.getActivity(c,0,open,FLAGS);
    }
    private static PendingIntent command(Context c,int id,String action,String key,Intent data){
        data.setClass(c,Todo.class).setAction(action).putExtra("widget",id)
            .setData(new Uri.Builder().scheme("keepsake").authority("widget").appendPath(""+id).appendPath(key).build());
        return PendingIntent.getBroadcast(c,id,data,FLAGS);
    }
    static Bitmap dot(int color){
        Bitmap image=Bitmap.createBitmap(48,48,Bitmap.Config.ARGB_8888);
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(color);
        new Canvas(image).drawCircle(24,24,24,paint);
        return image;
    }
    static void update(Context c,Intent intent)throws Exception{
        AppWidgetManager manager=AppWidgetManager.getInstance(c);
        int[] todo=manager.getAppWidgetIds(new ComponentName(c,Todo.class));
        int[] day=manager.getAppWidgetIds(new ComponentName(c,MyDay.class));
        int[] milestones=manager.getAppWidgetIds(new ComponentName(c,Milestone.class));
        SharedPreferences pages=c.getSharedPreferences("widget_pages",0);
        if(AppWidgetManager.ACTION_APPWIDGET_DELETED.equals(intent.getAction())){
            int id=intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID,-1);
            pages.edit().remove(""+id).remove("day"+id).remove("opacity"+id).apply();
        }
        if(todo.length+milestones.length==0)Reminders.widgetBoundary(c,-1);
        if(todo.length+day.length+milestones.length==0)return;
        boolean locked=DeviceAuth.enabled(c);
        JSONArray list=new JSONArray(),marks=new JSONArray();
        String date="";
        if(!locked&&(todo.length>0||milestones.length>0)){
            try(Journal j=new Journal(c,false)){
                Reminders.widgetBoundary(c,j.prefs().optInt("cut",0));
                date=j.clock().getString("today");
                JSONObject request=new JSONObject().put("day",date);
                if(TICK.equals(intent.getAction())){
                    if(date.equals(intent.getStringExtra("day"))&&!DeviceAuth.enabled(c)){
                        request.put("op","tick").put("id",intent.getStringExtra("task"))
                                .put("done",intent.getBooleanExtra("done",false));
                    }else notice(c,"Your task list has changed.");
                }
                if(todo.length>0)list=j.tasks.change(request);
                if(milestones.length>0)marks=j.widgetMilestones(date);
                if(request.has("op"))SyncManager.edited(c);
            }
        }
        Skin s=new Skin(c);
        for(int id:day)write(c,manager,id,s,"journal",R.layout.widget_journal);
        for(int id:milestones)showList(c,manager,pages,id,s,locked,date,marks,intent,true);
        for(int id:todo)showList(c,manager,pages,id,s,locked,date,list,intent,false);
    }
    static int opacity(Context c,int id){
        return c.getSharedPreferences("widget_pages",0).getInt("opacity"+id,100);
    }
    private static void showList(Context c,AppWidgetManager manager,SharedPreferences pages,int id,Skin skin,
                                 boolean locked,String date,JSONArray list,Intent intent,boolean marks)throws Exception{
        String key=String.valueOf(id);
        int height=manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,marks?94:170);
        int count=WidgetPage.capacity(height);
        int start=date.equals(pages.getString("day"+key,""))?pages.getInt(key,0):0;
        boolean next=MORE.equals(intent.getAction())&&id==intent.getIntExtra("widget",-1);
        start=WidgetPage.start(list.length(),count,start,next);
        pages.edit().putInt(key,start).putString("day"+key,date).apply();
        manager.updateAppWidget(id,render(c,id,skin,locked||DeviceAuth.enabled(c),date,list,start,count,marks,height<90));
    }
    // Tint a scalable XML shape so the corner radius stays in dp on every launcher.
    private static void surface(RemoteViews v,int view,Skin s,int percent){
        v.setInt(view,"setColorFilter",s.paper);
        v.setInt(view,"setImageAlpha",Math.round(255f*percent/100));
        v.setViewVisibility(view,percent==0?View.GONE:View.VISIBLE);
    }
    private static Bitmap icon(Context c,int resource,int color){
        android.graphics.drawable.Drawable mark=c.getDrawable(resource).mutate();
        mark.setTint(color);mark.setBounds(0,0,72,72);
        Bitmap glyph=Bitmap.createBitmap(72,72,Bitmap.Config.ARGB_8888);
        mark.draw(new Canvas(glyph));return glyph;
    }
    private static void write(Context c,AppWidgetManager m,int id,Skin s,String type,int layout){
        RemoteViews v=new RemoteViews(c.getPackageName(),layout);
        surface(v,R.id.paper,s,100);
        v.setTextColor(R.id.title,s.ink);
        v.setImageViewBitmap(R.id.mark,icon(c,R.drawable.mark_journal,s.accent));
        v.setOnClickPendingIntent(R.id.widget,entry(c,type,id,""));m.updateAppWidget(id,v);
    }
    static Bitmap box(Skin s,boolean done){
        Bitmap out=Bitmap.createBitmap(68,68,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(out);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        float radius=Math.min(24,Math.max(10,s.radius*3));
        p.setColor(done?s.accent:s.tint);canvas.drawRoundRect(4,4,64,64,radius,radius,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(6);p.setColor(s.accent);
        canvas.drawRoundRect(4,4,64,64,radius,radius,p);
        if(done){
            p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);p.setColor(s.contrast);
            Path path=new Path();path.moveTo(18,34);path.lineTo(29,45);path.lineTo(51,23);canvas.drawPath(path,p);
        }
        return out;
    }
    static RemoteViews render(Context c,int id,Skin s,boolean locked,String date,
                               JSONArray tasks,int start,int count)throws Exception{
        return render(c,id,s,locked,date,tasks,start,count,false,false);
    }
    static RemoteViews render(Context c,int id,Skin s,boolean locked,String date,JSONArray list,
                              int start,int count,boolean marks,boolean compact)throws Exception{
        RemoteViews v=new RemoteViews(c.getPackageName(),marks?R.layout.widget_milestone:R.layout.widget_todo);
        int alpha=opacity(c,id);
        surface(v,R.id.paper,s,alpha);
        // Only the paper fades. At low opacity keep a small contrasting surface behind the ink.
        int backing=alpha<90?94:0;
        surface(v,R.id.headerBacking,s,backing);
        surface(v,R.id.emptyBacking,s,backing);
        String type=marks?"milestone":"todo";
        PendingIntent open=entry(c,type,id,"");
        for(int view:new int[]{R.id.add,R.id.title,R.id.empty})v.setOnClickPendingIntent(view,open);
        v.setImageViewBitmap(R.id.gear,icon(c,R.drawable.widget_gear,s.ink));
        v.setOnClickPendingIntent(R.id.gear,entry(c,type,id,"settings"));
        v.setTextColor(R.id.title,s.ink);v.setTextColor(R.id.add,s.ink);
        v.setTextColor(R.id.more,s.ink);v.setTextColor(R.id.empty,s.ink);
        v.removeAllViews(R.id.rows);
        int size=locked?0:list.length();
        String noun=marks?"milestones":"tasks";
        String heading=marks?"Milestones":"Today";
        if(compact)heading=locked?"Unlock":size>0?size+" today":heading;
        v.setTextViewText(R.id.title,heading);
        v.setViewVisibility(R.id.rows,size>0&&!compact?View.VISIBLE:View.GONE);
        v.setViewVisibility(R.id.prompt,size==0&&!compact&&locked?View.VISIBLE:View.GONE);
        v.setTextViewText(R.id.empty,locked?"Unlock to manage "+noun:"");
        v.setViewVisibility(R.id.more,size>count&&!compact?View.VISIBLE:View.GONE);
        if(compact)return v;
        if(size>count){
            v.setTextViewText(R.id.more,(1+start/count)+"/"+((size+count-1)/count)+" ›");
            v.setContentDescription(R.id.more,"Next "+noun);
            v.setOnClickPendingIntent(R.id.more,command(c,id,MORE,"next",new Intent()));
        }
        for(int i=start;i<Math.min(size,start+count);i++){
            JSONObject t=list.getJSONObject(i);
            boolean done=!marks&&t.getBoolean("done");
            String key=t.getString("id"),label=t.getString(marks?"title":"label");
            // Keep the checkbox intact. On transparent paper use light, shadowed task text.
            boolean shadow=!marks&&(alpha<65||s.dark);
            RemoteViews row=new RemoteViews(c.getPackageName(),shadow?R.layout.widget_task:R.layout.widget_row);
            if(!shadow)surface(row,R.id.backing,s,marks?backing:0);
            row.setImageViewBitmap(R.id.box,marks?icon(c,R.drawable.mark_milestone,s.accent):box(s,done));
            android.text.SpannableString text=new android.text.SpannableString(label);
            if(!marks&&!shadow)text.setSpan(new android.text.style.StyleSpan(Typeface.BOLD),0,label.length(),android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if(done)text.setSpan(new android.text.style.StrikethroughSpan(),0,label.length(),android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            String priority=marks?"":t.optString("priority");
            int color=Tasks.color(priority);
            if(color!=0){
                row.setImageViewBitmap(R.id.priority,dot(color));
                row.setViewVisibility(R.id.priority,View.VISIBLE);
            }
            row.setTextViewText(R.id.label,text);
            row.setTextColor(R.id.label,shadow?Color.WHITE:s.ink);
            row.setContentDescription(R.id.row,(marks?"Edit milestone ":done?"Reopen ":"Complete ")+label+(color==0?"":", "+priority));
            Intent data=new Intent().putExtra("task",key).putExtra("day",date).putExtra("done",!done);
            row.setOnClickPendingIntent(R.id.row,marks?entry(c,type,id,key):command(c,id,TICK,key+done,data));
            v.addView(R.id.rows,row);
        }
        return v;
    }
}
