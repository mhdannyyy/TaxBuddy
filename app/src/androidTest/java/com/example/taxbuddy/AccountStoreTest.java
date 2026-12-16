package com.example.taxbuddy;

import android.content.Context;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import org.json.JSONObject;
import org.junit.Test;
import org.junit.runner.RunWith;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.math.BigDecimal;
import java.util.UUID;
import static org.junit.Assert.*;
import static org.junit.Assume.assumeTrue;

@RunWith(AndroidJUnit4.class)
public final class AccountStoreTest {
    @Test public void privateCloudRecordsSurviveAnotherSession() throws Exception {
        assumeTrue("Explicit live Firebase test", "true".equals(
                InstrumentationRegistry.getArguments().getString("liveFirebase")));
        Context c = InstrumentationRegistry.getInstrumentation().getTargetContext();
        String run = UUID.randomUUID().toString();
        FirebaseApp app = FirebaseApp.initializeApp(c, FirebaseApp.getInstance().getOptions(), run);
        FirebaseAuth auth = FirebaseAuth.getInstance(app);
        String email = "android-" + run + "@example.com";
        String password = UUID.randomUUID().toString();
        FirebaseUser user = Tasks.await(auth.createUserWithEmailAndPassword(email, password)).getUser();
        CloudAccount first = new CloudAccount(user.getUid(), app);
        File receipt = File.createTempFile("sample-", ".pdf", ReceiptHelper.receiptsDir(c));
        byte[] sample = "%PDF-1.4 sample".getBytes("UTF-8");
        try {
            try (FileOutputStream out = new FileOutputStream(receipt)) { out.write(sample); }
            Expense expense = new Expense(123, "g9", "Test", new BigDecimal("24.90"), 123, receipt.getPath());
            JSONObject changes = ExpenseStore.save(c, expense);
            changes.put("records/inputs/b1", "35000.90");
            changes.put("records/history/r456", new JSONObject().put("id",456).put("label","Test estimate"));
            first.write(changes);
            auth.signOut();
            Tasks.await(auth.signInWithEmailAndPassword(email, password));
            CloudAccount second = new CloudAccount(user.getUid(), app);
            android.content.SharedPreferences legacy = c.getSharedPreferences("tax_inputs_" + user.getUid(), Context.MODE_PRIVATE);
            assertTrue(legacy.edit().putString("legacy", "10.05").commit());
            second.setData(second.load(c));
            assertEquals("10.05", second.group("inputs").getString("legacy"));
            assertTrue(legacy.getAll().isEmpty());
            assertEquals(new BigDecimal("24.90"), second.total("g9"));
            assertEquals("35000.90", second.group("inputs").getString("b1"));
            assertEquals("Test estimate", second.group("history").getJSONObject("r456").getString("label"));
            JSONObject restored = second.group("expenses").getJSONObject("r123");
            assertEquals("24.90", restored.getString("amount"));
            File download = second.preview(c, restored.getString("receipt"));
            try { assertArrayEquals(sample, CloudAccount.bytes(new FileInputStream(download), 100)); }
            finally { download.delete(); }
            JSONObject update = new JSONObject().put("records/history/r456/label","Renamed");
            ExpenseStore.remove(update, expense);
            second.write(update);
            JSONObject edited = first.load(c);
            assertFalse(edited.has("expenses"));
            assertEquals("Renamed", edited.getJSONObject("history").getJSONObject("r456").getString("label"));
            // Several tax relief names contain slashes, which Firebase rejects in keys.
            java.util.Map<String, BigDecimal> inputs = new java.util.HashMap<>();
            inputs.put("b1", new BigDecimal("54500"));
            for (String key : new String[]{"g2", "g18", "g19", "g21"}) {
                inputs.put(key, new BigDecimal("100"));
            }
            TaxCalculator.Result result = TaxCalculator.calculate(inputs);
            TaxRecord estimate = TaxRecord.fromResult(789, "YA 2025", "Test", 123, result);
            JSONObject record = TaxRecordStore.save(estimate).getJSONObject("records/history/r789");
            first.createRecord(789, record);
            JSONObject restoredEstimate = second.readRecord(789);
            assertEquals(result.b28.toPlainString(), restoredEstimate.getString("b28"));
            assertEquals(result.reliefs, TaxRecordStore.readReliefs(restoredEstimate));
            JSONObject oldRecord = new JSONObject().put("reliefs", new JSONObject().put("G1 Individual", "9000"));
            assertEquals(new BigDecimal("9000"), TaxRecordStore.readReliefs(oldRecord).get("G1 Individual"));
            first.deleteAll();
            assertEquals(0, second.load(c).length());
        } finally {
            receipt.delete();
            try {
                if (auth.getCurrentUser() == null) Tasks.await(auth.signInWithEmailAndPassword(email, password));
                first.deleteAll();
                Tasks.await(auth.getCurrentUser().delete());
            } finally { app.delete(); }
        }
    }
}
