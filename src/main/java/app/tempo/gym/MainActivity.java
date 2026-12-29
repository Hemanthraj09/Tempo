package app.tempo.gym;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.webkit.*;
import android.widget.FrameLayout;
import com.google.android.gms.location.*;
import com.google.android.gms.tasks.CancellationTokenSource;
import org.json.*;
import java.io.*;
import androidx.core.content.FileProvider;

public final class MainActivity extends Activity {
    private WebView web;
    private Accounts accounts;
    private UpdateUi updates;
    private SharedPreferences observed;
    private boolean resumed;
    private static final String ORIGIN="https://appassets.androidplatform.net/";
    private static final int PICK_FILE=10;
    private CancellationTokenSource locationRequest;
    private ValueCallback<Uri[]> fileChooser;
    private final BroadcastReceiver locationMode=new BroadcastReceiver(){
        @Override public void onReceive(Context c,Intent intent) {
            FenceReceiver.resume(MainActivity.this);
            refresh();
        }
    };
    private final Runnable cloudLabel=()->web.evaluateJavascript("window.tempoCloud?.("+
        JSONObject.quote(observed.getString("cloud","Waiting to sync"))+")",null);
    private final SharedPreferences.OnSharedPreferenceChangeListener listener=(p,k)->{
        if("cloud".equals(k) || "synced".equals(k)) {
            web.removeCallbacks(cloudLabel);
            web.postDelayed(cloudLabel,90);
            return;
        }
        if("visits".equals(k) || "tracking".equals(k) || "confirmed".equals(k) || "config".equals(k)
                || "widgetCounts".equals(k) || "due".equals(k) || "lastEvent".equals(k)
                || "boundary".equals(k) || "trackUntil".equals(k) || "outside".equals(k)) refresh();
    };
    private final Runnable update=()->web.evaluateJavascript("window.refreshTempo?.()",null);
    private void refresh() {
        web.removeCallbacks(cloudLabel);
        web.removeCallbacks(update);
        web.postDelayed(update,90);
    }
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        accounts=new Accounts(this);
        updates=new UpdateUi(this);
        SharedPreferences session=AccountData.session(this);
        if(!session.contains("uid") && (Store.prefs(this).contains("visits") || Store.prefs(this).contains("config")))
            session.edit().putBoolean("guest",true).apply();
        com.google.firebase.auth.FirebaseUser current=com.google.firebase.auth.FirebaseAuth.getInstance().getCurrentUser();
        if(!AccountData.uid(this).isEmpty() && (current==null || !current.getUid().equals(AccountData.uid(this)))){
            session.edit().putString("uid","").putBoolean("guest",false).apply();
            FenceReceiver.sync(this,()->{});
        }
        web=new WebView(this);
        // Resize the entire WebView so fixed headers, navigation and dialogs
        // share the same safe viewport. WebView padding doesn't constrain it.
        FrameLayout viewport=new FrameLayout(this);
        viewport.addView(web);
        boolean launch=state==null && android.animation.ValueAnimator.areAnimatorsEnabled();
        web.setBackgroundColor(0xfff7f7f2);
        if(launch) {
            // Match the starting window while the bundled page paints its first frame.
            viewport.setForegroundGravity(Gravity.CENTER);
            viewport.setForeground(getDrawable(R.drawable.launch_mark));
        }
        setContentView(viewport);
        if(Build.VERSION.SDK_INT>=30) {
            getWindow().setDecorFitsSystemWindows(false);
            WindowInsetsController controller=getWindow().getInsetsController();
            if(controller!=null) {
                int light=WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                controller.setSystemBarsAppearance(light,light);
            }
            viewport.setOnApplyWindowInsetsListener((v,w)->{
                android.graphics.Insets bars=w.getInsetsIgnoringVisibility(
                    WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                int keyboard=w.getInsets(WindowInsets.Type.ime()).bottom;
                v.setPadding(bars.left,bars.top,bars.right,Math.max(bars.bottom,keyboard));
                return WindowInsets.CONSUMED;
            });
            viewport.requestApplyInsets();
        } else if(Build.VERSION.SDK_INT>=27) {
            @SuppressWarnings("deprecation")
            int flags=View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR|View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
            web.setSystemUiVisibility(flags);
        }
        WebSettings settings=web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setUserAgentString(settings.getUserAgentString()+" TempoGym/1.2 (app.tempo.gym)");
        web.setWebViewClient(new WebViewClient(){
            @Override public void onPageCommitVisible(WebView view,String url) {
                viewport.setForeground(null);
            }
            @Override public boolean shouldOverrideUrlLoading(WebView v,WebResourceRequest req) {
                if("www.openstreetmap.org".equals(req.getUrl().getHost()) && req.hasGesture())
                    try {startActivity(new Intent(Intent.ACTION_VIEW,req.getUrl()));} catch(ActivityNotFoundException ignored){}
                return true;
            }
            @Override public WebResourceResponse shouldInterceptRequest(WebView v,WebResourceRequest req) {
                String url=req.getUrl().toString();
                if(url.startsWith("https://tile.openstreetmap.org/") && !req.isForMainFrame()) return null;
                if(url.startsWith(ORIGIN)) {
                    String path=req.getUrl().getPath().substring(1);
                    if(!path.contains("..")) {
                        String ext=path.substring(path.lastIndexOf('.')+1);
                        String type=switch(ext) {
                            case "html" -> "text/html";
                            case "css" -> "text/css";
                            case "js" -> "text/javascript";
                            case "woff2" -> "font/woff2";
                            case "webp" -> "image/webp";
                            case "svg" -> "image/svg+xml";
                            default -> "text/plain";
                        };
                        String encoding=type.startsWith("text/") || "image/svg+xml".equals(type) ? "UTF-8" : null;
                        try {return new WebResourceResponse(type,encoding,getAssets().open(path));}
                        catch(IOException ignored){}
                    }
                }
                return new WebResourceResponse("text/plain","UTF-8",404,"Missing",null,new ByteArrayInputStream(new byte[0]));
            }
        });
        web.setWebChromeClient(new WebChromeClient(){
            @Override public boolean onShowFileChooser(WebView view,ValueCallback<Uri[]> callback,FileChooserParams params) {
                if(fileChooser!=null) fileChooser.onReceiveValue(null);
                fileChooser=callback;
                boolean photo=java.util.Arrays.asList(params.getAcceptTypes()).contains("image/*");
                Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType(photo?"image/*":"*/*");
                if(!photo) pick.putExtra(Intent.EXTRA_MIME_TYPES,new String[]{"application/json","text/plain"});
                try {startActivityForResult(pick,PICK_FILE);}
                catch(ActivityNotFoundException e) {fileChooser=null;return false;}
                return true;
            }
        });
        web.addJavascriptInterface(new Bridge(),"TempoNative");
        web.loadUrl(ORIGIN+"index.html"+(launch?"#launch":""));
        if(Build.VERSION.SDK_INT>=33) getOnBackInvokedDispatcher().registerOnBackInvokedCallback(0,this::back);
    }
    void back() {
        web.evaluateJavascript("window.backTempo?.()",result->{if(!"true".equals(result)) moveTaskToBack(true);});
    }
    // Legacy fallback only. Android 13+ uses the callback registered in onCreate.
    @android.annotation.SuppressLint("GestureBackNavigation")
    @Override public void onBackPressed(){back();}
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
    }
    @Override protected void onResume() {
        super.onResume();
        web.onResume();
        resumed=true;
        observe();
        Cloud.start(this);
        JSONObject cfg=Store.config(this);
        Companion.resume(this,cfg);
        androidx.core.content.ContextCompat.registerReceiver(this,locationMode,
            new IntentFilter(android.location.LocationManager.MODE_CHANGED_ACTION),
            androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED);
        FenceReceiver.resume(this);
        refresh();
        updates.resume();
    }
    @Override protected void onPause() {
        updates.pause();
        resumed=false;
        Cloud.stop();
        unregisterReceiver(locationMode);
        observed.unregisterOnSharedPreferenceChangeListener(listener);
        web.removeCallbacks(cloudLabel);
        web.removeCallbacks(update);
        web.onPause();
        super.onPause();
    }
    @Override protected void onStop() {
        cancelFix();
        super.onStop();
    }
    private void cancelFix() {
        if(locationRequest==null) return;
        CancellationTokenSource request=locationRequest;
        locationRequest=null;
        request.cancel();
    }
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data) {
        super.onActivityResult(requestCode,resultCode,data);
        if(requestCode==PICK_FILE && fileChooser!=null) {
            Uri uri=resultCode==RESULT_OK && data!=null ? data.getData() : null;
            fileChooser.onReceiveValue(uri==null?null:new Uri[]{uri});
            fileChooser=null;
        }
    }
    @Override protected void onDestroy() {
        updates.destroy();
        if(fileChooser!=null) {fileChooser.onReceiveValue(null); fileChooser=null;}
        web.removeCallbacks(cloudLabel);
        web.removeCallbacks(update);
        web.destroy();
        super.onDestroy();
    }
    void result(String coordinates) {
        if(!isDestroyed()) web.evaluateJavascript("window.tempoPosition?.("+coordinates+")",null);
    }
    void position() {
        if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=android.content.pm.PackageManager.PERMISSION_GRANTED) {
            askFine(1);
            return;
        }
        if(locationRequest!=null) return;
        CancellationTokenSource source=locationRequest=new CancellationTokenSource();
        CurrentLocationRequest request=new CurrentLocationRequest.Builder()
            .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
            .setDurationMillis(15000).setMaxUpdateAgeMillis(15000).build();
        LocationServices.getFusedLocationProviderClient(this)
            .getCurrentLocation(request,source.getToken())
            .addOnCompleteListener(task->{
                if(locationRequest!=source) return;
                locationRequest=null;
                if(!task.isSuccessful() || task.getResult()==null) result("null");
                else result(task.getResult().getLatitude()+","+task.getResult().getLongitude());
            });
    }
    void askFine(int code) {
        requestPermissions(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION,Manifest.permission.ACCESS_FINE_LOCATION},code);
    }
    @Override public void onRequestPermissionsResult(int code,String[] permissions,int[] results) {
        super.onRequestPermissionsResult(code,permissions,results);
        if(code==4) {
            Companion.resume(this,Store.config(this));
        } else if(code==1) {
            if(FenceReceiver.precise(this)) position();
            else result("null");
        } else FenceReceiver.sync(this,()->{});
        refresh();
    }
    private void observe(){
        if(observed!=null) observed.unregisterOnSharedPreferenceChangeListener(listener);
        observed=Store.prefs(this);
        if(resumed) observed.registerOnSharedPreferenceChangeListener(listener);
    }
    void accountChanged(){
        observe();
        getSystemService(android.app.NotificationManager.class).cancelAll();
        Companion.update(this,Store.config(this));
        FenceReceiver.sync(this,()->{});
        if(resumed) Cloud.start(this);
    }
    void accountResult(String message,boolean reload){
        if(reload) {
            if(!message.isEmpty()) android.widget.Toast.makeText(this,message,android.widget.Toast.LENGTH_LONG).show();
            web.reload();
        } else web.evaluateJavascript("window.accountResult?.("+JSONObject.quote(message)+")",null);
    }
    final class Bridge {
        @JavascriptInterface public String snapshot() throws JSONException {
            return new JSONObject(Store.snapshot(MainActivity.this)).put("account",accounts.info()).toString();
        }
        @JavascriptInterface public void account(String command,String json){
            runOnUiThread(()->accounts.action(command,json));
        }
        @JavascriptInterface public void save(String json) throws JSONException {
            Store.save(MainActivity.this,new JSONObject(json));
        }
        @JavascriptInterface public void manual(String id,String json) throws JSONException {
            Store.manual(MainActivity.this,id,json.isEmpty()?null:new JSONObject(json));
        }
        @JavascriptInterface public void restore(String json) throws JSONException {
            Store.restore(MainActivity.this,new JSONObject(json));
        }
        @JavascriptInterface public void exportBackup(String json) {
            if(json==null || json.isEmpty() || json.length()>10_000_000) return;
            File folder=new File(getCacheDir(),"replays");
            File file=new File(folder,"Tempo-Backup.json");
            if(folder.isDirectory() || folder.mkdir()) {
                try(FileOutputStream out=new FileOutputStream(file)) {
                    out.write(json.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    Uri uri=FileProvider.getUriForFile(MainActivity.this,getPackageName()+".files",file);
                    Intent send=new Intent(Intent.ACTION_SEND)
                        .setType("application/json")
                        .putExtra(Intent.EXTRA_STREAM,uri)
                        .putExtra(Intent.EXTRA_SUBJECT,"Tempo backup")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    send.setClipData(ClipData.newRawUri("",uri));
                    runOnUiThread(()->{
                        if(!isDestroyed()) {
                            try {startActivity(Intent.createChooser(send,"Export Tempo backup"));}
                            catch(ActivityNotFoundException ignored){}
                        }
                    });
                } catch(IOException ignored){}
            }
        }
        @JavascriptInterface public void locate(){runOnUiThread(MainActivity.this::position);}
        @JavascriptInterface public void cancelLocation(){runOnUiThread(MainActivity.this::cancelFix);}
        @JavascriptInterface public void feedback(String kind){
            runOnUiThread(()->{
                int effect=HapticFeedbackConstants.CLOCK_TICK;
                if("confirm".equals(kind)) effect=Build.VERSION.SDK_INT>=30?
                    HapticFeedbackConstants.CONFIRM:HapticFeedbackConstants.VIRTUAL_KEY;
                web.performHapticFeedback(effect);
            });
        }
        @JavascriptInterface public boolean testReminder(){return Companion.test(MainActivity.this);}
        @JavascriptInterface public void updates(){runOnUiThread(updates::settings);}
        @JavascriptInterface public boolean refreshWidgets(){return Companion.refreshWidgets(MainActivity.this);}
        @JavascriptInterface public void pin(String widget){
            runOnUiThread(()->{
                android.appwidget.AppWidgetManager manager=android.appwidget.AppWidgetManager.getInstance(MainActivity.this);
                boolean requested=false;
                try {
                    requested=manager.isRequestPinAppWidgetSupported() &&
                        manager.requestPinAppWidget(new ComponentName(MainActivity.this,
                            "week".equals(widget)?WeekWidget.class:TodayWidget.class),null,Companion.pinCallback(MainActivity.this));
                } catch(RuntimeException unavailable) {
                    android.util.Log.w("Tempo","Launcher could not request widget",unavailable);
                }
                if(!isDestroyed()) web.evaluateJavascript("window.tempoPinResult?.("+requested+")",null);
            });
        }
        @JavascriptInterface public void permission(String step){
            runOnUiThread(()->{
                switch(step) {
                    case "notify" -> {
                        if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                                !=android.content.pm.PackageManager.PERMISSION_GRANTED &&
                                (!Store.prefs(MainActivity.this).getBoolean("askedNotify",false) ||
                                shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))) {
                            Store.prefs(MainActivity.this).edit().putBoolean("askedNotify",true).apply();
                            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},4);
                        } else if(getSystemService(android.app.NotificationManager.class).areNotificationsEnabled() &&
                                getSystemService(android.app.NotificationManager.class).getNotificationChannel(Companion.CHANNEL)!=null)
                            startActivity(new Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName())
                                .putExtra(Settings.EXTRA_CHANNEL_ID,Companion.CHANNEL));
                        else startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()));
                    }
                    case "precise" -> askFine(2);
                    case "gps" -> startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
                    case "background" -> {
                        if(Build.VERSION.SDK_INT==29) requestPermissions(new String[]{Manifest.permission.ACCESS_BACKGROUND_LOCATION},3);
                        else appSettings();
                    }
                    case "settings" -> appSettings();
                    case "pending","error","repair" -> {
                        Store.prefs(MainActivity.this).edit().remove("retryAttempts").apply();
                        FenceReceiver.sync(MainActivity.this,MainActivity.this::refresh);
                    }
                }
            });
        }
        private void appSettings(){
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())));
        }
        @JavascriptInterface public void share(String summary,String jpeg){
            Intent send=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,summary);
            File folder=new File(getCacheDir(),"replays");
            File file=new File(folder,"Tempo-Replay.jpg");
            if((folder.isDirectory()||folder.mkdir()) && !jpeg.isEmpty() && jpeg.length()<3000000) {
                try(FileOutputStream out=new FileOutputStream(file)) {
                    out.write(android.util.Base64.decode(jpeg,android.util.Base64.DEFAULT));
                    Uri uri=FileProvider.getUriForFile(MainActivity.this,getPackageName()+".files",file);
                    send.setType("image/jpeg").putExtra(Intent.EXTRA_STREAM,uri)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    send.setClipData(ClipData.newRawUri("",uri));
                } catch(IOException | IllegalArgumentException ignored) { /* share the text summary */ }
            }
            runOnUiThread(()->{
                if(!isDestroyed()) {
                    try {startActivity(Intent.createChooser(send,"Share your Replay"));}
                    catch(ActivityNotFoundException ignored){}
                }
            });
        }
    }
}
