package com.keepsake.journal.offline;

import android.content.*;
import android.net.Uri;
import java.io.*;
import java.time.*;
import java.nio.file.Files;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public class MemoryTest {
    private final Context c=RuntimeEnvironment.getApplication();
    @Test public void anniversaryIsPublicAndFromPreviousYearsOnly()throws Exception{
        try(Journal j=new Journal(c,false)){
            String today=j.clock().getString("today");
            String day=LocalDate.parse(today).minusYears(4).toString();
            QuickEntry.saveNote(j,today,"Today","New",false,0);
            j.db.execSQL("INSERT INTO pages VALUES(?,1,?,NULL,?,NULL,0)",new Object[]{Journal.uuid(),day,new byte[5]});
            QuickEntry.saveNote(j,day,"Removed","",true,0);
            j.delete(j.widgetMilestones(day).getJSONObject(0).getString("id"),false);
            assertFalse(j.hasAnniversary());
            QuickEntry.saveNote(j,day,"Older","Saved",false,0);
            QuickEntry.saveNote(j,day,"Graduation","",true,0);
            assertTrue(j.hasAnniversary());
            assertEquals(2,j.list(new JSONObject().put("anniversary",true)).length());
        }
    }
    @Test public void undoRestoresFilesAndIsSingleUse()throws Exception{
        try(Journal j=new Journal(c,false)){
            String today=j.clock().getString("today");
            QuickEntry.saveNote(j,today,"One","Saved",false,0);
            String id=j.list(new JSONObject()).getJSONObject(0).getString("id");
            String file=Journal.uuid();
            File attachment=new File(j.folder(),file);
            Files.write(attachment.toPath(),new byte[]{1,2,3});
            j.db.execSQL("INSERT INTO files VALUES(?,?)",new Object[]{file,id});
            String token=j.removeWithUndo(id,false);
            assertEquals(0,j.list(new JSONObject()).length());
            assertThrows(IOException.class,()->j.undoDelete("wrong"));
            j.undoDelete(token);
            j.forgetDelete(token);
            assertEquals("Saved",j.open(id,false).getString("plain"));
            assertTrue(attachment.exists());
            assertThrows(IOException.class,()->j.undoDelete(token));
            String second=j.removeWithUndo(id,false);
            j.forgetDelete(second);
            assertFalse(attachment.exists());
            assertThrows(IOException.class,()->j.undoDelete(second));
        }
    }
    @Test public void privateUndoExpiresOnVaultLock()throws Exception{
        try(Journal j=new Journal(c,false)){
            j.unlock("123456");
            JSONObject note=new JSONObject().put("day",j.clock().getString("today"))
                .put("plain","Private").put("tags",new JSONArray()).put("media",new JSONArray());
            String id=j.save(note,true,false,"").getString("id");
            String token=j.removeWithUndo(id,true);
            j.undoDelete(token);
            assertEquals("Private",j.open(id,true).getString("plain"));
            String again=j.removeWithUndo(id,true);
            j.lock();
            assertThrows(IOException.class,()->j.undoDelete(again));
        }
    }
    @Test public void localArchiveCanBeRestoredThroughTheManualPath()throws Exception{
        File dir=c.getCacheDir(),f=new File(dir,"checked.kps");
        try(Journal j=new Journal(c,false)){
            QuickEntry.saveNote(j,j.clock().getString("today"),"A winter day","Snow",false,0);
            Archive archive=new Archive(j,dir);
            archive.backup(f,"winter test words".toCharArray());
            String digest=LocalBackups.digest(new FileInputStream(f));
            assertEquals(digest,LocalBackups.digest(new ByteArrayInputStream(Files.readAllBytes(f.toPath()))));
            assertTrue(LocalBackups.picker().getBooleanExtra(Intent.EXTRA_LOCAL_ONLY,false));
            SharedPreferences settings=c.getSharedPreferences("test-backups",0);
            for(int i=0;i<4;i++)LocalBackups.remember(c.getContentResolver(),settings,Uri.parse("content://test/"+i),digest);
            JSONArray history=new JSONArray(settings.getString("history","[]"));
            assertEquals(3,history.length());
            assertEquals("content://test/1",history.getJSONObject(0).getString("uri"));
            j.db.delete("pages",null,null);
            archive.restore(f,"winter test words".toCharArray());
            assertEquals("A winter day",j.list(new JSONObject()).getJSONObject(0).getString("title"));
        }finally{f.delete();}
    }
}
