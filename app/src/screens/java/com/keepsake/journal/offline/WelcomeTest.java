package com.keepsake.journal.offline;

import android.content.Context;
import java.time.LocalDate;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=34)
public class WelcomeTest {
    @Test public void activeDaysCooldownAndOptOut(){
        Context c=RuntimeEnvironment.getApplication();
        LocalDate start=LocalDate.of(2026,12,31);
        assertEquals("privacy",Welcome.visit(c,true,start));
        for(int i=0;i<20;i++)assertEquals("",Welcome.visit(c,true,start));
        for(int i=1;i<6;i++)assertEquals("",Welcome.visit(c,true,start.plusDays(i)));
        LocalDate first=start.plusDays(6);
        assertEquals("",Welcome.visit(c,false,first));
        assertEquals("support",Welcome.visit(c,true,first));
        for(int i=0;i<60;i++)assertEquals("",Welcome.visit(c,true,first.plusDays(i)));
        assertEquals("support",Welcome.visit(c,true,first.plusDays(60)));
        // Elapsed time alone is insufficient after a long absence.
        for(int i=0;i<6;i++)assertEquals("",Welcome.visit(c,true,first.plusDays(200+i)));
        assertEquals("support",Welcome.visit(c,true,first.plusDays(206)));
        Welcome.stop(c);
        for(int i=0;i<10;i++)assertEquals("",Welcome.visit(c,true,first.plusDays(400+i)));
    }
}
