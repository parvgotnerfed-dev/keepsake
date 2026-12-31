package com.keepsake.journal.offline;

import android.content.*;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/** Journal operations run in order on a worker. Only preview reads are concurrent. */
final class Journal implements Closeable {
    final SQLiteDatabase db;
    final Tasks tasks;
    final File root;
    final Map<String,JSONObject> grants=new ConcurrentHashMap<>();
    private byte[] vault;
    private final SharedPreferences throttle;
    private final ContentResolver resolver;

    Journal(Context c) throws Exception {this(c,true);}
    Journal(Context c,boolean tidy) throws Exception {
        root=c.getFilesDir();resolver=c.getContentResolver();
        throttle=c.getSharedPreferences("attempts",0);
        db=c.openOrCreateDatabase("journal",0,null);
        try(Cursor r=db.rawQuery("PRAGMA secure_delete=ON",null)){r.moveToFirst();}
        db.execSQL("CREATE TABLE IF NOT EXISTS meta(k TEXT PRIMARY KEY,v TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS pages(id TEXT PRIMARY KEY,hidden INTEGER,day TEXT,summary TEXT,body BLOB,search TEXT,core INTEGER)");
        db.execSQL("CREATE INDEX IF NOT EXISTS feed ON pages(hidden,day DESC,id)");
        db.execSQL("CREATE TABLE IF NOT EXISTS files(id TEXT PRIMARY KEY,owner TEXT)");
        tasks=new Tasks(db);
        AiStore.install(db);
        if(get("space").isEmpty())set("space",uuid());
        SyncStore.install(db);
        if(tidy)cleanup();
    }
    static String uuid(){return UUID.randomUUID().toString();}
    static String checked(String id)throws IOException {
        if(!id.matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}"))throw new IOException("Invalid file ID.");
        return id;
    }
    String get(String k){
        try(Cursor c=db.rawQuery("SELECT v FROM meta WHERE k=?",new String[]{k})){
            return c.moveToFirst()?c.getString(0):"";
        }
    }
    void set(String k,String v){db.execSQL("INSERT OR REPLACE INTO meta VALUES(?,?)",new Object[]{k,v});}
    JSONObject prefs()throws JSONException {String s=get("prefs");return s.isEmpty()?new JSONObject():new JSONObject(s);}
    JSONObject clock()throws Exception {
        LocalDateTime now=LocalDateTime.now();
        LocalDate day=Days.logical(now,prefs().optInt("cut"));
        return new JSONObject().put("today",day.toString()).put("late",!now.toLocalDate().equals(day)).put("pin",!get("salt").isEmpty());
    }
    File folder()throws IOException {
        File dir=new File(root,checked(get("space")));
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Storage unavailable.");
        return dir;
    }
    static void remove(File f){
        File[] files=f.listFiles();
        if(files!=null)for(File child:files)remove(child);
        f.delete();
    }
    void cleanup()throws Exception {
        File dir=folder();
        File[] siblings=root.listFiles();
        if(siblings!=null)for(File old:siblings)
            if(old.getName().matches("[a-f0-9-]{36}")&&!old.equals(dir))remove(old);
        Set<String> ids=new HashSet<>();
        try(Cursor c=db.rawQuery("SELECT id FROM files",null)){while(c.moveToNext())ids.add(c.getString(0));}
        File[] files=dir.listFiles();
        if(files!=null)for(File f:files)
            if(!f.getName().equals("wall.jpg")&&!ids.contains(f.getName().split("[.]")[0]))remove(f);
    }
    static String b64(byte[] bytes){return Base64.getEncoder().encodeToString(bytes);}
    static byte[] bytes(String b){return Base64.getDecoder().decode(b);}
    void lock(){
        if(undo!=null&&undo.hidden)forgetDelete(undo.token);
        grants.clear();
        if(vault!=null)Arrays.fill(vault,(byte)0);
        vault=null;
    }
    void backgroundLock(){if(vault!=null)lock();}
    private byte[] vaultKey()throws IOException {
        if(vault==null)throw new IOException("Unlock your vault first.");
        return vault;
    }
    void unlock(String pin)throws Exception {
        long now=System.currentTimeMillis();
        int boot=android.provider.Settings.Global.getInt(resolver,android.provider.Settings.Global.BOOT_COUNT,-1);
        long remaining=PinDelay.remaining(throttle.getLong("until",0)-now,
                throttle.getLong("elapsed",0)-android.os.SystemClock.elapsedRealtime(),
                boot>=0&&boot==throttle.getInt("boot",-1));
        if(remaining>0)throw new IOException(PinDelay.message(remaining));
        if(!pin.matches("[0-9]{6,16}"))throw new IOException("Use 6 to 16 digits.");
        boolean create=get("salt").isEmpty();
        byte[] salt=create?Seal.random(16):bytes(get("salt"));
        byte[] key=Seal.derive(pin.toCharArray(),salt);
        if(create){
            db.beginTransaction();
            try {
                set("check",b64(Seal.transform(Seal.random(32),key,true)));
                set("salt",b64(salt));
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
        }else{
            try{Seal.transform(bytes(get("check")),key,false);}
            catch(IOException ex){
                Arrays.fill(key,(byte)0);
                int n=throttle.getInt("wrong",0)+1;
                long delay=PinDelay.millis(n);
                throttle.edit().putInt("wrong",n).putInt("boot",boot)
                        .putLong("elapsed",android.os.SystemClock.elapsedRealtime()+delay)
                        .putLong("until",System.currentTimeMillis()+delay).commit();
                if(delay>0)throw new IOException(PinDelay.message(delay));
                throw new IOException("That PIN didn’t match.");
            }
        }
        throttle.edit().clear().commit();
        if(vault!=null)Arrays.fill(vault,(byte)0);
        vault=key;
    }
    // A session unlock grants reading and editing, never permission to remove protection.
    private void reauthenticate(String pin)throws Exception {
        if(get("salt").isEmpty())throw new IOException("No vault PIN is configured.");
        unlock(pin);
    }
    void removeEmptyPin(String pin)throws Exception {
        reauthenticate(pin);
        try {
            try(Cursor c=db.rawQuery("SELECT 1 FROM pages WHERE hidden=1 LIMIT 1",null)){
                if(c.moveToFirst())throw new IOException("Move private pages to the journal before removing the vault PIN.");
            }
            db.beginTransaction();
            try{set("salt","");set("check","");db.setTransactionSuccessful();}
            finally{db.endTransaction();}
        }finally{lock();}
    }
    // A mood-only row has no journal text, earns no streak and is absorbed by the first daily page.
    // core is -1 for these rows, 0 for daily entries, 1 for legacy chapters and 2 for milestones.
    JSONObject mood(JSONObject request)throws Exception {
        String date=request.getString("day");
        LocalDate day=LocalDate.parse(date);
        if(day.isAfter(Days.logical(LocalDateTime.now(),prefs().optInt("cut"))))throw new IOException("Choose today or a past day.");
        JSONObject p=null;
        try(Cursor c=db.rawQuery("SELECT body FROM pages WHERE hidden=0 AND day=? AND core IN (-1,0,1) ORDER BY rowid DESC LIMIT 1",new String[]{date})){
            if(c.moveToFirst())p=decode(c.getBlob(0),false);
        }
        if(p==null)p=new JSONObject().put("day",date).put("id",uuid()).put("rate",0)
                .put("tags",new JSONArray()).put("media",new JSONArray()).put("moodOnly",true)
                .put("words",0).put("earned",false);
        if(request.has("rate")||request.has("tags")){
            if(request.has("rate")){
                int rate=request.getInt("rate");
                if(rate<0||rate>5)throw new IOException("Choose a valid rating.");
                p.put("rate",rate);
            }
            if(request.has("tags")){
                JSONArray tags=request.getJSONArray("tags");
                if(tags.toString().length()>2000)throw new IOException("Shorten these mood tags.");
                p.put("tags",tags);
            }
            if(p.optBoolean("moodOnly")&&p.optInt("rate")==0&&p.getJSONArray("tags").length()==0)
                db.delete("pages","id=? AND hidden=0 AND core=-1",new String[]{p.getString("id")});
            else{
                byte[] data=p.toString().getBytes(StandardCharsets.UTF_8);
                if(data.length>850000)throw new IOException("This page is full.");
                putPage(p.getString("id"),false,data,p);
            }
        }
        JSONObject result=new JSONObject().put("rate",p.optInt("rate")).put("tags",p.getJSONArray("tags"));
        if(!p.optBoolean("moodOnly"))result.put("pageId",p.getString("id")).put("summary",summary(p));
        return result;
    }
    JSONObject summary(JSONObject p)throws JSONException {
        JSONObject s=new JSONObject();
        for(String k:"id day title rate tags skin sound words chapter cover earned late created favorite milestone moodOnly".split(" "))
            if(p.has(k))s.put(k,p.get(k));
        String text=p.optString("plain").trim();
        s.put("excerpt",text.substring(0,Math.min(160,text.length())));
        JSONArray media=p.getJSONArray("media");s.put("count",media.length());
        for(int i=0;i<media.length();i++){
            JSONObject m=media.getJSONObject(i);
            if(m.optString("type").equals("image")){
                s.put("photo",s.optString("favorite").isEmpty()?m.getString("id"):s.getString("favorite"));break;
            }
        }
        return s;
    }
    JSONObject decode(byte[] data,boolean hidden)throws Exception {
        return new JSONObject(new String(hidden?Seal.transform(data,vaultKey(),false):data,StandardCharsets.UTF_8));
    }
    // The renderer receives an opaque ID only. Keys stay in the native layer.
    void grant(JSONObject p)throws JSONException {
        JSONArray a=p.getJSONArray("media");
        for(int i=0;i<a.length();i++){
            JSONObject m=a.getJSONObject(i);
            grants.put(m.getString("id"),new JSONObject(m.toString()));m.remove("key");
        }
    }
    JSONObject open(String id,boolean hidden)throws Exception {
        try(Cursor c=db.rawQuery("SELECT body FROM pages WHERE core<>-2 AND id=? AND hidden=?",new String[]{id,hidden?"1":"0"})){
            if(!c.moveToFirst())throw new IOException("Page unavailable.");
            JSONObject p=decode(c.getBlob(0),hidden);grant(p);return p;
        }
    }
    // Return only public milestone IDs and titles, without excerpts or attachments.
    JSONArray widgetMilestones(String day)throws Exception {
        JSONArray out=new JSONArray();
        try(Cursor c=db.rawQuery("SELECT id,summary FROM pages WHERE hidden=0 AND day=? AND core=2 ORDER BY rowid DESC",new String[]{day})){
            while(c.moveToNext()){
                JSONObject info=new JSONObject(c.getString(1));
                out.put(new JSONObject().put("id",c.getString(0)).put("title",info.optString("title")));
            }
        }
        return out;
    }
    JSONObject widgetPage(String day,String id)throws Exception {
        JSONObject page=open(checked(id),false);
        if(!page.optBoolean("milestone")||!day.equals(page.optString("day")))
            throw new IOException("This milestone is no longer on today’s list.");
        return page;
    }
    // Compare against the logical journal day, including the user's after-midnight cutoff.
    private String[] anniversaryArgs()throws Exception{
        LocalDate today=LocalDate.parse(clock().getString("today"));
        return new String[]{today.withDayOfYear(1).toString(),today.toString().substring(5)};
    }
    private static final String ANNIVERSARY="hidden=0 AND core IN (0,1,2) AND day<? AND substr(day,6)=?";
    boolean hasAnniversary()throws Exception{
        try(Cursor c=db.rawQuery("SELECT 1 FROM pages WHERE "+ANNIVERSARY+" LIMIT 1",anniversaryArgs())){
            return c.moveToFirst();
        }
    }
    JSONArray list(JSONObject q)throws Exception {
        boolean hidden=q.optBoolean("hidden"),stats=q.optBoolean("stats");
        if(hidden)vaultKey();
        if(hidden&&stats)throw new IOException("Private pages are excluded from insights.");
        String filter="core<>-2 AND hidden="+(hidden?1:0);
        ArrayList<String> args=new ArrayList<>();
        if(q.optBoolean("anniversary")){
            filter+=" AND "+ANNIVERSARY;
            Collections.addAll(args,anniversaryArgs());
        }
        if(q.optBoolean("milestones"))filter+=" AND core=2";
        if(q.optBoolean("core"))filter+=" AND core>0";
        if(q.optBoolean("regular"))filter+=" AND core IN (0,1)";
        if(!stats)filter+=" AND core>=0";
        if(!q.optString("day").isEmpty()){filter+=" AND day=?";args.add(q.getString("day"));}
        String term=q.optString("q").toLowerCase(Locale.ROOT).trim();
        if(!term.isEmpty()){filter+=" AND instr(search,?)>0";args.add(term);}
        int offset=Math.max(0,q.optInt("offset"));
        String fields=hidden?"body":stats?"summary":"summary,body";
        String sql="SELECT "+fields+" FROM pages WHERE "+filter+" ORDER BY "+(hidden?"rowid DESC":"day DESC,rowid DESC")
                +(stats?"":" LIMIT 12 OFFSET "+offset);
        JSONArray out=new JSONArray();
        try(Cursor c=db.rawQuery(sql,args.toArray(new String[0]))){
            while(c.moveToNext()){
                JSONObject p=stats?null:decode(c.getBlob(hidden?0:1),hidden);
                JSONObject s=hidden?summary(p):new JSONObject(c.getString(0));
                if(p!=null)grant(p);else{s.remove("excerpt");s.remove("title");}
                out.put(s);
            }
        }
        return out;
    }
    JSONObject save(JSONObject p,boolean hidden,boolean fromPrivate,String currentPin)throws Exception {
        if(fromPrivate&&!hidden){
            vaultKey();
            reauthenticate(currentPin);
        }
        p.remove("moodOnly");
        if(hidden||fromPrivate)vaultKey();
        LocalDate day=LocalDate.parse(p.getString("day"));
        LocalDateTime now=LocalDateTime.now();
        int cut=prefs().optInt("cut");
        if(day.isAfter(Days.logical(now,cut)))throw new IOException("Choose today or a past day.");
        String id=p.optString("id");
        JSONObject old=id.isEmpty()?null:open(checked(id),fromPrivate);
        if(old==null)id=uuid();
        boolean chosen=p.optBoolean("moodChosen");p.remove("moodChosen");
        if(!chosen&&old==null&&!p.optBoolean("milestone")&&!fromPrivate){
            try(Cursor c=db.rawQuery("SELECT body FROM pages WHERE hidden=0 AND day=? AND core=-1",new String[]{day.toString()})){
                if(c.moveToFirst()){
                    JSONObject m=decode(c.getBlob(0),false);
                    p.put("rate",m.optInt("rate")).put("tags",m.getJSONArray("tags"));
                }
            }
        }
        if(old!=null&&!old.getString("day").equals(day.toString()))throw new IOException("Date changed.");
        String text=p.optString("plain").trim();
        p.put("id",id).put("earned",old==null?Days.counts(day,now,cut):old.getBoolean("earned"))
            .put("created",old==null?System.currentTimeMillis():old.optLong("created"))
            .put("late",old==null?Days.counts(day,now,cut)&&!day.equals(now.toLocalDate()):old.optBoolean("late"))
            .put("words",text.isEmpty()?0:text.split("\\s+").length);
        JSONArray a=p.getJSONArray("media");
        Set<String> keep=new HashSet<>();
        for(int i=0;i<a.length();i++){
            JSONObject m=a.getJSONObject(i);
            String mid=checked(m.getString("id"));
            JSONObject trusted=grants.get(mid);
            if(trusted==null)throw new IOException("Reopen this memory.");
            m.put("key",trusted.getString("key"));keep.add(mid);
        }
        byte[] raw=p.toString().getBytes(StandardCharsets.UTF_8);
        if(raw.length>850000)throw new IOException("This page is full. Shorten the text.");
        byte[] stored=hidden?Seal.transform(raw,vaultKey(),true):raw;
        db.beginTransaction();
        try {
            if(old==null&&!p.optBoolean("milestone")&&!fromPrivate)
                db.delete("pages","hidden=0 AND day=? AND core=-1",new String[]{day.toString()});
            putPage(id,hidden,stored,p);
            db.delete("files","owner=?",new String[]{id});
            for(String mid:keep)db.execSQL("INSERT INTO files VALUES(?,?)",new Object[]{mid,id});
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        if(old!=null)detach(old,keep);
        return new JSONObject().put("id",id).put("earned",p.getBoolean("earned"));
    }
    // A sealed row has no plaintext summary, chapter flag, search terms or date.
    void putPage(String id,boolean hidden,byte[] data,JSONObject p)throws Exception {
        String search=hidden?null:(p.optString("title")+" "+p.optString("plain")+" "+p.optString("chapter")+" "+p.optString("tags")).toLowerCase(Locale.ROOT);
        db.execSQL("INSERT OR REPLACE INTO pages VALUES(?,?,?,?,?,?,?)",new Object[]{checked(id),hidden?1:0,
            hidden?null:p.getString("day"),hidden?null:summary(p).toString(),data,search,hidden?0:p.optBoolean("moodOnly")?-1:p.optBoolean("milestone")?2:p.optString("chapter").isEmpty()?0:1});
    }
    void detach(JSONObject old,Set<String> keep)throws Exception {
        JSONArray a=old.getJSONArray("media");
        for(int i=0;i<a.length();i++){
            String k=checked(a.getJSONObject(i).getString("id"));
            if(!keep.contains(k)){
                grants.remove(k);new File(folder(),k).delete();new File(folder(),k+".thumb").delete();
            }
        }
    }
    boolean delete(String id,boolean hidden)throws Exception {
        JSONObject old=open(id,hidden);
        if(!hidden&&old.optBoolean("milestone")){
            // Keep the complete local page and its file ownership. Never send the body.
            db.execSQL("UPDATE pages SET core=-2 WHERE core=2 AND hidden=0 AND id=?",new Object[]{id});
            for(int i=0;i<old.getJSONArray("media").length();i++)
                grants.remove(old.getJSONArray("media").getJSONObject(i).getString("id"));
            return true;
        }
        db.beginTransaction();
        try{
            db.delete("files","owner=?",new String[]{id});db.delete("pages","id=?",new String[]{id});
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        detach(old,Collections.emptySet());
        return false;
    }
    // The database delete is immediate. Keep only the stored row (vault ciphertext for
    // private pages) and attachment IDs in memory until the snackbar expires.
    private static final class Removed {
        final String token=uuid();
        final ContentValues row=new ContentValues();
        final List<String> files=new ArrayList<>();
        final File folder;
        final boolean hidden;
        long expires;
        Removed(File folder,boolean hidden){this.folder=folder;this.hidden=hidden;}
    }
    private Removed undo;
    String removeWithUndo(String id,boolean hidden)throws Exception{
        checked(id);
        if(hidden)vaultKey();
        if(undo!=null)forgetDelete(undo.token);
        Removed r=new Removed(folder(),hidden);
        db.beginTransaction();
        try{
            try(Cursor c=db.rawQuery("SELECT id,hidden,day,summary,body,search,core FROM pages WHERE id=? AND hidden=? AND core IN (0,1)",
                    new String[]{id,hidden?"1":"0"})){
                if(!c.moveToFirst())throw new IOException("This page is unavailable.");
                for(String key:new String[]{"id","day","summary","search"})r.row.put(key,c.getString(c.getColumnIndexOrThrow(key)));
                r.row.put("hidden",c.getInt(1));r.row.put("body",c.getBlob(4));r.row.put("core",c.getInt(6));
            }
            try(Cursor c=db.rawQuery("SELECT id FROM files WHERE owner=?",new String[]{id})){
                while(c.moveToNext())r.files.add(checked(c.getString(0)));
            }
            db.delete("files","owner=?",new String[]{id});
            db.delete("pages","id=?",new String[]{id});
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        for(String file:r.files)grants.remove(file);
        undo=r;r.expires=android.os.SystemClock.elapsedRealtime()+8000;
        return r.token;
    }
    void forgetDelete(String token){
        Removed r=undo;
        if(r==null||!r.token.equals(token))return;
        undo=null;
        for(String file:r.files){
            try(Cursor c=db.rawQuery("SELECT 1 FROM files WHERE id=?",new String[]{file})){
                if(c.moveToFirst())continue;
                new File(r.folder,file).delete();new File(r.folder,file+".thumb").delete();
            }
        }
    }
    void undoDelete(String token)throws Exception{
        Removed r=undo;
        if(r==null||!r.token.equals(token)||android.os.SystemClock.elapsedRealtime()>=r.expires||!r.folder.equals(folder()))
            throw new IOException("The undo period has ended.");
        if(r.hidden)vaultKey();
        db.beginTransaction();
        try{
            // Never overwrite another edit or a page restored by sync.
            db.insertOrThrow("pages",null,r.row);
            for(String file:r.files){
                if(!new File(r.folder,file).isFile())throw new IOException("Attachment unavailable.");
                db.execSQL("INSERT INTO files VALUES(?,?)",new Object[]{file,r.row.getAsString("id")});
            }
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        undo=null;
    }
    public void close(){if(undo!=null)forgetDelete(undo.token);lock();db.close();}
}
