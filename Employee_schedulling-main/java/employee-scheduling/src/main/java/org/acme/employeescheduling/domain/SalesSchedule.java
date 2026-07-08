package org.acme.employeescheduling.domain;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import ai.timefold.solver.core.api.domain.solution.PlanningEntityCollectionProperty;
import ai.timefold.solver.core.api.domain.solution.PlanningScore;
import ai.timefold.solver.core.api.domain.solution.PlanningSolution;
import ai.timefold.solver.core.api.domain.solution.ProblemFactCollectionProperty;
import ai.timefold.solver.core.api.domain.valuerange.ValueRangeProvider;
import ai.timefold.solver.core.api.score.HardSoftBigDecimalScore;
import ai.timefold.solver.core.api.solver.SolverStatus;

/**
 * Planning Solution: The root object that contains all problem facts
 * and planning entities for the sales force scheduling problem.
 * <p>
 * The solver optimizes the assignment of dates and times to:
 * - DealerVisit entities (ASM beat visits)
 * - ChActivity entities (Cluster Head activities)
 * - ZdActivity entities (Zonal Distributor activities)
 */
@PlanningSolution
public class SalesSchedule {

    // === Value Ranges (what the solver can assign) ===

    @ValueRangeProvider(id = "dayRange")
    @ProblemFactCollectionProperty
    private List<LocalDate> availableDays;

    @ValueRangeProvider(id = "startTimeRange")
    @ProblemFactCollectionProperty
    private List<LocalTime> availableStartTimes;

    // === Problem Facts (fixed data, not moved by solver) ===

    @ProblemFactCollectionProperty
    private List<Asm> asmList;

    @ProblemFactCollectionProperty
    private List<Dealer> dealers;

    @ProblemFactCollectionProperty
    private List<ClusterHead> clusterHeads;

    @ProblemFactCollectionProperty
    private List<ZonalDistributor> zonalDistributors;

    @ProblemFactCollectionProperty
    private List<Rsm> rsmList;

    // === Planning Entities (solver assigns their variables) ===

    @PlanningEntityCollectionProperty
    private List<DealerVisit> dealerVisits;

    @PlanningEntityCollectionProperty
    private List<ChActivity> chActivities;

    @PlanningEntityCollectionProperty
    private List<ZdActivity> zdActivities;

    @PlanningEntityCollectionProperty
    private List<RsmActivity> rsmActivities;

    // === Score ===

    @PlanningScore
    private HardSoftBigDecimalScore score;

    private SolverStatus solverStatus;

    // No-arg constructor required by TimeFold
    public SalesSchedule() {
    }

    public SalesSchedule(List<LocalDate> availableDays, List<LocalTime> availableStartTimes,
                         List<Asm> asmList, List<Dealer> dealers,
                         List<ClusterHead> clusterHeads, List<ZonalDistributor> zonalDistributors,
                         List<Rsm> rsmList,
                         List<DealerVisit> dealerVisits, List<ChActivity> chActivities,
                         List<ZdActivity> zdActivities, List<RsmActivity> rsmActivities) {
        this.availableDays = availableDays;
        this.availableStartTimes = availableStartTimes;
        this.asmList = asmList;
        this.dealers = dealers;
        this.clusterHeads = clusterHeads;
        this.zonalDistributors = zonalDistributors;
        this.rsmList = rsmList;
        this.dealerVisits = dealerVisits;
        this.chActivities = chActivities;
        this.zdActivities = zdActivities;
        this.rsmActivities = rsmActivities;
    }

    // === Getters and Setters ===

    public List<LocalDate> getAvailableDays() { return availableDays; }
    public void setAvailableDays(List<LocalDate> availableDays) { this.availableDays = availableDays; }

    public List<LocalTime> getAvailableStartTimes() { return availableStartTimes; }
    public void setAvailableStartTimes(List<LocalTime> times) { this.availableStartTimes = times; }

    public List<Asm> getAsmList() { return asmList; }
    public void setAsmList(List<Asm> asmList) { this.asmList = asmList; }

    public List<Dealer> getDealers() { return dealers; }
    public void setDealers(List<Dealer> dealers) { this.dealers = dealers; }

    public List<ClusterHead> getClusterHeads() { return clusterHeads; }
    public void setClusterHeads(List<ClusterHead> ch) { this.clusterHeads = ch; }

    public List<ZonalDistributor> getZonalDistributors() { return zonalDistributors; }
    public void setZonalDistributors(List<ZonalDistributor> zd) { this.zonalDistributors = zd; }

    public List<Rsm> getRsmList() { return rsmList; }
    public void setRsmList(List<Rsm> rsmList) { this.rsmList = rsmList; }

    public List<DealerVisit> getDealerVisits() { return dealerVisits; }
    public void setDealerVisits(List<DealerVisit> dv) { this.dealerVisits = dv; }

    public List<ChActivity> getChActivities() { return chActivities; }
    public void setChActivities(List<ChActivity> ca) { this.chActivities = ca; }

    public List<ZdActivity> getZdActivities() { return zdActivities; }
    public void setZdActivities(List<ZdActivity> za) { this.zdActivities = za; }

    public List<RsmActivity> getRsmActivities() { return rsmActivities; }
    public void setRsmActivities(List<RsmActivity> ra) { this.rsmActivities = ra; }

    public HardSoftBigDecimalScore getScore() { return score; }
    public void setScore(HardSoftBigDecimalScore score) { this.score = score; }

    public SolverStatus getSolverStatus() { return solverStatus; }
    public void setSolverStatus(SolverStatus solverStatus) { this.solverStatus = solverStatus; }
}
