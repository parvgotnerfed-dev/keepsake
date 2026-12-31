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
    private static ScheduledFuture<?> queued;
    static class Retry extends IOException {}
    static class VaultConflict extends IOException {}
    static class Consent extends IOException {}
    static class Busy extends IOException {}
    static void attach(MainActivity activity){current=new WeakReference<>(activity);}
    static SharedPreferences prefs(Context c){return c.getSharedPreferences("google_account",0);}
    static String owner(Context c){return prefs(c).getString("owner","");}
    static String active(Context c){
        SharedPreferences p=prefs(c);
        String user=p.getString("email","");
        return p.getBoolean("driveAuto",false)&&owner(c).equals(user)?user:"";
    }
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
        if(queued!=null)queued.cancel(false);
        prefs(c).edit().remove("sync").putBoolean("driveAuto",false).putString("status","off").commit();
        c.getSystemService(JobScheduler.class).cancel(JOB);
    }
    static synchronized void enable(Context c,String user,Drive drive)throws IOException {
        if(user.isEmpty()||!user.equals(prefs(c).getString("email","")))throw new IOException("Choose your account again.");
        if(!owner(c).isEmpty()&&!owner(c).equals(user))throw new IOException("This journal is linked to a different Google account. Sign in with the original account.");
        epoch.incrementAndGet();
        prefs(c).edit().putString("owner",user).remove("sync").putBoolean("driveAuto",true).putString("status","pending").commit();
        schedule(c);
        queue(c,drive,0);
    }
    static void schedule(Context c){
        try{
            JobScheduler jobs=c.getSystemService(JobScheduler.class);
            if(jobs.getPendingJob(JOB)==null)jobs.schedule(new JobInfo.Builder(JOB,new ComponentName(c,SyncJob.class))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true)
                    .setMinimumLatency(15000).setBackoffCriteria(30000,JobInfo.BACKOFF_POLICY_EXPONENTIAL).build());
        }catch(RuntimeException ignored){} // Foreground retries still run on devices that limit jobs.
    }
    static void request(Context c,boolean edited){
        AiSync.request(c,edited);
        driveRequest(c,edited);
    }
    static void poll(Context c,boolean drive){
        // Avoid a second fetch immediately after a save or resume. Manual sync bypasses this.
        long now=System.currentTimeMillis(),last=prefs(c).getLong("last",0);
        AiSync.poll(c,now);
        if(drive&&(now<last||now-last>=30000))driveRequest(c,false);
    }
    static void driveEdited(Context c){writes.incrementAndGet();driveRequest(c,true);}
    private static synchronized void driveRequest(Context c,boolean edited){
        if(active(c).isEmpty())return;
        if(edited){prefs(c).edit().putString("status","pending").apply();schedule(c);notifyUI(false);}
        if(queued==null||queued.isDone()||edited)queue(c,null,edited?650:0);
    }
    private static void queue(Context c,Drive drive,long delay){
        if(queued!=null)queued.cancel(false);
        Context app=c.getApplicationContext();
        long ticket=epoch.get();
        queued=net.schedule(()->run(app,drive,ticket,false),delay,TimeUnit.MILLISECONDS);
    }
    static void job(Context c,java.util.function.Consumer<Boolean> done){
        long ticket=epoch.get();
        net.execute(()->done.accept(run(c,null,ticket,true)));
    }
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
    private static boolean run(Context c,Drive drive,long ticket,boolean job){
        String account=active(c);
        if(account.isEmpty()||epoch.get()!=ticket)return false;
        SyncManager pass=new SyncManager(c,account,ticket);
        String message="ok";
        boolean retry=false;
        status(c,ticket,"running",false);
        try{
            if(drive==null){
                AuthorizationResult auth=com.google.android.gms.tasks.Tasks.await(
                        Identity.getAuthorizationClient(c).authorize(authorization(account)),30,TimeUnit.SECONDS);
                if(auth.hasResolution()||auth.getAccessToken()==null)throw new Consent();
                drive=new Drive(auth.getAccessToken());
            }
            drive.verify(account);
            pass.merge(drive);
        }catch(Consent e){message="permission";}
        catch(VaultConflict e){message="vault";}
        catch(Busy e){message="busy";retry=true;}
        catch(Retry e){message="pending";retry=true;}
        catch(Exception e){
            String detail=String.valueOf(e.getMessage());
            message=detail.startsWith("Drive returned 403")?"access":detail.startsWith("Drive returned 401")?"permission":"offline";
            retry=!message.equals("permission");
        }finally{
            if(pass.journal!=null)local.execute(pass.journal::close);
            status(c,ticket,message,pass.changed);
            if(pass.changed){Widgets.refresh(c);AiSync.request(c,false);}
        }
        synchronized(SyncManager.class){
            if(ticket!=epoch.get())return false;
            if(!job&&retry)schedule(c);
            if(!job&&!retry&&pass.startWrites==writes.get())c.getSystemService(JobScheduler.class).cancel(JOB);
        }
        return retry;
    }

    private final Context context;
    private final String account;
    private final long ticket,startWrites;
    private static final AtomicLong writes=new AtomicLong();
    private Journal journal;
    private SyncStore store;
    private boolean changed;
    static void edited(Context c){writes.incrementAndGet();request(c,true);}
    private SyncManager(Context c,String account,long ticket){
        context=c;this.account=account;this.ticket=ticket;startWrites=writes.get();
    }
    private void check()throws Retry {
        if(epoch.get()!=ticket||!active(context).equals(account))throw new Retry();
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
                if(a==null&&b==null)continue;
                int cmp=SyncVersion.direction(a,b);
                if(cmp==0||(busy&&cmp<0))continue;
                if(busy&&key.equals("vault"))throw new Busy();
                File payload=new File(stage,"record");
                if(cmp>0){
                    if(key.equals("vault")&&!a.deleted&&b!=null&&!b.deleted){
                        drive.download(payload,b.file);
                        SyncStore.Incoming remote=new SyncStore.Incoming(b,payload,stage);
                        if(!onDisk(()->journal.get("salt").equals(remote.h.getString("salt"))))
                            throw new VaultConflict();
                    }
                    onDisk(()->{store.pack(a,payload);return null;});
                    check();
                    drive.upload(payload,a.name(),"");
                    cloud.put(key,a);
                }else{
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
            // Only delete known, superseded objects. A concurrent device creates a different ID.
            for(SyncVersion old:SyncVersion.obsolete(files,cloud)){
                check();drive.discard(old.file);
            }
            if(startWrites!=writes.get())throw new Retry();
        }finally{Journal.remove(stage);}
    }
}
