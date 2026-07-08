package org.acme.employeescheduling.data;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.List;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;

import org.acme.employeescheduling.domain.Asm;
import org.acme.employeescheduling.domain.ClusterHead;
import org.acme.employeescheduling.domain.Dealer;
import org.acme.employeescheduling.domain.Rsm;
import org.acme.employeescheduling.domain.SalesSchedule;
import org.acme.employeescheduling.domain.ZonalDistributor;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Loads master planning rows from Supabase PostgREST and builds a {@link SalesSchedule}
 * via {@link CsvDataLoader#buildScheduleFromMasterData}.
 */
@ApplicationScoped
public class SupabaseScheduleLoader {

    private static final Logger LOG = Logger.getLogger(SupabaseScheduleLoader.class);
    private static final int DEFAULT_DEALER_VISITS_PER_MONTH = 4;
    private static final int DEFAULT_VISIT_DURATION_MIN = 90;
    private static final int DEFAULT_ZD_DEALER_VISITS = 2;

    @Inject
    CsvDataLoader csvDataLoader;

    @Inject
    ObjectMapper objectMapper;

    @ConfigProperty(name = "sales.supabase.url", defaultValue = "")
    String supabaseUrl;

    @ConfigProperty(name = "sales.supabase.service.role.key", defaultValue = "")
    String serviceRoleKey;

    private final HttpClient httpClient = HttpClient.newHttpClient();

    public boolean isConfigured() {
        return supabaseUrl != null && !supabaseUrl.isBlank()
                && serviceRoleKey != null && !serviceRoleKey.isBlank();
    }

    public SalesSchedule loadSchedule() {
        if (!isConfigured()) {
            throw new IllegalStateException(
                    "Supabase is not configured. Set sales.supabase.url and sales.supabase.service.role.key.");
        }
        String base = supabaseUrl.replaceAll("/+$", "");
        String key = serviceRoleKey;

        try {
            List<Dealer> dealers = fetchDealers(base, key);
            List<Asm> asms = fetchAsms(base, key);
            List<Rsm> rsms = fetchRsms(base, key);
            List<ClusterHead> chs = fetchClusterHeads(base, key);
            List<ZonalDistributor> zds = fetchZonalDistributors(base, key);
            return csvDataLoader.buildScheduleFromMasterData(dealers, asms, rsms, chs, zds);
        } catch (IOException | InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Failed to load schedule from Supabase", e);
        }
    }

    private String getJson(String base, String key, String path) throws IOException, InterruptedException {
        URI uri = URI.create(base + "/rest/v1/" + path);
        HttpRequest request = HttpRequest.newBuilder(uri)
                .header("apikey", key)
                .header("Authorization", "Bearer " + key)
                .header("Accept", "application/json")
                .GET()
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 400) {
            throw new IOException("Supabase HTTP " + response.statusCode() + ": " + response.body());
        }
        return response.body();
    }

    private List<Dealer> fetchDealers(String base, String key) throws IOException, InterruptedException {
        String body = getJson(base, key, "dealers?select=*");
        JsonNode root = objectMapper.readTree(body);
        List<Dealer> list = new ArrayList<>();
        for (JsonNode n : root) {
            Dealer d = new Dealer();
            d.setDealerId(text(n, "dealer_id"));
            d.setStoreName(text(n, "store_name"));
            d.setCity(text(n, "city"));
            d.setLatitude(n.path("lat").asDouble(0));
            d.setLongitude(n.path("lon").asDouble(0));
            d.setAsmId(text(n, "asm_id"));
            d.setRsmId(text(n, "rsm_id"));
            d.setChId(text(n, "ch_id"));
            d.setZone(text(n, "zone"));
            d.setBrand(text(n, "brand"));
            d.setTier(text(n, "tier"));
            d.setWeeklyOff(parseDayOfWeek(text(n, "weekly_off")));
            int vd = n.path("visit_duration_min").asInt(0);
            d.setVisitDurationMin(vd > 0 ? vd : DEFAULT_VISIT_DURATION_MIN);
            int vm = n.path("visits_planned_monthly").asInt(0);
            d.setVisitsPlannedMonthly(vm > 0 ? vm : DEFAULT_DEALER_VISITS_PER_MONTH);
            d.setMonthlyTargetInr(n.path("monthly_target_inr").asLong(0));
            d.setHasDraftOrder(asBoolean(n, "has_draft_order"));
            d.setHasMopViolation(asBoolean(n, "has_mop_violation"));
            list.add(d);
        }
        LOG.infof("Supabase: loaded %d dealers", list.size());
        return list;
    }

    private List<Asm> fetchAsms(String base, String key) throws IOException, InterruptedException {
        String body = getJson(base, key, "asms?select=*");
        JsonNode root = objectMapper.readTree(body);
        List<Asm> list = new ArrayList<>();
        for (JsonNode n : root) {
            Asm a = new Asm();
            a.setAsmId(text(n, "asm_id"));
            a.setName(text(n, "name"));
            a.setRsmId(text(n, "rsm_id"));
            a.setChId(text(n, "ch_id"));
            a.setZone(text(n, "zone"));
            a.setRegion(text(n, "zone"));
            a.setHomeCity("");
            a.setWeeklyOff(parseDayOfWeek(text(n, "weekly_off")));
            a.setTravelLimitKm(n.path("travel_limit_km").asInt(60));
            a.setBeatDaysPlanned(24);
            a.setClosingDays(0);
            double hLat = n.path("home_lat").asDouble(Double.NaN);
            double hLon = n.path("home_lon").asDouble(Double.NaN);
            if (!Double.isNaN(hLat) && !Double.isNaN(hLon) && (hLat != 0 || hLon != 0)) {
                a.setHomeLatitude(hLat);
                a.setHomeLongitude(hLon);
            }
            list.add(a);
        }
        LOG.infof("Supabase: loaded %d ASMs", list.size());
        return list;
    }

    private List<Rsm> fetchRsms(String base, String key) throws IOException, InterruptedException {
        String body = getJson(base, key, "rsms?select=*");
        JsonNode root = objectMapper.readTree(body);
        List<Rsm> list = new ArrayList<>();
        for (JsonNode n : root) {
            Rsm r = new Rsm();
            r.setRsmId(text(n, "rsm_id"));
            r.setName(text(n, "name"));
            r.setRegion(text(n, "region"));
            r.setZone(text(n, "zone"));
            r.setChId(text(n, "ch_id"));
            r.setMobile(text(n, "mobile"));
            r.setEmail(text(n, "email"));
            int beat = n.path("beat_visit_days_planned").asInt(0);
            r.setBeatVisitDaysPlanned(beat > 0 ? beat : 8);
            int zd = n.path("zd_review_days").asInt(0);
            r.setZdReviewDays(zd > 0 ? zd : 4);
            int tr = n.path("troubleshoot_days").asInt(0);
            r.setTroubleshootDays(tr > 0 ? tr : 4);
            int dm = n.path("dealer_minimeet_days").asInt(0);
            r.setDealerMiniMeetDays(dm > 0 ? dm : 8);
            r.setNetworkPlanningDay(asBooleanOrDefaultTrue(n, "network_planning_day"));
            r.setMarketDevBtlDay(asBooleanOrDefaultTrue(n, "market_dev_btl_day"));
            list.add(r);
        }
        LOG.infof("Supabase: loaded %d RSMs", list.size());
        return list;
    }

    private List<ClusterHead> fetchClusterHeads(String base, String key) throws IOException, InterruptedException {
        String body = getJson(base, key, "cluster_heads?select=*");
        JsonNode root = objectMapper.readTree(body);
        List<ClusterHead> list = new ArrayList<>();
        for (JsonNode n : root) {
            ClusterHead ch = new ClusterHead();
            ch.setChId(text(n, "ch_id"));
            ch.setName(text(n, "name"));
            ch.setZone(text(n, "zone"));
            ch.setMobile(text(n, "mobile"));
            ch.setEmail(text(n, "email"));
            int beat = n.path("beat_days_planned").asInt(0);
            ch.setBeatDaysPlanned(beat > 0 ? beat : 8);
            int zd = n.path("zd_review_days").asInt(0);
            ch.setZdReviewDays(zd > 0 ? zd : 4);
            ch.setNetworkPlanningDay(asBooleanOrDefaultTrue(n, "network_planning_day"));
            ch.setBtlPlanningDay(asBooleanOrDefaultTrue(n, "btl_planning_day"));
            ch.setCompetitionAnalysisDay(true);
            ch.setWeeklyCommitmentDays(4);
            list.add(ch);
        }
        LOG.infof("Supabase: loaded %d cluster heads", list.size());
        return list;
    }

    private List<ZonalDistributor> fetchZonalDistributors(String base, String key)
            throws IOException, InterruptedException {
        String body = getJson(base, key, "zonal_distributors?select=*");
        JsonNode root = objectMapper.readTree(body);
        List<ZonalDistributor> list = new ArrayList<>();
        for (JsonNode n : root) {
            ZonalDistributor zd = new ZonalDistributor();
            zd.setZdId(text(n, "zd_id"));
            zd.setName(text(n, "name"));
            zd.setBrand(text(n, "brand"));
            zd.setZone(text(n, "zone"));
            zd.setChId(text(n, "ch_id"));
            zd.setMainCity("");
            zd.setLatitude(n.path("lat").asDouble(0));
            zd.setLongitude(n.path("lon").asDouble(0));
            int dv = n.path("dealer_visits_planned").asInt(0);
            zd.setDealerVisitsPlanned(dv > 0 ? dv : DEFAULT_ZD_DEALER_VISITS);
            list.add(zd);
        }
        LOG.infof("Supabase: loaded %d zonal distributors", list.size());
        return list;
    }

    private static String text(JsonNode n, String field) {
        JsonNode v = n.get(field);
        if (v == null || v.isNull()) {
            return "";
        }
        return v.asText("").trim();
    }

    private static boolean asBoolean(JsonNode n, String field) {
        JsonNode v = n.get(field);
        if (v == null || v.isNull()) {
            return false;
        }
        if (v.isBoolean()) {
            return v.booleanValue();
        }
        String s = v.asText("").trim();
        return "yes".equalsIgnoreCase(s) || "true".equalsIgnoreCase(s) || "1".equals(s);
    }

    /** CSV-style "blank means true" for network/btl flags. */
    private static boolean asBooleanOrDefaultTrue(JsonNode n, String field) {
        JsonNode v = n.get(field);
        if (v == null || v.isNull()) {
            return true;
        }
        if (v.isBoolean()) {
            return v.booleanValue();
        }
        String s = v.asText("").trim();
        if (s.isBlank()) {
            return true;
        }
        return "yes".equalsIgnoreCase(s) || "true".equalsIgnoreCase(s) || "1".equals(s);
    }

    private static DayOfWeek parseDayOfWeek(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return switch (value.trim().toLowerCase()) {
            case "monday" -> DayOfWeek.MONDAY;
            case "tuesday" -> DayOfWeek.TUESDAY;
            case "wednesday" -> DayOfWeek.WEDNESDAY;
            case "thursday" -> DayOfWeek.THURSDAY;
            case "friday" -> DayOfWeek.FRIDAY;
            case "saturday" -> DayOfWeek.SATURDAY;
            case "sunday" -> DayOfWeek.SUNDAY;
            default -> null;
        };
    }
}
