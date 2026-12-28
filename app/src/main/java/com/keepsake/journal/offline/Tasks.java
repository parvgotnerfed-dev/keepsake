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
        db.execSQL("CREATE INDEX IF NOT EXISTS tasks_by_day ON tasks(day)");
    }

    static JSONObject row(Cursor c) throws JSONException {
        return new JSONObject().put("id",c.getString(0)).put("day",c.getString(1))
                .put("label",c.getString(2)).put("done",c.getInt(3)==1);
    }

    void insert(String id,JSONObject task) throws Exception {
        String label=task.getString("label").trim();
        if(label.isEmpty()||label.length()>500)throw new IOException("Enter a task of 1 to 500 characters.");
        db.execSQL("INSERT INTO tasks(id,day,label,done) VALUES(?,?,?,?)",new Object[]{
                Journal.checked(id),LocalDate.parse(task.getString("day")).toString(),label,task.optBoolean("done")?1:0});
    }

    JSONArray change(JSONObject a) throws Exception {
        String day=LocalDate.parse(a.getString("day")).toString();
        switch(a.optString("op","list")) {
            case "add": insert(Journal.uuid(),a);break;
            case "tick":
                db.execSQL("UPDATE tasks SET done=? WHERE id=? AND day=?",new Object[]{
                        a.getBoolean("done")?1:0,Journal.checked(a.getString("id")),day});
                break;
            case "remove":
                db.delete("tasks","id=? AND day=?",new String[]{Journal.checked(a.getString("id")),day});
                break;
            case "list": break;
            default: throw new IOException("Unknown task action.");
        }
        JSONArray out=new JSONArray();
        try(Cursor c=db.rawQuery("SELECT id,day,label,done FROM tasks WHERE day=? ORDER BY rowid",new String[]{day})){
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
