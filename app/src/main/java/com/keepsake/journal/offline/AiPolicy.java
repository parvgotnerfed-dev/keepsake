package com.keepsake.journal.offline;

import java.util.*;

/** The only column and field projection permitted for AI. No page body, search or media. */
final class AiPolicy {
    static final String TASKS="SELECT id,day,label,done,priority FROM tasks";
    static final String PUBLIC="SELECT id,day,summary FROM pages WHERE hidden=0 AND core=2";
    static final String[] DISPLAY={"lite","skin"};

    static Map<String,Object> project(String kind,String id,Map<String,?> fields){
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("kind",kind);out.put("id",id);
        switch(kind){
            case "todo":
                out.put("day",text(fields.get("day"),10));
                out.put("label",text(fields.get("label"),500));
                out.put("done",flag(fields.get("done")));
                Object priority=fields.get("priority");
                if(priority==null)priority="";
                if(!Arrays.asList("","URGENT","HIGH","MEDIUM","LOW").contains(priority))throw new IllegalArgumentException();
                out.put("priority",priority);
                break;
            case "milestone":
                out.put("day",text(fields.get("day"),10));
                out.put("title",text(fields.get("title"),240));
                break;
            case "setting":
                Object value=fields.get("value");
                if(id.equals("lite"))out.put("value",flag(value));
                else if(id.equals("skin")&&value instanceof Integer&&(int)value>=0&&(int)value<13)out.put("value",value);
                else throw new IllegalArgumentException();
                return out;
            default:throw new IllegalArgumentException();
        }
        java.time.LocalDate.parse((String)out.get("day"));
        out.put("deleted",flag(fields.get("deleted")));
        return out;
    }
    private static String text(Object value,int limit){
        if(!(value instanceof String)||((String)value).trim().isEmpty()||((String)value).length()>limit||
                ((String)value).indexOf(0)>=0)throw new IllegalArgumentException();
        return (String)value;
    }
    private static boolean flag(Object value){
        if(!(value instanceof Boolean))throw new IllegalArgumentException();
        return (boolean)value;
    }

    enum Decision { ACK, APPLY, CONFLICT, IGNORE }
    static Decision decide(long base,long incoming,String before,String now,String sent,String remote){
        if(incoming<=base)return Decision.IGNORE;
        if(remote.equals(now)||remote.equals(sent))return Decision.ACK;
        if(Objects.equals(before,now))return Decision.APPLY;
        return Decision.CONFLICT;
    }
}
