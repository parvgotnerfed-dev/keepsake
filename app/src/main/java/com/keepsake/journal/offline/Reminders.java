package com.keepsake.journal.offline;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.os.Build;
import java.time.*;
import org.json.JSONObject;

/** Local only. Never put permission state, timing or delivery history into synced preferences. */
public final class Reminders extends BroadcastReceiver {
    private static final String CHANNEL="daily_check_in",DAILY="com.keepsake.DAILY",ROLL="com.keepsake.ROLL";
    private static final int ID=432,DEFAULT=20*60+30;
    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("device_reminder",0);}
    static boolean needsGrant(Context c){
        return Build.VERSION.SDK_INT>=33&&c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED;
    }
    private static boolean allowed(Context c){
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        NotificationChannel channel=nm.getNotificationChannel(CHANNEL);
        return !needsGrant(c)&&nm.areNotificationsEnabled()&&(channel==null||channel.getImportance()!=NotificationManager.IMPORTANCE_NONE);
    }
    static JSONObject state(Context c)throws Exception{
        SharedPreferences p=prefs(c);
        return new JSONObject().put("on",p.getBoolean("on",false)&&allowed(c)).put("minute",p.getInt("minute",DEFAULT));
    }
    static JSONObject configure(Context c,boolean on,int minute)throws Exception{
        if(minute<0||minute>=1440)throw new IllegalArgumentException();
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        if(on&&!needsGrant(c)){
            NotificationChannel channel=new NotificationChannel(CHANNEL,"Daily check-in",NotificationManager.IMPORTANCE_DEFAULT);
            channel.setShowBadge(false);channel.setSound(null,null);
            channel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
            nm.createNotificationChannel(channel);
        }
        on=on&&allowed(c);
        prefs(c).edit().putBoolean("on",on).putInt("minute",minute).apply();
        if(!on)nm.cancel(ID);
        schedule(c,DAILY,on?minute:-1);
        return state(c);
    }
    static void widgetBoundary(Context c,int minute){schedule(c,ROLL,minute);}
    private static void schedule(Context c,String action,int minute){
        AlarmManager manager=c.getSystemService(AlarmManager.class);
        Intent intent=new Intent(c,Reminders.class).setAction(action);
        long when=minute<0?0:DailySchedule.next(ZonedDateTime.now(),minute).toInstant().toEpochMilli();
        PendingIntent pi=PendingIntent.getBroadcast(c,0,intent.putExtra("due",when),
                PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        if(minute<0)manager.cancel(pi);
        else manager.setWindow(AlarmManager.RTC,when,15*60_000L,pi);
    }
    static String message(Journal j,String day){
        LocalDate date=LocalDate.parse(day);
        String tomorrow=date.plusDays(1).toString();
        // Tasks use the selected planner day as the deadline. Never load task text or journal bodies.
        try(Cursor rows=j.db.rawQuery("SELECT EXISTS(SELECT 1 FROM pages WHERE day=? AND hidden=0 AND core IN (0,1)),"+
                "EXISTS(SELECT 1 FROM pages WHERE day=? AND hidden=0 AND core=2),"+
                "SUM(day<?),SUM(day=?),SUM(day=?) FROM tasks WHERE done=0 AND day<=?",
                new String[]{day,day,day,day,tomorrow,tomorrow})){
            rows.moveToFirst();
            return DailySchedule.prompt(rows.getInt(0)!=0,rows.getInt(1)!=0,rows.getInt(2),rows.getInt(3),rows.getInt(4),date.getDayOfYear());
        }
    }
    private static void deliver(Context c,long due)throws Exception{
        SharedPreferences p=prefs(c);
        long age=System.currentTimeMillis()-due;
        if(age<0||age>90*60_000L||!p.getBoolean("on",false)||!allowed(c))return;
        String body,day;
        try(Journal j=new Journal(c,false)){
            day=j.clock().getString("today");
            if(day.equals(p.getString("last","")))return;
            body=message(j,day);
        }
        if(body==null||!p.getBoolean("on",false)||needsGrant(c))return;
        Intent open=new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        Notification note=new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_check_in)
            .setContentTitle("A moment for you").setContentText(body).setStyle(new Notification.BigTextStyle().bigText(body))
            .setVisibility(Notification.VISIBILITY_PRIVATE).setAutoCancel(true).setTimeoutAfter(3*3600_000L)
            .setContentIntent(PendingIntent.getActivity(c,ID,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT)).build();
        if(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return;
        c.getSystemService(NotificationManager.class).notify(ID,note);
        p.edit().putString("last",day).apply();
    }
    @Override public void onReceive(Context context,Intent intent){
        Context c=context.getApplicationContext();
        PendingResult result=goAsync();
        SyncManager.local.execute(()->{
            try{
                String action=intent.getAction();
                if(!ROLL.equals(action)){
                    SharedPreferences p=prefs(c);
                    if(p.getBoolean("on",false)&&allowed(c)){
                        schedule(c,DAILY,p.getInt("minute",DEFAULT));
                        if(DAILY.equals(action))deliver(c,intent.getLongExtra("due",0));
                    }
                }
                if(!DAILY.equals(action))Widgets.update(c,new Intent());
            }catch(Exception ignored){/* No data or permissions available. Never prompt from a receiver. */}
            finally{result.finish();}
        });
    }
}
