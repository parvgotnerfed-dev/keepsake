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
    private static final int ID=432,TEST_ID=433,DEFAULT=20*60+30;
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
        NotificationChannel channel=c.getSystemService(NotificationManager.class).getNotificationChannel(CHANNEL);
        boolean enabled=allowed(c);
        return new JSONObject().put("on",p.getBoolean("on",false)&&enabled).put("minute",p.getInt("minute",DEFAULT))
                .put("topics",p.getInt("topics",DailySchedule.ALL))
                .put("requested",p.getBoolean("on",false))
                .put("banner",channel!=null&&channel.getImportance()>=NotificationManager.IMPORTANCE_HIGH)
                .put("blocked",!enabled).put("exact",canBeExact(c))
                .put("silent",channel!=null&&(channel.getSound()==null||channel.getImportance()<NotificationManager.IMPORTANCE_DEFAULT));
    }
    private static boolean canBeExact(Context c){
        return Build.VERSION.SDK_INT<31||c.getSystemService(AlarmManager.class).canScheduleExactAlarms();
    }
    static Intent settings(Context c,boolean timing){
        if(timing&&Build.VERSION.SDK_INT>=31)
            return new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,android.net.Uri.parse("package:"+c.getPackageName()));
        boolean channel=c.getSystemService(NotificationManager.class).areNotificationsEnabled()
                &&c.getSystemService(NotificationManager.class).getNotificationChannel(CHANNEL)!=null;
        return new Intent(channel?android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS:android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,c.getPackageName())
                .putExtra(android.provider.Settings.EXTRA_CHANNEL_ID,CHANNEL);
    }
    // Android cancels exact alarms when access is revoked. Restore approximate timing on return.
    static void restoreIfNeeded(Context c){
        SharedPreferences p=prefs(c);
        if(!p.getBoolean("on",false)||!allowed(c))return;
        long due=p.getLong("due",0);
        if(due>0&&due<=System.currentTimeMillis()){
            try{deliver(c,due);}catch(Exception ignored){/* Still schedule the next check-in. */}
        }
        // Re-arm after force-stop, an update or a permission change, even when precision is unchanged.
        schedule(c,DAILY,p.getInt("minute",DEFAULT));
    }
    static JSONObject selectTopics(Context c,int topics)throws Exception{
        if(topics<1||topics>DailySchedule.ALL)throw new IllegalArgumentException();
        prefs(c).edit().putInt("topics",topics).apply();
        return state(c);
    }
    static JSONObject configure(Context c,boolean on,int minute)throws Exception{
        if(minute<0||minute>=1440)throw new IllegalArgumentException();
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        if(on&&!needsGrant(c)){
            NotificationChannel channel=new NotificationChannel(CHANNEL,"Daily check-in",NotificationManager.IMPORTANCE_HIGH);
            channel.setShowBadge(false);
            channel.setLockscreenVisibility(Notification.VISIBILITY_PRIVATE);
            nm.createNotificationChannel(channel);
        }
        on=on&&allowed(c);
        prefs(c).edit().putBoolean("on",on).putInt("minute",minute).apply();
        if(!on){nm.cancel(ID);nm.cancel(TEST_ID);}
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
        if(minute<0){
            manager.cancel(pi);
            if(DAILY.equals(action))prefs(c).edit().remove("due").apply();
        }
        else if(ROLL.equals(action))manager.setWindow(AlarmManager.RTC,when,15*60_000L,pi);
        else {
            boolean exact=canBeExact(c);
            if(exact){
                try{manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,pi);}
                catch(SecurityException denied){exact=false;}
            }
            if(!exact)manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,when,pi);
            prefs(c).edit().putBoolean("exact",exact).putLong("due",when).apply();
        }
    }
    static String message(Journal j,String day,int topics){
        LocalDate date=LocalDate.parse(day);
        String tomorrow=date.plusDays(1).toString();
        // Tasks use the selected planner day as the deadline. Never load task text or journal bodies.
        try(Cursor rows=j.db.rawQuery("SELECT EXISTS(SELECT 1 FROM pages WHERE day=? AND hidden=0 AND core IN (0,1)),"+
                "EXISTS(SELECT 1 FROM pages WHERE day=? AND hidden=0 AND core=2),"+
                "SUM(day<?),SUM(day=?),SUM(day=?) FROM tasks WHERE done=0 AND day<=?",
                new String[]{day,day,day,day,tomorrow,tomorrow})){
            rows.moveToFirst();
            return DailySchedule.selectedPrompt(topics,rows.getInt(0)!=0,rows.getInt(1)!=0,rows.getInt(2),rows.getInt(3),rows.getInt(4),date.getDayOfYear());
        }
    }
    private static void deliver(Context c,long due)throws Exception{
        SharedPreferences p=prefs(c);
        if(due<=0||due>System.currentTimeMillis()||due!=p.getLong("due",due)
                ||!p.getBoolean("on",false)||!allowed(c))return;
        String body,day;
        try(Journal j=new Journal(c,false)){
            day=j.clock().getString("today");
            LocalDateTime planned=Instant.ofEpochMilli(due).atZone(ZoneId.systemDefault()).toLocalDateTime();
            if(!Days.logical(planned,j.prefs().optInt("cut")).toString().equals(day))return;
            if(day.equals(p.getString("last","")))return;
            body=message(j,day,p.getInt("topics",DailySchedule.ALL));
        }
        if(body!=null&&post(c,ID,"A moment for you",body))p.edit().putString("last",day).apply();
    }
    static boolean test(Context c){
        return post(c,TEST_ID,"KeepSake test","Notifications are working. Your daily check-in is unchanged.");
    }
    private static boolean post(Context c,int id,String title,String body){
        if(!prefs(c).getBoolean("on",false)||!allowed(c))return false;
        Intent open=new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        Notification note=new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_check_in)
            .setCategory(Notification.CATEGORY_REMINDER).setContentTitle(title).setContentText(body).setStyle(new Notification.BigTextStyle().bigText(body))
            .setVisibility(Notification.VISIBILITY_PRIVATE).setAutoCancel(true).setTimeoutAfter(3*3600_000L)
            .setContentIntent(PendingIntent.getActivity(c,ID,open,PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT)).build();
        if(Build.VERSION.SDK_INT>=33&&c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return false;
        c.getSystemService(NotificationManager.class).notify(id,note);
        return true;
    }
    @Override public void onReceive(Context context,Intent intent){
        Context c=context.getApplicationContext();
        PendingResult result=goAsync();
        SyncManager.local.execute(()->{
            try{
                String action=intent.getAction();
                if(!ROLL.equals(action)){
                    SharedPreferences p=prefs(c);
                    if(p.getBoolean("on",false)){
                        if(DAILY.equals(action)){
                            try{deliver(c,intent.getLongExtra("due",0));}
                            finally{schedule(c,DAILY,p.getInt("minute",DEFAULT));}
                        }else if(Intent.ACTION_TIME_CHANGED.equals(action)||Intent.ACTION_TIMEZONE_CHANGED.equals(action)){
                            schedule(c,DAILY,p.getInt("minute",DEFAULT));
                        }else restoreIfNeeded(c);
                    }
                }
                if(!DAILY.equals(action))Widgets.update(c,new Intent());
            }catch(Exception ignored){/* No data or permissions available. Never prompt from a receiver. */}
            finally{result.finish();}
        });
    }
}
