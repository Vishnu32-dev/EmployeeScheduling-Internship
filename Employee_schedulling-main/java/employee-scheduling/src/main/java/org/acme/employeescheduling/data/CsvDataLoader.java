package org.acme.employeescheduling.data;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import org.acme.employeescheduling.domain.*;
import org.acme.employeescheduling.solver.GeoUtils;

import jakarta.enterprise.context.ApplicationScoped;

import org.jboss.logging.Logger;

/**
 * Loads all CSV datasets and builds the complete SalesSchedule planning
 * problem.
 * <p>
 * CSV format: semicolon-delimited, first 2 lines are title/subtitle, line 3 is
 * header.
 * Data starts from line 4.
 */
@ApplicationScoped
public class CsvDataLoader {

    private static final Logger LOG = Logger.getLogger(CsvDataLoader.class);

    // Default classpath CSV filenames (bundled sample data)
    private static final String DEALER_CSV = "Dataset_Costom_89736729-Dealer_master.csv";
    private static final String ASM_CSV = "Dataset_Costom_89736729-ASM.csv";
    private static final String RSM_CSV = "Dataset_Costom_89736729-RSM.csv";
    private static final String ZD_CSV = "Dataset_Costom_89736729-ZD_master.csv";
    private static final String CH_CSV = "Dataset_Costom_89736729-Cluster_head.csv";

    // Defaults used when compact CSVs omit planning-specific columns.
    private static final int DEFAULT_DEALER_VISITS_PER_MONTH = 4;
    private static final int DEFAULT_VISIT_DURATION_MIN = 90;
    private static final int DEFAULT_ZD_DEALER_VISITS = 2;

    // Storage for user-uploaded CSV data (overrides classpath defaults)
    // Keys: "dealer", "asm", "rsm", "ch", "zd"
    private final Map<String, byte[]> uploadedCsvData = new ConcurrentHashMap<>();

    /**
     * Stores uploaded CSV data for a given type.
     * 
     * @param csvType one of: dealer, asm, rsm, ch, zd
     * @param data    the CSV file bytes
     */
    public void setUploadedCsv(String csvType, byte[] data) {
        uploadedCsvData.put(csvType.toLowerCase(), data);
        LOG.infof("Uploaded CSV stored for type: %s (%d bytes)", csvType, data.length);
    }

    /**
     * Clears all uploaded CSV data (reverts to bundled sample data).
     */
    public void clearUploadedCsvs() {
        uploadedCsvData.clear();
        LOG.info("Cleared all uploaded CSV data — will use bundled sample data");
    }

    /**
     * Returns which CSV types have user-uploaded data.
     */
    public Map<String, Boolean> getUploadStatus() {
        Map<String, Boolean> status = new HashMap<>();
        status.put("dealer", uploadedCsvData.containsKey("dealer"));
        status.put("asm", uploadedCsvData.containsKey("asm"));
        status.put("rsm", uploadedCsvData.containsKey("rsm"));
        status.put("ch", uploadedCsvData.containsKey("ch"));
        status.put("zd", uploadedCsvData.containsKey("zd"));
        return status;
    }

    // ====================================================================
    // MAIN ENTRY POINT
    // ====================================================================

    /**
     * Loads all CSV files and builds the complete SalesSchedule.
     * This is the main entry point for data hydration.
     */
    public SalesSchedule loadSchedule() {
        LOG.info("Loading sales schedule from CSV data...");

        // 1. Load problem facts from CSVs
        List<Dealer> dealers = loadDealers();
        List<Asm> asmList = loadAsms();
        List<Rsm> rsmList = loadRsms();
        List<ClusterHead> clusterHeads = loadClusterHeads();
        List<ZonalDistributor> zonalDistributors = loadZonalDistributors();

        return buildScheduleFromMasterData(dealers, asmList, rsmList, clusterHeads, zonalDistributors);
    }

    /**
     * Builds a {@link SalesSchedule} from master data rows (CSV, Supabase, or any source).
     * Applies hierarchy hydration, ASM home centroids, value ranges, and planning entities.
     */
    public SalesSchedule buildScheduleFromMasterData(
            List<Dealer> dealers,
            List<Asm> asmList,
            List<Rsm> rsmList,
            List<ClusterHead> clusterHeads,
            List<ZonalDistributor> zonalDistributors) {

        hydrateAsmHierarchyFromDealers(asmList, dealers);
        Map<String, Asm> asmMap = asmList.stream()
                .collect(Collectors.toMap(Asm::getAsmId, a -> a));
        computeAsmHomeCentroids(asmMap, dealers);

        List<LocalDate> availableDays = generateAvailableDays();
        List<LocalTime> availableStartTimes = generateStartTimes();

        List<DealerVisit> dealerVisits = generateDealerVisits(dealers, asmMap);
        List<ChActivity> chActivities = generateChActivities(clusterHeads);
        List<ZdActivity> zdActivities = generateZdActivities(zonalDistributors);
        List<RsmActivity> rsmActivities = generateRsmActivities(rsmList);

        LOG.infof("Loaded: %d dealers, %d ASMs, %d RSMs, %d CHs, %d ZDs",
                dealers.size(), asmList.size(), rsmList.size(),
                clusterHeads.size(), zonalDistributors.size());
        LOG.infof("Generated: %d dealer visits, %d CH activities, %d ZD activities, %d RSM activities",
                dealerVisits.size(), chActivities.size(), zdActivities.size(), rsmActivities.size());
        LOG.infof("Value ranges: %d days, %d start times",
                availableDays.size(), availableStartTimes.size());

        return new SalesSchedule(
                availableDays, availableStartTimes,
                asmList, dealers, clusterHeads, zonalDistributors, rsmList,
                dealerVisits, chActivities, zdActivities, rsmActivities);
    }

    // ====================================================================
    // CSV PARSERS
    // ====================================================================

    /**
     * Parses Dealer Master CSV → List of Dealer objects.
     * Columns: Dealer_ID(0), Store_Name(1), Owner_Name(2), City(3), State(4),
     * Area_Type(5), Latitude(6), Longitude(7), ASM_ID(8), RSM_ID(9),
     * CH_ID(10), Zone(11), Brand(12), Tier(13), Weekly_Off(14),
     * Visit_Duration_Min(15), Visits_Planned_Monthly(16), Visits_Actual(17),
     * Visit_Compliance_Pct(18), Monthly_Target_INR(19), Monthly_Achieved_INR(20),
     * Achievement_Pct(21), Credit_Limit(22), Outstanding(23), Credit_Util(24),
     * Draft_Order_2Days_Before(25), GMB_Leads(26), Warranty_Leads(27),
     * Active_Since(28), Exclusivity_Status(29), MOP_Violation(30)
     */
    private List<Dealer> loadDealers() {
        List<Dealer> dealers = new ArrayList<>();
        List<String[]> rows = readCsvWithFallback("dealer", DEALER_CSV);
        for (String[] cols : rows) {
            Dealer d = new Dealer();
            d.setDealerId(safeCol(cols, 0));
            d.setStoreName(safeCol(cols, 1));
            d.setOwnerName(safeCol(cols, 2));
            d.setCity(safeCol(cols, 3));
            d.setState(safeCol(cols, 4));
            d.setAreaType(safeCol(cols, 5));
            d.setLatitude(parseDouble(safeCol(cols, 6)));
            d.setLongitude(parseDouble(safeCol(cols, 7)));
            d.setAsmId(safeCol(cols, 8));
            d.setRsmId(safeCol(cols, 9));
            d.setChId(safeCol(cols, 10));
            d.setZone(safeCol(cols, 11));
            d.setBrand(safeCol(cols, 12));
            d.setTier(safeCol(cols, 13));
            d.setWeeklyOff(parseDayOfWeek(safeCol(cols, 14)));

            int durationMin = parseInt(safeCol(cols, 15));
            d.setVisitDurationMin(durationMin > 0 ? durationMin : DEFAULT_VISIT_DURATION_MIN);

            int plannedVisits = parseInt(safeCol(cols, 16));
            d.setVisitsPlannedMonthly(plannedVisits > 0 ? plannedVisits : DEFAULT_DEALER_VISITS_PER_MONTH);

            d.setMonthlyTargetInr(parseCurrencyLong(safeCol(cols, 19)));
            d.setHasDraftOrder(parseBoolean(safeCol(cols, 25)));
            d.setExclusivityStatus(safeCol(cols, 29));
            d.setHasMopViolation(parseBoolean(safeCol(cols, 30)));
            dealers.add(d);
        }
        LOG.infof("Loaded %d dealers from CSV", dealers.size());
        return dealers;
    }

    /**
     * Parses ASM CSV → List of Asm objects.
     * Columns: ASM_ID(0), Name(1), RSM_ID(2), CH_ID(3), Zone(4), Region(5),
     * Home_City(6), State(7), Area_Type(8), Mobile(9), Email(10),
     * Weekly_Off(11), Travel_Limit_KM(12), Month(13),
     * Beat_Days_Planned(14), Beat_Days_Actual(15), Closing_Days(16),
     * Daily_Call_Days(17), Field_Efficiency_Pct(18),
     * Target_INR(19), Achieved_INR(20), Achievement_Pct(21)
     */
    private List<Asm> loadAsms() {
        List<Asm> asmList = new ArrayList<>();
        List<String[]> rows = readCsvWithFallback("asm", ASM_CSV);
        for (String[] cols : rows) {
            Asm a = new Asm();
            a.setAsmId(safeCol(cols, 0));
            a.setName(safeCol(cols, 1));
            if (cols.length >= 15) {
                a.setRsmId(safeCol(cols, 2));
                a.setChId(safeCol(cols, 3));
                a.setZone(safeCol(cols, 4));
                a.setRegion(safeCol(cols, 5));
                a.setHomeCity(safeCol(cols, 6));
                a.setWeeklyOff(parseDayOfWeek(safeCol(cols, 11)));
                a.setTravelLimitKm(parseInt(safeCol(cols, 12)));
                a.setBeatDaysPlanned(parseInt(safeCol(cols, 14)));
                a.setClosingDays(parseInt(safeCol(cols, 16)));
            } else {
                // Compact custom format:
                // ASM_ID;Name;Zone;Region;Home_City;State;Area_Type;Mobile;Email;Weekly_Off;Travel_Limit_KM
                a.setZone(safeCol(cols, 2));
                a.setRegion(safeCol(cols, 3));
                a.setHomeCity(safeCol(cols, 4));
                a.setWeeklyOff(parseDayOfWeek(safeCol(cols, 9)));
                a.setTravelLimitKm(parseInt(safeCol(cols, 10)));
                a.setBeatDaysPlanned(24);
                a.setClosingDays(0);
            }
            asmList.add(a);
        }
        LOG.infof("Loaded %d ASMs from CSV", asmList.size());
        return asmList;
    }

    /**
     * Parses RSM CSV → List of Rsm objects.
     * Columns: RSM_ID(0), Name(1), Region(2), Zone(3), CH_ID(4), Mobile(5),
     * Email(6),
     * Month(7), Beat_Visit_Days_Planned(8), Beat_Visit_Days_Actual(9),
     * ZD_Review_Days(10), Troubleshoot_Days(11), Dealer_MiniMeet_Days(12),
     * Network_Planning_Day(13), Market_Dev_BTL_Day(14), ...
     */
    private List<Rsm> loadRsms() {
        List<Rsm> rsmList = new ArrayList<>();
        List<String[]> rows = readCsvWithFallback("rsm", RSM_CSV);
        for (String[] cols : rows) {
            Rsm r = new Rsm();
            r.setRsmId(safeCol(cols, 0));
            r.setName(safeCol(cols, 1));
            r.setRegion(safeCol(cols, 2));
            r.setZone(safeCol(cols, 3));
            r.setChId(safeCol(cols, 4));
            r.setMobile(safeCol(cols, 5));
            r.setEmail(safeCol(cols, 6));

            int beatVisitDays = parseInt(safeCol(cols, 8));
            r.setBeatVisitDaysPlanned(beatVisitDays > 0 ? beatVisitDays : 8);

            int zdReviewDays = parseInt(safeCol(cols, 10));
            r.setZdReviewDays(zdReviewDays > 0 ? zdReviewDays : 4);

            int troubleshootDays = parseInt(safeCol(cols, 11));
            r.setTroubleshootDays(troubleshootDays > 0 ? troubleshootDays : 4);

            int dealerMiniMeet = parseInt(safeCol(cols, 12));
            r.setDealerMiniMeetDays(dealerMiniMeet > 0 ? dealerMiniMeet : 8);

            String networkPlanningRaw = safeCol(cols, 13);
            r.setNetworkPlanningDay(networkPlanningRaw.isBlank() || parseBoolean(networkPlanningRaw));

            String btlRaw = safeCol(cols, 14);
            r.setMarketDevBtlDay(btlRaw.isBlank() || parseBoolean(btlRaw));
            rsmList.add(r);
        }
        LOG.infof("Loaded %d RSMs from CSV", rsmList.size());
        return rsmList;
    }

    /**
     * Parses Cluster Head CSV → List of ClusterHead objects.
     * Columns: CH_ID(0), Name(1), Zone(2), Mobile(3), Email(4), Month(5),
     * Beat_Days_Planned(6), Beat_Days_Actual(7), ZD_Review_Days(8),
     * Network_Planning_Day(9), Competition_Analysis_Day(10),
     * BTL_Planning_Day(11), Weekly_Commitment_Days(12),
     * SW_Escalations_Open(13), KO_Escalations_Open(14),
     * Total_Cluster_Target_INR(15), Total_Cluster_Achieved_INR(16),
     * Achievement_Pct(17)
     */
    private List<ClusterHead> loadClusterHeads() {
        List<ClusterHead> chList = new ArrayList<>();
        List<String[]> rows = readCsvWithFallback("ch", CH_CSV);
        for (String[] cols : rows) {
            ClusterHead ch = new ClusterHead();
            ch.setChId(safeCol(cols, 0));
            ch.setName(safeCol(cols, 1));
            ch.setZone(safeCol(cols, 2));
            ch.setMobile(safeCol(cols, 3));
            ch.setEmail(safeCol(cols, 4));

            int beatDays = parseInt(safeCol(cols, 6));
            ch.setBeatDaysPlanned(beatDays > 0 ? beatDays : 8);

            int zdReviewDays = parseInt(safeCol(cols, 8));
            ch.setZdReviewDays(zdReviewDays > 0 ? zdReviewDays : 4);

            String networkRaw = safeCol(cols, 9);
            ch.setNetworkPlanningDay(networkRaw.isBlank() || parseBoolean(networkRaw));

            String competitionRaw = safeCol(cols, 10);
            ch.setCompetitionAnalysisDay(competitionRaw.isBlank() || parseBoolean(competitionRaw));

            String btlRaw = safeCol(cols, 11);
            ch.setBtlPlanningDay(btlRaw.isBlank() || parseBoolean(btlRaw));

            int weeklyCommitments = parseInt(safeCol(cols, 12));
            ch.setWeeklyCommitmentDays(weeklyCommitments > 0 ? weeklyCommitments : 4);

            ch.setTotalClusterTargetInr(parseCurrencyLong(safeCol(cols, 15)));
            ch.setTotalClusterAchievedInr(parseCurrencyLong(safeCol(cols, 16)));
            chList.add(ch);
        }
        LOG.infof("Loaded %d Cluster Heads from CSV", chList.size());
        return chList;
    }

    /**
     * Parses ZD Master CSV → List of ZonalDistributor objects.
     * Columns: ZD_ID(0), Name(1), Brand(2), Zone(3), CH_ID(4),
     * Main_City(5), Latitude(6), Longitude(7), Mobile(8), Month(9),
     * ... Dealer_Visits_Planned(13), ...
     * Monthly_Target_INR(22), Monthly_Achieved_INR(23)
     */
    private List<ZonalDistributor> loadZonalDistributors() {
        List<ZonalDistributor> zdList = new ArrayList<>();
        List<String[]> rows = readCsvWithFallback("zd", ZD_CSV);
        for (String[] cols : rows) {
            ZonalDistributor zd = new ZonalDistributor();
            zd.setZdId(safeCol(cols, 0));
            zd.setName(safeCol(cols, 1));
            zd.setBrand(safeCol(cols, 2));
            zd.setZone(safeCol(cols, 3));
            zd.setChId(safeCol(cols, 4));
            zd.setMainCity(safeCol(cols, 5));
            zd.setLatitude(parseDouble(safeCol(cols, 6)));
            zd.setLongitude(parseDouble(safeCol(cols, 7)));
            int dealerVisitsPlanned = parseInt(safeCol(cols, 13));
            zd.setDealerVisitsPlanned(dealerVisitsPlanned > 0 ? dealerVisitsPlanned : DEFAULT_ZD_DEALER_VISITS);
            zd.setMonthlyTargetInr(parseCurrencyLong(safeCol(cols, 22)));
            zd.setMonthlyAchievedInr(parseCurrencyLong(safeCol(cols, 23)));
            zdList.add(zd);
        }
        LOG.infof("Loaded %d Zonal Distributors from CSV", zdList.size());
        return zdList;
    }

    // ====================================================================
    // ASM HOME CENTROID COMPUTATION
    // ====================================================================

    /**
     * For each ASM, compute the centroid (average lat/lon) of their assigned
     * dealers.
     * This sets the ASM's homeLatitude and homeLongitude.
     */
    private void computeAsmHomeCentroids(Map<String, Asm> asmMap, List<Dealer> dealers) {
        // Group dealers by ASM_ID
        Map<String, List<Dealer>> dealersByAsm = dealers.stream()
                .collect(Collectors.groupingBy(Dealer::getAsmId));

        for (Map.Entry<String, List<Dealer>> entry : dealersByAsm.entrySet()) {
            Asm asm = asmMap.get(entry.getKey());
            if (asm == null) {
                LOG.warnf("Dealer references unknown ASM: %s", entry.getKey());
                continue;
            }

            List<Dealer> assignedDealers = entry.getValue();
            double[] lats = assignedDealers.stream()
                    .mapToDouble(Dealer::getLatitude).toArray();
            double[] lons = assignedDealers.stream()
                    .mapToDouble(Dealer::getLongitude).toArray();

            double[] centroid = GeoUtils.centroid(lats, lons);
            asm.setHomeLatitude(centroid[0]);
            asm.setHomeLongitude(centroid[1]);
            asm.setAssignedDealerIds(
                    assignedDealers.stream()
                            .map(Dealer::getDealerId)
                            .collect(Collectors.toSet()));

            LOG.debugf("ASM %s home centroid: (%.4f, %.4f) from %d dealers",
                    asm.getAsmId(), centroid[0], centroid[1], assignedDealers.size());
        }
    }

    /**
     * Compact ASM CSVs may not carry RSM/CH references.
     * Fill these from dealer hierarchy so downstream exports and filters stay consistent.
     */
    private void hydrateAsmHierarchyFromDealers(List<Asm> asmList, List<Dealer> dealers) {
        Map<String, String> asmToRsm = new HashMap<>();
        Map<String, String> asmToCh = new HashMap<>();
        for (Dealer dealer : dealers) {
            if (!dealer.getAsmId().isBlank()) {
                if (!dealer.getRsmId().isBlank()) {
                    asmToRsm.putIfAbsent(dealer.getAsmId(), dealer.getRsmId());
                }
                if (!dealer.getChId().isBlank()) {
                    asmToCh.putIfAbsent(dealer.getAsmId(), dealer.getChId());
                }
            }
        }
        for (Asm asm : asmList) {
            if (asm.getRsmId() == null || asm.getRsmId().isBlank()) {
                asm.setRsmId(asmToRsm.getOrDefault(asm.getAsmId(), ""));
            }
            if (asm.getChId() == null || asm.getChId().isBlank()) {
                asm.setChId(asmToCh.getOrDefault(asm.getAsmId(), ""));
            }
        }
    }

    // ====================================================================
    // PLANNING ENTITY GENERATION
    // ====================================================================

    /**
     * Generates DealerVisit planning entities.
     * For each dealer, creates dealer.visitsPlannedMonthly visit instances.
     */
    private List<DealerVisit> generateDealerVisits(List<Dealer> dealers, Map<String, Asm> asmMap) {
        List<DealerVisit> visits = new ArrayList<>();
        int counter = 1;
        for (Dealer dealer : dealers) {
            Asm asm = asmMap.get(dealer.getAsmId());
            if (asm == null) {
                LOG.warnf("Dealer %s references unknown ASM %s — skipping",
                        dealer.getDealerId(), dealer.getAsmId());
                continue;
            }
            int visitsPerMonth = deriveVisitsPerMonth(dealer);
            dealer.setVisitsPlannedMonthly(visitsPerMonth);
            for (int v = 1; v <= visitsPerMonth; v++) {
                String visitId = String.format("DV-%05d", counter++);
                DealerVisit dv = new DealerVisit(visitId, dealer, asm);
                visits.add(dv);
            }
        }
        LOG.infof("Generated %d DealerVisit planning entities", visits.size());
        return visits;
    }

    /**
     * Generates ChActivity planning entities for all Cluster Heads.
     * Per CH per month:
     * WEEKLY_CLOSING: 1/week (4 total) — must be Saturday
     * ZD_VISIT: 1/week (4 total)
     * NETWORK_PLANNING: 1/month (1 total)
     * BTL_PLANNING: 1/month (1 total)
     * COMPETITION_ANALYSIS: 1/month (1 total)
     * DEALER_VISIT: 2/week (8 total)
     * Total per CH: 19. Total for 5 CHs: 95.
     */
    private List<ChActivity> generateChActivities(List<ClusterHead> clusterHeads) {
        List<ChActivity> activities = new ArrayList<>();
        int counter = 1;
        for (ClusterHead ch : clusterHeads) {
            // 4 weeks in the planning month
            for (int week = 1; week <= 4; week++) {
                // WEEKLY_CLOSING: 1 per week (Saturday)
                activities.add(new ChActivity(
                        String.format("CHA-%05d", counter++),
                        ch, ChActivityType.WEEKLY_CLOSING, week));

                // ZD_VISIT: 1 per week
                activities.add(new ChActivity(
                        String.format("CHA-%05d", counter++),
                        ch, ChActivityType.ZD_VISIT, week));

            }

            // Dealer visits are capped to 6 per month by hard constraint.
            for (int i = 0; i < 6; i++) {
                activities.add(new ChActivity(
                        String.format("CHA-%05d", counter++),
                        ch, ChActivityType.DEALER_VISIT, 0));
            }

            // NETWORK_PLANNING: 1 per month (assigned to week 0 = any week)
            activities.add(new ChActivity(
                    String.format("CHA-%05d", counter++),
                    ch, ChActivityType.NETWORK_PLANNING, 0));

            // BTL_PLANNING: 1 per month
            activities.add(new ChActivity(
                    String.format("CHA-%05d", counter++),
                    ch, ChActivityType.BTL_PLANNING, 0));

            // COMPETITION_ANALYSIS: 1 per month
            activities.add(new ChActivity(
                    String.format("CHA-%05d", counter++),
                    ch, ChActivityType.COMPETITION_ANALYSIS, 0));
        }
        LOG.infof("Generated %d ChActivity planning entities", activities.size());
        return activities;
    }

    /**
     * Generates ZdActivity planning entities for all Zonal Distributors.
     * Per ZD per month:
     * WEEKLY_CLOSING: 1/week (4 total) — must be Saturday
     * DEALER_VISIT: 2/month (2 total) — not Saturday
     * Total per ZD: 6. Total for 10 ZDs: 60.
     */
    private List<ZdActivity> generateZdActivities(List<ZonalDistributor> zdList) {
        List<ZdActivity> activities = new ArrayList<>();
        int counter = 1;
        for (ZonalDistributor zd : zdList) {
            for (int week = 1; week <= 4; week++) {
                // WEEKLY_CLOSING: 1 per week (Saturday)
                activities.add(new ZdActivity(
                        String.format("ZDA-%05d", counter++),
                        zd, ZdActivityType.WEEKLY_CLOSING, week));
            }
            // DEALER_VISIT: 2 per month (week 0 = any week)
            activities.add(new ZdActivity(
                    String.format("ZDA-%05d", counter++),
                    zd, ZdActivityType.DEALER_VISIT, 0));
            activities.add(new ZdActivity(
                    String.format("ZDA-%05d", counter++),
                    zd, ZdActivityType.DEALER_VISIT, 0));
        }
        LOG.infof("Generated %d ZdActivity planning entities", activities.size());
        return activities;
    }

    /**
     * Generates RsmActivity planning entities for all RSMs.
     * Per RSM per month:
     * WEEKLY_CLOSING: 1/week (4 total) — must be Saturday
     * TROUBLESHOOTING: 1/week (4 total) — not Saturday, no dealer visit
     * ZD_VISIT: 1/week (4 total) — not Saturday
     * DEALER_VISIT: 2/week (8 total) — not Saturday
     * NETWORK_PLANNING: 1/month (1 total) — not Saturday
     * BTL_PLANNING: 1/month (1 total) — not Saturday
     * Total per RSM: 22. Total for 14 RSMs: 308.
     */
    private List<RsmActivity> generateRsmActivities(List<Rsm> rsmList) {
        List<RsmActivity> activities = new ArrayList<>();
        int counter = 1;
        for (Rsm rsm : rsmList) {
            for (int week = 1; week <= 4; week++) {
                // WEEKLY_CLOSING: 1 per week (Saturday)
                activities.add(new RsmActivity(
                        String.format("RSA-%05d", counter++),
                        rsm, RsmActivityType.WEEKLY_CLOSING, week));

                // TROUBLESHOOTING: 1 per week
                activities.add(new RsmActivity(
                        String.format("RSA-%05d", counter++),
                        rsm, RsmActivityType.TROUBLESHOOTING, week));

                // ZD_VISIT: 1 per week
                activities.add(new RsmActivity(
                        String.format("RSA-%05d", counter++),
                        rsm, RsmActivityType.ZD_VISIT, week));

                // DEALER_VISIT: 2 per week
                activities.add(new RsmActivity(
                        String.format("RSA-%05d", counter++),
                        rsm, RsmActivityType.DEALER_VISIT, week));
                activities.add(new RsmActivity(
                        String.format("RSA-%05d", counter++),
                        rsm, RsmActivityType.DEALER_VISIT, week));
            }

            // NETWORK_PLANNING: 1 per month (week 0 = any week)
            activities.add(new RsmActivity(
                    String.format("RSA-%05d", counter++),
                    rsm, RsmActivityType.NETWORK_PLANNING, 0));

            // BTL_PLANNING: 1 per month
            activities.add(new RsmActivity(
                    String.format("RSA-%05d", counter++),
                    rsm, RsmActivityType.BTL_PLANNING, 0));
        }
        LOG.infof("Generated %d RsmActivity planning entities", activities.size());
        return activities;
    }

    // ====================================================================
    // VALUE RANGE GENERATION
    // ====================================================================

    /**
     * Generates available days for the planning horizon.
     * April 2025: Mon 31-Mar through Sat 26-Apr (4 full weeks)
     * plus remainder Mon 28-Apr through Wed 30-Apr.
     * Mon-Sat only (Sunday excluded for all — most ASMs have Sunday off).
     */
    private List<LocalDate> generateAvailableDays() {
        List<LocalDate> days = new ArrayList<>();
        // Week 1: 31-Mar to 05-Apr
        // Week 2: 07-Apr to 12-Apr
        // Week 3: 14-Apr to 19-Apr
        // Week 4: 21-Apr to 26-Apr
        // Remainder: 28-Apr to 30-Apr
        LocalDate start = LocalDate.of(2025, 3, 31); // Monday
        LocalDate end = LocalDate.of(2025, 4, 30); // Wednesday

        LocalDate current = start;
        while (!current.isAfter(end)) {
            // Include Mon-Sat (exclude Sunday)
            if (current.getDayOfWeek() != DayOfWeek.SUNDAY) {
                days.add(current);
            }
            current = current.plusDays(1);
        }
        LOG.infof("Generated %d available days (Mon-Sat, 31-Mar to 30-Apr)", days.size());
        return days;
    }

    /**
     * Generates available start times for dealer visits.
     * 30-minute slots from 09:00 to 17:00 to allow flexible scheduling.
     */
    private List<LocalTime> generateStartTimes() {
        List<LocalTime> times = new ArrayList<>();
        LocalTime t = LocalTime.of(9, 0);
        LocalTime maxTime = LocalTime.of(17, 0);
        while (!t.isAfter(maxTime)) {
            times.add(t);
            t = t.plusMinutes(30);
        }
        LOG.infof("Generated %d start time slots (09:00-17:00, 30-min intervals)", times.size());
        return times;
    }

    // ====================================================================
    // CSV READING UTILITIES
    // ====================================================================

    /**
     * Tries to read from uploaded data first, falls back to classpath.
     */
    private List<String[]> readCsvWithFallback(String csvType, String classpathFilename) {
        byte[] uploaded = uploadedCsvData.get(csvType.toLowerCase());
        if (uploaded != null) {
            LOG.infof("Using UPLOADED %s CSV (%d bytes)", csvType, uploaded.length);
            return readCsvFromStream(new ByteArrayInputStream(uploaded), "uploaded:" + csvType);
        }
        LOG.infof("Using BUNDLED %s CSV from classpath", csvType);
        return readCsvFromClasspath(classpathFilename);
    }

    /**
     * Reads a CSV file from the classpath, skipping the first 2 header lines
     * and the column header (line 3). Returns data rows as String arrays.
     */
    private List<String[]> readCsvFromClasspath(String filename) {
        InputStream is = Thread.currentThread().getContextClassLoader()
                .getResourceAsStream(filename);
        if (is == null) {
            throw new IllegalStateException("CSV file not found on classpath: " + filename);
        }
        return readCsvFromStream(is, filename);
    }

    /**
     * Reads CSV data from an InputStream, skipping the first 2 header lines
     * and the column header (line 3). Returns data rows as String arrays.
     */
    private List<String[]> readCsvFromStream(InputStream is, String source) {
        List<String> lines = new ArrayList<>();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty())
                    continue;
                lines.add(stripUtf8Bom(line));
            }
        } catch (IOException e) {
            throw new RuntimeException("Failed to read CSV from: " + source, e);
        }

        List<String[]> rows = new ArrayList<>();
        int headerIndex = detectHeaderLineIndex(lines);
        int dataStart = headerIndex >= 0 ? headerIndex + 1 : Math.min(3, lines.size());
        for (int i = dataStart; i < lines.size(); i++) {
            String[] cols = lines.get(i).split(";", -1);
            rows.add(cols);
        }
        return rows;
    }

    private static int detectHeaderLineIndex(List<String> lines) {
        for (int i = 0; i < lines.size(); i++) {
            String[] cols = lines.get(i).split(";", -1);
            if (cols.length == 0) {
                continue;
            }
            String firstCol = cols[0].trim().toLowerCase();
            if (firstCol.equals("dealer_id")
                    || firstCol.equals("asm_id")
                    || firstCol.equals("rsm_id")
                    || firstCol.equals("ch_id")
                    || firstCol.equals("zd_id")) {
                return i;
            }
        }
        return -1;
    }

    // ====================================================================
    // PARSING UTILITIES
    // ====================================================================

    /**
     * Parses a day-of-week string like "Sunday", "Monday" to DayOfWeek.
     */
    private static DayOfWeek parseDayOfWeek(String value) {
        if (value == null || value.isBlank())
            return null;
        return switch (value.trim().toLowerCase()) {
            case "monday" -> DayOfWeek.MONDAY;
            case "tuesday" -> DayOfWeek.TUESDAY;
            case "wednesday" -> DayOfWeek.WEDNESDAY;
            case "thursday" -> DayOfWeek.THURSDAY;
            case "friday" -> DayOfWeek.FRIDAY;
            case "saturday" -> DayOfWeek.SATURDAY;
            case "sunday" -> DayOfWeek.SUNDAY;
            default -> {
                LOG.warnf("Unknown day of week: '%s'", value);
                yield null;
            }
        };
    }

    /**
     * Parses a currency string like "₹279,598" or "279598" to long.
     * Strips ₹, commas, and whitespace.
     */
    private static long parseCurrencyLong(String value) {
        if (value == null || value.isBlank())
            return 0L;
        String cleaned = value.trim()
                .replace("₹", "")
                .replace(",", "")
                .replace(" ", "");
        if (cleaned.isEmpty())
            return 0L;
        try {
            return (long) Double.parseDouble(cleaned);
        } catch (NumberFormatException e) {
            LOG.warnf("Cannot parse currency: '%s'", value);
            return 0L;
        }
    }

    private static int parseInt(String value) {
        if (value == null || value.isBlank())
            return 0;
        String cleaned = value.trim().replace(",", "");
        try {
            return (int) Double.parseDouble(cleaned);
        } catch (NumberFormatException e) {
            LOG.warnf("Cannot parse int: '%s'", value);
            return 0;
        }
    }

    private static String safeCol(String[] cols, int index) {
        if (index < 0 || index >= cols.length) {
            return "";
        }
        return cols[index].trim();
    }

    private static String stripUtf8Bom(String value) {
        if (value != null && !value.isEmpty() && value.charAt(0) == '\uFEFF') {
            return value.substring(1);
        }
        return value;
    }

    private static double parseDouble(String value) {
        if (value == null || value.isBlank())
            return 0.0;
        try {
            return Double.parseDouble(value.trim());
        } catch (NumberFormatException e) {
            LOG.warnf("Cannot parse double: '%s'", value);
            return 0.0;
        }
    }

    private static boolean parseBoolean(String value) {
        if (value == null || value.isBlank())
            return false;
        return value.trim().equalsIgnoreCase("Yes");
    }

    private static int deriveVisitsPerMonth(Dealer dealer) {
        String tier = dealer.getTier() == null ? "" : dealer.getTier().trim().toUpperCase();
        return switch (tier) {
            case "T3" -> 2;
            case "T2" -> 3;
            default -> 4;
        };
    }
}
