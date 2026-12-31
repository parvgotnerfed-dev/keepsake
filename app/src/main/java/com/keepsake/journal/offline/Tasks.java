package com.keepsake.journal.offline;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import org.json.*;
import java.io.IOException;
import java.time.LocalDate;
import java.time.YearMonth;

/** Date-scoped tasks, separate from journal entries and streaks. Called on the journal worker. */
final class Tasks {
    private final SQLiteDatabase db;
    Tasks(SQLiteDatabase db) {
        this.db=db;
        db.execSQL("CREATE TABLE IF NOT EXISTS tasks(id TEXT PRIMARY KEY,day TEXT NOT NULL,label TEXT NOT NULL,done INTEGER NOT NULL DEFAULT 0 CHECK(done IN (0,1)))");
        addPriority(db,"tasks");
        db.execSQL("CREATE INDEX IF NOT EXISTS tasks_by_day ON tasks(day)");
    }

    static void addPriority(SQLiteDatabase db,String table){
        try(Cursor c=db.rawQuery("SELECT * FROM "+table+" LIMIT 0",null)){
            if(c.getColumnIndex("priority")>=0)return;
        }
        db.execSQL("ALTER TABLE "+table+" ADD COLUMN priority TEXT NOT NULL DEFAULT ''");
    }
    static String priority(JSONObject task)throws IOException{
        String value=task.optString("priority","");
        switch(value){
            case "":case "URGENT":case "HIGH":case "MEDIUM":case "LOW":return value;
            default:throw new IOException("Unknown priority.");
        }
    }
    static int color(String value){
        switch(value){
            case "URGENT":return 0xffff2737;
            case "HIGH":return 0xffff871c;
            case "MEDIUM":return 0xffffcf21;
            case "LOW":return 0xff92969f;
            default:return 0;
        }
    }

    static JSONObject row(Cursor c) throws JSONException {
        JSONObject item=new JSONObject().put("id",c.getString(0)).put("day",c.getString(1))
                .put("label",c.getString(2)).put("done",c.getInt(3)==1);
        if(c.getColumnIndex("priority")>=0)item.put("priority",c.getString(c.getColumnIndexOrThrow("priority")));
        return item;
    }

    private static String label(JSONObject task)throws Exception{
        String label=task.getString("label").trim();
        if(label.isEmpty()||label.length()>500)throw new IOException("Enter a task of 1 to 500 characters.");
        return label;
    }
    void insert(String id,JSONObject task) throws Exception {
        db.execSQL("INSERT INTO tasks(id,day,label,done,priority) VALUES(?,?,?,?,?)",new Object[]{
                Journal.checked(id),LocalDate.parse(task.getString("day")).toString(),label(task),task.optBoolean("done")?1:0,priority(task)});
    }

    JSONArray change(JSONObject a) throws Exception {
        String day=LocalDate.parse(a.getString("day")).toString();
        switch(a.optString("op","list")) {
            case "add": insert(Journal.uuid(),a);break;
            case "edit":
                android.content.ContentValues values=new android.content.ContentValues();
                values.put("label",label(a));values.put("priority",priority(a));
                if(db.update("tasks",values,"id=? AND day=? AND label=? AND priority=?",new String[]{
                        Journal.checked(a.getString("id")),day,a.getString("previous"),a.getString("oldPriority")})!=1)
                    throw new IOException("This task changed. Open it again.");
                break;
            case "tick":
                db.execSQL("UPDATE tasks SET done=? WHERE id=? AND day=?",new Object[]{
                        a.getBoolean("done")?1:0,Journal.checked(a.getString("id")),day});
                break;
            case "remove":
                AiStore.trashTask(db,Journal.checked(a.getString("id")),day);
                break;
            case "list": break;
            default: throw new IOException("Unknown task action.");
        }
        JSONArray out=new JSONArray();
        try(Cursor c=db.rawQuery("SELECT id,day,label,done,priority FROM tasks WHERE day=? ORDER BY rowid",new String[]{day})){
            while(c.moveToNext())out.put(row(c));
        }
        return out;
    }

    JSONObject completion(String month) throws Exception {
        YearMonth m=YearMonth.parse(month);
        try(Cursor c=db.rawQuery("SELECT COUNT(*),COALESCE(SUM(done),0) FROM tasks WHERE day BETWEEN ? AND ?",
                new String[]{m.atDay(1).toString(),m.atEndOfMonth().toString()})){
            c.moveToFirst();
            return new JSONObject().put("total",c.getInt(0)).put("done",c.getInt(1));
        }
    }
}
