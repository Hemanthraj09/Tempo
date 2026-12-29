package app.tempo.gym;

import android.app.*;
import android.appwidget.AppWidgetManager;
import android.content.*;
import android.widget.TextView;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAppWidgetManager;
import java.time.*;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35)
public class AndroidFlowTest {
    private Application app;
    private SharedPreferences prefs;

    @Before public void setup() {
        app=RuntimeEnvironment.getApplication();
        prefs=Store.prefs(app);
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS);
    }
    @Test public void guestCopyIsNonDestructiveIdempotentAndIsolated() throws Exception {
        String original="[{\"id\":\"guest\",\"mins\":45},{\"id\":\"both\",\"mins\":10}]";
        prefs.edit().putString("visits",original).putString("config","{\"lat\":12.3,\"lng\":44.5,\"goal\":6}").apply();
        SharedPreferences a=AccountData.local(app,"alice");
        a.edit().putString("visits","[{\"id\":\"both\",\"mins\":60}]").apply();
        AccountData.copyGuest(app,"alice");
        AccountData.copyGuest(app,"alice");
        assertEquals(original,prefs.getString("visits",""));
        JSONObject cloud=AccountData.read(a);
        assertEquals(2,cloud.getJSONArray("visits").length());
        assertEquals(60,cloud.getJSONArray("visits").getJSONObject(0).getInt("mins"));
        assertFalse(cloud.getJSONObject("config").has("lat"));
        assertEquals(6,cloud.getJSONObject("config").getInt("goal"));
        assertEquals(0,AccountData.read(AccountData.local(app,"bob")).getJSONArray("visits").length());
        AccountData.session(app).edit().putString("uid","alice").apply();
        assertEquals(12.3,Store.config(app).getDouble("lat"),0.001);
        AccountData.session(app).edit().putString("uid","").apply();
        assertFalse(Store.prefs(app).contains("visits"));
        AccountData.session(app).edit().putBoolean("guest",true).apply();
        assertEquals(original,Store.prefs(app).getString("visits",""));
    }
    private JSONObject snapshot(String ids,int goal) throws Exception {
        JSONArray list=new JSONArray();
        for(char id:ids.toCharArray()) list.put(new JSONObject().put("id",String.valueOf(id)));
        return new JSONObject().put("visits",list).put("config",new JSONObject().put("goal",goal));
    }
    @Test public void firstSignInKeepsBothHistoriesAndServerPlan() throws Exception {
        JSONObject merged=AccountData.merge(new JSONObject(),snapshot("ab",3),snapshot("bc",5));
        assertEquals(3,merged.getJSONArray("visits").length());
        assertEquals(5,merged.getJSONObject("config").getInt("goal"));
        assertEquals(merged.toString(),AccountData.merge(merged,merged,merged).toString());
    }
    @Test public void offlineEditsPreserveRemoteAddsAndRespectBothDeletions() throws Exception {
        JSONObject merged=AccountData.merge(snapshot("abc",3),snapshot("abd",4),snapshot("ace",3));
        assertEquals(snapshot("aed",4).toString(),merged.toString());
        JSONObject newer=snapshot("ab",4);
        newer.getJSONArray("visits").getJSONObject(0).put("mins",80);
        assertEquals(2,AccountData.merge(snapshot("ab",4),snapshot("b",4),newer).getJSONArray("visits").length());
    }
    @Test public void cleanProfileSkipsSyncButOfflineEditsAndLegacyDataReconcile() throws Exception {
        prefs.edit().putString("base","{}").apply();
        assertTrue(Cloud.pending(prefs));
        prefs.edit().putBoolean("cloudDirty",false).apply();
        Store.save(app,new JSONObject().put("name","New gym").put("lat",12.3).put("radius",100));
        assertFalse(Cloud.pending(prefs));
        Store.save(app,new JSONObject().put("goal",6));
        assertTrue(Cloud.pending(prefs));
        prefs.edit().putBoolean("cloudDirty",false).apply();
        Store.manual(app,"test",new JSONObject().put("id","test").put("day","2026-12-12").put("time","07:00").put("mins",40));
        assertTrue(Cloud.pending(prefs));
        prefs.edit().putBoolean("cloudDirty",false).apply();
        Store.manual(app,"test",null);
        assertTrue(Cloud.pending(prefs));
    }
    @Test public void staleSettingsPreservePinnedGymButRestoreCanClearIt() throws Exception {
        JSONObject pin=new JSONObject().put("lat",0).put("lng",10.25).put("name","Demo")
            .put("enabled",false).put("adaptiveTracking",true).put("minutes",20).put("radius",150);
        Store.save(app,pin);
        Store.save(app,new JSONObject().put("goal",5).put("enabled",true));
        JSONObject result=new JSONObject(Store.snapshot(app));
        JSONObject saved=result.getJSONObject("config");
        assertEquals("paused",result.getString("status"));
        assertEquals(5,saved.getInt("goal"));
        for(String key:new String[]{"lat","lng","name","radius","minutes","enabled","adaptiveTracking"})
            assertEquals(pin.get(key),saved.get(key));
        assertFalse(Store.hasGymPin(new JSONObject().put("lat",0)));
        assertFalse(Store.hasGymPin(new JSONObject().put("lat",91).put("lng",1)));
        Store.restore(app,new JSONObject().put("visits",new JSONArray()).put("config",new JSONObject()));
        assertEquals("setup",new JSONObject(Store.snapshot(app)).getString("status"));
    }
    @Test public void warmResumeDoesNotRebuildAlarmsUnlessDueOrPermissionsChange() throws Exception {
        JSONObject cfg=new JSONObject().put("reminders",new JSONObject().put("on",true));
        assertTrue(Companion.resume(app,cfg));
        long due=prefs.getLong("due",0);
        assertTrue(due>System.currentTimeMillis());
        for(int i=0;i<10;i++) assertFalse(Companion.resume(app,cfg));
        prefs.edit().putLong("due",1).apply();
        assertTrue(Companion.resume(app,cfg));
        shadowOf(app).denyPermissions(android.Manifest.permission.POST_NOTIFICATIONS);
        assertTrue(Companion.resume(app,cfg));
        assertFalse(prefs.contains("due"));
        assertFalse(Companion.resume(app,cfg));
    }
    @Test public void widgetContentRefreshesAfterEditAndDelete() throws Exception {
        ShadowAppWidgetManager host=shadowOf(AppWidgetManager.getInstance(app));
        int week=host.createWidget(WeekWidget.class,R.layout.week_widget);
        int today=host.createWidget(TodayWidget.class,R.layout.today_widget);
        LocalDate day=LocalDate.now();
        JSONArray slots=new JSONArray();
        for(int i=0;i<7;i++) slots.put("Push");
        JSONObject plan=new JSONObject().put("from",day.toString()).put("slots",slots);
        Store.save(app,new JSONObject().put("goal",5).put("plans",new JSONArray().put(plan)));
        assertEquals("0 / 5 days",((TextView)host.getViewFor(week).findViewById(R.id.amount)).getText().toString());
        Store.manual(app,"abc",new JSONObject().put("id","abc").put("day",day.toString()).put("time","08:00").put("mins",70));
        assertEquals("Push ✓",((TextView)host.getViewFor(today).findViewById(R.id.amount)).getText().toString());
        assertEquals("1 / 5 days",((TextView)host.getViewFor(week).findViewById(R.id.amount)).getText().toString());
        Store.manual(app,"abc",null);
        assertEquals("Push",((TextView)host.getViewFor(today).findViewById(R.id.amount)).getText().toString());
    }
    @Test public void reminderCatchesUpAndSchedulesNextOnlyOnce() throws Exception {
        ZonedDateTime now=ZonedDateTime.now().withSecond(0).withNano(0);
        JSONObject reminders=new JSONObject().put("on",true).put("time",now.toLocalTime().toString());
        JSONObject cfg=new JSONObject().put("reminders",reminders);
        prefs.edit().putLong("due",now.toInstant().toEpochMilli()).putString("config",cfg.toString()).apply();
        Companion.resume(app,cfg);
        assertEquals(LocalDate.now().toString(),prefs.getString("sent",""));
        assertTrue(prefs.getLong("due",0)>System.currentTimeMillis());
        var alarm=shadowOf(app.getSystemService(AlarmManager.class)).peekNextScheduledAlarm();
        assertEquals(AlarmManager.RTC_WAKEUP,alarm.getType());
        assertTrue(alarm.isAllowWhileIdle());
        assertEquals(prefs.getLong("due",0),alarm.getTriggerAtMs());
        assertEquals(1,shadowOf(app.getSystemService(NotificationManager.class)).size());
        Companion.update(app,cfg);
        assertTrue(Companion.test(app));
        assertEquals(1,new JSONArray(prefs.getString("reminderLog","[]")).length());
        assertEquals(2,shadowOf(app.getSystemService(NotificationManager.class)).size());
        reminders.put("on",false);
        Companion.update(app,cfg);
        assertFalse(prefs.contains("due"));
        assertNull(shadowOf(app.getSystemService(AlarmManager.class)).peekNextScheduledAlarm());
    }
    @Test public void delayedBroadcastSkipsVisitedDayAndMalformedRowsDoNotBlockRescheduling() throws Exception {
        ZonedDateTime now=ZonedDateTime.now().withSecond(0).withNano(0);
        JSONObject reminders=new JSONObject().put("on",true).put("time",now.toLocalTime().toString());
        JSONObject cfg=new JSONObject().put("reminders",reminders);
        JSONArray visits=new JSONArray()
            .put(new JSONObject().put("day","2026-02-31").put("time","25:00").put("mins",30))
            .put(new JSONObject().put("day",now.toLocalDate().toString()).put("time","00:00").put("mins",20));
        prefs.edit().putLong("due",now.toInstant().toEpochMilli()).putString("config",cfg.toString())
            .putString("visits",visits.toString()).apply();
        new Companion().onReceive(app,new Intent("app.tempo.gym.TRAIN"));
        assertEquals(0,shadowOf(app.getSystemService(NotificationManager.class)).size());
        assertEquals("Visit recorded today",prefs.getString("skip",""));
        assertTrue(prefs.getLong("due",0)>System.currentTimeMillis());
    }
    @Test public void blockedNotificationsDisarmAndRecoverOnPermissionGrant() throws Exception {
        JSONObject cfg=new JSONObject().put("reminders",new JSONObject().put("on",true));
        Companion.update(app,cfg);
        assertTrue(prefs.getLong("due",0)>0);
        shadowOf(app).denyPermissions(android.Manifest.permission.POST_NOTIFICATIONS);
        Companion.resume(app,cfg);
        assertFalse(Companion.test(app));
        assertFalse(prefs.contains("due"));
        shadowOf(app).grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS);
        Companion.resume(app,cfg);
        assertTrue(prefs.getLong("due",0)>0);
    }
    @Test public void registrationErrorsRetryOnlyWithPermissionAndForCurrentGym() throws Exception {
        prefs.edit().putString("version","abc").putString("config","{\"enabled\":true}").apply();
        FenceReceiver.failed(app,"abc",1000);
        assertFalse(prefs.contains("retryAt"));
        shadowOf(app).grantPermissions(android.Manifest.permission.ACCESS_FINE_LOCATION,
            android.Manifest.permission.ACCESS_BACKGROUND_LOCATION);
        FenceReceiver.failed(app,"other",1000);
        assertFalse(prefs.contains("retryAt"));
        FenceReceiver.failed(app,"abc",1000);
        assertEquals("error",prefs.getString("tracking",""));
        assertTrue(prefs.getLong("retryAt",0)>System.currentTimeMillis());
        for(int i=0;i<4;i++) FenceReceiver.failed(app,"abc",1000);
        assertEquals(4,prefs.getInt("retryAttempts",0));
        assertFalse(prefs.contains("retryAt"));
    }
    @Test public void adaptiveOffHoursRejectOldSignalsAndTemporaryOverrideIsLocal() throws Exception {
        JSONObject cfg=new JSONObject().put("name","Gym").put("minutes",20).put("enabled",true)
            .put("lat",1).put("lng",1).put("adaptiveTracking",true).put("learnAllDay",false);
        prefs.edit().putString("version","old").putString("config",cfg.toString()).apply();
        assertTrue(Adaptive.plan(app));
        assertTrue(prefs.getBoolean("outside",false));
        String idle=prefs.getString("version","");
        assertNotEquals("old",idle);
        Store.event(app,idle,VisitRule.DWELL,System.currentTimeMillis());
        assertEquals(0,new JSONObject(Store.snapshot(app)).getJSONArray("visits").length());
        prefs.edit().putLong("trackUntil",System.currentTimeMillis()+180*VisitRule.MINUTE).apply();
        assertTrue(Adaptive.plan(app));
        assertFalse(prefs.getBoolean("outside",true));
        assertNotEquals(idle,prefs.getString("version",""));
        assertEquals(prefs.getLong("trackUntil",0),prefs.getLong("boundary",0));
        assertFalse(AccountData.read(prefs).getJSONObject("config").has("adaptiveTracking"));
        assertFalse(AccountData.read(prefs).getJSONObject("config").has("trackUntil"));
        assertNotNull(shadowOf(app.getSystemService(AlarmManager.class)).peekNextScheduledAlarm());
        prefs.edit().putString("config",cfg.put("adaptiveTracking",false).toString()).apply();
        assertFalse(Adaptive.plan(app));
        assertNull(shadowOf(app.getSystemService(AlarmManager.class)).peekNextScheduledAlarm());
    }
    @Test public void arrivalSuppressesReminderAndExitSummarizesOnlyOnce() throws Exception {
        ZonedDateTime now=ZonedDateTime.now().withSecond(0).withNano(0);
        JSONObject cfg=new JSONObject().put("name","Gym").put("minutes",20).put("enabled",true)
            .put("reminders",new JSONObject().put("on",true).put("summary",true).put("time",now.toLocalTime().toString()));
        prefs.edit().putString("version","s").putString("config",cfg.toString())
            .putLong("due",now.toInstant().toEpochMilli()).apply();
        long start=System.currentTimeMillis()-55*VisitRule.MINUTE;
        Store.event(app,"s",VisitRule.ENTER,start);
        Companion.update(app,cfg);
        assertFalse(prefs.contains("sent"));
        var notices=shadowOf(app.getSystemService(NotificationManager.class));
        assertEquals(0,notices.size());
        Store.event(app,"s",VisitRule.DWELL,start+20*VisitRule.MINUTE);
        assertEquals(0,notices.size());
        Store.event(app,"s",VisitRule.EXIT,start+55*VisitRule.MINUTE);
        assertEquals(1,notices.size());
        assertEquals(LocalDate.now().toString(),prefs.getString("recapSent",""));
        app.getSystemService(NotificationManager.class).cancelAll();
        Companion.finished(app,cfg,LocalDate.now(),56);
        assertEquals(0,notices.size());
    }
    @Test public void summaryOnlyNeedsNoTrainingAlarmAndQuietHoursSuppressUpdates() throws Exception {
        JSONObject r=new JSONObject().put("on",true).put("prompt",false).put("summary",true);
        JSONObject cfg=new JSONObject().put("reminders",r);
        Companion.update(app,cfg);
        assertFalse(prefs.contains("due"));
        r.put("quiet",true).put("quietFrom",LocalTime.now().minusHours(1).toString())
            .put("quietTo",LocalTime.now().plusHours(1).toString());
        Companion.finished(app,cfg,LocalDate.now(),61);
        assertFalse(prefs.contains("recapSent"));
        r.put("quiet",false);
        Companion.finished(app,cfg,LocalDate.now(),61);
        assertTrue(prefs.contains("recapSent"));
    }
    @Test public void changedRoutineGetsOneUpdateWithoutSummary() throws Exception {
        JSONObject cfg=new JSONObject().put("reminders",new JSONObject().put("on",true).put("changes",true));
        LocalDate today=LocalDate.now();
        JSONArray rows=new JSONArray();
        for(int i=0;i<7;i++) rows.put(new JSONObject().put("day",today.minusWeeks(i).toString())
            .put("time",i<3?"07:00":"18:00").put("mins",50));
        prefs.edit().putString("visits",rows.toString()).apply();
        Companion.finished(app,cfg,today,50);
        assertEquals(today.toString(),prefs.getString("recapSent",""));
        assertEquals(today.toEpochDay(),prefs.getLong("change"+today.getDayOfWeek(),0));
    }
    @Test public void staleOrPausedEventsCannotLogAttendance() throws Exception {
        JSONObject cfg=new JSONObject().put("name","Gym").put("minutes",20).put("enabled",true);
        prefs.edit().putString("version","a").putString("config",cfg.toString()).apply();
        long start=System.currentTimeMillis()-60*VisitRule.MINUTE;
        Store.event(app,"a",VisitRule.ENTER,start);
        Store.event(app,"a",VisitRule.EXIT,start+10*VisitRule.MINUTE);
        Store.event(app,"a",VisitRule.DWELL,start+5*VisitRule.MINUTE);
        prefs.edit().putString("config",cfg.put("enabled",false).toString()).apply();
        Store.event(app,"a",VisitRule.DWELL,start+40*VisitRule.MINUTE);
        assertEquals(0,new JSONObject(Store.snapshot(app)).getJSONArray("visits").length());
    }
    @Test public void nativeVisitSurvivesDwellAndExit() throws Exception {
        JSONObject cfg=new JSONObject().put("name","Test gym").put("minutes",20).put("enabled",true);
        prefs.edit().putString("version","gym1").putString("config",cfg.toString()).apply();
        long start=System.currentTimeMillis()-55*VisitRule.MINUTE;
        Store.event(app,"gym1",VisitRule.ENTER,start);
        Store.event(app,"gym1",VisitRule.DWELL,start+20*VisitRule.MINUTE);
        JSONObject inside=new JSONObject(Store.snapshot(app));
        assertFalse(inside.getString("active").isEmpty());
        Store.event(app,"gym1",VisitRule.EXIT,start+55*VisitRule.MINUTE);
        Store.event(app,"gym2",VisitRule.DWELL,start+60*VisitRule.MINUTE);
        JSONObject after=new JSONObject(Store.snapshot(app));
        assertEquals("",after.getString("active"));
        JSONArray visits=after.getJSONArray("visits");
        assertEquals(1,visits.length());
        assertEquals(55,visits.getJSONObject(0).getInt("mins"));
        assertEquals(inside.getString("active"),visits.getJSONObject(0).getString("id"));
    }
}
