package com.example.taxbuddy;

import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import androidx.appcompat.app.AppCompatDelegate;

public class TaxBuddyApp extends Application {
    static SharedPreferences settings(Context context) {
        return context.getSharedPreferences("appearance", MODE_PRIVATE);
    }
    @Override public void onCreate() {
        super.onCreate();
        AppCompatDelegate.setDefaultNightMode(settings(this).getInt("mode", AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM));
    }
    static void theme(Context context, int mode) {
        settings(context).edit().putInt("mode", mode).apply();
        AppCompatDelegate.setDefaultNightMode(mode);
    }
}