package com.example.taxbuddy;

import android.database.sqlite.SQLiteConstraintException;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.UUID;

import static org.junit.Assert.*;

@RunWith(AndroidJUnit4.class)
public final class AccountStoreTest {
    @Test public void editingAndDeletingAnAccountKeepsOtherUsersIncomePrivate() throws Exception {
        AccountStore store = AccountStore.get(InstrumentationRegistry.getInstrumentation().getTargetContext());
        String suffix = UUID.randomUUID() + "@example.test";
        String password = "Original password";
        String replacement = "Updated password";
        long first = store.register("FIRST" + suffix, "First", password);
        long second = store.register("second" + suffix, "Second", password);
        try {
            assertEquals(first, store.authenticate("first" + suffix, password));
            assertThrows(SQLiteConstraintException.class,
                    () -> store.register("first" + suffix, "Duplicate", replacement));
            assertTrue(store.setIncome(first, "35000.90"));
            assertNull(store.profile(second).income);
            assertTrue(store.rename(first, "Updated name"));
            assertEquals("Updated name", store.profile(first).name);
            assertFalse(store.changePassword(first, "Incorrect", replacement));
            assertTrue(store.changePassword(first, password, replacement));
            assertEquals(AccountStore.NO_ACCOUNT, store.authenticate("first" + suffix, password));
            assertFalse(store.delete(first, password));
            assertEquals("35000.90", store.profile(first).income);
            assertTrue(store.delete(first, replacement));
            assertNull(store.profile(first));
            assertEquals(AccountStore.NO_ACCOUNT, store.authenticate("first" + suffix, replacement));
            assertEquals(second, store.authenticate("second" + suffix, password));
        } finally {
            if (store.profile(first) != null && !store.delete(first, password))
                store.delete(first, replacement);
            store.delete(second, password);
        }
    }
}
