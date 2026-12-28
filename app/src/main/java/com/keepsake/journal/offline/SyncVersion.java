package com.keepsake.journal.offline;

import java.io.IOException;
import java.util.*;

/** One immutable Drive object per revision. A missing object is never a delete. */
final class SyncVersion implements Comparable<SyncVersion> {
    final String key, nonce, file;
    final long revision, time;
    final boolean deleted;
    SyncVersion(String key,long revision,long time,String nonce,boolean deleted,String file){
        this.key=key;this.revision=revision;this.time=time;this.nonce=nonce;this.deleted=deleted;this.file=file;
    }
    String name(){return "ks21_"+key+"_"+revision+"_"+time+"_"+nonce+"_"+(deleted?"d":"a");}
    static SyncVersion parse(String name,String file)throws IOException {
        String[] p=name.split("_",-1);
        if(p.length!=6||!p[0].equals("ks21")||!p[1].matches("prefs|vault|[pt][a-f0-9]{8}(-[a-f0-9]{4}){3}-[a-f0-9]{12}")
                ||!p[2].matches("[0-9]{1,16}")||!p[3].matches("[0-9]{1,16}")||!p[4].matches("[0-9a-f]{32}")||!p[5].matches("[ad]"))
            throw new IOException("Unsupported sync record.");
        return new SyncVersion(p[1],Long.parseLong(p[2]),Long.parseLong(p[3]),p[4],p[5].equals("d"),file);
    }
    public int compareTo(SyncVersion b){
        int c=Long.compare(revision,b.revision);
        if(c==0)c=Boolean.compare(deleted,b.deleted);
        if(c==0)c=Long.compare(time,b.time);
        return c==0?nonce.compareTo(b.nonce):c;
    }
    static Map<String,SyncVersion> newest(Collection<SyncVersion> records){
        Map<String,SyncVersion> map=new LinkedHashMap<>();
        for(SyncVersion v:records)map.merge(v.key,v,(a,b)->{
            int cmp=a.compareTo(b);
            if(cmp==0)cmp=a.file.compareTo(b.file);
            return cmp>0?a:b;
        });
        return map;
    }
    // Existing pre-sync rows have revision 0. Prefer the cloud copy of the same
    // legacy ID on first contact, including when importing a manual archive.
    static int direction(SyncVersion disk,SyncVersion cloud){
        if(disk==null)return cloud==null?0:-1;
        if(cloud==null)return 1;
        if(disk.revision==0&&!disk.nonce.equals(cloud.nonce))return -1;
        return disk.compareTo(cloud);
    }
    static Set<String> order(Map<String,SyncVersion> disk,Map<String,SyncVersion> cloud){
        Set<String> order=new LinkedHashSet<>();
        order.add("vault");order.add("prefs");order.addAll(cloud.keySet());order.addAll(disk.keySet());
        SyncVersion remote=cloud.get("vault"),mine=disk.get("vault");
        SyncVersion pin=direction(mine,remote)>0?mine:remote;
        if(pin!=null&&pin.deleted){order.remove("vault");order.add("vault");}
        return order;
    }
    static List<SyncVersion> obsolete(List<SyncVersion> records,Map<String,SyncVersion> winners){
        List<SyncVersion> old=new ArrayList<>();
        for(SyncVersion v:records){
            SyncVersion best=winners.get(v.key);
            if(best!=null && v!=best && v.compareTo(best)<=0)old.add(v);
        }
        return old;
    }
}
