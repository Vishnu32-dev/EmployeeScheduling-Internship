# Optimized Prompt: React Frontend for Sales Force Scheduling Engine

---

## PROJECT CONTEXT (Read First)

You are building a **standalone Next.js + React frontend** that connects to two backends:

1. **Quarkus backend** (already built — DO NOT modify its code unless adding Supabase integration to it)
   - Runs at `http://localhost:8080`
   - REST API endpoints (reference only — no polling in frontend):
     - `POST /sales-schedule/solve` — trigger solving
     - `GET /sales-schedule/status` — solver status + score
     - `GET /sales-schedule/solution` — full solution JSON
     - `PUT /sales-schedule/stop` — stop solver
     - `GET /sales-schedule/export-csv` — download CSV
     - `POST /sales-schedule/upload/{type}` — upload CSV (types: dealer/asm/rsm/ch/zd)
     - `DELETE /sales-schedule/upload/clear` — clear uploads

2. **Supabase** (cloud database + auth + storage + realtime)
   - All schedule results, uploaded file data, user roles, orders, escalations stored here
   - React frontend ONLY reads/writes Supabase (never polls Quarkus directly except admin solve trigger)

**CORS**: Configure Quarkus `application.properties` to allow ONLY the Next.js frontend origin (e.g. `http://localhost:3000`).

---

## TASK

### 1. Create a New Next.js Project

```bash
npx create-next-app@latest sales-schedule-frontend \
  --typescript --tailwind --app --src-dir --import-alias "@/*"
cd sales-schedule-frontend
npm install @supabase/supabase-js @supabase/auth-helpers-nextjs
```

Place this project inside: `timefold-quickstarts/java/` (parallel to the existing `employee-scheduling` directory)

### 2. UI Theme

- **Default (Light)**: white/warm beige base (`#FAFAF7`, `#F5F0E8`), soft sage greens, dusty blues, warm amber accents
- **Dark mode**: deep slate (`#0F172A`), muted charcoal cards (`#1E293B`), same accent palette
- **Toggle**: persistent dark/light mode switch in the top navbar (all dashboards). Store preference in `localStorage`. Implement via Tailwind's `darkMode: 'class'` strategy — toggle `dark` class on `<html>`.
- **Tailwind CSS only** — no custom CSS files
- Design inspiration: clean enterprise dashboard, calm and professional

---

## SUPABASE SCHEMA

Create these tables (provide SQL migration file):

```sql
-- User roles (linked to Supabase Auth)
profiles (id uuid PK, role text, role_id text, name text, email text)

-- Master data (populated from CSV uploads by Admin)
dealers (dealer_id, store_name, city, lat, lon, asm_id, rsm_id, ch_id,
         zone, brand, tier, weekly_off, visit_duration_min,
         visits_planned_monthly, monthly_target_inr,
         has_draft_order, has_mop_violation)

asms (asm_id, name, rsm_id, ch_id, zone, weekly_off,
      travel_limit_km, home_lat, home_lon)

rsms (rsm_id, name, region, zone, ch_id, mobile, email,
      beat_visit_days_planned, zd_review_days, troubleshoot_days,
      dealer_minimeet_days, network_planning_day, market_dev_btl_day)

cluster_heads (ch_id, name, zone, beat_days_planned, zd_review_days,
               network_planning_day, btl_planning_day)

zonal_distributors (zd_id, name, brand, zone, ch_id, lat, lon,
                    dealer_visits_planned)

-- Schedule results (written after Admin triggers solve + Quarkus completes)
dealer_visits (id, run_id, dealer_id, asm_id, visit_date, start_time,
               duration_min, created_at)

ch_activities (id, run_id, ch_id, activity_type, activity_date,
               week_number, created_at)

zd_activities (id, run_id, zd_id, activity_type, activity_date,
               week_number, created_at)

rsm_activities (id, run_id, rsm_id, activity_type, activity_date,
                week_number, created_at)

-- Dealer orders
dealer_orders (id, dealer_id, order_date, items jsonb, status, created_at)

-- Escalations (shared structure for ZD and Dealer)
escalations (id, raised_by_role, raised_by_id, description,
             attachment_url, status, created_at)

-- ZD credit limit requests
credit_limit_requests (id, zd_id, action text, document_url, status, created_at)

-- Complaints (Dealer pre-usage)
complaints (id, dealer_id, description, status, created_at)

-- Champion uploads (all types stored in Supabase Storage, metadata here)
champion_uploads (id, champion_id, upload_type text, file_urls text[],
                  text_feedback text, created_at)
-- upload_type values: self_checkin_photo, showroom_photo, focus_product_display,
--                     footfall_count, warranty_registration, daily_feedback
```

---

## ROLE-BASED ACCESS & PAGES

### Auth Flow
- Login page: email + password via Supabase Auth
- After login, read `profiles.role` → redirect to role dashboard
- Protect all routes with Next.js middleware using `@supabase/auth-helpers-nextjs`

---

### ROLE 1: Admin Dashboard

**Header**: App name, logged-in user, logout button, "Solve" button + status badge

**Section A — CSV Upload Panel**
- 5 upload rows: Dealer Master, ASM, RSM, Cluster Head, ZD Master
- Each row: file picker → on upload:
  1. Parse CSV (semicolon-delimited, skip first 3 lines)
  2. Insert/upsert parsed rows into corresponding Supabase table
  3. Show success/error per row
- Upload status indicators (pending / uploaded / error)

**Section B — Solve Controls**
- "Solve" button → calls `POST /sales-schedule/solve` on Quarkus (data fetched from Supabase DB, not CSV files — Quarkus must be updated to accept data from Supabase or Admin sends parsed data as JSON payload)
- Status badge shows solver state (polls `GET /sales-schedule/status` every 2s ONLY while solving is in progress)
- On solver completion: fetch solution from `GET /sales-schedule/solution` → parse → write results into Supabase tables (`dealer_visits`, `ch_activities`, `zd_activities`, `rsm_activities`) with a new `run_id` (timestamp-based)
- "Stop" button → calls `PUT /sales-schedule/stop`
- "Export CSV" button → calls `GET /sales-schedule/export-csv`

**Section C — Schedule Viewer (4 tabs)**
- Tab: Dealer Visits — filterable by ASM, date range
- Tab: CH Schedule — filterable by CH, week
- Tab: ZD Schedule — filterable by ZD, week
- Tab: RSM Schedule — filterable by RSM, activity type

All data fetched from Supabase (latest `run_id`). Use Supabase Realtime subscription on schedule tables to auto-refresh when new run is written.

---

### ROLE 2: ASM Dashboard

- View only own `dealer_visits` (filter by `asm_id` from profile)
- Calendar view + list view of scheduled visits
- Fetched from Supabase, Realtime subscription for live updates when admin re-runs solver

---

### ROLE 3: RSM Dashboard

- View only own `rsm_activities` (filter by `rsm_id`)
- Activity type badge colors (WEEKLY_CLOSING=blue, DEALER_VISIT=green, ZD_VISIT=amber, TROUBLESHOOTING=red, NETWORK_PLANNING=purple, BTL_PLANNING=orange)
- Realtime subscription for updates

---

### ROLE 4: Cluster Head Dashboard

- View only own `ch_activities` (filter by `ch_id`)
- Weekly grouped view
- Realtime subscription

---

### ROLE 5: ZD Dashboard

**Tab 1 — My Schedule**: own `zd_activities`, Realtime

**Tab 2 — Escalations**
- Form: description (textarea) + optional file attachment (Supabase Storage → `escalations` bucket)
- View own submitted escalations + status

**Tab 3 — Credit Limit Management**
- Dropdown: choose action (Increase / Decrease / Review)
- Optional document upload (Supabase Storage)
- Submit → write to `credit_limit_requests` table

---

### ROLE 6: Dealer Dashboard

**Tab 1 — My Schedule**: dealer's visits from `dealer_visits` filtered by `dealer_id`, Realtime

**Tab 2 — Daily Order Placement**
- Form: product name, quantity, notes fields (repeatable rows)
- Submit → write to `dealer_orders` table

**Tab 3 — Escalations**
- Same as ZD escalations form but `raised_by_role = 'dealer'`

**Tab 4 — Complaints (Pre-usage)**
- Form: description textarea + status tracker
- Submit → write to `complaints`, show own complaint history with status badges

---

### ROLE 7: Champion Dashboard

**Upload sections** (each uses Supabase Storage + metadata in `champion_uploads`):

| Section | Input |
|---------|-------|
| Self Check-in Photo | Multi-image upload |
| Showroom Photo | Multi-image upload |
| Focus Product Display | Multi-image upload |
| Footfall Count & Failed Conversion | Single file upload |
| Warranty Registration | Single file upload |
| Daily Morning & Evening Feedback | Text (required) + optional photo |

- Show upload history per type
- Supabase Storage bucket: `champion-uploads/{champion_id}/{upload_type}/`

---

## QUARKUS BACKEND CHANGE (Only One)

In `SalesScheduleResource.java`, add one new endpoint:

```
POST /sales-schedule/solve-from-db
```

This endpoint:
1. Accepts no body (or optionally a `run_id` tag)
2. Reads master data directly from Supabase (using Supabase REST API or JDBC connection) instead of CSV files
3. Runs the same solver
4. Returns same response as existing `/solve`

This keeps all existing endpoints intact. Only add this new endpoint.

Configure CORS in `application.properties`:
```properties
quarkus.http.cors=true
quarkus.http.cors.origins=http://localhost:3000
quarkus.http.cors.methods=GET,POST,PUT,DELETE,OPTIONS
quarkus.http.cors.headers=Content-Type,Authorization
```

---

## FILE STRUCTURE TO CREATE

```
sales-schedule-frontend/
├── src/
│   ├── app/
│   │   ├── layout.tsx
│   │   ├── page.tsx                    ← redirect to /login
│   │   ├── login/page.tsx
│   │   ├── dashboard/
│   │   │   ├── admin/page.tsx
│   │   │   ├── asm/page.tsx
│   │   │   ├── rsm/page.tsx
│   │   │   ├── ch/page.tsx
│   │   │   ├── zd/page.tsx
│   │   │   ├── dealer/page.tsx
│   │   │   └── champion/page.tsx
│   ├── components/
│   │   ├── ui/                         ← shared: Button, Badge, Table, Tabs, Modal
│   │   ├── admin/                      ← CsvUploadPanel, SolveControls, ScheduleViewer
│   │   ├── schedule/                   ← ScheduleTable, ActivityBadge, CalendarView
│   │   └── forms/                      ← EscalationForm, OrderForm, ComplaintForm
│   ├── lib/
│   │   ├── supabase.ts                 ← createClient, types
│   │   ├── quarkus.ts                  ← API calls to Quarkus
│   │   └── csv-parser.ts              ← semicolon CSV parser (skip 3 header lines)
│   └── middleware.ts                   ← Supabase auth route protection
├── supabase/
│   └── migrations/001_initial.sql      ← Full schema from above
└── .env.local                          ← NEXT_PUBLIC_SUPABASE_URL, ANON_KEY, QUARKUS_URL
```

---

## KEY IMPLEMENTATION NOTES

1. **CSV Parsing**: Semicolon-delimited, skip first 3 lines (title, subtitle, headers). Data starts line 4.
2. **Dark Mode**: Set `darkMode: 'class'` in `tailwind.config.ts`. Navbar toggle flips `dark` class on `<html>` and saves to `localStorage`. On app load, read `localStorage` and apply class before first render to avoid flash.
3. **Supabase Realtime**: Subscribe to `dealer_visits`, `rsm_activities`, `ch_activities`, `zd_activities` — on INSERT with new `run_id`, refresh schedule view automatically.
3. **Run ID**: Use `Date.now()` string as `run_id` when Admin saves a new solve result. This allows historical runs to coexist in DB.
4. **Score display**: After solve completes, parse `hardScore`/`softScore` from Quarkus status response and display on Admin dashboard (0 hard violations = green badge).
5. **Role guard**: `middleware.ts` checks `profiles.role` from Supabase session and redirects unauthorized access.
6. **File uploads**: All files go to Supabase Storage. Store public URL in DB. Do not send files to Quarkus.
7. **No polling for non-admin roles**: ASM/RSM/CH/ZD/Dealer/Champion dashboards never call Quarkus — only Supabase.
