package com.keepsake.journal.offline;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

/** Only accessed on the same serial executor as local journal writes. */
final class SyncStore {
    final Journal j;
    final SQLiteDatabase db;
    SyncStore(Journal journal){j=journal;db=j.db;}

    // Triggers commit the revision (including deletion markers) alongside local edits.
    static void install(SQLiteDatabase db){
        db.beginTransaction();
        try{
            db.execSQL("CREATE TABLE IF NOT EXISTS sync_log(k TEXT PRIMARY KEY,rev INTEGER,tm INTEGER,nonce TEXT,gone INTEGER)");
            for(String table:new String[]{"pages","tasks"}){
                String prefix=table.substring(0,1);
                for(String event:new String[]{"INSERT","UPDATE","DELETE"}){
                    boolean gone=event.equals("DELETE");
                    String key="'"+prefix+"'||"+(gone?"OLD":"NEW")+".id";
                    trigger(db,table,event,key,"",gone?"1":"0");
                }
            }
            trigger(db,"meta","INSERT","CASE NEW.k WHEN 'salt' THEN 'vault' ELSE 'prefs' END",
                    " WHEN NEW.k IN ('salt','prefs')","CASE WHEN NEW.v='' THEN 1 ELSE 0 END");
            seed(db);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    static void seed(SQLiteDatabase db){
        for(String t:new String[]{"pages","tasks"})
            db.execSQL("INSERT OR IGNORE INTO sync_log SELECT '"+t.charAt(0)+"'||id,0,0,lower(hex(randomblob(16))),0 FROM "+t);
        db.execSQL("INSERT OR IGNORE INTO sync_log SELECT CASE k WHEN 'salt' THEN 'vault' ELSE 'prefs' END,0,0,lower(hex(randomblob(16))),0 FROM meta WHERE k IN ('salt','prefs') AND v<>''");
    }
    private static void trigger(SQLiteDatabase db,String table,String event,String key,String when,String gone){
        db.execSQL("CREATE TRIGGER IF NOT EXISTS ks_"+table+"_"+event+" AFTER "+event+" ON "+table+when+
                " BEGIN INSERT OR REPLACE INTO sync_log VALUES("+key+",coalesce((SELECT rev FROM sync_log WHERE k="+key+"),0)+1,"+
                "CAST((julianday('now')-2440587.5)*86400000 AS INTEGER),lower(hex(randomblob(16))),"+gone+"); END");
    }
    Map<String,SyncVersion> local(){
        Map<String,SyncVersion> out=new LinkedHashMap<>();
        try(Cursor c=db.rawQuery("SELECT k,rev,tm,nonce,gone FROM sync_log ORDER BY rowid",null)){
            while(c.moveToNext()){
                String key=c.getString(0);
                out.put(key,new SyncVersion(key,c.getLong(1),c.getLong(2),c.getString(3),c.getInt(4)!=0,""));
            }
        }
        return out;
    }
    void check(String key,SyncVersion expected)throws IOException {
        try(Cursor c=db.rawQuery("SELECT nonce FROM sync_log WHERE k=?",new String[]{key})){
            if(c.moveToFirst()?expected==null||!expected.nonce.equals(c.getString(0)):expected!=null)
                throw new SyncManager.Retry();
        }
    }
    private static void write(ZipOutputStream z,String name,byte[] bytes)throws IOException {
        z.putNextEntry(new ZipEntry(name));z.write(bytes);z.closeEntry();
    }
    private static void write(ZipOutputStream z,String name,File file)throws IOException {
        z.putNextEntry(new ZipEntry(name));
        try(InputStream in=new FileInputStream(file)){Archive.copy(in,z);}
        z.closeEntry();
    }
    void pack(SyncVersion v,File dest)throws Exception {
        check(v.key,v);
        try(ZipOutputStream z=new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(dest)))){
            JSONObject h=new JSONObject().put("name",v.name());
            byte[] body=null;
            String key=v.key,id=key.substring(1);
            List<String> files=new ArrayList<>();
            File dir=j.folder();
            if(!v.deleted){
                if(key.equals("vault")){
                    h.put("salt",j.get("salt")).put("check",j.get("check"));
                }else if(key.equals("prefs")){
                    h.put("prefs",j.prefs());
                    if(new File(dir,"wall.jpg").isFile())files.add("wall.jpg");
                }else if(key.startsWith("t")){
                    try(Cursor c=db.rawQuery("SELECT id,day,label,done,priority FROM tasks WHERE id=?",new String[]{id})){
                        if(!c.moveToFirst())throw new IOException();
                        h.put("task",Tasks.row(c));
                    }
                }else{
                    try(Cursor c=db.rawQuery("SELECT hidden,body,core FROM pages WHERE id=?",new String[]{id})){
                        if(!c.moveToFirst())throw new IOException();
                        h.put("hidden",c.getInt(0)==1).put("trashed",c.getInt(2)==-2);body=c.getBlob(1);
                        if(c.getInt(0)==1)h.put("salt",j.get("salt"));
                    }
                    try(Cursor c=db.rawQuery("SELECT id FROM files WHERE owner=?",new String[]{id})){
                        while(c.moveToNext()){
                            String mid=Journal.checked(c.getString(0));files.add(mid);
                            if(new File(dir,mid+".thumb").isFile())files.add(mid+".thumb");
                        }
                    }
                }
            }
            write(z,"info",h.toString().getBytes(StandardCharsets.UTF_8));
            if(body!=null)write(z,"body",body);
            z.setLevel(0);
            for(String name:files)write(z,name,new File(dir,name));
            write(z,"end",new byte[0]);
        }
    }
    private static byte[] read(ZipInputStream z,String name)throws IOException {
        ZipEntry item=z.getNextEntry();
        if(item==null||!item.getName().equals(name))throw new IOException("Incomplete sync record.");
        ByteArrayOutputStream buf=new ByteArrayOutputStream();
        byte[] chunk=new byte[8192];int n;
        while((n=z.read(chunk))!=-1){
            if(buf.size()+n>900000)throw new IOException("Oversize record.");
            buf.write(chunk,0,n);
        }
        return buf.toByteArray();
    }
    static final class Incoming {
        final JSONObject h;
        final byte[] body;
        final Map<String,File> media=new LinkedHashMap<>();
        Incoming(SyncVersion v,File src,File stage)throws Exception {
            try(ZipInputStream z=new ZipInputStream(new BufferedInputStream(new FileInputStream(src)))){
                h=new JSONObject(new String(read(z,"info"),StandardCharsets.UTF_8));
                if(!h.getString("name").equals(v.name()))throw new IOException("Wrong record.");
                boolean page=v.key.length()==37&&v.key.startsWith("p");
                body=page&&!v.deleted?read(z,"body"):null;
                ZipEntry entry;
                while((entry=z.getNextEntry())!=null){
                    String name=entry.getName();
                    if(name.equals("end")){
                        if(z.read()!=-1||z.getNextEntry()!=null)throw new IOException();
                        return;
                    }
                    if(v.deleted||media.containsKey(name))throw new IOException();
                    if(page)Journal.checked(name.endsWith(".thumb")?name.substring(0,name.length()-6):name);
                    else if(!v.key.equals("prefs")||!name.equals("wall.jpg"))throw new IOException();
                    File f=new File(stage,name);
                    try(OutputStream out=new FileOutputStream(f)){Archive.copy(z,out);}
                    media.put(name,f);
                }
                throw new IOException("Incomplete sync record.");
            }
        }
    }
    boolean hasPrivatePages(){
        try(Cursor c=db.rawQuery("SELECT 1 FROM pages WHERE hidden=1 LIMIT 1",null)){return c.moveToFirst();}
    }
    void apply(SyncVersion v,SyncVersion expected,Incoming in)throws Exception {
        check(v.key,expected);
        String key=v.key,id=key.substring(1);
        File dir=j.folder();
        Set<String> removed=new HashSet<>();
        db.beginTransaction();
        try{
            if(key.equals("vault")){
                String salt=v.deleted?"":in.h.getString("salt");
                if(!j.get("salt").equals(salt)&&hasPrivatePages())throw new SyncManager.VaultConflict();
                j.lock();j.set("check",v.deleted?"":in.h.getString("check"));j.set("salt",salt);
            }else if(key.equals("prefs")){
                j.set("prefs",v.deleted?"":in.h.getJSONObject("prefs").toString());
            }else if(key.startsWith("t")){
                if(v.deleted)AiStore.trashTask(db,id,null);
                else{
                    db.delete("tasks","id=?",new String[]{id});
                    j.tasks.insert(id,in.h.getJSONObject("task"));
                    db.delete("ai_trash","id=?",new String[]{id});
                }
            }else{
                try(Cursor c=db.rawQuery("SELECT id FROM files WHERE owner=?",new String[]{id})){
                    while(c.moveToNext())removed.add(Journal.checked(c.getString(0)));
                }
                db.delete("files","owner=?",new String[]{id});
                if(v.deleted)db.delete("pages","id=?",new String[]{id});
                else{
                    boolean hidden=in.h.getBoolean("hidden");
                    if(hidden&&(j.get("salt").isEmpty()||!j.get("salt").equals(in.h.getString("salt"))))
                        throw new SyncManager.VaultConflict();
                    JSONObject page=hidden?null:j.decode(in.body,false);
                    if(!hidden&&!id.equals(page.getString("id")))throw new IOException();
                    j.putPage(id,hidden,in.body,page);
                    if(in.h.optBoolean("trashed"))db.execSQL("UPDATE pages SET core=-2 WHERE hidden=0 AND core=2 AND id=?",new Object[]{id});
                    for(String mid:in.media.keySet())if(!mid.endsWith(".thumb")){
                        db.execSQL("INSERT INTO files VALUES(?,?)",new Object[]{mid,id});
                        removed.remove(mid);
                    }
                }
            }
            for(Map.Entry<String,File> f:in.media.entrySet()){
                File target=new File(dir,f.getKey());
                if(!f.getValue().renameTo(target))throw new IOException("Check device storage.");
            }
            db.execSQL("INSERT OR REPLACE INTO sync_log VALUES(?,?,?,?,?)",
                    new Object[]{key,v.revision,v.time,v.nonce,v.deleted?1:0});
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        for(String mid:removed){new File(dir,mid).delete();new File(dir,mid+".thumb").delete();}
    }
}
