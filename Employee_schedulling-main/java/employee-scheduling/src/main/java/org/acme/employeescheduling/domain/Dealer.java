package org.acme.employeescheduling.domain;

import java.time.DayOfWeek;
import java.util.Objects;

/**
 * Represents a Dealer (store) in the sales hierarchy.
 * Dealers are problem facts — they are not moved by the solver.
 * Each dealer has a fixed ASM assignment, location, visit requirements, and constraints.
 */
public class Dealer {

    // === CORE: Identity & Structure ===
    private String dealerId;
    private double latitude;
    private double longitude;
    private int visitDurationMin;       // 60 or 90 minutes
    private int visitsPlannedMonthly;   // 2, 3, or 4 visits per month

    // === CONSTRAINT: Used by solver rules ===
    private String zone;                // North, South, East, West
    private String brand;               // Sleepwell, Kurlon, Both
    private String tier;                // T1, T2, T3
    private DayOfWeek weeklyOff;        // Day the dealer is closed
    private boolean hasDraftOrder;      // Draft_Order_2Days_Before
    private boolean hasMopViolation;    // MOP_Violation_This_Month
    private String exclusivityStatus;   // Exclusive or Multi-Brand
    private String areaType;            // Urban, Semi-Urban, Rural

    // === METRIC: For soft-score weighting ===
    private long monthlyTargetInr;      // Monthly_Target_INR

    // === HIERARCHY: Foreign keys ===
    private String asmId;
    private String rsmId;
    private String chId;

    // === REFERENCE: Display only ===
    private String storeName;
    private String ownerName;
    private String city;
    private String state;

    public Dealer() {
    }

    public Dealer(String dealerId, double latitude, double longitude, int visitDurationMin,
                  int visitsPlannedMonthly, String zone, String brand, String tier,
                  DayOfWeek weeklyOff, String asmId, String rsmId, String chId) {
        this.dealerId = dealerId;
        this.latitude = latitude;
        this.longitude = longitude;
        this.visitDurationMin = visitDurationMin;
        this.visitsPlannedMonthly = visitsPlannedMonthly;
        this.zone = zone;
        this.brand = brand;
        this.tier = tier;
        this.weeklyOff = weeklyOff;
        this.asmId = asmId;
        this.rsmId = rsmId;
        this.chId = chId;
    }

    // === Getters and Setters ===

    public String getDealerId() {
        return dealerId;
    }

    public void setDealerId(String dealerId) {
        this.dealerId = dealerId;
    }

    public double getLatitude() {
        return latitude;
    }

    public void setLatitude(double latitude) {
        this.latitude = latitude;
    }

    public double getLongitude() {
        return longitude;
    }

    public void setLongitude(double longitude) {
        this.longitude = longitude;
    }

    public int getVisitDurationMin() {
        return visitDurationMin;
    }

    public void setVisitDurationMin(int visitDurationMin) {
        this.visitDurationMin = visitDurationMin;
    }

    public int getVisitsPlannedMonthly() {
        return visitsPlannedMonthly;
    }

    public void setVisitsPlannedMonthly(int visitsPlannedMonthly) {
        this.visitsPlannedMonthly = visitsPlannedMonthly;
    }

    public String getZone() {
        return zone;
    }

    public void setZone(String zone) {
        this.zone = zone;
    }

    public String getBrand() {
        return brand;
    }

    public void setBrand(String brand) {
        this.brand = brand;
    }

    public String getTier() {
        return tier;
    }

    public void setTier(String tier) {
        this.tier = tier;
    }

    public DayOfWeek getWeeklyOff() {
        return weeklyOff;
    }

    public void setWeeklyOff(DayOfWeek weeklyOff) {
        this.weeklyOff = weeklyOff;
    }

    public boolean isHasDraftOrder() {
        return hasDraftOrder;
    }

    public void setHasDraftOrder(boolean hasDraftOrder) {
        this.hasDraftOrder = hasDraftOrder;
    }

    public boolean isHasMopViolation() {
        return hasMopViolation;
    }

    public void setHasMopViolation(boolean hasMopViolation) {
        this.hasMopViolation = hasMopViolation;
    }

    public String getExclusivityStatus() {
        return exclusivityStatus;
    }

    public void setExclusivityStatus(String exclusivityStatus) {
        this.exclusivityStatus = exclusivityStatus;
    }

    public String getAreaType() {
        return areaType;
    }

    public void setAreaType(String areaType) {
        this.areaType = areaType;
    }

    public long getMonthlyTargetInr() {
        return monthlyTargetInr;
    }

    public void setMonthlyTargetInr(long monthlyTargetInr) {
        this.monthlyTargetInr = monthlyTargetInr;
    }

    public String getAsmId() {
        return asmId;
    }

    public void setAsmId(String asmId) {
        this.asmId = asmId;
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

    public String getStoreName() {
        return storeName;
    }

    public void setStoreName(String storeName) {
        this.storeName = storeName;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public void setOwnerName(String ownerName) {
        this.ownerName = ownerName;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Dealer dealer)) return false;
        return Objects.equals(dealerId, dealer.dealerId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(dealerId);
    }

    @Override
    public String toString() {
        return "Dealer{" + dealerId + " (" + storeName + ") @ " + city + "}";
    }
}
