package org.acme.employeescheduling.domain;

import java.util.Objects;

/**
 * Represents a Regional Sales Manager (RSM).
 * RSMs sit between ASMs and Cluster Heads in the hierarchy.
 * Now also a scheduling target with their own activities.
 */
public class Rsm {

    private String rsmId;
    private String name;
    private String region;
    private String zone;
    private String chId;
    private String mobile;
    private String email;

    // Activity planning fields from CSV
    private int beatVisitDaysPlanned;
    private int zdReviewDays;
    private int troubleshootDays;
    private int dealerMiniMeetDays;
    private boolean networkPlanningDay;
    private boolean marketDevBtlDay;

    public Rsm() {
    }

    // === Getters and Setters ===

    public String getRsmId() { return rsmId; }
    public void setRsmId(String rsmId) { this.rsmId = rsmId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getRegion() { return region; }
    public void setRegion(String region) { this.region = region; }

    public String getZone() { return zone; }
    public void setZone(String zone) { this.zone = zone; }

    public String getChId() { return chId; }
    public void setChId(String chId) { this.chId = chId; }

    public String getMobile() { return mobile; }
    public void setMobile(String mobile) { this.mobile = mobile; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public int getBeatVisitDaysPlanned() { return beatVisitDaysPlanned; }
    public void setBeatVisitDaysPlanned(int beatVisitDaysPlanned) { this.beatVisitDaysPlanned = beatVisitDaysPlanned; }

    public int getZdReviewDays() { return zdReviewDays; }
    public void setZdReviewDays(int zdReviewDays) { this.zdReviewDays = zdReviewDays; }

    public int getTroubleshootDays() { return troubleshootDays; }
    public void setTroubleshootDays(int troubleshootDays) { this.troubleshootDays = troubleshootDays; }

    public int getDealerMiniMeetDays() { return dealerMiniMeetDays; }
    public void setDealerMiniMeetDays(int dealerMiniMeetDays) { this.dealerMiniMeetDays = dealerMiniMeetDays; }

    public boolean isNetworkPlanningDay() { return networkPlanningDay; }
    public void setNetworkPlanningDay(boolean networkPlanningDay) { this.networkPlanningDay = networkPlanningDay; }

    public boolean isMarketDevBtlDay() { return marketDevBtlDay; }
    public void setMarketDevBtlDay(boolean marketDevBtlDay) { this.marketDevBtlDay = marketDevBtlDay; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Rsm rsm)) return false;
        return Objects.equals(rsmId, rsm.rsmId);
    }

    @Override
    public int hashCode() { return Objects.hash(rsmId); }

    @Override
    public String toString() {
        return "Rsm{" + rsmId + " (" + name + ") - " + region + "}";
    }
}
