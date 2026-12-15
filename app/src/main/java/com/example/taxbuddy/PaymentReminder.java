package com.example.taxbuddy;

import android.annotation.SuppressLint;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.Map;

/**
 * Tax payment reminders. Each account can have:
 *  - SLOT_CUSTOM: one reminder on a date and time the user picks, and
 *  - optional reminders for the official Form BE e-Filing deadline
 *    (14 days before, 3 days before, on the due date, and a number of days the user chooses).
 * Nothing is paid by the app; it only posts notifications.
 *
 * Stored in SharedPreferences:
 *   "due_<accountId>"        = custom reminder moment in millis (accountId = Firebase user id)
 *   "dl_<accountId>_<slot>"  = true when that deadline reminder is switched on
 *   "dlc_<accountId>"        = number of days before the deadline for the user's own reminder
 * Alarms are received by ReminderReceiver.
 */
final class PaymentReminder {

    static final String ACTION_DUE = "com.example.taxbuddy.PAYMENT_DUE";
    static final String EXTRA_ACCOUNT = "account_id";
    static final String EXTRA_SLOT = "slot";

    static final int SLOT_CUSTOM = 0;
    static final int SLOT_14_DAYS = 1;
    static final int SLOT_3_DAYS = 2;
    static final int SLOT_DUE_DATE = 3;
    static final int SLOT_CUSTOM_DEADLINE = 4; // the user chooses how many days before

    private static final int[] DAYS_BEFORE = {0, 14, 3, 0, 0}; // indexed by slot (slot 4 uses customDays)
    static final int DEFAULT_CUSTOM_DAYS = 7;
    private static final String CUSTOM_DAYS_PREFIX = "dlc_";

    private static final String CHANNEL_ID = "payment_reminder";
    private static final String PREFS = "payment_reminders";
    private static final String PREFIX = "due_";
    private static final String DEADLINE_PREFIX = "dl_";
    private static final long ONE_MINUTE = 60_000L;
    private static final long ONE_DAY = 24L * 60 * 60 * 1000;

    private PaymentReminder() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    // ---------- custom reminder (user picks date and time) ----------

    /** The saved custom moment (date and time, in millis) or 0 when none is set. */
    static long get(Context c, String accountId) {
        return prefs(c).getLong(PREFIX + accountId, 0L);
    }

    /**
     * Saves the chosen date and time and schedules the alarm. Month is 0-based like Calendar.
     * Returns false (and saves nothing) when that moment has already passed.
     */
    static boolean set(Context c, String accountId, int year, int month, int day, int hour, int minute) {
        Calendar cal = Calendar.getInstance();
        cal.clear();
        cal.set(year, month, day, hour, minute, 0);
        long due = cal.getTimeInMillis();
        if (due <= System.currentTimeMillis()) return false;
        prefs(c).edit().putLong(PREFIX + accountId, due).apply();
        schedule(c, accountId, SLOT_CUSTOM, due);
        return true;
    }

    /** Removes the custom reminder and cancels its alarm. */
    static void clear(Context c, String accountId) {
        prefs(c).edit().remove(PREFIX + accountId).apply();
        cancel(c, accountId, SLOT_CUSTOM);
    }

    // ---------- official deadline reminders (switches) ----------

    private static String deadlineKey(String accountId, int slot) {
        return DEADLINE_PREFIX + accountId + "_" + slot;
    }

    static boolean isDeadlineOn(Context c, String accountId, int slot) {
        return prefs(c).getBoolean(deadlineKey(accountId, slot), false);
    }

    /** How many days before the deadline the user's own reminder fires (default 7). */
    static int customDays(Context c, String accountId) {
        return prefs(c).getInt(CUSTOM_DAYS_PREFIX + accountId, DEFAULT_CUSTOM_DAYS);
    }

    /**
     * Saves the number of days for the user's own reminder. If that reminder is switched on it is
     * rescheduled. Returns false (and saves nothing) when that many days is already in the past
     * for this year.
     */
    static boolean setCustomDays(Context c, String accountId, int days) {
        boolean on = isDeadlineOn(c, accountId, SLOT_CUSTOM_DEADLINE);
        long at = triggerFor(days);
        if (on && at <= System.currentTimeMillis()) return false;
        prefs(c).edit().putInt(CUSTOM_DAYS_PREFIX + accountId, days).apply();
        if (on) schedule(c, accountId, SLOT_CUSTOM_DEADLINE, at);
        return true;
    }

    /**
     * Switches one deadline reminder on or off. Returns false (and stays off) when
     * switching on a reminder whose time has already passed this year.
     */
    static boolean setDeadline(Context c, String accountId, int slot, boolean on) {
        if (!on) {
            prefs(c).edit().remove(deadlineKey(accountId, slot)).apply();
            cancel(c, accountId, slot);
            return true;
        }
        long at = deadlineTrigger(c, accountId, slot);
        if (at <= System.currentTimeMillis()) return false;
        prefs(c).edit().putBoolean(deadlineKey(accountId, slot), true).apply();
        schedule(c, accountId, slot, at);
        return true;
    }

    /** When the reminder for this slot should fire, based on the next e-Filing deadline. */
    static long deadlineTrigger(Context c, String accountId, int slot) {
        int days = slot == SLOT_CUSTOM_DEADLINE ? customDays(c, accountId) : DAYS_BEFORE[slot];
        return triggerFor(days);
    }

    private static long triggerFor(int daysBefore) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(TaxDeadline.nextEfilingDue());
        cal.add(Calendar.DAY_OF_YEAR, -daysBefore);
        return cal.getTimeInMillis();
    }

    /** After a deadline alarm fires: schedule the next ones for every switch that is on. */
    static void rescheduleDeadlines(Context c, String accountId) {
        for (int slot = SLOT_14_DAYS; slot <= SLOT_CUSTOM_DEADLINE; slot++) {
            if (!isDeadlineOn(c, accountId, slot)) continue;
            long at = deadlineTrigger(c, accountId, slot);
            if (at > System.currentTimeMillis()) schedule(c, accountId, slot, at);
        }
    }

    /** Removes every reminder of an account (used when the account is deleted). */
    static void clearAll(Context c, String accountId) {
        clear(c, accountId);
        for (int slot = SLOT_14_DAYS; slot <= SLOT_CUSTOM_DEADLINE; slot++) {
            setDeadline(c, accountId, slot, false);
        }
        prefs(c).edit().remove(CUSTOM_DAYS_PREFIX + accountId).apply();
    }

    /** Re-creates every saved alarm (alarms are lost when the phone restarts). */
    static void rescheduleAll(Context c) {
        for (Map.Entry<String, ?> e : prefs(c).getAll().entrySet()) {
            String key = e.getKey();
            try {
                if (key.startsWith(PREFIX) && e.getValue() instanceof Long) {
                    String id = key.substring(PREFIX.length());
                    long due = (Long) e.getValue();
                    long now = System.currentTimeMillis();
                    // if the phone was off at that time, fire in a minute instead of never
                    schedule(c, id, SLOT_CUSTOM, Math.max(due, now + ONE_MINUTE));
                } else if (key.startsWith(DEADLINE_PREFIX) && Boolean.TRUE.equals(e.getValue())) {
                    String rest = key.substring(DEADLINE_PREFIX.length()); // "<accountId>_<slot>"
                    int cut = rest.lastIndexOf('_');
                    String id = rest.substring(0, cut);
                    int slot = Integer.parseInt(rest.substring(cut + 1));
                    long at = deadlineTrigger(c, id, slot);
                    if (at > System.currentTimeMillis()) schedule(c, id, slot, at);
                }
            } catch (RuntimeException ignored) {
                // not one of our keys
            }
        }
    }

    /** 0 = today, 1 = tomorrow, negative = already passed. */
    static int daysUntil(long due) {
        return (int) Math.round((startOfDay(due) - startOfDay(System.currentTimeMillis())) / (double) ONE_DAY);
    }

    private static long startOfDay(long millis) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(millis);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    // ---------- alarm ----------

    private static int code(String accountId, int slot) {
        return accountId.hashCode() * 10 + slot;
    }

    private static PendingIntent alarmIntent(Context c, String accountId, int slot, int flags) {
        Intent intent = new Intent(c, ReminderReceiver.class);
        intent.setAction(ACTION_DUE);
        intent.putExtra(EXTRA_ACCOUNT, accountId);
        intent.putExtra(EXTRA_SLOT, slot);
        return PendingIntent.getBroadcast(c, code(accountId, slot), intent, flags | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void schedule(Context c, String accountId, int slot, long triggerAt) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt,
                alarmIntent(c, accountId, slot, PendingIntent.FLAG_UPDATE_CURRENT));
    }

    private static void cancel(Context c, String accountId, int slot) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent existing = alarmIntent(c, accountId, slot, PendingIntent.FLAG_NO_CREATE);
        if (existing != null) {
            am.cancel(existing);
            existing.cancel();
        }
    }

    // ---------- notification ----------

    @SuppressLint("MissingPermission") // checked with areNotificationsEnabled()
    static void notifyDue(Context c, String accountId, int slot) {
        NotificationManagerCompat manager = NotificationManagerCompat.from(c);
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID,
                    "Tax payment reminders", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("Reminds you about your tax payment date and the Form BE deadline.");
            manager.createNotificationChannel(channel);
        }
        if (!manager.areNotificationsEnabled()) return;

        String title;
        String text;
        if (slot == SLOT_CUSTOM) {
            title = "Time to pay your tax";
            text = "Today is the day you chose to pay your income tax.";
        } else if (slot == SLOT_DUE_DATE) {
            title = "Form BE deadline is today";
            text = "Today is the usual e-Filing deadline. File your return and pay any balance today.";
        } else {
            String date = new SimpleDateFormat("d MMM yyyy", Locale.getDefault())
                    .format(new Date(TaxDeadline.nextEfilingDue()));
            int days = slot == SLOT_CUSTOM_DEADLINE ? customDays(c, accountId) : DAYS_BEFORE[slot];
            title = "Form BE deadline in " + days + (days == 1 ? " day" : " days");
            text = "The usual e-Filing deadline is " + date
                    + ". File your return and pay any balance by then.";
        }

        Intent open = new Intent(c, HomeActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent tap = PendingIntent.getActivity(c, code(accountId, slot), open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationCompat.Builder builder = new NotificationCompat.Builder(c, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_calendar)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setContentIntent(tap)
                .setAutoCancel(true);
        manager.notify(code(accountId, slot), builder.build());
    }
}