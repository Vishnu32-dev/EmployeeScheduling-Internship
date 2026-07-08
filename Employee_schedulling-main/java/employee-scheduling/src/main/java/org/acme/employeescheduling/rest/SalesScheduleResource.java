package org.acme.employeescheduling.rest;

import java.io.InputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import jakarta.inject.Inject;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.PUT;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import ai.timefold.solver.core.api.solver.SolverManager;
import ai.timefold.solver.core.api.solver.SolverStatus;

import org.acme.employeescheduling.data.CsvDataLoader;
import org.acme.employeescheduling.data.SupabaseScheduleLoader;
import org.acme.employeescheduling.domain.*;

import org.jboss.logging.Logger;

/**
 * REST resource for the Sales Force Scheduling solver.
 */
@Path("/sales-schedule")
@Produces(MediaType.APPLICATION_JSON)
public class SalesScheduleResource {

    private static final Logger LOG = Logger.getLogger(SalesScheduleResource.class);
    private static final String PROBLEM_ID = "sales-schedule-1";

    @Inject
    SolverManager<SalesSchedule> solverManager;

    @Inject
    CsvDataLoader csvDataLoader;

    @Inject
    SupabaseScheduleLoader supabaseScheduleLoader;

    private final Map<String, SalesSchedule> solutionMap = new ConcurrentHashMap<>();

    @GET
    @Path("/problem")
    public SalesSchedule getProblem() {
        return csvDataLoader.loadSchedule();
    }

    @POST
    @Path("/solve")
    public Response solve() {
        SalesSchedule problem = csvDataLoader.loadSchedule();
        solutionMap.put(PROBLEM_ID, problem);

        solverManager.solveAndListen(PROBLEM_ID,
                problem,
                solution -> {
                    enrichHierarchyLinks(solution);
                    solutionMap.put(PROBLEM_ID, solution);
                    LOG.infof("New best solution: %s", solution.getScore());
                });

        LOG.info("Solver started for problem: " + PROBLEM_ID);
        return Response.accepted().entity(Map.of(
                "status", "SOLVING_STARTED",
                "problemId", PROBLEM_ID,
                "dealerVisits", problem.getDealerVisits().size(),
                "chActivities", problem.getChActivities().size(),
                "zdActivities", problem.getZdActivities().size(),
                "rsmActivities", problem.getRsmActivities().size()
        )).build();
    }

    /**
     * Starts the solver using master data read from Supabase (PostgREST).
     * Requires {@code sales.supabase.url} and {@code sales.supabase.service.role.key}.
     */
    @POST
    @Path("/solve-from-db")
    public Response solveFromDb() {
        if (!supabaseScheduleLoader.isConfigured()) {
            return Response.status(Response.Status.SERVICE_UNAVAILABLE)
                    .entity(Map.of(
                            "error", "Supabase not configured",
                            "hint", "Set sales.supabase.url and sales.supabase.service.role.key in application.properties"))
                    .build();
        }
        SalesSchedule problem;
        try {
            problem = supabaseScheduleLoader.loadSchedule();
        } catch (RuntimeException e) {
            LOG.error("solve-from-db failed to load from Supabase", e);
            return Response.status(Response.Status.BAD_GATEWAY)
                    .entity(Map.of("error", "Failed to load master data from Supabase",
                            "detail", e.getMessage() != null ? e.getMessage() : "unknown"))
                    .build();
        }
        solutionMap.put(PROBLEM_ID, problem);

        solverManager.solveAndListen(PROBLEM_ID,
                problem,
                solution -> {
                    enrichHierarchyLinks(solution);
                    solutionMap.put(PROBLEM_ID, solution);
                    LOG.infof("New best solution: %s", solution.getScore());
                });

        LOG.info("Solver started (from Supabase) for problem: " + PROBLEM_ID);
        return Response.accepted().entity(Map.of(
                "status", "SOLVING_STARTED",
                "source", "SUPABASE",
                "problemId", PROBLEM_ID,
                "dealerVisits", problem.getDealerVisits().size(),
                "chActivities", problem.getChActivities().size(),
                "zdActivities", problem.getZdActivities().size(),
                "rsmActivities", problem.getRsmActivities().size()
        )).build();
    }

    @GET
    @Path("/solution")
    public Response getSolution() {
        SalesSchedule solution = solutionMap.get(PROBLEM_ID);
        if (solution == null) {
            return Response.status(Response.Status.NOT_FOUND)
                    .entity(Map.of("error", "No solution found. POST /solve first."))
                    .build();
        }
        SolverStatus status = solverManager.getSolverStatus(PROBLEM_ID);
        enrichHierarchyLinks(solution);
        solution.setSolverStatus(status);
        return Response.ok(solution).build();
    }

    @GET
    @Path("/status")
    public Response getStatus() {
        SalesSchedule solution = solutionMap.get(PROBLEM_ID);
        SolverStatus status = solverManager.getSolverStatus(PROBLEM_ID);
        return Response.ok(Map.of(
                "solverStatus", status != null ? status.name() : "NOT_STARTED",
                "score", solution != null && solution.getScore() != null
                        ? solution.getScore().toString() : "N/A"
        )).build();
    }

    @PUT
    @Path("/stop")
    public Response stopSolving() {
        solverManager.terminateEarly(PROBLEM_ID);
        LOG.info("Solver terminated for problem: " + PROBLEM_ID);
        return Response.ok(Map.of("status", "SOLVER_TERMINATED")).build();
    }

    /**
     * Export the solution as a downloadable CSV file.
     */
    @GET
    @Path("/export-csv")
    @Produces("text/csv")
    public Response exportCsv() {
        SalesSchedule solution = solutionMap.get(PROBLEM_ID);
        if (solution == null) {
            return Response.status(Response.Status.NOT_FOUND)
                    .entity("No solution available. POST /solve first.")
                    .build();
        }
        enrichHierarchyLinks(solution);

        StringBuilder csv = new StringBuilder();

        // === Section 1: Dealer Visits ===
        csv.append("=== DEALER VISITS ===\n");
        csv.append("Visit_ID,Date,Day,Start_Time,End_Time,Duration_Min,");
        csv.append("Dealer_ID,Store_Name,City,Zone,Brand,Tier,");
        csv.append("ASM_ID,ASM_Name\n");

        List<DealerVisit> sortedVisits = solution.getDealerVisits().stream()
                .sorted(Comparator.comparing(
                        (DealerVisit dv) -> dv.getAssignedAsm().getAsmId())
                        .thenComparing(dv -> dv.getVisitDate() != null ? dv.getVisitDate().toString() : "")
                        .thenComparing(dv -> dv.getStartTime() != null ? dv.getStartTime().toString() : ""))
                .collect(Collectors.toList());

        for (DealerVisit dv : sortedVisits) {
            Dealer d = dv.getDealer();
            Asm a = dv.getAssignedAsm();
            csv.append(String.format("%s,%s,%s,%s,%s,%d,%s,%s,%s,%s,%s,%s,%s,%s\n",
                    dv.getVisitId(),
                    dv.getVisitDate() != null ? dv.getVisitDate() : "",
                    dv.getVisitDate() != null ? dv.getVisitDate().getDayOfWeek() : "",
                    dv.getStartTime() != null ? dv.getStartTime() : "",
                    dv.getEndTime() != null ? dv.getEndTime() : "",
                    dv.getDurationMin(),
                    d.getDealerId(),
                    escapeCsv(d.getStoreName()),
                    escapeCsv(d.getCity()),
                    d.getZone(),
                    d.getBrand(),
                    d.getTier(),
                    a.getAsmId(),
                    escapeCsv(a.getName())));
        }

        // === Section 2: CH Activities ===
        csv.append("\n=== CH ACTIVITIES ===\n");
        csv.append("Activity_ID,Date,Day,Activity_Type,CH_ID,CH_Name,Zone,Week,ASM_ID,Dealer_ID\n");

        List<ChActivity> sortedCh = solution.getChActivities().stream()
                .sorted(Comparator.comparing(
                        (ChActivity ca) -> ca.getClusterHead().getChId())
                        .thenComparing(ca -> ca.getActivityDate() != null ? ca.getActivityDate().toString() : ""))
                .collect(Collectors.toList());

        for (ChActivity ca : sortedCh) {
            ClusterHead ch = ca.getClusterHead();
            csv.append(String.format("%s,%s,%s,%s,%s,%s,%s,%d,%s,%s\n",
                    ca.getActivityId(),
                    ca.getActivityDate() != null ? ca.getActivityDate() : "",
                    ca.getActivityDate() != null ? ca.getActivityDate().getDayOfWeek() : "",
                    ca.getActivityType(),
                    ch.getChId(),
                    escapeCsv(ch.getName()),
                    ch.getZone(),
                    ca.getWeekNumber(),
                    ca.getAccompanyingAsm() != null ? ca.getAccompanyingAsm().getAsmId() : "",
                    ca.getTargetDealer() != null ? ca.getTargetDealer().getDealerId() : ""));
        }

        // === Section 3: ZD Activities ===
        csv.append("\n=== ZD ACTIVITIES ===\n");
        csv.append("Activity_ID,Date,Day,Activity_Type,ZD_ID,ZD_Name,Brand,Zone,Week,ASM_ID,CH_ID,Dealer_ID\n");

        List<ZdActivity> sortedZd = solution.getZdActivities().stream()
                .sorted(Comparator.comparing(
                        (ZdActivity za) -> za.getZonalDistributor().getZdId())
                        .thenComparing(za -> za.getActivityDate() != null ? za.getActivityDate().toString() : ""))
                .collect(Collectors.toList());

        for (ZdActivity za : sortedZd) {
            ZonalDistributor zd = za.getZonalDistributor();
            csv.append(String.format("%s,%s,%s,%s,%s,%s,%s,%s,%d,%s,%s,%s\n",
                    za.getActivityId(),
                    za.getActivityDate() != null ? za.getActivityDate() : "",
                    za.getActivityDate() != null ? za.getActivityDate().getDayOfWeek() : "",
                    za.getActivityType(),
                    zd.getZdId(),
                    escapeCsv(zd.getName()),
                    zd.getBrand(),
                    zd.getZone(),
                    za.getWeekNumber(),
                    za.getAccompanyingAsm() != null ? za.getAccompanyingAsm().getAsmId() : "",
                    za.getAccompanyingCh() != null ? za.getAccompanyingCh().getChId() : "",
                    za.getTargetDealer() != null ? za.getTargetDealer().getDealerId() : ""));
        }

        // === Section 4: RSM Activities ===
        csv.append("\n=== RSM ACTIVITIES ===\n");
        csv.append("Activity_ID,Date,Day,Activity_Type,RSM_ID,RSM_Name,Region,Zone,Week\n");

        List<RsmActivity> sortedRsm = solution.getRsmActivities().stream()
                .sorted(Comparator.comparing(
                        (RsmActivity ra) -> ra.getRsm().getRsmId())
                        .thenComparing(ra -> ra.getActivityDate() != null ? ra.getActivityDate().toString() : ""))
                .collect(Collectors.toList());

        for (RsmActivity ra : sortedRsm) {
            Rsm rsm = ra.getRsm();
            csv.append(String.format("%s,%s,%s,%s,%s,%s,%s,%s,%d\n",
                    ra.getActivityId(),
                    ra.getActivityDate() != null ? ra.getActivityDate() : "",
                    ra.getActivityDate() != null ? ra.getActivityDate().getDayOfWeek() : "",
                    ra.getActivityType(),
                    rsm.getRsmId(),
                    escapeCsv(rsm.getName()),
                    rsm.getRegion(),
                    rsm.getZone(),
                    ra.getWeekNumber()));
        }

        return Response.ok(csv.toString())
                .header("Content-Disposition", "attachment; filename=\"sales_schedule_apr2025.csv\"")
                .build();
    }

    private static String escapeCsv(String value) {
        if (value == null) return "";
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    private static void enrichHierarchyLinks(SalesSchedule solution) {
        if (solution == null) {
            return;
        }
        List<DealerVisit> dealerVisits = solution.getDealerVisits() != null
                ? solution.getDealerVisits() : List.of();
        List<ChActivity> chActivities = solution.getChActivities() != null
                ? solution.getChActivities() : List.of();
        List<ZdActivity> zdActivities = solution.getZdActivities() != null
                ? solution.getZdActivities() : List.of();
        List<RsmActivity> rsmActivities = solution.getRsmActivities() != null
                ? solution.getRsmActivities() : List.of();

        for (ChActivity activity : chActivities) {
            activity.setAccompanyingAsm(null);
            activity.setTargetDealer(null);
            activity.setWeekNumber(weekNumber(activity.getActivityDate()));
        }
        for (ZdActivity activity : zdActivities) {
            activity.setAccompanyingAsm(null);
            activity.setAccompanyingCh(null);
            activity.setTargetDealer(null);
            activity.setWeekNumber(weekNumber(activity.getActivityDate()));
        }
        for (RsmActivity activity : rsmActivities) {
            activity.setWeekNumber(weekNumber(activity.getActivityDate()));
        }

        Map<String, List<DealerVisit>> dealerVisitsByDateCh = new HashMap<>();
        for (DealerVisit dealerVisit : dealerVisits) {
            if (dealerVisit.getVisitDate() == null || dealerVisit.getDealer() == null) {
                continue;
            }
            String chId = dealerVisit.getDealer().getChId();
            if (chId == null || chId.isBlank()) {
                continue;
            }
            String key = key(dealerVisit.getVisitDate(), chId);
            dealerVisitsByDateCh.computeIfAbsent(key, k -> new ArrayList<>()).add(dealerVisit);
        }

        Map<String, List<ChActivity>> chDealerByDateCh = new HashMap<>();
        for (ChActivity activity : chActivities) {
            if (activity.getActivityType() != ChActivityType.DEALER_VISIT
                    || activity.getActivityDate() == null
                    || activity.getClusterHead() == null) {
                continue;
            }
            String key = key(activity.getActivityDate(), activity.getClusterHead().getChId());
            chDealerByDateCh.computeIfAbsent(key, k -> new ArrayList<>()).add(activity);

            DealerVisit matched = pickFirst(dealerVisitsByDateCh.get(key));
            if (matched != null) {
                activity.setAccompanyingAsm(matched.getAssignedAsm());
                activity.setTargetDealer(matched.getDealer());
            }
        }

        for (ZdActivity activity : zdActivities) {
            if (activity.getActivityType() != ZdActivityType.DEALER_VISIT
                    || activity.getActivityDate() == null
                    || activity.getZonalDistributor() == null) {
                continue;
            }
            String key = key(activity.getActivityDate(), activity.getZonalDistributor().getChId());
            ChActivity matchedChActivity = pickFirst(chDealerByDateCh.get(key));
            DealerVisit matchedDealerVisit = pickFirst(dealerVisitsByDateCh.get(key));
            if (matchedChActivity != null) {
                activity.setAccompanyingCh(matchedChActivity.getClusterHead());
            }
            if (matchedDealerVisit != null) {
                activity.setAccompanyingAsm(matchedDealerVisit.getAssignedAsm());
                activity.setTargetDealer(matchedDealerVisit.getDealer());
            }
        }
    }

    private static <T> T pickFirst(List<T> list) {
        return (list == null || list.isEmpty()) ? null : list.get(0);
    }

    private static String key(LocalDate date, String chId) {
        return date + "|" + (chId == null ? "" : chId);
    }

    private static int weekNumber(LocalDate date) {
        if (date == null) {
            return 0;
        }
        return ((date.getDayOfMonth() - 1) / 7) + 1;
    }

    // ========================================================================
    // CSV UPLOAD ENDPOINTS
    // ========================================================================

    /**
     * Upload a CSV file for a specific data type.
     * Supported types: dealer, asm, rsm, ch, zd
     * 
     * The CSV must follow the same semicolon-delimited format:
     * - Line 1: Title (any text)
     * - Line 2: Subtitle (any text)  
     * - Line 3: Column headers
     * - Line 4+: Data rows
     */
    @POST
    @Path("/upload/{csvType}")
    @Consumes(MediaType.APPLICATION_OCTET_STREAM)
    public Response uploadCsv(@PathParam("csvType") String csvType, InputStream body) {
        String type = csvType.toLowerCase();
        if (!List.of("dealer", "asm", "rsm", "ch", "zd").contains(type)) {
            return Response.status(Response.Status.BAD_REQUEST)
                    .entity(Map.of("error", "Invalid CSV type: " + csvType,
                            "validTypes", List.of("dealer", "asm", "rsm", "ch", "zd")))
                    .build();
        }
        try {
            byte[] data = body.readAllBytes();
            if (data.length == 0) {
                return Response.status(Response.Status.BAD_REQUEST)
                        .entity(Map.of("error", "Empty file uploaded"))
                        .build();
            }
            csvDataLoader.setUploadedCsv(type, data);
            return Response.ok(Map.of(
                    "status", "UPLOADED",
                    "csvType", type,
                    "sizeBytes", data.length,
                    "uploadStatus", csvDataLoader.getUploadStatus()
            )).build();
        } catch (Exception e) {
            LOG.error("Failed to read uploaded CSV", e);
            return Response.serverError()
                    .entity(Map.of("error", "Failed to read file: " + e.getMessage()))
                    .build();
        }
    }

    /**
     * Get which CSV types have been uploaded.
     */
    @GET
    @Path("/upload-status")
    public Response getUploadStatus() {
        return Response.ok(csvDataLoader.getUploadStatus()).build();
    }

    /**
     * Clear all uploaded CSVs (revert to bundled sample data).
     */
    @DELETE
    @Path("/upload/clear")
    public Response clearUploads() {
        csvDataLoader.clearUploadedCsvs();
        return Response.ok(Map.of(
                "status", "CLEARED",
                "message", "All uploaded CSVs cleared. Using bundled sample data.",
                "uploadStatus", csvDataLoader.getUploadStatus()
        )).build();
    }

    @jakarta.ws.rs.OPTIONS
    @Path("{path: .*}")
    public Response options() {
        return Response.ok().build();
    }
}
