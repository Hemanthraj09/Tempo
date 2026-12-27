package app.tempo.gym;

import android.Manifest;
import android.app.*;
import android.appwidget.AppWidgetManager;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;
import android.widget.RemoteViews;
import org.json.*;
import java.time.*;

public final class Companion extends BroadcastReceiver {
    private static final String ALERT="app.tempo.gym.TRAIN";
    private static final String ROLLOVER="app.tempo.gym.ROLLOVER";
    static PendingIntent pinCallback(Context c) {
        return PendingIntent.getBroadcast(c,3,new Intent(c,Companion.class).setAction(ROLLOVER),
            PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
    }
    static final String CHANNEL="training";
    private static final int NOTICE=37;

    static boolean allowed(Context c) {
        if(Build.VERSION.SDK_INT>=33 && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
            return false;
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        NotificationChannel channel=nm.getNotificationChannel(CHANNEL);
        return nm.areNotificationsEnabled() && (channel==null || channel.getImportance()!=NotificationManager.IMPORTANCE_NONE);
    }
    static Training read(Context c,JSONObject cfg) throws JSONException {
        Training t=new Training();
        t.goal=cfg.optInt("goal",4);
        JSONArray versions=cfg.optJSONArray("plans");
        for(int n=versions==null?-1:versions.length()-1;n>=0;n--) {
            try {
                JSONObject p=versions.getJSONObject(n);
                LocalDate start=LocalDate.parse(p.getString("from"));
                if(start.isAfter(LocalDate.now())) continue;
                for(int i=0;i<7;i++) t.slots[i]=p.getJSONArray("slots").getString(i);
                t.from=start;
                t.carry=p.optBoolean("carry");
                t.offset=Math.max(0,p.optInt("offset"));
                break;
            } catch(JSONException | DateTimeException badPlan) {
                android.util.Log.w("Tempo","Skipping invalid imported plan");
            }
        }
        JSONObject prefs=cfg.optJSONObject("reminders");
        if(prefs!=null) {
            t.adaptive=prefs.optBoolean("adaptive");
            t.late=prefs.optBoolean("late");
            t.weekly=prefs.optBoolean("weekly",true);
            t.comeback=prefs.optBoolean("comeback",true);
            if(prefs.optBoolean("quiet")) {
                try {
                    t.quietFrom=LocalTime.parse(prefs.optString("quietFrom","22:00"));
                    t.quietTo=LocalTime.parse(prefs.optString("quietTo","07:00"));
                } catch(DateTimeException ignored) { /* Invalid imported setting. */ }
            }
            try { t.fallback=LocalTime.parse(prefs.optString("time","17:30")); }
            catch(DateTimeException ignored) { /* Keep the default for legacy imports. */ }
        }
        JSONArray visits=new JSONArray(Store.prefs(c).getString("visits","[]"));
        for(int i=0;i<visits.length();i++) {
            try {
                JSONObject v=visits.getJSONObject(i);
                t.add(LocalDate.parse(v.getString("day")),LocalTime.parse(v.getString("time")),v.getInt("mins"),v.optBoolean("estimated"));
            } catch(JSONException | DateTimeException badRow) {
                android.util.Log.w("Tempo","Skipping invalid imported session");
            }
        }
        return t;
    }
    private static PendingIntent launch(Context c) {
        return PendingIntent.getActivity(c,0,new Intent(c,MainActivity.class)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE);
    }
    private static PendingIntent alarm(Context c,int flags) {
        return PendingIntent.getBroadcast(c,1,new Intent(c,Companion.class).setAction(ALERT),
            PendingIntent.FLAG_IMMUTABLE|flags);
    }
    private static boolean alertsOn(Context c,JSONObject cfg) {
        JSONObject prefs=cfg.optJSONObject("reminders");
        return prefs!=null && prefs.optBoolean("on") && allowed(c);
    }
    private static boolean remindersOn(Context c,JSONObject cfg) {
        return alertsOn(c,cfg) && cfg.optJSONObject("reminders").optBoolean("prompt",true);
    }
    private static SharedPreferences refreshedStore;
    private static LocalDate refreshedDay;
    private static boolean refreshedAlerts;
    // A cold process must repair alarms. Warm resumes only need to handle
    // permission changes, a day boundary, or a missed reminder deadline.
    static synchronized boolean resume(Context c,JSONObject cfg) {
        SharedPreferences p=Store.prefs(c);
        boolean alerts=remindersOn(c,cfg);
        if(p==refreshedStore && LocalDate.now().equals(refreshedDay) && alerts==refreshedAlerts
                && (!alerts || p.getLong("due",0)>System.currentTimeMillis())) return false;
        update(c,cfg);
        return true;
    }
    static void update(Context c,JSONObject cfg) { sync(c,cfg,true,true); }
    static boolean refreshWidgets(Context c) { return sync(c,Store.config(c),true,false); }

    private static boolean post(Context c,int id,String title,String message) {
        if(!allowed(c)) return false;
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        try {
            nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Training reminders",NotificationManager.IMPORTANCE_DEFAULT));
            if(Build.VERSION.SDK_INT>=33 && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
                return false;
            nm.notify(id,new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.notification)
                .setContentTitle(title).setContentText(message)
                .setStyle(new Notification.BigTextStyle().bigText(message))
                .setVisibility(Notification.VISIBILITY_PRIVATE).setAutoCancel(true)
                .setTimeoutAfter(id==NOTICE?3*60*60*1000L:60000L).setContentIntent(launch(c)).build());
            return true;
        } catch(SecurityException blocked) { return false; }
    }
    static void arrived(Context c) {
        c.getSystemService(NotificationManager.class).cancel(NOTICE);
    }
    static void finished(Context c,JSONObject cfg,LocalDate day,int minutes) throws JSONException {
        if(!alertsOn(c,cfg)) return;
        JSONObject prefs=cfg.getJSONObject("reminders");
        if(!prefs.optBoolean("summary") && !prefs.optBoolean("changes")) return;
        Training t=read(c,cfg);
        if(t.quiet(LocalTime.now())) return;
        SharedPreferences p=Store.prefs(c);
        String today=LocalDate.now().toString();
        if(today.equals(p.getString("recapSent",""))) return;
        String message=prefs.optBoolean("summary")?minutes+" min at the gym · "+
            t.weekCount(day)+" of "+t.goal+" days this week.":"";
        String key="change"+day.getDayOfWeek();
        boolean changed=false;
        if(prefs.optBoolean("changes")) {
            Routine.Day next=Routine.predict(t,day.plusWeeks(1));
            Routine.Day old=Routine.predict(t,day.minusWeeks(2));
            if(next.arrival!=null && old.arrival!=null &&
                    Math.abs(Duration.between(old.arrival,next.arrival).toMinutes())>=90 &&
                    day.toEpochDay()-p.getLong(key,0)>=28) {
                message+=(message.isEmpty()?"":" ")+"New usual start on "+
                    day.getDayOfWeek().getDisplayName(java.time.format.TextStyle.FULL,java.util.Locale.ENGLISH)+
                    "s around "+next.arrival+".";
                changed=true;
            }
        }
        if(!message.isEmpty() && post(c,NOTICE+2,"Tempo · Workout complete",message)) {
            SharedPreferences.Editor edit=p.edit().putString("recapSent",today);
            if(changed) edit.putLong(key,day.toEpochDay());
            edit.apply();
        }
    }
    static boolean test(Context c) {
        return post(c,NOTICE+1,"Tempo · Test reminder","Your training notifications are working.");
    }
    static int[] installed(Context c,boolean today) {
        return AppWidgetManager.getInstance(c).getAppWidgetIds(
            new ComponentName(c,today?TodayWidget.class:WeekWidget.class));
    }

    // One rollover alarm shared by all widget instances. RTC lets Android
    // defer until the device wakes. No widget means no rollover alarm.
    private static void rollover(Context c,AlarmManager manager,ZonedDateTime now,boolean daily,boolean weekly) {
        ZonedDateTime next=Training.nextWidgetChange(now,daily,weekly);
        Intent intent=new Intent(c,Companion.class).setAction(ROLLOVER);
        PendingIntent alarm=PendingIntent.getBroadcast(c,2,intent,PendingIntent.FLAG_IMMUTABLE |
                (next==null?PendingIntent.FLAG_NO_CREATE:PendingIntent.FLAG_UPDATE_CURRENT));
        if(next!=null) manager.set(AlarmManager.RTC,next.toInstant().toEpochMilli(),alarm);
        else if(alarm!=null) {manager.cancel(alarm);alarm.cancel();}
    }
    private static synchronized boolean sync(Context c,JSONObject cfg,boolean draw,boolean reminders) {
        ZonedDateTime now=ZonedDateTime.now();
        AlarmManager manager=c.getSystemService(AlarmManager.class);
        SharedPreferences store=Store.prefs(c);
        Training data=null;
        boolean ok=true;
        if(reminders) {
            try {
                if(remindersOn(c,cfg)) {
                    data=read(c,cfg);
                    schedule(c,manager,store,data,now);
                } else {
                    PendingIntent old=alarm(c,PendingIntent.FLAG_NO_CREATE);
                    if(old!=null) {manager.cancel(old);old.cancel();}
                    c.getSystemService(NotificationManager.class).cancel(NOTICE);
                    if(!alertsOn(c,cfg)) c.getSystemService(NotificationManager.class).cancel(NOTICE+2);
                    store.edit().remove("due").remove("skip").apply();
                }
            } catch(JSONException | RuntimeException failure) {
                store.edit().remove("due").putString("skip","Could not schedule. Save to retry.").apply();
                android.util.Log.w("Tempo","Reminder update failed",failure);
                ok=false;
            }
        }
        if(draw) {
            try {
                int[] daily=installed(c,true),weekly=installed(c,false);
                store.edit().putString("widgetCounts",daily.length+"/"+weekly.length).apply();
                rollover(c,manager,now,daily.length>0,weekly.length>0);
                if(daily.length+weekly.length>0)
                    widgets(c,data==null?read(c,cfg):data,now.toLocalDate(),daily,weekly);
            } catch(JSONException | RuntimeException failure) {
                android.util.Log.w("Tempo","Widget refresh failed",failure);
                ok=false;
            }
        }
        if(!ok) refreshedStore=null;
        else if(draw && reminders){
            refreshedStore=store;
            refreshedDay=now.toLocalDate();
            refreshedAlerts=remindersOn(c,cfg);
        }
        return ok;
    }
    private static void schedule(Context c,AlarmManager manager,SharedPreferences store,Training t,ZonedDateTime now)
            throws JSONException {
        LocalDate day=now.toLocalDate();
        String sent=store.getString("sent","");
        boolean inside=Adaptive.inside(store,now.toInstant().toEpochMilli());
        if(!t.shouldRemind(day) || inside) arrived(c);
        if(!inside && t.due(now,store.getLong("due",0),sent) && post(c,NOTICE,"Tempo · Your training plan",t.message(day))) {
            sent=day.toString();
            JSONArray log=new JSONArray(store.getString("reminderLog","[]"));
            while(log.length()>=5) log.remove(0);
            log.put(now.toInstant().toEpochMilli());
            store.edit().putString("sent",sent).putString("reminderLog",log.toString()).apply();
        }
        ZonedDateTime next=t.next(now,sent);
        long due=next==null?0:next.toInstant().toEpochMilli();
        PendingIntent operation=alarm(c,PendingIntent.FLAG_UPDATE_CURRENT);
        if(next==null) manager.cancel(operation);
        else manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,due,operation);
        store.edit().putLong("due",due).putString("skip",inside?"In gym area":t.skipReason(day,sent)).apply();
    }
    @Override public void onReceive(Context c,Intent intent) {
        String action=intent.getAction();
        if(ROLLOVER.equals(action)) refreshWidgets(c);
        else if(ALERT.equals(action)) sync(c,Store.config(c),false,true);
        else update(c,Store.config(c));
    }
    private static void widgets(Context c,Training t,LocalDate day,int[] dayIds,int[] weekIds) {
        AppWidgetManager manager=AppWidgetManager.getInstance(c);
        int week=t.weekCount(day);
        String workout=dayIds.length==0?null:t.workout(day);
        String title=workout==null?"Today's plan":workout.isEmpty()?"Rest day":workout;
        if(t.days.containsKey(day)) title=workout==null||workout.isEmpty()?"Visit recorded":title+" ✓";
        int next=t.nextHours();
        for(boolean daily:new boolean[]{true,false}) {
            int[] ids=daily?dayIds:weekIds;
            if(ids.length==0) continue;
            RemoteViews v=new RemoteViews(c.getPackageName(),daily?R.layout.today_widget:R.layout.week_widget);
            v.setTextViewText(R.id.heading,daily?"TEMPO   /   TODAY":"TEMPO   /   THIS WEEK");
            v.setTextViewText(R.id.amount,daily?title:week+" / "+t.goal+" days");
            v.setTextViewText(R.id.detail,daily?t.total/60+"h "+t.total%60+"m · Next "+next+"h":
                t.weekRemaining(day));
            v.setProgressBar(R.id.bar,daily?next*60:t.goal,daily?t.total:Math.min(week,t.goal),false);
            for(int id:new int[]{R.id.heading,R.id.amount,R.id.detail}) v.setTextColor(id,daily?0xff191a18:0xffffffff);
            v.setOnClickPendingIntent(R.id.panel,launch(c));
            manager.updateAppWidget(ids,v);
        }
    }
}
