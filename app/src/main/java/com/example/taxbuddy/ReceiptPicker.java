package com.example.taxbuddy;

import android.Manifest;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Reusable Camera + Image/PDF picker that must be created inside Activity.onCreate(). */
public class ReceiptPicker {

    public interface Callback {
        void onReceiptReady(String savedPath);
    }

    private static final ExecutorService IO = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private final AppCompatActivity activity;
    private final ActivityResultLauncher<String> cameraPermissionLauncher;
    private final ActivityResultLauncher<Uri> takePictureLauncher;
    private final ActivityResultLauncher<String[]> openDocumentLauncher;

    private File pendingCameraFile;
    private Callback pendingCallback;

    public ReceiptPicker(AppCompatActivity activity) {
        this.activity = activity;

        cameraPermissionLauncher = activity.registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> {
                    if (granted) {
                        launchCamera();
                    } else {
                        Toast.makeText(activity, "Camera permission is required to take a photo",
                                Toast.LENGTH_SHORT).show();
                        pendingCallback = null;
                    }
                });

        takePictureLauncher = activity.registerForActivityResult(
                new ActivityResultContracts.TakePicture(),
                success -> {
                    Callback cb = pendingCallback;
                    File temp = pendingCameraFile;
                    pendingCallback = null;
                    pendingCameraFile = null;

                    if (!success || temp == null || !temp.exists() || cb == null) {
                        if (temp != null && temp.exists()) temp.delete();
                        return;
                    }
                    IO.execute(() -> {
                        try {
                            String path = ReceiptHelper.moveCameraFileToReceipts(activity, temp);
                            MAIN.post(() -> cb.onReceiptReady(path));
                        } catch (Exception e) {
                            MAIN.post(() -> Toast.makeText(activity,
                                    "Could not save photo", Toast.LENGTH_SHORT).show());
                        }
                    });
                });

        openDocumentLauncher = activity.registerForActivityResult(
                new ActivityResultContracts.OpenDocument(),
                uri -> {
                    Callback cb = pendingCallback;
                    pendingCallback = null;
                    if (uri == null || cb == null) return;

                    IO.execute(() -> {
                        try {
                            String path = ReceiptHelper.copyUriToReceipts(activity, uri);
                            MAIN.post(() -> cb.onReceiptReady(path));
                        } catch (Exception e) {
                            MAIN.post(() -> Toast.makeText(activity,
                                    "Could not read selected file", Toast.LENGTH_SHORT).show());
                        }
                    });
                });
    }

    public void takePhoto(Callback callback) {
        pendingCallback = callback;
        if (ContextCompat.checkSelfPermission(activity, Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {
            launchCamera();
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA);
        }
    }

    public void pickImageOrPdf(Callback callback) {
        pendingCallback = callback;
        openDocumentLauncher.launch(new String[]{"image/*", "application/pdf"});
    }

    private void launchCamera() {
        pendingCameraFile = ReceiptHelper.createCameraTempFile(activity);
        Uri uri = ReceiptHelper.uriForFile(activity, pendingCameraFile);
        takePictureLauncher.launch(uri);
    }
}
