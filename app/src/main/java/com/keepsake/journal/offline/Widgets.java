package com.keepsake.journal.offline;

import android.app.PendingIntent;
import android.appwidget.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.view.View;
import android.widget.*;
import org.json.*;

/** No private page text crosses the launcher boundary. All writes share the sync queue. */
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
    private static PendingIntent entry(Context c,String type){
        Intent open=new Intent(c,QuickEntry.class).setAction(type)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_MULTIPLE_TASK);
        return PendingIntent.getActivity(c,0,open,FLAGS);
    }
    private static PendingIntent command(Context c,int id,String action,String key,Intent data){
        data.setClass(c,Todo.class).setAction(action).putExtra("widget",id)
            .setData(new Uri.Builder().scheme("keepsake").authority("widget").appendPath(""+id).appendPath(key).build());
        return PendingIntent.getBroadcast(c,id,data,FLAGS);
    }
    private static void update(Context c,Intent intent)throws Exception{
        AppWidgetManager manager=AppWidgetManager.getInstance(c);
        int[] todo=manager.getAppWidgetIds(new ComponentName(c,Todo.class));
        int[] day=manager.getAppWidgetIds(new ComponentName(c,MyDay.class));
        int[] milestones=manager.getAppWidgetIds(new ComponentName(c,Milestone.class));
        if(todo.length+day.length+milestones.length==0)return;
        boolean locked=DeviceAuth.enabled(c);
        JSONArray list=new JSONArray();
        String date="";
        if(!locked&&todo.length>0){
            try(Journal j=new Journal(c,false)){
                date=j.clock().getString("today");
                JSONObject request=new JSONObject().put("day",date);
                if(TICK.equals(intent.getAction())){
                    if(date.equals(intent.getStringExtra("day"))&&!DeviceAuth.enabled(c)){
                        request.put("op","tick").put("id",intent.getStringExtra("task"))
                                .put("done",intent.getBooleanExtra("done",false));
                    }else notice(c,"Your task list has changed.");
                }
                list=j.tasks.change(request);
                if(request.has("op"))SyncManager.edited(c);
            }
        }
        Skin s=new Skin(c);
        for(int id:day)write(c,manager,id,s,"journal",R.layout.widget_journal);
        for(int id:milestones)write(c,manager,id,s,"milestone",R.layout.widget_milestone);
        SharedPreferences pages=c.getSharedPreferences("widget_pages",0);
        for(int id:todo){
            String key=String.valueOf(id);
            int height=manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT,170);
            int count=WidgetPage.capacity(height);
            int start=pages.getInt(key,0);
            if(!date.equals(pages.getString("day"+key,"")))start=0;
            boolean next=MORE.equals(intent.getAction())&&id==intent.getIntExtra("widget",-1);
            start=WidgetPage.start(list.length(),count,start,next);
            pages.edit().putInt(key,start).putString("day"+key,date).apply();
            manager.updateAppWidget(id,render(c,id,s,locked||DeviceAuth.enabled(c),date,list,start,count));
        }
    }
    private static void paper(RemoteViews v,Skin s){
        Bitmap base=Bitmap.createBitmap(300,150,Bitmap.Config.ARGB_8888);
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);paint.setColor(s.paper);
        int radius=Math.min(32,s.radius*2);
        new Canvas(base).drawRoundRect(0,0,300,150,radius,radius,paint);
        v.setImageViewBitmap(R.id.paper,base);
        v.setTextColor(R.id.title,s.ink);
    }
    private static void write(Context c,AppWidgetManager m,int id,Skin s,String type,int layout){
        RemoteViews v=new RemoteViews(c.getPackageName(),layout);paper(v,s);
        android.graphics.drawable.Drawable mark=c.getDrawable(type.equals("journal")?R.drawable.mark_journal:R.drawable.mark_milestone).mutate();
        mark.setTint(s.accent);mark.setBounds(0,0,72,72);
        Bitmap glyph=Bitmap.createBitmap(72,72,Bitmap.Config.ARGB_8888);
        mark.draw(new Canvas(glyph));v.setImageViewBitmap(R.id.mark,glyph);
        v.setOnClickPendingIntent(R.id.widget,entry(c,type));m.updateAppWidget(id,v);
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
        RemoteViews v=new RemoteViews(c.getPackageName(),R.layout.widget_todo);paper(v,s);
        PendingIntent open=entry(c,"todo");
        for(int view:new int[]{R.id.add,R.id.title,R.id.empty})v.setOnClickPendingIntent(view,open);
        v.setTextColor(R.id.add,s.accent);v.setTextColor(R.id.more,s.accent);v.setTextColor(R.id.empty,s.dim);
        v.removeAllViews(R.id.rows);
        int size=locked?0:tasks.length();
        v.setViewVisibility(R.id.rows,size>0?View.VISIBLE:View.GONE);
        v.setViewVisibility(R.id.empty,size==0?View.VISIBLE:View.GONE);
        v.setTextViewText(R.id.empty,locked?"Unlock to manage tasks":"Add a task");
        v.setViewVisibility(R.id.more,size>count?View.VISIBLE:View.GONE);
        if(size>count){
            v.setTextViewText(R.id.more,(1+start/count)+"/"+((size+count-1)/count)+"  ›");
            v.setContentDescription(R.id.more,"Next tasks");
            v.setOnClickPendingIntent(R.id.more,command(c,id,MORE,"next",new Intent()));
        }
        for(int i=start;i<Math.min(size,start+count);i++){
            JSONObject t=tasks.getJSONObject(i);
            boolean done=t.getBoolean("done");
            String task=t.getString("id"),label=t.getString("label");
            RemoteViews row=new RemoteViews(c.getPackageName(),R.layout.widget_row);
            row.setImageViewBitmap(R.id.box,box(s,done));
            android.text.SpannableString text=new android.text.SpannableString(label);
            if(done)text.setSpan(new android.text.style.StrikethroughSpan(),0,label.length(),android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            row.setTextViewText(R.id.label,text);
            row.setTextColor(R.id.label,done?s.dim:s.ink);
            row.setContentDescription(R.id.row,(done?"Reopen ":"Complete ")+label);
            Intent data=new Intent().putExtra("task",task).putExtra("day",date).putExtra("done",!done);
            row.setOnClickPendingIntent(R.id.row,command(c,id,TICK,task+done,data));
            v.addView(R.id.rows,row);
        }
        return v;
    }
}
