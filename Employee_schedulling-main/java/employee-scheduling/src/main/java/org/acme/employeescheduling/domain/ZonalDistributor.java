package org.acme.employeescheduling.domain;

import java.util.Objects;

/**
 * Represents a Zonal Distributor (ZD) — supply chain partner.
 * ZDs ARE scheduled by the solver via ZdActivity planning entities.
 * They have 2 activity types: Weekly Closing (Saturday) and Dealer Visit (2/month).
 */
public class ZonalDistributor {

    private String zdId;
    private String name;
    private String brand;       // Sleepwell or Kurlon
    private String zone;
    private String chId;
    private String mainCity;
    private double latitude;
    private double longitude;

    // Capacity
    private int dealerVisitsPlanned;   // 2 per month from spec

    // Metrics
    private long monthlyTargetInr;
    private long monthlyAchievedInr;

    public ZonalDistributor() {
    }

    public ZonalDistributor(String zdId, String name, String brand, String zone, String chId) {
        this.zdId = zdId;
        this.name = name;
        this.brand = brand;
        this.zone = zone;
        this.chId = chId;
        this.dealerVisitsPlanned = 2;
    }

    public String getZdId() { return zdId; }
    public void setZdId(String zdId) { this.zdId = zdId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getBrand() { return brand; }
    public void setBrand(String brand) { this.brand = brand; }

    public String getZone() { return zone; }
    public void setZone(String zone) { this.zone = zone; }

    public String getChId() { return chId; }
    public void setChId(String chId) { this.chId = chId; }

    public String getMainCity() { return mainCity; }
    public void setMainCity(String mainCity) { this.mainCity = mainCity; }

    public double getLatitude() { return latitude; }
    public void setLatitude(double latitude) { this.latitude = latitude; }

    public double getLongitude() { return longitude; }
    public void setLongitude(double longitude) { this.longitude = longitude; }

    public int getDealerVisitsPlanned() { return dealerVisitsPlanned; }
    public void setDealerVisitsPlanned(int dealerVisitsPlanned) { this.dealerVisitsPlanned = dealerVisitsPlanned; }

    public long getMonthlyTargetInr() { return monthlyTargetInr; }
    public void setMonthlyTargetInr(long monthlyTargetInr) { this.monthlyTargetInr = monthlyTargetInr; }

    public long getMonthlyAchievedInr() { return monthlyAchievedInr; }
    public void setMonthlyAchievedInr(long monthlyAchievedInr) { this.monthlyAchievedInr = monthlyAchievedInr; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ZonalDistributor zd)) return false;
        return Objects.equals(zdId, zd.zdId);
    }

    @Override
    public int hashCode() { return Objects.hash(zdId); }

    @Override
    public String toString() { return "ZD{" + zdId + " (" + name + ") - " + brand + "}"; }
}
