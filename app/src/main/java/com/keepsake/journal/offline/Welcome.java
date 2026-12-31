package com.keepsake.journal.offline;

import android.content.Context;
import android.content.SharedPreferences;
import java.time.LocalDate;

/** Local to the installation. No content, accounts or list of visits is stored. */
final class Welcome {
    private static final int ACTIVE_DAYS=7, COOLDOWN=60;
    private static SharedPreferences prefs(Context c){
        return c.getSharedPreferences("welcome",Context.MODE_PRIVATE);
    }

    // Called on the serial journal worker after unlocking. Only offer a sheet on the home screen.
    static String visit(Context c,boolean home,LocalDate date){
        SharedPreferences p=prefs(c);
        long day=date.toEpochDay();
        if(p.getBoolean("stop",false)&&p.getBoolean("welcomed",false))return "";
        int days=p.getInt("days",0);
        SharedPreferences.Editor changes=p.edit();
        if(day>p.getLong("lastVisit",Long.MIN_VALUE)){
            days=Math.min(ACTIVE_DAYS,days+1);
            changes.putLong("lastVisit",day).putInt("days",days);
        }
        String sheet="";
        if(home&&!p.getBoolean("welcomed",false)){
            changes.putBoolean("welcomed",true);
            sheet="privacy";
        }else if(home&&!p.getBoolean("stop",false)&&days>=ACTIVE_DAYS&&day>=p.getLong("next",Long.MIN_VALUE)){
            changes.putLong("next",day+COOLDOWN).putInt("days",0);
            sheet="support";
        }
        changes.apply();
        return sheet;
    }

    static void stop(Context c){
        prefs(c).edit().clear().putBoolean("welcomed",true).putBoolean("stop",true).apply();
    }
}
