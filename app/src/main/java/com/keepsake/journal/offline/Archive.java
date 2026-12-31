package com.keepsake.journal.offline;
import org.json.JSONArray;

import android.database.Cursor;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

/** Keep vault ciphertext intact during backup. Import into a new file generation
 * and switch the active directory in the same transaction as the new pages. */
final class Archive {
    final Journal j;
    final File cache;
    Archive(Journal journal,File temp){j=journal;cache=temp;}
    static void copy(InputStream in,OutputStream out)throws IOException {
        byte[] buf=new byte[65536];int n;
        while((n=in.read(buf))!=-1)out.write(buf,0,n);
    }
    private static void entry(ZipOutputStream zip,String name,byte[] data)throws IOException {
        zip.putNextEntry(new ZipEntry(name));zip.write(data);zip.closeEntry();
    }
    private static void add(ZipOutputStream zip,File f,String name)throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        try(InputStream in=new FileInputStream(f)){copy(in,zip);}
        zip.closeEntry();
    }
    void backup(File dest,char[] pass)throws Exception {
        File tmp=File.createTempFile("journal",".tmp",cache);
        try{
            try(ZipOutputStream zip=new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(tmp)))){
                JSONObject meta=new JSONObject().put("version",2);
                for(String key:new String[]{"prefs","salt","check"})meta.put(key,j.get(key));
                JSONArray removed=new JSONArray();
                try(Cursor c=j.db.rawQuery("SELECT id FROM pages WHERE core=-2 AND hidden=0",null)){
                    while(c.moveToNext())removed.put(c.getString(0));
                }
                meta.put("removedMilestones",removed);
                entry(zip,"settings",meta.toString().getBytes(StandardCharsets.UTF_8));
                try(Cursor c=j.db.rawQuery("SELECT id,hidden,body FROM pages",null)){
                    while(c.moveToNext())entry(zip,(c.getInt(1)==1?"locked/":"page/")+c.getString(0),c.getBlob(2));
                }
                try(Cursor c=j.db.rawQuery("SELECT id,day,label,done,priority FROM tasks ORDER BY rowid",null)){
                    while(c.moveToNext())entry(zip,"task/"+c.getString(0),Tasks.row(c).toString().getBytes(StandardCharsets.UTF_8));
                }
                zip.setLevel(0);
                File dir=j.folder();
                try(Cursor c=j.db.rawQuery("SELECT owner,id FROM files",null)){
                    while(c.moveToNext()){
                        String name="media/"+c.getString(0)+"/"+c.getString(1);
                        add(zip,new File(dir,c.getString(1)),name);
                        File thumb=new File(dir,c.getString(1)+".thumb");
                        if(thumb.isFile())add(zip,thumb,name+".thumb");
                    }
                }
                File wall=new File(dir,"wall.jpg");
                if(wall.isFile())add(zip,wall,"wall.jpg");
                entry(zip,"complete",new byte[0]);
            }
            Seal.archive(tmp,dest,pass,true);
        }finally{tmp.delete();}
    }
    private static byte[] small(InputStream in)throws IOException {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        byte[] buf=new byte[8192];int n;
        while((n=in.read(buf))!=-1){
            if(bytes.size()+n>900000)throw new IOException("Archive record too large.");
            bytes.write(buf,0,n);
        }
        return bytes.toByteArray();
    }
    void restore(File source,char[] pass)throws Exception {
        File tmp=File.createTempFile("restore",".tmp",cache),stage=new File(j.root,Journal.uuid());
        boolean success=false;
        try {
            Seal.archive(source,tmp,pass,false);
            if(!stage.mkdir())throw new IOException("Cannot stage restore.");
            j.lock();j.db.beginTransaction();
            try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(new FileInputStream(tmp)))){
                ZipEntry first=zip.getNextEntry();
                if(first==null||!"settings".equals(first.getName()))throw new IOException("Invalid backup.");
                JSONObject meta=new JSONObject(new String(small(zip),StandardCharsets.UTF_8));
                int version=meta.getInt("version");
                if(version!=1&&version!=2)throw new IOException("Unsupported version.");
                j.db.delete("pages",null,null);j.db.delete("files",null,null);
                j.db.delete("tasks",null,null);
                for(String k:new String[]{"prefs","salt","check"})j.set(k,meta.getString(k));
                j.prefs();j.set("space",stage.getName());
                boolean complete=false;
                Set<String> owners=new HashSet<>();
                ZipEntry item;
                while((item=zip.getNextEntry())!=null){
                    String name=item.getName();
                    if(name.equals("complete")){complete=true;break;}
                    String[] a=name.split("/");
                    if(version==2&&a.length==2&&a[0].equals("task")){
                        JSONObject task=new JSONObject(new String(small(zip),StandardCharsets.UTF_8));
                        if(!a[1].equals(task.getString("id")))throw new IOException("Invalid task record.");
                        j.tasks.insert(a[1],task);
                    }else if(a.length==2&&(a[0].equals("page")||a[0].equals("locked"))){
                        boolean hidden=a[0].equals("locked");
                        byte[] data=small(zip);JSONObject p=hidden?null:j.decode(data,false);
                        if(!owners.add(a[1])||(!hidden&&!a[1].equals(p.getString("id"))))throw new IOException("Invalid page.");
                        j.putPage(a[1],hidden,data,p);
                    }else{
                        String file;
                        if(name.equals("wall.jpg"))file=name;
                        else if(a.length==3&&a[0].equals("media")&&owners.contains(a[1])){
                            boolean thumb=a[2].endsWith(".thumb");
                            String id=Journal.checked(thumb?a[2].substring(0,a[2].length()-6):a[2]);
                            if(!thumb)j.db.execSQL("INSERT INTO files VALUES(?,?)",new Object[]{id,a[1]});
                            file=a[2];
                        }else throw new IOException("Invalid archive path.");
                        try(OutputStream out=new FileOutputStream(new File(stage,file))){copy(zip,out);}
                    }
                }
                if(!complete||zip.getNextEntry()!=null)throw new IOException("Incomplete backup.");
                JSONArray removed=meta.optJSONArray("removedMilestones");
                if(removed!=null)for(int n=0;n<removed.length();n++)
                    j.db.execSQL("UPDATE pages SET core=-2 WHERE hidden=0 AND core=2 AND id=?",new Object[]{removed.getString(n)});
                AiStore.reset(j.db);
                // A manual restore must never broadcast deletes for unrelated cloud entries.
                j.db.delete("sync_log",null,null);SyncStore.seed(j.db);
                j.db.setTransactionSuccessful();
            }finally{j.db.endTransaction();}
            success=true;j.cleanup();
        }finally{if(!success)Journal.remove(stage);tmp.delete();}
    }
}
