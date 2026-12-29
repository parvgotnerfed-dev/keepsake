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
        for(int i=0;i<12;i++){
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
        }
    }
}
