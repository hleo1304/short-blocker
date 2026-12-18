// Optionnel : collez ici une URL compatible Formspree ou Web3Forms
// (ex. "https://formspree.io/f/xxxxxxxx") pour recevoir les retours par email
// via POST JSON. Laissez vide pour utiliser GitHub Issues sans serveur.
const FEEDBACK_FORM_ENDPOINT = "";

(function () {
  'use strict';

  var GITHUB_NEW_ISSUE_URL = 'https://github.com/hleo1304/short-blocker/issues/new';
  var MAX_GITHUB_URL_LENGTH = 6000;
  var MIN_SUBMIT_DELAY_MS = 3000;
  var COOLDOWN_MS = 30000;
  var COOLDOWN_STORAGE_KEY = 'sb_feedback_last_submit';
  var POST_TIMEOUT_MS = 8000;

  var LIMITS = {
    titleMin: 5,
    titleMax: 120,
    messageMin: 15,
    messageMax: 4000,
    versionMax: 40,
    deviceMax: 80
  };

  var TYPE_META = {
    bug: { label: 'Bug', prefix: '[Bug]', ghLabel: 'bug' },
    idea: { label: 'Idée d\'amélioration', prefix: '[Idée]', ghLabel: 'enhancement' },
    other: { label: 'Autre', prefix: '[Feedback]', ghLabel: 'feedback' }
  };

  var loadedAt = Date.now();

  function hasEndpoint() {
    return typeof FEEDBACK_FORM_ENDPOINT === 'string' && /^https:\/\/[^\s]+$/i.test(FEEDBACK_FORM_ENDPOINT.trim());
  }

  function readLastSubmit() {
    try {
      var raw = window.localStorage.getItem(COOLDOWN_STORAGE_KEY);
      var parsed = Number(raw);
      return Number.isFinite(parsed) && parsed > 0 ? parsed : 0;
    } catch (_) {
      return 0;
    }
  }

  function writeLastSubmit(timestamp) {
    try {
      window.localStorage.setItem(COOLDOWN_STORAGE_KEY, String(timestamp));
    } catch (_) {
      // Ignore storage quota or private browsing errors
    }
  }

  function getSelectedType(form) {
    var checked = form.querySelector('input[name="type"]:checked');
    var value = checked ? checked.value : 'bug';
    return TYPE_META[value] ? value : 'bug';
  }

  function readFormData(form) {
    var type = getSelectedType(form);
    var titleEl = document.getElementById('feedback-title');
    var messageEl = document.getElementById('feedback-message');
    var versionEl = document.getElementById('feedback-version');
    var deviceEl = document.getElementById('feedback-device');
    var hpEl = document.getElementById('feedback-website');

    return {
      type: type,
      meta: TYPE_META[type],
      title: titleEl ? titleEl.value.trim() : '',
      message: messageEl ? messageEl.value.trim() : '',
      version: versionEl ? versionEl.value.trim() : '',
      device: deviceEl ? deviceEl.value.trim() : '',
      honeypot: hpEl ? hpEl.value.trim() : ''
    };
  }

  function validateData(data) {
    if (data.title.length < LIMITS.titleMin) {
      return 'Le titre doit contenir au moins ' + LIMITS.titleMin + ' caractères.';
    }
    if (data.title.length > LIMITS.titleMax) {
      return 'Le titre ne doit pas dépasser ' + LIMITS.titleMax + ' caractères.';
    }
    if (data.message.length < LIMITS.messageMin) {
      return 'Le message doit contenir au moins ' + LIMITS.messageMin + ' caractères.';
    }
    if (data.message.length > LIMITS.messageMax) {
      return 'Le message ne doit pas dépasser ' + LIMITS.messageMax + ' caractères.';
    }
    if (data.version.length > LIMITS.versionMax) {
      return 'La version ne doit pas dépasser ' + LIMITS.versionMax + ' caractères.';
    }
    if (data.device.length > LIMITS.deviceMax) {
      return 'Le modèle Android ne doit pas dépasser ' + LIMITS.deviceMax + ' caractères.';
    }
    return '';
  }

  function checkAntiSpam() {
    var elapsed = Date.now() - loadedAt;
    if (elapsed < MIN_SUBMIT_DELAY_MS) {
      return 'Merci de patienter quelques secondes avant d\'envoyer le formulaire.';
    }
    var last = readLastSubmit();
    var sinceLast = Date.now() - last;
    if (last > 0 && sinceLast < COOLDOWN_MS) {
      var remaining = Math.ceil((COOLDOWN_MS - sinceLast) / 1000);
      return 'Un retour vient déjà d\'être préparé. Patientez encore ' + remaining + ' s avant de réessayer.';
    }
    return '';
  }

  function buildIssueTitle(data) {
    return data.meta.prefix + ' ' + data.title;
  }

  function buildMarkdownBody(data) {
    var lines = [
      '## Type de retour',
      data.meta.label,
      ''
    ];

    if (data.version || data.device) {
      lines.push('## Environnement');
      if (data.version) {
        lines.push('- Version de l\'app : ' + data.version);
      }
      if (data.device) {
        lines.push('- Modèle Android : ' + data.device);
      }
      lines.push('');
    }

    lines.push('## Message');
    lines.push(data.message);
    lines.push('');
    lines.push('---');
    lines.push('Envoyé via le formulaire Short Blocker.');
    return lines.join('\n');
  }

  function buildClipboardText(data) {
    return 'Titre : ' + buildIssueTitle(data) + '\n\n' + buildMarkdownBody(data);
  }

  function buildGithubIssueUrl(data) {
    var title = buildIssueTitle(data);
    var body = buildMarkdownBody(data);
    return (
      GITHUB_NEW_ISSUE_URL +
      '?title=' + encodeURIComponent(title) +
      '&labels=' + encodeURIComponent(data.meta.ghLabel) +
      '&body=' + encodeURIComponent(body)
    );
  }

  function copyTextToClipboard(text) {
    if (navigator.clipboard && typeof navigator.clipboard.writeText === 'function') {
      return navigator.clipboard.writeText(text);
    }
    return new Promise(function (resolve, reject) {
      try {
        var area = document.createElement('textarea');
        area.value = text;
        area.setAttribute('readonly', '');
        area.style.position = 'fixed';
        area.style.left = '-9999px';
        document.body.appendChild(area);
        area.select();
        var ok = document.execCommand('copy');
        document.body.removeChild(area);
        if (ok) {
          resolve();
        } else {
          reject(new Error('execCommand copy failed'));
        }
      } catch (err) {
        reject(err);
      }
    });
  }

  function postToEndpoint(data) {
    var controller = typeof AbortController !== 'undefined' ? new AbortController() : null;
    var timeoutId = controller
      ? window.setTimeout(function () {
          controller.abort();
        }, POST_TIMEOUT_MS)
      : null;

    var payload = {
      subject: buildIssueTitle(data),
      type: data.meta.label,
      title: data.title,
      message: data.message,
      appVersion: data.version || 'Non renseignée',
      device: data.device || 'Non renseigné'
    };

    var opts = {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        Accept: 'application/json'
      },
      body: JSON.stringify(payload)
    };

    if (controller) {
      opts.signal = controller.signal;
    }

    function clearTimer() {
      if (timeoutId !== null) {
        window.clearTimeout(timeoutId);
        timeoutId = null;
      }
    }

    return window.fetch(FEEDBACK_FORM_ENDPOINT.trim(), opts).then(
      function (response) {
        clearTimer();
        if (!response.ok) {
          throw new Error('HTTP ' + response.status);
        }
        return response;
      },
      function (err) {
        clearTimer();
        throw err;
      }
    );
  }

  function initFeedbackForm() {
    var form = document.getElementById('feedback-form');
    if (!form) {
      return;
    }

    var titleInput = document.getElementById('feedback-title');
    var messageInput = document.getElementById('feedback-message');
    var titleCount = document.getElementById('feedback-title-count');
    var messageCount = document.getElementById('feedback-message-count');
    var submitBtn = document.getElementById('feedback-submit-btn');
    var githubBtn = document.getElementById('feedback-github-btn');
    var copyBtn = document.getElementById('feedback-copy-btn');
    var statusEl = document.getElementById('feedback-status');
    var modeHint = document.getElementById('feedback-mode-hint');

    var endpointEnabled = hasEndpoint();

    if (endpointEnabled) {
      if (submitBtn) {
        submitBtn.textContent = 'Envoyer le retour';
      }
      if (githubBtn) {
        githubBtn.hidden = false;
      }
      if (modeHint) {
        modeHint.textContent = 'Votre retour est envoyé directement. Vous pouvez aussi ouvrir une issue GitHub ou copier votre message.';
      }
    } else {
      if (submitBtn) {
        submitBtn.textContent = 'Ouvrir une issue GitHub';
      }
      if (githubBtn) {
        githubBtn.hidden = true;
      }
      if (modeHint) {
        modeHint.textContent = 'Envoi sans serveur : ce bouton ouvre une issue GitHub pré-remplie à valider sur github.com. Sans compte GitHub, utilisez « Copier mon message ».';
      }
    }

    function updateCounters() {
      if (titleInput && titleCount) {
        titleCount.textContent = titleInput.value.length + ' / ' + LIMITS.titleMax;
      }
      if (messageInput && messageCount) {
        messageCount.textContent = messageInput.value.length + ' / ' + LIMITS.messageMax;
      }
    }

    function setStatus(tone, text, linkHref, linkLabel) {
      if (!statusEl) {
        return;
      }
      statusEl.hidden = false;
      statusEl.setAttribute('data-tone', tone);
      statusEl.textContent = text;
      if (linkHref && linkLabel) {
        statusEl.appendChild(document.createTextNode(' '));
        var link = document.createElement('a');
        link.href = linkHref;
        link.target = '_blank';
        link.rel = 'noopener noreferrer';
        link.textContent = linkLabel;
        statusEl.appendChild(link);
      }
    }

    function openGithubIssue(data) {
      var url = buildGithubIssueUrl(data);
      if (url.length > MAX_GITHUB_URL_LENGTH) {
        setStatus(
          'error',
          'Votre message est trop long pour être pré-rempli directement dans l\'URL GitHub (plus de ' + MAX_GITHUB_URL_LENGTH + ' caractères). Cliquez sur « Copier mon message », puis collez-le dans une nouvelle issue.',
          GITHUB_NEW_ISSUE_URL,
          'Ouvrir GitHub Issues'
        );
        return false;
      }

      writeLastSubmit(Date.now());
      var opened = window.open(url, '_blank', 'noopener,noreferrer');
      if (opened) {
        setStatus(
          'success',
          'Votre issue GitHub pré-remplie a été ouverte dans un nouvel onglet. Vérifiez le texte puis validez-la sur GitHub.'
        );
      } else {
        setStatus(
          'info',
          'Votre navigateur a bloqué l\'ouverture automatique de l\'onglet.',
          url,
          'Ouvrir l\'issue pré-remplie'
        );
      }
      return true;
    }

    function setBusy(busy) {
      if (submitBtn) {
        submitBtn.disabled = busy;
      }
      if (githubBtn) {
        githubBtn.disabled = busy;
      }
    }

    function handleGithubAction() {
      var data = readFormData(form);
      if (data.honeypot) {
        setStatus('success', 'Merci pour votre retour.');
        return;
      }
      var validationError = validateData(data);
      if (validationError) {
        setStatus('error', validationError);
        return;
      }
      var spamError = checkAntiSpam();
      if (spamError) {
        setStatus('error', spamError);
        return;
      }
      openGithubIssue(data);
    }

    if (titleInput) {
      titleInput.addEventListener('input', updateCounters);
    }
    if (messageInput) {
      messageInput.addEventListener('input', updateCounters);
    }
    updateCounters();

    form.addEventListener('submit', function (e) {
      e.preventDefault();
      var data = readFormData(form);

      if (data.honeypot) {
        setStatus('success', 'Merci pour votre retour.');
        return;
      }

      var validationError = validateData(data);
      if (validationError) {
        setStatus('error', validationError);
        return;
      }

      var spamError = checkAntiSpam();
      if (spamError) {
        setStatus('error', spamError);
        return;
      }

      if (!endpointEnabled) {
        openGithubIssue(data);
        return;
      }

      setBusy(true);
      setStatus('info', 'Envoi en cours...');

      postToEndpoint(data)
        .then(function () {
          writeLastSubmit(Date.now());
          form.reset();
          updateCounters();
          setStatus('success', 'Merci, votre retour a bien été envoyé.');
        })
        .catch(function () {
          var fallbackUrl = buildGithubIssueUrl(data);
          if (fallbackUrl.length > MAX_GITHUB_URL_LENGTH) {
            setStatus(
              'error',
              'L\'envoi direct a échoué et le message est trop long pour un lien GitHub direct. Utilisez « Copier mon message » ci-dessous.',
              GITHUB_NEW_ISSUE_URL,
              'Ouvrir GitHub Issues'
            );
          } else {
            setStatus(
              'error',
              'L\'envoi direct a échoué. Vous pouvez envoyer votre retour via GitHub ou copier votre message.',
              fallbackUrl,
              'Ouvrir l\'issue pré-remplie'
            );
          }
        })
        .finally(function () {
          setBusy(false);
        });
    });

    if (githubBtn) {
      githubBtn.addEventListener('click', handleGithubAction);
    }

    if (copyBtn) {
      copyBtn.addEventListener('click', function () {
        var data = readFormData(form);
        var validationError = validateData(data);
        if (validationError) {
          setStatus('error', validationError);
          return;
        }
        var text = buildClipboardText(data);
        copyTextToClipboard(text).then(
          function () {
            setStatus(
              'success',
              'Message copié dans le presse-papiers. Vous pouvez le coller où vous souhaitez ou sur GitHub.',
              GITHUB_NEW_ISSUE_URL,
              'Ouvrir GitHub Issues'
            );
          },
          function () {
            setStatus(
              'error',
              'Impossible de copier automatiquement. Sélectionnez manuellement votre texte dans le champ message.'
            );
          }
        );
      });
    }
  }

  if (typeof document !== 'undefined') {
    if (document.readyState === 'loading') {
      document.addEventListener('DOMContentLoaded', initFeedbackForm);
    } else {
      initFeedbackForm();
    }
  }
})();
