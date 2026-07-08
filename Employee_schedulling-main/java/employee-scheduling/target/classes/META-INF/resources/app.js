// ======================================================================
// Sales Force Scheduling — Frontend Application
// ======================================================================

let solutionData = null;
let pollingInterval = null;

// ======================================================================
// SOLVER ACTIONS
// ======================================================================

function startSolving() {
    showLoading('Starting solver — optimizing 1,080 entities...');
    document.getElementById('btnSolve').disabled = true;

    fetch('/sales-schedule/solve', { method: 'POST' })
        .then(r => r.json())
        .then(data => {
            hideLoading();
            document.getElementById('btnSolve').style.display = 'none';
            document.getElementById('btnStop').style.display = 'flex';
            document.getElementById('statsBar').style.display = 'grid';
            document.getElementById('statVisits').textContent = data.dealerVisits;
            document.getElementById('statCh').textContent = data.chActivities;
            document.getElementById('statZd').textContent = data.zdActivities;
            document.getElementById('statRsm').textContent = data.rsmActivities;
            document.getElementById('statStatus').textContent = 'Solving...';
            document.getElementById('statStatus').className = 'stat-value amber pulse';
            updateScoreBadge('SOLVING_ACTIVE', null);
            startPolling();
        })
        .catch(err => {
            hideLoading();
            document.getElementById('btnSolve').disabled = false;
            alert('Failed to start solver: ' + err.message);
        });
}

function stopSolving() {
    fetch('/sales-schedule/stop', { method: 'PUT' })
        .then(() => {
            stopPolling();
            fetchSolution();
        });
}

// ======================================================================
// POLLING
// ======================================================================

function startPolling() {
    pollingInterval = setInterval(() => {
        fetch('/sales-schedule/status')
            .then(r => r.json())
            .then(data => {
                updateScoreBadge(data.solverStatus, data.score);
                updateScoreStats(data.score);
                if (data.solverStatus === 'NOT_SOLVING') {
                    stopPolling();
                    fetchSolution();
                }
            });
    }, 2000);
}

function stopPolling() {
    if (pollingInterval) {
        clearInterval(pollingInterval);
        pollingInterval = null;
    }
}

// ======================================================================
// FETCH & RENDER SOLUTION
// ======================================================================

function fetchSolution() {
    showLoading('Loading solution data...');
    fetch('/sales-schedule/solution')
        .then(r => r.json())
        .then(data => {
            hideLoading();
            solutionData = data;

            // Update UI state
            document.getElementById('btnSolve').style.display = 'flex';
            document.getElementById('btnSolve').disabled = false;
            document.getElementById('btnStop').style.display = 'none';
            document.getElementById('btnExport').style.display = 'flex';
            document.getElementById('emptyState').style.display = 'none';
            document.getElementById('scheduleContent').style.display = 'block';
            document.getElementById('statsBar').style.display = 'grid';

            // Update stats
            document.getElementById('statVisits').textContent = data.dealerVisits ? data.dealerVisits.length : 0;
            document.getElementById('statCh').textContent = data.chActivities ? data.chActivities.length : 0;
            document.getElementById('statZd').textContent = data.zdActivities ? data.zdActivities.length : 0;
            document.getElementById('statRsm').textContent = data.rsmActivities ? data.rsmActivities.length : 0;
            document.getElementById('statStatus').textContent = 'Complete';
            document.getElementById('statStatus').className = 'stat-value green';

            const score = data.score || '';
            updateScoreBadge('NOT_SOLVING', score);
            updateScoreStats(score);

            // Populate filters
            populateFilters(data);

            // Render tables
            renderDealerVisits();
            renderChActivities();
            renderZdActivities();
            renderRsmActivities();
        })
        .catch(err => {
            hideLoading();
            console.error('Failed to fetch solution:', err);
        });
}

// ======================================================================
// SCORE DISPLAY
// ======================================================================

function updateScoreBadge(status, score) {
    const badge = document.getElementById('scoreBadge');
    badge.style.display = 'inline-flex';

    if (status === 'SOLVING_ACTIVE') {
        badge.className = 'score-badge solving';
        badge.innerHTML = '<i class="fas fa-cog fa-spin"></i> Solving... ' + (score || '');
    } else if (score && score.startsWith('0hard')) {
        badge.className = 'score-badge';
        badge.innerHTML = '<i class="fas fa-check-circle"></i> Feasible: ' + score;
    } else if (score) {
        badge.className = 'score-badge infeasible';
        badge.innerHTML = '<i class="fas fa-exclamation-triangle"></i> ' + score;
    } else {
        badge.style.display = 'none';
    }
}

function updateScoreStats(score) {
    if (!score || score === 'N/A') return;
    const match = score.match(/(-?\d+)hard\/(-?\d+)soft/);
    if (match) {
        const hard = parseInt(match[1]);
        const hardEl = document.getElementById('statHard');
        hardEl.textContent = hard;
        hardEl.className = hard === 0 ? 'stat-value green' : 'stat-value amber';
        document.getElementById('statScore').textContent = 'Soft: ' + match[2];
    }
}

// ======================================================================
// FILTERS
// ======================================================================

function populateFilters(data) {
    // ASM filter
    const asmSelect = document.getElementById('filterAsm');
    asmSelect.innerHTML = '<option value="">All ASMs</option>';
    const asms = new Set();
    (data.dealerVisits || []).forEach(dv => {
        if (dv.assignedAsm) asms.add(dv.assignedAsm.asmId + '|' + dv.assignedAsm.name);
    });
    [...asms].sort().forEach(a => {
        const [id, name] = a.split('|');
        const opt = document.createElement('option');
        opt.value = id;
        opt.textContent = id + ' — ' + name;
        asmSelect.appendChild(opt);
    });

    // Date filter
    const dateSelect = document.getElementById('filterDate');
    dateSelect.innerHTML = '<option value="">All Dates</option>';
    const dates = new Set();
    (data.dealerVisits || []).forEach(dv => {
        if (dv.visitDate) dates.add(dv.visitDate);
    });
    [...dates].sort().forEach(d => {
        const opt = document.createElement('option');
        opt.value = d;
        const dayName = new Date(d + 'T00:00:00').toLocaleDateString('en-US', { weekday: 'short', month: 'short', day: 'numeric' });
        opt.textContent = dayName;
        dateSelect.appendChild(opt);
    });

    // Zone filter
    const zoneSelect = document.getElementById('filterZone');
    zoneSelect.innerHTML = '<option value="">All Zones</option>';
    const zones = new Set();
    (data.dealerVisits || []).forEach(dv => {
        if (dv.dealer && dv.dealer.zone) zones.add(dv.dealer.zone);
    });
    [...zones].sort().forEach(z => {
        const opt = document.createElement('option');
        opt.value = z;
        opt.textContent = z;
        zoneSelect.appendChild(opt);
    });

    // CH filter
    const chSelect = document.getElementById('filterCh');
    chSelect.innerHTML = '<option value="">All CHs</option>';
    (data.clusterHeads || []).forEach(ch => {
        const opt = document.createElement('option');
        opt.value = ch.chId;
        opt.textContent = ch.chId + ' — ' + ch.name;
        chSelect.appendChild(opt);
    });

    // ZD filter
    const zdSelect = document.getElementById('filterZd');
    zdSelect.innerHTML = '<option value="">All ZDs</option>';
    (data.zonalDistributors || []).forEach(zd => {
        const opt = document.createElement('option');
        opt.value = zd.zdId;
        opt.textContent = zd.zdId + ' — ' + zd.name;
        zdSelect.appendChild(opt);
    });

    // RSM filter
    const rsmSelect = document.getElementById('filterRsm');
    rsmSelect.innerHTML = '<option value="">All RSMs</option>';
    (data.rsmList || []).forEach(rsm => {
        const opt = document.createElement('option');
        opt.value = rsm.rsmId;
        opt.textContent = rsm.rsmId + ' — ' + rsm.name;
        rsmSelect.appendChild(opt);
    });
}

// ======================================================================
// CALENDAR RENDERING
// ======================================================================

const WEEKDAY_LABELS = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];

function escapeHtml(s) {
    if (s == null || s === '') return '';
    return String(s)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;');
}

function toYmdKey(year, monthIndex, day) {
    const m = String(monthIndex + 1).padStart(2, '0');
    const d = String(day).padStart(2, '0');
    return `${year}-${m}-${d}`;
}

function parseYmd(dateStr) {
    if (!dateStr || typeof dateStr !== 'string') return null;
    const p = dateStr.split('-');
    if (p.length !== 3) return null;
    const y = parseInt(p[0], 10);
    const mo = parseInt(p[1], 10) - 1;
    const d = parseInt(p[2], 10);
    if (Number.isNaN(y) || Number.isNaN(mo) || Number.isNaN(d)) return null;
    return new Date(y, mo, d);
}

function getPlanningDaySet() {
    const set = new Set();
    const raw = solutionData && solutionData.availableDays ? solutionData.availableDays : [];
    raw.forEach(item => {
        const key = normalizePlanningDay(item);
        if (key) set.add(key);
    });
    return set;
}

/** Supports ISO strings or Jackson Java 8 date shape {year,monthValue,dayOfMonth}. */
function normalizePlanningDay(item) {
    if (item == null) return null;
    if (typeof item === 'string') return item.length >= 10 ? item.substring(0, 10) : item;
    if (typeof item === 'object') {
        const y = item.year;
        const mo = item.monthValue != null ? item.monthValue : item.month;
        const d = item.dayOfMonth != null ? item.dayOfMonth : item.day;
        if (y != null && mo != null && d != null) {
            return toYmdKey(Number(y), Number(mo) - 1, Number(d));
        }
    }
    return null;
}

function mergeDateIntoBounds(bounds, dateStr) {
    if (!dateStr) return;
    if (!bounds.min || dateStr < bounds.min) bounds.min = dateStr;
    if (!bounds.max || dateStr > bounds.max) bounds.max = dateStr;
}

function getCalendarBounds() {
    const bounds = { min: null, max: null };
    const plan = getPlanningDaySet();
    plan.forEach(d => mergeDateIntoBounds(bounds, d));
    if (bounds.min && bounds.max) return bounds;

    (solutionData.dealerVisits || []).forEach(dv => mergeDateIntoBounds(bounds, dv.visitDate));
    (solutionData.chActivities || []).forEach(ca => mergeDateIntoBounds(bounds, ca.activityDate));
    (solutionData.zdActivities || []).forEach(za => mergeDateIntoBounds(bounds, za.activityDate));
    (solutionData.rsmActivities || []).forEach(ra => mergeDateIntoBounds(bounds, ra.activityDate));

    if (!bounds.min) {
        const t = new Date();
        bounds.min = toYmdKey(t.getFullYear(), t.getMonth(), 1);
        bounds.max = toYmdKey(t.getFullYear(), t.getMonth() + 1, 0);
    }
    return bounds;
}

function groupEventsByDate(items, getDateStr) {
    const map = {};
    items.forEach(item => {
        const k = getDateStr(item);
        if (!k) return;
        if (!map[k]) map[k] = [];
        map[k].push(item);
    });
    return map;
}

function calEventBlock(cssClass, title, metaLines) {
    const meta = (metaLines || []).filter(Boolean).map(m => `<div class="ev-meta">${escapeHtml(m)}</div>`).join('');
    return `<div class="cal-event ${cssClass}"><div class="ev-title">${escapeHtml(title)}</div>${meta}</div>`;
}

function renderCalendarIntoContainer(containerId, eventsByDate, options) {
    const el = document.getElementById(containerId);
    if (!el) return;
    const highlightDate = (options && options.highlightDate) || '';
    const plan = getPlanningDaySet();
    const usePlan = plan.size > 0;
    const bounds = getCalendarBounds();
    const minD = parseYmd(bounds.min);
    const maxD = parseYmd(bounds.max);
    if (!minD || !maxD) {
        el.innerHTML = '<p style="color:var(--text-secondary)">No dates to show.</p>';
        return;
    }

    let y = minD.getFullYear();
    let m = minD.getMonth();
    const endY = maxD.getFullYear();
    const endM = maxD.getMonth();
    const parts = [];

    while (y < endY || (y === endY && m <= endM)) {
        parts.push(renderOneMonthGrid(y, m, eventsByDate, {
            usePlan,
            plan,
            minKey: bounds.min,
            maxKey: bounds.max,
            highlightDate
        }));
        m += 1;
        if (m > 11) {
            m = 0;
            y += 1;
        }
    }

    el.innerHTML = parts.join('');
}

function renderOneMonthGrid(year, monthIndex, eventsByDate, cfg) {
    const monthNames = ['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December'];
    const first = new Date(year, monthIndex, 1);
    const lastDay = new Date(year, monthIndex + 1, 0).getDate();
    const startDow = first.getDay();
    const rows = [];

    rows.push(`<div class="calendar-month-title">${monthNames[monthIndex]} ${year}</div>`);
    rows.push('<div class="calendar-grid">');
    WEEKDAY_LABELS.forEach(w => {
        rows.push(`<div class="calendar-weekday">${w}</div>`);
    });

    for (let i = 0; i < startDow; i++) {
        rows.push('<div class="calendar-cell other-month"></div>');
    }

    for (let day = 1; day <= lastDay; day++) {
        const dateKey = toYmdKey(year, monthIndex, day);
        const inRange = dateKey >= cfg.minKey && dateKey <= cfg.maxKey;
        const inPlan = !cfg.usePlan || cfg.plan.has(dateKey);
        let cellClass = 'calendar-cell';
        if (cfg.highlightDate && dateKey === cfg.highlightDate) cellClass += ' highlight-day';
        if (cfg.usePlan && inRange && !inPlan) cellClass += ' outside-plan';
        const wk = getWeekFromDate(dateKey);
        const list = eventsByDate[dateKey] || [];
        const eventsHtml = list.length
            ? `<div class="calendar-events">${list.join('')}</div>`
            : '';

        const clickable = inRange && inPlan;
        const clickAttr = clickable ? `onclick="onCalendarDateClick('${dateKey}')"` : '';
        if (clickable) cellClass += ' clickable';

        rows.push(`
            <div class="${cellClass}" ${clickAttr}>
                <div class="calendar-cell-num">${day}<span class="wk">W${wk}</span></div>
                ${eventsHtml}
            </div>`);
    }

    const used = startDow + lastDay;
    const tail = used % 7 === 0 ? 0 : 7 - (used % 7);
    for (let i = 0; i < tail; i++) {
        rows.push('<div class="calendar-cell other-month"></div>');
    }

    rows.push('</div>');
    return rows.join('');
}

// ======================================================================
// RIGHT SIDEBAR (Calendar date click)
// ======================================================================

function closeRightSidebar() {
    const overlay = document.getElementById('sidebarOverlay');
    const sb = document.getElementById('rightSidebar');
    if (overlay) overlay.classList.remove('open');
    if (sb) sb.classList.remove('open');
    if (overlay) overlay.style.display = 'none';
    if (sb) sb.style.display = 'none';
}

function openRightSidebar() {
    const overlay = document.getElementById('sidebarOverlay');
    const sb = document.getElementById('rightSidebar');
    if (overlay) {
        overlay.style.display = 'block';
        overlay.classList.add('open');
    }
    if (sb) {
        sb.style.display = 'block';
        sb.classList.add('open');
    }
}

function personHeaderHtml(title, subtitle) {
    return `
        <div class="sidebar-card">
            <h4>${escapeHtml(title)}</h4>
            <pre>${escapeHtml(subtitle)}</pre>
        </div>`;
}

function onCalendarDateClick(dateKey) {
    if (!solutionData) return;
    openRightSidebar();

    const activePanel = document.querySelector('.tab-panel.active')?.id || '';
    const sidebarTitle = document.getElementById('rightSidebarTitle');
    const sidebarSubtitle = document.getElementById('rightSidebarSubtitle');
    const sidebarBody = document.getElementById('rightSidebarBody');

    const weekBucket = getWeekFromDate(dateKey);
    const prettyDay = new Date(dateKey + 'T00:00:00').toLocaleDateString('en-US', { weekday: 'short', month: 'short', day: 'numeric' });
    sidebarSubtitle.textContent = `${prettyDay} (W${weekBucket})`;

    let html = '';

    if (activePanel === 'tab-dealer') {
        sidebarTitle.textContent = 'ASM + Dealer Visits';
        const filterAsm = document.getElementById('filterAsm').value;
        const filterZone = document.getElementById('filterZone').value;
        const search = (document.getElementById('searchDealer').value || '').toLowerCase();

        let visits = solutionData.dealerVisits || [];
        visits = visits.filter(dv => dv.visitDate === dateKey);
        if (filterAsm) visits = visits.filter(dv => dv.assignedAsm && dv.assignedAsm.asmId === filterAsm);
        if (filterZone) visits = visits.filter(dv => dv.dealer && dv.dealer.zone === filterZone);
        if (search) {
            visits = visits.filter(dv => dv.dealer && (
                (dv.dealer.dealerId || '').toLowerCase().includes(search) ||
                (dv.dealer.storeName || '').toLowerCase().includes(search) ||
                (dv.dealer.city || '').toLowerCase().includes(search)
            ));
        }

        const asmIds = new Set(visits.map(v => v.assignedAsm?.asmId).filter(Boolean));
        const asm = filterAsm ? visits[0]?.assignedAsm : (asmIds.size === 1 ? visits[0]?.assignedAsm : null);
        html += personHeaderHtml(
            asm ? `${asm.asmId} — ${asm.name}` : `Multiple ASMs (${asmIds.size})`,
            asm ? `Zone: ${asm.zone || ''}\nHome: ${asm.homeCity || ''}\nTravelLimitKm: ${asm.travelLimitKm || ''}` : 'This date has dealer visits across multiple ASMs.'
        );

        if (!visits.length) {
            html += `<div class="sidebar-card"><pre>No dealer visits found for the current filters on this date.</pre></div>`;
        } else {
            const list = visits.map(dv => {
                const d = dv.dealer || {};
                const t = dv.startTime ? `${dv.startTime.substring(0, 5)} — ${dv.endTime ? dv.endTime.substring(0, 5) : ''}` : '';
                return `<div class="sidebar-card" style="padding:10px">
                    <h4>${escapeHtml(d.dealerId || '')}${d.storeName ? ' — ' + escapeHtml(d.storeName) : ''}</h4>
                    <pre>Time: ${escapeHtml(t)}\nTier: ${escapeHtml(d.tier || '')}\nBrand: ${escapeHtml(d.brand || '')}\nZone: ${escapeHtml(d.zone || '')}</pre>
                </div>`;
            }).join('');
            html += list;
        }
    } else if (activePanel === 'tab-ch') {
        sidebarTitle.textContent = 'CH Schedule Details';
        const filterCh = document.getElementById('filterCh').value;

        let activities = solutionData.chActivities || [];
        activities = activities.filter(ca => ca.activityDate === dateKey);
        if (filterCh) activities = activities.filter(ca => ca.clusterHead && ca.clusterHead.chId === filterCh);

        const chIdSet = new Set(activities.map(a => a.clusterHead?.chId).filter(Boolean));
        const ch = filterCh ? activities[0]?.clusterHead : (chIdSet.size === 1 ? activities[0]?.clusterHead : null);
        html += personHeaderHtml(
            ch ? `${ch.chId} — ${ch.name}` : `Multiple CHs (${chIdSet.size})`,
            ch ? `Zone: ${ch.zone || ''}` : 'This date has CH activities across multiple cluster heads.'
        );

        if (!activities.length) {
            html += `<div class="sidebar-card"><pre>No CH activities found for the current filters on this date.</pre></div>`;
        } else {
            html += activities.map(ca => {
                const badge = shortActivity(ca.activityType);
                let extra = '';
                if (ca.activityType === 'DEALER_VISIT') {
                    const asmId = ca.accompanyingAsm?.asmId || '';
                    const dealerId = ca.targetDealer?.dealerId || '';
                    extra = `\nASM: ${asmId}\nDealer: ${dealerId}`;
                }
                return `<div class="sidebar-card" style="padding:10px">
                    <h4>${escapeHtml(ca.activityId || '')}</h4>
                    <pre>${escapeHtml(badge)}${extra}</pre>
                </div>`;
            }).join('');
        }
    } else if (activePanel === 'tab-zd') {
        sidebarTitle.textContent = 'ZD Schedule Details';
        const filterZd = document.getElementById('filterZd').value;

        let activities = solutionData.zdActivities || [];
        activities = activities.filter(za => za.activityDate === dateKey);
        if (filterZd) activities = activities.filter(za => za.zonalDistributor && za.zonalDistributor.zdId === filterZd);

        const zdIdSet = new Set(activities.map(a => a.zonalDistributor?.zdId).filter(Boolean));
        const zd = filterZd ? activities[0]?.zonalDistributor : (zdIdSet.size === 1 ? activities[0]?.zonalDistributor : null);
        html += personHeaderHtml(
            zd ? `${zd.zdId} — ${zd.name}` : `Multiple ZDs (${zdIdSet.size})`,
            zd ? `Brand: ${zd.brand || ''}\nZone: ${zd.zone || ''}` : 'This date has ZD activities across multiple zonal distributors.'
        );

        if (!activities.length) {
            html += `<div class="sidebar-card"><pre>No ZD activities found for the current filters on this date.</pre></div>`;
        } else {
            html += activities.map(za => {
                const badge = shortActivity(za.activityType);
                let extra = '';
                if (za.activityType === 'DEALER_VISIT') {
                    const asmId = za.accompanyingAsm?.asmId || '';
                    const chId = za.accompanyingCh?.chId || '';
                    const dealerId = za.targetDealer?.dealerId || '';
                    extra = `\nASM: ${asmId}\nCH: ${chId}\nDealer: ${dealerId}`;
                }
                return `<div class="sidebar-card" style="padding:10px">
                    <h4>${escapeHtml(za.activityId || '')}</h4>
                    <pre>${escapeHtml(badge)}${extra}</pre>
                </div>`;
            }).join('');
        }
    } else if (activePanel === 'tab-rsm') {
        sidebarTitle.textContent = 'RSM Schedule Details';
        const filterRsm = document.getElementById('filterRsm').value;

        let activities = solutionData.rsmActivities || [];
        activities = activities.filter(ra => ra.activityDate === dateKey);
        if (filterRsm) activities = activities.filter(ra => ra.rsm && ra.rsm.rsmId === filterRsm);

        const rsmIdSet = new Set(activities.map(a => a.rsm?.rsmId).filter(Boolean));
        const rsm = filterRsm ? activities[0]?.rsm : (rsmIdSet.size === 1 ? activities[0]?.rsm : null);
        html += personHeaderHtml(
            rsm ? `${rsm.rsmId} — ${rsm.name}` : `Multiple RSMs (${rsmIdSet.size})`,
            rsm ? `Region: ${rsm.region || ''}\nZone: ${rsm.zone || ''}` : 'This date has RSM activities across multiple regional sales managers.'
        );

        if (!activities.length) {
            html += `<div class="sidebar-card"><pre>No RSM activities found for the current filters on this date.</pre></div>`;
        } else {
            html += activities.map(ra => {
                const badge = shortActivity(ra.activityType);
                return `<div class="sidebar-card" style="padding:10px">
                    <h4>${escapeHtml(ra.activityId || '')}</h4>
                    <pre>${escapeHtml(badge)}</pre>
                </div>`;
            }).join('');
        }
    }

    sidebarBody.innerHTML = html;
}

// ======================================================================
// RENDER CALENDAR TABS
// ======================================================================

function renderDealerVisits() {
    if (!solutionData) return;
    const filterAsm = document.getElementById('filterAsm').value;
    const filterDate = document.getElementById('filterDate').value;
    const filterZone = document.getElementById('filterZone').value;
    const search = document.getElementById('searchDealer').value.toLowerCase();

    let visits = solutionData.dealerVisits || [];
    if (filterAsm) visits = visits.filter(dv => dv.assignedAsm && dv.assignedAsm.asmId === filterAsm);
    if (filterDate) visits = visits.filter(dv => dv.visitDate === filterDate);
    if (filterZone) visits = visits.filter(dv => dv.dealer && dv.dealer.zone === filterZone);
    if (search) {
        visits = visits.filter(dv =>
            dv.dealer && (
                dv.dealer.dealerId.toLowerCase().includes(search) ||
                (dv.dealer.storeName || '').toLowerCase().includes(search) ||
                (dv.dealer.city || '').toLowerCase().includes(search)
            )
        );
    }

    visits.sort((a, b) => {
        const da = (a.visitDate || '').localeCompare(b.visitDate || '');
        if (da !== 0) return da;
        const ta = (a.startTime || '').localeCompare(b.startTime || '');
        if (ta !== 0) return ta;
        return (a.assignedAsm?.asmId || '').localeCompare(b.assignedAsm?.asmId || '');
    });

    document.getElementById('visitCount').textContent = visits.length + ' visits shown';

    const grouped = groupEventsByDate(visits, dv => dv.visitDate);
    const eventsByDate = {};
    Object.keys(grouped).forEach(dateKey => {
        eventsByDate[dateKey] = grouped[dateKey].map(dv => {
            const d = dv.dealer || {};
            const a = dv.assignedAsm || {};
            const timeStr = dv.startTime
                ? dv.startTime.substring(0, 5) + (dv.endTime ? '–' + dv.endTime.substring(0, 5) : '')
                : '';
            return calEventBlock('dealer-e', `${a.asmId || 'ASM'} → ${d.dealerId || 'Dealer'}`, [
                timeStr,
                `${d.storeName || ''}${d.city ? ' · ' + d.city : ''}`,
                `${d.zone || ''} · ${d.tier || ''} · ${d.brand || ''}`
            ]);
        });
    });

    renderCalendarIntoContainer('dealerCalendar', eventsByDate, { highlightDate: filterDate });
}

function shortActivity(type) {
    const map = {
        WEEKLY_CLOSING: 'Weekly closing',
        DEALER_VISIT: 'Dealer visit',
        ZD_VISIT: 'ZD visit',
        NETWORK_PLANNING: 'Network plan',
        BTL_PLANNING: 'BTL plan',
        COMPETITION_ANALYSIS: 'Competition',
        TROUBLESHOOTING: 'Troubleshoot'
    };
    return map[type] || (type || '').replace(/_/g, ' ');
}

function renderChActivities() {
    if (!solutionData) return;
    const filterCh = document.getElementById('filterCh').value;
    const filterType = document.getElementById('filterChType').value;

    let activities = solutionData.chActivities || [];
    if (filterCh) activities = activities.filter(ca => ca.clusterHead && ca.clusterHead.chId === filterCh);
    if (filterType) activities = activities.filter(ca => ca.activityType === filterType);

    activities.sort((a, b) => {
        const chCmp = (a.clusterHead?.chId || '').localeCompare(b.clusterHead?.chId || '');
        if (chCmp !== 0) return chCmp;
        return (a.activityDate || '').localeCompare(b.activityDate || '');
    });

    const grouped = groupEventsByDate(activities, ca => ca.activityDate);
    const eventsByDate = {};
    Object.keys(grouped).forEach(dateKey => {
        eventsByDate[dateKey] = grouped[dateKey].map(ca => {
            const ch = ca.clusterHead || {};
            const asmId = ca.accompanyingAsm?.asmId;
            const dealerId = ca.targetDealer?.dealerId;
            const lines = [ch.name || ch.chId, shortActivity(ca.activityType)];
            if (ca.activityType === 'DEALER_VISIT') {
                if (asmId) lines.push('ASM ' + asmId);
                if (dealerId) lines.push('Dealer ' + dealerId);
            }
            return calEventBlock('ch-e', ch.chId || 'CH', lines);
        });
    });

    renderCalendarIntoContainer('chCalendar', eventsByDate, {});
}

function renderZdActivities() {
    if (!solutionData) return;
    const filterZd = document.getElementById('filterZd').value;
    const filterType = document.getElementById('filterZdType').value;

    let activities = solutionData.zdActivities || [];
    if (filterZd) activities = activities.filter(za => za.zonalDistributor && za.zonalDistributor.zdId === filterZd);
    if (filterType) activities = activities.filter(za => za.activityType === filterType);

    activities.sort((a, b) => {
        const zdCmp = (a.zonalDistributor?.zdId || '').localeCompare(b.zonalDistributor?.zdId || '');
        if (zdCmp !== 0) return zdCmp;
        return (a.activityDate || '').localeCompare(b.activityDate || '');
    });

    const grouped = groupEventsByDate(activities, za => za.activityDate);
    const eventsByDate = {};
    Object.keys(grouped).forEach(dateKey => {
        eventsByDate[dateKey] = grouped[dateKey].map(za => {
            const zd = za.zonalDistributor || {};
            const lines = [zd.name || zd.zdId, shortActivity(za.activityType), zd.brand || '', zd.zone || ''];
            if (za.activityType === 'DEALER_VISIT') {
                if (za.accompanyingAsm?.asmId) lines.push('ASM ' + za.accompanyingAsm.asmId);
                if (za.accompanyingCh?.chId) lines.push('CH ' + za.accompanyingCh.chId);
                if (za.targetDealer?.dealerId) lines.push('Dealer ' + za.targetDealer.dealerId);
            }
            return calEventBlock('zd-e', zd.zdId || 'ZD', lines);
        });
    });

    renderCalendarIntoContainer('zdCalendar', eventsByDate, {});
}

function renderRsmActivities() {
    if (!solutionData) return;
    const filterRsm = document.getElementById('filterRsm').value;
    const filterType = document.getElementById('filterRsmType').value;

    let activities = solutionData.rsmActivities || [];
    if (filterRsm) activities = activities.filter(ra => ra.rsm && ra.rsm.rsmId === filterRsm);
    if (filterType) activities = activities.filter(ra => ra.activityType === filterType);

    activities.sort((a, b) => {
        const rsmCmp = (a.rsm?.rsmId || '').localeCompare(b.rsm?.rsmId || '');
        if (rsmCmp !== 0) return rsmCmp;
        return (a.activityDate || '').localeCompare(b.activityDate || '');
    });

    const grouped = groupEventsByDate(activities, ra => ra.activityDate);
    const eventsByDate = {};
    Object.keys(grouped).forEach(dateKey => {
        eventsByDate[dateKey] = grouped[dateKey].map(ra => {
            const rsm = ra.rsm || {};
            const lines = [rsm.name || rsm.rsmId, shortActivity(ra.activityType), rsm.region || '', rsm.zone || ''];
            return calEventBlock('rsm-e', rsm.rsmId || 'RSM', lines);
        });
    });

    renderCalendarIntoContainer('rsmCalendar', eventsByDate, {});
}

// ======================================================================
// UI HELPERS
// ======================================================================

function getDayBadge(dateStr) {
    if (!dateStr) return '—';
    const d = new Date(dateStr + 'T00:00:00');
    const days = ['Sun', 'Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat'];
    const classes = ['', 'mon', 'tue', 'wed', 'thu', 'fri', 'sat'];
    const idx = d.getDay();
    return `<span class="badge-day ${classes[idx]}">${days[idx]}</span>`;
}

function getActivityBadge(type) {
    const map = {
        'WEEKLY_CLOSING': ['closing', '📋 Weekly Closing'],
        'DEALER_VISIT': ['dealer', '🏪 Dealer Visit'],
        'ZD_VISIT': ['zd', '📦 ZD Visit'],
        'NETWORK_PLANNING': ['network', '🌐 Network Planning'],
        'BTL_PLANNING': ['btl', '📣 BTL Planning'],
        'COMPETITION_ANALYSIS': ['competition', '🔍 Competition Analysis'],
        'TROUBLESHOOTING': ['btl', '🔧 Troubleshooting'],
    };
    const [cls, label] = map[type] || ['', type];
    return `<span class="badge-activity ${cls}">${label}</span>`;
}

function getWeekFromDate(dateStr) {
    if (!dateStr) return '?';
    const date = new Date(dateStr + 'T00:00:00');
    const dayOfMonth = date.getDate();
    return Math.floor((dayOfMonth - 1) / 7) + 1;
}

function switchTab(tab, btnEl) {
    document.querySelectorAll('.tab-btn').forEach(btn => btn.classList.remove('active'));
    document.querySelectorAll('.tab-panel').forEach(p => p.classList.remove('active'));
    document.getElementById('tab-' + tab).classList.add('active');
    if (btnEl && btnEl.classList) btnEl.classList.add('active');
}

function showLoading(text) {
    document.getElementById('loadingText').textContent = text || 'Loading...';
    document.getElementById('loadingOverlay').classList.add('active');
}

function hideLoading() {
    document.getElementById('loadingOverlay').classList.remove('active');
}

// ======================================================================
// ML Upload (Role-Based)
// ======================================================================

// Placeholder ML base URL. Update it to your backend ML gateway/prefix.
const ML_API_BASE = '/ml';

function showMlRole(role) {
    document.querySelectorAll('.ml-role-panel').forEach(p => p.classList.remove('active'));
    const panel = document.getElementById('mlRole-' + role);
    if (panel) panel.classList.add('active');

    document.querySelectorAll('.ml-role-tabs button').forEach(btn => {
        const r = btn.getAttribute('data-role');
        btn.classList.toggle('active', r === role);
    });
}

function uploadMl(role, feature, fileInputId, resultId) {
    return uploadMlWithExtra(role, feature, fileInputId, resultId, {});
}

function uploadMlWithExtra(role, feature, fileInputId, resultId, extraFields) {
    const resultEl = document.getElementById(resultId);
    if (!resultEl) return;

    const url = `${ML_API_BASE}/${role}/${feature}`;
    const fd = new FormData();

    if (extraFields) {
        Object.entries(extraFields).forEach(([k, v]) => {
            if (v === undefined || v === null) return;
            fd.append(k, String(v));
        });
    }

    if (fileInputId) {
        const fi = document.getElementById(fileInputId);
        if (fi && fi.files) {
            for (const f of fi.files) {
                // Backend can decide how it wants this key; 'files' is a common default.
                fd.append('files', f);
            }
        }
    }

    resultEl.textContent = 'Uploading...';

    fetch(url, {
        method: 'POST',
        body: fd
    })
        .then(async r => {
            const text = await r.text();
            try {
                const json = JSON.parse(text);
                resultEl.textContent = JSON.stringify(json, null, 2);
            } catch {
                resultEl.textContent = text || '(empty response)';
            }
        })
        .catch(err => {
            resultEl.textContent = 'Upload failed: ' + (err && err.message ? err.message : String(err));
        });
}

// ======================================================================
// CSV UPLOAD
// ======================================================================

const CSV_TYPES = [
    { key: 'dealer', label: 'Dealer Master', icon: '🏪' },
    { key: 'asm',    label: 'ASM',           icon: '👤' },
    { key: 'rsm',    label: 'RSM',           icon: '👥' },
    { key: 'ch',     label: 'Cluster Head',  icon: '👔' },
    { key: 'zd',     label: 'ZD Master',     icon: '📦' },
];

function initUploadPanel() {
    const container = document.getElementById('uploadRows');
    if (!container) return;
    container.innerHTML = CSV_TYPES.map(t => `
        <div class="upload-row" id="upload-row-${t.key}">
            <span class="status-dot pending" id="dot-${t.key}"></span>
            <span class="label">${t.icon} ${t.label}</span>
            <input type="file" accept=".csv" id="file-${t.key}" onchange="onFileSelected('${t.key}')">
            <button class="upload-btn" id="btn-upload-${t.key}" onclick="uploadCsv('${t.key}')" disabled>Upload</button>
            <span style="font-size:0.75rem;color:var(--text-secondary);min-width:80px" id="status-${t.key}">Sample data</span>
        </div>
    `).join('');
    // Check current upload status
    refreshUploadStatus();
}

function onFileSelected(type) {
    const fileInput = document.getElementById('file-' + type);
    const btn = document.getElementById('btn-upload-' + type);
    btn.disabled = !fileInput.files.length;
}

function uploadCsv(type) {
    const fileInput = document.getElementById('file-' + type);
    if (!fileInput.files.length) return;

    const file = fileInput.files[0];
    const btn = document.getElementById('btn-upload-' + type);
    const statusEl = document.getElementById('status-' + type);
    btn.disabled = true;
    statusEl.textContent = 'Uploading...';

    fetch('/sales-schedule/upload/' + type, {
        method: 'POST',
        headers: { 'Content-Type': 'application/octet-stream' },
        body: file
    })
    .then(r => r.json())
    .then(data => {
        if (data.status === 'UPLOADED') {
            statusEl.textContent = '✅ Uploaded (' + Math.round(data.sizeBytes / 1024) + ' KB)';
            statusEl.style.color = 'var(--accent-green)';
            document.getElementById('dot-' + type).className = 'status-dot uploaded';
        } else {
            statusEl.textContent = '❌ ' + (data.error || 'Failed');
            statusEl.style.color = 'var(--accent-red)';
        }
        btn.disabled = false;
    })
    .catch(err => {
        statusEl.textContent = '❌ Error';
        statusEl.style.color = 'var(--accent-red)';
        btn.disabled = false;
    });
}

function refreshUploadStatus() {
    fetch('/sales-schedule/upload-status')
        .then(r => r.json())
        .then(data => {
            CSV_TYPES.forEach(t => {
                const dot = document.getElementById('dot-' + t.key);
                const statusEl = document.getElementById('status-' + t.key);
                if (dot && statusEl) {
                    if (data[t.key]) {
                        dot.className = 'status-dot uploaded';
                        statusEl.textContent = '✅ Uploaded';
                        statusEl.style.color = 'var(--accent-green)';
                    } else {
                        dot.className = 'status-dot pending';
                        statusEl.textContent = 'Sample data';
                        statusEl.style.color = 'var(--text-secondary)';
                    }
                }
            });
        })
        .catch(() => {});
}

function clearUploads() {
    fetch('/sales-schedule/upload/clear', { method: 'DELETE' })
        .then(r => r.json())
        .then(() => {
            CSV_TYPES.forEach(t => {
                document.getElementById('file-' + t.key).value = '';
                document.getElementById('btn-upload-' + t.key).disabled = true;
            });
            refreshUploadStatus();
        });
}

// Initialize upload panel on page load
document.addEventListener('DOMContentLoaded', initUploadPanel);