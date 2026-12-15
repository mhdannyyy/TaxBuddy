package com.example.taxbuddy;

import android.content.Context;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Rect;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;

import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Handles receipt file storage, PDF rendering, ML Kit OCR price detection, and previewing. */
public class ReceiptHelper {

    public interface OcrCallback {
        void onComplete(BigDecimal detectedPrice, String rawText, String error);
    }

    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Pattern AMOUNT_PATTERN =
            Pattern.compile("(?:(?:RM|MYR)\\s*)?(\\d{1,3}(?:,\\d{3})*|\\d+)\\s*\\.\\s*(\\d{2})(?!\\d)",
                    Pattern.CASE_INSENSITIVE);

    public static File receiptsDir(Context c) {
        File dir = new File(c.getCacheDir(), "receipts");
        if (!dir.exists()) dir.mkdirs();
        return dir;
    }

    public static File createCameraTempFile(Context c) {
        File dir = new File(c.getCacheDir(), "camera_temp");
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, "capture_" + System.currentTimeMillis() + ".jpg");
    }

    public static Uri uriForFile(Context c, File file) {
        return FileProvider.getUriForFile(c, c.getPackageName() + ".fileprovider", file);
    }

    public static boolean isPdf(String path) {
        return path != null && path.toLowerCase(Locale.ENGLISH).endsWith(".pdf");
    }

    public static String displayName(String path) {
        if (path == null || path.isEmpty()) return "None attached";
        return new File(path).getName();
    }

    static void deleteStaged(Context c, String path) {
        if (path != null && new File(c.getCacheDir(), "receipts").equals(new File(path).getParentFile()))
            deleteQuietly(path);
    }

    public static void deleteQuietly(String path) {
        if (path == null || path.isEmpty()) return;
        File f = new File(path);
        if (f.exists()) f.delete();
    }

    /** Stage the selected image or PDF while the expense editor is open. */
    public static String copyUriToReceipts(Context c, Uri uri) throws IOException {
        String mime = c.getContentResolver().getType(uri);
        String name = queryFileName(c, uri);
        String ext = ".jpg";
        if ((mime != null && mime.toLowerCase(Locale.ENGLISH).contains("pdf"))
                || (name != null && name.toLowerCase(Locale.ENGLISH).endsWith(".pdf"))) {
            ext = ".pdf";
        } else if (mime != null && mime.toLowerCase(Locale.ENGLISH).contains("png")) {
            ext = ".png";
        }

        File out = new File(receiptsDir(c), "receipt_" + System.currentTimeMillis() + ext);
        try (InputStream in = c.getContentResolver().openInputStream(uri);
             FileOutputStream fos = new FileOutputStream(out)) {
            if (in == null) throw new IOException("Unable to open selected file");
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
        }
        return out.getAbsolutePath();
    }

    /** Stage a capture for OCR and upload. */
    public static String moveCameraFileToReceipts(Context c, File tempFile) throws IOException {
        File out = new File(receiptsDir(c), "receipt_" + System.currentTimeMillis() + ".jpg");
        if (tempFile.renameTo(out)) {
            return out.getAbsolutePath();
        }
        try (InputStream in = new java.io.FileInputStream(tempFile);
             FileOutputStream fos = new FileOutputStream(out)) {
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
        } finally {
            tempFile.delete();
        }
        return out.getAbsolutePath();
    }

    private static String queryFileName(Context c, Uri uri) {
        try (Cursor cursor = c.getContentResolver().query(
                uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                return cursor.getString(0);
            }
        } catch (Exception ignored) {
        }
        return null;
    }

    // =====================================================================
    //  ML KIT OCR (IMAGE OR PDF)
    // =====================================================================

    public static void scanPrice(Context c, String receiptPath, OcrCallback callback) {
        Context appCtx = c.getApplicationContext();
        IO.execute(() -> {
            try {
                File file = new File(receiptPath);
                if (!file.exists()) {
                    post(callback, null, "", "Receipt file not found");
                    return;
                }

                InputImage image;
                if (isPdf(receiptPath)) {
                    Bitmap pdfBmp = renderPdfFirstPage(file, 1800);
                    if (pdfBmp == null) {
                        post(callback, null, "", "Could not read PDF page");
                        return;
                    }
                    image = InputImage.fromBitmap(pdfBmp, 0);
                } else {
                    // InputImage.fromFilePath automatically handles EXIF camera rotation
                    image = InputImage.fromFilePath(appCtx, Uri.fromFile(file));
                }

                TextRecognizer recognizer =
                        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
                recognizer.process(image)
                        .addOnSuccessListener(visionText -> {
                            BigDecimal price = extractBestPrice(visionText);
                            recognizer.close();
                            post(callback, price, visionText.getText(), null);
                        })
                        .addOnFailureListener(e -> {
                            recognizer.close();
                            post(callback, null, "", e.getMessage());
                        });
            } catch (Exception e) {
                post(callback, null, "", e.getMessage());
            }
        });
    }

    private static void post(OcrCallback cb, BigDecimal price, String raw, String err) {
        MAIN.post(() -> cb.onComplete(price, raw, err));
    }

    /**
     * Reconstructs visual horizontal lines from ML Kit bounding boxes (so "TOTAL" on the left
     * and "RM 128.50" on the right stay paired) and picks the most likely receipt total.
     */
    static BigDecimal extractBestPrice(Text visionText) {
        List<Text.Line> allLines = new ArrayList<>();
        for (Text.TextBlock block : visionText.getTextBlocks()) {
            for (Text.Line line : block.getLines()) {
                if (line.getBoundingBox() != null) allLines.add(line);
            }
        }

        List<String> visualRows = new ArrayList<>();
        if (allLines.isEmpty()) {
            String raw = visionText.getText();
            if (raw != null && !raw.isEmpty()) {
                Collections.addAll(visualRows, raw.split("\\r?\\n"));
            }
        } else {
            Collections.sort(allLines, (a, b) ->
                    Integer.compare(a.getBoundingBox().centerY(), b.getBoundingBox().centerY()));

            List<List<Text.Line>> grouped = new ArrayList<>();
            for (Text.Line line : allLines) {
                Rect box = line.getBoundingBox();
                boolean placed = false;
                for (List<Text.Line> row : grouped) {
                    Rect ref = row.get(0).getBoundingBox();
                    int tolerance = Math.max(12, Math.round(Math.max(box.height(), ref.height()) * 0.6f));
                    if (Math.abs(box.centerY() - ref.centerY()) <= tolerance) {
                        row.add(line);
                        placed = true;
                        break;
                    }
                }
                if (!placed) {
                    List<Text.Line> row = new ArrayList<>();
                    row.add(line);
                    grouped.add(row);
                }
            }

            for (List<Text.Line> row : grouped) {
                Collections.sort(row, (a, b) ->
                        Integer.compare(a.getBoundingBox().left, b.getBoundingBox().left));
                StringBuilder sb = new StringBuilder();
                for (Text.Line l : row) {
                    if (sb.length() > 0) sb.append(' ');
                    sb.append(l.getText());
                }
                visualRows.add(sb.toString());
            }
        }

        BigDecimal bestKeywordAmount = null;
        int bestScore = Integer.MIN_VALUE;

        BigDecimal largestAny = null;
        BigDecimal largestWithCurrency = null;

        for (int i = 0; i < visualRows.size(); i++) {
            String row = visualRows.get(i);
            String upper = row.toUpperCase(Locale.ENGLISH);

            List<BigDecimal> rowAmounts = new ArrayList<>();
            boolean hasCurrency = upper.contains("RM") || upper.contains("MYR");
            Matcher m = AMOUNT_PATTERN.matcher(row);
            while (m.find()) {
                String digits = m.group(1).replace(",", "") + "." + m.group(2);
                try {
                    BigDecimal val = new BigDecimal(digits).setScale(2, RoundingMode.HALF_UP);
                    if (val.signum() > 0 && val.compareTo(new BigDecimal("999999.99")) <= 0) {
                        rowAmounts.add(val);
                    }
                } catch (NumberFormatException ignored) {
                }
            }
            if (rowAmounts.isEmpty()) continue;

            // On a single receipt row, the rightmost amount is almost always the line total
            BigDecimal candidate = rowAmounts.get(rowAmounts.size() - 1);

            boolean isIgnoredLine = upper.contains("CHANGE") || upper.contains("BAKI")
                    || upper.contains("TENDER") || upper.contains("CASH RECEIVED")
                    || upper.contains("DISCOUNT") || upper.contains("SAVING")
                    || upper.contains("POINTS") || upper.contains("BALANCE DUE");

            if (!isIgnoredLine) {
                if (largestAny == null || candidate.compareTo(largestAny) > 0) {
                    largestAny = candidate;
                }
                if (hasCurrency && (largestWithCurrency == null
                        || candidate.compareTo(largestWithCurrency) > 0)) {
                    largestWithCurrency = candidate;
                }
            }

            int score = 0;
            if (upper.contains("GRAND TOTAL") || upper.contains("NET TOTAL")
                    || upper.contains("TOTAL PAYABLE") || upper.contains("AMOUNT PAYABLE")
                    || upper.contains("AMOUNT DUE") || upper.contains("TOTAL DUE")
                    || upper.contains("JUMLAH BESAR") || upper.contains("JUMLAH BAYARAN")
                    || upper.contains("TOTAL AMOUNT")) {
                score = 100;
            } else if ((upper.contains("TOTAL") || upper.contains("JUMLAH"))
                    && !upper.contains("SUBTOTAL") && !upper.contains("SUB-TOTAL")
                    && !upper.contains("SUB TOTAL") && !upper.contains("TAX")
                    && !upper.contains("SST") && !upper.contains("GST")
                    && !upper.contains("QTY") && !upper.contains("ITEM")
                    && !upper.contains("DISCOUNT")) {
                score = 85;
            } else if (upper.contains("ROUNDED") || upper.contains("SUBTOTAL")
                    || upper.contains("SUB-TOTAL") || upper.contains("SUB TOTAL")
                    || upper.contains("BAYARAN") || upper.contains("VISA")
                    || upper.contains("MASTERCARD") || upper.contains("DUITNOW")
                    || upper.contains("E-WALLET") || upper.contains("TNG")
                    || upper.contains("GRABPAY") || upper.contains("DEBIT")) {
                score = 50;
            }

            if (isIgnoredLine) score -= 90;
            if (score > 0 && hasCurrency) score += 10;

            // Tie-break by preferring rows closer to the bottom of the receipt
            if (score > 0 && (score > bestScore || score == bestScore)) {
                bestScore = score;
                bestKeywordAmount = candidate;
            }
        }

        if (bestKeywordAmount != null) return bestKeywordAmount;
        if (largestWithCurrency != null) return largestWithCurrency;
        return largestAny;
    }

    // =====================================================================
    //  BITMAP LOADING & PREVIEW DIALOG
    // =====================================================================

    public static Bitmap loadPreviewBitmap(String receiptPath, int maxDim) {
        if (receiptPath == null || receiptPath.isEmpty()) return null;
        File file = new File(receiptPath);
        if (!file.exists()) return null;
        try {
            if (isPdf(receiptPath)) {
                return renderPdfFirstPage(file, maxDim);
            }
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(receiptPath, opts);
            int max = Math.max(opts.outWidth, opts.outHeight);
            int sample = 1;
            while (max / sample > maxDim) sample *= 2;

            BitmapFactory.Options decode = new BitmapFactory.Options();
            decode.inSampleSize = sample;
            return BitmapFactory.decodeFile(receiptPath, decode);
        } catch (Exception e) {
            return null;
        }
    }

    private static Bitmap renderPdfFirstPage(File file, int maxDim) {
        try (ParcelFileDescriptor pfd =
                     ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
             PdfRenderer renderer = new PdfRenderer(pfd)) {
            if (renderer.getPageCount() == 0) return null;
            try (PdfRenderer.Page page = renderer.openPage(0)) {
                float scale = Math.min(3f, (float) maxDim / Math.max(page.getWidth(), page.getHeight()));
                if (scale < 1f) scale = 1f;
                int w = Math.max(1, Math.round(page.getWidth() * scale));
                int h = Math.max(1, Math.round(page.getHeight() * scale));
                Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
                Canvas canvas = new Canvas(bmp);
                canvas.drawColor(Color.WHITE);
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                return bmp;
            }
        } catch (Exception e) {
            return null;
        }
    }

    public static void showPreviewDialog(AppCompatActivity activity, String receiptPath) {
        if (receiptPath == null || receiptPath.isEmpty()) return;
        if (receiptPath.startsWith("cloud/")) {
            CloudAccount account = ((CloudActivity)activity).cloud;
            IO.execute(() -> {
                try {
                    File temp = account.preview(activity, receiptPath);
                    MAIN.post(() -> {
                        try {
                            if (!activity.isDestroyed() && !activity.isFinishing()
                                    && account.uid.equals(AccountStore.get(activity).session()))
                                showPreviewDialog(activity, temp.getAbsolutePath());
                        } finally { temp.delete(); }
                    });
                } catch (Exception e) {
                    MAIN.post(() -> android.widget.Toast.makeText(activity,
                            "Could not download receipt. Check your connection.", android.widget.Toast.LENGTH_LONG).show());
                }
            });
            return;
        }
        float d = activity.getResources().getDisplayMetrics().density;

        ScrollView sv = new ScrollView(activity);
        LinearLayout container = new LinearLayout(activity);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = Math.round(16 * d);
        container.setPadding(pad, pad, pad, pad);
        sv.addView(container);

        TextView tvInfo = new TextView(activity);
        tvInfo.setText(isPdf(receiptPath)
                ? "PDF Receipt (Page 1) · " + displayName(receiptPath)
                : displayName(receiptPath));
        tvInfo.setTextColor(ContextCompat.getColor(activity, R.color.tb_text_secondary));
        tvInfo.setTextSize(12);
        container.addView(tvInfo);

        ImageView iv = new ImageView(activity);
        iv.setAdjustViewBounds(true);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        ivLp.topMargin = Math.round(12 * d);
        container.addView(iv, ivLp);

        Bitmap bmp = loadPreviewBitmap(receiptPath, 1400);
        if (bmp != null) {
            iv.setImageBitmap(bmp);
        } else {
            TextView err = new TextView(activity);
            err.setText("Unable to display receipt preview.");
            err.setTextColor(ContextCompat.getColor(activity, R.color.tb_amber));
            err.setTextSize(13);
            container.addView(err);
        }

        AlertDialog dialog = new AlertDialog.Builder(activity)
                .setTitle("Attached Receipt")
                .setView(sv)
                .setNegativeButton("Close", null)
                .create();
        dialog.setOnShowListener(dlg -> {
            if (dialog.getButton(AlertDialog.BUTTON_NEGATIVE) != null) {
                dialog.getButton(AlertDialog.BUTTON_NEGATIVE)
                        .setTextColor(ContextCompat.getColor(activity, R.color.tb_green));
            }
        });
        dialog.show();
    }
}
