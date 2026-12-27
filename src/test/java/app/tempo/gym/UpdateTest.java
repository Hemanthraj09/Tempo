package app.tempo.gym;

import android.app.Application;
import android.app.job.*;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.Signature;
import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import org.json.*;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=35)
public class UpdateTest {
    private static final String DIGEST="sha256:ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";
    private JSONObject release() throws Exception {
        JSONObject asset=new JSONObject().put("state","uploaded").put("digest",DIGEST).put("size",3)
            .put("browser_download_url","https://github.com/Hemanthraj09/Tempo/releases/download/v1.2/Tempo-v1.2.apk");
        return new JSONObject().put("draft",false).put("prerelease",false).put("tag_name","v1.2")
            .put("body","Release notes").put("assets",new JSONArray().put(asset));
    }
    @Test public void numericVersionsOnly() {
        assertTrue(Release.newer("v1.10","1.9"));
        assertTrue(Release.newer("v1.1.1","1.1"));
        assertFalse(Release.newer("v1.1.0","1.1"));
        assertFalse(Release.newer("v1.0","1.1"));
        assertFalse(Release.newer("v1.2-beta","1.1"));
        assertFalse(Release.newer("v2.0/../","1.1"));
    }
    @Test public void restrictReleaseAndRedirects() throws Exception {
        assertEquals("Release notes",Release.parse(release()).notes);
        assertThrows(IOException.class,()->Release.parse(release().put("draft",true)));
        assertThrows(IOException.class,()->Release.parse(release().put("prerelease",true)));
        JSONObject data=release(),a=data.getJSONArray("assets").getJSONObject(0);
        a.put("size",Release.MAX_BYTES+1);
        assertThrows(IOException.class,()->Release.parse(data));
        a.put("size",3).put("browser_download_url","https://github.com/other/project/releases/download/v1.2/Tempo-v1.2.apk");
        assertThrows(IOException.class,()->Release.parse(data));
        assertFalse(Release.trusted(new URL("http://github.com/x")));
        assertFalse(Release.trusted(new URL("https://github.com.example.org/x")));
        assertTrue(Release.trusted(new URL("https://release-assets.githubusercontent.com/x")));
    }
    @Test public void incompleteWrongAndOversizedDownloadsNeverPass() throws Exception {
        Release r=Release.parse(release());
        for(String input:new String[]{"ab","abc!","abd"}) {
            assertThrows(IOException.class,()->r.copy(new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)),
                new ByteArrayOutputStream(),n->{}));
        }
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        int[] progress={0};
        r.copy(new ByteArrayInputStream("abc".getBytes(StandardCharsets.UTF_8)),out,n->progress[0]=n);
        assertEquals(100,progress[0]);
        assertEquals("abc",out.toString("UTF-8"));
    }
    @SuppressWarnings("deprecation")
    @Test @Config(sdk=27) public void packageVersionAndCertificateMustAllMatch() throws Exception {
        Release r=Release.parse(release());
        PackageInfo old=new PackageInfo(),next=new PackageInfo();
        old.packageName=next.packageName="app.tempo.gym";
        old.versionName="1.1";old.versionCode=10;
        next.versionName="1.2";next.versionCode=11;
        old.signatures=next.signatures=new Signature[]{new Signature("0102")};
        r.verifyPair(old,next);
        next.versionCode=10;
        assertThrows(IOException.class,()->r.verifyPair(old,next));
        next.versionCode=11;next.packageName="app.somewhere.else";
        assertThrows(IOException.class,()->r.verifyPair(old,next));
        next.packageName=old.packageName;next.signatures=new Signature[]{new Signature("0103")};
        assertThrows(IOException.class,()->r.verifyPair(old,next));
    }
    @Test public void dailyCheckAndSnoozeAreDeviceScoped() {
        Application app=RuntimeEnvironment.getApplication();
        SharedPreferences p=UpdateJob.prefs(app);
        long now=10*UpdateJob.DAY;
        assertTrue(UpdateJob.due(p,now));
        p.edit().putLong("checked",now).putLong("tried",now).putLong("until",now+UpdateJob.DAY).putString("later","v1.2").apply();
        assertFalse(UpdateJob.due(p,now+UpdateJob.DAY-1));
        assertTrue(UpdateJob.due(p,now+UpdateJob.DAY));
        assertTrue(UpdateJob.snoozed(p,"v1.2",now));
        assertFalse(UpdateJob.snoozed(p,"v1.3",now));
        assertFalse(UpdateJob.snoozed(p,"v1.2",now+UpdateJob.DAY));
        assertFalse(Store.prefs(app).contains("checked"));
        UpdateJob.schedule(app);
        UpdateJob.schedule(app);
        JobInfo job=app.getSystemService(JobScheduler.class).getPendingJob(UpdateJob.ID);
        assertTrue(job.isPeriodic());
        assertTrue(job.isPersisted());
        assertEquals(UpdateJob.DAY,job.getIntervalMillis());
    }
}
