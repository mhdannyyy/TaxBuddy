package com.example.taxbuddy;

import android.content.Context;

import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseAuthUserCollisionException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;

import java.util.concurrent.ExecutionException;

final class AccountStore {
    static final long NO_ACCOUNT = -1, SUCCESS = 1;
    private static AccountStore instance;
    private final FirebaseAuth auth = FirebaseAuth.getInstance();

    static synchronized AccountStore get(Context context) {
        if (instance == null) instance = new AccountStore();
        return instance;
    }

    String session() {
        FirebaseUser user = auth.getCurrentUser();
        return user == null ? null : user.getUid();
    }

    void signOut() { auth.signOut(); }

    long register(String email, String name, String password) throws Exception {
        FirebaseUser user;
        try {
            user = Tasks.await(auth.createUserWithEmailAndPassword(email, password)).getUser();
        } catch (ExecutionException e) {
            if (e.getCause() instanceof FirebaseAuthUserCollisionException) return AccountWork.DUPLICATE;
            throw e;
        }
        Tasks.await(user.updateProfile(new UserProfileChangeRequest.Builder().setDisplayName(name).build()));
        return SUCCESS;
    }

    long authenticate(String email, String password) throws Exception {
        try {
            Tasks.await(auth.signInWithEmailAndPassword(email, password));
            return SUCCESS;
        } catch (ExecutionException e) {
            if (invalidCredentials(e)) return NO_ACCOUNT;
            throw e;
        }
    }

    private static boolean invalidCredentials(ExecutionException e) {
        return e.getCause() instanceof FirebaseAuthInvalidCredentialsException
                || e.getCause() instanceof FirebaseAuthInvalidUserException;
    }

    FirebaseUser user(String uid) {
        FirebaseUser user = auth.getCurrentUser();
        return user != null && user.getUid().equals(uid) ? user : null;
    }

    boolean secureChange(String uid, String password, String replacement) throws Exception {
        FirebaseUser user = user(uid);
        if (user == null) return false;
        try {
            Tasks.await(user.reauthenticate(EmailAuthProvider.getCredential(user.getEmail(), password)));
        } catch (ExecutionException e) {
            if (invalidCredentials(e)) return false;
            throw e;
        }
        if (replacement == null) {
            new CloudAccount(uid).deleteAll();
            Tasks.await(user.delete());
        }
        else Tasks.await(user.updatePassword(replacement));
        return true;
    }
}
