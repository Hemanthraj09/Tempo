package app.tempo.gym;

import android.content.*;
import android.os.CancellationSignal;
import androidx.credentials.*;
import androidx.credentials.exceptions.*;
import com.google.android.libraries.identity.googleid.*;
import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.*;
import org.json.*;

final class Accounts {
    private final MainActivity host;
    private final FirebaseAuth auth=FirebaseAuth.getInstance();
    private boolean busy;
    private String countedVisits;
    private int guestCount;
    Accounts(MainActivity host){this.host=host;}
    JSONObject info() throws JSONException {
        String uid=AccountData.uid(host);
        FirebaseUser u=auth.getCurrentUser();
        SharedPreferences p=Store.prefs(host);
        boolean signed=!uid.isEmpty() && u!=null && uid.equals(u.getUid());
        boolean guest=AccountData.session(host).getBoolean("guest",false);
        String raw=AccountData.local(host,"").getString("visits","[]");
        if(!raw.equals(countedVisits)){
            guestCount=new JSONArray(raw).length();
            countedVisits=raw;
        }
        return new JSONObject().put("signed",signed).put("guest",guest)
            .put("email",signed?u.getEmail():"").put("name",signed?u.getDisplayName():"")
            .put("verified",signed && u.isEmailVerified())
            .put("cloud",p.getString("cloud","Waiting to sync")).put("synced",p.getLong("synced",0))
            .put("imported",p.getBoolean("imported",false))
            .put("guestPlan",AccountData.local(host,"").contains("config"))
            .put("guestVisits",guestCount);
    }
    private void finish(String message,boolean reload){
        busy=false;
        if(!host.isDestroyed()) host.accountResult(message,reload);
    }
    private void fail(Exception failure){
        String text="Couldn’t complete that. Check your connection and try again.";
        if(failure instanceof FirebaseAuthWeakPasswordException) text="Choose a stronger password.";
        else if(failure instanceof FirebaseAuthUserCollisionException) text="This email has an account. Try signing in.";
        else if(failure instanceof FirebaseAuthInvalidCredentialsException || failure instanceof FirebaseAuthInvalidUserException)
            text="Check your email and password, or try Google sign-in.";
        else if(failure instanceof FirebaseAuthRecentLoginRequiredException) text="Sign out and back in before deleting.";
        else if(failure instanceof GetCredentialException) text="Google sign-in closed. Check the Google account on this phone or use email.";
        finish(text,false);
    }
    private void switchTo(String id,boolean copy,boolean guest) throws JSONException {
        synchronized(Store.class){
            if(copy) AccountData.copyGuest(host,id);
            Cloud.reset();
            SharedPreferences next=AccountData.local(host,id);
            next.edit().putString("version",java.util.UUID.randomUUID().toString()).remove("tracking").remove("trackUntil")
                .remove("lastEvent").remove("registeredAt").remove("retryAt").remove("retryAttempts").apply();
            AccountData.session(host).edit().putString("uid",id).putBoolean("guest",guest).apply();
            host.accountChanged();
        }
    }
    private void signed(Task<AuthResult> task,boolean copy,boolean created){
        if(!task.isSuccessful()){fail(task.getException());return;}
        FirebaseUser u=task.getResult().getUser();
        try {
            switchTo(u.getUid(),copy,false);
            if(created) u.sendEmailVerification().addOnCompleteListener(t->
                finish(t.isSuccessful()?"Check your email to verify your account.":"Use Resend verification in Settings.",true));
            else finish("",true);
        } catch(Exception error){auth.signOut();fail(error);}
    }
    private void google(boolean copy){
        GetSignInWithGoogleOption option=new GetSignInWithGoogleOption.Builder(host.getString(R.string.default_web_client_id)).build();
        GetCredentialRequest request=new GetCredentialRequest.Builder().addCredentialOption(option).build();
        CredentialManager.create(host).getCredentialAsync(host,request,new CancellationSignal(),
            androidx.core.content.ContextCompat.getMainExecutor(host),
            new CredentialManagerCallback<GetCredentialResponse,GetCredentialException>(){
                public void onError(GetCredentialException e){
                    if(e instanceof NoCredentialException)
                        finish("Add a Google account on this phone or sign in with email.",false);
                    else fail(e);
                }
                public void onResult(GetCredentialResponse result){
                    try {
                        GoogleIdTokenCredential token=GoogleIdTokenCredential.createFrom(result.getCredential().getData());
                        auth.signInWithCredential(GoogleAuthProvider.getCredential(token.getIdToken(),null))
                            .addOnCompleteListener(t->signed(t,copy,false));
                    } catch(Exception e){fail(e);}
                }
            });
    }
    private void logout(boolean erase) throws JSONException {
        String old=AccountData.uid(host);
        auth.signOut();
        switchTo("",false,false);
        if(erase && !old.isEmpty()) AccountData.local(host,old).edit().clear().apply();
        CredentialManager.create(host).clearCredentialStateAsync(new ClearCredentialStateRequest(),null,
            androidx.core.content.ContextCompat.getMainExecutor(host),
            new CredentialManagerCallback<Void,ClearCredentialException>(){
                public void onResult(Void v){}
                public void onError(ClearCredentialException error){}
            });
        finish("",true);
    }
    private void delete(FirebaseUser user){
        long recent=user.getMetadata()==null?0:user.getMetadata().getLastSignInTimestamp();
        if(System.currentTimeMillis()-recent>180000 || Cloud.busy()){
            finish("Wait for sync, then sign out and sign back in before deleting.",false);
            return;
        }
        Cloud.reset();
        Cloud.deleting=true;
        // A queued offline delete must never run after a failed account request.
        com.google.firebase.firestore.FirebaseFirestore.getInstance().runTransaction(tx->{
            tx.delete(Cloud.doc(user.getUid()));
            return true;
        }).addOnCompleteListener(t->{
            if(!t.isSuccessful()){Cloud.reset();fail(t.getException());return;}
            user.delete().addOnCompleteListener(d->{
                if(!d.isSuccessful()){Cloud.reset();Cloud.start(host);fail(d.getException());return;}
                try {logout(true);}catch(Exception e){fail(e);}
            });
        });
    }
    void action(String command,String json){
        if(busy) return;
        busy=true;
        try {
            JSONObject fields=new JSONObject(json);
            String email=fields.optString("email").trim(),pass=fields.optString("password");
            boolean copy=fields.optBoolean("copy");
            FirebaseUser user=auth.getCurrentUser();
            String uid=AccountData.uid(host);
            if(!uid.isEmpty() && (user==null || !uid.equals(user.getUid()))){logout(false);return;}
            if(uid.isEmpty()){
                switch(command){
                    case "guest" -> {switchTo("",false,true);finish("",true);}
                    case "google" -> google(copy);
                    case "register" -> auth.createUserWithEmailAndPassword(email,pass).addOnCompleteListener(t->signed(t,copy,true));
                    case "login" -> auth.signInWithEmailAndPassword(email,pass).addOnCompleteListener(t->signed(t,copy,false));
                    case "reset" -> auth.sendPasswordResetEmail(email).addOnCompleteListener(t->{
                        if(t.isSuccessful()) finish("Check your inbox for a reset link.",false);else fail(t.getException());
                    });
                    default -> finish("Sign in first.",false);
                }
                return;
            }
            switch(command){
                case "logout" -> logout(false);
                case "delete" -> delete(user);
                case "import" -> {
                    synchronized(Store.class){AccountData.copyGuest(host,uid);}
                    host.accountChanged();
                    finish("Guest history copied.",true);
                }
                case "verify" -> user.sendEmailVerification().addOnCompleteListener(t->{
                    if(t.isSuccessful()) finish("Verification email sent.",false);else fail(t.getException());
                });
                case "sync" -> user.reload().addOnCompleteListener(t->{
                    if(!t.isSuccessful()){fail(t.getException());return;}
                    if(!user.isEmailVerified()){finish("Verify your email first.",false);return;}
                    user.getIdToken(true).addOnCompleteListener(token->{
                        if(!token.isSuccessful()){fail(token.getException());return;}
                        Cloud.start(host,true);
                        finish("Sync requested.",false);
                    });
                });
                default -> finish("Unknown account action.",false);
            }
        } catch(Exception e){fail(e);}
    }
}
