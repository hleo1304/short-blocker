(function () {
  'use strict';

  // Progressive enhancement marker so [data-reveal] never stays hidden without JS
  if (typeof document !== 'undefined' && document.documentElement) {
    document.documentElement.classList.add('js-ready');
  }

  var GITHUB_RELEASES_LIST_API = 'https://api.github.com/repos/hleo1304/short-blocker/releases?per_page=30';
  var GITHUB_RELEASE_LATEST_API = 'https://api.github.com/repos/hleo1304/short-blocker/releases/latest';
  var FALLBACK_APK_URL = 'https://github.com/hleo1304/short-blocker/releases/latest/download/short-blocker.apk';
  var RELEASE_CACHE_KEY = 'sb_release_cache_v5';
  var RELEASE_CACHE_TTL_MS = 10 * 60 * 1000;
  var FETCH_TIMEOUT_MS = 5000;
  const MIN_DISPLAY_DOWNLOADS = 25;

  function stripIndexHtmlPath(pathname) {
    if (typeof pathname !== 'string' || !pathname) {
      return '/';
    }
    if (!/(?:^|\/)index\.html$/i.test(pathname)) {
      return pathname;
    }
    return pathname.replace(/(?:^|\/)index\.html$/i, '/');
  }

  function normalizeCleanUrl() {
    if (typeof window === 'undefined' || !window.location || !window.history) {
      return;
    }
    var protocol = window.location.protocol;
    if (protocol !== 'http:' && protocol !== 'https:') {
      return;
    }
    if (typeof window.history.replaceState !== 'function') {
      return;
    }
    var pathname = window.location.pathname || '';
    if (!/(?:^|\/)index\.html$/i.test(pathname)) {
      return;
    }
    var cleanPath = stripIndexHtmlPath(pathname);
    var nextUrl = cleanPath + (window.location.search || '') + (window.location.hash || '');
    try {
      var currentState = window.history.state !== undefined ? window.history.state : null;
      window.history.replaceState(currentState, '', nextUrl);
    } catch (_) {
      // Ignore SecurityError on restricted or sandboxed origins
    }
  }

  // Normalize URL immediately on script load so index.html is removed before interactions
  normalizeCleanUrl();

  function prefersReducedMotion() {
    if (typeof window === 'undefined' || typeof window.matchMedia !== 'function') {
      return false;
    }
    return window.matchMedia('(prefers-reduced-motion: reduce)').matches;
  }

  function formatFrenchInt(value) {
    var num = Math.round(Number(value) || 0);
    return String(num).replace(/\B(?=(\d{3})+(?!\d))/g, ' ');
  }

  function isSafeHttpsUrl(url) {
    return typeof url === 'string' && /^https:\/\/[^\s]+$/i.test(url.trim());
  }

  // ---------------------------------------------------------------------------
  // 1. Navigation & Mobile Drawer + Smooth Scroll
  // ---------------------------------------------------------------------------
  function initNavigation() {
    var toggle = document.getElementById('nav-toggle');
    var menu = document.getElementById('nav-menu');

    function setMenuOpen(open) {
      if (!toggle || !menu) {
        return;
      }
      menu.classList.toggle('is-open', open);
      toggle.setAttribute('aria-expanded', open ? 'true' : 'false');
      toggle.setAttribute('aria-label', open ? 'Fermer le menu' : 'Ouvrir le menu');
    }

    if (toggle && menu) {
      toggle.addEventListener('click', function () {
        var isOpen = menu.classList.contains('is-open');
        setMenuOpen(!isOpen);
      });

      menu.addEventListener('click', function (e) {
        if (e.target && e.target.closest('a')) {
          setMenuOpen(false);
        }
      });

      document.addEventListener('keydown', function (e) {
        if (e.key === 'Escape' && menu.classList.contains('is-open')) {
          setMenuOpen(false);
          toggle.focus();
        }
      });

      document.addEventListener('click', function (e) {
        if (!menu.classList.contains('is-open')) {
          return;
        }
        if (!menu.contains(e.target) && !toggle.contains(e.target)) {
          setMenuOpen(false);
        }
      });
    }

    function updateHashInUrl(hash) {
      if (typeof window === 'undefined' || !window.history) {
        return;
      }
      var protocol = window.location ? window.location.protocol : '';
      var nextUrl = hash;
      if (protocol === 'http:' || protocol === 'https:') {
        var cleanPath = stripIndexHtmlPath(window.location.pathname || '/');
        nextUrl = cleanPath + (window.location.search || '') + hash;
      }
      try {
        if (window.location && window.location.hash === hash) {
          if (typeof window.history.replaceState === 'function') {
            var currentState = window.history.state !== undefined ? window.history.state : null;
            window.history.replaceState(currentState, '', nextUrl);
          }
        } else if (typeof window.history.pushState === 'function') {
          window.history.pushState(null, '', nextUrl);
        }
      } catch (_) {
        // Ignore history restrictions (e.g. file:// or sandboxed origin)
      }
    }

    // Keep URL clean across browser back/forward and hash changes
    window.addEventListener('popstate', normalizeCleanUrl);
    window.addEventListener('hashchange', normalizeCleanUrl);

    // Smooth scroll for internal hash links
    var anchorLinks = document.querySelectorAll('a[href^="#"]');
    for (var i = 0; i < anchorLinks.length; i++) {
      anchorLinks[i].addEventListener('click', function (e) {
        var href = this.getAttribute('href');
        if (!href || href.length <= 1) {
          return;
        }
        var targetId = href.slice(1);
        var target = document.getElementById(targetId);
        if (!target) {
          return;
        }
        e.preventDefault();
        if (toggle && menu && menu.classList.contains('is-open')) {
          setMenuOpen(false);
        }
        target.scrollIntoView({
          behavior: prefersReducedMotion() ? 'auto' : 'smooth',
          block: 'start'
        });
        updateHashInUrl(href);
      });
    }
  }

  // ---------------------------------------------------------------------------
  // 2. Signature Hero Calm Grid (#hero-flow-canvas)
  // ---------------------------------------------------------------------------
  function initHeroCalmGrid() {
    var hero = document.getElementById('hero');
    var bgLayer = document.getElementById('hero-grid-bg');
    var canvas = document.getElementById('hero-flow-canvas');
    var statusLabel = document.getElementById('hero-flow-status');

    if (!hero || !bgLayer || !canvas) {
      return;
    }

    var ctx = canvas.getContext('2d');
    if (!ctx) {
      return;
    }

    var width = 0;
    var height = 0;
    var dpr = 1;
    var targetSpeed = 1.0;
    var currentSpeed = 1.0;
    var rafId = null;
    var lastTimestamp = 0;
    var isHeroVisible = true;
    var segments = [];
    var colSpacing = 72;

    function buildSegments() {
      segments = [];
      if (width <= 0 || height <= 0) {
        return;
      }
      var cols = Math.max(4, Math.ceil(width / colSpacing));
      for (var c = 0; c < cols; c++) {
        var x = c * colSpacing + colSpacing * 0.5;
        var trackCount = 2 + (c % 2);
        for (var s = 0; s < trackCount; s++) {
          var segLen = 44 + ((c * 29 + s * 53) % 76);
          var speed = 28 + ((c * 19 + s * 37) % 34);
          var alpha = 0.08 + ((c + s) % 3) * 0.04;
          var y = ((c * 97 + s * 173) % (height + segLen * 2)) - segLen;
          segments.push({
            x: x,
            y: y,
            len: segLen,
            speed: speed,
            alpha: alpha,
            hasNode: (c + s) % 2 === 0
          });
        }
      }
    }

    function resizeCanvas() {
      var rect = bgLayer.getBoundingClientRect();
      width = Math.max(1, Math.floor(rect.width));
      height = Math.max(1, Math.floor(rect.height));
      dpr = Math.min(window.devicePixelRatio || 1, 2);
      canvas.width = Math.floor(width * dpr);
      canvas.height = Math.floor(height * dpr);
      canvas.style.width = width + 'px';
      canvas.style.height = height + 'px';
      buildSegments();
      drawFrame(0);
    }

    function drawFrame(dt) {
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
      ctx.clearRect(0, 0, width, height);

      // Architectural background grid lines
      ctx.lineWidth = 1;
      ctx.strokeStyle = 'rgba(0, 0, 0, 0.045)';
      ctx.beginPath();
      for (var gx = colSpacing * 0.5; gx < width; gx += colSpacing) {
        var px = Math.round(gx) + 0.5;
        ctx.moveTo(px, 0);
        ctx.lineTo(px, height);
      }
      for (var gy = colSpacing * 0.5; gy < height; gy += colSpacing) {
        var py = Math.round(gy) + 0.5;
        ctx.moveTo(0, py);
        ctx.lineTo(width, py);
      }
      ctx.stroke();

      // Subtle cross ticks at grid intersections
      ctx.strokeStyle = 'rgba(0, 0, 0, 0.09)';
      ctx.beginPath();
      for (var ix = colSpacing * 0.5; ix < width; ix += colSpacing) {
        for (var iy = colSpacing * 0.5; iy < height; iy += colSpacing) {
          var cx = Math.round(ix) + 0.5;
          var cy = Math.round(iy) + 0.5;
          ctx.moveTo(cx - 2.5, cy);
          ctx.lineTo(cx + 2.5, cy);
          ctx.moveTo(cx, cy - 2.5);
          ctx.lineTo(cx, cy + 2.5);
        }
      }
      ctx.stroke();

      // If reduced motion is enabled, keep static architectural grid only
      if (prefersReducedMotion()) {
        return;
      }

      // Vertical scroll stream segments
      var flowFactor = currentSpeed;
      for (var i = 0; i < segments.length; i++) {
        var seg = segments[i];
        if (dt > 0 && flowFactor > 0.0001) {
          seg.y -= seg.speed * flowFactor * dt;
          if (seg.y + seg.len < -16) {
            seg.y = height + 16;
          }
        }

        var sx = Math.round(seg.x) + 0.5;
        var sy = Math.round(seg.y);
        var segAlpha = seg.alpha * (0.35 + 0.65 * flowFactor);

        ctx.strokeStyle = 'rgba(0, 0, 0, ' + segAlpha.toFixed(3) + ')';
        ctx.lineWidth = 1.5;
        ctx.beginPath();
        ctx.moveTo(sx, sy);
        ctx.lineTo(sx, sy + seg.len);
        ctx.stroke();

        // Architectural marker tick / frozen anchor bar when decelerating to calm
        if (seg.hasNode) {
          var tickAlpha = segAlpha * 1.45;
          ctx.fillStyle = 'rgba(0, 0, 0, ' + Math.min(0.28, tickAlpha).toFixed(3) + ')';
          ctx.fillRect(sx - 2, sy, 4, 2);
        }
      }
    }

    function stopLoop() {
      if (rafId !== null) {
        window.cancelAnimationFrame(rafId);
        rafId = null;
      }
    }

    function tick(timestamp) {
      rafId = null;
      if (document.hidden || !isHeroVisible || prefersReducedMotion()) {
        lastTimestamp = 0;
        return;
      }

      if (!lastTimestamp) {
        lastTimestamp = timestamp;
      }
      var dt = Math.min(0.05, Math.max(0, (timestamp - lastTimestamp) / 1000));
      lastTimestamp = timestamp;

      // Exponential damping toward targetSpeed for smooth freeze
      var damping = 1 - Math.exp(-5.5 * dt);
      currentSpeed += (targetSpeed - currentSpeed) * damping;
      if (Math.abs(targetSpeed - currentSpeed) < 0.002) {
        currentSpeed = targetSpeed;
      }

      drawFrame(dt);

      // Keep running while moving or still decelerating toward 0
      if (currentSpeed > 0.0001 || targetSpeed > 0.0001) {
        rafId = window.requestAnimationFrame(tick);
      } else {
        lastTimestamp = 0;
      }
    }

    function ensureLoop() {
      if (prefersReducedMotion() || document.hidden || !isHeroVisible) {
        return;
      }
      if (rafId === null && (currentSpeed > 0.0001 || targetSpeed > 0.0001)) {
        lastTimestamp = 0;
        rafId = window.requestAnimationFrame(tick);
      }
    }

    function setCalmState(isCalm) {
      targetSpeed = isCalm ? 0.0 : 1.0;
      hero.dataset.calmState = isCalm ? 'calm' : 'flow';
      if (statusLabel) {
        statusLabel.textContent = isCalm
          ? 'Flux figé - calme actif'
          : 'Flux actif - activez un bloqueur';
      }
      if (prefersReducedMotion()) {
        drawFrame(0);
      } else {
        ensureLoop();
      }
    }

    window.addEventListener('shortblocker:demo-interact', function (e) {
      var detail = e && e.detail ? e.detail : null;
      if (!detail || detail.source === 'init') {
        return;
      }
      var isCalm = typeof detail.calm === 'boolean'
        ? detail.calm
        : Boolean(detail.activeCount > 0);
      setCalmState(isCalm);
    });

    document.addEventListener('visibilitychange', function () {
      if (document.hidden) {
        stopLoop();
      } else {
        ensureLoop();
      }
    });

    if (typeof IntersectionObserver !== 'undefined') {
      var heroObserver = new IntersectionObserver(function (entries) {
        for (var i = 0; i < entries.length; i++) {
          isHeroVisible = entries[i].isIntersecting;
          if (isHeroVisible) {
            ensureLoop();
          } else {
            stopLoop();
          }
        }
      }, { threshold: 0.01 });
      heroObserver.observe(hero);
    }

    if (typeof ResizeObserver !== 'undefined') {
      var resizeObserver = new ResizeObserver(function () {
        resizeCanvas();
      });
      resizeObserver.observe(bgLayer);
    } else {
      window.addEventListener('resize', resizeCanvas);
    }

    resizeCanvas();
    ensureLoop();
  }

  // ---------------------------------------------------------------------------
  // 3. Scroll Reveal & Animated Counters
  // ---------------------------------------------------------------------------
  function animateCounter(el, target, suffix) {
    if (!el) {
      return;
    }
    var safeSuffix = suffix || '';
    if (prefersReducedMotion() || target === 0 || Number.isNaN(target)) {
      el.textContent = formatFrenchInt(target) + safeSuffix;
      return;
    }

    var duration = 850;
    var startTime = null;

    function step(now) {
      if (startTime === null) {
        startTime = now;
      }
      var progress = Math.min(1, (now - startTime) / duration);
      var eased = 1 - Math.pow(1 - progress, 3);
      var current = Math.round(target * eased);
      el.textContent = formatFrenchInt(current) + safeSuffix;
      if (progress < 1) {
        window.requestAnimationFrame(step);
      } else {
        el.textContent = formatFrenchInt(target) + safeSuffix;
      }
    }

    window.requestAnimationFrame(step);
  }

  function initRevealAndCounters() {
    var revealEls = document.querySelectorAll('[data-reveal]');
    var counterEls = document.querySelectorAll('[data-counter-target]');
    var reduced = prefersReducedMotion();

    if (reduced || typeof IntersectionObserver === 'undefined') {
      for (var i = 0; i < revealEls.length; i++) {
        revealEls[i].classList.add('is-visible');
      }
      for (var j = 0; j < counterEls.length; j++) {
        var targetVal = parseFloat(counterEls[j].getAttribute('data-counter-target'));
        var suffixVal = counterEls[j].getAttribute('data-counter-suffix') || '';
        if (!Number.isNaN(targetVal)) {
          counterEls[j].textContent = formatFrenchInt(targetVal) + suffixVal;
        }
      }
      return;
    }

    var revealObserver = new IntersectionObserver(function (entries, observer) {
      for (var i = 0; i < entries.length; i++) {
        if (!entries[i].isIntersecting) {
          continue;
        }
        var el = entries[i].target;
        var delay = parseInt(el.getAttribute('data-reveal-delay') || '0', 10);
        if (delay > 0) {
          el.style.transitionDelay = delay + 'ms';
        }
        el.classList.add('is-visible');
        observer.unobserve(el);
      }
    }, { threshold: 0.12, rootMargin: '0px 0px -24px 0px' });

    for (var r = 0; r < revealEls.length; r++) {
      revealObserver.observe(revealEls[r]);
    }

    var counterObserver = new IntersectionObserver(function (entries, observer) {
      for (var i = 0; i < entries.length; i++) {
        if (!entries[i].isIntersecting) {
          continue;
        }
        var el = entries[i].target;
        var target = parseFloat(el.getAttribute('data-counter-target'));
        var suffix = el.getAttribute('data-counter-suffix') || '';
        if (!Number.isNaN(target)) {
          animateCounter(el, target, suffix);
        }
        observer.unobserve(el);
      }
    }, { threshold: 0.3 });

    for (var c = 0; c < counterEls.length; c++) {
      counterObserver.observe(counterEls[c]);
    }
  }

  // ---------------------------------------------------------------------------
  // 4. FAQ Accordions (<details>/<summary> with optional exclusive toggle)
  // ---------------------------------------------------------------------------
  function initFaqAccordions() {
    var detailsItems = document.querySelectorAll('details.faq-item');
    if (detailsItems.length) {
      for (var d = 0; d < detailsItems.length; d++) {
        detailsItems[d].addEventListener('toggle', function () {
          if (!this.open) {
            return;
          }
          for (var k = 0; k < detailsItems.length; k++) {
            if (detailsItems[k] !== this && detailsItems[k].open) {
              detailsItems[k].open = false;
            }
          }
        });
      }
      return;
    }

    var triggers = document.querySelectorAll('.faq-trigger');
    if (!triggers.length) {
      return;
    }

    for (var i = 0; i < triggers.length; i++) {
      triggers[i].addEventListener('click', function () {
        var currentTrigger = this;
        var item = currentTrigger.closest('.faq-item');
        if (!item) {
          return;
        }
        var isExpanded = currentTrigger.getAttribute('aria-expanded') === 'true';
        var nextState = !isExpanded;

        if (nextState) {
          for (var j = 0; j < triggers.length; j++) {
            var otherTrigger = triggers[j];
            if (otherTrigger !== currentTrigger) {
              otherTrigger.setAttribute('aria-expanded', 'false');
              var otherItem = otherTrigger.closest('.faq-item');
              if (otherItem) {
                otherItem.classList.remove('is-open');
              }
            }
          }
        }

        currentTrigger.setAttribute('aria-expanded', nextState ? 'true' : 'false');
        item.classList.toggle('is-open', nextState);
      });
    }
  }

  // ---------------------------------------------------------------------------
  // 5. Live GitHub Releases API Integration
  // ---------------------------------------------------------------------------
  function readReleaseCache() {
    try {
      var raw = window.sessionStorage.getItem(RELEASE_CACHE_KEY);
      if (!raw) {
        return null;
      }
      var parsed = JSON.parse(raw);
      if (!parsed || typeof parsed.timestamp !== 'number' || !parsed.data) {
        return null;
      }
      if (Date.now() - parsed.timestamp > RELEASE_CACHE_TTL_MS) {
        return null;
      }
      return parsed.data;
    } catch (_) {
      return null;
    }
  }

  function writeReleaseCache(data) {
    try {
      window.sessionStorage.setItem(
        RELEASE_CACHE_KEY,
        JSON.stringify({ timestamp: Date.now(), data: data })
      );
    } catch (_) {
      // Ignore storage quota / privacy mode errors
    }
  }

  function getApkAssets(release) {
    var assets = release && Array.isArray(release.assets) ? release.assets : [];
    return assets.filter(function (asset) {
      return (
        asset &&
        typeof asset.name === 'string' &&
        /\.apk$/i.test(asset.name.trim())
      );
    });
  }

  function countReleaseApkDownloads(release) {
    if (!release || typeof release !== 'object' || release.draft) {
      return 0;
    }
    var apkAssets = getApkAssets(release);
    var total = 0;
    for (var i = 0; i < apkAssets.length; i++) {
      var count = Number(apkAssets[i].download_count);
      if (count > 0 && isFinite(count)) {
        total += Math.floor(count);
      }
    }
    return total;
  }

  function extractSemanticVersion(release) {
    if (!release || typeof release !== 'object') {
      return '';
    }
    var candidates = [
      String(release.tag_name || '').trim(),
      String(release.name || '').trim(),
      String(release.body || '').trim()
    ];
    for (var i = 0; i < candidates.length; i++) {
      var match = candidates[i].match(/\bv?(\d+\.\d+(?:\.\d+)?)\b/i);
      if (match && match[1]) {
        return 'v' + match[1];
      }
    }
    return '';
  }

  function getReleaseActivityTimestamp(release) {
    if (!release || typeof release !== 'object') {
      return 0;
    }
    var best = Date.parse(release.published_at || release.created_at || '') || 0;
    var apkAssets = getApkAssets(release);
    for (var i = 0; i < apkAssets.length; i++) {
      var assetTs = Date.parse(apkAssets[i].updated_at || apkAssets[i].created_at || '') || 0;
      if (assetTs > best) {
        best = assetTs;
      }
    }
    return best;
  }

  function parseReleasePayload(release) {
    if (!release || typeof release !== 'object' || release.draft) {
      return null;
    }
    var version = extractSemanticVersion(release) || 'Dernière version';
    var apkAssets = getApkAssets(release).filter(function (asset) {
      return isSafeHttpsUrl(asset.browser_download_url);
    });
    var versionedAsset = null;
    for (var a = 0; a < apkAssets.length; a++) {
      if (/short-blocker-v.+\.apk$/i.test(apkAssets[a].name)) {
        versionedAsset = apkAssets[a];
        break;
      }
    }

    var apkUrl = versionedAsset
      ? versionedAsset.browser_download_url
      : (apkAssets.length > 0 ? apkAssets[0].browser_download_url : FALLBACK_APK_URL);
    var downloads = countReleaseApkDownloads(release);
    var htmlUrl = isSafeHttpsUrl(release.html_url) ? release.html_url : '';
    var publishedAt = typeof release.published_at === 'string' ? release.published_at : '';

    if (!version && apkAssets.length === 0 && !htmlUrl) {
      return null;
    }

    return {
      version: version,
      apkUrl: apkUrl,
      downloads: downloads,
      htmlUrl: htmlUrl,
      publishedAt: publishedAt
    };
  }

  function parseReleasesListPayload(releases) {
    if (!Array.isArray(releases) || releases.length === 0) {
      return null;
    }

    var freshestRelease = null;
    var freshestTs = -1;
    var totalDownloads = 0;

    for (var i = 0; i < releases.length; i++) {
      var rel = releases[i];
      if (!rel || typeof rel !== 'object' || rel.draft) {
        continue;
      }
      totalDownloads += countReleaseApkDownloads(rel);
      if (rel.prerelease) {
        continue;
      }
      var ts = getReleaseActivityTimestamp(rel);
      if (!freshestRelease || ts > freshestTs) {
        freshestRelease = rel;
        freshestTs = ts;
      }
    }

    var chosenRelease = freshestRelease || releases[0];
    var info = parseReleasePayload(chosenRelease);
    if (!info) {
      return null;
    }

    info.apkUrl = FALLBACK_APK_URL;
    info.downloads = totalDownloads;
    return info;
  }

  function applyReleaseInfo(info) {
    if (!info) {
      return;
    }

    if (isSafeHttpsUrl(info.apkUrl)) {
      var apkLinks = document.querySelectorAll('[data-apk-download]');
      for (var i = 0; i < apkLinks.length; i++) {
        apkLinks[i].setAttribute('href', info.apkUrl);
      }
    }

    if (info.version) {
      var versionChips = document.querySelectorAll('[data-release-version]');
      for (var v = 0; v < versionChips.length; v++) {
        versionChips[v].textContent = info.version;
      }
    }

    var downloadChips = document.querySelectorAll('[data-release-downloads]');
    var totalDownloads = Number(info.downloads) || 0;
    if (totalDownloads >= MIN_DISPLAY_DOWNLOADS) {
      var label = ' téléchargements';
      for (var d = 0; d < downloadChips.length; d++) {
        downloadChips[d].hidden = false;
        animateCounter(downloadChips[d], totalDownloads, label);
      }
    } else {
      for (var h = 0; h < downloadChips.length; h++) {
        downloadChips[h].hidden = true;
      }
    }

    if (isSafeHttpsUrl(info.htmlUrl)) {
      var releaseLinks = document.querySelectorAll('[data-release-page]');
      for (var r = 0; r < releaseLinks.length; r++) {
        releaseLinks[r].setAttribute('href', info.htmlUrl);
      }
    }
  }

  function fetchJsonWithTimeout(url) {
    var controller = typeof AbortController !== 'undefined' ? new AbortController() : null;
    var timeoutId = controller
      ? window.setTimeout(function () {
          controller.abort();
        }, FETCH_TIMEOUT_MS)
      : null;

    var fetchOpts = {
      method: 'GET',
      headers: { Accept: 'application/vnd.github+json' }
    };
    if (controller) {
      fetchOpts.signal = controller.signal;
    }

    function clearTimer() {
      if (timeoutId !== null) {
        window.clearTimeout(timeoutId);
        timeoutId = null;
      }
    }

    return window
      .fetch(url, fetchOpts)
      .then(function (response) {
        if (!response.ok) {
          throw new Error('GitHub API status ' + response.status);
        }
        return response.json();
      })
      .then(
        function (data) {
          clearTimer();
          return data;
        },
        function (err) {
          clearTimer();
          throw err;
        }
      );
  }

  function initGithubRelease() {
    var cached = readReleaseCache();
    if (cached) {
      applyReleaseInfo(cached);
      return;
    }

    if (typeof window.fetch !== 'function') {
      return;
    }

    fetchJsonWithTimeout(GITHUB_RELEASE_LATEST_API)
      .then(function (payload) {
        var info = parseReleasePayload(payload);
        if (!info) {
          throw new Error('Unusable latest release payload');
        }
        if (!info.apkUrl) {
          info.apkUrl = FALLBACK_APK_URL;
        }
        return info;
      })
      .catch(function () {
        return fetchJsonWithTimeout(GITHUB_RELEASES_LIST_API).then(function (payload) {
          return parseReleasesListPayload(payload);
        });
      })
      .then(function (info) {
        if (info) {
          writeReleaseCache(info);
          applyReleaseInfo(info);
        }
      })
      .catch(function () {
        // Keep static fallback URL and release metadata silently
      });
  }

  // ---------------------------------------------------------------------------
  // Boot
  // ---------------------------------------------------------------------------
  function init() {
    initNavigation();
    initHeroCalmGrid();
    initRevealAndCounters();
    initFaqAccordions();
    initGithubRelease();
  }

  if (typeof document !== 'undefined') {
    if (document.readyState === 'loading') {
      document.addEventListener('DOMContentLoaded', init);
    } else {
      init();
    }
  }
})();
