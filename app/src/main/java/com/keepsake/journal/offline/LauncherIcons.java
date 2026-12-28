package com.keepsake.journal.offline;

import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;
import android.os.Build;
import java.util.ArrayList;
import java.util.List;

/** Use the actual enabled launcher alias as the source of truth across restarts. */
final class LauncherIcons {
    private final PackageManager manager;
    private final ComponentName[] names=new ComponentName[6];

    LauncherIcons(Context context) {
        manager=context.getPackageManager();
        for(int i=0;i<names.length;i++)
            names[i]=new ComponentName(context,context.getPackageName()+".Launcher"+i);
    }
    private boolean enabled(int i) {
        int state=manager.getComponentEnabledSetting(names[i]);
        return state==PackageManager.COMPONENT_ENABLED_STATE_ENABLED ||
                (state==PackageManager.COMPONENT_ENABLED_STATE_DEFAULT && i==0);
    }
    int current(){
        for(int i=0;i<names.length;i++)if(enabled(i))return i;
        return 0;
    }
    int select(int choice) {
        if(choice<0||choice>=names.length)throw new IllegalArgumentException();
        if(Build.VERSION.SDK_INT>=33)batch(choice);
        else {
            // Enable the new launcher before retiring the old one on older Android.
            if(!enabled(choice))manager.setComponentEnabledSetting(names[choice],
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,PackageManager.DONT_KILL_APP);
            for(int i=0;i<names.length;i++)if(i!=choice&&enabled(i))
                manager.setComponentEnabledSetting(names[i],PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP);
        }
        return current();
    }
    @androidx.annotation.RequiresApi(33)
    private void batch(int choice){
        List<PackageManager.ComponentEnabledSetting> changes=new ArrayList<>();
        for(int i=0;i<names.length;i++)if(enabled(i)!=(i==choice))
            changes.add(new PackageManager.ComponentEnabledSetting(names[i],i==choice?
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED:PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP));
        if(!changes.isEmpty())manager.setComponentEnabledSettings(changes);
    }
}
