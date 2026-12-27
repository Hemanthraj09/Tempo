package app.tempo.gym;

import android.app.*;
import android.content.*;
import org.json.*;
import java.time.*;
import java.util.UUID;

final class Adaptive {
    static final String WINDOW="app.tempo.gym.WINDOW";
    static boolean enabled(JSONObject cfg) {
        return cfg.optBoolean("enabled") && cfg.optBoolean("adaptiveTracking");
    }
    static boolean inside(SharedPreferences p,long now) {
        long start=p.getLong("start",0);
        return start>0 && start<=now && now-start<VisitRule.MAX;
    }
    static JSONObject preview(Training t,SharedPreferences p,ZonedDateTime now) throws JSONException {
        JSONArray days=new JSONArray();
        for(int i=0;i<7;i++) {
            Routine.Day d=Routine.predict(t,now.toLocalDate().plusDays(i));
            JSONObject item=new JSONObject().put("date",d.date.toString()).put("count",d.count)
                .put("rest",d.rest).put("average",d.average)
                .put("complete",d.date.toString().equals(p.getString("completedDay","")) && t.days.containsKey(d.date));
            if(d.arrival!=null) item.put("arrival",d.arrival.toString()).put("spread",d.spread)
                .put("from",d.start(now.getZone()).toInstant().toEpochMilli())
                .put("to",d.end(now.getZone()).toInstant().toEpochMilli());
            days.put(item);
        }
        return new JSONObject().put("days",days).put("until",p.getLong("trackUntil",0))
            .put("boundary",p.getLong("boundary",0));
    }
    // Recompute from current data on every boundary. Never trust a broadcast
    // to turn on tracking for a previous pin, schedule or signed-out profile.
    static boolean plan(Context c) {
        synchronized(Store.class) {
            return schedule(c,Store.config(c));
        }
    }
    private static boolean schedule(Context c,JSONObject cfg) {
        SharedPreferences p=Store.prefs(c);
        boolean active=true;
        long boundary=0;
        if(enabled(cfg)) {
            try {
                Routine.Window w=new Routine.Window(ZonedDateTime.now(),Companion.read(c,cfg),
                    cfg.optBoolean("learnAllDay"),p.getLong("trackUntil",0),p.getLong("start",0),
                    p.getString("completedDay",""));
                active=w.active;
                boundary=w.boundary;
            } catch(JSONException e) {
                active=false;
                boundary=System.currentTimeMillis()+60*VisitRule.MINUTE;
            }
        }
        AlarmManager manager=c.getSystemService(AlarmManager.class);
        PendingIntent alarm=PendingIntent.getBroadcast(c,5,new Intent(c,FenceReceiver.class).setAction(WINDOW),
            PendingIntent.FLAG_IMMUTABLE | (boundary==0?PendingIntent.FLAG_NO_CREATE:PendingIntent.FLAG_UPDATE_CURRENT));
        if(boundary!=0) manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,boundary,alarm);
        else if(alarm!=null) manager.cancel(alarm);
        boolean outside=!active;
        boolean changed=p.getBoolean("outside",false)!=outside;
        SharedPreferences.Editor edit=p.edit().putBoolean("outside",outside).putLong("boundary",boundary);
        if(changed) {
            edit.putString("version",UUID.randomUUID().toString()).remove("tracking")
                .remove("retryAt").remove("retryAttempts").remove("fenceError").remove("registeredAt");
        }
        if(!active) edit.remove("start").remove("confirmed").remove("open");
        edit.apply();
        return changed;
    }
    static void refresh(Context c) {
        JSONObject cfg=Store.config(c);
        if(enabled(cfg) && plan(c)) FenceReceiver.sync(c,()->{});
    }
}
