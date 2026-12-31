package com.keepsake.journal.offline;

import android.Manifest;
import androidx.credentials.*;
import androidx.credentials.exceptions.*;
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import androidx.activity.ComponentActivity;
import androidx.activity.OnBackPressedCallback;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.res.AssetFileDescriptor;
import android.graphics.Color;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import androidx.core.view.*;
import com.google.android.gms.auth.api.identity.*;
import org.json.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;

public final class MainActivity extends ComponentActivity {
    static final String HOST="appassets.androidplatform.net";
    static final int PICK=40,MIC=41,GOOGLE=42,LOCAL=43,NOTIFY=44,FOLDER=45;
    final ExecutorService io=SyncManager.local;
    boolean editing,privateSession;
    WebView web;
    final Updates updater=new Updates(this);
    Journal journal;
    Media media;
    final CancellationSignal accountSignal = new CancellationSignal();
    SharedPreferences accountPrefs(){return getSharedPreferences("google_account",MODE_PRIVATE);}
    String email(){return accountPrefs().getString("email","");}
    String aiNonce; boolean aiErase;
    int pending;
    JSONObject request;
    volatile boolean away,destroyed;
    LauncherIcons icons;
    MediaPlayer ambient;
    String loop="";
    FrameLayout frame;
    final DeviceAuth auth=new DeviceAuth(this);
    volatile boolean gated;
    boolean loaded,refreshOnUnlock;
    View cover;
    Runnable deferred;
    void hideJournal(){
        gated=true;
        web.setVisibility(View.INVISIBLE);
        if(cover!=null)frame.removeView(cover);
        Skin skin=new Skin(this);
        tint(String.format(Locale.ROOT,"#%06x",skin.bg&0xffffff),skin.dark);
        cover=skin.cover(v->{
            if(!gated||away||auth.active())return;
            auth.prompt("Unlock KeepSake",error->{
                if(error!=null){Toast.makeText(this,error,Toast.LENGTH_SHORT).show();return;}
                // Legacy credential results arrive between onStart and onResume.
                if(!away){gated=false;reveal();}
            });
        });
        frame.addView(cover,new FrameLayout.LayoutParams(-1,-1));
    }
    void reveal(){
        if(gated||destroyed||away||journal==null)return;
        if(cover!=null){frame.removeView(cover);cover=null;}
        web.setVisibility(View.VISIBLE);web.onResume();
        if(!loaded){loaded=true;web.loadUrl("https://"+HOST+"/index.html");}
        else {
            js("window.wake && wake(true)");
            if(refreshOnUnlock){refreshOnUnlock=false;js("window.syncUpdate && syncUpdate(true)");}
        }
        if(deferred!=null){Runnable result=deferred;deferred=null;result.run();}
    }
    void changeLock(int id,boolean enable){
        if(gated||away||auth.active()||pending!=0){reply(id,null,"Try again when the app is open.");return;}
        auth.prompt("Confirm app lock change",error->{
            if(error==null){
                if(!Skin.settings(this).edit().putBoolean("lock",enable).commit())error="Unable to save app lock.";
                Widgets.refresh(this);
                if(!away){gated=false;reveal();}
                else if(DeviceAuth.enabled(this))hideJournal();
            }
            reply(id,DeviceAuth.enabled(this),error);
        });
    }
    void donate(int id){
        if(away||gated){reply(id,null,"Unlock KeepSake first.");return;}
        try{
            startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/parvgotnerfed-dev/KeepSake-FOSS/blob/main/donation.md")));
            Welcome.stop(this);
            reply(id,true,null);
        }catch(ActivityNotFoundException e){reply(id,null,"No browser available.");}
    }

    @Override protected void onCreate(Bundle saved){
        super.onCreate(saved);
        getOnBackPressedDispatcher().addCallback(this,new OnBackPressedCallback(true){
            @Override public void handleOnBackPressed(){if(gated)moveTaskToBack(true);else goBack();}
        });
        icons=new LauncherIcons(this);
        DeviceAuth.applyCapture(this,getWindow());
        WindowCompat.setDecorFitsSystemWindows(getWindow(),false);
        frame=new FrameLayout(this);web=new WebView(this);frame.addView(web);setContentView(frame);
        ViewCompat.setOnApplyWindowInsetsListener(frame,(v,insets)->{
            androidx.core.graphics.Insets b=insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    |WindowInsetsCompat.Type.displayCutout()|WindowInsetsCompat.Type.ime());
            v.setPadding(b.left,b.top,b.right,b.bottom);return WindowInsetsCompat.CONSUMED;
        });
        web.setBackgroundColor(Color.TRANSPARENT);tint("#fff7ef",false);
        if(DeviceAuth.enabled(this))hideJournal();
        WebSettings s=web.getSettings();
        s.setJavaScriptEnabled(true);s.setAllowContentAccess(false);s.setAllowFileAccess(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        s.setCacheMode(WebSettings.LOAD_NO_CACHE);s.setSaveFormData(false);
        web.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest r){return true;}
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest r){
                Uri u=r.getUrl();
                try{
                    String p=u.getPath(),mime;InputStream stream;
                    if(!"https".equals(u.getScheme())||!HOST.equals(u.getHost())||p==null||p.contains(".."))throw new IOException();
                    if(p.startsWith("/photo/")){mime="image/jpeg";stream=media.preview(p.substring(7));}
                    else if(p.equals("/wall")){mime="image/jpeg";stream=new FileInputStream(new File(journal.folder(),"wall.jpg"));}
                    else{
                        if(!p.matches("/([a-z]+[.](js|css|html)|fonts/[a-z-]+[.]ttf)"))throw new IOException();
                        mime=p.endsWith(".js")?"text/javascript":p.endsWith(".css")?"text/css":p.endsWith(".ttf")?"font/ttf":"text/html";
                        stream=getAssets().open(p.substring(1));
                    }
                    return new WebResourceResponse(mime,mime.startsWith("text")?"UTF-8":null,200,"OK",
                            Collections.singletonMap("Cache-Control","no-store"),stream);
                }catch(Exception e){return new WebResourceResponse("text/plain","UTF-8",404,"Missing",null,new ByteArrayInputStream(new byte[0]));}
            }
        });
        web.addJavascriptInterface(new Bridge(),"Keep");
        io.execute(()->{
            try{
                journal=new Journal(this);media=new Media(this,journal);
                Journal.remove(new File(getCacheDir(),"auto-backup"));LocalBackups.checkSchedule(this);
                SyncManager.attach(this);
                runOnUiThread(this::reveal);
            }catch(Exception e){runOnUiThread(()->Toast.makeText(this,"Unable to open journal storage.",Toast.LENGTH_LONG).show());}
        });
    }
    void tint(String hex,boolean dark){
        frame.setBackgroundColor(Color.parseColor(hex));
        WindowInsetsControllerCompat c=WindowCompat.getInsetsController(getWindow(),frame);
        c.setAppearanceLightStatusBars(!dark);c.setAppearanceLightNavigationBars(!dark);
    }
    void js(String code){runOnUiThread(()->{if(!destroyed)web.evaluateJavascript(code,null);});}
    void goBack(){js("window.goBack && goBack()");}
    void reply(int id,Object data,String err){
        js("window.receive && receive("+id+","+JSONObject.quote(err)+","+JSONObject.wrap(data)+")");
    }
    void fail(int id,Exception e){
        String m=e instanceof IOException?e.getMessage():null;
        reply(id,null,m==null||m.length()>150?"Couldn’t complete this action. Check storage or permissions.":m);
    }
    final class Bridge {
        @JavascriptInterface public void call(int id,String op,String json){
            if(destroyed)return;
            io.execute(()->{
                try{
                    JSONObject a=new JSONObject(json);boolean hidden=a.optBoolean("hidden");boolean deletedMilestone=false;
                    if(gated&&!Arrays.asList("stop","lock","clear","editing","clock","cancelRec").contains(op)){
                        reply(id,null,"Unlock KeepSake first.");return;
                    }
                    Object result=true;
                    switch(op){
                        case "visit":
                            result=new JSONObject().put("sheet",away?"":Welcome.visit(MainActivity.this,a.optBoolean("home"),java.time.LocalDate.now()));
                            break;
                        case "stopSupport":Welcome.stop(MainActivity.this);break;
                        case "capture":
                            boolean allow=a.getBoolean("allow");
                            if(!Skin.settings(MainActivity.this).edit().putBoolean("captureAllowed",allow).commit())
                                throw new IOException("Unable to save screen capture preference.");
                            runOnUiThread(()->{
                                DeviceAuth.applyCapture(MainActivity.this,getWindow());
                                reply(id,allow,null);
                            });return;
                        case "reminderState":result=Reminders.state(MainActivity.this);break;
                        case "reminderTopics":result=Reminders.selectTopics(MainActivity.this,a.getInt("topics"));break;
                        case "testReminder":result=Reminders.test(MainActivity.this);break;
                        case "reminderSettings":
                            runOnUiThread(()->{
                                if(gated||away){reply(id,null,"Open KeepSake first.");return;}
                                try{
                                    startActivity(Reminders.settings(MainActivity.this,a.optBoolean("timing")));
                                    reply(id,true,null);
                                }catch(ActivityNotFoundException|SecurityException ex){
                                    reply(id,null,"Open KeepSake in Android settings to change this permission.");
                                }
                            });return;
                        case "reminder":
                            if(a.optBoolean("on")&&a.optBoolean("prompt")&&Reminders.needsGrant(MainActivity.this)){
                                runOnUiThread(()->{
                                    if(pending!=0||gated||away){reply(id,null,"Please try again.");return;}
                                    pending=id;request=a;
                                    try{requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},NOTIFY);}
                                    catch(RuntimeException ex){cancel("Check notification access in Android settings.");}
                                });return;
                            }
                            result=Reminders.configure(MainActivity.this,a.optBoolean("on"),a.getInt("minute"));break;
                        case "setLock":runOnUiThread(()->changeLock(id,a.optBoolean("enabled")));return;
                        case "updates":case "downloadUpdate":case "installPermission":case "installUpdate":
                            updater.run(id,op,a.optString("latest"));return;
                        case "donate":runOnUiThread(()->donate(id));return;
                        case "aiState":result=AiSync.state(MainActivity.this);break;
                        case "aiGuideShown":AiSync.guideShown(MainActivity.this);break;
                        case "aiCopyUrl":
                            String url=AiSync.serverUrl();
                            if(url.isEmpty())throw new IllegalStateException("Server unavailable");
                            getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("KeepSake MCP",url));
                            break;
                        case "aiRecovery":result=new AiStore(journal).recovery();break;
                        case "aiResolve":new AiStore(journal).resolve(a);Widgets.refresh(MainActivity.this);SyncManager.edited(MainActivity.this);break;
                        case "aiDisconnect":runOnUiThread(()->{
                            if(pending!=0)reply(id,null,"Finish the open request first.");
                            else AiSync.disconnect(MainActivity.this,id);
                        });return;
                        case "aiLogin":case "aiErase":runOnUiThread(()->begin(id,op,a));return;
                        case "syncState": result=SyncManager.state(MainActivity.this);break;
                        case "syncPoll":
                            if(!away&&!gated)SyncManager.request(MainActivity.this,false);
                            break;
                        case "autoPoll":
                            if(!away&&!gated&&!editing&&!privateSession)SyncManager.poll(MainActivity.this,a.optBoolean("drive"));
                            break;
                        case "editing":
                            editing=a.optBoolean("on");
                            if(!editing&&!away)SyncManager.poll(MainActivity.this,true);
                            break;
                        case "boot": result=journal.clock().put("captureAllowed",DeviceAuth.captureAllowed(MainActivity.this)).put("locked",DeviceAuth.enabled(MainActivity.this)).put("prefs",journal.prefs()).put("launcher",icons.current()).put("googleEmail",email()).put("sync",SyncManager.state(MainActivity.this));break;
                        case "pinWidget":runOnUiThread(()->pinWidget(id,a.optString("type")));return;
                        case "widgetHome":runOnUiThread(()->{
                            try{
                                startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME));
                                reply(id,true,null);
                            }catch(Exception e){fail(id,e);}
                        });return;
                        case "icon": result=icons.select(a.getInt("index"));break;
                        case "tasks": result=journal.tasks.change(a);break;
                        case "completion": result=journal.tasks.completion(a.getString("month"));break;
                        case "clock": result=journal.clock();break;
                        case "prefs": journal.set("prefs",a.toString());result=journal.clock();break;
                        case "color":
                            Skin.settings(MainActivity.this).edit().putInt("skin",a.optInt("skin")).apply();
                            runOnUiThread(()->{if(!gated)tint(a.optString("color"),a.optBoolean("dark"));});break;
                        case "autoFolder":
                            runOnUiThread(()->{
                                if(gated||away||pending!=0){reply(id,null,"Finish the open request first.");return;}
                                pending=id;request=a;
                                try{startActivityForResult(LocalBackups.picker(),FOLDER);}
                                catch(Exception ex){cancel("Unable to open the folder picker.");}
                            });return;
                        case "autoOff":LocalBackups.disable(MainActivity.this);result=LocalBackups.state(MainActivity.this);break;
                        case "autoNow":LocalBackups.write(MainActivity.this,null);result=LocalBackups.state(MainActivity.this);break;
                        case "autoState":result=LocalBackups.state(MainActivity.this);break;
                        case "hasAnniversary":result=journal.hasAnniversary();break;
                        case "removeEntry":{
                            String token=journal.removeWithUndo(a.getString("id"),hidden);
                            new android.os.Handler(getMainLooper()).postDelayed(()->io.execute(()->{
                                if(!destroyed)journal.forgetDelete(token);
                            }),8000);
                            result=token;break;
                        }
                        case "undoDelete":journal.undoDelete(a.getString("token"));break;
                        case "list": result=journal.list(a);break;
                        case "open": result=journal.open(a.getString("id"),hidden);break;
                        case "mood": result=journal.mood(a);break;
                        case "save":
                            result=journal.save(a.getJSONObject("page"),hidden,a.optBoolean("fromPrivate"),a.optString("pin"));
                            break;
                        case "removePin": journal.removeEmptyPin(a.optString("pin"));privateSession=false;break;
                        case "delete":
                            deletedMilestone=journal.delete(a.getString("id"),hidden);break;
                        case "unlock": journal.unlock(a.getString("pin"));privateSession=true;
                            if(away||gated){privateSession=false;journal.lock();throw new IOException("Unlock inside the app.");}break;
                        case "lock": media.stop();journal.lock();privateSession=false;SyncManager.request(MainActivity.this,false);break;
                        case "clear": journal.grants.clear();media.stop();break;
                        case "view":
                            Intent viewer=media.viewer(a.getString("id"));
                            runOnUiThread(()->{
                                try{startActivity(viewer);reply(id,true,"");}
                                catch(Exception ex){reply(id,null,"No viewer for this file.");}
                            });return;
                        case "peak": result=media.recorder==null?0:media.recorder.getMaxAmplitude();break;
                        case "position": result=media.position(a.getString("id"));break;
                        case "play":
                            String track=a.getString("id");
                            result=media.play(track,()->js("window.tapeDone && tapeDone("+JSONObject.quote(track)+")"));
                            break;
                        case "stop": media.stop();break;
                        case "finish": result=media.finish();break;
                        case "cancelRec": media.cancel();break;
                        case "syncEnable":case "googlePicker":case "googleIn":case "googleOut":case "record":case "pick":case "backup":runOnUiThread(()->begin(id,op,a));return;
                        case "audio": audio(a);break;
                        case "exit":runOnUiThread(()->moveTaskToBack(true));break;
                        default:throw new IOException("Unavailable action.");
                    }
                    if(op.equals("prefs")||(op.equals("save")&&a.getJSONObject("page").optBoolean("milestone"))||deletedMilestone||
                            (op.equals("tasks")&&!a.optString("op","list").equals("list")))
                        SyncManager.edited(MainActivity.this);
                    else if(op.equals("save")||op.equals("delete")||op.equals("removeEntry")||op.equals("undoDelete")||op.equals("removePin")||op.equals("unlock")||
                            (op.equals("mood")&&(a.has("tags")||a.has("rate"))))
                        SyncManager.driveEdited(MainActivity.this);
                    if(op.equals("save")||op.equals("delete")||op.equals("removeEntry")||op.equals("undoDelete")||op.equals("prefs")||(op.equals("tasks")&&!a.optString("op","list").equals("list")))
                        Widgets.refresh(MainActivity.this);
                    reply(id,result,"");
                }catch(Exception e){fail(id,e);}
            });
        }
    }
    private void pinWidget(int id,String type){
        Class<?> provider;
        switch(type){
            case "todo":provider=Widgets.Todo.class;break;
            case "milestone":provider=Widgets.Milestone.class;break;
            case "journal":provider=Widgets.MyDay.class;break;
            default:reply(id,false,null);return;
        }
        try{
            android.appwidget.AppWidgetManager manager=android.appwidget.AppWidgetManager.getInstance(this);
            boolean requested=manager!=null&&manager.isRequestPinAppWidgetSupported()&&
                manager.requestPinAppWidget(new ComponentName(this,provider),null,null);
            reply(id,requested,null);
        }catch(RuntimeException e){reply(id,false,null);}
    }
    void audio(JSONObject a)throws Exception {
        String name=a.optString("sound","silent");
        if(!name.matches("silent|rain|fire|forest|box|piano|lofi"))return;
        if(!name.equals(loop)){
            if(ambient!=null){ambient.release();ambient=null;}
            loop="silent";
            if(!name.equals("silent")){
                try(AssetFileDescriptor fd=getAssets().openFd("audio/"+name+".ogg")){
                    ambient=new MediaPlayer();ambient.setDataSource(fd.getFileDescriptor(),fd.getStartOffset(),fd.getLength());
                    boolean music=name.equals("piano")||name.equals("box")||name.equals("lofi");
                    if(music)ambient.setOnCompletionListener(p->{
                        if(!destroyed&&ambient==p)js("window.songEnded && songEnded("+JSONObject.quote(name)+")");
                    });
                    ambient.prepare();loop=name;
                }
            }
        }
        if(ambient!=null){
            float v=(float)Math.min(1,Math.max(0,a.optDouble("vol",.35)));
            ambient.setVolume(v,v);
            ambient.setLooping(a.optBoolean("repeat")||loop.equals("rain")||loop.equals("fire")||loop.equals("forest"));
            if(a.optBoolean("playing")&&!away&&!gated){if(!ambient.isPlaying())ambient.start();}else if(ambient.isPlaying())ambient.pause();
        }
    }
    void begin(int id,String op,JSONObject a){
        if(pending!=0){reply(id,null,"Finish the open request first.");return;}
        pending=id;request=a;
        try{
            if(op.equals("aiLogin")||op.equals("aiErase")){AiSync.prompt(this,op.equals("aiErase"));}
            else if(op.equals("googlePicker") || op.equals("googleIn") || op.equals("googleOut")){
                googleAccount(op.equals("googleOut"),op.equals("googlePicker"));
            }else if(op.equals("record")){
                if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED)
                    requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},MIC);
                else mic();
            }else if(op.equals("pick")){
                startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                        .setType(a.optString("purpose").equals("file")?"*/*":"image/*"),PICK);
            }else if(op.equals("syncEnable")||a.optBoolean("drive")){
                if(!op.equals("syncEnable")&&!a.optBoolean("restore")){cancel("Use a local backup.");return;}
                String selected=email();
                if(selected.isEmpty() || !selected.equals(a.optString("account"))){
                    cancel("Choose your Google account again.");return;
                }
                if(op.equals("syncEnable")){
                    if(!SyncManager.owner(this).isEmpty()&&!SyncManager.owner(this).equals(selected)){
                        cancel("This journal is linked to a different Google account. Sign in with the original account.");return;
                    }
                    request.put("enableSync",true);
                }
                AuthorizationRequest auth=SyncManager.authorization(selected);
                Identity.getAuthorizationClient(this).authorize(auth).addOnSuccessListener(this::authorized)
                    .addOnFailureListener(e->cancel("Check Google Play services and OAuth setup."));
            }else{
                boolean restore=a.optBoolean("restore");
                Intent file=new Intent(restore?Intent.ACTION_OPEN_DOCUMENT:Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType(restore?"*/*":"application/octet-stream");
                if(!restore)file.putExtra(Intent.EXTRA_LOCAL_ONLY,true).putExtra(Intent.EXTRA_TITLE,"KeepSake.kps");
                startActivityForResult(file,LOCAL);
            }
        }catch(Exception e){cancel("This device can’t open that request.");}
    }
    void accountResult(String selected){
        if(destroyed)return;
        if(!selected.equals(email()))SyncManager.pause(this);
        accountPrefs().edit().putString("email",selected).apply();
        int id=pending;pending=0;request=null;
        reply(id,new JSONObject(Collections.singletonMap("email",selected)),null);
    }
    void signInFailure(GetCredentialException e,boolean alternate){
        String message=String.valueOf(e.getErrorMessage());
        String lower=message.toLowerCase(Locale.ROOT);
        java.util.regex.Matcher codes=java.util.regex.Pattern.compile("(?<![a-zA-Z0-9])[0-9]{1,6}(?![a-zA-Z0-9])").matcher(message);
        StringBuilder status=new StringBuilder();
        for(int n=0;n<3 && codes.find();n++)status.append(" / ").append(codes.group());
        String play="unknown";
        try {
            com.google.android.gms.common.GoogleApiAvailability g=com.google.android.gms.common.GoogleApiAvailability.getInstance();
            play=g.getErrorString(g.isGooglePlayServicesAvailable(this));
        }catch(Exception ignored){}
        String why;
        if(!play.equals("SUCCESS")&&!play.equals("unknown"))why="Check Google Play services in Android settings.";
        else if(lower.contains("28444")||lower.contains("developer")||lower.contains("configuration")||lower.contains("client id"))
            why="Check the Android package and SHA-1 in the Web client’s Cloud project.";
        else if(lower.contains("network")||lower.contains("connection"))why="Check your internet connection and try again.";
        else if(e instanceof NoCredentialException)why="No matching account. Check Google accounts in Android settings.";
        else if(e instanceof GetCredentialCancellationException)why="The Google prompt closed before sign-in completed.";
        else if(e instanceof GetCredentialInterruptedException)why="The Google prompt was interrupted.";
        else why="Google could not finish sign-in.";
        cancel(why+"\n\n"+(alternate?"Account picker":"Google button")+" · "+e.getClass().getSimpleName()+status+"\nPlay services · "+play+"\nAndroid API "+Build.VERSION.SDK_INT);
    }
    void googleAccount(boolean logout,boolean alternate){
        CredentialManager manager=CredentialManager.create(this);
        Executor main=androidx.core.content.ContextCompat.getMainExecutor(this);
        if(logout){
            SyncManager.pause(this);
            manager.clearCredentialStateAsync(new ClearCredentialStateRequest(),accountSignal,main,
                new CredentialManagerCallback<Void,ClearCredentialException>(){
                    public void onResult(Void value){accountResult("");}
                    public void onError(ClearCredentialException e){
                        accountResult("");
                        if(!destroyed)Toast.makeText(MainActivity.this,"Signed out locally. Google may remember your selection.",Toast.LENGTH_LONG).show();
                    }
                });
            return;
        }
        if(BuildConfig.GOOGLE_WEB_ID.isEmpty()){
            cancel("Google sign-in needs a Web client ID in this build.");return;
        }
        CredentialOption option=alternate
            ? new com.google.android.libraries.identity.googleid.GetGoogleIdOption.Builder()
                .setServerClientId(BuildConfig.GOOGLE_WEB_ID).setFilterByAuthorizedAccounts(false).setAutoSelectEnabled(false).build()
            : aiNonce==null?new GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_ID).build()
            : new GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_ID).setNonce(aiNonce).build();
        GetCredentialRequest input=new GetCredentialRequest.Builder().addCredentialOption(option).build();
        manager.getCredentialAsync(this,input,accountSignal,main,
            new CredentialManagerCallback<GetCredentialResponse,GetCredentialException>(){
                public void onResult(GetCredentialResponse result){
                    if(destroyed)return;
                    try{
                        Credential credential=result.getCredential();
                        if(credential instanceof CustomCredential &&
                           GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(credential.getType())){
                            GoogleIdTokenCredential google=GoogleIdTokenCredential.createFrom(credential.getData());
                            String selected=google.getId();
                            if(aiNonce!=null){AiSync.finish(MainActivity.this,google.getIdToken(),selected);return;}
                            if(!selected.isEmpty()){accountResult(selected);return;}
                        }
                    }catch(Exception ignored){}
                    cancel("Couldn’t read the Google account. Try again.");
                }
                public void onError(GetCredentialException e){
                    if(destroyed)return;
                    signInFailure(e,alternate);
                }
            });
    }
    void authorized(AuthorizationResult auth){
        if(destroyed||pending==0)return;
        try{
            if(auth.hasResolution())startIntentSenderForResult(auth.getPendingIntent().getIntentSender(),GOOGLE,null,0,0,0);
            else if(auth.getAccessToken()!=null){
                Drive drive=new Drive(auth.getAccessToken());
                if(request.optBoolean("enableSync")){
                    SyncManager.enable(this,request.getString("account"),drive);
                    int id=pending;pending=0;request=null;reply(id,SyncManager.state(this),"");
                }else transfer(drive,null);
            }
            else cancel("Drive access wasn’t granted.");
        }catch(Exception e){cancel("Can’t open Google authorization.");}
    }
    void cancel(String why){
        aiNonce=null;
        int id=pending;pending=0;request=null;if(id!=0)reply(id,null,why);
    }
    void mic(){
        int id=pending;pending=0;request=null;
        io.execute(()->{
            try{media.record();reply(id,true,"");}
            catch(Exception e){media.cancel();fail(id,e);}
        });
    }
    @Override public void onRequestPermissionsResult(int code,String[] perms,int[] grants){
        super.onRequestPermissionsResult(code,perms,grants);
        if(code==NOTIFY&&pending!=0&&request!=null){
            int id=pending,minute=request.optInt("minute",1230);pending=0;request=null;
            boolean granted=grants.length>0&&grants[0]==PackageManager.PERMISSION_GRANTED;
            io.execute(()->{
                try{reply(id,Reminders.configure(this,granted,minute),null);}
                catch(Exception ex){fail(id,ex);}
            });
            return;
        }
        if(code==MIC&&pending!=0){
            if(!gated&&!away&&grants.length>0&&grants[0]==PackageManager.PERMISSION_GRANTED)mic();
            else cancel("Allow microphone access to record a voice note.");
        }
    }
    @Override protected void onActivityResult(int code,int status,Intent data){
        super.onActivityResult(code,status,data);
        if(auth.handle(code,status))return;
        if(gated){deferred=()->documentResult(code,status,data);return;}
        documentResult(code,status,data);
    }
    void documentResult(int code,int status,Intent data){
        if(code!=PICK && code!=GOOGLE && code!=LOCAL && code!=FOLDER)return;
        if(pending==0)return;
        if(status!=RESULT_OK||data==null){cancel("Cancelled");return;}
        try{
            if(code==GOOGLE){authorized(Identity.getAuthorizationClient(this).getAuthorizationResultFromIntent(data));return;}
            Uri uri=data.getData();
            if(uri==null||!"content".equals(uri.getScheme())){cancel("Choose a document.");return;}
            if(code==FOLDER){
                int call=pending,days=request.optInt("days");char[] pass=request.optString("pass").toCharArray();
                pending=0;request=null;
                io.execute(()->{
                    try{
                        LocalBackups.configure(this,uri,days,pass);
                        reply(call,LocalBackups.state(this),null);
                    }catch(Exception ex){fail(call,ex);}
                });
                return;
            }
            if(code==LOCAL){transfer(null,uri);return;}
            int id=pending;String purpose=request.optString("purpose");pending=0;request=null;
            io.execute(()->{try{reply(id,media.pick(uri,purpose),"");}catch(Exception ex){fail(id,ex);}});
        }catch(Exception e){cancel("Couldn’t complete authorization.");}
    }
    void transfer(Drive drive,Uri uri){
        int id=pending;pending=0;
        boolean restore=request.optBoolean("restore");char[] pass=request.optString("pass").toCharArray();request=null;
        io.execute(()->{
            File f=null;
            try{
                if(pass.length<12)throw new IOException("Use 12 or more characters.");
                Archive archive=new Archive(journal,media.temp);f=media.tmp(".kps");
                if(restore){
                    if(drive!=null)drive.download(f);
                    else try(InputStream in=getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(f)){Archive.copy(in,out);}
                    SyncManager.pause(this);AiSync.off(this);
                    archive.restore(f,pass);Widgets.refresh(this);
                }else{
                    archive.backup(f,pass);
                    if(drive!=null)throw new IOException("Drive uploads are disabled.");
                    else try(InputStream in=new FileInputStream(f);OutputStream out=getContentResolver().openOutputStream(uri,"wt")){Archive.copy(in,out);}
                }
                reply(id,true,"");
            }catch(Exception e){fail(id,e);}
            finally{Arrays.fill(pass,'\0');if(f!=null)f.delete();}
        });
    }
    @Override protected void onStart(){super.onStart();DeviceAuth.applyCapture(this,getWindow());away=false;io.execute(()->Reminders.restoreIfNeeded(getApplicationContext()));SyncManager.request(this,false);if(!auth.active())reveal();}
    @Override protected void onStop(){
        away=true;boolean relock=pending==0;
        if(DeviceAuth.enabled(this))hideJournal();
        js("window.sleepApp && sleepApp("+relock+")");web.onPause();
        io.execute(()->{
            if(ambient!=null&&ambient.isPlaying())ambient.pause();
            if(media!=null){media.stop();media.cancel();}
            if(relock&&journal!=null){journal.backgroundLock();privateSession=false;}
        });
        super.onStop();
    }
    @Override protected void onDestroy(){
        destroyed=true;auth.close();accountSignal.cancel();web.removeJavascriptInterface("Keep");web.destroy();
        io.execute(()->{if(ambient!=null)ambient.release();if(journal!=null)journal.close();});
        super.onDestroy();
    }
}
