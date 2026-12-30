package com.keepsake.journal.offline;

import android.accounts.Account;
import android.app.job.*;
import android.content.*;
import com.google.android.gms.auth.api.identity.*;
import com.google.android.gms.common.api.Scope;
import org.json.JSONObject;
import java.io.*;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/** Network waits never block the WebView bridge. SQLite mutations share its queue. */
final class SyncManager {
    static final ExecutorService local=Executors.newSingleThreadExecutor();
    private static final ScheduledExecutorService net=Executors.newSingleThreadScheduledExecutor();
    private static final int JOB=2101;
    private static final AtomicLong epoch=new AtomicLong();
    private static volatile WeakReference<MainActivity> current=new WeakReference<>(null);
    static class Retry extends IOException {}
    static class VaultConflict extends IOException {}
    static class Busy extends IOException {}
    static void attach(MainActivity activity){
        current=new WeakReference<>(activity);
        if(prefs(activity).getBoolean("sync",false))pause(activity);
    }
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("google_account",0);}
    static String owner(Context c){return prefs(c).getString("owner","");}
    // Old persisted jobs must never restart Drive access after upgrade.
    static String active(Context c){return "";}
    static JSONObject state(Context c)throws Exception {
        SharedPreferences p=prefs(c);
        return new JSONObject().put("email",p.getString("email","")).put("enabled",!active(c).isEmpty())
                .put("last",p.getLong("last",0)).put("status",p.getString("status","pending"));
    }
    static AuthorizationRequest authorization(String user){
        return AuthorizationRequest.builder().setAccount(new Account(user,"com.google"))
                .setRequestedScopes(Collections.singletonList(new Scope(Drive.SCOPE))).build();
    }
    static synchronized void pause(Context c){
        epoch.incrementAndGet();
        prefs(c).edit().putBoolean("sync",false).putString("status","off").commit();
        c.getSystemService(JobScheduler.class).cancel(JOB);
    }
    static synchronized void enable(Context c,String user,Drive drive)throws IOException {
        if(user.isEmpty()||!user.equals(prefs(c).getString("email","")))throw new IOException("Choose your account again.");
        if(!owner(c).isEmpty()&&!owner(c).equals(user))throw new IOException("This journal is linked to a different Google account. Sign in with the original account.");
        pause(c);
        long ticket=epoch.get();
        Context app=c.getApplicationContext();
        prefs(c).edit().putString("owner",user).putString("status","running").apply();
        net.execute(()->run(app,user,drive,ticket));
    }
    static void request(Context c,boolean edited){AiSync.request(c,edited);}
    static void job(Context c,java.util.function.Consumer<Boolean> done){done.accept(false);}
    static boolean busy(){
        MainActivity a=current.get();
        return a!=null&&!a.destroyed&&(a.editing||a.privateSession||a.gated);
    }
    static void notifyUI(boolean changed){
        MainActivity a=current.get();
        if(a!=null&&!a.destroyed)a.runOnUiThread(()->{
            if(a.gated||a.away){a.refreshOnUnlock|=changed;return;}
            a.js("window.syncUpdate && syncUpdate("+changed+")");
        });
    }
    private static synchronized void status(Context c,long ticket,String status,boolean changed){
        if(ticket!=epoch.get())return;
        SharedPreferences.Editor edit=prefs(c).edit().putString("status",status);
        if(status.equals("ok"))edit.putLong("last",System.currentTimeMillis());
        edit.apply();notifyUI(changed);
    }
    // Read-only, one-shot recovery. Never propagate deletions or replace local rows.
    private static void run(Context c,String account,Drive drive,long ticket){
        SyncManager pass=new SyncManager(c,account,ticket);
        String message="ok";
        try{
            drive.verify(account);
            pass.merge(drive);
        }catch(VaultConflict e){message="vault";}
        catch(Busy e){message="busy";}
        catch(Exception e){message="offline";}
        finally{
            if(pass.journal!=null)local.execute(pass.journal::close);
            status(c,ticket,message,pass.changed);
            if(pass.changed)Widgets.refresh(c);
        }
    }
    private final Context context;
    private final String account;
    private final long ticket;
    private Journal journal;
    private SyncStore store;
    private boolean changed;
    static void edited(Context c){request(c,true);}
    private SyncManager(Context c,String account,long ticket){
        context=c;this.account=account;this.ticket=ticket;
    }
    private void check()throws Retry {
        if(epoch.get()!=ticket||!owner(context).equals(account))throw new Retry();
    }
    private <T> T onDisk(Callable<T> action)throws Exception {
        try{return local.submit(()->{check();return action.call();}).get();}
        catch(ExecutionException e){
            if(e.getCause() instanceof Exception)throw (Exception)e.getCause();
            throw e;
        }
    }
    private void merge(Drive drive)throws Exception {
        check();
        List<SyncVersion> files=drive.versions();
        Map<String,SyncVersion> cloud=SyncVersion.newest(files);
        Map<String,SyncVersion> disk=onDisk(()->{
            journal=new Journal(context,false);store=new SyncStore(journal);
            return store.local();
        });
        Set<String> order=SyncVersion.order(disk,cloud);
        File stage=new File(context.getCacheDir(),"sync-stage");
        Journal.remove(stage);
        if(!stage.mkdirs())throw new IOException();
        boolean busy=false;
        try{
            for(String key:order){
                check();
                SyncVersion a=disk.get(key),b=cloud.get(key);
                if(a!=null||b==null||b.deleted)continue;
                if(busy)throw new Busy();
                File payload=new File(stage,"record");
                {
                    drive.download(payload,b.file);
                    SyncStore.Incoming record=new SyncStore.Incoming(b,payload,stage);
                    boolean applied=onDisk(()->{
                        MainActivity ui=current.get();
                        if(ui!=null&&!ui.destroyed&&(ui.editing||ui.privateSession))return false;
                        store.apply(b,a,record);
                        if(ui!=null&&!ui.destroyed&&ui.journal!=null){
                            if(key.equals("vault"))ui.journal.lock();
                            if(key.startsWith("p")&&!key.equals("prefs"))ui.journal.grants.clear();
                        }
                        return true;
                    });
                    if(!applied){busy=true;continue;}
                    changed=true;
                }
                payload.delete();
            }
            if(busy)throw new Busy();
        }finally{Journal.remove(stage);}
    }
}
