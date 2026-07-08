package org.acme.employeescheduling.domain;

/**
 * Enum representing RSM (Regional Sales Manager) activity types.
 * Each type maps to a scheduling branch with specific constraints.
 */
public enum RsmActivityType {

    /**
     * Branch 1: Troubleshooting, market hygiene checks, and dealer mini-meets.
     * Rule: 1 day per week. No dealer visit that day. Not Saturday.
     */
    TROUBLESHOOTING,

    /**
     * Branch 2: Weekly closing & next week commitment.
     * Rule: 1 day per week. Saturday. No overlap with ASM beats.
     */
    WEEKLY_CLOSING,

    /**
     * Branch 3: ZD Visits.
     * Rule: 1 day per week. Not Saturday. No overlap with ASM beats.
     */
    ZD_VISIT,

    /**
     * Branch 4: Network planning and execution plan.
     * Rule: 1 day per month. Not Saturday. No ZD visit same day.
     */
    NETWORK_PLANNING,

    /**
     * Branch 5: BTL Planning and scheduling.
     * Rule: 1 day per month. Not Saturday. No ZD visit same day.
     */
    BTL_PLANNING,

    /**
     * Branch 7: Dealer Visit (RSM with ASM).
     * Rule: 2 days per week. Not Saturday. No ZD visit, troubleshooting,
     * network planning, or BTL planning on the same day.
     */
    DEALER_VISIT
}
