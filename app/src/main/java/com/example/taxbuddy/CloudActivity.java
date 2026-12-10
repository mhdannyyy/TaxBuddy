package com.example.taxbuddy;

import android.os.Bundle;
import android.widget.ProgressBar;
import android.widget.Button;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import org.json.JSONObject;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

abstract class CloudActivity extends AppCompatActivity {
    static final ExecutorService IO = Executors.newSingleThreadExecutor();
    CloudAccount cloud;
    private boolean ready, working;
    private int generation;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        String uid = AccountStore.get(this).session();
        if (uid == null) { AccountScreen.goToLogin(this, 0); return; }
        cloud = new CloudAccount(uid);
        setContentView(new ProgressBar(this));
    }

    @Override protected void onResume() {
        super.onResume();
        if (cloud == null || working) return;
        if (ready && this instanceof EntryActivity) return;
        load();
    }

    private boolean current() {
        return !isFinishing() && !isDestroyed() && cloud.uid.equals(AccountStore.get(this).session());
    }

    private void load() {
        int version = ++generation;
        if (ready) findViewById(android.R.id.content).setVisibility(android.view.View.INVISIBLE);
        IO.execute(() -> {
            try {
                JSONObject records = cloud.load(this);
                runOnUiThread(() -> {
                    if (!current() || version != generation) return;
                    try { cloud.setData(records); }
                    catch (Exception e) {
                        new AlertDialog.Builder(this).setMessage("This account contains an unreadable expense.")
                                .setPositiveButton("Close", (d, w) -> finish()).show();
                        return;
                    }
                    findViewById(android.R.id.content).setVisibility(android.view.View.VISIBLE);
                    if (!ready) { ready = true; showRecords(); }
                    if (!isFinishing()) refreshRecords();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (!current() || version != generation) return;
                    Button retry = new Button(this);
                    retry.setText("Could not load your records. Tap to retry");
                    retry.setOnClickListener(v -> load());
                    ready = false;
                    setContentView(retry);
                    findViewById(android.R.id.content).setVisibility(android.view.View.VISIBLE);
                });
            }
        });
    }

    abstract void showRecords();
    void refreshRecords() { }
    interface Changes { JSONObject prepare() throws Exception; }

    void saveCloud(Changes changes, Runnable saved) {
        persist(changes,saved,0);
    }

    void persist(Changes changes,Runnable saved,long newRecordId) {
        if (working || !current()) return;
        working = true;
        ++generation;
        AlertDialog progress = new AlertDialog.Builder(this).setMessage("Saving to Firebase…").setCancelable(false).show();
        IO.execute(() -> {
            try {
                JSONObject patch = changes.prepare();
                if(newRecordId==0)cloud.write(patch);
                else {
                    String path="records/history/r"+newRecordId;
                    cloud.createRecord(newRecordId,patch.getJSONObject(path));
                    // Retrieve the authoritative record on retries, including its label and read status.
                    patch.put(path,cloud.readRecord(newRecordId));
                }
                runOnUiThread(() -> {
                    if (!current()) return;
                    working = false;
                    progress.dismiss();
                    try { cloud.apply(patch); } catch (Exception e) { load(); return; }
                    saved.run();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (!current()) return;
                    working = false;
                    progress.dismiss();
                    String reason = "Choose a receipt of 6 MiB or less.".equals(e.getMessage()) ? e.getMessage()
                            : "Check your connection and try again.";
                    new AlertDialog.Builder(this).setTitle("Save could not be confirmed").setMessage(reason)
                            .setPositiveButton("OK",null).show();
                });
            }
        });
    }
}
