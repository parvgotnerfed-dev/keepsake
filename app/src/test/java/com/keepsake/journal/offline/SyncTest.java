package com.keepsake.journal.offline;

import org.junit.Test;
import static org.junit.Assert.*;
import java.util.*;
import java.io.IOException;

public class SyncTest {
    private static final String PAGE="p"+UUID.randomUUID(),TASK="t"+UUID.randomUUID();
    private SyncVersion record(String key,int rev,long time,boolean deleted){
        return new SyncVersion(key,rev,time,UUID.randomUUID().toString().replace("-",""),deleted,UUID.randomUUID().toString());
    }
    private final List<SyncVersion> cloud=new ArrayList<>();
    private final Map<String,SyncVersion> phoneA=new HashMap<>(),phoneB=new HashMap<>();
    private void sync(Map<String,SyncVersion> disk)throws Exception {
        Map<String,SyncVersion> visible=SyncVersion.newest(cloud);
        for(String key:SyncVersion.order(disk,visible)){
            SyncVersion a=disk.get(key),b=visible.get(key);
            int cmp=SyncVersion.direction(a,b);
            if(cmp>0){
                SyncVersion sent=SyncVersion.parse(a.name(),UUID.randomUUID().toString());
                cloud.add(sent);visible.put(key,sent);
            }else if(cmp<0)disk.put(key,b);
        }
        cloud.removeAll(SyncVersion.obsolete(cloud,visible));
    }
    @Test public void newPhoneThenSeparateOfflineEditsAndDeletion()throws Exception {
        phoneA.put(PAGE,record(PAGE,0,0,false));
        sync(phoneA);sync(phoneB);
        assertEquals(phoneA.get(PAGE).name(),phoneB.get(PAGE).name());
        phoneA.put(PAGE,record(PAGE,1,20,false));
        phoneB.put(TASK,record(TASK,1,15,false));
        sync(phoneB);sync(phoneA);sync(phoneB);
        assertEquals(2,cloud.size());
        assertEquals(phoneA.get(PAGE).name(),phoneB.get(PAGE).name());
        assertEquals(phoneA.get(TASK).name(),phoneB.get(TASK).name());
        phoneB.put(PAGE,record(PAGE,2,4,true));sync(phoneB);sync(phoneA);
        assertTrue(phoneA.get(PAGE).deleted);
        sync(new HashMap<>());
        assertEquals(2,cloud.size());
    }
    @Test public void simultaneousUploadsConvergeIndependentOfOrder()throws Exception {
        SyncVersion a=record(PAGE,3,100,false),b=record(PAGE,3,101,false);
        cloud.add(a);cloud.add(b);phoneA.put(PAGE,a);phoneB.put(PAGE,b);
        Collections.reverse(cloud);sync(phoneA);sync(phoneB);
        assertEquals(b.name(),phoneA.get(PAGE).name());assertEquals(1,cloud.size());
        assertTrue(SyncVersion.direction(a,record(PAGE,3,2,true))<0);
        assertTrue(SyncVersion.direction(record(PAGE,4,1,false),a)>0);
    }
    @Test public void duplicateRetryKeepsSameFileOnAllDevices()throws Exception {
        SyncVersion a=record(TASK,1,2,false);
        cloud.add(a);cloud.add(SyncVersion.parse(a.name(),"retry"));
        String winner=SyncVersion.newest(cloud).get(TASK).file;
        Collections.reverse(cloud);sync(phoneB);assertEquals(winner,cloud.get(0).file);
        assertEquals(1,cloud.size());
    }
    @Test public void pinBeforePrivatePagesAndRemovalLast()throws Exception {
        phoneA.put(PAGE,record(PAGE,1,2,false));phoneA.put("vault",record("vault",1,1,false));
        sync(phoneA);assertEquals("vault",cloud.get(0).key);
        phoneA.put("vault",record("vault",2,3,true));
        List<String> order=new ArrayList<>(SyncVersion.order(phoneA,SyncVersion.newest(cloud)));
        assertEquals("vault",order.get(order.size()-1));
    }
    @Test public void rejectUnrelatedFilesAndMalformedKeys(){
        assertThrows(IOException.class,()->SyncVersion.parse("KeepSake-v1.kps","id"));
        assertThrows(IOException.class,()->SyncVersion.parse(record("../file",1,2,false).name(),"id"));
    }
}
