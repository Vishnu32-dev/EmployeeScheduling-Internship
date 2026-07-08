package org.acme.employeescheduling.solver;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;

import ai.timefold.solver.core.api.score.HardSoftBigDecimalScore;
import ai.timefold.solver.core.api.score.stream.Constraint;
import ai.timefold.solver.core.api.score.stream.ConstraintCollectors;
import ai.timefold.solver.core.api.score.stream.ConstraintFactory;
import ai.timefold.solver.core.api.score.stream.ConstraintProvider;

import static ai.timefold.solver.core.api.score.stream.Joiners.equal;

import org.acme.employeescheduling.domain.*;

/**
 * Constraint provider for the Sales Force Scheduling problem.
 * <p>
 * Hard constraints prevent invalid schedules.
 * Soft constraints optimize for efficiency and business priorities.
 */
public class SalesSchedulingConstraintProvider implements ConstraintProvider {

    @Override
    public Constraint[] defineConstraints(ConstraintFactory cf) {
        return new Constraint[] {
                // ===== HARD CONSTRAINTS: DealerVisit =====
                asmWeeklyOff(cf),                    // H1
                dealerWeeklyOff(cf),                 // H2
                noOverlappingVisits(cf),             // H3
                maxVisitsPerAsmPerDay(cf),           // H4
                noVisitsOnSunday(cf),                // H5
                noDealerVisitsOnSaturday(cf),        // H5b
                noSameDayDealerVisits(cf),           // H16 (promoted from S1)

                // ===== HARD CONSTRAINTS: ChActivity =====
                chWeeklyClosingOnSaturday(cf),       // H6
                chDealerVisitNotSaturday(cf),        // H7
                chNoTwoActivitiesSameDay(cf),        // H8
                chZdVisitNotSaturday(cf),            // H9
                chNetworkPlanNotSaturday(cf),        // H10
                chBtlNotSaturday(cf),                // H11
                chCompetitionNotSaturday(cf),        // H12
                chDealerVisitsMaxSixPerMonth(cf),    // H17
                chZdVisitOncePerWeek(cf),            // H18 (promoted from S8)
                chDealerVisitAlignedWithAsmVisit(cf), // H29

                // ===== HARD CONSTRAINTS: ZdActivity =====
                zdWeeklyClosingOnSaturday(cf),       // H13
                zdDealerVisitNotSaturday(cf),        // H14
                zdNoTwoActivitiesSameDay(cf),        // H15
                zdDealerVisitTwicePerMonth(cf),      // H19 (promoted from S9)
                zdDealerVisitAlignedWithChAsmVisit(cf), // H30

                // ===== HARD CONSTRAINTS: RsmActivity =====
                rsmWeeklyClosingOnSaturday(cf),      // H20
                rsmNoTwoActivitiesSameDay(cf),       // H21
                rsmDealerVisitNotSaturday(cf),       // H22
                rsmZdVisitNotSaturday(cf),           // H23
                rsmNetworkPlanNotSaturday(cf),       // H24
                rsmBtlNotSaturday(cf),               // H25
                rsmTroubleshootNotSaturday(cf),      // H26
                rsmDealerVisitTwicePerWeek(cf),      // H27
                rsmZdVisitOncePerWeek(cf),           // H28

                // ===== SOFT CONSTRAINTS =====
                spreadVisitsAcrossWeeks(cf),         // S1
                draftOrderPriority(cf),              // S2
                mopViolationUrgency(cf),             // S3
                highTargetWeight(cf),                // S4
                balanceAsmWorkload(cf),              // S5
                minimizeTravelDistance(cf),           // S6
                preferNearbyDealersSameDay(cf),      // S7
                chDealerVisitMinOnePerWeek(cf),      // S8
                chDealerVisitMaxTwoPerWeek(cf),      // S9
        };
    }

    // ========================================================================
    // HARD CONSTRAINTS â€” DealerVisit
    // ========================================================================

    /** H1: ASM should not visit dealers on their weekly off day. */
    Constraint asmWeeklyOff(ConstraintFactory cf) {
        return cf.forEach(DealerVisit.class)
                .filter(dv -> dv.getVisitDate() != null
                        && dv.getAssignedAsm().getWeeklyOff() != null
                        && dv.getVisitDate().getDayOfWeek() == dv.getAssignedAsm().getWeeklyOff())
                .penalize(HardSoftBigDecimalScore.ONE_HARD)
                .asConstraint("ASM weekly off violated");
    }

    /** H2: Dealers should not be visited on their weekly off day. */
    Constraint dealerWeeklyOff(ConstraintFactory cf) {
        return cf.forEach(DealerVisit.class)
                .filter(dv -> dv.getVisitDate() != null
                        && dv.getDealer().getWeeklyOff() != null
                        && dv.getVisitDate().getDayOfWeek() == dv.getDealer().getWeeklyOff())
                .penalize(HardSoftBigDecimalScore.ONE_HARD)
                .asConstraint("Dealer weekly off violated");
    }

    /** H3: An ASM cannot have two overlapping visits at the same time on the same day. */
    Constraint noOverlappingVisits(ConstraintFactory cf) {
        return cf.forEachUniquePair(DealerVisit.class,
                        equal(dv -> dv.getAssignedAsm().getAsmId()),
                        equal(DealerVisit::getVisitDate))
                .filter((dv1, dv2) -> {
                    if (dv1.getStartTime() == null || dv2.getStartTime() == null) return false;
                    LocalTime s1 = dv1.getStartTime(), e1 = dv1.getEndTime();
                    LocalTime s2 = dv2.getStartTime(), e2 = dv2.getEndTime();
                    return s1.isBefore(e2) && s2.isBefore(e1);
                })
                .penalize(HardSoftBigDecimalScore.ONE_HARD)
                .asConstraint("Overlapping visits for same ASM");
    }

    /** H4: No more than 5 visits per ASM per day. */
    Constraint maxVisitsPerAsmPerDay(ConstraintFactory cf) {
        return cf.forEach(DealerVisit.class)
                .filter(dv -> dv.getVisitDate() != null)
                .groupBy(
                        dv -> dv.getAssignedAsm().getAsmId(),
                        dv -> dv.getVisitDate(),
                        ConstraintCollectors.count()
                )
                .filter((asmId, date, count) -> count > 5)
                .penalize(HardSoftBigDecimalScore.ONE_HARD,
                        (asmId, date, count) -> count - 5)
                .asConstraint("Max 5 visits per ASM per day");
    }

    /** H5: No visits on Sunday. */
    Constraint noVisitsOnSunday(ConstraintFactory cf) {
        return cf.forEach(DealerVisit.class)
                .filter(dv -> dv.getVisitDate() != null
                        && dv.getVisitDate().getDayOfWeek() == DayOfWeek.SUNDAY)
                .penalize(HardSoftBigDecimalScore.ONE_HARD)
                .asConstraint("No visits on Sunday");
    }

    /** H5b: No dealer visits on Saturday. */
    Constraint noDealerVisitsOnSaturday(ConstraintFactory cf) {
        return cf.forEach(DealerVisit.class)
                .filter(dv -> dv.getVisitDate() != null
                        && dv.getVisitDate().getDayOfWeek() == DayOfWeek.SATURDAY)
                .penalize(HardSoftBigDecimalScore.ONE_HARD)
                .asConstraint("No dealer visits on Saturday");
    }

    /** H16: No two visits to the same dealer on the same day. (Promoted from S1) */
    Constraint noSameDayDealerVisits(ConstraintFactory cf) {
        return cf.forEachUniquePair(DealerVisit.class,
                        equal(dv -> dv.getDealer().getDealerId()),
                        equal(DealerVisit::getVisitDate))
                .filter((dv1, dv2) -> dv1.getVisitDate() != null)
                .penalize(HardSoftBigDecimalScore.ONE_HARD)
                .asConstraint("Multiple visits to same dealer on same day");
    }

    // ========================================================================
    // HARD CONSTRAINTS â€” ChActivity
    // ========================================================================

    /** H6 */ Constraint chWeeklyClosingOnSaturday(ConstraintFactory cf) {
        return cf.forEach(ChActivity.class)
                .filter(ca -> ca.getActivityType() == ChActivityType.WEEKLY_CLOSING
                        && ca.getActivityDate() != null
                        && ca.getActivityDate().getDayOfWeek() != DayOfWeek.SATURDAY)
                .penalize(HardSoftBigDecimalScore.ONE_HARD)
                .asConstraint("CH weekly closing not on Saturday");
    }

    /** H7 */ Constraint chDealerVisitNotSaturday(ConstraintFactory cf) {
        return cf.forEach(ChActivity.class)
                .filter(ca -> ca.getActivityType() == ChActivityType.DEALER_VISIT
                        && ca.getActivityDate() != null
                        && ca.getActivityDate().getDayOfWeek() == DayOfWeek.SATURDAY)
                .penalize(HardSoftBigDecimalScore.ONE_HARD)
                .asConstraint("CH dealer visit on Saturday");
    }

    /** H8 */ Constraint chNoTwoActivitiesSameDay(ConstraintFactory cf) {
        return cf.forEachUniquePair(ChActivity.class,
                        equal(ca -> ca.getClusterHead().getChId()),
                        equal(ChActivity::getActivityDate))
                .filter((ca1, ca2) -> ca1.getActivityDate() != null)
                .penalize(HardSoftBigDecimalScore.ONE_HARD)
                .asConstraint("CH has two activities on the same day");
    }

    /** H9 */ Constraint chZdVisitNotSaturday(ConstraintFactory cf) {
        return cf.forEach(ChActivity.class)
                .filter(ca -> ca.getActivityType() == ChActivityType.ZD_VISIT
                        && ca.getActivityDate() != null
                        && ca.getActivityDate().getDayOfWeek() == DayOfWeek.SATURDAY)
                .penalize(HardSoftBigDecimalScore.ONE_HARD)
                .asConstraint("CH ZD visit on Saturday");
    }

    /** H10 */ Constraint chNetworkPlanNotSaturday(ConstraintFactory cf) {
        return cf.forEach(ChActivity.class)
                .filter(ca -> ca.getActivityType() == ChActivityType.NETWORK_PLANNING
                        && ca.getActivityDate() != null
                        && ca.getActivityDate().getDayOfWeek() == DayOfWeek.SATURDAY)
                .penalize(HardSoftBigDecimalScore.ONE_HARD)
                .asConstraint("CH network planning on Saturday");
    }

    /** H11 */ Constraint chBtlNotSaturday(ConstraintFactory cf) {
        return cf.forEach(ChActivity.class)
                .filter(ca -> ca.getActivityType() == ChActivityType.BTL_PLANNING
                        && ca.getActivityDate() != null
                        && ca.getActivityDate().getDayOfWeek() == DayOfWeek.SATURDAY)
                .penalize(HardSoftBigDecimalScore.ONE_HARD)
                .asConstraint("CH BTL planning on Saturday");
    }

    /** H12 */ Constraint chCompetitionNotSaturday(ConstraintFactory cf) {
        return cf.forEach(ChActivity.class)
                .filter(ca -> ca.getActivityType() == ChActivityType.COMPETITION_ANALYSIS
                        && ca.getActivityDate() != null
                        && ca.getActivityDate().getDayOfWeek() == DayOfWeek.SATURDAY)
                .penalize(HardSoftBigDecimalScore.ONE_HARD)
                .asConstraint("CH competition analysis on Saturday");
    }

    /** H17: CH can have at most 6 dealer visits in a month. */
    Constraint chDealerVisitsMaxSixPerMonth(ConstraintFactory cf) {
        return cf.forEach(ChActivity.class)
                .filter(ca -> ca.getActivityType() == ChActivityType.DEALER_VISIT
                        && ca.getActivityDate() != null)
                .groupBy(ca -> ca.getClusterHead().getChId(),
                        ConstraintCollectors.count())
                .filter((chId, count) -> count > 6)
                .penalize(HardSoftBigDecimalScore.ONE_HARD,
                        (chId, count) -> count - 6)
                .asConstraint("CH dealer visits max 6 per month");
    }

    /** H18: CH must have exactly 1 ZD visit per week. (Promoted from S8) */
    Constraint chZdVisitOncePerWeek(ConstraintFactory cf) {
        return cf.forEach(ChActivity.class)
                .filter(ca -> ca.getActivityType() == ChActivityType.ZD_VISIT
                        && ca.getActivityDate() != null)
                .groupBy(ca -> ca.getClusterHead().getChId(),
                        ca -> getWeekNumber(ca.getActivityDate()),
                        ConstraintCollectors.count())
                .filter((chId, week, count) -> count != 1)
                .penalize(HardSoftBigDecimalScore.ONE_HARD,
                        (chId, week, count) -> Math.abs(count - 1))
                .asConstraint("CH must have 1 ZD visit per week");
    }

    /** H29: CH dealer visit must coincide with an ASM dealer visit under same CH on same day. */
    Constraint chDealerVisitAlignedWithAsmVisit(ConstraintFactory cf) {
        return cf.forEach(ChActivity.class)
                .filter(ca -> ca.getActivityType() == ChActivityType.DEALER_VISIT
                        && ca.getActivityDate() != null)
                .ifNotExists(DealerVisit.class,
                        equal(ChActivity::getActivityDate, DealerVisit::getVisitDate),
                        equal(ca -> ca.getClusterHead().getChId(), dv -> dv.getDealer().getChId()))
                .penalize(HardSoftBigDecimalScore.ONE_HARD)
                .asConstraint("CH dealer visit must align with ASM dealer visit day");
    }

    // ========================================================================
    // HARD CONSTRAINTS â€” ZdActivity
    // ========================================================================

    /** H13 */ Constraint zdWeeklyClosingOnSaturday(ConstraintFactory cf) {
        return cf.forEach(ZdActivity.class)
                .filter(za -> za.getActivityType() == ZdActivityType.WEEKLY_CLOSING
                        && za.getActivityDate() != null
                        && za.getActivityDate().getDayOfWeek() != DayOfWeek.SATURDAY)
                .penalize(HardSoftBigDecimalScore.ONE_HARD)
                .asConstraint("ZD weekly closing not on Saturday");
    }

    /** H14 */ Constraint zdDealerVisitNotSaturday(ConstraintFactory cf) {
        return cf.forEach(ZdActivity.class)
                .filter(za -> za.getActivityType() == ZdActivityType.DEALER_VISIT
                        && za.getActivityDate() != null
                        && za.getActivityDate().getDayOfWeek() == DayOfWeek.SATURDAY)
                .penalize(HardSoftBigDecimalScore.ONE_HARD)
                .asConstraint("ZD dealer visit on Saturday");
    }

    /** H15 */ Constraint zdNoTwoActivitiesSameDay(ConstraintFactory cf) {
        return cf.forEachUniquePair(ZdActivity.class,
                        equal(za -> za.getZonalDistributor().getZdId()),
                        equal(ZdActivity::getActivityDate))
                .filter((za1, za2) -> za1.getActivityDate() != null)
                .penalize(HardSoftBigDecimalScore.ONE_HARD)
                .asConstraint("ZD has two activities on the same day");
    }

    /** H19: ZD must have exactly 2 dealer visits per month. (Promoted from S9) */
    Constraint zdDealerVisitTwicePerMonth(ConstraintFactory cf) {
        return cf.forEach(ZdActivity.class)
                .filter(za -> za.getActivityType() == ZdActivityType.DEALER_VISIT
                        && za.getActivityDate() != null)
                .groupBy(za -> za.getZonalDistributor().getZdId(),
                        ConstraintCollectors.count())
                .filter((zdId, count) -> count != 2)
                .penalize(HardSoftBigDecimalScore.ONE_HARD,
                        (zdId, count) -> Math.abs(count - 2))
                .asConstraint("ZD must have 2 dealer visits per month");
    }

    /** H30: ZD dealer visit must align with CH dealer-visit day in same CH hierarchy. */
    Constraint zdDealerVisitAlignedWithChAsmVisit(ConstraintFactory cf) {
        return cf.forEach(ZdActivity.class)
                .filter(za -> za.getActivityType() == ZdActivityType.DEALER_VISIT
                        && za.getActivityDate() != null)
                .ifNotExists(ChActivity.class,
                        equal(ZdActivity::getActivityDate, ChActivity::getActivityDate),
                        equal(za -> za.getZonalDistributor().getChId(),
                                ca -> ca.getClusterHead().getChId()))
                .penalize(HardSoftBigDecimalScore.ONE_HARD)
                .asConstraint("ZD dealer visit must align with CH and ASM visit");
    }

    // ========================================================================
    // HARD CONSTRAINTS â€” RsmActivity
    // ========================================================================

    /** H20: RSM Weekly Closing MUST be on Saturday. */
    Constraint rsmWeeklyClosingOnSaturday(ConstraintFactory cf) {
        return cf.forEach(RsmActivity.class)
                .filter(ra -> ra.getActivityType() == RsmActivityType.WEEKLY_CLOSING
                        && ra.getActivityDate() != null
                        && ra.getActivityDate().getDayOfWeek() != DayOfWeek.SATURDAY)
                .penalize(HardSoftBigDecimalScore.ONE_HARD)
                .asConstraint("RSM weekly closing not on Saturday");
    }

    /** H21: No two RSM activities on same day for same RSM. */
    Constraint rsmNoTwoActivitiesSameDay(ConstraintFactory cf) {
        return cf.forEachUniquePair(RsmActivity.class,
                        equal(ra -> ra.getRsm().getRsmId()),
                        equal(RsmActivity::getActivityDate))
                .filter((ra1, ra2) -> ra1.getActivityDate() != null)
                .penalize(HardSoftBigDecimalScore.ONE_HARD)
                .asConstraint("RSM has two activities on the same day");
    }

    /** H22: RSM Dealer Visit must NOT be Saturday. */
    Constraint rsmDealerVisitNotSaturday(ConstraintFactory cf) {
        return cf.forEach(RsmActivity.class)
                .filter(ra -> ra.getActivityType() == RsmActivityType.DEALER_VISIT
                        && ra.getActivityDate() != null
                        && ra.getActivityDate().getDayOfWeek() == DayOfWeek.SATURDAY)
                .penalize(HardSoftBigDecimalScore.ONE_HARD)
                .asConstraint("RSM dealer visit on Saturday");
    }

    /** H23: RSM ZD Visit must NOT be Saturday. */
    Constraint rsmZdVisitNotSaturday(ConstraintFactory cf) {
        return cf.forEach(RsmActivity.class)
                .filter(ra -> ra.getActivityType() == RsmActivityType.ZD_VISIT
                        && ra.getActivityDate() != null
                        && ra.getActivityDate().getDayOfWeek() == DayOfWeek.SATURDAY)
                .penalize(HardSoftBigDecimalScore.ONE_HARD)
                .asConstraint("RSM ZD visit on Saturday");
    }

    /** H24: RSM Network Planning must NOT be Saturday. */
    Constraint rsmNetworkPlanNotSaturday(ConstraintFactory cf) {
        return cf.forEach(RsmActivity.class)
                .filter(ra -> ra.getActivityType() == RsmActivityType.NETWORK_PLANNING
                        && ra.getActivityDate() != null
                        && ra.getActivityDate().getDayOfWeek() == DayOfWeek.SATURDAY)
                .penalize(HardSoftBigDecimalScore.ONE_HARD)
                .asConstraint("RSM network planning on Saturday");
    }

    /** H25: RSM BTL Planning must NOT be Saturday. */
    Constraint rsmBtlNotSaturday(ConstraintFactory cf) {
        return cf.forEach(RsmActivity.class)
                .filter(ra -> ra.getActivityType() == RsmActivityType.BTL_PLANNING
                        && ra.getActivityDate() != null
                        && ra.getActivityDate().getDayOfWeek() == DayOfWeek.SATURDAY)
                .penalize(HardSoftBigDecimalScore.ONE_HARD)
                .asConstraint("RSM BTL planning on Saturday");
    }

    /** H26: RSM Troubleshooting must NOT be Saturday. */
    Constraint rsmTroubleshootNotSaturday(ConstraintFactory cf) {
        return cf.forEach(RsmActivity.class)
                .filter(ra -> ra.getActivityType() == RsmActivityType.TROUBLESHOOTING
                        && ra.getActivityDate() != null
                        && ra.getActivityDate().getDayOfWeek() == DayOfWeek.SATURDAY)
                .penalize(HardSoftBigDecimalScore.ONE_HARD)
                .asConstraint("RSM troubleshooting on Saturday");
    }

    /** H27: RSM must have exactly 2 dealer visits per week. */
    Constraint rsmDealerVisitTwicePerWeek(ConstraintFactory cf) {
        return cf.forEach(RsmActivity.class)
                .filter(ra -> ra.getActivityType() == RsmActivityType.DEALER_VISIT
                        && ra.getActivityDate() != null)
                .groupBy(ra -> ra.getRsm().getRsmId(),
                        ra -> getWeekNumber(ra.getActivityDate()),
                        ConstraintCollectors.count())
                .filter((rsmId, week, count) -> count != 2)
                .penalize(HardSoftBigDecimalScore.ONE_HARD,
                        (rsmId, week, count) -> Math.abs(count - 2))
                .asConstraint("RSM must have 2 dealer visits per week");
    }

    /** H28: RSM must have exactly 1 ZD visit per week. */
    Constraint rsmZdVisitOncePerWeek(ConstraintFactory cf) {
        return cf.forEach(RsmActivity.class)
                .filter(ra -> ra.getActivityType() == RsmActivityType.ZD_VISIT
                        && ra.getActivityDate() != null)
                .groupBy(ra -> ra.getRsm().getRsmId(),
                        ra -> getWeekNumber(ra.getActivityDate()),
                        ConstraintCollectors.count())
                .filter((rsmId, week, count) -> count != 1)
                .penalize(HardSoftBigDecimalScore.ONE_HARD,
                        (rsmId, week, count) -> Math.abs(count - 1))
                .asConstraint("RSM must have 1 ZD visit per week");
    }

    // ========================================================================
    // SOFT CONSTRAINTS
    // ========================================================================

    /** S1: Spread dealer visits evenly across weeks. */
    Constraint spreadVisitsAcrossWeeks(ConstraintFactory cf) {
        return cf.forEachUniquePair(DealerVisit.class,
                        equal(dv -> dv.getDealer().getDealerId()))
                .filter((dv1, dv2) -> {
                    if (dv1.getVisitDate() == null || dv2.getVisitDate() == null) return false;
                    return getWeekNumber(dv1.getVisitDate()) == getWeekNumber(dv2.getVisitDate());
                })
                .penalize(HardSoftBigDecimalScore.ONE_SOFT)
                .asConstraint("Spread visits across weeks");
    }

    /** S2: Prioritize dealers with draft orders. */
    Constraint draftOrderPriority(ConstraintFactory cf) {
        return cf.forEach(DealerVisit.class)
                .filter(dv -> dv.getDealer().isHasDraftOrder()
                        && dv.getVisitDate() != null
                        && getWeekNumber(dv.getVisitDate()) == 1)
                .reward(HardSoftBigDecimalScore.ONE_SOFT)
                .asConstraint("Draft order priority");
    }

    /** S3: Prioritize MOP violation dealers. */
    Constraint mopViolationUrgency(ConstraintFactory cf) {
        return cf.forEach(DealerVisit.class)
                .filter(dv -> dv.getDealer().isHasMopViolation()
                        && dv.getVisitDate() != null
                        && getWeekNumber(dv.getVisitDate()) <= 2)
                .reward(HardSoftBigDecimalScore.ONE_SOFT)
                .asConstraint("MOP violation urgency");
    }

    /** S4: Higher-target dealers get scheduling preference. */
    Constraint highTargetWeight(ConstraintFactory cf) {
        return cf.forEach(DealerVisit.class)
                .filter(dv -> dv.getVisitDate() != null
                        && dv.getDealer().getMonthlyTargetInr() > 300000)
                .reward(HardSoftBigDecimalScore.ONE_SOFT)
                .asConstraint("High target dealer priority");
    }

    /** S5: Balance ASM workload â€” penalize >4 visits/day. */
    Constraint balanceAsmWorkload(ConstraintFactory cf) {
        return cf.forEach(DealerVisit.class)
                .filter(dv -> dv.getVisitDate() != null)
                .groupBy(dv -> dv.getAssignedAsm().getAsmId(),
                        dv -> dv.getVisitDate(),
                        ConstraintCollectors.count())
                .filter((asmId, date, count) -> count > 4)
                .penalize(HardSoftBigDecimalScore.ONE_SOFT,
                        (asmId, date, count) -> count - 4)
                .asConstraint("Too many visits for ASM on one day");
    }

    /** S6: Minimize travel distance. */
    Constraint minimizeTravelDistance(ConstraintFactory cf) {
        return cf.forEach(DealerVisit.class)
                .filter(dv -> dv.getVisitDate() != null && dv.getAssignedAsm() != null)
                .filter(dv -> GeoUtils.distanceKm(
                        dv.getAssignedAsm().getHomeLatitude(),
                        dv.getAssignedAsm().getHomeLongitude(),
                        dv.getDealer().getLatitude(),
                        dv.getDealer().getLongitude()) > 30.0)
                .penalize(HardSoftBigDecimalScore.ONE_SOFT,
                        dv -> (int) Math.ceil(GeoUtils.distanceKm(
                                dv.getAssignedAsm().getHomeLatitude(),
                                dv.getAssignedAsm().getHomeLongitude(),
                                dv.getDealer().getLatitude(),
                                dv.getDealer().getLongitude()) - 30))
                .asConstraint("Minimize travel distance");
    }

    /** S7: Prefer nearby dealers on same day. */
    Constraint preferNearbyDealersSameDay(ConstraintFactory cf) {
        return cf.forEachUniquePair(DealerVisit.class,
                        equal(dv -> dv.getAssignedAsm().getAsmId()),
                        equal(DealerVisit::getVisitDate))
                .filter((dv1, dv2) -> {
                    if (dv1.getVisitDate() == null) return false;
                    return GeoUtils.distanceKm(
                            dv1.getDealer().getLatitude(), dv1.getDealer().getLongitude(),
                            dv2.getDealer().getLatitude(), dv2.getDealer().getLongitude()) < 15.0;
                })
                .reward(HardSoftBigDecimalScore.ONE_SOFT)
                .asConstraint("Prefer nearby dealers on same day");
    }

    /** S8: Encourage at least one CH dealer visit in each calendar week bucket. */
    Constraint chDealerVisitMinOnePerWeek(ConstraintFactory cf) {
        return cf.forEach(ChActivity.class)
                .filter(ca -> ca.getActivityType() == ChActivityType.DEALER_VISIT
                        && ca.getActivityDate() != null)
                .groupBy(ca -> ca.getClusterHead().getChId(),
                        ca -> getWeekNumber(ca.getActivityDate()),
                        ConstraintCollectors.count())
                .filter((chId, week, count) -> count >= 1)
                .reward(HardSoftBigDecimalScore.ONE_SOFT)
                .asConstraint("CH dealer visits prefer minimum one per week");
    }

    /** S9: Encourage max two CH dealer visits per calendar week bucket. */
    Constraint chDealerVisitMaxTwoPerWeek(ConstraintFactory cf) {
        return cf.forEach(ChActivity.class)
                .filter(ca -> ca.getActivityType() == ChActivityType.DEALER_VISIT
                        && ca.getActivityDate() != null)
                .groupBy(ca -> ca.getClusterHead().getChId(),
                        ca -> getWeekNumber(ca.getActivityDate()),
                        ConstraintCollectors.count())
                .filter((chId, week, count) -> count > 2)
                .penalize(HardSoftBigDecimalScore.ONE_SOFT,
                        (chId, week, count) -> count - 2)
                .asConstraint("CH dealer visits prefer maximum two per week");
    }

    // ========================================================================
    // UTILITY METHODS
    // ========================================================================

    private static int getWeekNumber(LocalDate date) {
        if (date == null) return 0;
        return ((date.getDayOfMonth() - 1) / 7) + 1;
    }
}

