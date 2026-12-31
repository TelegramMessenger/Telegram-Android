package org.telegram.messenger;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Calendar;
import java.util.GregorianCalendar;

public class LocaleControllerDateTest {
    @Test
    public void januaryFirstRecognizesTheLastDayOfCommonAndLeapYears() {
        assertTrue(LocaleController.isYesterday(new GregorianCalendar(2023, Calendar.DECEMBER, 31), 2024, 1));
        assertTrue(LocaleController.isYesterday(new GregorianCalendar(2024, Calendar.DECEMBER, 31), 2025, 1));
        assertFalse(LocaleController.isYesterday(new GregorianCalendar(2024, Calendar.DECEMBER, 30), 2025, 1));
        assertFalse(LocaleController.isYesterday(new GregorianCalendar(2023, Calendar.DECEMBER, 31), 2025, 1));
    }

    @Test
    public void otherDaysRequireThePreviousDayOfTheSameYear() {
        assertTrue(LocaleController.isYesterday(new GregorianCalendar(2024, Calendar.FEBRUARY, 29), 2024, 61));
        assertFalse(LocaleController.isYesterday(new GregorianCalendar(2024, Calendar.MARCH, 1), 2024, 61));
        assertFalse(LocaleController.isYesterday(new GregorianCalendar(2023, Calendar.MARCH, 1), 2024, 61));
    }
}
