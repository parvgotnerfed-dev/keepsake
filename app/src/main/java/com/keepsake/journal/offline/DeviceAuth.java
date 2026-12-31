package com.keepsake.journal.offline;

import android.app.*;
import android.content.*;
import android.hardware.biometrics.*;
import android.os.*;
import java.util.function.Consumer;

/** A null result means Android authenticated the device owner. */
final class DeviceAuth {
    private static final int CONFIRM=54;
    private final Activity host;
    private CancellationSignal signal;
    private Consumer<String> callback;
    DeviceAuth(Activity host){this.host=host;}
    static boolean enabled(Context c){return Skin.settings(c).getBoolean("lock",false);}
    static boolean captureAllowed(Context c){return Skin.settings(c).getBoolean("captureAllowed",true);}
    static void applyCapture(Context c,android.view.Window window){
        int flag=android.view.WindowManager.LayoutParams.FLAG_SECURE;
        if(captureAllowed(c))window.clearFlags(flag);
        else window.addFlags(flag);
    }
    boolean active(){return callback!=null;}
    void prompt(String title,Consumer<String> result){
        if(active()){result.accept("Finish the authentication request first.");return;}
        callback=result;
        try{
            KeyguardManager kg=host.getSystemService(KeyguardManager.class);
            if(!kg.isDeviceSecure()){finish("Set a phone screen lock first.");return;}
            if(Build.VERSION.SDK_INT>=30)biometric(title);
            else host.startActivityForResult(kg.createConfirmDeviceCredentialIntent(title,"Use your screen lock"),CONFIRM);
        }catch(Exception e){finish("Device authentication is unavailable.");}
    }
    @androidx.annotation.RequiresApi(30)
    private void biometric(String title){
        signal=new CancellationSignal();
        new BiometricPrompt.Builder(host).setTitle(title)
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG |
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL)
            .build().authenticate(signal,host.getMainExecutor(),new BiometricPrompt.AuthenticationCallback(){
                @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r){finish(null);}
                @Override public void onAuthenticationError(int error,CharSequence reason){finish(reason.toString());}
            });
    }
    boolean handle(int code,int status){
        if(code!=CONFIRM)return false;
        finish(status==Activity.RESULT_OK?null:"Authentication cancelled.");return true;
    }
    private void finish(String reason){
        Consumer<String> result=callback;callback=null;signal=null;
        if(result!=null&&!host.isDestroyed())result.accept(reason);
    }
    void close(){callback=null;if(signal!=null)signal.cancel();}
}
