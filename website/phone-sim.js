(function () {
  'use strict';

  var QUOTA_STEPS = [0, 10, 15, 30, 45];

  var DAYS = [
    { short: 'Dim', full: 'Dimanche' },
    { short: 'Lun', full: 'Lundi' },
    { short: 'Mar', full: 'Mardi' },
    { short: 'Mer', full: 'Mercredi' },
    { short: 'Jeu', full: 'Jeudi' },
    { short: 'Ven', full: 'Vendredi' },
    { short: 'Auj.', full: "Aujourd'hui" }
  ];

  var STATS_7D = {
    blocked: [
      { insta: 7, youtube: 5, tiktok: 3 },
      { insta: 5, youtube: 4, tiktok: 2 },
      { insta: 6, youtube: 4, tiktok: 2 },
      { insta: 4, youtube: 3, tiktok: 3 },
      { insta: 5, youtube: 5, tiktok: 2 },
      { insta: 5, youtube: 3, tiktok: 1 },
      { insta: 6, youtube: 5, tiktok: 3 }
    ],
    time: [
      { insta: 26, youtube: 18, tiktok: 14 },
      { insta: 19, youtube: 14, tiktok: 9 },
      { insta: 21, youtube: 12, tiktok: 10 },
      { insta: 16, youtube: 11, tiktok: 12 },
      { insta: 22, youtube: 17, tiktok: 11 },
      { insta: 20, youtube: 14, tiktok: 9 },
      { insta: 18, youtube: 12, tiktok: 9 }
    ],
    scrolls: [
      { insta: 36, youtube: 24, tiktok: 20 },
      { insta: 28, youtube: 20, tiktok: 15 },
      { insta: 29, youtube: 18, tiktok: 16 },
      { insta: 22, youtube: 17, tiktok: 18 },
      { insta: 30, youtube: 23, tiktok: 16 },
      { insta: 26, youtube: 19, tiktok: 13 },
      { insta: 24, youtube: 17, tiktok: 14 }
    ]
  };

  var state = {
    activeTab: 'blocker',
    apps: [
      {
        id: 'insta',
        name: 'Insta Reels',
        category: 'shorts',
        active: true,
        quotaMin: 0,
        usedMin: 0,
        statsKey: 'insta',
        blockedToday: 6,
        blockedWeek: 38,
        timeToday: 18,
        timeWeek: 142,
        scrollsToday: 24,
        scrollsWeek: 195
      },
      {
        id: 'youtube',
        name: 'YouTube Shorts',
        category: 'shorts',
        active: true,
        quotaMin: 15,
        usedMin: 3,
        statsKey: 'youtube',
        blockedToday: 5,
        blockedWeek: 29,
        timeToday: 12,
        timeWeek: 98,
        scrollsToday: 17,
        scrollsWeek: 138
      },
      {
        id: 'tiktok',
        name: 'TikTok',
        category: 'shorts',
        active: true,
        quotaMin: 0,
        usedMin: 0,
        statsKey: 'tiktok',
        blockedToday: 3,
        blockedWeek: 16,
        timeToday: 9,
        timeWeek: 74,
        scrollsToday: 14,
        scrollsWeek: 112
      },
      {
        id: 'brawl',
        name: 'Brawl Stars',
        category: 'games',
        active: true,
        quotaMin: 0,
        usedMin: 0,
        statsKey: null,
        blockedToday: 0,
        blockedWeek: 3,
        timeToday: 0,
        timeWeek: 22,
        scrollsToday: 0,
        scrollsWeek: 0
      },
      {
        id: 'coc',
        name: 'Clash of Clans',
        category: 'games',
        active: true,
        quotaMin: 0,
        usedMin: 0,
        statsKey: null,
        blockedToday: 0,
        blockedWeek: 2,
        timeToday: 0,
        timeWeek: 16,
        scrollsToday: 0,
        scrollsWeek: 0
      },
      {
        id: 'cr',
        name: 'Clash Royale',
        category: 'games',
        active: true,
        quotaMin: 0,
        usedMin: 0,
        statsKey: null,
        blockedToday: 0,
        blockedWeek: 1,
        timeToday: 0,
        timeWeek: 11,
        scrollsToday: 0,
        scrollsWeek: 0
      }
    ],
    stats: {
      metric: 'blocked',
      filter: 'all',
      selectedDay: 6,
      lastBlockLabel: 'il y a 12 min',
      bonusToday: 0,
      bonusByApp: {
        insta: 0,
        youtube: 0,
        tiktok: 0,
        brawl: 0,
        coc: 0,
        cr: 0
      }
    },
    focus: {
      openSection: 'routines',
      routines: [
        {
          id: 'work',
          title: 'Cours / Travail',
          meta: '08:30 - 12:00 | Lun - Ven',
          icons: ['insta', 'youtube', 'tiktok'],
          active: true,
          locksInsta: true
        },
        {
          id: 'afternoon',
          title: 'Après-midi',
          meta: '13:30 - 19:30 | Tous les jours',
          icons: ['insta', 'youtube'],
          active: false,
          locksInsta: false
        },
        {
          id: 'night',
          title: 'Nuit calme',
          meta: '23:30 - 09:00 | Tous les jours',
          icons: ['insta', 'youtube', 'tiktok', 'games'],
          active: false,
          locksInsta: false
        }
      ],
      pomodoro: {
        durationMin: 25,
        remainingSec: 25 * 60,
        running: false,
        intervalId: null
      }
    },
    toastTimer: null
  };

  function svgIcon(name, size) {
    var s = size || 18;
    var common = 'width="' + s + '" height="' + s + '" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"';

    switch (name) {
      case 'insta':
        return (
          '<svg ' + common + '>' +
          '<rect x="3" y="3" width="18" height="18" rx="5"></rect>' +
          '<circle cx="12" cy="12" r="4"></circle>' +
          '<circle cx="17.5" cy="6.5" r="0.9" fill="currentColor" stroke="none"></circle>' +
          '</svg>'
        );
      case 'youtube':
        return (
          '<svg ' + common + '>' +
          '<rect x="2.5" y="5" width="19" height="14" rx="4"></rect>' +
          '<polygon points="10,9 16,12 10,15" fill="currentColor" stroke="none"></polygon>' +
          '</svg>'
        );
      case 'tiktok':
        return (
          '<svg ' + common + '>' +
          '<path d="M14 4v10.5a3.5 3.5 0 1 1-2.6-3.4"></path>' +
          '<path d="M14 4c1 2.4 2.9 3.8 5.5 4"></path>' +
          '</svg>'
        );
      case 'brawl':
        return (
          '<svg ' + common + '>' +
          '<polygon points="12,3 14.8,8.8 21,9.7 16.5,14.1 17.6,20.3 12,17.3 6.4,20.3 7.5,14.1 3,9.7 9.2,8.8"></polygon>' +
          '</svg>'
        );
      case 'coc':
        return (
          '<svg ' + common + '>' +
          '<path d="M12 3l7 3v5.5c0 4.5-3 8.3-7 9.5-4-1.2-7-5-7-9.5V6l7-3z"></path>' +
          '<line x1="12" y1="9" x2="12" y2="15"></line>' +
          '<line x1="9" y1="12" x2="15" y2="12"></line>' +
          '</svg>'
        );
      case 'cr':
        return (
          '<svg ' + common + '>' +
          '<path d="M3.5 18h17v-9l-4.5 3.5L12 6l-4 6.5L3.5 9v9z"></path>' +
          '<line x1="4" y1="20.5" x2="20" y2="20.5"></line>' +
          '</svg>'
        );
      case 'games':
        return (
          '<svg ' + common + '>' +
          '<rect x="3" y="7" width="18" height="10" rx="5"></rect>' +
          '<line x1="8" y1="10.5" x2="8" y2="13.5"></line>' +
          '<line x1="6.5" y1="12" x2="9.5" y2="12"></line>' +
          '<circle cx="15.5" cy="11" r="0.9" fill="currentColor" stroke="none"></circle>' +
          '<circle cx="17.5" cy="13" r="0.9" fill="currentColor" stroke="none"></circle>' +
          '</svg>'
        );
      case 'lock':
        return (
          '<svg ' + common + '>' +
          '<rect x="5" y="11" width="14" height="10" rx="2"></rect>' +
          '<path d="M8 11V7a4 4 0 0 1 8 0v4"></path>' +
          '</svg>'
        );
      case 'chevron':
        return (
          '<svg ' + common + '>' +
          '<polyline points="6 9 12 15 18 9"></polyline>' +
          '</svg>'
        );
      default:
        return '';
    }
  }

  function escapeHtml(str) {
    return String(str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  function findApp(id) {
    for (var i = 0; i < state.apps.length; i++) {
      if (state.apps[i].id === id) return state.apps[i];
    }
    return null;
  }

  function isRoutineLockActiveFor(appId) {
    if (appId !== 'insta') return false;
    for (var i = 0; i < state.focus.routines.length; i++) {
      if (state.focus.routines[i].locksInsta && state.focus.routines[i].active) {
        return true;
      }
    }
    return false;
  }

  function isLockedByPomodoro() {
    return state.focus.pomodoro.running;
  }

  function isAppEffectivelyActive(app) {
    return isLockedByPomodoro() || isRoutineLockActiveFor(app.id) || app.active;
  }

  function getActiveCount() {
    var count = 0;
    for (var i = 0; i < state.apps.length; i++) {
      if (isAppEffectivelyActive(state.apps[i])) {
        count += 1;
      }
    }
    return count;
  }

  function emitInteract(source) {
    var activeCount = getActiveCount();
    window.dispatchEvent(
      new CustomEvent('shortblocker:demo-interact', {
        detail: {
          activeCount: activeCount,
          totalCount: state.apps.length,
          calm: activeCount > 0,
          source: source || 'sim'
        }
      })
    );
  }

  function showToast(message) {
    var toastEl = document.getElementById('sim-toast');
    if (!toastEl) return;

    if (state.toastTimer) {
      clearTimeout(state.toastTimer);
      state.toastTimer = null;
    }

    toastEl.textContent = message;
    toastEl.classList.add('is-visible');

    state.toastTimer = setTimeout(function () {
      toastEl.classList.remove('is-visible');
      state.toastTimer = null;
    }, 2600);
  }

  function formatDurationMMSS(totalSec) {
    var safe = Math.max(0, totalSec);
    var m = Math.floor(safe / 60);
    var s = safe % 60;
    return (m < 10 ? '0' : '') + m + ':' + (s < 10 ? '0' : '') + s;
  }

  function formatMetricValue(metric, val) {
    if (metric === 'time') return val + ' min';
    return String(val);
  }

  function renderSwitch(checked, label, attrs) {
    return (
      '<button type="button" class="app-switch" role="switch" aria-checked="' +
      (checked ? 'true' : 'false') +
      '" aria-label="' +
      escapeHtml(label) +
      '" ' +
      attrs +
      '>' +
      '<span class="app-switch-thumb" aria-hidden="true"></span>' +
      '</button>'
    );
  }

  function renderBlockerRow(app) {
    var lockedByPomo = isLockedByPomodoro();
    var lockedByRoutine = isRoutineLockActiveFor(app.id);
    var locked = lockedByPomo || lockedByRoutine;
    var checked = locked ? true : app.active;

    var subHtml = '';
    if (lockedByPomo) {
      subHtml = '<div class="app-row-sub is-locked">Verrouillé par Pomodoro</div>';
    } else if (lockedByRoutine) {
      subHtml = '<div class="app-row-sub is-locked">Déblocage dans 1h20</div>';
    } else if (app.quotaMin > 0) {
      var rem = Math.max(0, app.quotaMin - app.usedMin);
      subHtml =
        '<div class="app-row-sub is-quota">' +
        (rem > 0 ? 'Il reste ' + rem + ' min' : 'Temps écoulé') +
        '</div>';
    }

    var lockBadgeHtml = locked
      ? '<span class="app-lock-badge" title="Verrouillé" aria-label="Verrouillé">' +
        svgIcon('lock', 13) +
        '</span>'
      : '';

    return (
      '<div class="app-row">' +
      '<div class="app-row-icon">' + svgIcon(app.id, 18) + '</div>' +
      '<div class="app-row-info">' +
      '<div class="app-row-title">' + escapeHtml(app.name) + '</div>' +
      subHtml +
      '</div>' +
      lockBadgeHtml +
      renderSwitch(
        checked,
        'Bloquer ' + app.name,
        'data-app-toggle="' + escapeHtml(app.id) + '"'
      ) +
      '</div>'
    );
  }

  function renderBlockerPanel() {
    var panel = document.getElementById('sim-panel-blocker');
    if (!panel) return;

    var shorts = state.apps.filter(function (a) {
      return a.category === 'shorts';
    });
    var games = state.apps.filter(function (a) {
      return a.category === 'games';
    });

    var html =
      '<div class="app-section-label">VIDÉOS COURTES</div>' +
      '<div class="app-card app-list-card">' +
      shorts.map(renderBlockerRow).join('') +
      '</div>' +
      '<div class="app-section-label">JEUX</div>' +
      '<div class="app-card app-list-card">' +
      games.map(renderBlockerRow).join('') +
      '</div>';

    panel.innerHTML = html;
  }

  function getDayRecord(metric, dayIndex) {
    var base = STATS_7D[metric][dayIndex];
    var isToday = dayIndex === 6;
    var bonus = state.stats.bonusByApp;
    var addInsta = isToday && metric === 'blocked' ? bonus.insta : 0;
    var addYt = isToday && metric === 'blocked' ? bonus.youtube : 0;
    var addTikTok = isToday && metric === 'blocked' ? bonus.tiktok : 0;

    return {
      insta: base.insta + addInsta,
      youtube: base.youtube + addYt,
      tiktok: base.tiktok + addTikTok
    };
  }

  function renderStatsSvg(metric, filter, selectedDay) {
    var records = [];
    var maxVal = 1;
    var i;

    for (i = 0; i < 7; i++) {
      var rec = getDayRecord(metric, i);
      records.push(rec);
      if (filter === 'all') {
        maxVal = Math.max(maxVal, rec.insta, rec.youtube, rec.tiktok);
      } else {
        maxVal = Math.max(maxVal, rec[filter]);
      }
    }

    var niceMax = Math.ceil(maxVal / 5) * 5;
    if (niceMax < maxVal) niceMax = maxVal;
    if (niceMax === 0) niceMax = 5;

    var plotLeft = 26;
    var plotRight = 274;
    var plotTop = 12;
    var plotBottom = 114;
    var plotHeight = plotBottom - plotTop;
    var slotWidth = (plotRight - plotLeft) / 7;

    var parts = [];
    parts.push(
      '<svg class="stats-svg" viewBox="0 0 280 124" role="img" aria-label="Graphique d\'activité sur 7 jours">'
    );
    parts.push(
      '<defs>' +
      '<pattern id="sim-yt-hatch" width="5" height="5" patternTransform="rotate(45)" patternUnits="userSpaceOnUse">' +
      '<rect width="5" height="5" fill="#FFFFFF"></rect>' +
      '<line x1="0" y1="0" x2="0" y2="5" stroke="#000000" stroke-width="1.8"></line>' +
      '</pattern>' +
      '</defs>'
    );

    parts.push(
      '<line x1="' + plotLeft + '" y1="' + plotTop + '" x2="' + plotRight + '" y2="' + plotTop + '" stroke="#EAEAEA" stroke-width="1"></line>'
    );
    parts.push(
      '<line x1="' + plotLeft + '" y1="' + plotBottom + '" x2="' + plotRight + '" y2="' + plotBottom + '" stroke="#D4D4D4" stroke-width="1"></line>'
    );

    parts.push(
      '<text x="' + (plotLeft - 4) + '" y="' + (plotTop + 4) + '" text-anchor="end" font-size="8" font-family="JetBrains Mono, monospace" fill="#737373">' + niceMax + '</text>'
    );
    parts.push(
      '<text x="' + (plotLeft - 4) + '" y="' + plotBottom + '" text-anchor="end" font-size="8" font-family="JetBrains Mono, monospace" fill="#737373">0</text>'
    );

    var avgVal = 0;
    if (filter !== 'all') {
      var sum = 0;
      for (i = 0; i < 7; i++) {
        sum += records[i][filter];
      }
      avgVal = sum / 7;
    }

    for (i = 0; i < 7; i++) {
      var x0 = plotLeft + i * slotWidth;
      var cx = x0 + slotWidth / 2;
      var isSel = i === selectedDay;

      if (isSel) {
        parts.push(
          '<rect x="' + (x0 + 2).toFixed(1) + '" y="' + plotTop + '" width="' + (slotWidth - 4).toFixed(1) + '" height="' + plotHeight + '" rx="3" fill="#F7F7F7"></rect>'
        );
      }

      if (filter === 'all') {
        var bw = 7;
        var gap = 2;
        var groupW = bw * 3 + gap * 2;
        var startX = cx - groupW / 2;

        var hInsta = Math.max(2, (records[i].insta / niceMax) * plotHeight);
        var hYt = Math.max(2, (records[i].youtube / niceMax) * plotHeight);
        var hTt = Math.max(2, (records[i].tiktok / niceMax) * plotHeight);

        parts.push(
          '<rect x="' + startX.toFixed(1) + '" y="' + (plotBottom - hInsta).toFixed(1) + '" width="' + bw + '" height="' + hInsta.toFixed(1) + '" rx="1.5" fill="#000000"></rect>'
        );
        parts.push(
          '<rect x="' + (startX + bw + gap).toFixed(1) + '" y="' + (plotBottom - hYt).toFixed(1) + '" width="' + bw + '" height="' + hYt.toFixed(1) + '" rx="1.5" fill="url(#sim-yt-hatch)" stroke="#000000" stroke-width="1"></rect>'
        );
        parts.push(
          '<rect x="' + (startX + (bw + gap) * 2).toFixed(1) + '" y="' + (plotBottom - hTt).toFixed(1) + '" width="' + bw + '" height="' + hTt.toFixed(1) + '" rx="1.5" fill="#FFFFFF" stroke="#000000" stroke-width="1.2"></rect>'
        );
      } else {
        var singleW = 15;
        var val = records[i][filter];
        var hSingle = Math.max(2, (val / niceMax) * plotHeight);
        var fillAttr = 'fill="#000000"';
        if (filter === 'youtube') {
          fillAttr = 'fill="url(#sim-yt-hatch)" stroke="#000000" stroke-width="1.1"';
        } else if (filter === 'tiktok') {
          fillAttr = 'fill="#FFFFFF" stroke="#000000" stroke-width="1.4"';
        }
        parts.push(
          '<rect x="' + (cx - singleW / 2).toFixed(1) + '" y="' + (plotBottom - hSingle).toFixed(1) + '" width="' + singleW + '" height="' + hSingle.toFixed(1) + '" rx="2" ' + fillAttr + '></rect>'
        );
      }

      if (isSel) {
        parts.push(
          '<rect x="' + (cx - 10).toFixed(1) + '" y="' + (plotBottom + 3) + '" width="20" height="2" rx="1" fill="#000000"></rect>'
        );
      }

      parts.push(
        '<rect x="' + x0.toFixed(1) + '" y="0" width="' + slotWidth.toFixed(1) + '" height="122" fill="transparent" cursor="pointer" data-stats-day="' + i + '"></rect>'
      );
    }

    if (filter !== 'all') {
      var avgY = plotBottom - (avgVal / niceMax) * plotHeight;
      parts.push(
        '<line x1="' + plotLeft + '" y1="' + avgY.toFixed(1) + '" x2="' + plotRight + '" y2="' + avgY.toFixed(1) + '" stroke="#737373" stroke-width="1.2" stroke-dasharray="3 3"></line>'
      );
      parts.push(
        '<text x="' + (plotRight - 2) + '" y="' + Math.max(plotTop + 8, avgY - 4).toFixed(1) + '" text-anchor="end" font-size="8" font-family="JetBrains Mono, monospace" fill="#737373">Moy.</text>'
      );
    }

    parts.push('</svg>');
    return parts.join('');
  }

  function renderStatsPanel() {
    var panel = document.getElementById('sim-panel-stats');
    if (!panel) return;

    var metric = state.stats.metric;
    var filter = state.stats.filter;
    var selectedDay = state.stats.selectedDay;

    var blockedToday = 14 + state.stats.bonusToday;
    var blockedWeek = 89 + state.stats.bonusToday;

    var dayButtons = DAYS.map(function (d, idx) {
      return (
        '<button type="button" class="stats-day-btn' +
        (idx === selectedDay ? ' is-selected' : '') +
        '" data-stats-day="' + idx + '">' +
        d.short +
        '</button>'
      );
    }).join('');

    var rec = getDayRecord(metric, selectedDay);
    var dayTitle = DAYS[selectedDay].full;
    var detailText = '';
    var legendHtml = '';

    if (filter === 'all') {
      var totalDay = rec.insta + rec.youtube + rec.tiktok;
      detailText =
        dayTitle +
        ' : ' +
        formatMetricValue(metric, totalDay) +
        ' (Insta ' +
        formatMetricValue(metric, rec.insta) +
        ' | YouTube ' +
        formatMetricValue(metric, rec.youtube) +
        ' | TikTok ' +
        formatMetricValue(metric, rec.tiktok) +
        ')';

      legendHtml =
        '<div class="stats-legend">' +
        '<span class="stats-legend-item"><span class="stats-legend-swatch stats-legend-swatch--solid"></span>Insta</span>' +
        '<span class="stats-legend-item"><span class="stats-legend-swatch stats-legend-swatch--hatched"></span>YouTube</span>' +
        '<span class="stats-legend-item"><span class="stats-legend-swatch stats-legend-swatch--outline"></span>TikTok</span>' +
        '</div>';
    } else {
      var appLabel = filter === 'insta' ? 'Insta' : filter === 'youtube' ? 'YouTube' : 'TikTok';
      var sum7 = 0;
      for (var d = 0; d < 7; d++) {
        sum7 += getDayRecord(metric, d)[filter];
      }
      var avgStr = (sum7 / 7).toFixed(1).replace('.', ',');
      if (metric === 'time') avgStr += ' min';

      detailText =
        dayTitle +
        ' (' +
        appLabel +
        ') : ' +
        formatMetricValue(metric, rec[filter]);

      legendHtml =
        '<div class="stats-legend">' +
        '<span class="stats-legend-item">Moyenne 7j : ' + avgStr + '</span>' +
        '</div>';
    }

    var appRowsHtml = state.apps
      .map(function (app) {
        var bonus = state.stats.bonusByApp[app.id] || 0;
        var valToday = 0;
        var valWeek = 0;

        if (metric === 'blocked') {
          valToday = app.blockedToday + bonus;
          valWeek = app.blockedWeek + bonus;
        } else if (metric === 'time') {
          valToday = app.timeToday;
          valWeek = app.timeWeek;
        } else {
          valToday = app.scrollsToday;
          valWeek = app.scrollsWeek;
        }

        var countText =
          formatMetricValue(metric, valToday) +
          ' auj. / ' +
          formatMetricValue(metric, valWeek) +
          ' 7j';

        return (
          '<div class="app-row stats-app-row">' +
          '<div class="app-row-icon">' + svgIcon(app.id, 16) + '</div>' +
          '<div class="app-row-info"><div class="app-row-title">' + escapeHtml(app.name) + '</div></div>' +
          '<div class="stats-app-count">' + escapeHtml(countText) + '</div>' +
          '</div>'
        );
      })
      .join('');

    var html =
      '<div class="stats-kpi-grid">' +
      '<div class="app-card stats-kpi-card">' +
      '<div class="stats-kpi-label">BLOQUÉS AUJOURD\'HUI</div>' +
      '<div class="stats-kpi-value">' + blockedToday + '</div>' +
      '</div>' +
      '<div class="app-card stats-kpi-card">' +
      '<div class="stats-kpi-label">BLOQUÉS CETTE SEMAINE</div>' +
      '<div class="stats-kpi-value">' + blockedWeek + '</div>' +
      '</div>' +
      '</div>' +
      '<div class="app-card stats-meta-card">' +
      '<div class="stats-meta-col">' +
      '<div class="stats-meta-label">Heure de pic</div>' +
      '<div class="stats-meta-value">17h-18h</div>' +
      '</div>' +
      '<div class="stats-meta-divider" aria-hidden="true"></div>' +
      '<div class="stats-meta-col">' +
      '<div class="stats-meta-label">Dernier blocage</div>' +
      '<div class="stats-meta-value">' + escapeHtml(state.stats.lastBlockLabel) + '</div>' +
      '</div>' +
      '</div>' +
      '<div class="app-section-label">ACTIVITÉ - 7 JOURS</div>' +
      '<div class="app-card stats-chart-card">' +
      '<div class="stats-metric-tabs" role="group" aria-label="Métrique">' +
      '<button type="button" class="stats-metric-btn' + (metric === 'blocked' ? ' is-active' : '') + '" data-stats-metric="blocked">Bloqués</button>' +
      '<button type="button" class="stats-metric-btn' + (metric === 'time' ? ' is-active' : '') + '" data-stats-metric="time">Temps</button>' +
      '<button type="button" class="stats-metric-btn' + (metric === 'scrolls' ? ' is-active' : '') + '" data-stats-metric="scrolls">Scrolls</button>' +
      '</div>' +
      '<div class="stats-filter-row" role="group" aria-label="Application">' +
      '<button type="button" class="stats-filter-btn' + (filter === 'all' ? ' is-active' : '') + '" data-stats-filter="all">Tous</button>' +
      '<button type="button" class="stats-filter-btn' + (filter === 'insta' ? ' is-active' : '') + '" data-stats-filter="insta">Insta</button>' +
      '<button type="button" class="stats-filter-btn' + (filter === 'youtube' ? ' is-active' : '') + '" data-stats-filter="youtube">YouTube</button>' +
      '<button type="button" class="stats-filter-btn' + (filter === 'tiktok' ? ' is-active' : '') + '" data-stats-filter="tiktok">TikTok</button>' +
      '</div>' +
      '<div class="stats-chart-wrap">' + renderStatsSvg(metric, filter, selectedDay) + '</div>' +
      '<div class="stats-day-row">' + dayButtons + '</div>' +
      '<div class="stats-day-detail">' + escapeHtml(detailText) + '</div>' +
      legendHtml +
      '</div>' +
      '<div class="app-section-label">PAR APPLICATION</div>' +
      '<div class="app-card app-list-card">' + appRowsHtml + '</div>';

    panel.innerHTML = html;
  }

  function renderFocusPanel() {
    var panel = document.getElementById('sim-panel-focus');
    if (!panel) return;

    var open = state.focus.openSection;
    var routinesOpen = open === 'routines';
    var quotasOpen = open === 'quotas';
    var pomoOpen = open === 'pomodoro';

    var routinesHtml = state.focus.routines
      .map(function (r) {
        var miniIcons = r.icons
          .map(function (ic) {
            return '<span class="focus-routine-mini-icon">' + svgIcon(ic, 12) + '</span>';
          })
          .join('');
        return (
          '<div class="focus-routine-row">' +
          '<div class="app-row-info">' +
          '<div class="focus-routine-title">' + escapeHtml(r.title) + '</div>' +
          '<div class="focus-routine-meta">' + escapeHtml(r.meta) + '</div>' +
          '<div class="focus-routine-icons">' + miniIcons + '</div>' +
          '</div>' +
          renderSwitch(
            r.active,
            'Activer routine ' + r.title,
            'data-routine-toggle="' + escapeHtml(r.id) + '"'
          ) +
          '</div>'
        );
      })
      .join('');

    var setQuotaCount = 0;
    var quotasHtml = state.apps
      .map(function (app) {
        var isSet = app.quotaMin > 0;
        if (isSet) setQuotaCount += 1;
        var pillLabel = isSet ? app.quotaMin + ' min' : 'Aucune';
        var subLine = '';
        if (isSet) {
          subLine =
            '<div class="app-row-sub">Aujourd\'hui : ' +
            app.usedMin +
            ' / ' +
            app.quotaMin +
            ' min</div>';
        }
        return (
          '<div class="focus-quota-row">' +
          '<div class="app-row-icon">' + svgIcon(app.id, 16) + '</div>' +
          '<div class="app-row-info">' +
          '<div class="app-row-title">' + escapeHtml(app.name) + '</div>' +
          subLine +
          '</div>' +
          '<button type="button" class="focus-quota-pill' +
          (isSet ? ' is-set' : '') +
          '" data-quota-cycle="' +
          escapeHtml(app.id) +
          '">' +
          escapeHtml(pillLabel) +
          '</button>' +
          '</div>'
        );
      })
      .join('');

    var pomo = state.focus.pomodoro;
    var pomoDurations = [25, 60, 90]
      .map(function (min) {
        return (
          '<button type="button" class="focus-pomo-dur-btn' +
          (pomo.durationMin === min ? ' is-active' : '') +
          '" data-pomo-dur="' +
          min +
          '">' +
          min +
          ' min</button>'
        );
      })
      .join('');

    var html =
      '<div class="app-card focus-accordion' + (routinesOpen ? ' is-open' : '') + '" data-focus-acc="routines">' +
      '<div class="focus-acc-header" role="button" tabindex="0" aria-expanded="' + (routinesOpen ? 'true' : 'false') + '" data-acc-toggle="routines">' +
      '<div class="focus-acc-title-wrap">' +
      '<span class="focus-acc-title">ROUTINES</span>' +
      '<span class="focus-acc-badge">' + state.focus.routines.length + '</span>' +
      '</div>' +
      '<div class="focus-acc-actions">' +
      '<button type="button" class="focus-acc-add" aria-label="Ajouter une routine">+</button>' +
      '<span class="focus-acc-chevron" aria-hidden="true">' + svgIcon('chevron', 15) + '</span>' +
      '</div>' +
      '</div>' +
      '<div class="focus-acc-body"><div class="focus-acc-inner">' +
      routinesHtml +
      '</div></div>' +
      '</div>' +
      '<div class="app-card focus-accordion' + (quotasOpen ? ' is-open' : '') + '" data-focus-acc="quotas">' +
      '<div class="focus-acc-header" role="button" tabindex="0" aria-expanded="' + (quotasOpen ? 'true' : 'false') + '" data-acc-toggle="quotas">' +
      '<div class="focus-acc-title-wrap">' +
      '<span class="focus-acc-title">LIMITES QUOTIDIENNES</span>' +
      (setQuotaCount > 0 ? '<span class="focus-acc-badge">' + setQuotaCount + '</span>' : '') +
      '</div>' +
      '<div class="focus-acc-actions">' +
      '<span class="focus-acc-chevron" aria-hidden="true">' + svgIcon('chevron', 15) + '</span>' +
      '</div>' +
      '</div>' +
      '<div class="focus-acc-body"><div class="focus-acc-inner">' +
      quotasHtml +
      '</div></div>' +
      '</div>' +
      '<div class="app-card focus-accordion' + (pomoOpen ? ' is-open' : '') + '" data-focus-acc="pomodoro">' +
      '<div class="focus-acc-header" role="button" tabindex="0" aria-expanded="' + (pomoOpen ? 'true' : 'false') + '" data-acc-toggle="pomodoro">' +
      '<div class="focus-acc-title-wrap">' +
      '<span class="focus-acc-title">POMODORO</span>' +
      (pomo.running ? '<span class="focus-acc-badge">Actif</span>' : '') +
      '</div>' +
      '<div class="focus-acc-actions">' +
      '<span class="focus-acc-chevron" aria-hidden="true">' + svgIcon('chevron', 15) + '</span>' +
      '</div>' +
      '</div>' +
      '<div class="focus-acc-body"><div class="focus-acc-inner">' +
      '<div class="focus-pomo-durations">' + pomoDurations + '</div>' +
      '<div class="focus-pomo-timer" id="sim-pomo-timer">' + formatDurationMMSS(pomo.remainingSec) + '</div>' +
      '<button type="button" class="focus-pomo-cta' + (pomo.running ? ' is-running' : '') + '" id="sim-pomo-cta">' +
      (pomo.running ? 'Arrêter session' : 'Démarrer') +
      '</button>' +
      '<p class="focus-pomo-note">Verrouille toutes les cibles sans notification.</p>' +
      '</div></div>' +
      '</div>';

    panel.innerHTML = html;
  }

  function renderAllPanels() {
    renderBlockerPanel();
    renderStatsPanel();
    renderFocusPanel();
  }

  function switchTab(tabName) {
    if (tabName !== 'blocker' && tabName !== 'stats' && tabName !== 'focus') return;
    state.activeTab = tabName;

    var tabs = document.querySelectorAll('[data-sim-tab]');
    for (var i = 0; i < tabs.length; i++) {
      var btn = tabs[i];
      var isTarget = btn.getAttribute('data-sim-tab') === tabName;
      btn.classList.toggle('is-active', isTarget);
      btn.setAttribute('aria-selected', isTarget ? 'true' : 'false');
    }

    var panels = ['blocker', 'stats', 'focus'];
    for (var j = 0; j < panels.length; j++) {
      var pName = panels[j];
      var pEl = document.getElementById('sim-panel-' + pName);
      if (pEl) {
        pEl.hidden = pName !== tabName;
      }
    }

    emitInteract('tab:' + tabName);
  }

  function stopPomodoro(silent) {
    var pomo = state.focus.pomodoro;
    if (pomo.intervalId !== null) {
      clearInterval(pomo.intervalId);
      pomo.intervalId = null;
    }
    pomo.running = false;
    pomo.remainingSec = pomo.durationMin * 60;
    renderBlockerPanel();
    renderFocusPanel();
    if (!silent) {
      showToast('Session Pomodoro arrêtée');
    }
    emitInteract('pomodoro:stop');
  }

  function startPomodoro() {
    var pomo = state.focus.pomodoro;
    if (pomo.intervalId !== null) {
      clearInterval(pomo.intervalId);
    }
    pomo.running = true;
    pomo.remainingSec = pomo.durationMin * 60;
    state.stats.lastBlockLabel = "à l'instant";
    state.stats.bonusToday += 1;
    state.stats.bonusByApp.insta += 1;

    renderAllPanels();
    showToast('Pomodoro actif : toutes les cibles verrouillées');
    emitInteract('pomodoro:start');

    pomo.intervalId = setInterval(function () {
      pomo.remainingSec -= 1;
      var timerEl = document.getElementById('sim-pomo-timer');
      if (pomo.remainingSec <= 0) {
        stopPomodoro(true);
        showToast('Session Pomodoro terminée');
        return;
      }
      if (timerEl) {
        timerEl.textContent = formatDurationMMSS(pomo.remainingSec);
      }
    }, 1000);
  }

  function bindEvents(root) {
    var tabButtons = root.querySelectorAll('[data-sim-tab]');
    for (var i = 0; i < tabButtons.length; i++) {
      tabButtons[i].addEventListener('click', function () {
        switchTab(this.getAttribute('data-sim-tab'));
      });
    }

    var settingsBtn = document.getElementById('sim-settings-btn');
    if (settingsBtn) {
      settingsBtn.addEventListener('click', function () {
        showToast("Service d'accessibilité actif - traitement 100% local");
      });
    }

    root.addEventListener('click', function (e) {
      var target = e.target;

      var appToggle = target.closest('[data-app-toggle]');
      if (appToggle) {
        var appId = appToggle.getAttribute('data-app-toggle');
        var app = findApp(appId);
        if (!app) return;

        if (isLockedByPomodoro()) {
          showToast('Verrouillé pendant la session Pomodoro');
          return;
        }
        if (isRoutineLockActiveFor(appId)) {
          showToast('Verrouillé par routine active (1h20 restantes)');
          return;
        }

        app.active = !app.active;
        if (app.active) {
          state.stats.bonusToday += 1;
          state.stats.bonusByApp[app.id] = (state.stats.bonusByApp[app.id] || 0) + 1;
          state.stats.lastBlockLabel = "à l'instant";
          showToast(app.name + ' bloqué');
        } else {
          showToast(app.name + ' autorisé');
        }
        renderBlockerPanel();
        renderStatsPanel();
        emitInteract('blocker:' + app.id);
        return;
      }

      var metricBtn = target.closest('[data-stats-metric]');
      if (metricBtn) {
        state.stats.metric = metricBtn.getAttribute('data-stats-metric');
        renderStatsPanel();
        emitInteract('stats:metric');
        return;
      }

      var filterBtn = target.closest('[data-stats-filter]');
      if (filterBtn) {
        state.stats.filter = filterBtn.getAttribute('data-stats-filter');
        renderStatsPanel();
        emitInteract('stats:filter');
        return;
      }

      var dayBtn = target.closest('[data-stats-day]');
      if (dayBtn) {
        var dayIdx = parseInt(dayBtn.getAttribute('data-stats-day'), 10);
        if (!isNaN(dayIdx) && dayIdx >= 0 && dayIdx < 7) {
          state.stats.selectedDay = dayIdx;
          renderStatsPanel();
        }
        return;
      }

      var addBtn = target.closest('.focus-acc-add');
      if (addBtn) {
        e.stopPropagation();
        showToast("Création de routine disponible dans l'app Android");
        return;
      }

      var routineToggle = target.closest('[data-routine-toggle]');
      if (routineToggle) {
        var rId = routineToggle.getAttribute('data-routine-toggle');
        for (var r = 0; r < state.focus.routines.length; r++) {
          var item = state.focus.routines[r];
          if (item.id === rId) {
            item.active = !item.active;
            if (item.locksInsta) {
              showToast(
                item.active
                  ? 'Routine active : Insta Reels verrouillé'
                  : 'Routine désactivée : Insta Reels déverrouillé'
              );
            } else {
              showToast(
                item.title + (item.active ? ' activée' : ' désactivée')
              );
            }
            break;
          }
        }
        renderBlockerPanel();
        renderFocusPanel();
        emitInteract('routine:' + rId);
        return;
      }

      var quotaBtn = target.closest('[data-quota-cycle]');
      if (quotaBtn) {
        var qAppId = quotaBtn.getAttribute('data-quota-cycle');
        var qApp = findApp(qAppId);
        if (!qApp) return;

        var idx = QUOTA_STEPS.indexOf(qApp.quotaMin);
        var nextIdx = idx === -1 ? 1 : (idx + 1) % QUOTA_STEPS.length;
        qApp.quotaMin = QUOTA_STEPS[nextIdx];

        showToast(
          qApp.quotaMin > 0
            ? 'Limite ' + qApp.name + ' : ' + qApp.quotaMin + ' min'
            : 'Limite ' + qApp.name + ' supprimée'
        );
        renderBlockerPanel();
        renderFocusPanel();
        emitInteract('quota:' + qApp.id);
        return;
      }

      var durBtn = target.closest('[data-pomo-dur]');
      if (durBtn) {
        var mins = parseInt(durBtn.getAttribute('data-pomo-dur'), 10);
        if (isNaN(mins)) return;
        if (state.focus.pomodoro.running) {
          stopPomodoro(true);
        }
        state.focus.pomodoro.durationMin = mins;
        state.focus.pomodoro.remainingSec = mins * 60;
        renderFocusPanel();
        showToast('Durée Pomodoro réglée sur ' + mins + ' min');
        return;
      }

      var pomoCta = target.closest('#sim-pomo-cta');
      if (pomoCta) {
        if (state.focus.pomodoro.running) {
          stopPomodoro(false);
        } else {
          startPomodoro();
        }
        return;
      }

      var accToggle = target.closest('[data-acc-toggle]');
      if (accToggle) {
        var sec = accToggle.getAttribute('data-acc-toggle');
        state.focus.openSection = state.focus.openSection === sec ? null : sec;
        renderFocusPanel();
      }
    });

    root.addEventListener('keydown', function (e) {
      if (e.key !== 'Enter' && e.key !== ' ') return;
      var accToggle = e.target.closest('[data-acc-toggle]');
      if (!accToggle || e.target.closest('.focus-acc-add')) return;
      e.preventDefault();
      var sec = accToggle.getAttribute('data-acc-toggle');
      state.focus.openSection = state.focus.openSection === sec ? null : sec;
      renderFocusPanel();
    });
  }

  function init() {
    var root = document.getElementById('phone-sim');
    if (!root) return;

    renderAllPanels();
    bindEvents(root);
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init);
  } else {
    init();
  }
})();
