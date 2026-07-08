package org.acme.employeescheduling.domain;

/**
 * Enum representing the different activity types a Zonal Distributor (ZD) can be assigned to.
 */
public enum ZdActivityType {

    /**
     * Weekly closing &amp; next week commitment planning.
     * Rule: Must be on Saturday.
     * Frequency: Once per week (every Saturday).
     */
    WEEKLY_CLOSING,

    /**
     * Dealer visit — ZD accompanies ASM and CH.
     * Rule: 2 days per month. Not on Saturday.
     */
    DEALER_VISIT
}
