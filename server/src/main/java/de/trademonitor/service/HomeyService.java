package de.trademonitor.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class HomeyService {

    private static final Logger logger = LoggerFactory.getLogger(HomeyService.class);

    public static final int MIN_MUTE_DAYS = 1;
    public static final int MAX_MUTE_DAYS = 5;

    private final GlobalConfigService globalConfigService;
    private final RestTemplate restTemplate;
    
    private final Set<String> activeAlarms = ConcurrentHashMap.newKeySet();
    private long lastSirenTime = 0;

    public HomeyService(GlobalConfigService globalConfigService) {
        this.globalConfigService = globalConfigService;
        this.restTemplate = new RestTemplate();
    }
    
    /**
     * Sets or clears an alarm state for a specific source.
     * @param alarmId The unique identifier of the alarm source (e.g., "COPIER_SYNC", "HEALTH")
     * @param isActive True if the alarm is currently active, false if cleared.
     */
    public void setAlarmState(String alarmId, boolean isActive) {
        if (isActive) {
            if (activeAlarms.add(alarmId)) {
                logger.info("[HomeyService] Alarm activated: {}", alarmId);
                // Trigger immediately upon first activation if interval has passed
                long repeatMs = globalConfigService.getHomeyRepeatIntervalMins() * 60L * 1000L;
                if (System.currentTimeMillis() - lastSirenTime >= repeatMs) {
                    triggerSiren();
                }
            }
        } else {
            if (activeAlarms.remove(alarmId)) {
                logger.info("[HomeyService] Alarm cleared: {}", alarmId);
            }
        }
    }
    
    /**
     * Checks every minute if there are active alarms and if the repeat interval has passed.
     */
    @Scheduled(fixedRate = 60000)
    public void checkAndRepeatSiren() {
        if (activeAlarms.isEmpty() || isSirenPaused()) {
            return;
        }

        long repeatMs = globalConfigService.getHomeyRepeatIntervalMins() * 60L * 1000L;
        if (System.currentTimeMillis() - lastSirenTime >= repeatMs) {
            logger.info("[HomeyService] Repeating siren due to active alarms: {}", activeAlarms);
            triggerSiren();
        }
    }

    /**
     * Checks if we are in the siren mute period (Saturday 00:00 until Sunday 23:00).
     */
    public boolean isSirenMutedPeriod() {
        return isSirenMutedPeriod(java.time.LocalDateTime.now());
    }

    /**
     * Checks if the given time is in the siren mute period (Friday 23:00 until Sunday 23:00).
     */
    public boolean isSirenMutedPeriod(java.time.LocalDateTime now) {
        java.time.DayOfWeek day = now.getDayOfWeek();
        if (day == java.time.DayOfWeek.FRIDAY) {
            return now.getHour() >= 23;
        }
        if (day == java.time.DayOfWeek.SATURDAY) {
            return true;
        }
        if (day == java.time.DayOfWeek.SUNDAY) {
            return now.getHour() < 23;
        }
        return false;
    }

    /**
     * Pauses the siren for the given number of days (24 hours each), counted from now.
     * Only the siren is silenced: alarms are still tracked, and other channels
     * (e-mail, Telegram, dashboard) are unaffected. The end time is persisted, so the
     * pause survives restarts. It ends by itself; if an alarm is still active then,
     * {@link #checkAndRepeatSiren()} sounds the siren within a minute.
     *
     * @return end of the pause as epoch millis
     */
    public long pauseSiren(int days) {
        if (days < MIN_MUTE_DAYS || days > MAX_MUTE_DAYS) {
            throw new IllegalArgumentException(
                    "days must be between " + MIN_MUTE_DAYS + " and " + MAX_MUTE_DAYS + ": " + days);
        }
        long until = System.currentTimeMillis() + java.time.Duration.ofDays(days).toMillis();
        globalConfigService.saveSirenMutedUntil(until);
        logger.info("[HomeyService] Siren paused for {} day(s) until {}", days, java.time.Instant.ofEpochMilli(until));
        return until;
    }

    /**
     * Ends a manual siren pause early.
     */
    public void resumeSiren() {
        globalConfigService.saveSirenMutedUntil(0L);
        logger.info("[HomeyService] Siren pause ended manually");
    }

    /**
     * @return end of the running manual pause as epoch millis, or 0 if the siren is not paused
     */
    public long getSirenPausedUntil() {
        long until = globalConfigService.getSirenMutedUntil();
        return until > System.currentTimeMillis() ? until : 0L;
    }

    public boolean isSirenPaused() {
        return getSirenPausedUntil() > 0;
    }

    /**
     * Triggers the siren immediately.
     */
    public void triggerSiren() {
        triggerSiren(false);
    }

    /**
     * Triggers the siren.
     * @param force True to bypass the weekend quiet hours and a manual pause (siren test).
     */
    public void triggerSiren(boolean force) {
        if (!force && isSirenMutedPeriod()) {
            logger.info("[HomeyService] Siren trigger request ignored because it is during the weekend quiet hours (Saturday until Sunday 23:00).");
            return;
        }
        if (!force && isSirenPaused()) {
            logger.info("[HomeyService] Siren trigger request ignored because the siren is manually paused.");
            return;
        }

        String homeyId = globalConfigService.getHomeyId();
        String eventName = globalConfigService.getHomeyEvent();
        int repeatCount = globalConfigService.getHomeyRepeatCount();

        if (homeyId == null || homeyId.isEmpty()) {
            logger.warn("Homey ID is not configured. Cannot trigger siren.");
            return;
        }

        // Record the time of this trigger
        lastSirenTime = System.currentTimeMillis();

        // Construct URL: https://webhook.homey.app/<HOMEY-ID>/<EVENT>
        String url = String.format("https://webhook.homey.app/%s/%s", homeyId, eventName);

        // Run in a separate thread to avoid blocking the caller
        new Thread(() -> {
            for (int i = 0; i < repeatCount; i++) {
                try {
                    // Pausing must also stop a series that is already sounding
                    if (!force && isSirenPaused()) {
                        logger.info("[HomeyService] Siren series stopped because the siren was paused.");
                        return;
                    }
                    logger.info("Triggering Homey Siren ({}/{}) via Webhook: {}", (i + 1), repeatCount, url);
                    restTemplate.getForObject(url, String.class);
                    logger.info("Homey Siren triggered successfully.");

                    if (i < repeatCount - 1) {
                        Thread.sleep(5000); // 5 seconds delay
                    }
                } catch (Exception e) {
                    logger.error("Failed to trigger Homey Siren: {}", e.getMessage());
                }
            }
        }).start();
    }
}
