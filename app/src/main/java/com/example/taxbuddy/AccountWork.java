package com.example.taxbuddy;

import android.database.sqlite.SQLiteConstraintException;

import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Keeps a pending password operation and its result across screen rotations. */
public final class AccountWork extends ViewModel {
    static final long DUPLICATE = -2, FAILURE = -3;
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor();
    final MutableLiveData<Long> result = new MutableLiveData<>();
    boolean busy;

    void start(Callable<Long> request) {
        if (busy) return;
        busy = true;
        WORKER.execute(() -> {
            long value;
            try {
                value = request.call();
            } catch (SQLiteConstraintException e) {
                value = DUPLICATE;
            } catch (Exception e) {
                value = FAILURE;
            }
            result.postValue(value);
        });
    }

    void consume() {
        busy = false;
        result.setValue(null);
    }
}
