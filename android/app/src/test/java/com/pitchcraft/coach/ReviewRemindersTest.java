package com.pitchcraft.coach;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.Calendar;
import java.util.HashMap;
import java.util.Map;
import java.util.TimeZone;

/**
 * The opt-in reminder preferences and the reminder-hour arithmetic. Robolectric: the class
 * under test imports android.* and androidx.work, which plain JUnit cannot load. Only the pure
 * preference/hour logic is tested here; the WorkManager enqueue path and the notification
 * itself need a device run, which is recorded as not verified.
 */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class ReviewRemindersTest {

    @Test public void remindersAreOffByDefaultAndToggleCleanly() {
        MapStore store = new MapStore();
        assertFalse(ReviewReminders.isEnabled(store));
        assertFalse(ReviewReminders.isEnabled(null));
        ReviewReminders.setEnabled(store, true);
        assertTrue(ReviewReminders.isEnabled(store));
        ReviewReminders.setEnabled(store, false);
        assertFalse(ReviewReminders.isEnabled(store));
        ReviewReminders.setEnabled(null, true);
    }

    @Test public void reminderHourDefaultsTo18AndClamps() {
        MapStore store = new MapStore();
        assertEquals(18, ReviewReminders.reminderHour(store));
        assertEquals(18, ReviewReminders.reminderHour(null));
        store.put(ReviewReminders.HOUR_KEY, "9");
        assertEquals(9, ReviewReminders.reminderHour(store));
        store.put(ReviewReminders.HOUR_KEY, "25");
        assertEquals(23, ReviewReminders.reminderHour(store));
        store.put(ReviewReminders.HOUR_KEY, "-2");
        assertEquals(0, ReviewReminders.reminderHour(store));
        store.put(ReviewReminders.HOUR_KEY, "not an hour");
        assertEquals(18, ReviewReminders.reminderHour(store));
    }

    @Test public void delayUntilNextReminderHourIsTodayOrTomorrow() {
        TimeZone zone = TimeZone.getDefault();
        Calendar at10 = Calendar.getInstance(zone);
        at10.set(2026, Calendar.DECEMBER, 10, 10, 0, 0);
        at10.set(Calendar.MILLISECOND, 0);
        assertEquals(8L * 60 * 60 * 1000,
                ReviewReminders.delayUntilNextReminderMs(at10.getTimeInMillis(), 18));

        Calendar at19 = Calendar.getInstance(zone);
        at19.set(2026, Calendar.DECEMBER, 10, 19, 0, 0);
        at19.set(Calendar.MILLISECOND, 0);
        assertEquals(23L * 60 * 60 * 1000,
                ReviewReminders.delayUntilNextReminderMs(at19.getTimeInMillis(), 18));

        Calendar at18 = Calendar.getInstance(zone);
        at18.set(2026, Calendar.DECEMBER, 10, 18, 0, 0);
        at18.set(Calendar.MILLISECOND, 0);
        assertEquals(24L * 60 * 60 * 1000,
                ReviewReminders.delayUntilNextReminderMs(at18.getTimeInMillis(), 18));
    }

    private static final class MapStore implements KeyValueStore {
        private final Map<String, String> values = new HashMap<>();

        @Override public String get(String key, String fallback) {
            String value = values.get(key);
            return value == null ? fallback : value;
        }

        @Override public void put(String key, String value) {
            values.put(key, value);
        }
    }
}
