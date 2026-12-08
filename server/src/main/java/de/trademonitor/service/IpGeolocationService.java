package de.trademonitor.service;

import de.trademonitor.entity.BannedIpEntity;
import de.trademonitor.repository.BannedIpRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class IpGeolocationService {

    @Autowired
    private BannedIpRepository bannedIpRepository;

    @Autowired
    private SecurityAuditService securityAuditService;

    private final RestTemplate restTemplate = new RestTemplate();

    @Autowired
    private TransactionTemplate transactionTemplate;

    /** lastSeen of a still-banned IP is refreshed at most this often (avoids rewriting every row every 5 min). */
    private static final long LAST_SEEN_REFRESH_MINUTES = 60;

    /** New IPs (after the rate-limited geo lookup) are persisted in batches of this size. */
    private static final int NEW_IP_BATCH_SIZE = 25;

    private volatile boolean syncRunning = false;
    private volatile int syncTotal = 0;
    private volatile int syncProcessed = 0;
    private volatile int lastF2bCount = 0;

    public Map<String, Object> getSyncStatus() {
        return Map.of(
            "running", syncRunning,
            "total", syncTotal,
            "processed", syncProcessed,
            "dbCount", bannedIpRepository.count(),
            "f2bCount", lastF2bCount
        );
    }

    @jakarta.annotation.PostConstruct
    public void injectTestData() {
        if (bannedIpRepository.count() == 0) {
            System.out.println("[IpGeolocationService] Injecting test IPs for local development...");
            new Thread(() -> {
                processBannedIps(java.util.Arrays.asList(
                    "8.8.8.8",         // Google DNS (USA)
                    "1.1.1.1",         // Cloudflare (Australia)
                    "9.9.9.9",         // Quad9 (USA/Global)
                    "185.199.108.153", // GitHub (Netherlands)
                    "142.250.184.206", // Google DE (Germany)
                    "82.165.8.211"     // 1&1 IONOS (Germany)
                ));
            }).start();
        }
    }

    public static class IpApiResponse {
        public String status;
        public String country;
        public String city;
        public Double lat;
        public Double lon;
        public String isp;
        public String org;
    }

    /**
     * Look up IP via ip-api.com
     */
    public IpApiResponse lookupIp(String ip) {
        try {
            // NOTE: ip-api.com's free tier is HTTP-only (HTTPS requires a paid key).
            // Only a non-secret IP address is sent, so plaintext is acceptable here.
            // The IP is URL-encoded defensively so it cannot alter the request path.
            String url = "http://ip-api.com/json/"
                    + java.net.URLEncoder.encode(ip, java.nio.charset.StandardCharsets.UTF_8);
            return restTemplate.getForObject(url, IpApiResponse.class);
        } catch (Exception e) {
            System.err.println("[IpGeolocationService] Error looking up IP " + ip + ": " + e.getMessage());
            return null;
        }
    }

    /**
     * Process a list of currently banned IPs from Fail2Ban.
     *
     * Performance: the table is loaded once and compared in memory (no query per IP).
     * All updates of existing rows run in ONE transaction (TransactionTemplate, so it
     * also works when called from inside this class) and only rows that really changed
     * are written. lastSeen of a still-banned IP is refreshed at most once per
     * {@link #LAST_SEEN_REFRESH_MINUTES}. New IPs need a rate-limited HTTP lookup and
     * are therefore resolved outside the transaction and stored in small batches.
     */
    public void processBannedIps(List<String> currentBannedIps) {
        lastF2bCount = currentBannedIps.size();
        synchronized (this) {
            if (syncRunning) return; // Prevent concurrent syncs
            syncRunning = true;
        }

        try {
            Set<String> newCurrentlyBanned = new HashSet<>();
            for (String ip : currentBannedIps) {
                if (ip != null && !ip.isBlank()) {
                    newCurrentlyBanned.add(ip.trim());
                }
            }
            syncTotal = currentBannedIps.size();
            syncProcessed = currentBannedIps.size() - newCurrentlyBanned.size();

            LocalDateTime now = LocalDateTime.now();
            LocalDateTime lastSeenThreshold = now.minusMinutes(LAST_SEEN_REFRESH_MINUTES);

            // 1) One transaction: load all rows once, update existing ones via dirty checking.
            List<String> newIps = transactionTemplate.execute(status -> {
                Map<String, BannedIpEntity> byIp = new HashMap<>();
                for (BannedIpEntity entity : bannedIpRepository.findAll()) {
                    byIp.put(entity.getIpAddress(), entity);
                    if (entity.isCurrentlyBanned() && !newCurrentlyBanned.contains(entity.getIpAddress())) {
                        entity.setCurrentlyBanned(false);
                    }
                }

                List<String> missing = new ArrayList<>();
                for (String ip : newCurrentlyBanned) {
                    BannedIpEntity existing = byIp.get(ip);
                    if (existing == null) {
                        missing.add(ip);
                        continue;
                    }
                    if (!existing.isCurrentlyBanned()) {
                        // Was not banned at the last sync -> new ban event for this IP
                        existing.setCurrentlyBanned(true);
                        existing.setAttackCount(existing.getAttackCount() + 1);
                        existing.setLastSeen(now);
                    } else if (existing.getLastSeen() == null || existing.getLastSeen().isBefore(lastSeenThreshold)) {
                        existing.setLastSeen(now);
                    }
                    syncProcessed++;
                }
                return missing; // managed entities are flushed on commit, unchanged ones are not written
            });

            // 2) New IPs: geo lookup (rate limited, outside any transaction), stored in batches.
            List<BannedIpEntity> batch = new ArrayList<>();
            for (String ip : newIps) {
                IpApiResponse response = lookupIp(ip);
                BannedIpEntity newEntity = new BannedIpEntity(ip);
                if (response != null && "success".equals(response.status)) {
                    newEntity.setCountry(response.country);
                    newEntity.setCity(response.city);
                    newEntity.setLatitude(response.lat);
                    newEntity.setLongitude(response.lon);
                    newEntity.setIsp(response.isp);
                    newEntity.setOrg(response.org);
                }
                batch.add(newEntity);
                syncProcessed++;

                if (batch.size() >= NEW_IP_BATCH_SIZE) {
                    bannedIpRepository.saveAll(batch); // saveAll runs in a single transaction
                    batch.clear();
                }

                // Sleep to respect rate limits (45 req / min => ~1.33s per req)
                try {
                    Thread.sleep(1500);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            if (!batch.isEmpty()) {
                bannedIpRepository.saveAll(batch);
            }
        } catch (Exception e) {
            System.err.println("[IpGeolocationService] Banned IP sync failed: " + e.getMessage());
        } finally {
            syncRunning = false;
        }
    }

    /**
     * Runs every 5 minutes
     */
    @Scheduled(fixedRate = 300000)
    public void scheduledUpdate() {
        System.out.println("[IpGeolocationService] Running scheduled fetch for new Banned IPs...");
        List<Map<String, Object>> fail2banDetails = securityAuditService.getFail2banLiveDetails();
        
        Set<String> allBannedIps = new HashSet<>();
        for (Map<String, Object> jail : fail2banDetails) {
            Object ipListObj = jail.get("bannedIpList");
            if (ipListObj instanceof List) {
                @SuppressWarnings("unchecked")
                List<String> ips = (List<String>) ipListObj;
                allBannedIps.addAll(ips);
            }
        }
        
        lastF2bCount = allBannedIps.size();
        
        if (!allBannedIps.isEmpty()) {
            processBannedIps(List.copyOf(allBannedIps));
        }
    }
}
