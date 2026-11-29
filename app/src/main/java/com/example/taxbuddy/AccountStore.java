package com.example.taxbuddy;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.os.Build;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Locale;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/** Device-only accounts. An unlocked session lasts for the lifetime of the app process. */
final class AccountStore extends SQLiteOpenHelper {
    static final long NO_ACCOUNT = -1;
    private static AccountStore instance;
    private final SecureRandom random = new SecureRandom();
    private long signedInId = NO_ACCOUNT;

    static synchronized AccountStore get(Context context) {
        if (instance == null) instance = new AccountStore(context.getApplicationContext());
        return instance;
    }

    private AccountStore(Context context) {
        super(context, "accounts.db", null, 1);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE accounts (id INTEGER PRIMARY KEY AUTOINCREMENT, "
                + "email TEXT NOT NULL UNIQUE, name TEXT NOT NULL, salt BLOB NOT NULL, "
                + "verifier BLOB NOT NULL, algorithm TEXT NOT NULL, rounds INTEGER NOT NULL, income TEXT)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        throw new IllegalStateException("Missing migration to schema " + newVersion);
    }

    long session() { return signedInId; }
    void openSession(long id) { signedInId = id; }
    void signOut() { signedInId = NO_ACCOUNT; }

    static String emailKey(String email) { return email.trim().toLowerCase(Locale.ROOT); }

    long register(String email, String name, String password) throws GeneralSecurityException {
        ContentValues values = credentials(password);
        values.put("email", emailKey(email));
        values.put("name", name.trim());
        return getWritableDatabase().insertOrThrow("accounts", null, values);
    }

    long authenticate(String email, String password) throws GeneralSecurityException {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT id,salt,verifier,algorithm,rounds "
                + "FROM accounts WHERE email=?", new String[]{emailKey(email)})) {
            return c.moveToFirst() && matches(c, password) ? c.getLong(0) : NO_ACCOUNT;
        }
    }

    private boolean verify(long id, String password) throws GeneralSecurityException {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT id,salt,verifier,algorithm,rounds "
                + "FROM accounts WHERE id=?", key(id))) {
            return c.moveToFirst() && matches(c, password);
        }
    }

    private static boolean matches(Cursor c, String password) throws GeneralSecurityException {
        byte[] actual = derive(password, c.getBlob(1), c.getString(3), c.getInt(4));
        try {
            return MessageDigest.isEqual(actual, c.getBlob(2));
        } finally {
            Arrays.fill(actual, (byte) 0);
        }
    }

    private ContentValues credentials(String password) throws GeneralSecurityException {
        byte[] salt = new byte[16];
        random.nextBytes(salt);
        boolean modern = Build.VERSION.SDK_INT >= 26;
        String algorithm = modern ? "PBKDF2WithHmacSHA256" : "PBKDF2WithHmacSHA1";
        int rounds = modern ? 600_000 : 1_300_000;
        ContentValues v = new ContentValues();
        v.put("salt", salt);
        v.put("algorithm", algorithm);
        v.put("rounds", rounds);
        v.put("verifier", derive(password, salt, algorithm, rounds));
        return v;
    }

    private static byte[] derive(String password, byte[] salt, String algorithm, int rounds)
            throws GeneralSecurityException {
        char[] chars = password.toCharArray();
        PBEKeySpec spec = new PBEKeySpec(chars, salt, rounds, 256);
        Arrays.fill(chars, '\0');
        try {
            return SecretKeyFactory.getInstance(algorithm).generateSecret(spec).getEncoded();
        } finally {
            spec.clearPassword();
        }
    }

    static final class Profile {
        final String name, email, income;
        Profile(Cursor c) {
            name = c.getString(0);
            email = c.getString(1);
            income = c.getString(2);
        }
    }

    Profile profile(long id) {
        try (Cursor c = getReadableDatabase().rawQuery("SELECT name,email,income FROM accounts WHERE id=?", key(id))) {
            return c.moveToFirst() ? new Profile(c) : null;
        }
    }

    private static String[] key(long id) { return new String[]{Long.toString(id)}; }

    private boolean update(long id, String column, String value) {
        ContentValues values = new ContentValues();
        values.put(column, value);
        return getWritableDatabase().update("accounts", values, "id=?", key(id)) == 1;
    }

    boolean rename(long id, String name) { return update(id, "name", name.trim()); }
    boolean setIncome(long id, String income) { return update(id, "income", income); }

    boolean changePassword(long id, String current, String replacement) throws GeneralSecurityException {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            if (!verify(id, current)) return false;
            boolean saved = db.update("accounts", credentials(replacement), "id=?", key(id)) == 1;
            db.setTransactionSuccessful();
            return saved;
        } finally {
            db.endTransaction();
        }
    }

    boolean delete(long id, String password) throws GeneralSecurityException {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            if (!verify(id, password)) return false;
            boolean deleted = db.delete("accounts", "id=?", key(id)) == 1;
            db.setTransactionSuccessful();
            return deleted;
        } finally {
            db.endTransaction();
        }
    }
}
