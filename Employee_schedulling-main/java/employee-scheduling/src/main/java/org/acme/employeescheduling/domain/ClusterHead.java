package org.acme.employeescheduling.domain;

import java.util.Objects;

/**
 * Represents a Cluster Head (CH) — the top of the field sales hierarchy.
 * CHs ARE scheduled by the solver via ChActivity planning entities.
 * They have 6 activity types with complex non-overlap constraints.
 */
public class ClusterHead {

    private String chId;
    private String name;
    private String zone;
    private String mobile;
    private String email;

    // Capacity from CSV
    private int beatDaysPlanned;
    private int zdReviewDays;
    private boolean networkPlanningDay;
    private boolean competitionAnalysisDay;
    private boolean btlPlanningDay;
    private int weeklyCommitmentDays;

    // Metrics
    private long totalClusterTargetInr;
    private long totalClusterAchievedInr;

    public ClusterHead() {
    }

    public ClusterHead(String chId, String name, String zone) {
        this.chId = chId;
        this.name = name;
        this.zone = zone;
    }

    public String getChId() { return chId; }
    public void setChId(String chId) { this.chId = chId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getZone() { return zone; }
    public void setZone(String zone) { this.zone = zone; }

    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public int getBeatDaysPlanned() { return beatDaysPlanned; }
    public void setBeatDaysPlanned(int v) { this.beatDaysPlanned = v; }

    public int getZdReviewDays() { return zdReviewDays; }
    public void setZdReviewDays(int v) { this.zdReviewDays = v; }

    public boolean isNetworkPlanningDay() { return networkPlanningDay; }
    public void setNetworkPlanningDay(boolean v) { this.networkPlanningDay = v; }

    public boolean isCompetitionAnalysisDay() { return competitionAnalysisDay; }
    public void setCompetitionAnalysisDay(boolean v) { this.competitionAnalysisDay = v; }

    public boolean isBtlPlanningDay() { return btlPlanningDay; }
    public void setBtlPlanningDay(boolean v) { this.btlPlanningDay = v; }

    public int getWeeklyCommitmentDays() { return weeklyCommitmentDays; }
    public void setWeeklyCommitmentDays(int v) { this.weeklyCommitmentDays = v; }

    public long getTotalClusterTargetInr() { return totalClusterTargetInr; }
    public void setTotalClusterTargetInr(long v) { this.totalClusterTargetInr = v; }

    public long getTotalClusterAchievedInr() { return totalClusterAchievedInr; }
    public void setTotalClusterAchievedInr(long v) { this.totalClusterAchievedInr = v; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ClusterHead ch)) return false;
        return Objects.equals(chId, ch.chId);
    }

    @Override
    public int hashCode() { return Objects.hash(chId); }

    @Override
    public String toString() {
        return "ClusterHead{" + chId + " (" + name + ") - " + zone + "}";
    }
}
