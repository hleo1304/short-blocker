(function () {
  'use strict';

  // Progressive enhancement marker so [data-reveal] never stays hidden without JS
  if (typeof document !== 'undefined' && document.documentElement) {
    document.documentElement.classList.add('js-ready');
  }

  var GITHUB_RELEASE_API = 'https://api.github.com/repos/hleo1304/short-blocker/releases/latest';
  var FALLBACK_APK_URL = 'https://github.com/hleo1304/short-blocker/releases/latest/download/short-blocker.apk';
  var RELEASE_CACHE_KEY = 'sb_release_cache_v1';
  var RELEASE_CACHE_TTL_MS = 10 * 60 * 1000;
  var FETCH_TIMEOUT_MS = 5000;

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
  // 1. Local Pure-JS QR Code SVG Generator (ISO/IEC 18004, Byte mode, ECC M)
  // ---------------------------------------------------------------------------
  var ShortBlockerQR = (function () {
    // Version specs for Error Correction Level M (Versions 1..10)
    // [version, dataCodewords, ecPerBlock, g1Blocks, g1Data, g2Blocks, g2Data]
    var VERSION_SPECS = [
      null,
      [1, 16, 10, 1, 16, 0, 0],
      [2, 28, 16, 1, 28, 0, 0],
      [3, 44, 26, 1, 44, 0, 0],
      [4, 64, 18, 2, 32, 0, 0],
      [5, 86, 24, 2, 43, 0, 0],
      [6, 108, 16, 4, 27, 0, 0],
      [7, 124, 18, 4, 31, 0, 0],
      [8, 154, 22, 2, 38, 2, 39],
      [9, 182, 22, 3, 36, 2, 37],
      [10, 216, 26, 4, 43, 1, 44]
    ];

    var ALIGNMENT_CENTERS = [
      null,
      [],
      [6, 18],
      [6, 22],
      [6, 26],
      [6, 30],
      [6, 34],
      [6, 22, 38],
      [6, 24, 42],
      [6, 26, 46],
      [6, 28, 50]
    ];

    // GF(256) with primitive polynomial 0x11d
    var GF_EXP = new Array(512);
    var GF_LOG = new Array(256);
    (function initGaloisField() {
      var x = 1;
      for (var i = 0; i < 255; i++) {
        GF_EXP[i] = x;
        GF_LOG[x] = i;
        x <<= 1;
        if (x & 0x100) {
          x ^= 0x11d;
        }
      }
      for (var j = 255; j < 512; j++) {
        GF_EXP[j] = GF_EXP[j - 255];
      }
    })();

    function gfMul(a, b) {
      if (a === 0 || b === 0) {
        return 0;
      }
      return GF_EXP[GF_LOG[a] + GF_LOG[b]];
    }

    function rsGeneratorPoly(ecCount) {
      var poly = [1];
      for (var i = 0; i < ecCount; i++) {
        var factor = [1, GF_EXP[i]];
        var next = new Array(poly.length + 1);
        for (var k = 0; k < next.length; k++) {
          next[k] = 0;
        }
        for (var a = 0; a < poly.length; a++) {
          for (var b = 0; b < factor.length; b++) {
            next[a + b] ^= gfMul(poly[a], factor[b]);
          }
        }
        poly = next;
      }
      return poly;
    }

    function rsComputeECC(data, ecCount) {
      var gen = rsGeneratorPoly(ecCount);
      var msg = new Array(data.length + ecCount);
      for (var i = 0; i < data.length; i++) {
        msg[i] = data[i];
      }
      for (var j = data.length; j < msg.length; j++) {
        msg[j] = 0;
      }
      for (var k = 0; k < data.length; k++) {
        var coef = msg[k];
        if (coef !== 0) {
          for (var g = 1; g < gen.length; g++) {
            msg[k + g] ^= gfMul(gen[g], coef);
          }
        }
      }
      return msg.slice(data.length);
    }

    function encodeUtf8Bytes(text) {
      if (typeof TextEncoder !== 'undefined') {
        return Array.from(new TextEncoder().encode(text));
      }
      var encoded = unescape(encodeURIComponent(text));
      var bytes = new Array(encoded.length);
      for (var i = 0; i < encoded.length; i++) {
        bytes[i] = encoded.charCodeAt(i) & 0xff;
      }
      return bytes;
    }

    function selectVersion(byteLen) {
      for (var v = 1; v < VERSION_SPECS.length; v++) {
        var dataCW = VERSION_SPECS[v][1];
        var countBits = v <= 9 ? 8 : 16;
        var neededBits = 4 + countBits + byteLen * 8;
        if (neededBits <= dataCW * 8) {
          return v;
        }
      }
      throw new Error('QR payload exceeds supported version 10 capacity');
    }

    function buildCodewords(bytes, version) {
      var spec = VERSION_SPECS[version];
      var dataCW = spec[1];
      var ecPerBlock = spec[2];
      var g1Blocks = spec[3];
      var g1Data = spec[4];
      var g2Blocks = spec[5];
      var g2Data = spec[6];

      var bits = [];
      function pushBits(val, len) {
        for (var i = len - 1; i >= 0; i--) {
          bits.push((val >> i) & 1);
        }
      }

      // Byte mode indicator (0100)
      pushBits(4, 4);
      // Character count indicator
      pushBits(bytes.length, version <= 9 ? 8 : 16);
      // Payload bytes
      for (var i = 0; i < bytes.length; i++) {
        pushBits(bytes[i], 8);
      }
      // Terminator (up to 4 zero bits)
      var totalDataBits = dataCW * 8;
      var termLen = Math.min(4, totalDataBits - bits.length);
      pushBits(0, termLen);
      // Pad to byte boundary
      while (bits.length % 8 !== 0) {
        bits.push(0);
      }
      // Pad codewords alternating 0xEC and 0x11
      var padBytes = [0xec, 0x11];
      var padIdx = 0;
      while (bits.length < totalDataBits) {
        pushBits(padBytes[padIdx % 2], 8);
        padIdx++;
      }

      var dataBytes = new Array(dataCW);
      for (var c = 0; c < dataCW; c++) {
        var bVal = 0;
        for (var bit = 0; bit < 8; bit++) {
          bVal = (bVal << 1) | bits[c * 8 + bit];
        }
        dataBytes[c] = bVal;
      }

      // Split into RS blocks
      var dataBlocks = [];
      var ecBlocks = [];
      var offset = 0;
      var totalBlocks = g1Blocks + g2Blocks;
      for (var b = 0; b < totalBlocks; b++) {
        var len = b < g1Blocks ? g1Data : g2Data;
        var block = dataBytes.slice(offset, offset + len);
        offset += len;
        dataBlocks.push(block);
        ecBlocks.push(rsComputeECC(block, ecPerBlock));
      }

      // Interleave data codewords
      var result = [];
      var maxDataLen = Math.max(g1Data, g2Data);
      for (var d = 0; d < maxDataLen; d++) {
        for (var blk = 0; blk < dataBlocks.length; blk++) {
          if (d < dataBlocks[blk].length) {
            result.push(dataBlocks[blk][d]);
          }
        }
      }
      // Interleave EC codewords
      for (var e = 0; e < ecPerBlock; e++) {
        for (var blk2 = 0; blk2 < ecBlocks.length; blk2++) {
          result.push(ecBlocks[blk2][e]);
        }
      }
      return result;
    }

    function createMatrix(size) {
      var m = new Array(size);
      for (var r = 0; r < size; r++) {
        m[r] = new Array(size);
        for (var c = 0; c < size; c++) {
          m[r][c] = 0;
        }
      }
      return m;
    }

    function setFunctionModule(modules, isFn, r, c, dark) {
      modules[r][c] = dark ? 1 : 0;
      isFn[r][c] = 1;
    }

    function drawFinderAndSeparator(modules, isFn, size, topR, leftC) {
      for (var dr = -1; dr <= 7; dr++) {
        for (var dc = -1; dc <= 7; dc++) {
          var r = topR + dr;
          var c = leftC + dc;
          if (r < 0 || r >= size || c < 0 || c >= size) {
            continue;
          }
          var inFinder = dr >= 0 && dr <= 6 && dc >= 0 && dc <= 6;
          var isDark = false;
          if (inFinder) {
            var dist = Math.max(Math.abs(dr - 3), Math.abs(dc - 3));
            isDark = dist !== 2;
          }
          setFunctionModule(modules, isFn, r, c, isDark);
        }
      }
    }

    function drawAlignmentPattern(modules, isFn, centerR, centerC) {
      for (var dr = -2; dr <= 2; dr++) {
        for (var dc = -2; dc <= 2; dc++) {
          var dist = Math.max(Math.abs(dr), Math.abs(dc));
          setFunctionModule(modules, isFn, centerR + dr, centerC + dc, dist !== 1);
        }
      }
    }

    function computeFormatBits(maskId) {
      // ECC Level M = 00 (2 bits)
      var data = maskId & 0x7;
      var rem = data << 10;
      for (var i = 14; i >= 10; i--) {
        if ((rem >> i) & 1) {
          rem ^= 0x537 << (i - 10);
        }
      }
      return ((data << 10) | rem) ^ 0x5412;
    }

    function computeVersionBits(version) {
      var rem = version << 12;
      for (var i = 17; i >= 12; i--) {
        if ((rem >> i) & 1) {
          rem ^= 0x1f25 << (i - 12);
        }
      }
      return (version << 12) | rem;
    }

    function drawFormatInfo(modules, isFn, size, maskId) {
      var fmt = computeFormatBits(maskId);
      for (var i = 0; i <= 14; i++) {
        var bit = (fmt >> i) & 1;
        // First copy: top-left vertical then horizontal
        if (i < 6) {
          setFunctionModule(modules, isFn, i, 8, bit);
        } else if (i === 6) {
          setFunctionModule(modules, isFn, 7, 8, bit);
        } else if (i === 7) {
          setFunctionModule(modules, isFn, 8, 8, bit);
        } else if (i === 8) {
          setFunctionModule(modules, isFn, 8, 7, bit);
        } else {
          setFunctionModule(modules, isFn, 8, 14 - i, bit);
        }

        // Second copy: top-right horizontal then bottom-left vertical
        if (i < 8) {
          setFunctionModule(modules, isFn, 8, size - 1 - i, bit);
        } else {
          setFunctionModule(modules, isFn, size - 15 + i, 8, bit);
        }
      }
    }

    function drawVersionInfo(modules, isFn, size, version) {
      if (version < 7) {
        return;
      }
      var vBits = computeVersionBits(version);
      for (var i = 0; i < 18; i++) {
        var bit = (vBits >> i) & 1;
        var a = Math.floor(i / 3);
        var b = size - 11 + (i % 3);
        setFunctionModule(modules, isFn, a, b, bit);
        setFunctionModule(modules, isFn, b, a, bit);
      }
    }

    function setupFunctionPatterns(modules, isFn, size, version) {
      // Finders + separators
      drawFinderAndSeparator(modules, isFn, size, 0, 0);
      drawFinderAndSeparator(modules, isFn, size, 0, size - 7);
      drawFinderAndSeparator(modules, isFn, size, size - 7, 0);

      // Timing patterns
      for (var i = 8; i <= size - 9; i++) {
        var dark = i % 2 === 0;
        if (!isFn[6][i]) {
          setFunctionModule(modules, isFn, 6, i, dark);
        }
        if (!isFn[i][6]) {
          setFunctionModule(modules, isFn, i, 6, dark);
        }
      }

      // Alignment patterns
      var centers = ALIGNMENT_CENTERS[version];
      for (var rIdx = 0; rIdx < centers.length; rIdx++) {
        for (var cIdx = 0; cIdx < centers.length; cIdx++) {
          var ar = centers[rIdx];
          var ac = centers[cIdx];
          if (!isFn[ar][ac]) {
            drawAlignmentPattern(modules, isFn, ar, ac);
          }
        }
      }

      // Dark module
      setFunctionModule(modules, isFn, size - 8, 8, true);

      // Reserve format & version cells
      drawFormatInfo(modules, isFn, size, 0);
      drawVersionInfo(modules, isFn, size, version);
    }

    function placeCodewords(modules, isFn, size, codewords) {
      var bitIndex = 0;
      var totalBits = codewords.length * 8;
      var upward = true;

      for (var right = size - 1; right >= 1; right -= 2) {
        if (right === 6) {
          right = 5;
        }
        for (var step = 0; step < size; step++) {
          var r = upward ? size - 1 - step : step;
          for (var offset = 0; offset < 2; offset++) {
            var c = right - offset;
            if (!isFn[r][c]) {
              var bit = 0;
              if (bitIndex < totalBits) {
                var byteIdx = bitIndex >> 3;
                var bitPos = 7 - (bitIndex & 7);
                bit = (codewords[byteIdx] >> bitPos) & 1;
              }
              modules[r][c] = bit;
              bitIndex++;
            }
          }
        }
        upward = !upward;
      }
    }

    function maskPredicate(maskId, r, c) {
      switch (maskId) {
        case 0:
          return (r + c) % 2 === 0;
        case 1:
          return r % 2 === 0;
        case 2:
          return c % 3 === 0;
        case 3:
          return (r + c) % 3 === 0;
        case 4:
          return (Math.floor(r / 2) + Math.floor(c / 3)) % 2 === 0;
        case 5:
          return ((r * c) % 2) + ((r * c) % 3) === 0;
        case 6:
          return (((r * c) % 2) + ((r * c) % 3)) % 2 === 0;
        case 7:
          return (((r + c) % 2) + ((r * c) % 3)) % 2 === 0;
        default:
          return false;
      }
    }

    function applyMask(modules, isFn, size, maskId) {
      for (var r = 0; r < size; r++) {
        for (var c = 0; c < size; c++) {
          if (!isFn[r][c] && maskPredicate(maskId, r, c)) {
            modules[r][c] ^= 1;
          }
        }
      }
    }

    function evaluatePenalty(modules, size) {
      var penalty = 0;
      var darkCount = 0;

      // N1 + N3 on rows and columns
      for (var r = 0; r < size; r++) {
        var rowRunColor = modules[r][0];
        var rowRunLen = 1;
        var colRunColor = modules[0][r];
        var colRunLen = 1;

        for (var c = 0; c < size; c++) {
          if (modules[r][c] === 1) {
            darkCount++;
          }
          if (c > 0) {
            if (modules[r][c] === rowRunColor) {
              rowRunLen++;
            } else {
              if (rowRunLen >= 5) {
                penalty += 3 + (rowRunLen - 5);
              }
              rowRunColor = modules[r][c];
              rowRunLen = 1;
            }

            if (modules[c][r] === colRunColor) {
              colRunLen++;
            } else {
              if (colRunLen >= 5) {
                penalty += 3 + (colRunLen - 5);
              }
              colRunColor = modules[c][r];
              colRunLen = 1;
            }
          }

          // N3 finder-like patterns in row and column (length 11)
          if (c <= size - 11) {
            var rowMatchA =
              modules[r][c] === 1 &&
              modules[r][c + 1] === 0 &&
              modules[r][c + 2] === 1 &&
              modules[r][c + 3] === 1 &&
              modules[r][c + 4] === 1 &&
              modules[r][c + 5] === 0 &&
              modules[r][c + 6] === 1 &&
              modules[r][c + 7] === 0 &&
              modules[r][c + 8] === 0 &&
              modules[r][c + 9] === 0 &&
              modules[r][c + 10] === 0;
            var rowMatchB =
              modules[r][c] === 0 &&
              modules[r][c + 1] === 0 &&
              modules[r][c + 2] === 0 &&
              modules[r][c + 3] === 0 &&
              modules[r][c + 4] === 1 &&
              modules[r][c + 5] === 0 &&
              modules[r][c + 6] === 1 &&
              modules[r][c + 7] === 1 &&
              modules[r][c + 8] === 1 &&
              modules[r][c + 9] === 0 &&
              modules[r][c + 10] === 1;
            if (rowMatchA || rowMatchB) {
              penalty += 40;
            }

            var colMatchA =
              modules[c][r] === 1 &&
              modules[c + 1][r] === 0 &&
              modules[c + 2][r] === 1 &&
              modules[c + 3][r] === 1 &&
              modules[c + 4][r] === 1 &&
              modules[c + 5][r] === 0 &&
              modules[c + 6][r] === 1 &&
              modules[c + 7][r] === 0 &&
              modules[c + 8][r] === 0 &&
              modules[c + 9][r] === 0 &&
              modules[c + 10][r] === 0;
            var colMatchB =
              modules[c][r] === 0 &&
              modules[c + 1][r] === 0 &&
              modules[c + 2][r] === 0 &&
              modules[c + 3][r] === 0 &&
              modules[c + 4][r] === 1 &&
              modules[c + 5][r] === 0 &&
              modules[c + 6][r] === 1 &&
              modules[c + 7][r] === 1 &&
              modules[c + 8][r] === 1 &&
              modules[c + 9][r] === 0 &&
              modules[c + 10][r] === 1;
            if (colMatchA || colMatchB) {
              penalty += 40;
            }
          }
        }
        if (rowRunLen >= 5) {
          penalty += 3 + (rowRunLen - 5);
        }
        if (colRunLen >= 5) {
          penalty += 3 + (colRunLen - 5);
        }
      }

      // N2: 2x2 blocks of same color
      for (var r2 = 0; r2 < size - 1; r2++) {
        for (var c2 = 0; c2 < size - 1; c2++) {
          var v = modules[r2][c2];
          if (modules[r2][c2 + 1] === v && modules[r2 + 1][c2] === v && modules[r2 + 1][c2 + 1] === v) {
            penalty += 3;
          }
        }
      }

      // N4: dark module ratio deviation from 50%
      var totalModules = size * size;
      var k = Math.floor(Math.abs(darkCount * 100 / totalModules - 50) / 5);
      penalty += k * 10;

      return penalty;
    }

    function generateMatrix(text) {
      var bytes = encodeUtf8Bytes(String(text || ''));
      var version = selectVersion(bytes.length);
      var size = 17 + 4 * version;
      var codewords = buildCodewords(bytes, version);

      var modules = createMatrix(size);
      var isFn = createMatrix(size);
      setupFunctionPatterns(modules, isFn, size, version);
      placeCodewords(modules, isFn, size, codewords);

      var bestMask = 0;
      var bestPenalty = Infinity;
      for (var mask = 0; mask < 8; mask++) {
        applyMask(modules, isFn, size, mask);
        drawFormatInfo(modules, isFn, size, mask);
        var score = evaluatePenalty(modules, size);
        if (score < bestPenalty) {
          bestPenalty = score;
          bestMask = mask;
        }
        applyMask(modules, isFn, size, mask);
      }

      applyMask(modules, isFn, size, bestMask);
      drawFormatInfo(modules, isFn, size, bestMask);

      return {
        version: version,
        size: size,
        mask: bestMask,
        modules: modules
      };
    }

    function buildSvgMarkup(text) {
      var qr = generateMatrix(text);
      var quiet = 4;
      var total = qr.size + quiet * 2;
      var pathParts = [];

      for (var r = 0; r < qr.size; r++) {
        var c = 0;
        while (c < qr.size) {
          if (qr.modules[r][c] === 1) {
            var start = c;
            while (c < qr.size && qr.modules[r][c] === 1) {
              c++;
            }
            var runLen = c - start;
            pathParts.push('M' + (start + quiet) + ' ' + (r + quiet) + 'h' + runLen + 'v1h-' + runLen + 'z');
          } else {
            c++;
          }
        }
      }

      return (
        '<svg viewBox="0 0 ' + total + ' ' + total + '" ' +
        'shape-rendering="crispEdges" ' +
        'xmlns="http://www.w3.org/2000/svg" ' +
        'aria-hidden="true">' +
        '<rect width="' + total + '" height="' + total + '" fill="#FFFFFF"/>' +
        '<path d="' + pathParts.join('') + '" fill="#000000"/>' +
        '</svg>'
      );
    }

    function renderToElement(container, text) {
      if (!container) {
        return;
      }
      container.innerHTML = buildSvgMarkup(text);
    }

    return {
      generateMatrix: generateMatrix,
      buildSvgMarkup: buildSvgMarkup,
      renderToElement: renderToElement
    };
  })();

  if (typeof window !== 'undefined') {
    window.ShortBlockerQR = ShortBlockerQR;
  }

  // ---------------------------------------------------------------------------
  // 2. Navigation & Mobile Drawer + Smooth Scroll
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
        if (window.history && typeof window.history.pushState === 'function') {
          window.history.pushState(null, '', href);
        }
      });
    }
  }

  // ---------------------------------------------------------------------------
  // 3. Signature Hero Calm Grid (#hero-flow-canvas)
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
  // 4. Scroll Reveal & Animated Counters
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
  // 5. FAQ Accordions
  // ---------------------------------------------------------------------------
  function initFaqAccordions() {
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

        // Close other open items for clean vertical rhythm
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
  // 6. Live GitHub Releases API Integration & QR Code Binding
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

  function parseReleasePayload(release) {
    if (!release || typeof release !== 'object') {
      return null;
    }
    var rawTag = String(release.tag_name || release.name || '').trim();
    var version = rawTag ? (/^v/i.test(rawTag) ? rawTag : 'v' + rawTag) : '';
    var assets = Array.isArray(release.assets) ? release.assets : [];
    var apkAssets = assets.filter(function (asset) {
      return (
        asset &&
        typeof asset.name === 'string' &&
        /\.apk$/i.test(asset.name.trim()) &&
        isSafeHttpsUrl(asset.browser_download_url)
      );
    });

    var apkUrl = apkAssets.length > 0 ? apkAssets[0].browser_download_url : FALLBACK_APK_URL;
    var downloads = 0;
    if (apkAssets.length > 0) {
      for (var i = 0; i < apkAssets.length; i++) {
        downloads += Number(apkAssets[i].download_count) || 0;
      }
    } else if (assets.length === 1) {
      downloads = Number(assets[0].download_count) || 0;
    }

    var htmlUrl = isSafeHttpsUrl(release.html_url) ? release.html_url : '';

    return {
      version: version,
      apkUrl: apkUrl,
      downloads: downloads,
      htmlUrl: htmlUrl
    };
  }

  function applyReleaseInfo(info, currentQrState) {
    if (!info) {
      return;
    }

    if (isSafeHttpsUrl(info.apkUrl)) {
      var apkLinks = document.querySelectorAll('[data-apk-download]');
      for (var i = 0; i < apkLinks.length; i++) {
        apkLinks[i].setAttribute('href', info.apkUrl);
      }

      var qrContainer = document.getElementById('qr-code-container');
      if (qrContainer && info.apkUrl !== currentQrState.url) {
        currentQrState.url = info.apkUrl;
        qrContainer.setAttribute('data-qr-url', info.apkUrl);
        ShortBlockerQR.renderToElement(qrContainer, info.apkUrl);
      }
    }

    if (info.version) {
      var versionChips = document.querySelectorAll('[data-release-version]');
      for (var v = 0; v < versionChips.length; v++) {
        versionChips[v].textContent = info.version;
      }
    }

    if (info.downloads > 0) {
      var downloadChips = document.querySelectorAll('[data-release-downloads]');
      var label = info.downloads > 1 ? ' téléchargements' : ' téléchargement';
      for (var d = 0; d < downloadChips.length; d++) {
        downloadChips[d].hidden = false;
        animateCounter(downloadChips[d], info.downloads, label);
      }
    }

    if (isSafeHttpsUrl(info.htmlUrl)) {
      var releaseLinks = document.querySelectorAll('[data-release-page]');
      for (var r = 0; r < releaseLinks.length; r++) {
        releaseLinks[r].setAttribute('href', info.htmlUrl);
      }
    }
  }

  function initGithubReleaseAndQr() {
    var qrContainer = document.getElementById('qr-code-container');
    var initialQrUrl = FALLBACK_APK_URL;
    if (qrContainer) {
      var attrUrl = qrContainer.getAttribute('data-qr-url');
      if (isSafeHttpsUrl(attrUrl)) {
        initialQrUrl = attrUrl.trim();
      }
      ShortBlockerQR.renderToElement(qrContainer, initialQrUrl);
    }

    var currentQrState = { url: initialQrUrl };
    var cached = readReleaseCache();
    if (cached) {
      applyReleaseInfo(cached, currentQrState);
      return;
    }

    if (typeof window.fetch !== 'function') {
      return;
    }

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

    window
      .fetch(GITHUB_RELEASE_API, fetchOpts)
      .then(function (response) {
        if (!response.ok) {
          throw new Error('GitHub API status ' + response.status);
        }
        return response.json();
      })
      .then(function (payload) {
        var info = parseReleasePayload(payload);
        if (info) {
          writeReleaseCache(info);
          applyReleaseInfo(info, currentQrState);
        }
      })
      .catch(function () {
        // Keep static fallback URL and release metadata silently
      })
      .then(function () {
        if (timeoutId !== null) {
          window.clearTimeout(timeoutId);
        }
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
    initGithubReleaseAndQr();
  }

  if (typeof document !== 'undefined') {
    if (document.readyState === 'loading') {
      document.addEventListener('DOMContentLoaded', init);
    } else {
      init();
    }
  }

  if (typeof module !== 'undefined' && module.exports) {
    module.exports = { ShortBlockerQR: ShortBlockerQR };
  }
})();
