package com.keepsake.journal.offline;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import org.json.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Accessed only on SyncManager.local. The current rows plus their acknowledged
 * baselines are the offline queue, including after process death. */
final class AiStore {
    private final Journal j;
    private final SQLiteDatabase db;
    AiStore(Journal journal){j=journal;db=j.db;}
    static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS ai_base(k TEXT PRIMARY KEY,v TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS ai_conflict(k TEXT PRIMARY KEY,v TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS ai_history(n INTEGER PRIMARY KEY AUTOINCREMENT,v TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS ai_trash(id TEXT PRIMARY KEY,day TEXT,label TEXT,done INTEGER)");
        Tasks.addPriority(db,"ai_trash");
        try(Cursor c=db.rawQuery("SELECT * FROM ai_trash LIMIT 0",null)){
            if(c.getColumnIndex("removed")>=0)return;
        }
        db.execSQL("ALTER TABLE ai_trash ADD COLUMN removed INTEGER NOT NULL DEFAULT 0");
    }
    static void reset(SQLiteDatabase db){
        db.beginTransaction();
        try{
            db.execSQL("INSERT INTO ai_history(v) SELECT v FROM ai_conflict");
            db.delete("ai_base",null,null);db.delete("ai_conflict",null,null);
            db.execSQL("INSERT OR REPLACE INTO meta VALUES('ai_cursor','0')");
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    static void trashTask(SQLiteDatabase db,String id,String day){
        db.beginTransaction();
        try{
            String where=day==null?"id=?":"id=? AND day=?";
            String[] args=day==null?new String[]{id}:new String[]{id,day};
            db.execSQL("INSERT OR REPLACE INTO ai_trash(id,day,label,done,priority,removed) SELECT id,day,label,done,priority,"+
                    System.currentTimeMillis()+" FROM tasks WHERE "+where,args);
            db.delete("tasks",where,args);
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    private static String key(JSONObject row)throws Exception{return row.getString("kind")+":"+row.getString("id");}
    private static long rev(JSONObject row){return row==null?0:row.optLong("rev");}
    private static String body(JSONObject row)throws Exception{
        if(row==null)return null;
        JSONObject copy=new JSONObject(row.toString());copy.remove("rev");return copy.toString();
    }
    private static JSONObject clean(JSONObject in)throws Exception{
        String kind=in.getString("kind"),id=in.getString("id");
        if(!kind.equals("setting"))Journal.checked(id);
        Map<String,Object> fields=new HashMap<>();
        for(String k:new String[]{"day","label","title","done","priority","deleted","value"})fields.put(k,in.opt(k));
        JSONObject row=new JSONObject(AiPolicy.project(kind,id,fields));
        return row.put("rev",in.optLong("rev",0));
    }
    private Map<String,JSONObject> read(String table)throws Exception{
        Map<String,JSONObject> result=new LinkedHashMap<>();
        try(Cursor c=db.rawQuery("SELECT k,v FROM "+table,null)){
            while(c.moveToNext())result.put(c.getString(0),clean(new JSONObject(c.getString(1))));
        }
        return result;
    }
    private Map<String,JSONObject> snapshot(Map<String,JSONObject> base)throws Exception{
        Map<String,JSONObject> rows=new LinkedHashMap<>();
        try(Cursor c=db.rawQuery(AiPolicy.TASKS,null)){
            while(c.moveToNext()){
                JSONObject t=clean(Tasks.row(c).put("kind","todo").put("deleted",false));
                rows.put(key(t),t);
            }
        }
        try(Cursor c=db.rawQuery(AiPolicy.PUBLIC,null)){
            while(c.moveToNext()){
                JSONObject s=new JSONObject(c.getString(2));
                if(!s.optBoolean("milestone"))throw new IOException("Invalid milestone");
                JSONObject m=clean(new JSONObject().put("kind","milestone").put("id",c.getString(0))
                        .put("day",c.getString(1)).put("title",s.get("title")).put("deleted",false));
                rows.put(key(m),m);
            }
        }
        JSONObject prefs=j.prefs();
        for(String k:AiPolicy.DISPLAY){
            JSONObject s=clean(new JSONObject().put("kind","setting").put("id",k)
                    .put("value",k.equals("lite")?(Object)prefs.optBoolean(k):prefs.optInt(k)));
            rows.put(key(s),s);
        }
        for(Map.Entry<String,JSONObject> e:base.entrySet()){
            String k=e.getKey();
            if(!rows.containsKey(k))rows.put(k,new JSONObject(e.getValue().toString()).put("deleted",true));
        }
        return rows;
    }
    JSONObject batch()throws Exception{
        Map<String,JSONObject> base=read("ai_base"),blocked=read("ai_conflict");
        JSONArray changes=new JSONArray();
        for(Map.Entry<String,JSONObject> e:snapshot(base).entrySet()){
            String k=e.getKey();JSONObject old=base.get(k),row=e.getValue();
            if(blocked.containsKey(k)||Objects.equals(body(old),body(row)))continue;
            changes.put(clean(row).put("rev",rev(old)));
            if(changes.length()==50)break;
        }
        String cursor=j.get("ai_cursor");
        return new JSONObject().put("after",cursor.isEmpty()?0:Long.parseLong(cursor)).put("changes",changes);
    }
    private void save(String table,String k,JSONObject row){
        db.execSQL("INSERT OR REPLACE INTO "+table+" VALUES(?,?)",new Object[]{k,row.toString()});
    }
    private boolean removedHere(JSONObject remote)throws Exception{
        String kind=remote.getString("kind");
        if(kind.equals("setting"))return false;
        String sql=kind.equals("todo")?"SELECT 1 FROM ai_trash WHERE id=?":
            "SELECT 1 FROM pages WHERE id=? AND (core=-2 OR hidden=1)";
        try(Cursor c=db.rawQuery(sql,new String[]{remote.getString("id")})){return c.moveToFirst();}
    }
    boolean merge(JSONObject sent,JSONObject response)throws Exception{
        db.beginTransaction();
        boolean changed=false;
        try{
            Map<String,JSONObject> blocked=read("ai_conflict");
            Map<String,JSONObject> base=read("ai_base"),now=snapshot(base),out=new HashMap<>(),incoming=new LinkedHashMap<>();
            JSONArray changes=sent.getJSONArray("changes"),replies=response.getJSONArray("replies"),items=response.getJSONArray("items");
            if(changes.length()!=replies.length())throw new IOException();
            long cursor=sent.getLong("after");
            for(int i=0;i<changes.length();i++){
                JSONObject local=changes.getJSONObject(i),reply=clean(replies.getJSONObject(i));
                if(!key(local).equals(key(reply)))throw new IOException();
                out.put(key(local),local);incoming.put(key(reply),reply);
            }
            for(int i=0;i<items.length();i++){
                JSONObject row=clean(items.getJSONObject(i));
                if(rev(row)<=cursor)throw new IOException();
                cursor=rev(row);
                if(rev(row)>rev(incoming.get(key(row))))incoming.put(key(row),row);
            }
            for(Map.Entry<String,JSONObject> e:incoming.entrySet()){
                String k=e.getKey();JSONObject remote=e.getValue(),old=base.get(k),local=now.get(k);
                AiPolicy.Decision decision=AiPolicy.decide(rev(old),rev(remote),body(old),body(local),body(out.get(k)),body(remote));
                // A crashed first upload may have committed before this phone recorded its
                // baseline. Never resurrect a subsequent local deletion on the next pull.
                if(old==null&&local==null&&!remote.optBoolean("deleted")&&removedHere(remote))
                    decision=AiPolicy.Decision.CONFLICT;
                if(decision==AiPolicy.Decision.IGNORE)continue;
                if(decision==AiPolicy.Decision.CONFLICT){
                    if(rev(blocked.get(k))<rev(remote)){
                        remember(blocked.get(k));
                        save("ai_conflict",k,remote);changed=true;
                    }
                    continue;
                }
                if(blocked.containsKey(k))remember(blocked.get(k));
                if(decision==AiPolicy.Decision.APPLY){apply(remote);changed=true;}
                save("ai_base",k,remote);
                db.delete("ai_conflict","k=?",new String[]{k});
            }
            j.set("ai_cursor",Long.toString(cursor));
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        return changed;
    }
    private void apply(JSONObject r)throws Exception{
        String id=r.getString("id"),kind=r.getString("kind");
        if(kind.equals("setting")){
            JSONObject prefs=j.prefs().put(id,r.get("value"));
            if(id.equals("skin")&&r.getInt("value")==12)prefs.put("bg",-1);
            j.set("prefs",prefs.toString());return;
        }
        String day=r.getString("day");
        boolean deleted=r.getBoolean("deleted");
        if(kind.equals("todo")){
            if(deleted){
                db.execSQL("INSERT OR REPLACE INTO ai_trash(id,day,label,done,priority,removed) VALUES(?,?,?,?,?,?)",
                        new Object[]{id,day,r.getString("label"),r.getBoolean("done")?1:0,Tasks.priority(r),System.currentTimeMillis()});
                db.delete("tasks","id=?",new String[]{id});
            }else{
                db.delete("tasks","id=?",new String[]{id});j.tasks.insert(id,r);
                db.delete("ai_trash","id=?",new String[]{id});
            }
            return;
        }
        // Only update a public milestone's title/date. Preserve its private body,
        // attachment keys, tags and rich content without opening a media grant.
        JSONObject page=null;
        try(Cursor c=db.rawQuery("SELECT hidden,core,body FROM pages WHERE id=?",new String[]{id})){
            if(c.moveToFirst()){
                if(c.getInt(0)!=0||Math.abs(c.getInt(1))!=2){
                    if(deleted)return;
                    throw new IOException("Local ID is protected");
                }
                page=j.decode(c.getBlob(2),false);
                if(!page.optBoolean("milestone"))throw new IOException();
            }
        }
        if(page==null)page=new JSONObject().put("id",id).put("milestone",true).put("plain","").put("html","")
                .put("created",System.currentTimeMillis()).put("earned",false).put("late",false).put("rate",0)
                .put("tags",new JSONArray()).put("media",new JSONArray()).put("words",0).put("skin",0).put("sound","silent");
        page.put("day",day).put("title",r.getString("title")).put("chapter",r.getString("title"));
        j.putPage(id,false,page.toString().getBytes(StandardCharsets.UTF_8),page);
        if(deleted)db.execSQL("UPDATE pages SET core=-2 WHERE id=?",new Object[]{id});
    }
    JSONObject recovery()throws Exception{
        JSONArray trash=new JSONArray(),conflicts=new JSONArray();
        try(Cursor c=db.rawQuery("SELECT id,day,label,priority,removed FROM ai_trash WHERE id NOT IN (SELECT id FROM tasks) ORDER BY removed DESC,rowid DESC",null)){
            while(c.moveToNext())trash.put(new JSONObject().put("k","todo:"+c.getString(0)).put("day",c.getString(1)).put("label",c.getString(2)).put("priority",c.getString(3)).put("removed",c.getLong(4)));
        }
        try(Cursor c=db.rawQuery("SELECT id,day,summary FROM pages WHERE hidden=0 AND core=-2",null)){
            while(c.moveToNext())trash.put(new JSONObject().put("k","milestone:"+c.getString(0)).put("day",c.getString(1))
                    .put("label",new JSONObject(c.getString(2)).optString("title")));
        }
        Map<String,JSONObject> blocked=read("ai_conflict");
        if(!blocked.isEmpty()){
            Map<String,JSONObject> local=snapshot(read("ai_base"));
            for(String k:blocked.keySet())conflicts.put(new JSONObject().put("k",k).put("local",local.get(k)).put("remote",blocked.get(k)));
        }
        JSONArray history=new JSONArray();
        try(Cursor c=db.rawQuery("SELECT n,v FROM ai_history ORDER BY n DESC",null)){
            while(c.moveToNext())history.put(new JSONObject().put("n",c.getLong(0)).put("row",clean(new JSONObject(c.getString(1)))));
        }
        return new JSONObject().put("trash",trash).put("conflicts",conflicts).put("history",history);
    }
    private void remember(JSONObject row)throws Exception{
        if(row!=null)db.execSQL("INSERT INTO ai_history(v) VALUES(?)",new Object[]{clean(row).toString()});
    }
    void resolve(JSONObject a)throws Exception{
        String k=a.getString("k"),choice=a.getString("choice");
        db.beginTransaction();
        try{
            if(choice.equals("history")){
                try(Cursor c=db.rawQuery("SELECT v FROM ai_history WHERE n=?",new String[]{Long.toString(a.getLong("n"))})){
                    if(!c.moveToFirst())throw new IOException();
                    JSONObject saved=clean(new JSONObject(c.getString(0)));
                    String savedKey=key(saved);
                    if(read("ai_conflict").containsKey(savedKey))throw new IOException("Resolve the conflict first.");
                    remember(snapshot(read("ai_base")).get(savedKey));
                    apply(saved);
                }
            }else if(choice.equals("restore")){
                String id=Journal.checked(k.substring(k.indexOf(':')+1));
                if(k.startsWith("todo:")){
                    db.execSQL("INSERT INTO tasks(id,day,label,done,priority) SELECT id,day,label,done,priority FROM ai_trash WHERE id=?",new Object[]{id});
                    db.delete("ai_trash","id=?",new String[]{id});
                }else if(k.startsWith("milestone:"))
                    db.execSQL("UPDATE pages SET core=2 WHERE core=-2 AND hidden=0 AND id=?",new Object[]{id});
                else throw new IOException();
            }else{
                JSONObject remote=read("ai_conflict").get(k);
                if(remote==null||rev(remote)!=a.getLong("rev"))throw new IOException("Review the latest conflict.");
                if(choice.equals("remote")){
                    remember(snapshot(read("ai_base")).get(k));apply(remote);
                }else if(choice.equals("local"))remember(remote);
                else throw new IOException();
                save("ai_base",k,remote);db.delete("ai_conflict","k=?",new String[]{k});
            }
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
}
