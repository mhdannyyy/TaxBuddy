package com.example.taxbuddy;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.FirebaseApp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Network operations run on the screen's worker. Only account metadata and records are loaded together. */
final class CloudAccount {
    private static final int MAX_RECEIPT = 6 * 1024 * 1024;
    static long newId() { return UUID.randomUUID().getLeastSignificantBits() & 0x001fffffffffffffL; }
    final String uid;
    JSONObject data = new JSONObject();
    private final FirebaseApp app;
    CloudAccount(String uid) { this(uid, FirebaseApp.getInstance()); }
    CloudAccount(String uid, FirebaseApp app) { this.uid = uid; this.app = app; }

    private HttpURLConnection connect(String path, String method) throws Exception {
        FirebaseUser user = FirebaseAuth.getInstance(app).getCurrentUser();
        if (user == null || !uid.equals(user.getUid())) throw new IOException("Sign in again.");
        String token = Tasks.await(user.getIdToken(false), 20, TimeUnit.SECONDS).getToken();
        String endpoint = app.getOptions().getDatabaseUrl();
        HttpURLConnection conn = (HttpURLConnection) new URL(endpoint + "/users/" + uid + path
                + ".json?auth=" + token).openConnection();
        conn.setInstanceFollowRedirects(false);
        conn.setUseCaches(false);
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setRequestMethod(method);
        return conn;
    }

    static byte[] bytes(InputStream in, int limit) throws IOException {
        try (InputStream input = in; ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = input.read(buf)) != -1) {
                if (out.size() + n > limit) throw new IOException("File exceeds the supported size.");
                out.write(buf, 0, n);
            }
            return out.toByteArray();
        }
    }

    private static String response(HttpURLConnection conn) throws IOException {
        int status = conn.getResponseCode();
        if (status / 100 != 2) throw new IOException("Firebase returned " + status);
        return new String(bytes(conn.getInputStream(), Integer.MAX_VALUE), StandardCharsets.UTF_8);
    }

    private String read(String path) throws Exception {
        HttpURLConnection conn = connect(path, "GET");
        try { return response(conn); } finally { conn.disconnect(); }
    }

    private static void send(HttpURLConnection conn, JSONObject object) throws IOException {
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        try (OutputStream out = conn.getOutputStream()) { out.write(object.toString().getBytes(StandardCharsets.UTF_8)); }
    }

    JSONObject load(Context context) throws Exception {
        migrate(context);
        String json = read("/records");
        return "null".equals(json) ? new JSONObject() : new JSONObject(json);
    }

    private final Map<String, java.math.BigDecimal> totals = new HashMap<>();

    void setData(JSONObject records) throws Exception {
        data = records;
        rebuildTotals();
    }

    java.math.BigDecimal total(String key) {
        return totals.getOrDefault(key, java.math.BigDecimal.ZERO);
    }

    private void rebuildTotals() throws Exception {
        totals.clear();
        JSONObject expenses = group("expenses");
        Iterator<String> keys = expenses.keys();
        while (keys.hasNext()) {
            JSONObject row = expenses.getJSONObject(keys.next());
            String field = row.getString("key");
            totals.put(field, total(field).add(new java.math.BigDecimal(row.getString("amount"))));
        }
    }

    JSONObject group(String name) {
        JSONObject group = data.optJSONObject(name);
        return group == null ? new JSONObject() : group;
    }

    void deleteAll() throws Exception {
        HttpURLConnection conn = connect("", "DELETE");
        try { response(conn); } finally { conn.disconnect(); }
    }

    JSONObject readRecord(long id) throws Exception {
        return new JSONObject(read("/records/history/r"+id));
    }

    void createRecord(long id, JSONObject record) throws Exception {
        String path="/records/history/r"+id;
        HttpURLConnection conn=connect(path,"PUT");
        try {
            conn.setRequestProperty("If-Match","null_etag");
            send(conn,record);
            if(conn.getResponseCode()==412) return; // The same draft was already submitted.
            response(conn);
        } finally { conn.disconnect(); }
    }

    void write(JSONObject patch) throws Exception {
        if (patch.length() == 0) return;
        // Edits inside an existing History row must never recreate a record after deletion.
        JSONObject remaining=new JSONObject();
        Iterator<String> keys=patch.keys();
        while(keys.hasNext()){
            String key=keys.next();
            String[] parts=key.split("/");
            if(parts.length>=4 && parts[0].equals("records") && parts[1].equals("history")){
                updateExisting(parts,patch.get(key));
            }else remaining.put(key,patch.get(key));
        }
        if(remaining.length()==0)return;
        HttpURLConnection conn = connect("", "PATCH");
        try { send(conn, remaining); response(conn); } finally { conn.disconnect(); }
    }

    private void updateExisting(String[] parts,Object value) throws Exception {
        String path="/records/history/"+parts[2];
        for(int attempt=0;attempt<3;attempt++){
            HttpURLConnection get=connect(path,"GET");
            JSONObject row;
            String etag;
            try{
                get.setRequestProperty("X-Firebase-ETag","true");
                String json=response(get);
                if("null".equals(json))throw new IOException("This record has been deleted.");
                row=new JSONObject(json);etag=get.getHeaderField("ETag");
            }finally{get.disconnect();}
            JSONObject parent=row;
            for(int i=3;i<parts.length-1;i++)parent=child(parent,parts[i]);
            parent.put(parts[parts.length-1],value);
            HttpURLConnection put=connect(path,"PUT");
            try{
                put.setRequestProperty("If-Match",etag);send(put,row);
                if(put.getResponseCode()!=412){response(put);return;}
            }finally{put.disconnect();}
        }
        throw new IOException("The record changed. Reopen History and try again.");
    }

    void apply(JSONObject patch) throws Exception {
        Iterator<String> keys = patch.keys();
        while (keys.hasNext()) {
            String key = keys.next();
            String[] parts = key.split("/");
            if (!parts[0].equals("records")) continue;
            JSONObject parent = data;
            for (int i = 1; i < parts.length - 1; i++) {
                JSONObject child = parent.optJSONObject(parts[i]);
                if (child == null) { child = new JSONObject(); parent.put(parts[i], child); }
                parent = child;
            }
            parent.put(parts[parts.length - 1], patch.isNull(key) ? null : patch.get(key));
        }
        rebuildTotals();
    }

    static void attach(File allowedDir, JSONObject expense, JSONObject patch) throws Exception {
        String path = expense.optString("receipt");
        String id = "r" + expense.getLong("id");
        if (path.startsWith("cloud/")) return;
        if (path.isEmpty()) { patch.put("receipts/" + id, JSONObject.NULL); return; }
        File file = new File(path).getCanonicalFile();
        if (!allowedDir.getCanonicalFile().equals(file.getParentFile())) throw new IOException("Invalid receipt location.");
        if (file.length() > MAX_RECEIPT) throw new IOException("Choose a receipt of 6 MiB or less.");
        byte[] raw = bytes(new FileInputStream(file), MAX_RECEIPT);
        if (raw.length == 0) throw new IOException("The receipt is empty.");
        patch.put("receipts/" + id, Base64.encodeToString(raw, Base64.NO_WRAP));
        expense.put("receipt", "cloud/" + id + "/" + file.getName());
    }

    File preview(Context context, String ref) throws Exception {
        String[] parts = ref.split("/", 3);
        if (parts.length != 3 || !parts[1].matches("r[0-9]+")) throw new IOException("Invalid attachment.");
        Object encoded = new org.json.JSONTokener(read("/receipts/" + parts[1])).nextValue();
        if (!(encoded instanceof String)) throw new IOException("Receipt is unavailable.");
        File temp = File.createTempFile("preview-", ReceiptHelper.isPdf(ref) ? ".pdf" : ".jpg", context.getCacheDir());
        try (FileOutputStream out = new FileOutputStream(temp)) { out.write(Base64.decode((String)encoded, Base64.DEFAULT)); }
        return temp;
    }

    private void migrate(Context context) throws Exception {
        String[] oldNames = {"tax_inputs", "expense_records", "tax_records"};
        List<SharedPreferences> prefs = new ArrayList<>();
        boolean found = false;
        for (String name : oldNames) {
            SharedPreferences p = context.getSharedPreferences(name + "_" + uid, Context.MODE_PRIVATE);
            prefs.add(p);
            found |= !p.getAll().isEmpty();
        }
        if (!found) return;
        // Compare-and-set keeps a simultaneous import or edit from another phone intact.
        HttpURLConnection get = connect("", "GET");
        String etag;
        JSONObject root;
        try {
            get.setRequestProperty("X-Firebase-ETag", "true");
            String json = response(get);
            etag = get.getHeaderField("ETag");
            root = "null".equals(json) ? new JSONObject() : new JSONObject(json);
        } finally { get.disconnect(); }
        JSONObject records = child(root, "records");
        JSONObject inputs = child(records, "inputs");
        List<File> uploadedFiles = new ArrayList<>();
        JSONObject conflicts = new JSONObject();
        for (Map.Entry<String, ?> e : prefs.get(0).getAll().entrySet()) {
            if (!inputs.has(e.getKey())) inputs.put(e.getKey(), e.getValue());
            else if (!inputs.get(e.getKey()).equals(e.getValue()))
                child(conflicts, "inputs").put(e.getKey(), e.getValue());
        }
        for (int i = 1; i < prefs.size(); i++) {
            JSONObject group = child(records, i == 1 ? "expenses" : "history");
            JSONArray list = new JSONArray(prefs.get(i).getString("list","[]"));
            for (int j = 0; j < list.length(); j++) {
                JSONObject row = list.getJSONObject(j);
                if (i == 2 && row.optJSONObject("reliefs") != null) {
                    row.put("reliefs", TaxRecordStore.reliefRows(TaxRecordStore.readReliefs(row)));
                }
                String id = "r" + row.getLong("id");
                boolean conflict = group.has(id);
                JSONObject attachment = new JSONObject();
                if (i == 1 && !row.optString("receipt").isEmpty()) {
                    File old = new File(row.getString("receipt"));
                    attach(new File(context.getFilesDir(), "receipts"), row, attachment);
                    uploadedFiles.add(old);
                }
                if (conflict) {
                    // Keep the live record authoritative and preserve the earlier device copy for recovery.
                    child(conflicts, i == 1 ? "expenses" : "history").put(id, row);
                    if (attachment.length() > 0)
                        child(conflicts, "receipts").put(id, attachment.get("receipts/" + id));
                } else {
                    if (attachment.length() > 0)
                        child(root, "receipts").put(id, attachment.get("receipts/" + id));
                    group.put(id, row);
                }
                if (i == 1) inputs.remove(row.getString("key"));
            }
        }
        if (conflicts.length() > 0) {
            String archive = UUID.nameUUIDFromBytes(conflicts.toString().getBytes(StandardCharsets.UTF_8)).toString();
            child(root, "importConflicts").put(archive, conflicts);
        }
        if (etag == null) throw new IOException("Could not verify migration.");
        HttpURLConnection put = connect("", "PUT");
        try { put.setRequestProperty("If-Match", etag); send(put, root); response(put); }
        finally { put.disconnect(); }
        boolean cleared = true;
        for (SharedPreferences p : prefs) cleared &= p.edit().clear().commit();
        if (cleared) {
            // Shared legacy records can reference the same file. Keep their originals available.
            String sharedExpenses = context.getSharedPreferences("expense_records", Context.MODE_PRIVATE)
                    .getString("list", "");
            for (File file : uploadedFiles)
                if (!sharedExpenses.contains(file.getName())) file.delete();
        }
    }

    private static JSONObject child(JSONObject parent, String key) throws Exception {
        JSONObject value = parent.optJSONObject(key);
        if (value == null) { value = new JSONObject(); parent.put(key, value); }
        return value;
    }
}
