package com.keepsake.journal.offline;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;

public class AiPolicyTest {
    @Test public void positiveProjectionNeverSerializesAPage(){
        HashMap<String,Object> p=new HashMap<>();
        for(String k:"html plain body media tags vault mood excerpt voice search hidden salt key pin check wallpaper account".split(" "))p.put(k,"JOURNAL_CANARY");
        p.put("title","Graduated");p.put("day","2026-12-29");p.put("deleted",false);
        p.put("label","Read");p.put("done",true);p.put("value",true);
        assertEquals(new HashSet<>(Arrays.asList("kind","id","day","title","deleted")),AiPolicy.project("milestone","id",p).keySet());
        for(String kind:new String[]{"todo","milestone","setting"})
            assertFalse(AiPolicy.project(kind,"lite",p).toString().contains("JOURNAL_CANARY"));
        for(String kind:new String[]{"journal","vault","mood","page","preferences"})
            assertThrows(IllegalArgumentException.class,()->AiPolicy.project(kind,"id",p));
        assertThrows(IllegalArgumentException.class,()->AiPolicy.project("setting","pin",p));
        p.put("title",Collections.singletonMap("body","JOURNAL_CANARY"));
        assertThrows(IllegalArgumentException.class,()->AiPolicy.project("milestone","id",p));
    }
    @Test public void noLostEdits(){
        assertEquals(AiPolicy.Decision.CONFLICT,AiPolicy.decide(1,2,"a","b","b","c"));
        assertEquals(AiPolicy.Decision.CONFLICT,AiPolicy.decide(1,2,"a","b",null,"deleted"));
        assertEquals(AiPolicy.Decision.ACK,AiPolicy.decide(1,2,"a","edited during request","b","b"));
        assertEquals(AiPolicy.Decision.APPLY,AiPolicy.decide(1,2,"a","a",null,"c"));
        assertEquals(AiPolicy.Decision.IGNORE,AiPolicy.decide(3,2,"a","b",null,"c"));
    }
}
