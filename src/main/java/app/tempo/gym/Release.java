package app.tempo.gym;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Network;
import android.os.Build;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.function.IntConsumer;
import org.json.*;

// The only accepted source is this project's stable GitHub release.
final class Release {
    static final String REPO="Hemanthraj09/Tempo";
    static final String API="https://api.github.com/repos/"+REPO+"/releases/latest";
    static final int MAX_BYTES=64*1024*1024;
    final String tag,notes,digest;
    final int size;
    Release(String tag,String notes,String digest,int size) throws IOException {
        require(valid(tag) && digest.matches("sha256:[0-9a-f]{64}") && size>0 && size<=MAX_BYTES);
        this.tag=tag;
        this.notes=notes.substring(0,Math.min(notes.length(),2000)).trim();
        this.digest=digest;
        this.size=size;
    }
    static void require(boolean ok) throws IOException {
        if(!ok) throw new IOException("Invalid Tempo update");
    }
    static boolean valid(String tag) {return tag.matches("v[0-9]{1,6}([.][0-9]{1,6}){1,2}");}
    static boolean newer(String tag,String current) {
        if(!valid(tag) || !valid("v"+current)) return false;
        String[] a=tag.substring(1).split("[.]"),b=current.split("[.]");
        for(int i=0;i<3;i++) {
            int x=i<a.length?Integer.parseInt(a[i]):0,y=i<b.length?Integer.parseInt(b[i]):0;
            if(x!=y) return x>y;
        }
        return false;
    }
    static String url(String tag) {
        return "https://github.com/"+REPO+"/releases/download/"+tag+"/Tempo-"+tag+".apk";
    }
    static Release parse(JSONObject data) throws JSONException,IOException {
        require(!data.getBoolean("draft") && !data.getBoolean("prerelease"));
        String tag=data.getString("tag_name");
        require(valid(tag));
        JSONArray assets=data.getJSONArray("assets");
        for(int i=0;i<assets.length();i++) {
            JSONObject a=assets.getJSONObject(i);
            if(!url(tag).equals(a.optString("browser_download_url"))) continue;
            long bytes=a.getLong("size");
            require(bytes>0 && bytes<=MAX_BYTES && "uploaded".equals(a.optString("state")));
            return new Release(tag,data.optString("body",""),a.getString("digest"),(int)bytes);
        }
        throw new IOException("Missing release asset");
    }
    static boolean trusted(URL url) {
        String h=url.getHost();
        return "https".equals(url.getProtocol()) && url.getUserInfo()==null && url.getPort()==-1 &&
            ("api.github.com".equals(h) || "github.com".equals(h) ||
             "release-assets.githubusercontent.com".equals(h) || "objects.githubusercontent.com".equals(h));
    }
    private static HttpURLConnection open(String source,Network wifi) throws IOException {
        URL url=new URL(source);
        for(int hop=0;hop<4;hop++) {
            require(trusted(url));
            HttpURLConnection c=(HttpURLConnection)(wifi==null?url.openConnection():wifi.openConnection(url));
            c.setUseCaches(false);
            c.setInstanceFollowRedirects(false);
            c.setConnectTimeout(12000);
            c.setReadTimeout(20000);
            c.setRequestProperty("User-Agent","Tempo-Android-Updater");
            c.setRequestProperty("Accept-Encoding","identity");
            try {
                int code=c.getResponseCode();
                if(code==200) return c;
                String to=c.getHeaderField("Location");
                require(to!=null && (code==301 || code==302 || code==307 || code==308));
                url=new URL(url,to);
            } catch(IOException e) {c.disconnect();throw e;}
            c.disconnect();
        }
        throw new IOException("Too many redirects");
    }
    static Release latest() throws IOException,JSONException {
        HttpURLConnection c=open(API,null);
        try(InputStream in=c.getInputStream();ByteArrayOutputStream out=new ByteArrayOutputStream()) {
            byte[] buf=new byte[8192];
            for(int n;(n=in.read(buf))!=-1;) {
                require(out.size()+n<=512*1024);
                out.write(buf,0,n);
            }
            return parse(new JSONObject(out.toString(StandardCharsets.UTF_8.name())));
        } finally {c.disconnect();}
    }
    void copy(InputStream in,OutputStream out,IntConsumer progress) throws Exception {
        MessageDigest hash=MessageDigest.getInstance("SHA-256");
        byte[] buf=new byte[32768];
        int total=0,last=-1;
        for(int n;(n=in.read(buf))!=-1;) {
            total+=n;
            require(total<=size && !Thread.currentThread().isInterrupted());
            hash.update(buf,0,n);
            out.write(buf,0,n);
            int percent=(int)(100L*total/size);
            if(last!=percent){last=percent;progress.accept(percent);}
        }
        require(total==size);
        StringBuilder hex=new StringBuilder("sha256:");
        for(byte b:hash.digest()) hex.append(Integer.toHexString((b&255)+256).substring(1));
        require(digest.equals(hex.toString()));
    }
    @SuppressWarnings("deprecation")
    private static Signature[] signers(PackageInfo info) {
        if(Build.VERSION.SDK_INT>=28) return info.signingInfo==null?null:info.signingInfo.getApkContentsSigners();
        return info.signatures;
    }
    @SuppressWarnings("deprecation")
    static long code(PackageInfo info) {
        return Build.VERSION.SDK_INT>=28?info.getLongVersionCode():info.versionCode;
    }
    @SuppressWarnings("deprecation")
    void verify(Context c,File file) throws Exception {
        PackageManager pm=c.getPackageManager();
        int flags=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
        PackageInfo installed=pm.getPackageInfo(c.getPackageName(),flags);
        PackageInfo apk=pm.getPackageArchiveInfo(file.getAbsolutePath(),flags);
        verifyPair(installed,apk);
    }
    void verifyPair(PackageInfo installed,PackageInfo apk) throws IOException {
        require(apk!=null && installed.packageName.equals(apk.packageName) && code(apk)>code(installed)
            && tag.equals("v"+apk.versionName) && newer(tag,installed.versionName));
        Signature[] current=signers(installed);
        require(current!=null && current.length>0 && Arrays.equals(current,signers(apk)));
    }
    File download(Context c,Network wifi,IntConsumer progress) throws Exception {
        File dir=new File(c.getCacheDir(),"updates");
        require(dir.isDirectory() || dir.mkdirs());
        File file=new File(dir,"Tempo-"+tag+".apk");
        HttpURLConnection conn=open(url(tag),wifi);
        boolean ok=false;
        try {
            try(InputStream in=conn.getInputStream();FileOutputStream out=new FileOutputStream(file)) {
                copy(in,out,progress);
            }
            verify(c,file);
            ok=true;
            return file;
        } finally {
            conn.disconnect();
            if(!ok && file.exists()) file.delete();
        }
    }
}
