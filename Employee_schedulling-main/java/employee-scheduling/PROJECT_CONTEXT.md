# Sales Force Scheduling — Complete Project Context

> **Purpose**: Full context for the Sales Force Scheduling engine built on TimeFold Solver.  
> **Last Updated**: 2026-05-12 (Session 2 — RSM implementation + constraint promotions)

---

## 1. PROJECT OVERVIEW

### What was built
A **hierarchical sales force scheduling engine** using **TimeFold Solver** that generates optimized **daily schedules for an entire month** (April 2025) across a 4-level sales organization:

```
Cluster Head (CH) → Zonal Distributor (ZD) → RSM → ASM → Dealer
```

### Core Objective
Automatically schedule **~1,388 planning entities** across 27 available days while respecting **28 hard constraints** and **7 soft constraints**.

### Technology Stack
| Component | Version |
|-----------|---------|
| Java | 21 |
| Quarkus | 3.34.5 |
| TimeFold Solver | 2.0.0 (Community Edition) |
| Maven | Standard |
| Frontend | Vanilla HTML/CSS/JS (dark theme dashboard) |

### Base Project
Built on top of the **TimeFold employee-scheduling quickstart** at:
```
e:\TimeFold\vehicle-routing\timefold-quickstarts\java\employee-scheduling\
```
Original employee-scheduling files renamed to `.bak` (not deleted).

---

## 2. PROJECT STRUCTURE — ACTIVE FILES

```
src/main/java/org/acme/employeescheduling/
├── domain/
│   ├── Dealer.java                  ← Problem Fact: 285 dealers
│   ├── Asm.java                     ← Problem Fact: 35 ASMs (centroid home coords)
│   ├── Rsm.java                     ← Problem Fact: 14 RSMs (expanded with activity fields)
│   ├── ClusterHead.java             ← Problem Fact: 5 CHs
│   ├── ZonalDistributor.java        ← Problem Fact: 10 ZDs
│   ├── ChActivityType.java          ← Enum: 6 CH activity types
│   ├── ZdActivityType.java          ← Enum: 2 ZD activity types
│   ├── RsmActivityType.java         ← ★ NEW: Enum: 6 RSM activity types
│   ├── DealerVisit.java             ← PLANNING ENTITY: 925 instances
│   ├── ChActivity.java              ← PLANNING ENTITY: 95 instances
│   ├── ZdActivity.java              ← PLANNING ENTITY: 60 instances
│   ├── RsmActivity.java             ← ★ NEW: PLANNING ENTITY: 308 instances
│   └── SalesSchedule.java           ← PLANNING SOLUTION: root container (4 entity lists)
├── data/
│   └── CsvDataLoader.java           ← Loads 5 CSVs, generates all entities incl. RSM
├── solver/
│   ├── SalesSchedulingConstraintProvider.java  ← ★ 28 hard + 7 soft constraints
│   └── GeoUtils.java                ← Haversine distance + centroid computation
└── rest/
    └── SalesScheduleResource.java   ← REST API: solve, status, solution, stop, export-csv, upload

src/main/resources/
├── META-INF/resources/
│   ├── index.html                   ← Frontend dashboard (4 tabs: Dealer, CH, ZD, RSM)
│   └── app.js                       ← Frontend JS (solver control, table rendering, upload)
├── application.properties           ← Solver config (2 min timeout)
└── 5 CSV data files (semicolon-delimited)
```

---

## 3. DOMAIN MODEL DETAILS

### Planning Entities (4 types, ~1,388 total)

#### DealerVisit (925 instances)
- **Fixed**: `dealer`, `assignedAsm`, `durationMin`
- **Planning Variables**: `visitDate` (dayRange), `startTime` (startTimeRange)
- **Computed**: `getEndTime()` = startTime + durationMin
- **Generation**: One per (dealer × dealer.visitsPlannedMonthly)

#### ChActivity (95 instances)
- **Fixed**: `clusterHead`, `activityType` (ChActivityType), `weekNumber`
- **Planning Variable**: `activityDate` (dayRange)
- **Per CH**: 4 WEEKLY_CLOSING + 4 ZD_VISIT + 8 DEALER_VISIT + 1 NETWORK_PLANNING + 1 BTL_PLANNING + 1 COMPETITION_ANALYSIS = 19 × 5 CHs = 95

#### ZdActivity (60 instances)
- **Fixed**: `zonalDistributor`, `activityType` (ZdActivityType), `weekNumber`
- **Planning Variable**: `activityDate` (dayRange)
- **Per ZD**: 4 WEEKLY_CLOSING + 2 DEALER_VISIT = 6 × 10 ZDs = 60

#### RsmActivity (308 instances) ★ NEW
- **Fixed**: `rsm`, `activityType` (RsmActivityType), `weekNumber`
- **Planning Variable**: `activityDate` (dayRange)
- **Per RSM per month**: 4 WEEKLY_CLOSING + 4 TROUBLESHOOTING + 4 ZD_VISIT + 8 DEALER_VISIT + 1 NETWORK_PLANNING + 1 BTL_PLANNING = 22 × 14 RSMs = 308

### Problem Facts
| Class | Count | Key Fields |
|-------|-------|------------|
| Dealer | 285 | dealerId, storeName, city, lat/lon, asmId, rsmId, chId, zone, brand, tier, weeklyOff, visitDurationMin, visitsPlannedMonthly, monthlyTargetInr, hasDraftOrder, hasMopViolation |
| Asm | 35 | asmId, name, rsmId, chId, zone, weeklyOff, travelLimitKm, homeLatitude/Longitude (computed centroid) |
| Rsm | 14 | rsmId, name, region, zone, chId, mobile, email, beatVisitDaysPlanned, zdReviewDays, troubleshootDays, dealerMiniMeetDays, networkPlanningDay, marketDevBtlDay |
| ClusterHead | 5 | chId, name, zone, beatDaysPlanned, zdReviewDays, networkPlanningDay, btlPlanningDay |
| ZonalDistributor | 10 | zdId, name, brand, zone, chId, lat/lon, dealerVisitsPlanned |

### Enums
- **ChActivityType**: `WEEKLY_CLOSING, ZD_VISIT, DEALER_VISIT, NETWORK_PLANNING, BTL_PLANNING, COMPETITION_ANALYSIS`
- **ZdActivityType**: `WEEKLY_CLOSING, DEALER_VISIT`
- **RsmActivityType** ★ NEW: `TROUBLESHOOTING, WEEKLY_CLOSING, ZD_VISIT, NETWORK_PLANNING, BTL_PLANNING, DEALER_VISIT`

---

## 4. CONSTRAINTS FILE ★

### File: `SalesSchedulingConstraintProvider.java`
**Location**: `src/main/java/org/acme/employeescheduling/solver/SalesSchedulingConstraintProvider.java`

### Hard Constraints (28 total — MUST NOT be violated)

| ID | Name | Description |
|----|------|-------------|
| **DealerVisit** | | |
| H1 | `asmWeeklyOff` | No visits on ASM's weekly off day |
| H2 | `dealerWeeklyOff` | No visits on dealer's weekly off day |
| H3 | `noOverlappingVisits` | No time-overlapping visits for same ASM on same day |
| H4 | `maxVisitsPerAsmPerDay` | Max 5 visits per ASM per day |
| H5 | `noVisitsOnSunday` | No visits on Sunday |
| H16 | `noSameDayDealerVisits` | No two visits to same dealer on same day ★ **Promoted from S1** |
| **ChActivity** | | |
| H6 | `chWeeklyClosingOnSaturday` | CH Weekly Closing MUST be on Saturday |
| H7 | `chDealerVisitNotSaturday` | CH Dealer Visit must NOT be Saturday |
| H8 | `chNoTwoActivitiesSameDay` | No two CH activities on same day for same CH |
| H9 | `chZdVisitNotSaturday` | CH ZD Visit must NOT be Saturday |
| H10 | `chNetworkPlanNotSaturday` | CH Network Planning must NOT be Saturday |
| H11 | `chBtlNotSaturday` | CH BTL Planning must NOT be Saturday |
| H12 | `chCompetitionNotSaturday` | CH Competition Analysis must NOT be Saturday |
| H17 | `chDealerVisitTwicePerWeek` | CH must have exactly 2 dealer visits/week ★ **Promoted from S7** |
| H18 | `chZdVisitOncePerWeek` | CH must have exactly 1 ZD visit/week ★ **Promoted from S8** |
| **ZdActivity** | | |
| H13 | `zdWeeklyClosingOnSaturday` | ZD Weekly Closing MUST be on Saturday |
| H14 | `zdDealerVisitNotSaturday` | ZD Dealer Visit must NOT be Saturday |
| H15 | `zdNoTwoActivitiesSameDay` | No two ZD activities on same day for same ZD |
| H19 | `zdDealerVisitTwicePerMonth` | ZD must have exactly 2 dealer visits/month ★ **Promoted from S9** |
| **RsmActivity** ★ NEW | | |
| H20 | `rsmWeeklyClosingOnSaturday` | RSM Weekly Closing MUST be on Saturday |
| H21 | `rsmNoTwoActivitiesSameDay` | No two RSM activities on same day for same RSM |
| H22 | `rsmDealerVisitNotSaturday` | RSM Dealer Visit must NOT be Saturday |
| H23 | `rsmZdVisitNotSaturday` | RSM ZD Visit must NOT be Saturday |
| H24 | `rsmNetworkPlanNotSaturday` | RSM Network Planning must NOT be Saturday |
| H25 | `rsmBtlNotSaturday` | RSM BTL Planning must NOT be Saturday |
| H26 | `rsmTroubleshootNotSaturday` | RSM Troubleshooting must NOT be Saturday |
| H27 | `rsmDealerVisitTwicePerWeek` | RSM must have exactly 2 dealer visits/week |
| H28 | `rsmZdVisitOncePerWeek` | RSM must have exactly 1 ZD visit/week |

### Soft Constraints (7 total — renumbered after promotions)

| ID | Name | Description |
|----|------|-------------|
| S1 | `spreadVisitsAcrossWeeks` | Spread visits to same dealer across different weeks |
| S2 | `draftOrderPriority` | Reward draft-order dealers scheduled in week 1 |
| S3 | `mopViolationUrgency` | Reward MOP-violation dealers in weeks 1-2 |
| S4 | `highTargetWeight` | Reward high-target dealers (>₹300K) |
| S5 | `balanceAsmWorkload` | Penalize >4 visits per ASM per day |
| S6 | `minimizeTravelDistance` | Penalize visits where dealer >30km from ASM home |
| S7 | `preferNearbyDealersSameDay` | Reward same-day visits to dealers within 15km |

### Constraint Change History (Session 2)
- **S1 → H16**: `noSameDayDealerVisits` promoted from soft to hard (changed `ONE_SOFT` → `ONE_HARD`)
- **S7 → H17**: `chDealerVisitTwicePerWeek` promoted from soft to hard
- **S8 → H18**: `chZdVisitOncePerWeek` promoted from soft to hard
- **S9 → H19**: `zdDealerVisitTwicePerMonth` promoted from soft to hard
- **H20-H28**: 9 new RSM hard constraints added

---

## 5. DATA LOADING — CSV FORMAT

### CRITICAL: CSV Format Rules
1. **Delimiter**: Semicolon (`;`) — NOT comma
2. **First 2 lines**: Title and subtitle (SKIPPED)
3. **Line 3**: Column headers (SKIPPED)
4. **Data starts at line 4**
5. **Encoding**: UTF-8

### RSM CSV (updated parsing in Session 2)
**Columns now parsed**: RSM_ID(0), Name(1), Region(2), Zone(3), CH_ID(4), Mobile(5), Email(6), Beat_Visit_Days_Planned(8), ZD_Review_Days(10), Troubleshoot_Days(11), Dealer_MiniMeet_Days(12), Network_Planning_Day(13), Market_Dev_BTL_Day(14)

Network_Planning_Day and Market_Dev_BTL_Day are parsed as booleans ("Yes"/"No").

---

## 6. REST API

| Endpoint | Method | Description |
|----------|--------|-------------|
| `POST /sales-schedule/solve` | POST | Load CSVs + start solver. Returns entity counts (incl. rsmActivities). |
| `GET /sales-schedule/status` | GET | Returns `{solverStatus, score}` |
| `GET /sales-schedule/solution` | GET | Returns full solution JSON (incl. rsmActivities) |
| `PUT /sales-schedule/stop` | PUT | Terminates solver early |
| `GET /sales-schedule/problem` | GET | Load problem without solving |
| `GET /sales-schedule/export-csv` | GET | Download solution as CSV (4 sections: Dealer, CH, ZD, RSM) |
| `POST /sales-schedule/upload/{type}` | POST | Upload CSV (type: dealer/asm/rsm/ch/zd). Body: raw bytes. |
| `GET /sales-schedule/upload-status` | GET | Returns `{dealer: bool, asm: bool, rsm: bool, ch: bool, zd: bool}` |
| `DELETE /sales-schedule/upload/clear` | DELETE | Clear all uploaded CSVs, revert to bundled sample data |

### TimeFold 2.0.0 API Notes (IMPORTANT)
- `SolverManager` takes **1 type parameter**: `SolverManager<SalesSchedule>` (not 2)
- `solverManager.solveAndListen(problemId, problem, consumer)` — 2nd arg is the **problem object directly**

---

## 7. FRONTEND UI

Dark-themed dashboard with:
- **Header**: Title, score badge, Solve/Stop/Export buttons
- **CSV Upload Panel**: 5 upload rows with file pickers and status indicators
- **Stats bar**: 7 stat cards (visits, CH, ZD, **RSM**, status, hard score, days)
- **4 tabs**: Dealer Visits, CH Schedule, ZD Schedule, **RSM Schedule** ★ NEW
- **RSM tab**: Filters by RSM and activity type (WEEKLY_CLOSING, DEALER_VISIT, ZD_VISIT, TROUBLESHOOTING, NETWORK_PLANNING, BTL_PLANNING)
- **Polling**: Auto-polls `/status` every 2 seconds while solving

---

## 8. HOW TO RUN

```bash
cd e:\TimeFold\vehicle-routing\timefold-quickstarts\java\employee-scheduling
mvn compile
mvn quarkus:dev -DskipTests
# Open http://localhost:8080
# Click Solve or POST http://localhost:8080/sales-schedule/solve
```

---

## 9. SESSION HISTORY

### Session 1 (Initial Build)
- Built complete domain model (Dealer, Asm, Rsm, CH, ZD)
- Implemented DealerVisit, ChActivity, ZdActivity planning entities
- Created 15 hard + 11 soft constraints
- Achieved **0 hard constraint violations**
- Built dark-theme dashboard with 3 tabs
- Added CSV upload REST endpoints + frontend upload panel

### Session 2 (RSM + Constraint Promotions) — CURRENT
**What was done:**
1. **Promoted 4 soft constraints to hard**: S1→H16, S7→H17, S8→H18, S9→H19
2. **Created RSM scheduling layer**:
   - `RsmActivityType.java` — 6 activity types enum
   - `RsmActivity.java` — planning entity with `@PlanningVariable activityDate`
   - Expanded `Rsm.java` with all CSV fields (beat days, troubleshoot, ZD review, etc.)
   - Updated `SalesSchedule.java` with 4th entity collection
   - Updated `CsvDataLoader.java` to parse expanded RSM fields + generate 308 RSM entities
   - Added 9 new RSM hard constraints (H20-H28) in constraint provider
   - Updated `SalesScheduleResource.java` with RSM in solve response + CSV export
   - Added RSM tab in `index.html` + `renderRsmActivities()` in `app.js`
3. **Build status**: ✅ `mvn compile` succeeds (BUILD SUCCESS)
4. **App status**: ✅ Starts on port 8080
5. **Solver status**: ⚠️ Not yet tested with RSM entities (needs `POST /solve` run)

---

## 10. KNOWN ISSUES / NEXT STEPS

1. ~~**CSV upload**~~ → ✅ DONE
2. ~~**RSM activities**~~ → ✅ DONE (Session 2)
3. **Solver not yet re-tested** with 1,388 entities (was 1,080). Need to run solver and verify 0 hard score.
4. **Soft score** dominated by travel distance. Consider weight tuning.
5. **Solver time**: May need increase from 2 min with 308 more entities.
6. **Per-ASM travel limit**: H4 uses flat "max 5 visits" instead of per-ASM `travelLimitKm`.
7. **Test coverage**: No `ConstraintVerifier` unit tests.
8. **Uploaded CSVs are in-memory only** — lost on server restart.
9. **RSM Branch 6** ("Network planning execution — RSM with ASM") not yet modeled as a joint constraint.

---

## 11. KEY DESIGN DECISIONS

1. **ASM-to-Dealer assignment is FIXED** — solver only decides WHEN visits happen.
2. **ASM home = centroid** of assigned dealers' lat/lon (computed by `GeoUtils`).
3. **Score type**: `HardSoftBigDecimalScore` (TimeFold 2.0.0 requirement).
4. **Old employee-scheduling code** backed up as `.bak` files.
5. **One `@PlanningSolution`** class: `SalesSchedule.java` with 4 `@PlanningEntityCollectionProperty` lists.
6. **RSM activities per week**: WEEKLY_CLOSING(Sat) + TROUBLESHOOTING(1) + ZD_VISIT(1) + DEALER_VISIT(2) + monthly: NETWORK_PLANNING(1) + BTL_PLANNING(1).
7. **Constraint promotions**: S1/S7/S8/S9 moved to hard because business rules require them as mandatory, not optional.
