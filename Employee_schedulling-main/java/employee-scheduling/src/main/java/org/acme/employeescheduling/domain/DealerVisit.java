package org.acme.employeescheduling.domain;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Objects;

import ai.timefold.solver.core.api.domain.entity.PlanningEntity;
import ai.timefold.solver.core.api.domain.common.PlanningId;
import ai.timefold.solver.core.api.domain.variable.PlanningVariable;

/**
 * Planning Entity: Represents a visit that an ASM must make to a specific dealer.
 * <p>
 * The dealer and ASM assignment are FIXED (from the CSV data).
 * The solver decides WHEN the visit happens (visitDate + startTime).
 * <p>
 * The number of DealerVisit instances per dealer = dealer.visitsPlannedMonthly.
 */
@PlanningEntity
public class DealerVisit {

    @PlanningId
    private String visitId;

    // === FIXED: Not changed by solver ===
    private Dealer dealer;
    private Asm assignedAsm;
    private int durationMin;    // Copied from dealer.visitDurationMin

    // === PLANNING VARIABLES: Solver decides these ===
    @PlanningVariable(valueRangeProviderRefs = "dayRange")
    private LocalDate visitDate;

    @PlanningVariable(valueRangeProviderRefs = "startTimeRange")
    private LocalTime startTime;

    // No-arg constructor required by TimeFold
    public DealerVisit() {
    }

    public DealerVisit(String visitId, Dealer dealer, Asm assignedAsm) {
        this.visitId = visitId;
        this.dealer = dealer;
        this.assignedAsm = assignedAsm;
        this.durationMin = dealer.getVisitDurationMin();
    }

    /**
     * Returns the computed end time based on startTime + durationMin.
     * Returns null if startTime is not yet assigned.
     */
    public LocalTime getEndTime() {
        if (startTime == null) return null;
        return startTime.plusMinutes(durationMin);
    }

    // === Getters and Setters ===

    public String getVisitId() { return visitId; }
    public void setVisitId(String visitId) { this.visitId = visitId; }

    public Dealer getDealer() { return dealer; }
    public void setDealer(Dealer dealer) { this.dealer = dealer; }

    public Asm getAssignedAsm() { return assignedAsm; }
    public void setAssignedAsm(Asm assignedAsm) { this.assignedAsm = assignedAsm; }

    public int getDurationMin() { return durationMin; }
    public void setDurationMin(int durationMin) { this.durationMin = durationMin; }

    public LocalDate getVisitDate() { return visitDate; }
    public void setVisitDate(LocalDate visitDate) { this.visitDate = visitDate; }

    public LocalTime getStartTime() { return startTime; }
    public void setStartTime(LocalTime startTime) { this.startTime = startTime; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof DealerVisit dv)) return false;
        return Objects.equals(visitId, dv.visitId);
    }

    @Override
    public int hashCode() { return Objects.hash(visitId); }

    @Override
    public String toString() {
        return "DealerVisit{" + visitId + " " + 
               (dealer != null ? dealer.getDealerId() : "?") + " by " +
               (assignedAsm != null ? assignedAsm.getAsmId() : "?") + " on " +
               visitDate + " @ " + startTime + "}";
    }
}
