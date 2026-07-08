package org.acme.employeescheduling.domain;

/**
 * Enum representing the different activity types a Cluster Head (CH) can be assigned to.
 * Each type has specific scheduling rules (day constraints, frequency, overlaps).
 */
public enum ChActivityType {

    /**
     * Weekly closing &amp; next week commitment planning.
     * Rule: Must be on Saturday. No overlap with ASM beats.
     * Frequency: Once per week (every Saturday).
     */
    WEEKLY_CLOSING,

    /**
     * Zonal Distributor review visits.
     * Rule: 1 day per week. No overlap with weekly planning or ASM beats.
     */
    ZD_VISIT,

    /**
     * Market share and network planning.
     * Rule: 1 day per month. No overlap with weekly planning, ASM beats, or ZD visits.
     */
    NETWORK_PLANNING,

    /**
     * Below-the-line marketing/promotion planning.
     * Rule: 1 day per month. No overlap with weekly planning, ASM beats, or ZD visits.
     */
    BTL_PLANNING,

    /**
     * Competition analysis.
     * Rule: 1 day per month. No overlap with weekly planning, ASM beats, ZD visits,
     * network planning, or BTL planning.
     */
    COMPETITION_ANALYSIS,

    /**
     * Dealer visit — CH accompanies an ASM on their beat visit.
     * Rule: 2 days per week. Not Saturday.
     * No overlap with ZD visit, network planning, BTL planning, or competition analysis.
     */
    DEALER_VISIT
}
