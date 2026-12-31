package com.keepsake.journal.offline;

import java.time.*;

/** Wall-clock schedules follow local time across zone changes and DST. */
final class DailySchedule {
    static ZonedDateTime next(ZonedDateTime now,int minutes){
        LocalTime time=LocalTime.ofSecondOfDay(minutes*60L);
        ZonedDateTime due=now.toLocalDate().atTime(time).atZone(now.getZone());
        return due.isAfter(now)?due:now.toLocalDate().plusDays(1).atTime(time).atZone(now.getZone());
    }
    static final int JOURNAL=1,MILESTONE=2,TODO=4,ALL=JOURNAL|MILESTONE|TODO;
    static String selectedPrompt(int topics,boolean entry,boolean milestone,int overdue,int today,int tomorrow,int day){
        boolean tasks=(topics&TODO)!=0;
        return prompt(entry||(topics&JOURNAL)==0,milestone||(topics&MILESTONE)==0,
                tasks?overdue:0,tasks?today:0,tasks?tomorrow:0,day);
    }
    static String prompt(boolean entry,boolean milestone,int overdue,int today,int tomorrow,int day){
        java.util.List<String> parts=new java.util.ArrayList<>();
        if(today>0)parts.add(today+" due today");
        if(tomorrow>0)parts.add(tomorrow+" due tomorrow");
        if(overdue>0)parts.add(overdue+" still open from earlier");
        if(!parts.isEmpty()){
            String focus=today+tomorrow+overdue==1?"One to-do left":"Open to-dos";
            String nudge=!entry?"Save a line about your day, too? ♡":!milestone?"Any little wins to save? ✨":"One small step is enough. ♡";
            return focus+" · "+String.join(", ",parts)+". "+nudge;
        }
        if(!entry&&!milestone)return new String[]{
            "A tiny win or a funny moment? Save a line about it. ♡",
            "What made you smile today? A sentence is plenty.",
            "A page for today, or a milestone worth keeping? ✨"
        }[Math.floorMod(day,3)];
        if(!entry)return "One little detail from today would make a lovely journal entry.";
        if(!milestone)return "A first, a small win, a sweet surprise… worth a milestone? ✨";
        return null;
    }
}
