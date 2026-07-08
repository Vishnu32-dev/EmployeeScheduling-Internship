package org.acme.employeescheduling.domain;

import java.time.DayOfWeek;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Represents an Area Sales Manager (ASM) — the primary field resource.
 * ASMs are problem facts — they are assigned to DealerVisits by the solver.
 * Each ASM has a fixed territory (zone/region), travel limits, and availability constraints.
 * <p>
 * Home coordinates are computed as the centroid of their assigned dealers' lat/lon.
 */
public class Asm {

    // === CORE: Identity ===
    private String asmId;
    private String name;

    // === CORE: Location (computed as centroid of assigned dealers) ===
    private double homeLatitude;
    private double homeLongitude;
    private String homeCity;

    // === CONSTRAINT: Used by solver rules ===
    private String zone;            // North, South, East, West
    private String region;          // Sub-zone (e.g., NCR, Meerut, Punjab)
    private DayOfWeek weeklyOff;    // Day off — no visits allowed
    private int travelLimitKm;      // Max daily travel: 30 or 60 km
    private int beatDaysPlanned;    // Total working days in the month (e.g., 20)
    private int closingDays;        // Days reserved for closing (unavailable for beat visits)

    // === HIERARCHY: Foreign keys ===
    private String rsmId;
    private String chId;

    // === DERIVED: Set of dealers assigned to this ASM ===
    private Set<String> assignedDealerIds = new HashSet<>();

    public Asm() {
    }

    public Asm(String asmId, String name, String zone, String region, String homeCity,
               DayOfWeek weeklyOff, int travelLimitKm, int beatDaysPlanned, int closingDays,
               String rsmId, String chId) {
        this.asmId = asmId;
        this.name = name;
        this.zone = zone;
        this.region = region;
        this.homeCity = homeCity;
        this.weeklyOff = weeklyOff;
        this.travelLimitKm = travelLimitKm;
        this.beatDaysPlanned = beatDaysPlanned;
        this.closingDays = closingDays;
        this.rsmId = rsmId;
        this.chId = chId;
    }

    /**
     * Returns the number of available working days for beat visits.
     * This is beatDaysPlanned minus closingDays.
     */
    public int getAvailableBeatDays() {
        return beatDaysPlanned - closingDays;
    }

    // === Getters and Setters ===

    public String getAsmId() {
        return asmId;
    }

    public void setAsmId(String asmId) {
        this.asmId = asmId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public double getHomeLatitude() {
        return homeLatitude;
    }

    public void setHomeLatitude(double homeLatitude) {
        this.homeLatitude = homeLatitude;
    }

    public double getHomeLongitude() {
        return homeLongitude;
    }

    public void setHomeLongitude(double homeLongitude) {
        this.homeLongitude = homeLongitude;
    }

    public String getHomeCity() {
        return homeCity;
    }

    public void setHomeCity(String homeCity) {
        this.homeCity = homeCity;
    }

    public String getZone() {
        return zone;
    }

    public void setZone(String zone) {
        this.zone = zone;
    }

    public String getRegion() {
        return region;
    }

    public void setRegion(String region) {
        this.region = region;
    }

    public DayOfWeek getWeeklyOff() {
        return weeklyOff;
    }

    public void setWeeklyOff(DayOfWeek weeklyOff) {
        this.weeklyOff = weeklyOff;
    }

    public int getTravelLimitKm() {
        return travelLimitKm;
    }

    public void setTravelLimitKm(int travelLimitKm) {
        this.travelLimitKm = travelLimitKm;
    }

    public int getBeatDaysPlanned() {
        return beatDaysPlanned;
    }

    public void setBeatDaysPlanned(int beatDaysPlanned) {
        this.beatDaysPlanned = beatDaysPlanned;
    }

    public int getClosingDays() {
        return closingDays;
    }

    public void setClosingDays(int closingDays) {
        this.closingDays = closingDays;
    }

    public String getRsmId() {
        return rsmId;
    }

    public void setRsmId(String rsmId) {
        this.rsmId = rsmId;
    }

    public String getChId() {
        return chId;
    }

    public void setChId(String chId) {
        this.chId = chId;
    }

    public Set<String> getAssignedDealerIds() {
        return assignedDealerIds;
    }

    public void setAssignedDealerIds(Set<String> assignedDealerIds) {
        this.assignedDealerIds = assignedDealerIds;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Asm asm)) return false;
        return Objects.equals(asmId, asm.asmId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(asmId);
    }

    @Override
    public String toString() {
        return "Asm{" + asmId + " (" + name + ") @ " + homeCity + "}";
    }
}
