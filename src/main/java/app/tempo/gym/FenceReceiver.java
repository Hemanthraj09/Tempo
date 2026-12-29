package app.tempo.gym;

import android.Manifest;
import android.app.PendingIntent;
import android.app.AlarmManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.location.LocationManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import androidx.core.location.LocationManagerCompat;
import com.google.android.gms.location.*;
import org.json.*;

public final class FenceReceiver extends BroadcastReceiver {
    private static final String ACTION="app.tempo.gym.FENCE";
    private static final String RETRY="app.tempo.gym.RETRY";
    private static final int[] RETRY_MINUTES={5,15,60,180};
    private static final Handler main=new Handler(Looper.getMainLooper());
    private static final java.util.List<Runnable> waiting=new java.util.ArrayList<>();
    private static boolean busy;
    private static int attemptId;
    static boolean precise(Context c) {
        return c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED;
    }
    static boolean always(Context c) {
        return Build.VERSION.SDK_INT<29 ||
            c.checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION)==PackageManager.PERMISSION_GRANTED;
    }
    static String status(Context c, JSONObject cfg) {
        if(!Store.hasGymPin(cfg)) return "setup";
        if(!cfg.optBoolean("enabled")) return "paused";
        if(!precise(c)) return "precise";
        if(!always(c)) return "background";
        if(Adaptive.enabled(cfg) && Store.prefs(c).getBoolean("outside",false)) return "scheduled";
        LocationManager lm=c.getSystemService(LocationManager.class);
        if(!LocationManagerCompat.isLocationEnabled(lm)) return "gps";
        return Store.prefs(c).getString("tracking","pending");
    }
    private static PendingIntent retryIntent(Context c) {
        return PendingIntent.getBroadcast(c,4,new Intent(c,FenceReceiver.class).setAction(RETRY),PendingIntent.FLAG_IMMUTABLE);
    }
    static void failed(Context c,String version,int code) {
        SharedPreferences p=Store.prefs(c);
        if(!version.equals(p.getString("version","")) || !Store.config(c).optBoolean("enabled")) return;
        int attempt=p.getInt("retryAttempts",0);
        c.getSystemService(AlarmManager.class).cancel(retryIntent(c));
        SharedPreferences.Editor edit=p.edit().putString("tracking","error").putInt("fenceError",code).remove("retryAt");
        if(attempt<RETRY_MINUTES.length && precise(c) && always(c)) {
            long when=System.currentTimeMillis()+RETRY_MINUTES[attempt]*60000L;
            c.getSystemService(AlarmManager.class).set(AlarmManager.RTC,when,retryIntent(c));
            edit.putInt("retryAttempts",attempt+1).putLong("retryAt",when);
        }
        edit.apply();
    }
    static void resume(Context c) {
        JSONObject cfg=Store.config(c);
        if(!cfg.optBoolean("enabled")) return;
        SharedPreferences p=Store.prefs(c);
        if(Adaptive.enabled(cfg) && p.getLong("boundary",0)<=System.currentTimeMillis()
                && Adaptive.plan(c)) {sync(c,()->{});return;}
        String s=status(c,cfg);
        if(s.equals("scheduled")) return;
        if(s.equals("error") && Store.prefs(c).getLong("retryAt",0)>System.currentTimeMillis()) return;
        if(s.equals("pending") || s.equals("error") ||
                (s.equals("active") && fenceIntent(c,PendingIntent.FLAG_NO_CREATE)==null)) sync(c,()->{});
        else if(!s.equals("active")) Store.prefs(c).edit().remove("tracking").apply();
    }
    private static PendingIntent fenceIntent(Context c,int mode) {
        int flags=mode | (Build.VERSION.SDK_INT>=31?PendingIntent.FLAG_MUTABLE:0);
        return PendingIntent.getBroadcast(c,0,new Intent(c,FenceReceiver.class).setAction(ACTION),flags);
    }
    // Permission callbacks, the WebView bridge and boot can overlap. Finish
    // one remove/add sequence before applying the most recent configuration.
    static void sync(Context context,Runnable done) {
        Context c=context.getApplicationContext();
        if(Looper.myLooper()!=Looper.getMainLooper()) {
            main.post(()->sync(c,done));
            return;
        }
        waiting.add(done);
        if(busy) return;
        busy=true;
        register(c);
    }
    private static void register(Context c) {
        int token=++attemptId;
        SharedPreferences p=Store.prefs(c);
        JSONObject cfg=Store.config(c);
        Adaptive.plan(c);
        String version=p.getString("version","");
        c.getSystemService(AlarmManager.class).cancel(retryIntent(c));
        p.edit().putString("tracking","pending").remove("retryAt").apply();
        String initial=status(c,cfg);
        Runnable done=()->{
            if(token!=attemptId) return;
            ++attemptId;
            if(p!=Store.prefs(c) || !version.equals(p.getString("version","")) ||
                    (!initial.equals("pending") && status(c,Store.config(c)).equals("pending"))) {
                register(c);
                return;
            }
            busy=false;
            java.util.List<Runnable> callbacks=new java.util.ArrayList<>(waiting);
            waiting.clear();
            for(Runnable callback:callbacks) callback.run();
        };
        // Don't hold a boot broadcast or block subsequent repairs if Play
        // services stops answering. Ignore any late result of this request.
        main.postDelayed(()->{
            if(token!=attemptId) return;
            failed(c,version,-1);
            done.run();
        },8000);
        try {
            GeofencingClient client=LocationServices.getGeofencingClient(c);
            PendingIntent intent=fenceIntent(c,PendingIntent.FLAG_UPDATE_CURRENT);
            if(!"pending".equals(initial)) {
                if("gps".equals(initial)) failed(c,version,GeofenceStatusCodes.GEOFENCE_NOT_AVAILABLE);
                client.removeGeofences(intent).addOnCompleteListener(task->{
                    if(token==attemptId && "scheduled".equals(initial)) {
                        if(task.isSuccessful()) p.edit().putString("tracking","scheduled").apply();
                        else failed(c,version,-1);
                    }
                    done.run();
                });
                return;
            }
            Geofence fence=new Geofence.Builder().setRequestId(version)
                .setCircularRegion(cfg.getDouble("lat"),cfg.getDouble("lng"),cfg.getInt("radius"))
                .setLoiteringDelay(cfg.getInt("minutes")*60000)
                .setNotificationResponsiveness(120_000)
                .setExpirationDuration(Geofence.NEVER_EXPIRE)
                .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER | Geofence.GEOFENCE_TRANSITION_DWELL | Geofence.GEOFENCE_TRANSITION_EXIT)
                .build();
            GeofencingRequest request=new GeofencingRequest.Builder().addGeofence(fence)
                .setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER | GeofencingRequest.INITIAL_TRIGGER_DWELL).build();
            client.removeGeofences(intent).addOnCompleteListener(removed->{
                if(token!=attemptId) return;
                if(p!=Store.prefs(c) || !version.equals(p.getString("version",""))) {done.run();return;}
                try {
                    client.addGeofences(request,intent).addOnCompleteListener(task->{
                        if(token!=attemptId) return;
                        if(p==Store.prefs(c) && version.equals(p.getString("version",""))) {
                            if(task.isSuccessful()) {
                                p.edit().putString("tracking","active").putLong("registeredAt",System.currentTimeMillis())
                                    .remove("retryAttempts").remove("retryAt").remove("fenceError").apply();
                            } else failed(c,version,task.getException() instanceof com.google.android.gms.common.api.ApiException api
                                ?api.getStatusCode():-1);
                        }
                        done.run();
                    });
                } catch(SecurityException | IllegalArgumentException e) {failed(c,version,-1);done.run();}
            });
        } catch(JSONException | IllegalArgumentException | SecurityException e) {
            failed(c,version,-1);
            done.run();
        }
    }
    @Override public void onReceive(Context c,Intent intent) {
        if(Adaptive.WINDOW.equals(intent.getAction()) || Intent.ACTION_TIME_CHANGED.equals(intent.getAction())
                || Intent.ACTION_TIMEZONE_CHANGED.equals(intent.getAction())) {
            JSONObject cfg=Store.config(c);
            if(Adaptive.enabled(cfg) && Adaptive.plan(c)) {
                PendingResult result=goAsync();
                sync(c,result::finish);
            }
            return;
        }
        if(RETRY.equals(intent.getAction()) || Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction()) ||
           Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction())) {
            if(!Store.config(c).optBoolean("enabled")) return;
            if(!RETRY.equals(intent.getAction())) Store.prefs(c).edit().remove("retryAttempts").apply();
            PendingResult result=goAsync();
            sync(c,result::finish);
            return;
        }
        if(!ACTION.equals(intent.getAction())) return;
        GeofencingEvent e=GeofencingEvent.fromIntent(intent);
        if(e==null || e.hasError()) {
            failed(c,Store.prefs(c).getString("version",""),e==null?-1:e.getErrorCode());
            return;
        }
        if(e.getTriggeringGeofences()==null) return;
        long eventTime=System.currentTimeMillis();
        android.location.Location fix=e.getTriggeringLocation();
        if(fix!=null && e.getGeofenceTransition()!=VisitRule.DWELL) {
            long age=(SystemClock.elapsedRealtimeNanos()-fix.getElapsedRealtimeNanos())/1_000_000L;
            if(age>0 && age<=5*VisitRule.MINUTE) {
                long previous=Store.prefs(c).getLong("lastEvent",0);
                if(eventTime-age>=previous) eventTime-=age;
            }
        }
        for(Geofence f:e.getTriggeringGeofences()) {
            try {Store.event(c,f.getRequestId(),e.getGeofenceTransition(),eventTime);}
            catch(JSONException failure) {failed(c,f.getRequestId(),-1);}
        }
        // A qualifying EXIT can start asynchronous fence removal.
        if(busy) {
            PendingResult result=goAsync();
            waiting.add(result::finish);
        }
    }
}
