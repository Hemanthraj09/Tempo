package app.tempo.gym;

import android.app.*;
import android.content.*;
import android.net.*;
import android.provider.Settings;
import android.widget.*;
import androidx.core.content.FileProvider;
import java.io.File;
import java.util.concurrent.Future;

// All UI and installation steps require a foreground activity and explicit user action.
final class UpdateUi {
    private final MainActivity host;
    private final Context app;
    private final SharedPreferences prefs;
    private AlertDialog dialog;
    private Future<?> transfer;
    private boolean active,checking;
    private Release pending;
    private File ready;

    UpdateUi(MainActivity host) {
        this.host=host;
        app=host.getApplicationContext();
        prefs=UpdateJob.prefs(app);
        UpdateJob.schedule(app);
    }
    void resume() {
        active=true;
        boolean tapped=UpdateJob.SHOW.equals(host.getIntent().getAction());
        if(tapped) host.getIntent().setAction(null);
        if(ready!=null){offerInstall();return;}
        if(transfer!=null || checking || dialog!=null && dialog.isShowing()) return;
        if(pending!=null) {
            Release r=pending;
            pending=null;
            if(host.getPackageManager().canRequestPackageInstalls()) download(r);
            else offer(r,"Installation permission is still off. You can change it in Android settings.");
            return;
        }
        check(false,tapped);
    }
    void pause(){active=false;}
    void destroy(){
        active=false;
        if(dialog!=null) dialog.dismiss();
        if(transfer!=null) transfer.cancel(true);
    }
    private void show(AlertDialog.Builder builder) {
        if(dialog!=null) dialog.dismiss();
        dialog=builder.show();
    }
    void settings() {
        if(!active || transfer!=null) return;
        CheckBox wifi=new CheckBox(host);
        wifi.setText(R.string.update_wifi);
        wifi.setChecked(prefs.getBoolean("wifi",false));
        wifi.setOnCheckedChangeListener((button,checked)->prefs.edit().putBoolean("wifi",checked).apply());
        show(new AlertDialog.Builder(host).setTitle("Tempo "+UpdateJob.version(app))
            .setMessage("Tempo checks GitHub daily when connected. You choose when to download and install. Android may delay checks.")
            .setView(wifi).setPositiveButton("Check now",(d,w)->check(true,true))
            .setNeutralButton("Alerts",(d,w)->{
                try {host.startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE,host.getPackageName()));}
                catch(ActivityNotFoundException e){toast("Open Android settings to manage notifications.");}
            }).setNegativeButton("Close",null));
    }
    private void toast(String message){Toast.makeText(host,message,Toast.LENGTH_SHORT).show();}
    private void check(boolean manual,boolean explicit) {
        if(checking){if(manual) toast("Already checking for updates");return;}
        if(!explicit && !UpdateJob.due(prefs,System.currentTimeMillis()) &&
                !Release.newer(prefs.getString("tag",""),UpdateJob.version(app))) return;
        checking=true;
        if(manual) toast("Checking for updates…");
        UpdateJob.worker.execute(()->{
            try {
                Release r=UpdateJob.check(app,manual);
                host.runOnUiThread(()->{
                    checking=false;
                    if(r==null){if(active && explicit) toast("Tempo is up to date");return;}
                    if(!active || dialog!=null && dialog.isShowing()){
                        UpdateJob.notifyAvailable(app,r);
                        return;
                    }
                    if(explicit || !UpdateJob.snoozed(prefs,r.tag,System.currentTimeMillis())) offer(r,"");
                });
            } catch(Exception e) {
                host.runOnUiThread(()->{
                    checking=false;
                    if(active && explicit) toast("Couldn’t check GitHub. Try again later.");
                });
            }
        });
    }
    private void offer(Release r,String error) {
        app.getSystemService(NotificationManager.class).cancel(UpdateJob.ID);
        String mb=String.format(java.util.Locale.US,"%.1f MB",r.size/1048576.0);
        AlertDialog.Builder b=new AlertDialog.Builder(host).setTitle("Tempo "+r.tag+" is available")
            .setMessage((error.isEmpty()?"":error+"\n\n")+r.notes+"\n\n"+mb+" from GitHub · Android will ask you to confirm.")
            .setPositiveButton("Update now",(d,w)->request(r)).setNegativeButton("Remind me later",null);
        show(b);
        dialog.setOnDismissListener(d->{
            if(active && pending==null && transfer==null) {
                prefs.edit().putString("later",r.tag).putLong("until",System.currentTimeMillis()+UpdateJob.DAY)
                    .remove("notified").apply();
            }
        });
    }
    private void request(Release r) {
        if(host.getPackageManager().canRequestPackageInstalls()){download(r);return;}
        show(new AlertDialog.Builder(host).setTitle("Allow updates from Tempo")
            .setMessage("In Android settings, allow Tempo to install apps from this source, then return to continue. You still approve the installation.")
            .setPositiveButton("Open settings",(d,w)->{
                pending=r;
                try {host.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:"+host.getPackageName())));}
                catch(ActivityNotFoundException | SecurityException e){pending=null;toast("Android blocked installation on this device.");}
            }).setNegativeButton("Cancel",null));
    }
    private void download(Release r) {
        Network network=null;
        if(prefs.getBoolean("wifi",false)) {
            ConnectivityManager cm=host.getSystemService(ConnectivityManager.class);
            network=cm.getActiveNetwork();
            NetworkCapabilities caps=cm.getNetworkCapabilities(network);
            if(caps==null || !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                toast("Connect to Wi-Fi or change the download setting.");
                return;
            }
        }
        Network wifi=network;
        ProgressBar bar=new ProgressBar(host,null,android.R.attr.progressBarStyleHorizontal);
        show(new AlertDialog.Builder(host).setTitle("Downloading Tempo "+r.tag).setView(bar)
            .setCancelable(false).setNegativeButton("Cancel",(d,w)->{
                if(transfer!=null) transfer.cancel(true);
                transfer=null;
            }));
        AlertDialog progress=dialog;
        transfer=UpdateJob.worker.submit(()->{
            try {
                File file=r.download(app,wifi,n->host.runOnUiThread(()->{
                    bar.setProgress(n);
                    progress.setTitle(n==100?"Verifying update…":"Downloading · "+n+"%");
                }));
                host.runOnUiThread(()->{
                    if(dialog!=progress || transfer==null) return;
                    transfer=null;
                    progress.dismiss();
                    ready=file;
                    if(active) offerInstall();
                });
            } catch(Exception e) {
                host.runOnUiThread(()->{
                    if(dialog!=progress || transfer==null) return;
                    transfer=null;
                    progress.dismiss();
                    if(active) offer(r,"Download or verification failed. Nothing was installed. Check your connection and try again.");
                });
            }
        });
    }
    private void offerInstall() {
        File file=ready;
        ready=null;
        show(new AlertDialog.Builder(host).setTitle("Update verified")
            .setMessage("The download matches the GitHub release and your installed Tempo signing certificate.")
            .setPositiveButton("Install",(d,w)->{
                try {
                    Uri uri=FileProvider.getUriForFile(host,host.getPackageName()+".files",file);
                    host.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/vnd.android.package-archive")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION));
                } catch(RuntimeException e){toast("Couldn’t open the Android installer. Check update permissions.");}
            }).setNegativeButton("Later",null));
    }
}
