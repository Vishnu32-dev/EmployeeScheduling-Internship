package org.acme.employeescheduling.domain;

import java.time.LocalDate;
import java.util.Objects;

import ai.timefold.solver.core.api.domain.entity.PlanningEntity;
import ai.timefold.solver.core.api.domain.common.PlanningId;
import ai.timefold.solver.core.api.domain.variable.PlanningVariable;

/**
 * Planning Entity: Represents a scheduled activity for a Regional Sales Manager (RSM).
 * <p>
 * The RSM and activity type are FIXED.
 * The solver decides WHICH DAY the activity happens on.
 */
@PlanningEntity
public class RsmActivity {

    @PlanningId
    private String activityId;

    // === FIXED: Not changed by solver ===
    private Rsm rsm;
    private RsmActivityType activityType;

    // === PLANNING VARIABLE: Solver decides this ===
    @PlanningVariable(valueRangeProviderRefs = "dayRange")
    private LocalDate activityDate;

    // === Week number (1-based) for frequency constraints ===
    private int weekNumber;

    public RsmActivity() {
    }

    public RsmActivity(String activityId, Rsm rsm,
                       RsmActivityType activityType, int weekNumber) {
        this.activityId = activityId;
        this.rsm = rsm;
        this.activityType = activityType;
        this.weekNumber = weekNumber;
    }

    // === Getters and Setters ===

    public String getActivityId() { return activityId; }
    public void setActivityId(String activityId) { this.activityId = activityId; }

    public Rsm getRsm() { return rsm; }
    public void setRsm(Rsm rsm) { this.rsm = rsm; }

    public RsmActivityType getActivityType() { return activityType; }
    public void setActivityType(RsmActivityType activityType) { this.activityType = activityType; }

    public LocalDate getActivityDate() { return activityDate; }
    public void setActivityDate(LocalDate activityDate) { this.activityDate = activityDate; }

    public int getWeekNumber() { return weekNumber; }
    public void setWeekNumber(int weekNumber) { this.weekNumber = weekNumber; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RsmActivity ra)) return false;
        return Objects.equals(activityId, ra.activityId);
    }

    @Override
    public int hashCode() { return Objects.hash(activityId); }

    @Override
    public String toString() {
        return "RsmActivity{" + activityId + " " + activityType +
               " for " + (rsm != null ? rsm.getRsmId() : "?") +
               " on " + activityDate + "}";
    }
}
