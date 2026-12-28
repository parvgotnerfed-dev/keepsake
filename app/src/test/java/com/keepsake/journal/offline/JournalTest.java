package com.keepsake.journal.offline;

import static org.junit.Assert.*;
import org.junit.Test;
import java.io.*;
import java.time.*;
import java.util.Arrays;

public class JournalTest {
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
