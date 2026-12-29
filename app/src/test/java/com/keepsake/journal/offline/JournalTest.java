package com.keepsake.journal.offline;

import static org.junit.Assert.*;
import org.junit.Test;
import java.io.*;
import java.time.*;
import java.util.Arrays;

public class JournalTest {
    @Test public void taskPaging(){
        assertEquals(1,WidgetPage.capacity(80));
        assertEquals(3,WidgetPage.capacity(175));
        assertEquals(8,WidgetPage.capacity(800));
        assertEquals(3,WidgetPage.start(7,3,0,true));
        assertEquals(6,WidgetPage.start(7,3,3,true));
        assertEquals(0,WidgetPage.start(7,3,6,true));
        assertEquals(0,WidgetPage.start(4,3,6,false));
        assertEquals(0,WidgetPage.start(0,1,0,true));
        assertEquals(4,WidgetPage.start(7,4,6,false));
    }
    @Test public void pinDelays(){
        for(int i=0;i<5;i++)assertEquals(0,PinDelay.millis(i));
        assertEquals(60000,PinDelay.millis(5));
        assertEquals(120000,PinDelay.millis(6));
        assertEquals(240000,PinDelay.millis(7));
        assertEquals(86400000,PinDelay.millis(16));
        assertEquals(86400000,PinDelay.millis(10000));
        assertEquals(53000,PinDelay.remaining(-5000,53000,true));
        assertEquals(0,PinDelay.remaining(60000,-1,true));
        assertEquals(35000,PinDelay.remaining(35000,54000,false));
    }
    @Test public void dayBoundaries(){
        LocalDateTime t=LocalDateTime.of(2027,1,1,2,30);
        assertEquals(LocalDate.of(2026,12,31),Days.logical(t,300));
        assertEquals(t.toLocalDate(),Days.logical(t,0));
        assertEquals(t.toLocalDate(),Days.logical(t.withHour(5).withMinute(0),300));
        assertFalse(Days.counts(LocalDate.of(2026,12,29),t,300));
        assertTrue(Days.counts(LocalDate.of(2026,12,31),t,300));
        assertEquals(LocalDate.of(2024,2,29),Days.logical(LocalDateTime.of(2024,3,1,0,1),5));
    }
    @Test public void recordsRoundTrip()throws Exception {
        byte[] key=Seal.random(32);
        for(int size:new int[]{0,1,65535,65536,65537,300000}){
            byte[] payload=Seal.random(size),record=Seal.transform(payload,key,true);
            assertArrayEquals(payload,Seal.transform(record,key,false));
            assertThrows(IOException.class,()->Seal.transform(record,Seal.random(32),false));
            assertThrows(IOException.class,()->Seal.transform(Arrays.copyOf(record,record.length-1),key,false));
            assertThrows(IOException.class,()->Seal.transform(Arrays.copyOf(record,record.length+1),key,false));
            record[record.length/2]^=1;
            assertThrows(IOException.class,()->Seal.transform(record,key,false));
        }
    }
    @Test public void archiveRoundTrip()throws Exception {
        File source=File.createTempFile("journal",".input"),encrypted=File.createTempFile("journal",".kps"),output=File.createTempFile("journal",".output");
        try{
            java.nio.file.Files.write(source.toPath(),Seal.random(300000));
            Seal.archive(source,encrypted,"correct test words".toCharArray(),true);
            assertThrows(IOException.class,()->Seal.archive(encrypted,output,"wrong words here".toCharArray(),false));
            Seal.archive(encrypted,output,"correct test words".toCharArray(),false);
            assertArrayEquals(java.nio.file.Files.readAllBytes(source.toPath()),java.nio.file.Files.readAllBytes(output.toPath()));
        }finally{source.delete();encrypted.delete();output.delete();}
    }
}
