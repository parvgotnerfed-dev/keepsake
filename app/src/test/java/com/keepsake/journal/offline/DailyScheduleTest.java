package com.keepsake.journal.offline;
import java.time.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class DailyScheduleTest {
    @Test public void oncePerDayAtLocalTime(){
        ZonedDateTime now=ZonedDateTime.parse("2026-12-31T20:29:00+05:30[Asia/Kolkata]");
        ZonedDateTime due=DailySchedule.next(now,1230);
        assertEquals(now.plusMinutes(1),due);
        assertEquals(due.plusDays(1),DailySchedule.next(due,1230));
        assertEquals(now.toLocalDate().plusDays(1),DailySchedule.next(now,0).toLocalDate());
        ZonedDateTime dst=ZonedDateTime.parse("2026-03-07T20:30:00-05:00[America/New_York]");
        assertEquals(23,Duration.between(dst,DailySchedule.next(dst,1230)).toHours());
    }
    @Test public void onlySelectedTopicsCanTriggerOrChangeTheMessage(){
        for(int topics=1;topics<=DailySchedule.ALL;topics++){
            for(int missing=0;missing<=DailySchedule.ALL;missing++){
                boolean entry=(missing&DailySchedule.JOURNAL)==0,mark=(missing&DailySchedule.MILESTONE)==0;
                int count=(missing&DailySchedule.TODO)==0?0:1;
                String text=DailySchedule.selectedPrompt(topics,entry,mark,count,count,count,2);
                assertEquals((topics&missing)==0,text==null);
                if(text==null)continue;
                if((topics&DailySchedule.TODO)==0)assertFalse(text.contains("to-do")||text.contains("due"));
                if((topics&DailySchedule.MILESTONE)==0)assertFalse(text.contains("milestone")||text.contains("wins"));
                if((topics&DailySchedule.JOURNAL)==0)assertFalse(text.contains("journal")||text.contains("about your day")||text.contains("page"));
            }
        }
    }
    @Test public void noPressureAfterCompletion(){
        assertTrue(DailySchedule.prompt(false,false,0,0,1,1).contains("1 due tomorrow"));
        assertTrue(DailySchedule.prompt(false,false,0,2,0,1).contains("2 due today"));
        assertTrue(DailySchedule.prompt(true,true,3,0,0,1).contains("3 still open"));
        assertNull(DailySchedule.prompt(true,true,0,0,0,1));
        assertTrue(DailySchedule.prompt(true,true,1,1,1,2).contains("to-dos"));
        assertTrue(DailySchedule.prompt(true,false,0,0,0,3).contains("milestone"));
        assertTrue(DailySchedule.prompt(false,true,0,0,0,4).contains("journal"));
        assertNotEquals(DailySchedule.prompt(false,false,0,0,0,5),DailySchedule.prompt(false,false,0,0,0,6));
    }
}
