package app.tempo.gym;

import android.content.*;
import org.json.*;
import java.util.*;

final class AccountData {
    static final String[] KEYS={"goal","plans","reminders","onboarded","profile"};
    static boolean sharedChanged(JSONObject before,JSONObject after) {
        for(String key:KEYS) if(!same(before.opt(key),after.opt(key))) return true;
        return false;
    }
    static SharedPreferences session(Context c){return c.getSharedPreferences("session",0);}
    static String uid(Context c){return session(c).getString("uid","");}
    static SharedPreferences local(Context c,String uid){
        return c.getSharedPreferences(uid.isEmpty()?"tempo":"user_"+uid,0);
    }
    static JSONObject read(SharedPreferences p) throws JSONException {
        JSONObject cfg=new JSONObject(p.getString("config","{}"));
        return new JSONObject().put("visits",new JSONArray(p.getString("visits","[]")))
            .put("config",new JSONObject(cfg,KEYS));
    }
    static void copyGuest(Context c,String uid) throws JSONException {
        if(uid.isEmpty()) throw new IllegalArgumentException();
        SharedPreferences guest=local(c,""),user=local(c,uid);
        if(user.getBoolean("imported",false)) return;
        JSONObject cfg=new JSONObject(user.getString("config","{}"));
        JSONObject old=new JSONObject(guest.getString("config","{}"));
        for(Iterator<String> keys=old.keys();keys.hasNext();) {
            String k=keys.next();
            if(!cfg.has(k)) cfg.put(k,old.get(k));
        }
        Map<String,JSONObject> rows=rows(read(user));
        for(var e:rows(read(guest)).entrySet()) rows.putIfAbsent(e.getKey(),e.getValue());
        SharedPreferences.Editor edit=user.edit().putString("config",cfg.toString()).putBoolean("cloudDirty",true)
            .putString("visits",new JSONArray(rows.values()).toString()).putBoolean("imported",true);
        if(guest.contains("open") && !user.contains("open") &&
                old.optString("lat").equals(cfg.optString("lat")) && old.optString("lng").equals(cfg.optString("lng")))
            edit.putString("open",guest.getString("open","")).putLong("start",guest.getLong("start",0))
                .putBoolean("confirmed",guest.getBoolean("confirmed",false));
        if(!edit.commit()) throw new IllegalStateException("Could not save migration");
    }
    private static Map<String,JSONObject> rows(JSONObject data) throws JSONException {
        Map<String,JSONObject> result=new LinkedHashMap<>();
        JSONArray list=data.optJSONArray("visits");
        for(int i=0;list!=null && i<list.length();i++){
            JSONObject row=list.getJSONObject(i);
            String id=row.getString("id");
            if(result.put(id,row)!=null) throw new JSONException("Duplicate visit ID");
        }
        return result;
    }
    private static boolean same(Object a,Object b){return Objects.equals(String.valueOf(a),String.valueOf(b));}
    // Apply only local changes since the last acknowledged snapshot to the
    // latest server state. A new device has no baseline and cannot delete rows.
    static JSONObject merge(JSONObject base,JSONObject local,JSONObject remote) throws JSONException {
        Map<String,JSONObject> result=rows(remote),before=rows(base),now=rows(local);
        for(var e:before.entrySet()) if(!now.containsKey(e.getKey()) && same(result.get(e.getKey()),e.getValue()))
            result.remove(e.getKey());
        for(var e:now.entrySet()){
            String id=e.getKey();
            if(!before.containsKey(id)) result.putIfAbsent(id,e.getValue());
            else if(!same(before.get(id),e.getValue())) result.put(id,e.getValue());
        }
        JSONObject cfg=new JSONObject(),prior=base.optJSONObject("config"),server=remote.optJSONObject("config");
        JSONObject current=local.getJSONObject("config");
        for(String k:KEYS) {
            Object value=server==null?null:server.opt(k);
            if(prior==null ? value==null : !same(prior.opt(k),current.opt(k))) value=current.opt(k);
            cfg.put(k,value);
        }
        return new JSONObject().put("visits",new JSONArray(result.values())).put("config",cfg);
    }
}
