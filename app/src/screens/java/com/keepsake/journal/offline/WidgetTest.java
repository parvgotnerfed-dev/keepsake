package com.keepsake.journal.offline;

import android.content.Context;
import android.view.View;
import android.widget.*;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public class WidgetTest {
    @Test public void scheduledCheckInRearmsAndDoesNotRepeat()throws Exception{
        android.app.Application app=RuntimeEnvironment.getApplication();
        Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS);
        android.app.NotificationManager nm=app.getSystemService(android.app.NotificationManager.class);
        android.content.SharedPreferences p=app.getSharedPreferences("device_reminder",0);
        Reminders.configure(app,true,1230);
        assertTrue(p.getLong("due",0)>System.currentTimeMillis());
        long now=System.currentTimeMillis();
        p.edit().putLong("due",now-48*3600000L).commit();
        Reminders.restoreIfNeeded(app);
        assertEquals(0,nm.getActiveNotifications().length);
        p.edit().putLong("due",now).commit();
        Reminders.restoreIfNeeded(app);
        assertEquals(1,nm.getActiveNotifications().length);
        assertTrue(p.contains("last"));
        assertTrue(p.getLong("due",0)>now);
        nm.cancelAll();
        p.edit().putLong("due",now).commit();
        Reminders.restoreIfNeeded(app);
        assertEquals(0,nm.getActiveNotifications().length);
        Reminders.configure(app,false,1230);
        assertFalse(p.contains("due"));
    }
    @Test public void reminderTestIsIndependentOfDailyDelivery()throws Exception{
        android.app.Application app=RuntimeEnvironment.getApplication();
        Shadows.shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS);
        android.app.NotificationManager nm=app.getSystemService(android.app.NotificationManager.class);
        android.app.AlarmManager alarms=app.getSystemService(android.app.AlarmManager.class);
        android.content.SharedPreferences prefs=app.getSharedPreferences("device_reminder",0);
        assertFalse(Reminders.test(app));
        assertEquals(DailySchedule.ALL,Reminders.configure(app,true,1230).getInt("topics"));
        assertTrue(Reminders.selectTopics(app,DailySchedule.TODO).getBoolean("on"));
        assertEquals(alarms.canScheduleExactAlarms(),prefs.getBoolean("exact",!alarms.canScheduleExactAlarms()));
        assertEquals(android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS,Reminders.settings(app,false).getAction());
        assertEquals(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Reminders.settings(app,true).getAction());
        assertTrue(Reminders.test(app));
        assertFalse(prefs.contains("last"));
        assertEquals(1,nm.getActiveNotifications().length);
        assertEquals("daily_check_in",nm.getActiveNotifications()[0].getNotification().getChannelId());
        prefs.edit().putString("last","2026-12-31").apply();
        assertTrue(Reminders.test(app));
        assertEquals("2026-12-31",prefs.getString("last",""));
        assertFalse(Reminders.configure(app,false,1230).getBoolean("on"));
        assertEquals(0,nm.getActiveNotifications().length);
        assertEquals(DailySchedule.TODO,Reminders.state(app).getInt("topics"));
        assertFalse(Reminders.test(app));
    }

    @Test public void checkInUsesOnlyOpenDueTasksAndCaptureDefaultsToAllowed()throws Exception{
        Context c=RuntimeEnvironment.getApplication();
        assertTrue(DeviceAuth.captureAllowed(c));
        assertFalse(Reminders.state(c).getBoolean("on"));
        try(Journal j=new Journal(c,false)){
            String date="2026-12-31";
            j.db.execSQL("INSERT INTO tasks(id,day,label,done) VALUES "+
                    "('1','2026-12-30','private',0),('2','2026-12-31','private',1),"+
                    "('3','2027-01-01','private',0),('4','2027-01-02','private',0)");
            String body=Reminders.message(j,date,DailySchedule.ALL);
            assertTrue(body.contains("1 due tomorrow")&&body.contains("1 still open"));
            assertFalse(body.contains("private")||body.contains("due today"));
        }
    }
    @Test public void launcherRowsRespectAppLock()throws Exception{
        Context c=RuntimeEnvironment.getApplication();
        Skin skin=new Skin(c);
        JSONArray tasks=new JSONArray().put(new JSONObject().put("id",Journal.uuid()).put("label","Water plants").put("done",true));
        View root=Widgets.render(c,5,skin,false,"2026-12-29",tasks,0,3).apply(c,new FrameLayout(c));
        assertEquals("Water plants",((TextView)root.findViewById(R.id.label)).getText().toString());
        assertTrue(root.findViewById(R.id.row).hasOnClickListeners());
        Widgets.render(c,5,skin,true,"2026-12-29",tasks,0,3).reapply(c,root);
        assertNull(root.findViewById(R.id.label));
        assertEquals(View.VISIBLE,root.findViewById(R.id.empty).getVisibility());
        for(int i=0;i<14;i++){
            Skin.settings(c).edit().putInt("skin",i).apply();
            assertNotNull(new Skin(c).cover(v->{}));
        }
    }
    @Test public void quickEntriesPreserveExistingPages()throws Exception{
        Context c=RuntimeEnvironment.getApplication();
        try(Journal j=new Journal(c,false)){
            String date=j.clock().getString("today");
            QuickEntry.saveNote(j,date,"First","<b>before</b>",false,3);
            String id=j.list(new JSONObject().put("day",date)).getJSONObject(0).getString("id");
            QuickEntry.saveNote(j,date,"Second","after",false,5);
            QuickEntry.saveNote(j,date,"New chapter","details",true,0);
            JSONObject page=j.open(id,false);
            assertEquals("&lt;b&gt;before&lt;/b&gt;",page.getString("html"));
            assertEquals(3,page.getInt("rate"));
            assertEquals(2,j.list(new JSONObject().put("regular",true)).length());
            assertEquals(1,j.list(new JSONObject().put("core",true)).length());
            assertEquals(0,j.list(new JSONObject().put("milestones",true).put("q","before")).length());
            assertEquals(1,j.list(new JSONObject().put("milestones",true).put("q","chapter")).length());
        }
    }
    @Test public void milestonesStayOnTheirDayAndPreserveOtherPages()throws Exception{
        Context c=RuntimeEnvironment.getApplication();
        try(Journal j=new Journal(c,false)){
            String today=j.clock().getString("today");
            String yesterday=java.time.LocalDate.parse(today).minusDays(1).toString();
            QuickEntry.saveNote(j,yesterday,"Yesterday","past",true,0);
            QuickEntry.saveNote(j,today,"Private thought","journal",false,2);
            QuickEntry.saveNote(j,today,"Morning","first",true,0);
            QuickEntry.saveNote(j,today,"Evening","second",true,0);
            JSONArray rows=j.widgetMilestones(today);
            assertEquals(2,rows.length());
            assertEquals(2,rows.getJSONObject(0).length());
            String id=rows.getJSONObject(0).getString("id");
            JSONObject before=j.widgetPage(today,id);
            assertThrows(java.io.IOException.class,()->j.widgetPage(yesterday,id));
            QuickEntry.updateMilestone(j,today,before,"Dusk","<sunset>",false);
            assertEquals("&lt;sunset&gt;",j.open(id,false).getString("html"));
            assertThrows(java.io.IOException.class,()->QuickEntry.updateMilestone(j,today,before,"","",true));
            JSONObject rich=j.widgetPage(today,id);
            rich.put("html","<b>sunset</b>").put("plain","sunset");
            j.save(rich,false,false,"");
            QuickEntry.updateMilestone(j,today,j.widgetPage(today,id),"Late","changed",false);
            assertEquals("<b>sunset</b>",j.open(id,false).getString("html"));
            QuickEntry.updateMilestone(j,today,j.widgetPage(today,id),"","",true);
            assertEquals("Morning",j.widgetMilestones(today).getJSONObject(0).getString("title"));
            assertEquals(1,j.widgetMilestones(yesterday).length());
            assertEquals(1,j.list(new JSONObject().put("regular",true)).length());
        }
    }
    @Test public void transparentWidgetKeepsInkAndActions()throws Exception{
        Context c=RuntimeEnvironment.getApplication();
        Skin skin=new Skin(c);
        c.getSharedPreferences("widget_pages",0).edit().putInt("opacity8",0).apply();
        assertEquals(100,Widgets.opacity(c,9));
        JSONArray rows=new JSONArray();
        for(String name:new String[]{"First","Second"})rows.put(new JSONObject().put("id",Journal.uuid()).put("title",name));
        View root=Widgets.render(c,8,skin,false,"2026-12-30",rows,0,3,true,false).apply(c,new FrameLayout(c));
        assertEquals(View.GONE,root.findViewById(R.id.paper).getVisibility());
        assertEquals(View.VISIBLE,root.findViewById(R.id.backing).getVisibility());
        assertTrue(root.findViewById(R.id.gear).hasOnClickListeners());
        assertTrue(root.findViewById(R.id.add).hasOnClickListeners());
        assertEquals(skin.ink,((TextView)root.findViewById(R.id.label)).getCurrentTextColor());
        LinearLayout group=root.findViewById(R.id.rows);
        assertEquals(2,group.getChildCount());
        assertEquals(skin.dp(40),group.getChildAt(0).getLayoutParams().height);
        Widgets.render(c,8,skin,true,"2026-12-30",rows,0,3,true,false).reapply(c,root);
        assertEquals(0,group.getChildCount());
    }
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    @Test public void cleanWidgetLabelsAndSingleMilestoneAction()throws Exception{
        Context c=RuntimeEnvironment.getApplication();
        Skin.settings(c).edit().putInt("skin",7).apply();
        Skin s=new Skin(c);
        String day="2026-12-30";
        JSONArray tasks=new JSONArray().put(new JSONObject().put("id",Journal.uuid()).put("label","Water plants").put("done",true));
        tasks.getJSONObject(0).put("priority","HIGH");
        View empty=Widgets.render(c,12,s,false,day,new JSONArray(),0,3).apply(c,new FrameLayout(c));
        assertEquals(View.GONE,empty.findViewById(R.id.prompt).getVisibility());
        for(int opacity:new int[]{0,25,100}){
            c.getSharedPreferences("widget_pages",0).edit().putInt("opacity12",opacity).apply();
            View root=Widgets.render(c,12,s,false,day,tasks,0,3).apply(c,new FrameLayout(c));
            assertEquals(View.VISIBLE,root.findViewById(R.id.priority).getVisibility());
            View backing=root.findViewById(R.id.backing);
            assertTrue(backing==null||backing.getVisibility()==View.GONE);
            TextView label=root.findViewById(R.id.label);
            assertNull(label.getBackground());
            android.text.Spanned text=(android.text.Spanned)label.getText();
            assertTrue("Bold task at opacity "+opacity,label.getPaint().isFakeBoldText()||
                (label.getTypeface()!=null&&label.getTypeface().isBold())||
                text.getSpans(0,text.length(),android.text.style.StyleSpan.class).length>0);
            assertEquals(1,text.getSpans(0,text.length(),android.text.style.StrikethroughSpan.class).length);
            assertTrue(root.findViewById(R.id.row).hasOnClickListeners());
        }
        View marks=Widgets.render(c,13,s,false,day,new JSONArray(),0,2,true,false).apply(c,new FrameLayout(c));
        assertEquals(View.GONE,marks.findViewById(R.id.prompt).getVisibility());
        assertTrue(marks.findViewById(R.id.add).hasOnClickListeners());
        Widgets.render(c,13,s,true,day,new JSONArray(),0,2,true,false).reapply(c,marks);
        assertEquals(View.VISIBLE,marks.findViewById(R.id.prompt).getVisibility());
    }
}
