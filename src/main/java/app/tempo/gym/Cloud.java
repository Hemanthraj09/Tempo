package app.tempo.gym;

import android.content.*;
import android.os.*;
import com.google.firebase.auth.*;
import com.google.firebase.firestore.*;
import java.util.*;
import org.json.*;

final class Cloud {
    private static final Handler main=new Handler(Looper.getMainLooper());
    private static ListenerRegistration watch;
    private static Runnable queued;
    private static int watchId;
    private static boolean running,again;
    private static String observedWhileSyncing;
    static boolean deleting;
    private static int epoch;
    static DocumentReference doc(String uid){
        return FirebaseFirestore.getInstance().collection("users").document(uid);
    }
    static void stop(){
        watchId++;
        if(watch!=null) watch.remove();
        watch=null;
    }
    static void reset(){
        stop();
        if(queued!=null) main.removeCallbacks(queued);
        queued=null;
        epoch++;
        running=again=deleting=false;
        observedWhileSyncing=null;
    }
    static boolean matches(String uid){
        FirebaseUser u=FirebaseAuth.getInstance().getCurrentUser();
        return u!=null && u.getUid().equals(uid) && u.isEmailVerified();
    }
    // Old installs have no dirty bit. Reconcile once before taking the fast path.
    static boolean pending(SharedPreferences p){
        return !p.contains("base") || p.getBoolean("cloudDirty",true);
    }
    static void start(Context c){
        start(c,false);
    }
    static void start(Context c,boolean force){
        stop();
        String id=AccountData.uid(c);
        if(id.isEmpty() || !matches(id) || deleting) return;
        Context app=c.getApplicationContext();
        int listener=watchId;
        watch=doc(id).addSnapshotListener(MetadataChanges.INCLUDE,(snap,error)->{
            if(listener!=watchId || deleting) return;
            if(error!=null) {status(app,"Cloud unavailable · retry sync");return;}
            if(snap==null || snap.getMetadata().isFromCache() || snap.getMetadata().hasPendingWrites()) return;
            Object text=snap.get("data");
            SharedPreferences p=Store.prefs(app);
            if(running){
                observedWhileSyncing=text instanceof String data?data:"";
                return;
            }
            if(pending(p) || !Objects.equals(text,p.getString("base",""))) request(app);
            else if(!"Synced".equals(p.getString("cloud",""))) status(app,"Synced");
        });
        if(force || pending(Store.prefs(app))) request(app);
    }
    static void status(Context c,String text){Store.prefs(c).edit().putString("cloud",text).apply();}
    static void request(Context c){
        if(AccountData.uid(c).isEmpty()) return;
        Context app=c.getApplicationContext();
        String id=AccountData.uid(c);
        main.post(()->{
            if(!id.equals(AccountData.uid(app)) || deleting) return;
            if(queued!=null) main.removeCallbacks(queued);
            queued=()->{queued=null;sync(app);};
            main.postDelayed(queued,250);
        });
    }
    private static void sync(Context c){
        String id=AccountData.uid(c);
        if(id.isEmpty() || deleting || !matches(id)) return;
        if(running){again=true;return;}
        int generation=epoch;
        SharedPreferences p=AccountData.local(c,id);
        try {
            JSONObject local=AccountData.read(p),base=new JSONObject(p.getString("base","{}"));
            DocumentReference ref=doc(id);
            running=true;
            observedWhileSyncing=null;
            status(c,"Syncing…");
            FirebaseFirestore.getInstance().runTransaction(tx->{
                DocumentSnapshot snap=tx.get(ref);
                try {
                    String raw=snap.getString("data");
                    // A missing document after a previous sync may indicate a
                    // deletion on another device. Never replace local data here.
                    if(!snap.exists() && base.has("visits"))
                        throw new JSONException("Missing cloud record");
                    if(snap.exists() && (raw==null || !Long.valueOf(1).equals(snap.getLong("schema"))))
                        throw new JSONException("Unknown format");
                    JSONObject remote=new JSONObject(raw==null?"{}":raw);
                    if(raw!=null) {remote.getJSONArray("visits");remote.getJSONObject("config");}
                    String merged=AccountData.merge(base,local,remote).toString();
                    if(merged.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>950000)
                        throw new JSONException("Backup too large");
                    if(!merged.equals(raw)) {
                        Map<String,Object> fields=new HashMap<>();
                        fields.put("data",merged);
                        fields.put("schema",1);
                        tx.set(ref,fields);
                    }
                    return merged;
                } catch(JSONException e){throw new IllegalStateException(e);}
            }).addOnCompleteListener(task->{
                if(generation!=epoch || !id.equals(AccountData.uid(c))) return;
                running=false;
                if(!task.isSuccessful()){
                    again=false;
                    status(c,"Sync pending · saved on this phone");
                    return;
                }
                if(observedWhileSyncing!=null && !observedWhileSyncing.equals(task.getResult())) again=true;
                try {
                    synchronized(Store.class){
                        JSONObject next=new JSONObject(task.getResult());
                        JSONObject current=AccountData.read(p);
                        // A visit may arrive while the network request is in flight.
                        boolean localEdit=!current.toString().equals(local.toString());
                        if(localEdit){
                            next=AccountData.merge(local,current,next);
                            again=true;
                        }
                        JSONObject cfg=Store.config(c),shared=next.getJSONObject("config");
                        SharedPreferences.Editor edit=p.edit();
                        boolean visitsChanged=!current.getJSONArray("visits").toString().equals(next.getJSONArray("visits").toString());
                        if(visitsChanged) edit.putString("visits",next.getJSONArray("visits").toString());
                        boolean configChanged=AccountData.sharedChanged(cfg,shared);
                        if(configChanged){
                            for(String key:AccountData.KEYS) cfg.put(key,shared.opt(key));
                            edit.putString("config",cfg.toString());
                        }
                        edit.putString("base",task.getResult()).putLong("synced",System.currentTimeMillis())
                            .putBoolean("cloudDirty",localEdit).putString("cloud",localEdit?"Syncing…":"Synced").apply();
                        if(visitsChanged || configChanged) {
                            Companion.update(c,cfg);
                            Adaptive.refresh(c);
                        }
                    }
                } catch(JSONException invalid){status(c,"Sync paused · check backup");}
                if(again){again=false;request(c);}
            });
        } catch(JSONException | RuntimeException e){running=false;status(c,"Sync paused · check backup");}
    }
    static boolean busy(){return running || queued!=null;}
}
