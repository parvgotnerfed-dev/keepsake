package com.keepsake.journal.offline;

import android.content.Context;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

/** Android framework coverage for the actual wire batch and local recovery. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public class AiStoreTest {
    @Test public void excludesPrivateRowsAndMilestoneBodiesEvenWhenDeleted()throws Exception{
        Context c=RuntimeEnvironment.getApplication();
        assertFalse(AiSync.state(c).getBoolean("enabled"));
        try(Journal j=new Journal(c,false)){
            String day=j.clock().getString("today");
            QuickEntry.saveNote(j,day,"CANARY JOURNAL","CANARY text",false,5);
            QuickEntry.saveNote(j,day,"Public award","CANARY milestone detail",true,0);
            j.db.execSQL("INSERT INTO pages VALUES(?,1,NULL,NULL,?,NULL,2)",new Object[]{Journal.uuid(),"CANARY vault".getBytes()});
            j.set("prefs",new JSONObject().put("wall","CANARY wallpaper").put("skin",1).put("lite",true).toString());
            AiStore store=new AiStore(j);
            String request=store.batch().toString();
            assertTrue(request.contains("Public award"));
            assertFalse(request.contains("CANARY"));
            String id=j.widgetMilestones(day).getJSONObject(0).getString("id");
            j.delete(id,false);
            assertEquals(0,j.widgetMilestones(day).length());
            assertFalse(store.batch().toString().contains("CANARY"));
            store.resolve(new JSONObject().put("choice","restore").put("k","milestone:"+id));
            assertEquals("CANARY milestone detail",j.open(id,false).getString("plain"));
        }
    }
    @Test public void prioritySurvivesDriveRecordAndBothDeletionPaths()throws Exception{
        Context c=RuntimeEnvironment.getApplication();
        try(Journal j=new Journal(c,false)){
            String day=j.clock().getString("today"),id=Journal.uuid();
            JSONObject args=new JSONObject().put("day",day).put("id",id);
            j.tasks.insert(id,args.put("label","Study").put("priority","HIGH"));
            j.tasks.change(args.put("op","edit").put("previous","Study").put("oldPriority","HIGH")
                .put("priority","URGENT").put("label","Review"));
            SyncStore drive=new SyncStore(j);
            SyncVersion v=drive.local().get("t"+id);
            java.io.File f=java.io.File.createTempFile("rec",".zip",c.getCacheDir());
            drive.pack(v,f);
            SyncStore.Incoming record=new SyncStore.Incoming(v,f,c.getCacheDir());
            assertEquals("URGENT",record.h.getJSONObject("task").getString("priority"));
            f.delete();
            AiStore store=new AiStore(j);
            j.tasks.change(args.put("op","remove"));
            assertEquals("URGENT",store.recovery().getJSONArray("trash").getJSONObject(0).getString("priority"));
            JSONObject restore=new JSONObject().put("choice","restore").put("k","todo:"+id);
            store.resolve(restore);
            JSONObject first=store.batch();
            JSONArray sent=first.getJSONArray("changes"),replies=new JSONArray();
            JSONObject task=null;
            for(int i=0;i<sent.length();i++){
                JSONObject row=new JSONObject(sent.getJSONObject(i).toString()).put("rev",i+1);
                replies.put(row);
                if(row.getString("id").equals(id))task=row;
            }
            store.merge(first,new JSONObject().put("items",replies).put("replies",replies));
            assertEquals("URGENT",task.getString("priority"));
            task.put("rev",10).put("priority","LOW").put("deleted",true);
            store.merge(store.batch(),new JSONObject().put("items",new JSONArray().put(task)).put("replies",new JSONArray()));
            JSONObject removed=store.recovery().getJSONArray("trash").getJSONObject(0);
            assertEquals("LOW",removed.getString("priority"));
            assertEquals(day,removed.getString("day"));
            store.resolve(restore);
            assertEquals("LOW",j.tasks.change(args.put("op","list")).getJSONObject(0).getString("priority"));
        }
    }
    @Test public void bothVersionsSurviveEditVersusDelete()throws Exception{
        Context c=RuntimeEnvironment.getApplication();
        try(Journal j=new Journal(c,false)){
            String day=j.clock().getString("today"),id=Journal.uuid();
            AiStore store=new AiStore(j);
            j.tasks.insert(id,new JSONObject().put("day",day).put("label","Read"));
            JSONObject first=store.batch();
            JSONArray sent=first.getJSONArray("changes"),replies=new JSONArray();
            for(int i=0;i<sent.length();i++)replies.put(new JSONObject(sent.getJSONObject(i).toString()).put("rev",i+1));
            store.merge(first,new JSONObject().put("items",replies).put("replies",replies));
            assertEquals(0,store.batch().getJSONArray("changes").length());
            JSONObject pending=store.batch();
            AiStore.trashTask(j.db,id,day);
            JSONObject update=new JSONObject().put("kind","todo").put("id",id).put("day",day)
                 .put("label","Read twice").put("done",true).put("deleted",false).put("rev",10);
            store.merge(pending,new JSONObject().put("items",new JSONArray().put(update)).put("replies",new JSONArray()));
            assertEquals(1,store.recovery().getJSONArray("conflicts").length());
            store.resolve(new JSONObject().put("choice","local").put("k","todo:"+id).put("rev",10));
            assertTrue(store.recovery().getJSONArray("history").toString().contains("Read twice"));
            assertTrue(store.batch().getJSONArray("changes").getJSONObject(0).getBoolean("deleted"));
            store.resolve(new JSONObject().put("choice","restore").put("k","todo:"+id));
            assertEquals("Read",j.tasks.change(new JSONObject().put("day",day)).getJSONObject(0).getString("label"));
        }
    }
}
