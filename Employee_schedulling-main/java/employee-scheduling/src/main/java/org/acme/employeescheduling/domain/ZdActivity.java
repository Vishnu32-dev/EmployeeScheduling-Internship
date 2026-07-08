package org.acme.employeescheduling.domain;

import java.time.LocalDate;
import java.util.Objects;

import ai.timefold.solver.core.api.domain.entity.PlanningEntity;
import ai.timefold.solver.core.api.domain.common.PlanningId;
import ai.timefold.solver.core.api.domain.variable.PlanningVariable;

/**
 * Planning Entity: Represents a scheduled activity for a Zonal Distributor (ZD).
 * <p>
 * The ZD and activity type are FIXED.
 * The solver decides WHICH DAY the activity happens on.
 * <p>
 * For DEALER_VISIT type, ZD accompanies ASM + CH.
 */
@PlanningEntity
public class ZdActivity {

    @PlanningId
    private String activityId;

    // === FIXED: Not changed by solver ===
    private ZonalDistributor zonalDistributor;
    private ZdActivityType activityType;

    // === PLANNING VARIABLE: Solver decides this ===
    @PlanningVariable(valueRangeProviderRefs = "dayRange")
    private LocalDate activityDate;

    // === For DEALER_VISIT type only ===
    private Asm accompanyingAsm;
    private ClusterHead accompanyingCh;
    private Dealer targetDealer;

    // === Week number for frequency constraints ===
    private int weekNumber;

    public ZdActivity() {
    }

    public ZdActivity(String activityId, ZonalDistributor zonalDistributor,
                      ZdActivityType activityType, int weekNumber) {
        this.activityId = activityId;
        this.zonalDistributor = zonalDistributor;
        this.activityType = activityType;
        this.weekNumber = weekNumber;
    }

    // === Getters and Setters ===

    public String getActivityId() { return activityId; }
    public void setActivityId(String activityId) { this.activityId = activityId; }

    public ZonalDistributor getZonalDistributor() { return zonalDistributor; }
    public void setZonalDistributor(ZonalDistributor zd) { this.zonalDistributor = zd; }

    public ZdActivityType getActivityType() { return activityType; }
    public void setActivityType(ZdActivityType activityType) { this.activityType = activityType; }

    public LocalDate getActivityDate() { return activityDate; }
    public void setActivityDate(LocalDate activityDate) { this.activityDate = activityDate; }

    public Asm getAccompanyingAsm() { return accompanyingAsm; }
    public void setAccompanyingAsm(Asm accompanyingAsm) { this.accompanyingAsm = accompanyingAsm; }

    public ClusterHead getAccompanyingCh() { return accompanyingCh; }
    public void setAccompanyingCh(ClusterHead ch) { this.accompanyingCh = ch; }

    public Dealer getTargetDealer() { return targetDealer; }
    public void setTargetDealer(Dealer targetDealer) { this.targetDealer = targetDealer; }

    public int getWeekNumber() { return weekNumber; }
    public void setWeekNumber(int weekNumber) { this.weekNumber = weekNumber; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ZdActivity za)) return false;
        return Objects.equals(activityId, za.activityId);
    }

    @Override
    public int hashCode() { return Objects.hash(activityId); }

    @Override
    public String toString() {
        return "ZdActivity{" + activityId + " " + activityType +
               " for " + (zonalDistributor != null ? zonalDistributor.getZdId() : "?") +
               " on " + activityDate + "}";
    }
}
