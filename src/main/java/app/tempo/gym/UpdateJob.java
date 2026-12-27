package app.tempo.gym;

import android.Manifest;
import android.app.*;
import android.app.job.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.*;
import java.util.concurrent.*;

public final class UpdateJob extends JobService {
    static final int ID=1101;
    static final String SHOW="app.tempo.gym.SHOW_UPDATE";
    static final long DAY=86400000L;
    static final ExecutorService worker=Executors.newSingleThreadExecutor();
    private JobParameters running;
    static SharedPreferences prefs(Context c) {return c.getSharedPreferences("updates",MODE_PRIVATE);}
    static String version(Context c) {
        try {return c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionName;}
        catch(PackageManager.NameNotFoundException e){throw new IllegalStateException(e);}
    }
    static void schedule(Context c) {
        JobScheduler jobs=c.getSystemService(JobScheduler.class);
        if(jobs.getPendingJob(ID)==null) {
            jobs.schedule(new JobInfo.Builder(ID,new ComponentName(c,UpdateJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPeriodic(DAY).setPersisted(true).build());
        }
    }
    static boolean due(SharedPreferences p,long now) {
        long checked=p.getLong("checked",0),tried=p.getLong("tried",0);
        return (checked==0 || now<checked || now-checked>=DAY)
            && (tried==0 || now<tried || now-tried>=3600000L);
    }
    static boolean snoozed(SharedPreferences p,String tag,long now) {
        long until=p.getLong("until",0);
        return tag.equals(p.getString("later","")) && until>now && until-now<=DAY;
    }
    // Called only by the serial worker. Cache metadata, never an install decision.
    static Release check(Context c,boolean manual) throws Exception {
        SharedPreferences p=prefs(c);
        long now=System.currentTimeMillis();
        String installed=version(c);
        if(!manual && !due(p,now)) {
            String tag=p.getString("tag","");
            if(!Release.newer(tag,installed)) return null;
            return new Release(tag,p.getString("notes",""),p.getString("digest",""),p.getInt("size",0));
        }
        p.edit().putLong("tried",now).apply();
        Release r=Release.latest();
        p.edit().putString("tag",r.tag).putString("notes",r.notes).putString("digest",r.digest)
            .putInt("size",r.size).putLong("checked",now).apply();
        if(Release.newer(r.tag,installed)) return r;
        c.getSystemService(NotificationManager.class).cancel(ID);
        return null;
    }
    static void notifyAvailable(Context c,Release r) {
        SharedPreferences p=prefs(c);
        if(r==null || snoozed(p,r.tag,System.currentTimeMillis()) || r.tag.equals(p.getString("notified",""))) return;
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        if(!nm.areNotificationsEnabled() || (Build.VERSION.SDK_INT>=33 &&
            c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)) return;
        nm.createNotificationChannel(new NotificationChannel("updates","App updates",NotificationManager.IMPORTANCE_LOW));
        if(nm.getNotificationChannel("updates").getImportance()==NotificationManager.IMPORTANCE_NONE) return;
        PendingIntent view=PendingIntent.getActivity(c,ID,new Intent(c,MainActivity.class)
            .setAction(SHOW).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        nm.notify(ID,new Notification.Builder(c,"updates").setSmallIcon(R.drawable.notification)
            .setContentTitle("Tempo "+r.tag+" is available").setContentText("See what’s new and update Tempo.")
            .setContentIntent(view).setAutoCancel(true).build());
        p.edit().putString("notified",r.tag).apply();
    }
    @Override public boolean onStartJob(JobParameters params) {
        running=params;
        Context app=getApplicationContext();
        worker.execute(()->{
            try {notifyAvailable(app,check(app,false));}
            catch(Exception ignored) { /* Offline or transient GitHub error. Retry on a future resume. */ }
            new Handler(Looper.getMainLooper()).post(()->{
                if(running==params){running=null;jobFinished(params,false);}
            });
        });
        return true;
    }
    @Override public boolean onStopJob(JobParameters params) {
        running=null;
        return true;
    }
}
