package org.acme.employeescheduling.domain;

import java.time.LocalDate;
import java.util.Objects;

import ai.timefold.solver.core.api.domain.entity.PlanningEntity;
import ai.timefold.solver.core.api.domain.common.PlanningId;
import ai.timefold.solver.core.api.domain.variable.PlanningVariable;

/**
 * Planning Entity: Represents a scheduled activity for a Cluster Head (CH).
 * <p>
 * The CH and activity type are FIXED.
 * The solver decides WHICH DAY the activity happens on.
 * <p>
 * For DEALER_VISIT type, the accompanying ASM and target dealer are also tracked.
 */
@PlanningEntity
public class ChActivity {

    @PlanningId
    private String activityId;

    // === FIXED: Not changed by solver ===
    private ClusterHead clusterHead;
    private ChActivityType activityType;

    // === PLANNING VARIABLE: Solver decides this ===
    @PlanningVariable(valueRangeProviderRefs = "dayRange")
    private LocalDate activityDate;

    // === For DEALER_VISIT type only (optional) ===
    private Asm accompanyingAsm;
    private Dealer targetDealer;

    // === Week number (1-based) for frequency constraints ===
    private int weekNumber;

    public ChActivity() {
    }

    public ChActivity(String activityId, ClusterHead clusterHead, 
                      ChActivityType activityType, int weekNumber) {
        this.activityId = activityId;
        this.clusterHead = clusterHead;
        this.activityType = activityType;
        this.weekNumber = weekNumber;
    }

    // === Getters and Setters ===

    public String getActivityId() { return activityId; }
    public void setActivityId(String activityId) { this.activityId = activityId; }

    public ClusterHead getClusterHead() { return clusterHead; }
    public void setClusterHead(ClusterHead clusterHead) { this.clusterHead = clusterHead; }

    public ChActivityType getActivityType() { return activityType; }
    public void setActivityType(ChActivityType activityType) { this.activityType = activityType; }

    public LocalDate getActivityDate() { return activityDate; }
    public void setActivityDate(LocalDate activityDate) { this.activityDate = activityDate; }

    public Asm getAccompanyingAsm() { return accompanyingAsm; }
    public void setAccompanyingAsm(Asm accompanyingAsm) { this.accompanyingAsm = accompanyingAsm; }

    public Dealer getTargetDealer() { return targetDealer; }
    public void setTargetDealer(Dealer targetDealer) { this.targetDealer = targetDealer; }

    public int getWeekNumber() { return weekNumber; }
    public void setWeekNumber(int weekNumber) { this.weekNumber = weekNumber; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ChActivity ca)) return false;
        return Objects.equals(activityId, ca.activityId);
    }

    @Override
    public int hashCode() { return Objects.hash(activityId); }

    @Override
    public String toString() {
        return "ChActivity{" + activityId + " " + activityType + 
               " for " + (clusterHead != null ? clusterHead.getChId() : "?") +
               " on " + activityDate + "}";
    }
}
