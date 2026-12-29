package app.tempo.gym;

import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

final class Store {
    static SharedPreferences prefs(Context c) {
        SharedPreferences session=AccountData.session(c);
        if(session.contains("uid") && AccountData.uid(c).isEmpty() && !session.getBoolean("guest",false))
            return c.getSharedPreferences("signed_out",0);
        return AccountData.local(c,AccountData.uid(c));
    }
    static JSONObject config(Context c) {
        try {return new JSONObject(prefs(c).getString("config","{}"));}
        catch(JSONException ignored){return new JSONObject();}
    }
    static boolean hasGymPin(JSONObject cfg) {
        return Math.abs(cfg.optDouble("lat",Double.NaN))<=90 &&
            Math.abs(cfg.optDouble("lng",Double.NaN))<=180;
    }
    private static JSONArray visits(Context c) throws JSONException {
        return new JSONArray(prefs(c).getString("visits","[]"));
    }
    static synchronized String snapshot(Context c) throws JSONException {
        SharedPreferences p=prefs(c);
        JSONObject cfg=config(c);
        return new JSONObject().put("config",cfg).put("visits",visits(c))
            .put("routine",hasGymPin(cfg)?Adaptive.preview(Companion.read(c,cfg),p,ZonedDateTime.now()):null)
            .put("status",FenceReceiver.status(c,cfg))
            .put("registeredAt",p.getLong("registeredAt",0))
            .put("lastEvent",p.getLong("lastEvent",0))
            .put("transition",p.getInt("transition",0))
            .put("retryAt",p.getLong("retryAt",0))
            .put("fenceError",p.getInt("fenceError",0))
            .put("notifications",Companion.allowed(c))
            .put("due",p.getLong("due",0))
            .put("skip",p.getString("skip",""))
            .put("reminderLog",new JSONArray(p.getString("reminderLog","[]")))
            .put("todayWidgets",Companion.installed(c,true).length)
            .put("weekWidgets",Companion.installed(c,false).length)
            .put("pin",android.appwidget.AppWidgetManager.getInstance(c).isRequestPinAppWidgetSupported())
            .put("active",p.getBoolean("confirmed",false) &&
                System.currentTimeMillis()-p.getLong("start",0)<VisitRule.MAX ? p.getString("open","") : "")
            .toString();
    }
    static synchronized void save(Context c,JSONObject cfg) throws JSONException {
        JSONObject old=config(c);
        // A settings form opened before pinning can still submit its old config.
        // Only restore/reset replaces a saved gym with an unpinned profile.
        if(hasGymPin(old) && !hasGymPin(cfg)) {
            for(String key:new String[]{"name","city","country","lat","lng","radius","minutes",
                    "enabled","adaptiveTracking","learnAllDay"}) cfg.put(key,old.opt(key));
        }
        boolean trackNow=Boolean.TRUE.equals(cfg.remove("trackNow"));
        boolean stopNow=Boolean.TRUE.equals(cfg.remove("stopNow"));
        boolean changed=false;
        for(String field:new String[]{"lat","lng","minutes","radius","enabled"})
            changed |= !old.optString(field).equals(cfg.optString(field));
        changed &= old.optBoolean("enabled") || cfg.optBoolean("enabled");
        SharedPreferences.Editor edit=prefs(c).edit();
        if(changed || stopNow || !Adaptive.enabled(cfg)) edit.remove("trackUntil");
        else if(trackNow) edit.putLong("trackUntil",System.currentTimeMillis()+180*VisitRule.MINUTE);
        if(changed) {
            edit.remove("start").remove("confirmed").remove("open").remove("tracking").remove("completedDay")
                .remove("lastEvent").remove("transition").remove("registeredAt")
                .remove("retryAt").remove("retryAttempts").remove("fenceError")
                .putString("version",UUID.randomUUID().toString());
        }
        boolean shared=AccountData.sharedChanged(old,cfg);
        if(shared) edit.putBoolean("cloudDirty",true);
        edit.putString("config",cfg.toString()).apply();
        boolean scheduleChanged=old.optInt("goal",4)!=cfg.optInt("goal",4)
            || !old.optString("plans").equals(cfg.optString("plans"));
        if(scheduleChanged || !old.optString("reminders").equals(cfg.optString("reminders"))
                || cfg.optJSONObject("reminders")!=null && cfg.optJSONObject("reminders").optBoolean("on")
                    && cfg.optJSONObject("reminders").optBoolean("prompt",true)
                    && prefs(c).getLong("due",0)==0)
            Companion.update(c,cfg);
        if(changed) FenceReceiver.sync(c,()->{});
        else if(scheduleChanged || trackNow || stopNow || old.optBoolean("adaptiveTracking")!=cfg.optBoolean("adaptiveTracking")
                || old.optBoolean("learnAllDay")!=cfg.optBoolean("learnAllDay")) {
            if(Adaptive.plan(c)) FenceReceiver.sync(c,()->{});
        }
        if(shared) Cloud.request(c);
    }
    static synchronized void manual(Context c,String id,JSONObject replacement) throws JSONException {
        JSONArray all=visits(c);
        for(int i=all.length()-1;i>=0;i--)
            if(id.equals(all.getJSONObject(i).getString("id"))) all.remove(i);
        if(replacement!=null) all.put(replacement);
        SharedPreferences.Editor edit=prefs(c).edit().putString("visits",all.toString()).putBoolean("cloudDirty",true);
        if(id.equals(prefs(c).getString("open",""))) edit.remove("start").remove("open").remove("confirmed");
        edit.apply();
        Companion.update(c,config(c));
        Adaptive.refresh(c);
        Cloud.request(c);
    }
    static synchronized void restore(Context c,JSONObject data) throws JSONException {
        JSONObject cfg=data.optJSONObject("config");
        if(cfg==null) cfg=new JSONObject();
        JSONArray all=data.optJSONArray("visits");
        if(all==null) all=new JSONArray();
        prefs(c).edit()
            .remove("start").remove("confirmed").remove("open").remove("tracking")
            .remove("sent").remove("due").remove("reminderLog").remove("skip").remove("trackUntil").remove("completedDay")
            .remove("lastEvent").remove("transition").remove("registeredAt")
            .remove("retryAt").remove("retryAttempts").remove("fenceError")
            .putString("version",UUID.randomUUID().toString())
            .putString("config",cfg.toString())
            .putBoolean("cloudDirty",true)
            .putString("visits",all.toString())
            .apply();
        Companion.update(c,cfg);
        FenceReceiver.sync(c,()->{});
        Cloud.request(c);
    }
    static synchronized void event(Context c,String version,int type,long now) throws JSONException {
        SharedPreferences p=prefs(c);
        JSONObject cfg=config(c);
        if(!version.equals(p.getString("version","")) || !cfg.optBoolean("enabled")) return;
        if(Adaptive.enabled(cfg)) {
            if(p.getBoolean("outside",false)) return;
            // The clock may have crossed midnight into another active window
            // before Android delivered our inexact boundary alarm.
            if(now>=p.getLong("boundary",Long.MAX_VALUE) && !Adaptive.inside(p,now)) {
                Adaptive.refresh(c);
                if(!version.equals(p.getString("version","")) || p.getBoolean("outside",false)) return;
            }
        }
        if(type!=VisitRule.ENTER && type!=VisitRule.DWELL && type!=VisitRule.EXIT) return;
        long last=p.getLong("lastEvent",0);
        if(last<=System.currentTimeMillis() && (now<last || now==last && p.getInt("transition",0)==type)) return;
        long previous=p.getLong("start",0);
        VisitRule rule=new VisitRule(previous,p.getBoolean("confirmed",false));
        int duration=rule.transition(type,now,cfg.getInt("minutes"));
        String id=previous==rule.start?p.getString("open",""):"";
        if(id.isEmpty()) id=UUID.randomUUID().toString();
        SharedPreferences.Editor edit=p.edit().putLong("lastEvent",now).putInt("transition",type);
        if(duration>0) {
            JSONArray all=visits(c);
            for(int i=all.length()-1;i>=0;i--)
                if(id.equals(all.getJSONObject(i).getString("id"))) all.remove(i);
            ZonedDateTime time=Instant.ofEpochMilli(rule.start).atZone(ZoneId.systemDefault());
            all.put(new JSONObject().put("id",id).put("name",cfg.getString("name"))
                .put("city",cfg.optString("city")).put("country",cfg.optString("country"))
                .put("day",time.toLocalDate().toString()).put("time",time.format(DateTimeFormatter.ofPattern("HH:mm",java.util.Locale.ROOT)))
                .put("mins",duration).put("auto",true).put("estimated",type!=VisitRule.EXIT));
            edit.putString("visits",all.toString()).putBoolean("cloudDirty",true);
        }
        if(type==VisitRule.EXIT || rule.start==0) edit.remove("start").remove("open").remove("confirmed");
        else edit.putLong("start",rule.start).putString("open",id).putBoolean("confirmed",rule.confirmed);
        edit.apply();
        if(type==VisitRule.EXIT && duration>0) {
            LocalDate day=Instant.ofEpochMilli(rule.start).atZone(ZoneId.systemDefault()).toLocalDate();
            if(Adaptive.enabled(cfg)) p.edit().remove("trackUntil").putString("completedDay",day.toString()).apply();
            Companion.finished(c,cfg,day,duration);
        }
        Adaptive.refresh(c);
        if(duration>0) {
            Companion.update(c,cfg);
            Cloud.request(c);
        } else if(type==VisitRule.ENTER) Companion.arrived(c);
    }
}
