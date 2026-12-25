package de.trademonitor.service;

import org.junit.jupiter.api.Test;
import java.time.LocalDateTime;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

class HomeyServiceTest {

    private final HomeyService homeyService = new HomeyService(null);

    @Test
    void testIsSirenMutedPeriod() {
        // Saturday morning
        LocalDateTime satMorning = LocalDateTime.of(2026, 6, 20, 8, 30);
        assertTrue(homeyService.isSirenMutedPeriod(satMorning));

        // Saturday night
        LocalDateTime satNight = LocalDateTime.of(2026, 6, 20, 23, 59);
        assertTrue(homeyService.isSirenMutedPeriod(satNight));

        // Sunday morning
        LocalDateTime sunMorning = LocalDateTime.of(2026, 6, 21, 9, 0);
        assertTrue(homeyService.isSirenMutedPeriod(sunMorning));

        // Sunday evening before 23:00 (e.g. 22:59)
        LocalDateTime sunEveningBefore = LocalDateTime.of(2026, 6, 21, 22, 59);
        assertTrue(homeyService.isSirenMutedPeriod(sunEveningBefore));

        // Sunday evening at 23:00
        LocalDateTime sunEveningAt = LocalDateTime.of(2026, 6, 21, 23, 0);
        assertFalse(homeyService.isSirenMutedPeriod(sunEveningAt));

        // Sunday evening after 23:00 (e.g. 23:30)
        LocalDateTime sunEveningAfter = LocalDateTime.of(2026, 6, 21, 23, 30);
        assertFalse(homeyService.isSirenMutedPeriod(sunEveningAfter));

        // Monday morning
        LocalDateTime monMorning = LocalDateTime.of(2026, 6, 22, 8, 0);
        assertFalse(homeyService.isSirenMutedPeriod(monMorning));

        // Friday afternoon (before 23:00)
        LocalDateTime friAfternoon = LocalDateTime.of(2026, 6, 19, 15, 0);
        assertFalse(homeyService.isSirenMutedPeriod(friAfternoon));

        // Friday evening at 23:00
        LocalDateTime friEveningAt = LocalDateTime.of(2026, 6, 19, 23, 0);
        assertTrue(homeyService.isSirenMutedPeriod(friEveningAt));

        // Friday evening after 23:00 (e.g. 23:43)
        LocalDateTime friEveningAfter = LocalDateTime.of(2026, 6, 19, 23, 43);
        assertTrue(homeyService.isSirenMutedPeriod(friEveningAfter));
    }

    private static final long DAY_MS = 24L * 60 * 60 * 1000;

    private final GlobalConfigService config = mock(GlobalConfigService.class);

    /** Service outside the weekend quiet hours. Without a Homey ID no webhook is ever called. */
    private HomeyService serviceOnWorkday() {
        when(config.getHomeyId()).thenReturn("");
        HomeyService service = spy(new HomeyService(config));
        doReturn(false).when(service).isSirenMutedPeriod();
        return service;
    }

    @Test
    void pauseStoresEndTimeForOneToFiveDays() {
        HomeyService service = serviceOnWorkday();
        for (int days = 1; days <= 5; days++) {
            long before = System.currentTimeMillis();
            long until = service.pauseSiren(days);
            long after = System.currentTimeMillis();
            assertTrue(until >= before + days * DAY_MS && until <= after + days * DAY_MS);
            verify(config).saveSirenMutedUntil(until);
        }
    }

    @Test
    void pauseRejectsOtherDurations() {
        HomeyService service = serviceOnWorkday();
        for (int days : new int[] { -1, 0, 6 }) {
            assertThrows(IllegalArgumentException.class, () -> service.pauseSiren(days));
        }
        verify(config, never()).saveSirenMutedUntil(anyLong());
    }

    @Test
    void pausedSirenIgnoresAlarmsButNotTheTestButton() {
        HomeyService service = serviceOnWorkday();
        when(config.getSirenMutedUntil()).thenReturn(System.currentTimeMillis() + DAY_MS);

        service.setAlarmState("COPIER_SYNC", true);
        service.checkAndRepeatSiren();
        service.triggerSiren();
        verify(config, never()).getHomeyId();

        service.triggerSiren(true);
        verify(config).getHomeyId();
    }

    @Test
    void sirenRearmsItselfAndSoundsForAlarmRaisedDuringPause() {
        HomeyService service = serviceOnWorkday();
        when(config.getSirenMutedUntil()).thenReturn(System.currentTimeMillis() + DAY_MS);
        service.setAlarmState("COPIER_SYNC", true);
        verify(config, never()).getHomeyId();

        // End time has passed, nobody switched anything back on
        when(config.getSirenMutedUntil()).thenReturn(System.currentTimeMillis() - 1);
        assertFalse(service.isSirenPaused());
        assertEquals(0L, service.getSirenPausedUntil());
        service.checkAndRepeatSiren();
        verify(config).getHomeyId();
    }
}
