package com.example.taxbuddy;

import java.util.Calendar;

/**
 * The yearly Form BE (employment income) filing dates, in one place.
 *
 * Paper filing: 30 April. e-Filing: 15 May. LHDN can extend these in a given year,
 * so the app only uses them as the usual dates and tells the user to confirm
 * on hasil.gov.my. If LHDN changes the usual dates, edit the four numbers below.
 */
final class TaxDeadline {

    static final int PAPER_MONTH = Calendar.APRIL;
    static final int PAPER_DAY = 30;
    static final int EFILING_MONTH = Calendar.MAY;
    static final int EFILING_DAY = 15;
    private static final int REMINDER_HOUR = 9;

    private TaxDeadline() {}

    /** The next 15 May (9:00 AM) that has not passed yet. */
    static long nextEfilingDue() {
        return nextOccurrence(EFILING_MONTH, EFILING_DAY);
    }

    private static long nextOccurrence(int month, int day) {
        Calendar now = Calendar.getInstance();
        Calendar target = Calendar.getInstance();
        target.clear();
        target.set(now.get(Calendar.YEAR), month, day, REMINDER_HOUR, 0, 0);
        if (target.getTimeInMillis() <= now.getTimeInMillis()) {
            target.set(Calendar.YEAR, now.get(Calendar.YEAR) + 1);
        }
        return target.getTimeInMillis();
    }
}