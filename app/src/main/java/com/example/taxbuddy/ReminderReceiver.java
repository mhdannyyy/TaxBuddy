package com.example.taxbuddy;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Receives the reminder alarms, and re-creates alarms after the phone restarts. */
public class ReminderReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();

        if (Intent.ACTION_BOOT_COMPLETED.equals(action)) {
            PaymentReminder.rescheduleAll(context);
            return;
        }

        if (PaymentReminder.ACTION_DUE.equals(action)) {
            String accountId = intent.getStringExtra(PaymentReminder.EXTRA_ACCOUNT);
            if (accountId == null) return;
            int slot = intent.getIntExtra(PaymentReminder.EXTRA_SLOT, PaymentReminder.SLOT_CUSTOM);

            PaymentReminder.notifyDue(context, accountId, slot);

            if (slot == PaymentReminder.SLOT_CUSTOM) {
                PaymentReminder.clear(context, accountId); // custom reminder is one-time
            } else {
                PaymentReminder.rescheduleDeadlines(context, accountId); // set up next year's
            }
        }
    }
}