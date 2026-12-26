(function () {
  'use strict';

  var QUOTA_PRESETS = [0, 10, 15, 30, 45, 60];
  var WEEKDAYS_IDX = [0, 1, 2, 3, 4];
  var WEEKEND_IDX = [5, 6];
  var TODAY_DOW = 2; // Wednesday (Mercredi) for demo consistency
  var NERD_TAP_TARGET = 10;
  var NERD_TAP_WINDOW_MS = 900;
  var NERD_HOLD_MS = 1200;

  var I18N = {
    fr: {
      demoBadge: 'Démo',
      settingsAria: 'Paramètres',
      tabsAria: "Onglets de l'application",
      tabs: { blocker: 'Bloqueur', stats: 'Stats', focus: 'Focus' },
      secSpecial: 'VIDÉOS & FLUX',
      secApps: 'APPLICATIONS',
      emptyApps: 'Aucune application ajoutée pour le moment.',
      manageApps: '+ Ajouter / Gérer les applications',
      bulkEnable: 'Tout activer',
      bulkDisable: 'Tout désactiver',
      bulkSettingsCd: 'Configurer les cibles du bouton rapide',
      bulkSettingsTitle: 'Cibles du bouton rapide',
      bulkSettingsSub: 'Choisissez quels volets sont concernés par Tout activer / Tout désactiver.',
      bulkNoneSelected: "Aucun volet sélectionné pour l'action rapide.",
      bulkLockedOne: '1 volet est resté verrouillé (focus, routine ou quota actif).',
      bulkLockedMany: '{n} volets sont restés verrouillés (focus, routine ou quota actif).',
      bulkAllEnabled: 'Toutes les cibles sélectionnées activées',
      bulkAllDisabled: 'Cibles déverrouillées désactivées',
      selectAll: 'Tout sélectionner',
      deselectAll: 'Tout désélectionner',
      focusBanner: 'Mode Focus actif - fin dans {t}',
      lockedPomo: 'Verrouillé par Pomodoro',
      lockedRoutine: 'Déblocage dans 1h20',
      quotaExhausted: 'Temps écoulé',
      quotaRemaining: 'Il reste {m} min',
      versionUpToDate: 'v1.2.1 - À jour',
      changelogTitle: 'Nouveautés de la mise à jour',
      changelogCd: 'Voir les nouveautés',
      changelogItems: [
        '5 thèmes raffinés avec aperçu miniature (Studio Clair, Papier Éditorial, Charbon OLED, Ardoise Nordique, Forêt Sombre)',
        "Refonte de l'écran Analyse détaillée (distribution 24h sur 7 jours glissants, moyennes par jour)",
        'Série de protection avec période de grâce de 30 minutes (ex. app bancaire)',
        'Option de suivi passif temps/scrolls (désactivée par défaut pour préserver la batterie)',
        'Boîte de divulgation préalable Accessibilité et finitions UI/UX / TalkBack',
        "Sélecteur d'applications amélioré, vidéos YouTube longues, quotas par jour et langue FR/EN"
      ],
      ytVideosName: 'YouTube Vidéos',
      ytVideosShort: 'YT Vidéos',
      ytShortsShort: 'YT Shorts',
      pickerTitle: 'Choisir des applications',
      pickerSearch: 'Rechercher une application...',
      pickerEmpty: 'Aucune application correspondante.',
      pickerCount: '{n} sélectionnée(s)',
      clearSearchAria: 'Effacer la recherche',
      done: 'Terminer',
      close: 'Fermer',
      save: 'Enregistrer',
      cancel: 'Annuler',
      apply: 'Appliquer',
      open: 'Ouvrir',
      reset: 'Réinitialiser',
      settingsTitle: 'Paramètres',
      serviceLabel: "Service d'accessibilité",
      serviceActive: 'Actif',
      serviceBtn: 'Paramètres',
      serviceToast: "Service d'accessibilité actif - 100 % local, désactivable à tout moment",
      customLabel: 'Personnalisation',
      versionLabel: 'Version',
      statsLabel: 'Statistiques',
      feedbackAction: 'Proposer un feedback',
      resetTitle: 'Réinitialiser les stats ?',
      resetMsg: "Tous les compteurs et l'historique local seront remis à zéro.",
      resetDone: 'Statistiques réinitialisées',
      customTitle: 'Personnalisation',
      customThemes: 'THÈMES RAFFINÉS',
      customLang: 'LANGUE',
      customVis: 'CIBLES ET VISIBILITÉ',
      customVisNote: 'Masquer une cible intégrée désactive aussi son blocage manuel.',
      customVisLocked: 'Verrouillée par une règle Focus active',
      customStats: 'GRAPHIQUES ET FILTRES STATS',
      customStatsHint: 'Choisissez les cibles affichées dans les graphiques et filtres Stats.',
      customReset: "Réinitialiser l'affichage par défaut",
      customResetToast: 'Affichage réinitialisé par défaut',
      themeActive: 'Actif',
      themes: {
        pure_light: 'Studio Clair',
        e_ink_paper: 'Papier Éditorial',
        oled_dark: 'Charbon OLED',
        minimal_slate: 'Ardoise Nordique',
        deep_forest: 'Forêt Sombre'
      },
      statsKpi: {
        blocked: ['BLOQUÉS AUJ.', 'BLOQUÉS 7 JOURS'],
        time: ['TEMPS AUJ.', 'TEMPS 7 JOURS'],
        scrolls: ['SCROLLS AUJ.', 'SCROLLS 7 JOURS']
      },
      statsPeakLabel: 'Heure de pic',
      statsLastLabel: {
        blocked: 'Dernier blocage',
        time: 'Dernière session',
        scrolls: 'Dernier scroll'
      },
      statsSec7d: 'ACTIVITÉ - 7 JOURS',
      statsSecByApp: 'PAR APPLICATION',
      statsMetrics: { blocked: 'Bloqués', time: 'Temps', scrolls: 'Scrolls' },
      statsAll: 'Tous',
      statsAvg: 'Moy.',
      statsAvg7d: 'Moyenne 7j : {v}',
      statsChartAria: 'Graphique sur 7 jours',
      statsMetricsAria: 'Métrique statistique',
      statsFiltersAria: 'Filtrer par application',
      statsOthersOne: '+1 autre',
      statsOthersMany: '+{n} autres',
      statsTodayShort: 'Auj.',
      statsTodayFull: "Aujourd'hui",
      statsAppPeriod: '{t} auj. / {w} 7j',
      statsPeakRange: '17h-18h',
      statsJustNow: "à l'instant",
      statsMinsAgo: 'il y a 12 min',
      statsNoData: 'Aucune donnée enregistrée.',
      statsAllHidden: 'Toutes les cibles sont masquées dans Stats. Réactivez-les dans Paramètres > Personnalisation.',
      statsNerdHint: 'Astuce : 10 clics rapides ou appui long sur Stats',
      daysShortChart: ['Jeu', 'Ven', 'Sam', 'Dim', 'Lun', 'Mar', 'Auj.'],
      daysFullChart: ['Jeudi', 'Vendredi', 'Samedi', 'Dimanche', 'Lundi', 'Mardi', "Aujourd'hui"],
      dowShort: ['Lun', 'Mar', 'Mer', 'Jeu', 'Ven', 'Sam', 'Dim'],
      focusRoutines: 'ROUTINES',
      focusLimits: 'LIMITES QUOTIDIENNES',
      focusPomo: 'POMODORO',
      focusPomoActive: 'Actif',
      focusPomoStart: 'Démarrer',
      focusPomoStop: 'Arrêter',
      focusPomoNote: 'Verrouille toutes les cibles sans notification.',
      focusLimitNone: 'Aucune',
      focusLimitPerDayBadge: 'Par jour',
      focusLimitConsumed: "Aujourd'hui : {u} min / {l} min",
      focusLimitTodayOff: "Aucune limite aujourd'hui (par jour)",
      focusLimitSubtitle: 'Limite quotidienne',
      focusLimitModeUniform: 'Tous les jours',
      focusLimitModePerDay: 'Par jour',
      focusLimitDayGroup: 'JOUR OU GROUPE',
      focusLimitWeekdays: 'Lun - Ven',
      focusLimitWeekend: 'Sam - Dim',
      focusLimitPresets: 'DURÉES RAPIDES',
      focusLimitCustomPlaceholder: 'Minutes (1-600)',
      focusRoutineNew: 'Nouvelle routine',
      focusRoutineEdit: 'Modifier la routine',
      focusRoutineName: 'Nom',
      focusRoutineSlot: 'Créneau',
      focusRoutineApps: 'APPLICATIONS',
      focusRoutineDeleted: 'Routine supprimée',
      focusRoutineSaved: 'Routine enregistrée',
      deleteAction: 'Supprimer',
      toastBlocked: 'Bloqueur {app} activé',
      toastAllowed: '{app} autorisé',
      toastQuotaLeft: "{app} : encore {m} min aujourd'hui",
      toastQuotaOut: '{app} bloqué - Temps écoulé',
      toastLockedPomo: 'Verrouillé pendant la session Pomodoro',
      toastLockedRoutine: 'Bloqueur {app} activé - fin dans 1h20',
      toastPomoStart: 'Pomodoro actif : toutes les cibles verrouillées',
      toastPomoStop: 'Session Pomodoro arrêtée',
      toastPomoDur: 'Durée Pomodoro réglée sur {m} min',
      toastLimitSaved: 'Limite {app} enregistrée',
      toastAppAdded: '{app} ajoutée au bloqueur',
      toastAppRemoved: '{app} retirée du bloqueur',
      toastTheme: 'Thème : {name}',
      nerdTitle: 'Analyse détaillée',
      nerdSecHourly: 'DISTRIBUTION 24H',
      nerdChartAria: 'Distribution sur 24 heures',
      nerdPeak: 'Pic : {p}',
      nerdTotal: 'Total : {t}',
      nerdSelectedHour: 'Sélection {h} : {v}',
      nerdHeatmap: 'Heatmap horaire',
      nerdHeatLegend: 'faible -> fort',
      nerdSecMetrics: 'MÉTRIQUES AVANCÉES',
      nerdScrollSpeed: 'VITESSE DE SCROLL (/MIN)',
      nerdImpulsivity: "INDICE D'IMPULSIVITÉ",
      nerdBursts: 'Relances rapides (< 5 min) : {n}',
      nerdPeakShare: 'Sur heure de pic : {p} %',
      nerdWdWe: 'Semaine vs week-end',
      nerdWdWeRatio: 'WE x{r}',
      nerdWeekday: 'SEMAINE',
      nerdWeekend: 'WEEK-END',
      nerdSecInsights: 'DONNÉES CROISÉES & ANALYSES',
      nerdProtected: 'TEMPS PROTÉGÉ ESTIMÉ (7J)',
      nerdProtectedBasis: 'Estimation : 3 min gagnées par blocage.',
      nerdTimeShare: 'Part de temps par cible',
      nerdTransfers: "Reports d'usage observés",
      nerdTransferRow: 'Fort : {h} / Faible : {l} (x{x})'
    },
    en: {
      demoBadge: 'Demo',
      settingsAria: 'Settings',
      tabsAria: 'Application tabs',
      tabs: { blocker: 'Blocker', stats: 'Stats', focus: 'Focus' },
      secSpecial: 'VIDEOS & FEEDS',
      secApps: 'APPLICATIONS',
      emptyApps: 'No custom application added yet.',
      manageApps: '+ Add / Manage applications',
      bulkEnable: 'Enable all',
      bulkDisable: 'Disable all',
      bulkSettingsCd: 'Configure quick toggle targets',
      bulkSettingsTitle: 'Quick toggle targets',
      bulkSettingsSub: 'Choose which targets are affected by Enable all / Disable all.',
      bulkNoneSelected: 'No target selected for quick toggle.',
      bulkLockedOne: '1 target remained locked (active focus, routine or quota).',
      bulkLockedMany: '{n} targets remained locked (active focus, routine or quota).',
      bulkAllEnabled: 'All selected targets enabled',
      bulkAllDisabled: 'Unlocked targets disabled',
      selectAll: 'Select all',
      deselectAll: 'Deselect all',
      focusBanner: 'Focus mode active - ends in {t}',
      lockedPomo: 'Locked by Pomodoro',
      lockedRoutine: 'Unlocks in 1h20',
      quotaExhausted: "Time's up",
      quotaRemaining: '{m} min left',
      versionUpToDate: 'v1.2.1 - Up to date',
      changelogTitle: "What's new",
      changelogCd: "View what's new",
      changelogItems: [
        '5 refined themes with miniature UI previews (Pure Studio, Editorial Paper, OLED Charcoal, Nordic Slate, Deep Forest)',
        'Overhauled Detailed insights screen with rolling 7-day 24h distribution and daily averages',
        'Protection streak with 30-minute grace period for brief pauses (e.g. banking apps)',
        'Optional passive tracking toggle (off by default for strict battery standby)',
        'Prominent Accessibility disclosure dialog and UI/UX accessibility polish',
        'Enhanced app picker, YouTube long-form toggle, per-day quotas, and FR/EN language'
      ],
      ytVideosName: 'YouTube Videos',
      ytVideosShort: 'YT Videos',
      ytShortsShort: 'YT Shorts',
      pickerTitle: 'Select applications',
      pickerSearch: 'Search an application...',
      pickerEmpty: 'No matching application found.',
      pickerCount: '{n} selected',
      clearSearchAria: 'Clear search',
      done: 'Done',
      close: 'Close',
      save: 'Save',
      cancel: 'Cancel',
      apply: 'Apply',
      open: 'Open',
      reset: 'Reset',
      settingsTitle: 'Settings',
      serviceLabel: 'Accessibility service',
      serviceActive: 'Active',
      serviceBtn: 'Settings',
      serviceToast: 'Accessibility service active - 100% local, toggleable anytime',
      customLabel: 'Customization',
      versionLabel: 'Version',
      statsLabel: 'Statistics',
      feedbackAction: 'Send feedback',
      resetTitle: 'Reset stats?',
      resetMsg: 'All counters and local history will be reset to zero.',
      resetDone: 'Statistics reset',
      customTitle: 'Customization',
      customThemes: 'REFINED THEMES',
      customLang: 'LANGUAGE',
      customVis: 'TARGETS & VISIBILITY',
      customVisNote: 'Hiding a built-in target also disables its manual blocking.',
      customVisLocked: 'Locked by active Focus rule',
      customStats: 'STATS CHARTS & FILTERS',
      customStatsHint: 'Choose which targets appear in Stats charts and filters.',
      customReset: 'Reset display to defaults',
      customResetToast: 'Display reset to defaults',
      themeActive: 'Active',
      themes: {
        pure_light: 'Pure Studio',
        e_ink_paper: 'Editorial Paper',
        oled_dark: 'OLED Charcoal',
        minimal_slate: 'Nordic Slate',
        deep_forest: 'Deep Forest'
      },
      statsKpi: {
        blocked: ['BLOCKED TODAY', 'BLOCKED 7 DAYS'],
        time: ['TIME TODAY', 'TIME 7 DAYS'],
        scrolls: ['SCROLLS TODAY', 'SCROLLS 7 DAYS']
      },
      statsPeakLabel: 'Peak hour',
      statsLastLabel: {
        blocked: 'Last block',
        time: 'Last session',
        scrolls: 'Last scroll'
      },
      statsSec7d: 'ACTIVITY - 7 DAYS',
      statsSecByApp: 'BY APP',
      statsMetrics: { blocked: 'Blocked', time: 'Time', scrolls: 'Scrolls' },
      statsAll: 'All',
      statsAvg: 'Avg.',
      statsAvg7d: '7d average: {v}',
      statsChartAria: '7-day chart',
      statsMetricsAria: 'Statistics metric',
      statsFiltersAria: 'Filter by application',
      statsOthersOne: '+1 more',
      statsOthersMany: '+{n} more',
      statsTodayShort: 'Today',
      statsTodayFull: 'Today',
      statsAppPeriod: '{t} today / {w} 7d',
      statsPeakRange: '17:00-18:00',
      statsJustNow: 'just now',
      statsMinsAgo: '12 min ago',
      statsNoData: 'No recorded activity.',
      statsAllHidden: 'All targets are hidden in Stats. Re-enable them in Settings > Customization.',
      statsNerdHint: 'Tip: 10 quick taps or long press on Stats',
      daysShortChart: ['Thu', 'Fri', 'Sat', 'Sun', 'Mon', 'Tue', 'Today'],
      daysFullChart: ['Thursday', 'Friday', 'Saturday', 'Sunday', 'Monday', 'Tuesday', 'Today'],
      dowShort: ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'],
      focusRoutines: 'ROUTINES',
      focusLimits: 'DAILY LIMITS',
      focusPomo: 'POMODORO',
      focusPomoActive: 'Active',
      focusPomoStart: 'Start',
      focusPomoStop: 'Stop',
      focusPomoNote: 'Locks all targets without notifications.',
      focusLimitNone: 'None',
      focusLimitPerDayBadge: 'By day',
      focusLimitConsumed: 'Today: {u} min / {l} min',
      focusLimitTodayOff: 'No limit today (by day)',
      focusLimitSubtitle: 'Daily limit',
      focusLimitModeUniform: 'Every day',
      focusLimitModePerDay: 'By day',
      focusLimitDayGroup: 'DAY OR GROUP',
      focusLimitWeekdays: 'Mon - Fri',
      focusLimitWeekend: 'Sat - Sun',
      focusLimitPresets: 'QUICK DURATIONS',
      focusLimitCustomPlaceholder: 'Minutes (1-600)',
      focusRoutineNew: 'New routine',
      focusRoutineEdit: 'Edit routine',
      focusRoutineName: 'Name',
      focusRoutineSlot: 'Schedule',
      focusRoutineApps: 'APPLICATIONS',
      focusRoutineDeleted: 'Routine deleted',
      focusRoutineSaved: 'Routine saved',
      deleteAction: 'Delete',
      toastBlocked: '{app} blocker active',
      toastAllowed: '{app} allowed',
      toastQuotaLeft: '{app}: {m} min left today',
      toastQuotaOut: "{app} blocked - Time's up",
      toastLockedPomo: 'Locked during Pomodoro session',
      toastLockedRoutine: '{app} blocker active - ends in 1h20',
      toastPomoStart: 'Pomodoro active: all targets locked',
      toastPomoStop: 'Pomodoro session stopped',
      toastPomoDur: 'Pomodoro duration set to {m} min',
      toastLimitSaved: '{app} limit saved',
      toastAppAdded: '{app} added to blocker',
      toastAppRemoved: '{app} removed from blocker',
      toastTheme: 'Theme: {name}',
      nerdTitle: 'Detailed insights',
      nerdSecHourly: '24H DISTRIBUTION',
      nerdChartAria: '24-hour distribution',
      nerdPeak: 'Peak: {p}',
      nerdTotal: 'Total: {t}',
      nerdSelectedHour: 'Selected {h}: {v}',
      nerdHeatmap: 'Hourly heatmap',
      nerdHeatLegend: 'low -> high',
      nerdSecMetrics: 'ADVANCED METRICS',
      nerdScrollSpeed: 'SCROLL SPEED (/MIN)',
      nerdImpulsivity: 'IMPULSIVITY INDEX',
      nerdBursts: 'Rapid bursts (< 5 min): {n}',
      nerdPeakShare: 'Peak share: {p}%',
      nerdWdWe: 'Weekday vs weekend',
      nerdWdWeRatio: 'WE {r}x',
      nerdWeekday: 'WEEKDAY',
      nerdWeekend: 'WEEKEND',
      nerdSecInsights: 'CROSS-DATA & INSIGHTS',
      nerdProtected: 'ESTIMATED PROTECTED TIME (7D)',
      nerdProtectedBasis: 'Estimate: 3 min saved per block.',
      nerdTimeShare: 'Time share by target',
      nerdTransfers: 'Observed usage transfers',
      nerdTransferRow: 'High: {h} / Low: {l} ({x}x)'
    }
  };

  var THEME_META = [
    {
      id: 'pure_light',
      bg: '#F5F5F3',
      surface: '#FFFFFF',
      border: '#D4D4CE',
      ink: '#111111',
      muted: '#555550',
      primary: '#111111',
      onPrimary: '#FFFFFF',
      barSecondary: '#555550',
      barMuted: '#DCDCD6'
    },
    {
      id: 'e_ink_paper',
      bg: '#EFE9DD',
      surface: '#FAF7F0',
      border: '#D4C9B5',
      ink: '#1E1B18',
      muted: '#5C5347',
      primary: '#8C3B2B',
      onPrimary: '#FAF7F0',
      barSecondary: '#5C5347',
      barMuted: '#D8CEBC'
    },
    {
      id: 'oled_dark',
      bg: '#000000',
      surface: '#121214',
      border: '#26262A',
      ink: '#F2F2F5',
      muted: '#9D9DA6',
      primary: '#F4F4F6',
      onPrimary: '#0A0A0C',
      barSecondary: '#9D9DA6',
      barMuted: '#26262A'
    },
    {
      id: 'minimal_slate',
      bg: '#10161E',
      surface: '#19222E',
      border: '#2B394B',
      ink: '#EBF0F6',
      muted: '#9AA9BC',
      primary: '#8FB8DE',
      onPrimary: '#0C141D',
      barSecondary: '#6B89A8',
      barMuted: '#283546'
    },
    {
      id: 'deep_forest',
      bg: '#0E1411',
      surface: '#161F1B',
      border: '#27372E',
      ink: '#ECF1ED',
      muted: '#9AB0A2',
      primary: '#8BB89C',
      onPrimary: '#0B130F',
      barSecondary: '#668A74',
      barMuted: '#25342C'
    }
  ];

  var SPECIAL_TARGETS = [
    {
      id: 'insta',
      name: 'Insta Reels',
      shortName: 'Insta',
      supportsScrolls: true,
      defaultManual: true,
      usedMin: 0,
      blocked7d: [7, 5, 6, 4, 5, 5, 6],
      time7d: [24, 18, 20, 15, 21, 19, 17],
      scrolls7d: [36, 28, 29, 22, 30, 26, 24]
    },
    {
      id: 'yt_shorts',
      name: 'YouTube Shorts',
      shortNameKey: 'ytShortsShort',
      supportsScrolls: true,
      defaultManual: false,
      usedMin: 3,
      blocked7d: [5, 4, 4, 3, 5, 3, 5],
      time7d: [16, 13, 12, 11, 16, 14, 12],
      scrolls7d: [24, 20, 18, 17, 23, 19, 17]
    },
    {
      id: 'yt_videos',
      nameKey: 'ytVideosName',
      shortNameKey: 'ytVideosShort',
      supportsScrolls: false,
      defaultManual: false,
      usedMin: 6,
      blocked7d: [1, 2, 1, 2, 1, 1, 2],
      time7d: [14, 18, 11, 22, 15, 16, 10],
      scrolls7d: [0, 0, 0, 0, 0, 0, 0]
    },
    {
      id: 'tiktok',
      name: 'TikTok',
      shortName: 'TikTok',
      supportsScrolls: true,
      defaultManual: true,
      usedMin: 0,
      blocked7d: [3, 2, 2, 3, 2, 1, 3],
      time7d: [14, 9, 10, 12, 11, 9, 9],
      scrolls7d: [20, 15, 16, 18, 16, 13, 14]
    }
  ];

  var APP_CATALOG = [
    {
      id: 'brawl',
      name: 'Brawl Stars',
      pkg: 'com.supercell.brawlstars',
      usedMin: 0,
      blocked7d: [1, 0, 1, 1, 0, 1, 1],
      time7d: [8, 0, 12, 14, 6, 10, 8]
    },
    {
      id: 'coc',
      name: 'Clash of Clans',
      pkg: 'com.supercell.clashofclans',
      usedMin: 0,
      blocked7d: [0, 1, 0, 1, 0, 1, 0],
      time7d: [5, 7, 4, 9, 4, 6, 3]
    },
    {
      id: 'cr',
      name: 'Clash Royale',
      pkg: 'com.supercell.clashroyale',
      usedMin: 5,
      blocked7d: [1, 1, 0, 1, 1, 0, 1],
      time7d: [9, 8, 6, 11, 7, 5, 5]
    },
    {
      id: 'discord',
      name: 'Discord',
      pkg: 'com.discord',
      usedMin: 11,
      blocked7d: [0, 1, 1, 2, 1, 1, 1],
      time7d: [12, 14, 16, 20, 15, 14, 11]
    },
    {
      id: 'facebook',
      name: 'Facebook',
      pkg: 'com.facebook.katana',
      usedMin: 4,
      blocked7d: [1, 0, 1, 1, 0, 1, 1],
      time7d: [7, 5, 8, 10, 6, 7, 4]
    },
    {
      id: 'netflix',
      name: 'Netflix',
      pkg: 'com.netflix.mediaclient',
      usedMin: 0,
      blocked7d: [0, 0, 1, 1, 0, 1, 0],
      time7d: [0, 15, 25, 30, 0, 20, 0]
    },
    {
      id: 'reddit',
      name: 'Reddit',
      pkg: 'com.reddit.frontpage',
      usedMin: 12,
      blocked7d: [2, 1, 2, 2, 1, 2, 2],
      time7d: [14, 11, 16, 18, 12, 15, 12]
    },
    {
      id: 'snapchat',
      name: 'Snapchat',
      pkg: 'com.snapchat.android',
      usedMin: 7,
      blocked7d: [1, 2, 1, 1, 2, 1, 1],
      time7d: [9, 12, 8, 11, 10, 9, 7]
    },
    {
      id: 'twitch',
      name: 'Twitch',
      pkg: 'tv.twitch.android.app',
      usedMin: 9,
      blocked7d: [0, 1, 1, 2, 1, 1, 1],
      time7d: [10, 14, 18, 24, 12, 15, 9]
    },
    {
      id: 'x',
      name: 'X',
      pkg: 'com.twitter.android',
      usedMin: 8,
      blocked7d: [2, 1, 2, 1, 2, 1, 2],
      time7d: [11, 9, 13, 10, 12, 8, 8]
    }
  ];

  var HOURLY_BASE = {
    blocked: [1, 0, 0, 0, 0, 0, 1, 2, 4, 3, 2, 3, 6, 4, 3, 4, 6, 11, 9, 6, 5, 7, 5, 2],
    time: [4, 0, 0, 0, 0, 0, 3, 8, 14, 10, 7, 11, 22, 16, 12, 15, 24, 38, 31, 22, 18, 25, 19, 8],
    scrolls: [5, 0, 0, 0, 0, 0, 4, 12, 22, 14, 9, 15, 34, 24, 16, 21, 35, 58, 46, 33, 28, 39, 27, 11]
  };

  function makeUniformSchedule(minutes) {
    return { isPerDay: false, uniform: minutes, perDay: [minutes, minutes, minutes, minutes, minutes, minutes, minutes] };
  }

  function makePerDaySchedule(arr) {
    return { isPerDay: true, uniform: arr[TODAY_DOW] || 0, perDay: arr.slice() };
  }

  var state = {
    lang: 'fr',
    theme: 'pure_light',
    activeTab: 'blocker',
    hiddenSpecialIds: [],
    statsHiddenTargetIds: [],
    selectedAppIds: ['netflix', 'snapchat', 'twitch', 'brawl'],
    manualStates: {
      insta: true,
      yt_shorts: false,
      yt_videos: false,
      tiktok: true,
      netflix: true,
      snapchat: true,
      twitch: false,
      brawl: true
    },
    bulkExcludedIds: [],
    bulkFeedback: '',
    limits: {
      yt_shorts: makeUniformSchedule(15),
      yt_videos: makePerDaySchedule([20, 20, 20, 20, 20, 45, 45])
    },
    routines: [
      {
        id: 'work',
        titleFr: 'Cours / Travail',
        titleEn: 'Study / Work',
        slot: '08:30 - 12:00',
        daysFr: 'Lun - Ven',
        daysEn: 'Mon - Fri',
        targets: ['insta', 'yt_shorts', 'tiktok', 'snapchat'],
        active: true,
        locksNow: ['insta']
      },
      {
        id: 'evening',
        titleFr: 'Soirée',
        titleEn: 'Evening',
        slot: '21:00 - 23:30',
        daysFr: 'Tous les jours',
        daysEn: 'Every day',
        targets: ['insta', 'yt_shorts', 'yt_videos', 'tiktok', 'twitch'],
        active: false,
        locksNow: []
      },
      {
        id: 'night',
        titleFr: 'Nuit calme',
        titleEn: 'Quiet night',
        slot: '23:30 - 09:00',
        daysFr: 'Tous les jours',
        daysEn: 'Every day',
        targets: ['insta', 'yt_shorts', 'yt_videos', 'tiktok', 'netflix', 'snapchat', 'twitch', 'brawl'],
        active: false,
        locksNow: []
      }
    ],
    focus: {
      openSection: 'routines',
      pomodoro: {
        durationMin: 25,
        remainingSec: 25 * 60,
        running: false,
        intervalId: null
      }
    },
    stats: {
      metric: 'blocked',
      filter: 'all',
      selectedDay: 6,
      resetZero: false,
      lastBlockJustNow: false,
      bonusByTarget: {}
    },
    nerd: {
      metric: 'blocked',
      selectedHour: 17
    },
    modal: null, // null | { type: 'settings' | 'app_picker' | 'bulk_settings' | 'daily_limit' | 'routine_edit' | 'changelog' | 'reset_confirm', ... }
    overlay: null, // null | 'customization' | 'nerd_stats'
    toastTimer: null,
    nerdTapCount: 0,
    nerdLastTapMs: 0,
    nerdHoldTimer: null
  };

  function tr(key, vars) {
    var dict = I18N[state.lang] || I18N.fr;
    var val = dict[key];
    if (typeof val !== 'string') return val;
    if (!vars) return val;
    return val.replace(/\{(\w+)\}/g, function (_, k) {
      return vars[k] !== undefined ? String(vars[k]) : '';
    });
  }

  function escapeHtml(str) {
    return String(str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  function normalizeSearch(raw) {
    var str = String(raw || '').trim();
    if (!str) return '';
    if (typeof str.normalize === 'function') {
      str = str.normalize('NFD').replace(/[\u0300-\u036f]/g, '');
    }
    return str.toLowerCase();
  }

  function getSpecialTarget(id) {
    for (var i = 0; i < SPECIAL_TARGETS.length; i++) {
      if (SPECIAL_TARGETS[i].id === id) return SPECIAL_TARGETS[i];
    }
    return null;
  }

  function getCatalogApp(id) {
    for (var i = 0; i < APP_CATALOG.length; i++) {
      if (APP_CATALOG[i].id === id) return APP_CATALOG[i];
    }
    return null;
  }

  function getTargetById(id) {
    return getSpecialTarget(id) || getCatalogApp(id);
  }

  function getTargetName(target) {
    if (!target) return '';
    if (target.nameKey) return tr(target.nameKey);
    return target.name;
  }

  function getTargetShortName(target) {
    if (!target) return '';
    if (target.shortNameKey) return tr(target.shortNameKey);
    return target.shortName || target.name;
  }

  function getVisibleSpecialTargets() {
    return SPECIAL_TARGETS.filter(function (t) {
      return state.hiddenSpecialIds.indexOf(t.id) === -1 || isTargetForceLocked(t.id);
    });
  }

  function getSelectedAppTargets() {
    var out = [];
    for (var i = 0; i < state.selectedAppIds.length; i++) {
      var app = getCatalogApp(state.selectedAppIds[i]);
      if (app) out.push(app);
    }
    return out;
  }

  function getAllVisibleTargets() {
    return getVisibleSpecialTargets().concat(getSelectedAppTargets());
  }

  function getAllConfiguredTargets() {
    return SPECIAL_TARGETS.concat(getSelectedAppTargets());
  }

  function getTodayLimit(targetId) {
    var sched = state.limits[targetId];
    if (!sched) return 0;
    return sched.isPerDay ? (sched.perDay[TODAY_DOW] || 0) : (sched.uniform || 0);
  }

  function hasAnyLimit(targetId) {
    var sched = state.limits[targetId];
    if (!sched) return false;
    if (!sched.isPerDay) return sched.uniform > 0;
    for (var i = 0; i < sched.perDay.length; i++) {
      if (sched.perDay[i] > 0) return true;
    }
    return false;
  }

  function isLockedByPomodoro() {
    return state.focus.pomodoro.running;
  }

  function isLockedByRoutine(targetId) {
    for (var i = 0; i < state.routines.length; i++) {
      var r = state.routines[i];
      if (r.active && r.locksNow && r.locksNow.indexOf(targetId) !== -1) {
        return true;
      }
    }
    return false;
  }

  function isLockedByQuotaExhausted(targetId) {
    var limit = getTodayLimit(targetId);
    if (limit <= 0) return false;
    var target = getTargetById(targetId);
    var used = target ? (target.usedMin || 0) : 0;
    return used >= limit;
  }

  function isTargetForceLocked(targetId) {
    return isLockedByPomodoro() || isLockedByRoutine(targetId) || isLockedByQuotaExhausted(targetId);
  }

  function getManualState(targetId) {
    if (Object.prototype.hasOwnProperty.call(state.manualStates, targetId)) {
      return Boolean(state.manualStates[targetId]);
    }
    var sp = getSpecialTarget(targetId);
    return sp ? Boolean(sp.defaultManual) : true;
  }

  function isTargetEffectivelyActive(targetId) {
    return isTargetForceLocked(targetId) || getManualState(targetId);
  }

  function getActiveCount() {
    var all = getAllVisibleTargets();
    var count = 0;
    for (var i = 0; i < all.length; i++) {
      if (isTargetEffectivelyActive(all[i].id)) count += 1;
    }
    return count;
  }

  function emitInteract(source) {
    var visible = getAllVisibleTargets();
    var activeCount = getActiveCount();
    window.dispatchEvent(
      new CustomEvent('shortblocker:demo-interact', {
        detail: {
          activeCount: activeCount,
          totalCount: visible.length,
          calm: activeCount > 0,
          source: source || 'sim'
        }
      })
    );
  }

  function showToast(message) {
    var toastEl = document.getElementById('sim-toast');
    if (!toastEl || !message) return;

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

  function formatMMSS(totalSec) {
    var safe = Math.max(0, totalSec);
    var m = Math.floor(safe / 60);
    var s = safe % 60;
    return (m < 10 ? '0' : '') + m + ':' + (s < 10 ? '0' : '') + s;
  }

  function formatMetricValue(metric, val) {
    if (metric === 'time') {
      if (val >= 60) {
        var h = Math.floor(val / 60);
        var rem = val % 60;
        return rem > 0 ? h + 'h' + (rem < 10 ? '0' : '') + rem : h + 'h';
      }
      return val + ' min';
    }
    return String(val);
  }

  function formatCompactMetric(metric, val) {
    if (metric === 'time') return val + 'm';
    return String(val);
  }

  function svgIcon(name, size) {
    var s = size || 16;
    var common =
      'width="' +
      s +
      '" height="' +
      s +
      '" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"';

    switch (name) {
      case 'insta':
        return (
          '<svg ' + common + '>' +
          '<rect x="3" y="3" width="18" height="18" rx="5"></rect>' +
          '<circle cx="12" cy="12" r="4"></circle>' +
          '<circle cx="17.5" cy="6.5" r="0.9" fill="currentColor" stroke="none"></circle>' +
          '</svg>'
        );
      case 'yt_shorts':
        return (
          '<svg ' + common + '>' +
          '<path d="M15.8 4.4a3.2 3.2 0 0 1 1.6 4.2l-1 1.9 1 .6a3.2 3.2 0 0 1-1.3 5.7l-7.2 2.8a3.2 3.2 0 0 1-4.1-4.2l1-1.9-1-.6a3.2 3.2 0 0 1 1.3-5.7l7.2-2.8a3.2 3.2 0 0 1 2.5 0z"></path>' +
          '<polygon points="10.2,9.3 15.2,12 10.2,14.7" fill="currentColor" stroke="none"></polygon>' +
          '</svg>'
        );
      case 'yt_videos':
        return (
          '<svg ' + common + '>' +
          '<rect x="2.5" y="5" width="19" height="14" rx="3.5"></rect>' +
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
      case 'reddit':
        return (
          '<svg ' + common + '>' +
          '<circle cx="12" cy="14" r="6.5"></circle>' +
          '<path d="M12 7.5L14 4l3.5.8"></path>' +
          '<circle cx="18.5" cy="5.2" r="1.1"></circle>' +
          '<circle cx="9.6" cy="13.5" r="0.9" fill="currentColor" stroke="none"></circle>' +
          '<circle cx="14.4" cy="13.5" r="0.9" fill="currentColor" stroke="none"></circle>' +
          '<path d="M9.5 16.5c1.5 1 3.5 1 5 0"></path>' +
          '</svg>'
        );
      case 'discord':
        return (
          '<svg ' + common + '>' +
          '<rect x="3" y="6" width="18" height="12" rx="4.5"></rect>' +
          '<circle cx="9.2" cy="12" r="1.2" fill="currentColor" stroke="none"></circle>' +
          '<circle cx="14.8" cy="12" r="1.2" fill="currentColor" stroke="none"></circle>' +
          '<path d="M8 18l-1.5 2M16 18l1.5 2"></path>' +
          '</svg>'
        );
      case 'x':
        return (
          '<svg ' + common + '>' +
          '<line x1="5" y1="4.5" x2="19" y2="19.5"></line>' +
          '<line x1="19" y1="4.5" x2="5" y2="19.5"></line>' +
          '</svg>'
        );
      case 'snapchat':
        return (
          '<svg ' + common + '>' +
          '<path d="M12 4a5 5 0 0 1 5 5v3.5c0 1.4 1.2 2.2 2 2.6-.7.8-1.8 1.1-2.8 1.2-.5 1.2-1.8 1.7-4.2 1.7s-3.7-.5-4.2-1.7c-1-.1-2.1-.4-2.8-1.2.8-.4 2-1.2 2-2.6V9a5 5 0 0 1 5-5z"></path>' +
          '</svg>'
        );
      case 'twitch':
        return (
          '<svg ' + common + '>' +
          '<path d="M4 4h16v11l-4 4h-4l-2.5 2v-2H6l-2-2V4z"></path>' +
          '<line x1="10" y1="8.5" x2="10" y2="12.5"></line>' +
          '<line x1="14.5" y1="8.5" x2="14.5" y2="12.5"></line>' +
          '</svg>'
        );
      case 'netflix':
        return (
          '<svg ' + common + '>' +
          '<path d="M7 19V5l10 14V5"></path>' +
          '</svg>'
        );
      case 'facebook':
        return (
          '<svg ' + common + '>' +
          '<path d="M14.5 20v-7h2.5l.5-3h-3V8.2c0-.9.4-1.5 1.6-1.5H17.5V4h-2.3C12.7 4 11.5 5.4 11.5 7.9V10H9v3h2.5v7"></path>' +
          '</svg>'
        );
      case 'gear':
        return (
          '<svg ' + common + '>' +
          '<circle cx="12" cy="12" r="3.2"></circle>' +
          '<circle cx="12" cy="12" r="7"></circle>' +
          '<line x1="12" y1="2.2" x2="12" y2="4.8"></line>' +
          '<line x1="12" y1="19.2" x2="12" y2="21.8"></line>' +
          '<line x1="2.2" y1="12" x2="4.8" y2="12"></line>' +
          '<line x1="19.2" y1="12" x2="21.8" y2="12"></line>' +
          '<line x1="5.1" y1="5.1" x2="6.9" y2="6.9"></line>' +
          '<line x1="17.1" y1="17.1" x2="18.9" y2="18.9"></line>' +
          '<line x1="18.9" y1="5.1" x2="17.1" y2="6.9"></line>' +
          '<line x1="6.9" y1="17.1" x2="5.1" y2="18.9"></line>' +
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
      case 'back':
        return (
          '<svg ' + common + '>' +
          '<line x1="19" y1="12" x2="5" y2="12"></line>' +
          '<polyline points="11 6 5 12 11 18"></polyline>' +
          '</svg>'
        );
      case 'close':
        return (
          '<svg ' + common + '>' +
          '<line x1="6" y1="6" x2="18" y2="18"></line>' +
          '<line x1="18" y1="6" x2="6" y2="18"></line>' +
          '</svg>'
        );
      default:
        return (
          '<svg ' + common + '>' +
          '<rect x="4" y="4" width="6.5" height="6.5" rx="1.5"></rect>' +
          '<rect x="13.5" y="4" width="6.5" height="6.5" rx="1.5"></rect>' +
          '<rect x="4" y="13.5" width="6.5" height="6.5" rx="1.5"></rect>' +
          '<rect x="13.5" y="13.5" width="6.5" height="6.5" rx="1.5"></rect>' +
          '</svg>'
        );
    }
  }

  function renderSwitch(checked, label, attrs, disabled) {
    return (
      '<button type="button" class="app-switch' +
      (disabled ? ' is-disabled' : '') +
      '" role="switch" aria-checked="' +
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

  function updateChromeText() {
    var root = document.getElementById('phone-sim');
    if (!root) return;

    root.setAttribute('data-phone-theme', state.theme);

    var badge = document.getElementById('sim-demo-badge');
    if (badge) badge.textContent = tr('demoBadge');

    var settingsBtn = document.getElementById('sim-settings-btn');
    if (settingsBtn) {
      settingsBtn.setAttribute('aria-label', tr('settingsAria'));
      settingsBtn.setAttribute('title', tr('settingsAria'));
    }

    var tabList = root.querySelector('.app-tabs');
    if (tabList) {
      tabList.setAttribute('aria-label', tr('tabsAria'));
    }

    var tabLabels = tr('tabs');
    var tabBtns = root.querySelectorAll('[data-sim-tab]');
    for (var i = 0; i < tabBtns.length; i++) {
      var tabId = tabBtns[i].getAttribute('data-sim-tab');
      if (tabLabels[tabId]) tabBtns[i].textContent = tabLabels[tabId];
    }
  }

  // ---------------------------------------------------------------------------
  // Blocker Tab
  // ---------------------------------------------------------------------------
  function getIncludedBulkTargets() {
    var visible = getAllVisibleTargets();
    return visible.filter(function (t) {
      return state.bulkExcludedIds.indexOf(t.id) === -1;
    });
  }

  function shouldOfferEnableAll(included) {
    for (var i = 0; i < included.length; i++) {
      var id = included[i].id;
      if (!isTargetForceLocked(id) && !getManualState(id)) {
        return true;
      }
    }
    return false;
  }

  function renderBlockerRow(target) {
    var lockedPomo = isLockedByPomodoro();
    var lockedRoutine = isLockedByRoutine(target.id);
    var lockedQuota = isLockedByQuotaExhausted(target.id);
    var locked = lockedPomo || lockedRoutine || lockedQuota;
    var checked = locked ? true : getManualState(target.id);
    var limitMin = getTodayLimit(target.id);
    var usedMin = target.usedMin || 0;
    var name = getTargetName(target);

    var subHtml = '';
    if (lockedPomo) {
      subHtml =
        '<div class="app-row-sub is-locked">' +
        '<span class="app-lock-inline">' + svgIcon('lock', 10) + '</span>' +
        '<span>' + escapeHtml(tr('lockedPomo')) + '</span>' +
        '</div>';
    } else if (lockedRoutine) {
      subHtml =
        '<div class="app-row-sub is-locked">' +
        '<span class="app-lock-inline">' + svgIcon('lock', 10) + '</span>' +
        '<span>' + escapeHtml(tr('lockedRoutine')) + '</span>' +
        '</div>';
    } else if (lockedQuota) {
      subHtml =
        '<div class="app-row-sub is-locked">' +
        '<span class="app-lock-inline">' + svgIcon('lock', 10) + '</span>' +
        '<span>' + escapeHtml(tr('quotaExhausted')) + '</span>' +
        '</div>';
    } else if (limitMin > 0) {
      var rem = Math.max(0, limitMin - usedMin);
      subHtml =
        '<div class="app-row-sub is-quota">' +
        escapeHtml(tr('quotaRemaining', { m: rem })) +
        '</div>';
    }

    return (
      '<div class="app-row">' +
      '<div class="app-row-icon">' + svgIcon(target.id, 16) + '</div>' +
      '<div class="app-row-info">' +
      '<div class="app-row-title">' + escapeHtml(name) + '</div>' +
      subHtml +
      '</div>' +
      renderSwitch(
        checked,
        name,
        'data-app-toggle="' + escapeHtml(target.id) + '"',
        locked
      ) +
      '</div>'
    );
  }

  function renderBlockerPanel() {
    var panel = document.getElementById('sim-panel-blocker');
    if (!panel) return;

    var visibleSpecials = getVisibleSpecialTargets();
    var selectedApps = getSelectedAppTargets();
    var includedBulk = getIncludedBulkTargets();
    var offerEnable = shouldOfferEnableAll(includedBulk);

    var parts = [];

    if (state.focus.pomodoro.running) {
      parts.push(
        '<div class="app-focus-banner" id="sim-blocker-pomo-banner">' +
        escapeHtml(tr('focusBanner', { t: formatMMSS(state.focus.pomodoro.remainingSec) })) +
        '</div>'
      );
    }

    parts.push(
      '<div class="app-bulk-wrap">' +
      '<div class="app-bulk-bar">' +
      '<button type="button" class="app-bulk-btn' +
      (offerEnable && includedBulk.length > 0 ? ' is-primary' : '') +
      '" data-bulk-action="1">' +
      escapeHtml(offerEnable ? tr('bulkEnable') : tr('bulkDisable')) +
      '</button>' +
      '<button type="button" class="app-bulk-gear" data-open-modal="bulk_settings" aria-label="' +
      escapeHtml(tr('bulkSettingsCd')) +
      '" title="' +
      escapeHtml(tr('bulkSettingsCd')) +
      '">' +
      svgIcon('gear', 15) +
      '</button>' +
      '</div>' +
      (state.bulkFeedback
        ? '<div class="app-bulk-feedback">' + escapeHtml(state.bulkFeedback) + '</div>'
        : '') +
      '</div>'
    );

    if (visibleSpecials.length > 0) {
      parts.push('<div class="app-section-label">' + escapeHtml(tr('secSpecial')) + '</div>');
      parts.push(
        '<div class="app-list-card">' +
        visibleSpecials.map(renderBlockerRow).join('') +
        '</div>'
      );
    }

    parts.push('<div class="app-section-label">' + escapeHtml(tr('secApps')) + '</div>');
    if (selectedApps.length === 0) {
      parts.push('<div class="app-empty-card">' + escapeHtml(tr('emptyApps')) + '</div>');
    } else {
      parts.push(
        '<div class="app-list-card">' +
        selectedApps.map(renderBlockerRow).join('') +
        '</div>'
      );
    }

    parts.push(
      '<button type="button" class="app-outline-cta" data-open-modal="app_picker">' +
      escapeHtml(tr('manageApps')) +
      '</button>'
    );

    parts.push(
      '<div class="app-version-footer">' +
      '<span>' + escapeHtml(tr('versionUpToDate')) + '</span>' +
      '<button type="button" class="app-info-badge" data-open-modal="changelog" aria-label="' +
      escapeHtml(tr('changelogCd')) +
      '" title="' +
      escapeHtml(tr('changelogCd')) +
      '">i</button>' +
      '</div>'
    );

    panel.innerHTML = parts.join('');
  }

  // ---------------------------------------------------------------------------
  // Stats Tab
  // ---------------------------------------------------------------------------
  function getEligibleStatsTargets(metric) {
    var base = metric === 'scrolls'
      ? SPECIAL_TARGETS.filter(function (t) {
          return t.supportsScrolls;
        })
      : getAllVisibleTargets();
    return base.filter(function (t) {
      return state.statsHiddenTargetIds.indexOf(t.id) === -1;
    });
  }

  function getTargetDayValue(target, metric, dayIdx) {
    if (state.stats.resetZero) {
      if (dayIdx === 6 && metric === 'blocked') {
        return state.stats.bonusByTarget[target.id] || 0;
      }
      return 0;
    }
    if (metric === 'scrolls') {
      if (!target.supportsScrolls) return 0;
      return (target.scrolls7d && target.scrolls7d[dayIdx]) || 0;
    }
    if (metric === 'time') {
      return (target.time7d && target.time7d[dayIdx]) || 0;
    }
    var base = (target.blocked7d && target.blocked7d[dayIdx]) || 0;
    var bonus = dayIdx === 6 ? (state.stats.bonusByTarget[target.id] || 0) : 0;
    return base + bonus;
  }

  function getTargetWeekSum(target, metric) {
    var sum = 0;
    for (var d = 0; d < 7; d++) {
      sum += getTargetDayValue(target, metric, d);
    }
    return sum;
  }

  function renderStatsSvg(metric, filter, selectedDay, eligible) {
    var plotLeft = 26;
    var plotRight = 274;
    var plotTop = 18;
    var plotBottom = 116;
    var plotHeight = plotBottom - plotTop;
    var slotWidth = (plotRight - plotLeft) / 7;
    var i;

    var isGroupedScrolls = metric === 'scrolls' && filter === 'all';
    var maxVal = 1;
    var daySeries = [];

    if (isGroupedScrolls) {
      for (i = 0; i < 7; i++) {
        var dayVals = [];
        for (var eIdx = 0; eIdx < eligible.length; eIdx++) {
          var vScroll = getTargetDayValue(eligible[eIdx], 'scrolls', i);
          dayVals.push({ id: eligible[eIdx].id, val: vScroll });
          maxVal = Math.max(maxVal, vScroll);
        }
        daySeries.push(dayVals);
      }
    } else {
      for (i = 0; i < 7; i++) {
        var total = 0;
        if (filter === 'all') {
          for (var t = 0; t < eligible.length; t++) {
            total += getTargetDayValue(eligible[t], metric, i);
          }
        } else {
          var singleTarget = getTargetById(filter);
          total = singleTarget ? getTargetDayValue(singleTarget, metric, i) : 0;
        }
        daySeries.push(total);
        maxVal = Math.max(maxVal, total);
      }
    }

    var niceMax = Math.ceil(maxVal / 5) * 5;
    if (niceMax < maxVal) niceMax = maxVal;
    if (niceMax === 0) niceMax = 5;

    var avgVal = 0;
    if (!isGroupedScrolls) {
      var sumSeries = 0;
      for (i = 0; i < 7; i++) sumSeries += daySeries[i];
      avgVal = sumSeries / 7;
    }

    var parts = [];
    parts.push('<svg class="stats-svg" viewBox="0 0 280 126" role="img" aria-label="' + escapeHtml(tr('statsChartAria')) + '">');
    parts.push(
      '<defs>' +
      '<pattern id="sim-yt-hatch" width="5" height="5" patternTransform="rotate(45)" patternUnits="userSpaceOnUse">' +
      '<rect width="5" height="5" fill="var(--ph-bg)"></rect>' +
      '<line x1="0" y1="0" x2="0" y2="5" stroke="var(--ph-ink)" stroke-width="1.8"></line>' +
      '</pattern>' +
      '</defs>'
    );

    if (!isGroupedScrolls && avgVal > 0) {
      parts.push(
        '<line x1="214" y1="7" x2="228" y2="7" stroke="var(--ph-muted)" stroke-width="1.2" stroke-dasharray="3 2"></line>' +
        '<text x="274" y="10" text-anchor="end" font-size="8" font-family="JetBrains Mono, monospace" fill="var(--ph-muted)">' + escapeHtml(tr('statsAvg')) + '</text>'
      );
    }

    parts.push(
      '<line x1="' + plotLeft + '" y1="' + plotTop + '" x2="' + plotRight + '" y2="' + plotTop + '" stroke="var(--ph-outline-variant)" stroke-width="1"></line>'
    );
    parts.push(
      '<line x1="' + plotLeft + '" y1="' + plotBottom + '" x2="' + plotRight + '" y2="' + plotBottom + '" stroke="var(--ph-outline-variant)" stroke-width="1"></line>'
    );
    parts.push(
      '<text x="' + (plotLeft - 4) + '" y="' + (plotTop + 4) + '" text-anchor="end" font-size="8" font-family="JetBrains Mono, monospace" fill="var(--ph-muted)">' + niceMax + '</text>'
    );
    parts.push(
      '<text x="' + (plotLeft - 4) + '" y="' + plotBottom + '" text-anchor="end" font-size="8" font-family="JetBrains Mono, monospace" fill="var(--ph-muted)">0</text>'
    );

    for (i = 0; i < 7; i++) {
      var x0 = plotLeft + i * slotWidth;
      var cx = x0 + slotWidth / 2;
      var isSel = i === selectedDay;

      if (isSel) {
        parts.push(
          '<rect x="' + (x0 + 2).toFixed(1) + '" y="' + plotTop + '" width="' + (slotWidth - 4).toFixed(1) + '" height="' + plotHeight + '" rx="3" fill="var(--ph-surface-variant)"></rect>'
        );
      }

      if (isGroupedScrolls) {
        var recList = daySeries[i];
        var barCount = recList.length;
        if (barCount > 0) {
          var bw = barCount === 1 ? 14 : (barCount === 2 ? 9 : 7);
          var gap = 2;
          var startX = cx - (bw * barCount + gap * (barCount - 1)) / 2;
          for (var b = 0; b < barCount; b++) {
            var item = recList[b];
            var hBar = item.val > 0 ? Math.max(4, (item.val / niceMax) * plotHeight) : 2;
            var bx = startX + b * (bw + gap);
            var barFill = 'fill="var(--ph-bar-muted)"';
            if (item.val > 0) {
              if (item.id === 'yt_shorts') {
                barFill = 'fill="url(#sim-yt-hatch)" stroke="var(--ph-ink)" stroke-width="1"';
              } else if (item.id === 'tiktok') {
                barFill = 'fill="var(--ph-bg)" stroke="var(--ph-ink)" stroke-width="1.2"';
              } else {
                barFill = 'fill="var(--ph-ink)"';
              }
            }
            parts.push(
              '<rect x="' + bx.toFixed(1) + '" y="' + (plotBottom - hBar).toFixed(1) + '" width="' + bw + '" height="' + hBar.toFixed(1) + '" rx="1.5" ' + barFill + '></rect>'
            );
          }
        }
      } else {
        var val = daySeries[i];
        var singleW = 16;
        var hS = val > 0 ? Math.max(4, (val / niceMax) * plotHeight) : 2;
        var fillAttr = val > 0 ? 'fill="var(--ph-ink)"' : 'fill="var(--ph-bar-muted)"';
        if (val > 0 && filter === 'yt_shorts') {
          fillAttr = 'fill="url(#sim-yt-hatch)" stroke="var(--ph-ink)" stroke-width="1.1"';
        } else if (val > 0 && filter === 'tiktok') {
          fillAttr = 'fill="var(--ph-bg)" stroke="var(--ph-ink)" stroke-width="1.3"';
        }
        parts.push(
          '<rect x="' + (cx - singleW / 2).toFixed(1) + '" y="' + (plotBottom - hS).toFixed(1) + '" width="' + singleW + '" height="' + hS.toFixed(1) + '" rx="2" ' + fillAttr + '></rect>'
        );
      }

      if (isSel) {
        parts.push(
          '<rect x="' + (cx - 10).toFixed(1) + '" y="' + (plotBottom + 3) + '" width="20" height="2" rx="1" fill="var(--ph-ink)"></rect>'
        );
      }

      parts.push(
        '<rect x="' + x0.toFixed(1) + '" y="0" width="' + slotWidth.toFixed(1) + '" height="126" fill="transparent" cursor="pointer" data-stats-day="' + i + '"></rect>'
      );
    }

    if (!isGroupedScrolls && avgVal > 0) {
      var avgY = plotBottom - (avgVal / niceMax) * plotHeight;
      parts.push(
        '<line x1="' + plotLeft + '" y1="' + avgY.toFixed(1) + '" x2="' + plotRight + '" y2="' + avgY.toFixed(1) + '" stroke="var(--ph-muted)" stroke-width="1.2" stroke-dasharray="3 3"></line>'
      );
    }

    parts.push('</svg>');
    return parts.join('');
  }

  function renderStatsPanel() {
    var panel = document.getElementById('sim-panel-stats');
    if (!panel) return;

    var metric = state.stats.metric;
    var eligible = getEligibleStatsTargets(metric);

    if (state.stats.filter !== 'all') {
      var stillEligible = eligible.some(function (t) {
        return t.id === state.stats.filter;
      });
      if (!stillEligible) {
        state.stats.filter = 'all';
      }
    }

    var filter = state.stats.filter;
    var selectedDay = state.stats.selectedDay;

    var kpiTargets = filter === 'all' ? eligible : [getTargetById(filter)].filter(Boolean);
    var todayTotal = 0;
    var weekTotal = 0;
    for (var k = 0; k < kpiTargets.length; k++) {
      todayTotal += getTargetDayValue(kpiTargets[k], metric, 6);
      weekTotal += getTargetWeekSum(kpiTargets[k], metric);
    }

    var kpiLabels = tr('statsKpi')[metric];
    var lastLabel = tr('statsLastLabel')[metric];
    var lastVal = state.stats.resetZero && todayTotal === 0
      ? '-'
      : (state.stats.lastBlockJustNow ? tr('statsJustNow') : tr('statsMinsAgo'));
    var peakVal = weekTotal > 0 ? tr('statsPeakRange') : '-';

    var metricLabels = tr('statsMetrics');
    var filterChipsHtml =
      '<button type="button" class="stats-filter-btn' + (filter === 'all' ? ' is-active' : '') + '" data-stats-filter="all">' +
      escapeHtml(tr('statsAll')) +
      '</button>' +
      eligible
        .map(function (t) {
          return (
            '<button type="button" class="stats-filter-btn' +
            (filter === t.id ? ' is-active' : '') +
            '" data-stats-filter="' + escapeHtml(t.id) + '">' +
            escapeHtml(getTargetShortName(t)) +
            '</button>'
          );
        })
        .join('');

    var daysShort = tr('daysShortChart');
    var daysFull = tr('daysFullChart');
    var dayButtonsHtml = daysShort
      .map(function (label, idx) {
        return (
          '<button type="button" class="stats-day-btn' +
          (idx === selectedDay ? ' is-selected' : '') +
          '" data-stats-day="' + idx + '">' +
          escapeHtml(label) +
          '</button>'
        );
      })
      .join('');

    var detailText = '';
    var legendHtml = '';
    var dayTitle = daysFull[selectedDay];

    if (filter === 'all') {
      var daySum = 0;
      var positiveEntries = [];
      for (var e = 0; e < eligible.length; e++) {
        var v = getTargetDayValue(eligible[e], metric, selectedDay);
        daySum += v;
        if (v > 0) {
          positiveEntries.push({ name: getTargetShortName(eligible[e]), val: v });
        }
      }
      positiveEntries.sort(function (a, b) {
        return b.val - a.val;
      });
      var breakdownParts = positiveEntries.slice(0, 3).map(function (entry) {
        return entry.name + ' ' + formatCompactMetric(metric, entry.val);
      });
      if (positiveEntries.length > 3) {
        var extraCount = positiveEntries.length - 3;
        breakdownParts.push(extraCount === 1 ? tr('statsOthersOne') : tr('statsOthersMany', { n: extraCount }));
      }
      detailText =
        dayTitle +
        ' : ' +
        formatMetricValue(metric, daySum) +
        (breakdownParts.length > 0 ? ' (' + breakdownParts.join(' | ') + ')' : '');

      if (metric === 'scrolls') {
        var scrollLegendItems = eligible
          .map(function (t) {
            var swClass =
              t.id === 'yt_shorts'
                ? 'stats-legend-swatch--hatched'
                : (t.id === 'tiktok' ? 'stats-legend-swatch--outline' : 'stats-legend-swatch--solid');
            return (
              '<span class="stats-legend-item"><span class="stats-legend-swatch ' +
              swClass +
              '"></span>' +
              escapeHtml(getTargetShortName(t)) +
              '</span>'
            );
          })
          .join('');
        legendHtml = scrollLegendItems ? '<div class="stats-legend">' + scrollLegendItems + '</div>' : '';
      } else {
        var avgAll = (weekTotal / 7).toFixed(1);
        if (state.lang === 'fr') avgAll = avgAll.replace('.', ',');
        if (metric === 'time') avgAll += ' min';
        legendHtml =
          '<div class="stats-legend">' +
          '<span class="stats-legend-item"><span class="stats-legend-dash" aria-hidden="true"></span>' + escapeHtml(tr('statsAvg7d', { v: avgAll })) + '</span>' +
          '</div>';
      }
    } else {
      var singleT = getTargetById(filter);
      var singleDayVal = singleT ? getTargetDayValue(singleT, metric, selectedDay) : 0;
      var singleWeekVal = singleT ? getTargetWeekSum(singleT, metric) : 0;
      var avgStr = (singleWeekVal / 7).toFixed(1);
      if (state.lang === 'fr') avgStr = avgStr.replace('.', ',');
      if (metric === 'time') avgStr += ' min';

      detailText =
        dayTitle +
        ' (' +
        getTargetShortName(singleT) +
        ') : ' +
        formatMetricValue(metric, singleDayVal);
      legendHtml =
        '<div class="stats-legend">' +
        '<span class="stats-legend-item"><span class="stats-legend-dash" aria-hidden="true"></span>' + escapeHtml(tr('statsAvg7d', { v: avgStr })) + '</span>' +
        '</div>';
    }

    var rowsTargets = filter === 'all' ? eligible : kpiTargets;
    var appRowsHtml = rowsTargets
      .map(function (t) {
        var vToday = getTargetDayValue(t, metric, 6);
        var vWeek = getTargetWeekSum(t, metric);
        var periodStr = tr('statsAppPeriod', {
          t: formatMetricValue(metric, vToday),
          w: formatMetricValue(metric, vWeek)
        });
        return (
          '<div class="stats-app-row">' +
          '<div class="app-row-icon">' + svgIcon(t.id, 15) + '</div>' +
          '<div class="app-row-info"><div class="app-row-title">' + escapeHtml(getTargetName(t)) + '</div></div>' +
          '<div class="stats-app-count">' + escapeHtml(periodStr) + '</div>' +
          '</div>'
        );
      })
      .join('');

    panel.innerHTML =
      '<div class="stats-kpi-grid">' +
      '<div class="stats-kpi-card">' +
      '<div class="stats-kpi-label">' + escapeHtml(kpiLabels[0]) + '</div>' +
      '<div class="stats-kpi-value">' + escapeHtml(formatMetricValue(metric, todayTotal)) + '</div>' +
      '</div>' +
      '<div class="stats-kpi-card">' +
      '<div class="stats-kpi-label">' + escapeHtml(kpiLabels[1]) + '</div>' +
      '<div class="stats-kpi-value">' + escapeHtml(formatMetricValue(metric, weekTotal)) + '</div>' +
      '</div>' +
      '</div>' +
      '<div class="stats-meta-card">' +
      '<div class="stats-meta-col">' +
      '<div class="stats-meta-label">' + escapeHtml(tr('statsPeakLabel')) + '</div>' +
      '<div class="stats-meta-value">' + escapeHtml(peakVal) + '</div>' +
      '</div>' +
      '<div class="stats-meta-divider" aria-hidden="true"></div>' +
      '<div class="stats-meta-col">' +
      '<div class="stats-meta-label">' + escapeHtml(lastLabel) + '</div>' +
      '<div class="stats-meta-value">' + escapeHtml(lastVal) + '</div>' +
      '</div>' +
      '</div>' +
      '<div class="app-section-label">' + escapeHtml(tr('statsSec7d')) + '</div>' +
      '<div class="stats-chart-card">' +
      '<div class="stats-metric-tabs" role="group" aria-label="' + escapeHtml(tr('statsMetricsAria')) + '">' +
      '<button type="button" class="stats-metric-btn' + (metric === 'blocked' ? ' is-active' : '') + '" data-stats-metric="blocked">' + escapeHtml(metricLabels.blocked) + '</button>' +
      '<button type="button" class="stats-metric-btn' + (metric === 'time' ? ' is-active' : '') + '" data-stats-metric="time">' + escapeHtml(metricLabels.time) + '</button>' +
      '<button type="button" class="stats-metric-btn' + (metric === 'scrolls' ? ' is-active' : '') + '" data-stats-metric="scrolls">' + escapeHtml(metricLabels.scrolls) + '</button>' +
      '</div>' +
      '<div class="stats-filter-row" role="group" aria-label="' + escapeHtml(tr('statsFiltersAria')) + '">' + filterChipsHtml + '</div>' +
      '<div class="stats-chart-wrap">' + renderStatsSvg(metric, filter, selectedDay, eligible) + '</div>' +
      '<div class="stats-day-row">' + dayButtonsHtml + '</div>' +
      '<div class="stats-day-detail">' + escapeHtml(detailText) + '</div>' +
      legendHtml +
      '</div>' +
      '<div class="app-section-label">' + escapeHtml(tr('statsSecByApp')) + '</div>' +
      (appRowsHtml
        ? '<div class="app-list-card">' + appRowsHtml + '</div>'
        : '<div class="app-empty-card">' + escapeHtml(tr('statsAllHidden')) + '</div>') +
      '<div class="stats-nerd-hint">' + escapeHtml(tr('statsNerdHint')) + '</div>';
  }

  // ---------------------------------------------------------------------------
  // Focus Tab
  // ---------------------------------------------------------------------------
  function getRoutineTitle(r) {
    return state.lang === 'en' ? (r.titleEn || r.titleFr) : (r.titleFr || r.titleEn);
  }

  function getRoutineMeta(r) {
    var days = state.lang === 'en' ? (r.daysEn || r.daysFr) : (r.daysFr || r.daysEn);
    return r.slot + ' | ' + days;
  }

  function renderFocusPanel() {
    var panel = document.getElementById('sim-panel-focus');
    if (!panel) return;

    var open = state.focus.openSection;
    var routinesOpen = open === 'routines';
    var quotasOpen = open === 'quotas';
    var pomoOpen = open === 'pomodoro';
    var focusTargets = getAllVisibleTargets();

    var routinesHtml = state.routines
      .map(function (r) {
        var validTargets = r.targets.filter(function (tid) {
          return focusTargets.some(function (ft) {
            return ft.id === tid;
          });
        });
        var shown = validTargets.slice(0, 6);
        var overflow = Math.max(0, validTargets.length - shown.length);
        var iconsHtml = shown
          .map(function (tid) {
            return '<span class="focus-routine-mini-icon">' + svgIcon(tid, 11) + '</span>';
          })
          .join('');
        if (overflow > 0) {
          iconsHtml += '<span class="focus-routine-mini-more">+' + overflow + '</span>';
        }

        return (
          '<div class="focus-routine-row' + (r.active ? '' : ' is-dimmed') + '">' +
          '<div class="focus-routine-main" data-routine-edit="' + escapeHtml(r.id) + '">' +
          '<div class="focus-routine-title">' + escapeHtml(getRoutineTitle(r)) + '</div>' +
          '<div class="focus-routine-meta">' + escapeHtml(getRoutineMeta(r)) + '</div>' +
          '<div class="focus-routine-icons">' + iconsHtml + '</div>' +
          '</div>' +
          renderSwitch(
            r.active,
            getRoutineTitle(r),
            'data-routine-toggle="' + escapeHtml(r.id) + '"',
            false
          ) +
          '</div>'
        );
      })
      .join('');

    var setQuotaCount = 0;
    var quotasHtml = focusTargets
      .map(function (t) {
        var todayLimit = getTodayLimit(t.id);
        var anyLimit = hasAnyLimit(t.id);
        if (anyLimit) setQuotaCount += 1;

        var sched = state.limits[t.id];
        var pillClass = 'focus-quota-pill';
        var pillLabel = tr('focusLimitNone');
        if (todayLimit > 0) {
          pillClass += ' is-set';
          pillLabel = todayLimit + ' min';
        } else if (anyLimit) {
          pillClass += ' is-perday';
          pillLabel = tr('focusLimitPerDayBadge');
        }

        var subLine = '';
        if (todayLimit > 0) {
          subLine =
            '<div class="app-row-sub">' +
            escapeHtml(tr('focusLimitConsumed', { u: t.usedMin || 0, l: todayLimit })) +
            '</div>';
        } else if (anyLimit) {
          subLine = '<div class="app-row-sub">' + escapeHtml(tr('focusLimitTodayOff')) + '</div>';
        }

        return (
          '<div class="focus-quota-row" data-open-limit="' + escapeHtml(t.id) + '">' +
          '<div class="app-row-icon">' + svgIcon(t.id, 15) + '</div>' +
          '<div class="app-row-info">' +
          '<div class="app-row-title">' + escapeHtml(getTargetName(t)) + '</div>' +
          subLine +
          '</div>' +
          '<button type="button" class="' + pillClass + '" data-open-limit="' + escapeHtml(t.id) + '">' +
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
          '" data-pomo-dur="' + min + '">' +
          min + ' min</button>'
        );
      })
      .join('');

    panel.innerHTML =
      '<div class="focus-accordion' + (routinesOpen ? ' is-open' : '') + '">' +
      '<div class="focus-acc-header" role="button" tabindex="0" aria-expanded="' + (routinesOpen ? 'true' : 'false') + '" data-acc-toggle="routines">' +
      '<div class="focus-acc-title-wrap">' +
      '<span class="focus-acc-title">' + escapeHtml(tr('focusRoutines')) + '</span>' +
      '<span class="focus-acc-badge">' + state.routines.length + '</span>' +
      '</div>' +
      '<div class="focus-acc-actions">' +
      '<button type="button" class="focus-acc-add" data-routine-add="1" aria-label="' + escapeHtml(tr('focusRoutineNew')) + '">+</button>' +
      '<span class="focus-acc-chevron" aria-hidden="true">' + svgIcon('chevron', 15) + '</span>' +
      '</div>' +
      '</div>' +
      '<div class="focus-acc-body"><div class="focus-acc-inner">' + routinesHtml + '</div></div>' +
      '</div>' +
      '<div class="focus-accordion' + (quotasOpen ? ' is-open' : '') + '">' +
      '<div class="focus-acc-header" role="button" tabindex="0" aria-expanded="' + (quotasOpen ? 'true' : 'false') + '" data-acc-toggle="quotas">' +
      '<div class="focus-acc-title-wrap">' +
      '<span class="focus-acc-title">' + escapeHtml(tr('focusLimits')) + '</span>' +
      (setQuotaCount > 0 ? '<span class="focus-acc-badge">' + setQuotaCount + '</span>' : '') +
      '</div>' +
      '<div class="focus-acc-actions">' +
      '<span class="focus-acc-chevron" aria-hidden="true">' + svgIcon('chevron', 15) + '</span>' +
      '</div>' +
      '</div>' +
      '<div class="focus-acc-body"><div class="focus-acc-inner">' + quotasHtml + '</div></div>' +
      '</div>' +
      '<div class="focus-accordion' + (pomoOpen ? ' is-open' : '') + '">' +
      '<div class="focus-acc-header" role="button" tabindex="0" aria-expanded="' + (pomoOpen ? 'true' : 'false') + '" data-acc-toggle="pomodoro">' +
      '<div class="focus-acc-title-wrap">' +
      '<span class="focus-acc-title">' + escapeHtml(tr('focusPomo')) + '</span>' +
      (pomo.running ? '<span class="focus-acc-badge is-highlight">' + escapeHtml(tr('focusPomoActive')) + '</span>' : '') +
      '</div>' +
      '<div class="focus-acc-actions">' +
      '<span class="focus-acc-chevron" aria-hidden="true">' + svgIcon('chevron', 15) + '</span>' +
      '</div>' +
      '</div>' +
      '<div class="focus-acc-body"><div class="focus-acc-inner">' +
      '<div class="focus-pomo-durations">' + pomoDurations + '</div>' +
      '<div class="focus-pomo-timer" id="sim-pomo-timer">' + formatMMSS(pomo.remainingSec) + '</div>' +
      '<button type="button" class="focus-pomo-cta' + (pomo.running ? ' is-running' : '') + '" id="sim-pomo-cta">' +
      escapeHtml(pomo.running ? tr('focusPomoStop') : tr('focusPomoStart')) +
      '</button>' +
      '<p class="focus-pomo-note">' + escapeHtml(tr('focusPomoNote')) + '</p>' +
      '</div></div>' +
      '</div>';
  }

  // ---------------------------------------------------------------------------
  // Modals (Settings, App Picker, Bulk Settings, Daily Limits, Routine Editor, Changelog, Reset)
  // ---------------------------------------------------------------------------
  function renderModalLayer() {
    var layer = document.getElementById('sim-modal-layer');
    if (!layer) return;

    if (!state.modal) {
      layer.hidden = true;
      layer.innerHTML = '';
      return;
    }

    var m = state.modal;
    var html = '';

    if (m.type === 'settings') {
      html =
        '<div class="sim-modal" role="dialog" aria-modal="true" aria-label="' + escapeHtml(tr('settingsTitle')) + '">' +
        '<div class="sim-modal-head"><div class="sim-modal-title">' + escapeHtml(tr('settingsTitle')) + '</div></div>' +
        '<div class="sim-modal-body">' +
        '<div class="sim-setting-row">' +
        '<div>' +
        '<div class="sim-setting-label">' + escapeHtml(tr('serviceLabel')) + '</div>' +
        '<div class="sim-setting-status"><span class="sim-status-dot"></span><span>' + escapeHtml(tr('serviceActive')) + '</span></div>' +
        '</div>' +
        '<button type="button" class="sim-btn" data-settings-service="1">' + escapeHtml(tr('serviceBtn')) + '</button>' +
        '</div>' +
        '<div class="sim-setting-row">' +
        '<div class="sim-setting-label">' + escapeHtml(tr('customLabel')) + '</div>' +
        '<button type="button" class="sim-btn sim-btn--primary" data-open-overlay="customization">' + escapeHtml(tr('open')) + '</button>' +
        '</div>' +
        '<div class="sim-setting-row">' +
        '<div>' +
        '<div class="sim-setting-label">' + escapeHtml(tr('versionLabel')) + '</div>' +
        '<div class="sim-setting-status">' + escapeHtml(tr('versionUpToDate')) + '</div>' +
        '</div>' +
        '</div>' +
        '<div class="sim-setting-row">' +
        '<div class="sim-setting-label">' + escapeHtml(tr('statsLabel')) + '</div>' +
        '<button type="button" class="sim-btn" data-open-modal="reset_confirm">' + escapeHtml(tr('reset')) + '</button>' +
        '</div>' +
        '<div class="sim-setting-row">' +
        '<a class="sim-btn sim-btn--full" href="./feedback.html">' + escapeHtml(tr('feedbackAction')) + '</a>' +
        '</div>' +
        '</div>' +
        '<div class="sim-modal-foot">' +
        '<button type="button" class="sim-btn sim-btn--ghost" data-close-modal="1">' + escapeHtml(tr('close')) + '</button>' +
        '</div>' +
        '</div>';
    } else if (m.type === 'reset_confirm') {
      html =
        '<div class="sim-modal" role="dialog" aria-modal="true">' +
        '<div class="sim-modal-head"><div class="sim-modal-title">' + escapeHtml(tr('resetTitle')) + '</div></div>' +
        '<div class="sim-modal-body"><p class="sim-note-text" style="margin:0;">' + escapeHtml(tr('resetMsg')) + '</p></div>' +
        '<div class="sim-modal-foot">' +
        '<button type="button" class="sim-btn sim-btn--ghost" data-close-modal="1">' + escapeHtml(tr('cancel')) + '</button>' +
        '<button type="button" class="sim-btn sim-btn--primary" data-confirm-reset="1">' + escapeHtml(tr('reset')) + '</button>' +
        '</div>' +
        '</div>';
    } else if (m.type === 'changelog') {
      var items = tr('changelogItems');
      html =
        '<div class="sim-modal" role="dialog" aria-modal="true">' +
        '<div class="sim-modal-head"><div>' +
        '<div class="sim-modal-title">' + escapeHtml(tr('changelogTitle')) + '</div>' +
        '<div class="sim-modal-sub">v1.2.0</div>' +
        '</div></div>' +
        '<div class="sim-modal-body">' +
        '<ul class="sim-changelog-list">' +
        items
          .map(function (line) {
            return '<li>' + escapeHtml(line) + '</li>';
          })
          .join('') +
        '</ul>' +
        '</div>' +
        '<div class="sim-modal-foot">' +
        '<button type="button" class="sim-btn sim-btn--ghost" data-close-modal="1">' + escapeHtml(tr('close')) + '</button>' +
        '</div>' +
        '</div>';
    } else if (m.type === 'app_picker') {
      var q = normalizeSearch(m.query || '');
      var filtered = APP_CATALOG.filter(function (app) {
        if (!q) return true;
        return normalizeSearch(app.name).indexOf(q) !== -1 || normalizeSearch(app.pkg).indexOf(q) !== -1;
      });

      var listHtml =
        filtered.length === 0
          ? '<div class="sim-picker-empty">' + escapeHtml(tr('pickerEmpty')) + '</div>'
          : filtered
              .map(function (app) {
                var selected = state.selectedAppIds.indexOf(app.id) !== -1;
                return (
                  '<div class="sim-picker-row" data-picker-toggle="' + escapeHtml(app.id) + '">' +
                  '<div class="app-row-icon">' + svgIcon(app.id, 15) + '</div>' +
                  '<div class="app-row-info"><div class="app-row-title">' + escapeHtml(app.name) + '</div></div>' +
                  renderSwitch(selected, app.name, 'tabindex="-1"', false) +
                  '</div>'
                );
              })
              .join('');

      html =
        '<div class="sim-modal" role="dialog" aria-modal="true">' +
        '<div class="sim-modal-head">' +
        '<div class="sim-modal-title">' + escapeHtml(tr('pickerTitle')) + '</div>' +
        '<div class="sim-modal-count">' + escapeHtml(tr('pickerCount', { n: state.selectedAppIds.length })) + '</div>' +
        '</div>' +
        '<div class="sim-modal-body">' +
        '<div class="sim-search-wrap">' +
        '<input type="text" class="sim-search-input" id="sim-picker-search" value="' + escapeHtml(m.query || '') + '" placeholder="' + escapeHtml(tr('pickerSearch')) + '" autocomplete="off">' +
        (m.query ? '<button type="button" class="sim-search-clear" data-picker-clear="1" aria-label="' + escapeHtml(tr('clearSearchAria')) + '">' + svgIcon('close', 12) + '</button>' : '') +
        '</div>' +
        '<div class="sim-picker-list">' + listHtml + '</div>' +
        '</div>' +
        '<div class="sim-modal-foot">' +
        '<button type="button" class="sim-btn sim-btn--primary" data-close-modal="1">' + escapeHtml(tr('done')) + '</button>' +
        '</div>' +
        '</div>';
    } else if (m.type === 'bulk_settings') {
      var allVis = getAllVisibleTargets();
      var draftIncl = m.draftIncluded || [];
      var rows = allVis
        .map(function (t) {
          var isIncl = draftIncl.indexOf(t.id) !== -1;
          return (
            '<div class="sim-picker-row" data-bulk-draft-toggle="' + escapeHtml(t.id) + '">' +
            '<div class="app-row-icon">' + svgIcon(t.id, 15) + '</div>' +
            '<div class="app-row-info"><div class="app-row-title">' + escapeHtml(getTargetName(t)) + '</div></div>' +
            renderSwitch(isIncl, getTargetName(t), 'tabindex="-1"', false) +
            '</div>'
          );
        })
        .join('');

      html =
        '<div class="sim-modal" role="dialog" aria-modal="true">' +
        '<div class="sim-modal-head"><div>' +
        '<div class="sim-modal-title">' + escapeHtml(tr('bulkSettingsTitle')) + '</div>' +
        '<div class="sim-modal-sub">' + escapeHtml(tr('bulkSettingsSub')) + '</div>' +
        '</div></div>' +
        '<div class="sim-modal-body">' +
        '<div class="sim-chip-wrap">' +
        '<button type="button" class="sim-btn sim-btn--sm" data-bulk-select-all="1">' + escapeHtml(tr('selectAll')) + '</button>' +
        '<button type="button" class="sim-btn sim-btn--sm" data-bulk-deselect-all="1">' + escapeHtml(tr('deselectAll')) + '</button>' +
        '</div>' +
        '<div class="sim-picker-list">' + rows + '</div>' +
        '</div>' +
        '<div class="sim-modal-foot">' +
        '<button type="button" class="sim-btn sim-btn--ghost" data-close-modal="1">' + escapeHtml(tr('cancel')) + '</button>' +
        '<button type="button" class="sim-btn sim-btn--primary" data-bulk-save="1">' + escapeHtml(tr('save')) + '</button>' +
        '</div>' +
        '</div>';
    } else if (m.type === 'daily_limit') {
      var target = getTargetById(m.targetId);
      var isPerDay = m.isPerDay;
      var dowShort = tr('dowShort');

      var modeBody = '';
      if (!isPerDay) {
        var presetChips = QUOTA_PRESETS.map(function (min) {
          var isSel = !m.customInput && m.uniform === min;
          var lbl = min === 0 ? tr('focusLimitNone') : min + ' min';
          return (
            '<button type="button" class="sim-pill' + (isSel ? ' is-active' : '') + '" data-limit-preset="' + min + '">' +
            escapeHtml(lbl) +
            '</button>'
          );
        }).join('');

        modeBody =
          '<div class="app-section-label">' + escapeHtml(tr('focusLimitPresets')) + '</div>' +
          '<div class="sim-chip-wrap">' + presetChips + '</div>' +
          '<div class="sim-custom-row">' +
          '<input type="number" min="1" max="600" class="sim-custom-input" id="sim-limit-custom" value="' + escapeHtml(m.customInput || '') + '" placeholder="' + escapeHtml(tr('focusLimitCustomPlaceholder')) + '">' +
          '</div>';
      } else {
        var wdActive =
          m.selectedDays.length === 5 &&
          WEEKDAYS_IDX.every(function (d) {
            return m.selectedDays.indexOf(d) !== -1;
          });
        var weActive =
          m.selectedDays.length === 2 &&
          WEEKEND_IDX.every(function (d) {
            return m.selectedDays.indexOf(d) !== -1;
          });

        var dayChips = dowShort
          .map(function (lbl, idx) {
            var sel = m.selectedDays.indexOf(idx) !== -1;
            var mins = m.perDay[idx] || 0;
            return (
              '<button type="button" class="sim-day-chip' +
              (sel ? ' is-selected' : '') +
              (mins > 0 ? ' has-limit' : '') +
              '" data-limit-day="' + idx + '">' +
              '<span class="sim-day-chip-name">' + escapeHtml(lbl) + '</span>' +
              '<span class="sim-day-chip-val">' + (mins > 0 ? mins + 'm' : '-') + '</span>' +
              '</button>'
            );
          })
          .join('');

        var commonVal = null;
        if (m.selectedDays.length > 0) {
          var firstV = m.perDay[m.selectedDays[0]] || 0;
          var allSame = m.selectedDays.every(function (d) {
            return (m.perDay[d] || 0) === firstV;
          });
          if (allSame) commonVal = firstV;
        }

        var perDayPresets = QUOTA_PRESETS.map(function (min) {
          var isSel = !m.customInput && commonVal === min;
          var lbl = min === 0 ? tr('focusLimitNone') : min + ' min';
          return (
            '<button type="button" class="sim-pill' + (isSel ? ' is-active' : '') + '" data-limit-preset="' + min + '">' +
            escapeHtml(lbl) +
            '</button>'
          );
        }).join('');

        modeBody =
          '<div class="app-section-label">' + escapeHtml(tr('focusLimitDayGroup')) + '</div>' +
          '<div class="sim-mode-grid">' +
          '<button type="button" class="sim-pill' + (wdActive ? ' is-active' : '') + '" data-limit-group="weekdays">' + escapeHtml(tr('focusLimitWeekdays')) + '</button>' +
          '<button type="button" class="sim-pill' + (weActive ? ' is-active' : '') + '" data-limit-group="weekend">' + escapeHtml(tr('focusLimitWeekend')) + '</button>' +
          '</div>' +
          '<div class="sim-day-grid">' + dayChips + '</div>' +
          '<div class="app-section-label">' + escapeHtml(tr('focusLimitPresets')) + '</div>' +
          '<div class="sim-chip-wrap">' + perDayPresets + '</div>' +
          '<div class="sim-custom-row">' +
          '<input type="number" min="1" max="600" class="sim-custom-input" id="sim-limit-custom" value="' + escapeHtml(m.customInput || '') + '" placeholder="' + escapeHtml(tr('focusLimitCustomPlaceholder')) + '">' +
          '<button type="button" class="sim-btn sim-btn--primary" data-limit-apply-custom="1">' + escapeHtml(tr('apply')) + '</button>' +
          '</div>';
      }

      html =
        '<div class="sim-modal" role="dialog" aria-modal="true">' +
        '<div class="sim-modal-head">' +
        '<div style="display:flex;align-items:center;gap:9px;min-width:0;">' +
        '<div class="app-row-icon">' + svgIcon(target.id, 15) + '</div>' +
        '<div>' +
        '<div class="sim-modal-sub">' + escapeHtml(tr('focusLimitSubtitle')) + '</div>' +
        '<div class="sim-modal-title">' + escapeHtml(getTargetName(target)) + '</div>' +
        '</div></div></div>' +
        '<div class="sim-modal-body">' +
        '<div class="sim-mode-grid">' +
        '<button type="button" class="sim-pill' + (!isPerDay ? ' is-active' : '') + '" data-limit-mode="uniform">' + escapeHtml(tr('focusLimitModeUniform')) + '</button>' +
        '<button type="button" class="sim-pill' + (isPerDay ? ' is-active' : '') + '" data-limit-mode="per_day">' + escapeHtml(tr('focusLimitModePerDay')) + '</button>' +
        '</div>' +
        modeBody +
        '</div>' +
        '<div class="sim-modal-foot">' +
        '<button type="button" class="sim-btn sim-btn--ghost" data-close-modal="1">' + escapeHtml(tr('cancel')) + '</button>' +
        '<button type="button" class="sim-btn sim-btn--primary" data-limit-save="1">' + escapeHtml(tr('save')) + '</button>' +
        '</div>' +
        '</div>';
    } else if (m.type === 'routine_edit') {
      var allVisR = getAllVisibleTargets();
      var rTargets = m.draftTargets || [];
      var targetRows = allVisR
        .map(function (t) {
          var sel = rTargets.indexOf(t.id) !== -1;
          return (
            '<div class="sim-picker-row" data-routine-target-toggle="' + escapeHtml(t.id) + '">' +
            '<div class="app-row-icon">' + svgIcon(t.id, 14) + '</div>' +
            '<div class="app-row-info"><div class="app-row-title">' + escapeHtml(getTargetName(t)) + '</div></div>' +
            renderSwitch(sel, getTargetName(t), 'tabindex="-1"', false) +
            '</div>'
          );
        })
        .join('');

      html =
        '<div class="sim-modal" role="dialog" aria-modal="true">' +
        '<div class="sim-modal-head"><div class="sim-modal-title">' +
        escapeHtml(m.isNew ? tr('focusRoutineNew') : tr('focusRoutineEdit')) +
        '</div></div>' +
        '<div class="sim-modal-body">' +
        '<div class="sim-search-wrap">' +
        '<input type="text" class="sim-search-input" id="sim-routine-name" value="' + escapeHtml(m.draftName || '') + '" placeholder="' + escapeHtml(tr('focusRoutineName')) + '">' +
        '</div>' +
        '<div class="app-section-label">' + escapeHtml(tr('focusRoutineApps')) + '</div>' +
        '<div class="sim-picker-list">' + targetRows + '</div>' +
        '</div>' +
        '<div class="sim-modal-foot">' +
        (!m.isNew
          ? '<button type="button" class="sim-btn sim-btn--ghost" style="margin-right:auto;" data-routine-delete="' + escapeHtml(m.routineId) + '">' + escapeHtml(tr('deleteAction')) + '</button>'
          : '') +
        '<button type="button" class="sim-btn sim-btn--ghost" data-close-modal="1">' + escapeHtml(tr('cancel')) + '</button>' +
        '<button type="button" class="sim-btn sim-btn--primary" data-routine-save="1">' + escapeHtml(tr('save')) + '</button>' +
        '</div>' +
        '</div>';
    }

    layer.innerHTML = html;
    layer.hidden = false;

    if (m.type === 'app_picker' && m.keepFocus) {
      var input = document.getElementById('sim-picker-search');
      if (input) {
        input.focus();
        var len = input.value.length;
        try {
          input.setSelectionRange(len, len);
        } catch (_) {}
      }
      m.keepFocus = false;
    }
  }

  // ---------------------------------------------------------------------------
  // Full-Screen Overlays (CustomizationScreen & NerdStatsScreen)
  // ---------------------------------------------------------------------------
  function renderCustomizationOverlay() {
    var themeNames = tr('themes');
    var themeCards = THEME_META.map(function (th) {
      var sel = state.theme === th.id;
      return (
        '<button type="button" class="sim-theme-card' + (sel ? ' is-selected' : '') + '" data-select-theme="' + th.id + '">' +
        '<div class="sim-theme-preview" style="background:' + th.bg + ';border-color:' + th.border + ';" aria-hidden="true">' +
        '<div class="sim-theme-prev-top">' +
        '<span class="sim-theme-prev-title" style="background:' + th.ink + ';"></span>' +
        '<span class="sim-theme-prev-pill" style="background:' + th.primary + ';"></span>' +
        '</div>' +
        '<div class="sim-theme-prev-card" style="background:' + th.surface + ';border-color:' + th.border + ';">' +
        '<div class="sim-theme-prev-lines">' +
        '<span class="sim-theme-prev-line" style="background:' + th.ink + ';width:34px;"></span>' +
        '<span class="sim-theme-prev-line is-sub" style="background:' + th.muted + ';width:22px;"></span>' +
        '</div>' +
        '<span class="sim-theme-prev-switch" style="background:' + th.primary + ';">' +
        '<span class="sim-theme-prev-thumb" style="background:' + th.onPrimary + ';"></span>' +
        '</span>' +
        '</div>' +
        '<div class="sim-theme-prev-bars">' +
        '<span style="height:40%;background:' + th.barMuted + ';"></span>' +
        '<span style="height:72%;background:' + th.barSecondary + ';"></span>' +
        '<span style="height:52%;background:' + th.barSecondary + ';"></span>' +
        '<span style="height:100%;background:' + th.primary + ';"></span>' +
        '<span style="height:65%;background:' + th.barSecondary + ';"></span>' +
        '</div>' +
        '</div>' +
        '<div class="sim-theme-meta">' +
        '<span class="sim-theme-name">' + escapeHtml(themeNames[th.id]) + '</span>' +
        (sel ? '<span class="sim-theme-badge">' + escapeHtml(tr('themeActive')) + '</span>' : '') +
        '</div>' +
        '</button>'
      );
    }).join('');

    var visRows = SPECIAL_TARGETS.map(function (t) {
      var locked = isTargetForceLocked(t.id);
      var visible = locked || state.hiddenSpecialIds.indexOf(t.id) === -1;
      return (
        '<div class="app-row">' +
        '<div class="app-row-icon">' + svgIcon(t.id, 15) + '</div>' +
        '<div class="app-row-info">' +
        '<div class="app-row-title">' + escapeHtml(getTargetName(t)) + '</div>' +
        (locked
          ? '<div class="app-row-sub is-locked"><span class="app-lock-inline">' + svgIcon('lock', 10) + '</span><span>' + escapeHtml(tr('customVisLocked')) + '</span></div>'
          : '') +
        '</div>' +
        renderSwitch(
          visible,
          getTargetName(t),
          'data-vis-toggle="' + escapeHtml(t.id) + '"',
          locked
        ) +
        '</div>'
      );
    }).join('');

    var statsVisRows = getAllConfiguredTargets().map(function (t) {
      var visibleInStats = state.statsHiddenTargetIds.indexOf(t.id) === -1;
      return (
        '<div class="app-row">' +
        '<div class="app-row-icon">' + svgIcon(t.id, 15) + '</div>' +
        '<div class="app-row-info">' +
        '<div class="app-row-title">' + escapeHtml(getTargetName(t)) + '</div>' +
        '</div>' +
        renderSwitch(
          visibleInStats,
          getTargetName(t),
          'data-stats-vis-toggle="' + escapeHtml(t.id) + '"',
          false
        ) +
        '</div>'
      );
    }).join('');

    return (
      '<div class="sim-overlay-bar">' +
      '<div class="sim-overlay-bar-left">' +
      '<button type="button" class="app-icon-btn" data-close-overlay="1" aria-label="' + escapeHtml(tr('close')) + '">' +
      svgIcon('back', 15) +
      '</button>' +
      '<div class="sim-overlay-title">' + escapeHtml(tr('customTitle')) + '</div>' +
      '</div>' +
      '</div>' +
      '<div class="sim-overlay-body">' +
      '<div class="app-section-label">' + escapeHtml(tr('customThemes')) + '</div>' +
      '<div class="sim-theme-grid">' + themeCards + '</div>' +
      '<div class="app-section-label">' + escapeHtml(tr('customLang')) + '</div>' +
      '<div class="sim-lang-toggle">' +
      '<button type="button" class="sim-lang-btn' + (state.lang === 'fr' ? ' is-active' : '') + '" data-select-lang="fr">FR</button>' +
      '<button type="button" class="sim-lang-btn' + (state.lang === 'en' ? ' is-active' : '') + '" data-select-lang="en">EN</button>' +
      '</div>' +
      '<div class="app-section-label">' + escapeHtml(tr('customVis')) + '</div>' +
      '<p class="sim-note-text">' + escapeHtml(tr('customVisNote')) + '</p>' +
      '<div class="app-list-card">' + visRows + '</div>' +
      '<button type="button" class="app-outline-cta" data-open-modal="app_picker">' + escapeHtml(tr('manageApps')) + '</button>' +
      '<div class="app-section-label">' + escapeHtml(tr('customStats')) + '</div>' +
      '<p class="sim-note-text">' + escapeHtml(tr('customStatsHint')) + '</p>' +
      '<div class="app-list-card">' + statsVisRows + '</div>' +
      '<button type="button" class="app-outline-cta" data-custom-reset="1" style="margin-top:12px;">' + escapeHtml(tr('customReset')) + '</button>' +
      '</div>'
    );
  }

  function renderNerdStatsOverlay() {
    var metric = state.nerd.metric;
    var values = HOURLY_BASE[metric] || HOURLY_BASE.blocked;
    var total = 0;
    var maxVal = 0;
    var peakHour = -1;
    var i;
    for (i = 0; i < 24; i++) {
      var v = state.stats.resetZero ? 0 : values[i];
      total += v;
      if (v > maxVal) {
        maxVal = v;
        peakHour = i;
      }
    }

    var scaleMax = Math.max(1, maxVal);
    var selHour = state.nerd.selectedHour;
    var peakStr = peakHour === -1
      ? '-'
      : (peakHour < 10 ? '0' : '') + peakHour + (state.lang === 'fr' ? 'h-' : ':00-') + ((peakHour + 1) % 24 < 10 ? '0' : '') + ((peakHour + 1) % 24) + (state.lang === 'fr' ? 'h' : ':00');

    var svgBars = [];
    svgBars.push('<svg class="stats-svg" viewBox="0 0 264 74" role="img" aria-label="' + escapeHtml(tr('nerdChartAria')) + '">');
    svgBars.push('<line x1="0" y1="68" x2="264" y2="68" stroke="var(--ph-outline-variant)" stroke-width="1"></line>');
    var slot = 264 / 24;
    for (i = 0; i < 24; i++) {
      var hv = state.stats.resetZero ? 0 : values[i];
      var x = i * slot + 1.5;
      var bw = slot - 3;
      var bh = hv > 0 ? Math.max(4, (hv / scaleMax) * 56) : 2;
      var isSel = i === selHour;
      var isPeak = i === peakHour && hv > 0;
      var fill = hv === 0 ? 'var(--ph-bar-muted)' : (isSel || isPeak ? 'var(--ph-ink)' : 'var(--ph-muted)');
      svgBars.push(
        '<rect x="' + x.toFixed(1) + '" y="' + (68 - bh).toFixed(1) + '" width="' + bw.toFixed(1) + '" height="' + bh.toFixed(1) + '" rx="1.5" fill="' + fill + '" cursor="pointer" data-nerd-hour="' + i + '"></rect>'
      );
      if (isPeak) {
        svgBars.push(
          '<circle cx="' + (x + bw / 2).toFixed(1) + '" cy="' + Math.max(3, 68 - bh - 4).toFixed(1) + '" r="2" fill="var(--ph-ink)"></circle>'
        );
      }
      svgBars.push(
        '<rect x="' + (i * slot).toFixed(1) + '" y="0" width="' + slot.toFixed(1) + '" height="74" fill="transparent" cursor="pointer" data-nerd-hour="' + i + '"></rect>'
      );
    }
    svgBars.push('</svg>');

    var heatCells = '';
    for (i = 0; i < 24; i++) {
      var hVal = state.stats.resetZero ? 0 : values[i];
      var alpha = hVal > 0 ? (0.14 + 0.86 * (hVal / scaleMax)).toFixed(2) : '0';
      var hourAria = state.lang === 'fr' ? i + 'h' : (i < 10 ? '0' : '') + i + ':00';
      heatCells +=
        '<button type="button" class="nerd-heat-cell' + (i === selHour ? ' is-selected' : '') + '" data-nerd-hour="' + i + '" aria-label="' + hourAria + '">' +
        (hVal > 0 ? '<span class="nerd-heat-fill" style="opacity:' + alpha + ';"></span>' : '') +
        '</button>';
    }

    var selBanner = '';
    if (selHour !== null && selHour >= 0 && selHour < 24) {
      var hStr = (selHour < 10 ? '0' : '') + selHour + (state.lang === 'fr' ? 'h-' : ':00-') + ((selHour + 1) % 24 < 10 ? '0' : '') + ((selHour + 1) % 24) + (state.lang === 'fr' ? 'h' : ':00');
      var selVal = state.stats.resetZero ? 0 : values[selHour];
      selBanner =
        '<div class="nerd-selected-pill">' +
        escapeHtml(tr('nerdSelectedHour', { h: hStr, v: formatMetricValue(metric, selVal) })) +
        '</div>';
    }

    var allVis = getAllVisibleTargets();
    var totalBlocks7d = 0;
    var totalTime7d = 0;
    var shareEntries = [];
    for (i = 0; i < allVis.length; i++) {
      var tb = getTargetWeekSum(allVis[i], 'blocked');
      var tt = getTargetWeekSum(allVis[i], 'time');
      totalBlocks7d += tb;
      totalTime7d += tt;
      if (tt > 0) shareEntries.push({ target: allVis[i], time: tt });
    }
    shareEntries.sort(function (a, b) {
      return b.time - a.time;
    });

    var protectedMin = totalBlocks7d * 3;
    var shareHtml = shareEntries.slice(0, 4).map(function (entry) {
      var pct = totalTime7d > 0 ? (entry.time / totalTime7d) * 100 : 0;
      return (
        '<div style="margin-top:6px;">' +
        '<div class="nerd-mini-line"><span>' + escapeHtml(getTargetName(entry.target)) + '</span><strong>' + formatCompactMetric('time', entry.time) + ' (' + pct.toFixed(0) + '%)</strong></div>' +
        '<div class="nerd-prop-bar"><div class="nerd-prop-fill" style="width:' + Math.max(4, pct).toFixed(1) + '%;"></div></div>' +
        '</div>'
      );
    }).join('');

    var subApp = getSelectedAppTargets()[0] || getSpecialTarget('yt_videos');
    var metricLabels = tr('statsMetrics');
    var scrollSpeedText = state.stats.resetZero ? '-' : (state.lang === 'fr' ? '1,8 / min' : '1.8 / min');
    var ratioVal = state.lang === 'fr' ? '1,35' : '1.35';
    var transferLift = state.lang === 'fr' ? '2,00' : '2.00';
    var transfersHtml = (state.stats.resetZero || totalTime7d === 0)
      ? '<div style="font-size:0.65rem;color:var(--ph-muted);margin-top:4px;">' + escapeHtml(tr('statsNoData')) + '</div>'
      : '<div class="nerd-transfer-box">' +
        '<div class="nerd-transfer-title">Insta Reels -&gt; ' + escapeHtml(getTargetName(subApp)) + '</div>' +
        '<div class="nerd-transfer-meta">' + escapeHtml(tr('nerdTransferRow', { h: '22m', l: '11m', x: transferLift })) + '</div>' +
        '</div>';

    return (
      '<div class="sim-overlay-bar">' +
      '<div class="sim-overlay-bar-left">' +
      '<span class="sim-overlay-title">' + escapeHtml(tr('nerdTitle')) + '</span>' +
      '</div>' +
      '<button type="button" class="app-icon-btn" data-close-overlay="1" aria-label="' + escapeHtml(tr('close')) + '">' +
      svgIcon('close', 14) +
      '</button>' +
      '</div>' +
      '<div class="sim-overlay-body">' +
      '<div class="app-section-label">' + escapeHtml(tr('nerdSecHourly')) + '</div>' +
      '<div class="nerd-card nerd-card--strong">' +
      '<div class="stats-metric-tabs" role="group" aria-label="' + escapeHtml(tr('statsMetricsAria')) + '">' +
      '<button type="button" class="stats-metric-btn' + (metric === 'blocked' ? ' is-active' : '') + '" data-nerd-metric="blocked">' + escapeHtml(metricLabels.blocked) + '</button>' +
      '<button type="button" class="stats-metric-btn' + (metric === 'time' ? ' is-active' : '') + '" data-nerd-metric="time">' + escapeHtml(metricLabels.time) + '</button>' +
      '<button type="button" class="stats-metric-btn' + (metric === 'scrolls' ? ' is-active' : '') + '" data-nerd-metric="scrolls">' + escapeHtml(metricLabels.scrolls) + '</button>' +
      '</div>' +
      '<div class="nerd-row-between" style="font-size:0.65rem;margin-bottom:4px;">' +
      '<strong class="nerd-mono">' + escapeHtml(tr('nerdPeak', { p: peakStr })) + '</strong>' +
      '<span class="nerd-mono" style="color:var(--ph-muted);">' + escapeHtml(tr('nerdTotal', { t: formatMetricValue(metric, total) })) + '</span>' +
      '</div>' +
      svgBars.join('') +
      '<div class="nerd-ticks"><span>00h</span><span>06h</span><span>12h</span><span>18h</span><span>23h</span></div>' +
      selBanner +
      '<div class="nerd-row-between" style="margin-top:6px;">' +
      '<span style="font-size:0.625rem;font-weight:600;color:var(--ph-muted);">' + escapeHtml(tr('nerdHeatmap')) + '</span>' +
      '<span class="nerd-mono" style="font-size:0.5625rem;color:var(--ph-muted);">' + escapeHtml(tr('nerdHeatLegend')) + '</span>' +
      '</div>' +
      '<div class="nerd-heatmap-grid">' + heatCells + '</div>' +
      '</div>' +
      '<div class="app-section-label">' + escapeHtml(tr('nerdSecMetrics')) + '</div>' +
      '<div class="nerd-two-col">' +
      '<div class="nerd-card">' +
      '<div class="nerd-metric-title">' + escapeHtml(tr('nerdScrollSpeed')) + '</div>' +
      '<div class="nerd-metric-big">' + escapeHtml(scrollSpeedText) + '</div>' +
      '<div class="nerd-mini-line"><span>Insta</span><strong>' + (state.stats.resetZero ? '-' : (state.lang === 'fr' ? '2,1' : '2.1')) + '</strong></div>' +
      '<div class="nerd-mini-line"><span>' + escapeHtml(tr('ytShortsShort')) + '</span><strong>' + (state.stats.resetZero ? '-' : (state.lang === 'fr' ? '1,6' : '1.6')) + '</strong></div>' +
      '<div class="nerd-mini-line"><span>TikTok</span><strong>' + (state.stats.resetZero ? '-' : (state.lang === 'fr' ? '1,9' : '1.9')) + '</strong></div>' +
      '</div>' +
      '<div class="nerd-card">' +
      '<div class="nerd-metric-title">' + escapeHtml(tr('nerdImpulsivity')) + '</div>' +
      '<div class="nerd-metric-big">' + (state.stats.resetZero ? '-' : '34/100') + '</div>' +
      '<div class="nerd-mini-line"><span>' + escapeHtml(tr('nerdBursts', { n: state.stats.resetZero ? 0 : 4 })) + '</span></div>' +
      '<div class="nerd-mini-line"><span>' + escapeHtml(tr('nerdPeakShare', { p: state.stats.resetZero ? 0 : 28 })) + '</span></div>' +
      '</div>' +
      '</div>' +
      '<div class="nerd-card">' +
      '<div class="nerd-row-between" style="margin-bottom:6px;">' +
      '<span class="nerd-wdwe-title">' + escapeHtml(tr('nerdWdWe')) + '</span>' +
      '<span class="nerd-wdwe-ratio">' + escapeHtml(state.stats.resetZero ? '-' : tr('nerdWdWeRatio', { r: ratioVal })) + '</span>' +
      '</div>' +
      '<div class="nerd-two-col" style="margin-bottom:0;">' +
      '<div>' +
      '<div class="nerd-metric-title">' + escapeHtml(tr('nerdWeekday')) + '</div>' +
      '<div class="nerd-mini-line"><span>' + escapeHtml(metricLabels.blocked) + '</span><strong>' + (state.stats.resetZero ? '0' : (state.lang === 'fr' ? '15,2' : '15.2')) + '</strong></div>' +
      '<div class="nerd-mini-line"><span>' + escapeHtml(metricLabels.time) + '</span><strong>' + (state.stats.resetZero ? '0m' : '48m') + '</strong></div>' +
      '</div>' +
      '<div>' +
      '<div class="nerd-metric-title">' + escapeHtml(tr('nerdWeekend')) + '</div>' +
      '<div class="nerd-mini-line"><span>' + escapeHtml(metricLabels.blocked) + '</span><strong>' + (state.stats.resetZero ? '0' : (state.lang === 'fr' ? '19,5' : '19.5')) + '</strong></div>' +
      '<div class="nerd-mini-line"><span>' + escapeHtml(metricLabels.time) + '</span><strong>' + (state.stats.resetZero ? '0m' : '65m') + '</strong></div>' +
      '</div>' +
      '</div>' +
      '</div>' +
      '<div class="app-section-label">' + escapeHtml(tr('nerdSecInsights')) + '</div>' +
      '<div class="nerd-card nerd-card--strong">' +
      '<div class="nerd-metric-title">' + escapeHtml(tr('nerdProtected')) + '</div>' +
      '<div class="nerd-metric-big" style="font-size:1.35rem;">' + escapeHtml(formatMetricValue('time', protectedMin)) + '</div>' +
      '<div style="font-size:0.625rem;color:var(--ph-muted);">' + escapeHtml(tr('nerdProtectedBasis')) + '</div>' +
      '</div>' +
      '<div class="nerd-card">' +
      '<div style="font-size:0.72rem;font-weight:600;">' + escapeHtml(tr('nerdTimeShare')) + '</div>' +
      (shareHtml || '<div style="font-size:0.65rem;color:var(--ph-muted);margin-top:4px;">' + escapeHtml(tr('statsNoData')) + '</div>') +
      '</div>' +
      '<div class="nerd-card">' +
      '<div style="font-size:0.72rem;font-weight:600;">' + escapeHtml(tr('nerdTransfers')) + '</div>' +
      transfersHtml +
      '</div>' +
      '</div>'
    );
  }

  function renderOverlayLayer() {
    var layer = document.getElementById('sim-overlay-layer');
    if (!layer) return;

    if (!state.overlay) {
      layer.hidden = true;
      layer.innerHTML = '';
      return;
    }

    if (state.overlay === 'customization') {
      layer.innerHTML = renderCustomizationOverlay();
    } else if (state.overlay === 'nerd_stats') {
      layer.innerHTML = renderNerdStatsOverlay();
    }
    layer.hidden = false;
  }

  function renderAll() {
    updateChromeText();
    renderBlockerPanel();
    renderStatsPanel();
    renderFocusPanel();
    renderOverlayLayer();
    renderModalLayer();
  }

  // ---------------------------------------------------------------------------
  // Actions
  // ---------------------------------------------------------------------------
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
      if (pEl) pEl.hidden = pName !== tabName;
    }
  }

  function openNerdStats() {
    state.modal = null;
    state.overlay = 'nerd_stats';
    renderOverlayLayer();
    renderModalLayer();
    showToast(tr('nerdTitle'));
  }

  function stopPomodoro(silent) {
    var pomo = state.focus.pomodoro;
    if (pomo.intervalId !== null) {
      clearInterval(pomo.intervalId);
      pomo.intervalId = null;
    }
    pomo.running = false;
    pomo.remainingSec = pomo.durationMin * 60;
    renderAll();
    if (!silent) showToast(tr('toastPomoStop'));
    emitInteract('pomodoro:stop');
  }

  function startPomodoro() {
    var pomo = state.focus.pomodoro;
    if (pomo.intervalId !== null) clearInterval(pomo.intervalId);
    pomo.running = true;
    pomo.remainingSec = pomo.durationMin * 60;
    state.stats.lastBlockJustNow = true;
    state.stats.bonusByTarget.insta = (state.stats.bonusByTarget.insta || 0) + 1;

    renderAll();
    showToast(tr('toastPomoStart'));
    emitInteract('pomodoro:start');

    pomo.intervalId = setInterval(function () {
      pomo.remainingSec -= 1;
      if (pomo.remainingSec <= 0) {
        stopPomodoro(true);
        showToast(tr('toastPomoStop'));
        return;
      }
      var timerEl = document.getElementById('sim-pomo-timer');
      if (timerEl) timerEl.textContent = formatMMSS(pomo.remainingSec);
      var bannerEl = document.getElementById('sim-blocker-pomo-banner');
      if (bannerEl) bannerEl.textContent = tr('focusBanner', { t: formatMMSS(pomo.remainingSec) });
    }, 1000);
  }

  function handleBulkToggle() {
    var included = getIncludedBulkTargets();
    if (included.length === 0) {
      state.bulkFeedback = tr('bulkNoneSelected');
      showToast(state.bulkFeedback);
      renderBlockerPanel();
      return;
    }

    var enable = shouldOfferEnableAll(included);
    var lockedCount = 0;
    var changedCount = 0;

    for (var i = 0; i < included.length; i++) {
      var id = included[i].id;
      if (isTargetForceLocked(id)) {
        if (!enable) lockedCount += 1;
        continue;
      }
      if (getManualState(id) !== enable) {
        state.manualStates[id] = enable;
        changedCount += 1;
        if (enable) {
          state.stats.bonusByTarget[id] = (state.stats.bonusByTarget[id] || 0) + 1;
          state.stats.lastBlockJustNow = true;
        }
      }
    }

    if (lockedCount === 1) {
      state.bulkFeedback = tr('bulkLockedOne');
      showToast(state.bulkFeedback);
    } else if (lockedCount > 1) {
      state.bulkFeedback = tr('bulkLockedMany', { n: lockedCount });
      showToast(state.bulkFeedback);
    } else {
      state.bulkFeedback = '';
      if (changedCount > 0) {
        showToast(enable ? tr('bulkAllEnabled') : tr('bulkAllDisabled'));
      }
    }

    renderBlockerPanel();
    renderStatsPanel();
    emitInteract('bulk:' + (enable ? 'on' : 'off'));
  }

  function openDailyLimitModal(targetId) {
    var sched = state.limits[targetId] || makeUniformSchedule(0);
    var isPreset = QUOTA_PRESETS.indexOf(sched.uniform) !== -1;
    state.modal = {
      type: 'daily_limit',
      targetId: targetId,
      isPerDay: Boolean(sched.isPerDay),
      uniform: isPreset ? sched.uniform : 0,
      perDay: sched.perDay.slice(),
      selectedDays: [TODAY_DOW],
      customInput: !sched.isPerDay && !isPreset && sched.uniform > 0 ? String(sched.uniform) : ''
    };
    renderModalLayer();
  }

  function openRoutineModal(routineId) {
    if (!routineId) {
      var allIds = getAllVisibleTargets().map(function (t) {
        return t.id;
      });
      state.modal = {
        type: 'routine_edit',
        isNew: true,
        routineId: null,
        draftName: state.lang === 'en' ? 'Deep Work' : 'Révisions',
        draftTargets: allIds.slice(0, Math.min(4, allIds.length))
      };
    } else {
      var found = null;
      for (var i = 0; i < state.routines.length; i++) {
        if (state.routines[i].id === routineId) {
          found = state.routines[i];
          break;
        }
      }
      if (!found) return;
      state.modal = {
        type: 'routine_edit',
        isNew: false,
        routineId: found.id,
        draftName: getRoutineTitle(found),
        draftTargets: found.targets.slice()
      };
    }
    renderModalLayer();
  }

  // ---------------------------------------------------------------------------
  // Event Binding
  // ---------------------------------------------------------------------------
  function bindEvents(root) {
    var tabButtons = root.querySelectorAll('[data-sim-tab]');
    for (var i = 0; i < tabButtons.length; i++) {
      (function (btn) {
        var tabName = btn.getAttribute('data-sim-tab');

        if (tabName === 'stats') {
          var startHold = function () {
            if (state.nerdHoldTimer) clearTimeout(state.nerdHoldTimer);
            state.nerdHoldTimer = setTimeout(function () {
              state.nerdHoldTimer = null;
              state.nerdTapCount = 0;
              openNerdStats();
            }, NERD_HOLD_MS);
          };
          var cancelHold = function () {
            if (state.nerdHoldTimer) {
              clearTimeout(state.nerdHoldTimer);
              state.nerdHoldTimer = null;
            }
          };

          btn.addEventListener('pointerdown', startHold);
          btn.addEventListener('pointerup', cancelHold);
          btn.addEventListener('pointerleave', cancelHold);
          btn.addEventListener('pointercancel', cancelHold);
        }

        btn.addEventListener('click', function () {
          switchTab(tabName);
          if (tabName === 'stats') {
            var now = Date.now();
            if (now - state.nerdLastTapMs <= NERD_TAP_WINDOW_MS) {
              state.nerdTapCount += 1;
            } else {
              state.nerdTapCount = 1;
            }
            state.nerdLastTapMs = now;
            if (state.nerdTapCount >= NERD_TAP_TARGET) {
              state.nerdTapCount = 0;
              state.nerdLastTapMs = 0;
              openNerdStats();
            }
          } else {
            state.nerdTapCount = 0;
          }
        });
      })(tabButtons[i]);
    }

    var settingsBtn = document.getElementById('sim-settings-btn');
    if (settingsBtn) {
      settingsBtn.addEventListener('click', function () {
        state.modal = { type: 'settings' };
        renderModalLayer();
      });
    }

    root.addEventListener('input', function (e) {
      if (e.target && e.target.id === 'sim-picker-search' && state.modal && state.modal.type === 'app_picker') {
        state.modal.query = e.target.value;
        state.modal.keepFocus = true;
        renderModalLayer();
      } else if (e.target && e.target.id === 'sim-limit-custom' && state.modal && state.modal.type === 'daily_limit') {
        state.modal.customInput = e.target.value;
      } else if (e.target && e.target.id === 'sim-routine-name' && state.modal && state.modal.type === 'routine_edit') {
        state.modal.draftName = e.target.value;
      }
    });

    root.addEventListener('click', function (e) {
      var target = e.target;

      // Backdrop click closes modal
      if (target && target.id === 'sim-modal-layer') {
        state.modal = null;
        renderModalLayer();
        return;
      }

      if (target.closest('[data-close-modal]')) {
        state.modal = null;
        renderModalLayer();
        return;
      }

      if (target.closest('[data-close-overlay]')) {
        state.overlay = null;
        renderOverlayLayer();
        return;
      }

      var openOverlayBtn = target.closest('[data-open-overlay]');
      if (openOverlayBtn) {
        state.modal = null;
        state.overlay = openOverlayBtn.getAttribute('data-open-overlay');
        renderModalLayer();
        renderOverlayLayer();
        return;
      }

      var openModalBtn = target.closest('[data-open-modal]');
      if (openModalBtn) {
        var modalType = openModalBtn.getAttribute('data-open-modal');
        if (modalType === 'bulk_settings') {
          var allVisIds = getAllVisibleTargets().map(function (t) {
            return t.id;
          });
          var draftIncl = allVisIds.filter(function (id) {
            return state.bulkExcludedIds.indexOf(id) === -1;
          });
          state.modal = { type: 'bulk_settings', draftIncluded: draftIncl };
        } else if (modalType === 'app_picker') {
          state.modal = { type: 'app_picker', query: '' };
        } else {
          state.modal = { type: modalType };
        }
        renderModalLayer();
        return;
      }

      if (target.closest('[data-settings-service]')) {
        showToast(tr('serviceToast'));
        return;
      }

      if (target.closest('[data-confirm-reset]')) {
        state.stats.resetZero = true;
        state.stats.bonusByTarget = {};
        state.stats.lastBlockJustNow = false;
        state.nerd.selectedHour = null;
        state.modal = null;
        renderAll();
        showToast(tr('resetDone'));
        return;
      }

      if (target.closest('[data-picker-clear]') && state.modal && state.modal.type === 'app_picker') {
        state.modal.query = '';
        state.modal.keepFocus = true;
        renderModalLayer();
        return;
      }

      var pickerRow = target.closest('[data-picker-toggle]');
      if (pickerRow) {
        var appId = pickerRow.getAttribute('data-picker-toggle');
        var appObj = getCatalogApp(appId);
        if (!appObj) return;
        var idx = state.selectedAppIds.indexOf(appId);
        if (idx === -1) {
          state.selectedAppIds.push(appId);
          state.manualStates[appId] = true;
          showToast(tr('toastAppAdded', { app: appObj.name }));
        } else {
          state.selectedAppIds.splice(idx, 1);
          showToast(tr('toastAppRemoved', { app: appObj.name }));
        }
        renderAll();
        emitInteract('picker:' + appId);
        return;
      }

      if (target.closest('[data-bulk-action]')) {
        handleBulkToggle();
        return;
      }

      if (target.closest('[data-bulk-select-all]') && state.modal && state.modal.type === 'bulk_settings') {
        state.modal.draftIncluded = getAllVisibleTargets().map(function (t) {
          return t.id;
        });
        renderModalLayer();
        return;
      }

      if (target.closest('[data-bulk-deselect-all]') && state.modal && state.modal.type === 'bulk_settings') {
        state.modal.draftIncluded = [];
        renderModalLayer();
        return;
      }

      var bulkDraftRow = target.closest('[data-bulk-draft-toggle]');
      if (bulkDraftRow && state.modal && state.modal.type === 'bulk_settings') {
        var bId = bulkDraftRow.getAttribute('data-bulk-draft-toggle');
        var bIdx = state.modal.draftIncluded.indexOf(bId);
        if (bIdx === -1) state.modal.draftIncluded.push(bId);
        else state.modal.draftIncluded.splice(bIdx, 1);
        renderModalLayer();
        return;
      }

      if (target.closest('[data-bulk-save]') && state.modal && state.modal.type === 'bulk_settings') {
        var visIds = getAllVisibleTargets().map(function (t) {
          return t.id;
        });
        state.bulkExcludedIds = visIds.filter(function (id) {
          return state.modal.draftIncluded.indexOf(id) === -1;
        });
        state.bulkFeedback = '';
        state.modal = null;
        renderBlockerPanel();
        renderModalLayer();
        return;
      }

      // Blocker individual switch
      var appToggle = target.closest('[data-app-toggle]');
      if (appToggle) {
        var tId = appToggle.getAttribute('data-app-toggle');
        var tObj = getTargetById(tId);
        if (!tObj) return;
        var tName = getTargetName(tObj);

        if (isLockedByPomodoro()) {
          showToast(tr('toastLockedPomo'));
          return;
        }
        if (isLockedByRoutine(tId)) {
          showToast(tr('toastLockedRoutine', { app: tName }));
          return;
        }
        if (isLockedByQuotaExhausted(tId)) {
          showToast(tr('toastQuotaOut', { app: tName }));
          return;
        }

        var nextVal = !getManualState(tId);
        state.manualStates[tId] = nextVal;
        state.bulkFeedback = '';

        if (nextVal) {
          state.stats.bonusByTarget[tId] = (state.stats.bonusByTarget[tId] || 0) + 1;
          state.stats.lastBlockJustNow = true;
          showToast(tr('toastBlocked', { app: tName }));
        } else {
          var lim = getTodayLimit(tId);
          var remMin = Math.max(0, lim - (tObj.usedMin || 0));
          if (lim > 0 && remMin > 0) {
            showToast(tr('toastQuotaLeft', { app: tName, m: remMin }));
          } else {
            showToast(tr('toastAllowed', { app: tName }));
          }
        }
        renderBlockerPanel();
        renderStatsPanel();
        emitInteract('blocker:' + tId);
        return;
      }

      // Customization controls
      var themeBtn = target.closest('[data-select-theme]');
      if (themeBtn) {
        state.theme = themeBtn.getAttribute('data-select-theme');
        renderAll();
        showToast(tr('toastTheme', { name: tr('themes')[state.theme] }));
        return;
      }

      var langBtn = target.closest('[data-select-lang]');
      if (langBtn) {
        state.lang = langBtn.getAttribute('data-select-lang');
        renderAll();
        showToast(state.lang === 'fr' ? 'Langue : Français' : 'Language: English');
        return;
      }

      var visBtn = target.closest('[data-vis-toggle]');
      if (visBtn) {
        var vId = visBtn.getAttribute('data-vis-toggle');
        if (isTargetForceLocked(vId)) {
          showToast(tr('customVisLocked'));
          return;
        }
        var hIdx = state.hiddenSpecialIds.indexOf(vId);
        if (hIdx === -1) {
          state.hiddenSpecialIds.push(vId);
          state.manualStates[vId] = false;
        } else {
          state.hiddenSpecialIds.splice(hIdx, 1);
        }
        renderAll();
        emitInteract('vis:' + vId);
        return;
      }

      var statsVisBtn = target.closest('[data-stats-vis-toggle]');
      if (statsVisBtn) {
        var svId = statsVisBtn.getAttribute('data-stats-vis-toggle');
        var svIdx = state.statsHiddenTargetIds.indexOf(svId);
        if (svIdx === -1) {
          state.statsHiddenTargetIds.push(svId);
        } else {
          state.statsHiddenTargetIds.splice(svIdx, 1);
        }
        renderAll();
        emitInteract('stats-vis:' + svId);
        return;
      }

      if (target.closest('[data-custom-reset]')) {
        state.theme = 'pure_light';
        state.lang = 'fr';
        state.hiddenSpecialIds = [];
        state.statsHiddenTargetIds = [];
        renderAll();
        showToast(tr('customResetToast'));
        emitInteract('custom:reset');
        return;
      }

      // Stats tab controls
      var metricBtn = target.closest('[data-stats-metric]');
      if (metricBtn) {
        state.stats.metric = metricBtn.getAttribute('data-stats-metric');
        renderStatsPanel();
        return;
      }

      var filterBtn = target.closest('[data-stats-filter]');
      if (filterBtn) {
        state.stats.filter = filterBtn.getAttribute('data-stats-filter');
        renderStatsPanel();
        return;
      }

      var dayBtn = target.closest('[data-stats-day]');
      if (dayBtn) {
        var dIdx = parseInt(dayBtn.getAttribute('data-stats-day'), 10);
        if (!isNaN(dIdx) && dIdx >= 0 && dIdx < 7) {
          state.stats.selectedDay = dIdx;
          renderStatsPanel();
        }
        return;
      }

      // Nerd stats controls
      var nerdMetricBtn = target.closest('[data-nerd-metric]');
      if (nerdMetricBtn) {
        state.nerd.metric = nerdMetricBtn.getAttribute('data-nerd-metric');
        renderOverlayLayer();
        return;
      }

      var nerdHourBtn = target.closest('[data-nerd-hour]');
      if (nerdHourBtn) {
        var hr = parseInt(nerdHourBtn.getAttribute('data-nerd-hour'), 10);
        if (!isNaN(hr) && hr >= 0 && hr < 24) {
          state.nerd.selectedHour = state.nerd.selectedHour === hr ? null : hr;
          renderOverlayLayer();
        }
        return;
      }

      // Focus tab controls
      if (target.closest('[data-routine-add]')) {
        e.stopPropagation();
        openRoutineModal(null);
        return;
      }

      var routineToggle = target.closest('[data-routine-toggle]');
      if (routineToggle) {
        var rId = routineToggle.getAttribute('data-routine-toggle');
        for (var r = 0; r < state.routines.length; r++) {
          var item = state.routines[r];
          if (item.id === rId) {
            item.active = !item.active;
            showToast(getRoutineTitle(item) + (item.active ? (state.lang === 'en' ? ' enabled' : ' activée') : (state.lang === 'en' ? ' disabled' : ' désactivée')));
            break;
          }
        }
        renderBlockerPanel();
        renderFocusPanel();
        emitInteract('routine:' + rId);
        return;
      }

      var routineEditEl = target.closest('[data-routine-edit]');
      if (routineEditEl) {
        openRoutineModal(routineEditEl.getAttribute('data-routine-edit'));
        return;
      }

      var routineTargetToggle = target.closest('[data-routine-target-toggle]');
      if (routineTargetToggle && state.modal && state.modal.type === 'routine_edit') {
        var rtId = routineTargetToggle.getAttribute('data-routine-target-toggle');
        var rtIdx = state.modal.draftTargets.indexOf(rtId);
        if (rtIdx === -1) state.modal.draftTargets.push(rtId);
        else state.modal.draftTargets.splice(rtIdx, 1);
        renderModalLayer();
        return;
      }

      if (target.closest('[data-routine-save]') && state.modal && state.modal.type === 'routine_edit') {
        var nameInput = document.getElementById('sim-routine-name');
        var finalName = (nameInput ? nameInput.value.trim() : state.modal.draftName) || 'Routine';
        var finalTargets = state.modal.draftTargets.length > 0 ? state.modal.draftTargets.slice() : ['insta'];
        if (state.modal.isNew) {
          state.routines.push({
            id: 'r_' + Date.now(),
            titleFr: finalName,
            titleEn: finalName,
            slot: '14:00 - 18:00',
            daysFr: 'Lun - Ven',
            daysEn: 'Mon - Fri',
            targets: finalTargets,
            active: true,
            locksNow: []
          });
        } else {
          for (var rr = 0; rr < state.routines.length; rr++) {
            if (state.routines[rr].id === state.modal.routineId) {
              state.routines[rr].titleFr = finalName;
              state.routines[rr].titleEn = finalName;
              state.routines[rr].targets = finalTargets;
              break;
            }
          }
        }
        state.modal = null;
        renderAll();
        showToast(tr('focusRoutineSaved'));
        return;
      }

      var routineDeleteBtn = target.closest('[data-routine-delete]');
      if (routineDeleteBtn) {
        var delId = routineDeleteBtn.getAttribute('data-routine-delete');
        state.routines = state.routines.filter(function (x) {
          return x.id !== delId;
        });
        state.modal = null;
        renderAll();
        showToast(tr('focusRoutineDeleted'));
        emitInteract('routine:delete');
        return;
      }

      // Daily Limit Modal triggers & controls
      var openLimitEl = target.closest('[data-open-limit]');
      if (openLimitEl) {
        openDailyLimitModal(openLimitEl.getAttribute('data-open-limit'));
        return;
      }

      var limitModeBtn = target.closest('[data-limit-mode]');
      if (limitModeBtn && state.modal && state.modal.type === 'daily_limit') {
        var nextMode = limitModeBtn.getAttribute('data-limit-mode');
        if (nextMode === 'per_day' && !state.modal.isPerDay) {
          var baseVal = parseInt(state.modal.customInput, 10);
          if (isNaN(baseVal) || baseVal < 1 || baseVal > 600) baseVal = state.modal.uniform || 0;
          state.modal.perDay = [baseVal, baseVal, baseVal, baseVal, baseVal, baseVal, baseVal];
          state.modal.selectedDays = [TODAY_DOW];
          state.modal.customInput = '';
          state.modal.isPerDay = true;
        } else if (nextMode === 'uniform' && state.modal.isPerDay) {
          var fallback = state.modal.perDay[TODAY_DOW] || 0;
          if (QUOTA_PRESETS.indexOf(fallback) !== -1) {
            state.modal.uniform = fallback;
            state.modal.customInput = '';
          } else {
            state.modal.uniform = 0;
            state.modal.customInput = fallback > 0 ? String(fallback) : '';
          }
          state.modal.isPerDay = false;
        }
        renderModalLayer();
        return;
      }

      var limitGroupBtn = target.closest('[data-limit-group]');
      if (limitGroupBtn && state.modal && state.modal.type === 'daily_limit') {
        var grp = limitGroupBtn.getAttribute('data-limit-group');
        state.modal.selectedDays = grp === 'weekdays' ? WEEKDAYS_IDX.slice() : WEEKEND_IDX.slice();
        state.modal.customInput = '';
        renderModalLayer();
        return;
      }

      var limitDayBtn = target.closest('[data-limit-day]');
      if (limitDayBtn && state.modal && state.modal.type === 'daily_limit') {
        var ld = parseInt(limitDayBtn.getAttribute('data-limit-day'), 10);
        if (!isNaN(ld) && ld >= 0 && ld < 7) {
          state.modal.selectedDays = [ld];
          state.modal.customInput = '';
          renderModalLayer();
        }
        return;
      }

      var limitPresetBtn = target.closest('[data-limit-preset]');
      if (limitPresetBtn && state.modal && state.modal.type === 'daily_limit') {
        var pm = parseInt(limitPresetBtn.getAttribute('data-limit-preset'), 10);
        if (!isNaN(pm)) {
          if (!state.modal.isPerDay) {
            state.modal.uniform = pm;
          } else {
            for (var s = 0; s < state.modal.selectedDays.length; s++) {
              state.modal.perDay[state.modal.selectedDays[s]] = pm;
            }
          }
          state.modal.customInput = '';
          renderModalLayer();
        }
        return;
      }

      if (target.closest('[data-limit-apply-custom]') && state.modal && state.modal.type === 'daily_limit') {
        var cVal = parseInt(state.modal.customInput, 10);
        if (!isNaN(cVal) && cVal >= 1 && cVal <= 600) {
          for (var sd = 0; sd < state.modal.selectedDays.length; sd++) {
            state.modal.perDay[state.modal.selectedDays[sd]] = cVal;
          }
          state.modal.customInput = '';
          renderModalLayer();
        }
        return;
      }

      if (target.closest('[data-limit-save]') && state.modal && state.modal.type === 'daily_limit') {
        var targetObj = getTargetById(state.modal.targetId);
        if (!state.modal.isPerDay) {
          var parsedU = parseInt(state.modal.customInput, 10);
          var finalU = !isNaN(parsedU) && parsedU >= 1 && parsedU <= 600 ? parsedU : state.modal.uniform;
          state.limits[state.modal.targetId] = makeUniformSchedule(finalU);
        } else {
          var parsedP = parseInt(state.modal.customInput, 10);
          if (!isNaN(parsedP) && parsedP >= 1 && parsedP <= 600) {
            for (var sp = 0; sp < state.modal.selectedDays.length; sp++) {
              state.modal.perDay[state.modal.selectedDays[sp]] = parsedP;
            }
          }
          state.limits[state.modal.targetId] = makePerDaySchedule(state.modal.perDay);
        }

        var savedId = state.modal.targetId;
        state.modal = null;
        renderAll();
        if (isLockedByQuotaExhausted(savedId)) {
          showToast(tr('toastQuotaOut', { app: getTargetName(targetObj) }));
        } else {
          showToast(tr('toastLimitSaved', { app: getTargetName(targetObj) }));
        }
        emitInteract('quota:' + savedId);
        return;
      }

      // Pomodoro controls
      var durBtn = target.closest('[data-pomo-dur]');
      if (durBtn) {
        var mins = parseInt(durBtn.getAttribute('data-pomo-dur'), 10);
        if (isNaN(mins)) return;
        if (state.focus.pomodoro.running) stopPomodoro(true);
        state.focus.pomodoro.durationMin = mins;
        state.focus.pomodoro.remainingSec = mins * 60;
        renderFocusPanel();
        showToast(tr('toastPomoDur', { m: mins }));
        return;
      }

      if (target.closest('#sim-pomo-cta')) {
        if (state.focus.pomodoro.running) stopPomodoro(false);
        else startPomodoro();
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
      if (e.key === 'Escape') {
        if (state.modal) {
          state.modal = null;
          renderModalLayer();
        } else if (state.overlay) {
          state.overlay = null;
          renderOverlayLayer();
        }
        return;
      }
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
    renderAll();
    bindEvents(root);
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init);
  } else {
    init();
  }
})();
