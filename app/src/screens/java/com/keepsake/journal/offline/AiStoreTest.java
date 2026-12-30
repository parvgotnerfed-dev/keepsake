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
