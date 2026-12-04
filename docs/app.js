(function () {
  'use strict';

  var LATEST_PERMALINK = 'https://github.com/usae4544-art/Nova-browser/releases/latest/download/app-debug.apk';
  var GITHUB_API_LATEST = 'https://api.github.com/repos/usae4544-art/Nova-browser/releases/latest';
  var activeDownloadUrl = LATEST_PERMALINK;
  var activeVersion = 'v1.0.15';

  var html = document.documentElement;
  var scrollBar = document.getElementById('scroll-progress');
  var floatingCta = document.getElementById('floating-cta');
  var heroBtn = document.getElementById('hero-download-btn');
  var heroPhone = document.getElementById('hero-phone');
  var toastEl = document.getElementById('toast');
  var toastTimer = null;

  function showToast(msg) {
    if (!toastEl) return;
    toastEl.textContent = msg;
    toastEl.classList.add('is-shown');
    if (toastTimer) clearTimeout(toastTimer);
    toastTimer = setTimeout(function () {
      toastEl.classList.remove('is-shown');
    }, 3200);
  }

  // Theme initialization & toggle
  var savedTheme = null;
  try { savedTheme = localStorage.getItem('nova_site_theme'); } catch (e) {}
  if (savedTheme === 'light' || savedTheme === 'dark') {
    html.setAttribute('data-theme', savedTheme);
  } else if (window.matchMedia && window.matchMedia('(prefers-color-scheme: light)').matches) {
    html.setAttribute('data-theme', 'light');
  }

  var themeBtn = document.getElementById('theme-toggle');
  if (themeBtn) {
    themeBtn.addEventListener('click', function () {
      var next = html.getAttribute('data-theme') === 'light' ? 'dark' : 'light';
      html.setAttribute('data-theme', next);
      try { localStorage.setItem('nova_site_theme', next); } catch (e) {}
      showToast(next === 'light' ? 'Frost Light theme' : 'Cosmic Dark theme');
    });
  }

  // Scroll progress bar, parallax orbs, and floating bottom CTA
  var orbs = Array.prototype.slice.call(document.querySelectorAll('.orb[data-parallax]'));
  var scrollTicking = false;

  function updateOnScroll() {
    scrollTicking = false;
    var scrollY = window.scrollY || window.pageYOffset || 0;
    var maxScroll = Math.max(1, document.documentElement.scrollHeight - window.innerHeight);
    var ratio = Math.min(1, Math.max(0, scrollY / maxScroll));

    if (scrollBar) {
      scrollBar.style.transform = 'scaleX(' + ratio.toFixed(4) + ')';
    }

    for (var i = 0; i < orbs.length; i++) {
      var speed = parseFloat(orbs[i].getAttribute('data-parallax') || '0');
      orbs[i].style.transform = 'translate3d(0,' + (scrollY * speed).toFixed(1) + 'px,0)';
    }

    if (floatingCta && heroBtn) {
      var heroBottom = heroBtn.getBoundingClientRect().bottom;
      var showFloat = heroBottom < 20 && ratio < 0.96;
      floatingCta.classList.toggle('is-visible', showFloat);
      floatingCta.setAttribute('aria-hidden', showFloat ? 'false' : 'true');
      var link = floatingCta.querySelector('a');
      if (link) link.tabIndex = showFloat ? 0 : -1;
    }
  }

  window.addEventListener('scroll', function () {
    if (!scrollTicking) {
      scrollTicking = true;
      window.requestAnimationFrame(updateOnScroll);
    }
  }, { passive: true });
  updateOnScroll();

  // Desktop pointer depth tilt on Hero phone preview
  if (heroPhone && window.matchMedia && window.matchMedia('(pointer: fine)').matches) {
    heroPhone.addEventListener('mousemove', function (e) {
      var rect = heroPhone.getBoundingClientRect();
      var nx = ((e.clientX - rect.left) / rect.width - 0.5) * 2;
      var ny = ((e.clientY - rect.top) / rect.height - 0.5) * 2;
      heroPhone.style.transform = 'rotateY(' + (nx * 6).toFixed(2) + 'deg) rotateX(' + (-ny * 6).toFixed(2) + 'deg)';
    });
    heroPhone.addEventListener('mouseleave', function () {
      heroPhone.style.transform = '';
    });
  }

  // Interactive Hero Phone Tabs
  var simStage = document.getElementById('sim-stage');
  var simTabs = Array.prototype.slice.call(document.querySelectorAll('.mode-tab'));

  function appendSimRow(parent, label, statusText) {
    var row = document.createElement('div');
    row.className = 'sim-row';
    var left = document.createElement('span');
    left.textContent = label;
    var right = document.createElement('span');
    right.className = 'sim-tag-ok';
    right.textContent = statusText;
    row.appendChild(left);
    row.appendChild(right);
    parent.appendChild(row);
  }

  function renderSimMode(mode) {
    if (!simStage) return;
    simStage.textContent = '';

    var badge = document.createElement('span');
    badge.className = 'sim-badge';
    var list = document.createElement('div');
    list.className = 'sim-bars';

    if (mode === 'audio') {
      badge.textContent = 'Background Play Active';
      simStage.appendChild(badge);

      var waves = document.createElement('div');
      waves.className = 'wave-row';
      for (var w = 0; w < 6; w++) {
        var bar = document.createElement('div');
        bar.className = 'wave-bar';
        waves.appendChild(bar);
      }
      simStage.appendChild(waves);

      appendSimRow(list, 'Foreground Audio Service', 'Running ✓');
      appendSimRow(list, 'Screen Off / Minimize', 'Uninterrupted ✓');
      simStage.appendChild(list);
    } else if (mode === 'split') {
      badge.textContent = 'Multi-Window Ready';
      simStage.appendChild(badge);

      appendSimRow(list, 'singleTop + resizeableActivity', 'Enabled ✓');
      appendSimRow(list, 'WindowInsets.captionBar', 'Safe Padding ✓');
      appendSimRow(list, 'Keep Alive Outside Focus', 'Active ✓');
      simStage.appendChild(list);
    } else {
      badge.textContent = '126 / 126 Trackers Blocked';
      simStage.appendChild(badge);

      appendSimRow(list, 'googlesyndication.com', 'ERR_FAILED ✓');
      appendSimRow(list, 'doubleclick.net', 'ERR_FAILED ✓');
      appendSimRow(list, 'ads.youtube.com', 'ERR_FAILED ✓');
      simStage.appendChild(list);
    }
  }

  for (var t = 0; t < simTabs.length; t++) {
    simTabs[t].addEventListener('click', function () {
      for (var j = 0; j < simTabs.length; j++) {
        simTabs[j].setAttribute('aria-selected', 'false');
      }
      this.setAttribute('aria-selected', 'true');
      renderSimMode(this.getAttribute('data-sim'));
    });
  }

  // Scroll reveal + number count-up animations
  var countAnimated = false;
  var revealEls = Array.prototype.slice.call(document.querySelectorAll('.reveal'));
  if ('IntersectionObserver' in window) {
    var revealObserver = new IntersectionObserver(function (entries) {
      for (var i = 0; i < entries.length; i++) {
        if (entries[i].isIntersecting) {
          entries[i].target.classList.add('is-visible');
          revealObserver.unobserve(entries[i].target);
          if (!countAnimated && entries[i].target.closest('.stats-section')) {
            countAnimated = true;
            animateStatCounters();
          }
        }
      }
    }, { threshold: 0.14 });

    for (var r = 0; r < revealEls.length; r++) {
      revealObserver.observe(revealEls[r]);
    }
  } else {
    for (var f = 0; f < revealEls.length; f++) {
      revealEls[f].classList.add('is-visible');
    }
    animateStatCounters();
  }

  function animateStatCounters() {
    var counters = Array.prototype.slice.call(document.querySelectorAll('[data-count]'));
    for (var i = 0; i < counters.length; i++) {
      (function (el) {
        var target = parseInt(el.getAttribute('data-count') || '0', 10);
        var start = performance.now();
        var duration = 900;
        function step(now) {
          var p = Math.min(1, (now - start) / duration);
          var eased = 1 - Math.pow(1 - p, 3);
          el.textContent = String(Math.round(target * eased));
          if (p < 1) window.requestAnimationFrame(step);
        }
        window.requestAnimationFrame(step);
      })(counters[i]);
    }
  }

  // Scroll Architecture Story synchronization
  var storyTitle = document.getElementById('story-visual-title');
  var storyBadge = document.getElementById('story-visual-badge');
  var storyScreen = document.getElementById('story-screen');
  var storySteps = Array.prototype.slice.call(document.querySelectorAll('.story-step'));

  var storyStates = [
    {
      title: '01 · Network-Level Shield',
      badge: 'ERR_FAILED',
      heading: 'Abort-on-Intercept Filtering',
      desc: 'Blocked ad requests return an empty null WebResourceResponse so tracking scripts fail immediately instead of stalling pages.'
    },
    {
      title: '02 · Media & Audio Service',
      badge: 'FOREGROUND',
      heading: 'Uninterrupted Screen-Off Playback',
      desc: 'NovaWebView overrides off-screen visibility suspension and keeps your music & video playing while Nova runs a clean media notification.'
    },
    {
      title: '03 · Local DoH VPN & Vault',
      badge: 'RFC 8484 + AES',
      heading: 'Zero-Log DNS + Biometric Stealth Tabs',
      desc: 'Encrypts DNS queries locally through Android VpnService and protects private tabs with hardware biometric lock and FLAG_SECURE.'
    },
    {
      title: '04 · Userscripts & Multi-Window',
      badge: 'SINGLETOP',
      heading: 'Adaptive Split-Screen & Extensions',
      desc: 'Supports .user.js automation scripts, responsive captionBar spacing, and smooth resizing across mobile multi-window modes.'
    }
  ];

  function activateStoryStep(idx) {
    var data = storyStates[idx];
    if (!data || !storyTitle || !storyScreen || !storyBadge) return;
    for (var i = 0; i < storySteps.length; i++) {
      storySteps[i].classList.toggle('is-active', i === idx);
    }
    storyTitle.textContent = data.title;
    storyBadge.textContent = data.badge;
    storyScreen.textContent = '';
    var strong = document.createElement('strong');
    strong.textContent = data.heading;
    var span = document.createElement('span');
    span.style.color = '#94a3b8';
    span.style.fontSize = '0.9rem';
    span.textContent = data.desc;
    storyScreen.appendChild(strong);
    storyScreen.appendChild(span);
  }

  for (var s = 0; s < storySteps.length; s++) {
    storySteps[s].addEventListener('click', function () {
      activateStoryStep(parseInt(this.getAttribute('data-step') || '0', 10));
    });
    storySteps[s].addEventListener('keydown', function (e) {
      if (e.key === 'Enter' || e.key === ' ') {
        e.preventDefault();
        activateStoryStep(parseInt(this.getAttribute('data-step') || '0', 10));
      }
    });
  }

  if ('IntersectionObserver' in window && storySteps.length) {
    var storyObserver = new IntersectionObserver(function (entries) {
      for (var i = 0; i < entries.length; i++) {
        if (entries[i].isIntersecting) {
          activateStoryStep(parseInt(entries[i].target.getAttribute('data-step') || '0', 10));
        }
      }
    }, { rootMargin: '-35% 0px -45% 0px', threshold: 0.1 });

    for (var ss = 0; ss < storySteps.length; ss++) {
      storyObserver.observe(storySteps[ss]);
    }
  }

  // Hydrate Latest GitHub Release dynamically (fallback remains valid even if API unavailable)
  function applyReleaseData(release) {
    if (!release || !release.tag_name) return;
    activeVersion = release.tag_name;

    var apkAsset = null;
    if (Array.isArray(release.assets)) {
      for (var i = 0; i < release.assets.length; i++) {
        var asset = release.assets[i];
        if (asset && typeof asset.name === 'string' && asset.name.endsWith('.apk') && asset.browser_download_url) {
          apkAsset = asset;
          break;
        }
      }
    }

    if (apkAsset) {
      activeDownloadUrl = apkAsset.browser_download_url;
    }

    var sizeMb = apkAsset && apkAsset.size
      ? (apkAsset.size / (1024 * 1024)).toFixed(1) + ' MB'
      : '63.5 MB';

    var shortNodes = document.querySelectorAll('.js-version-short');
    for (var a = 0; a < shortNodes.length; a++) shortNodes[a].textContent = activeVersion;

    var fullNodes = document.querySelectorAll('.js-version-full');
    for (var b = 0; b < fullNodes.length; b++) fullNodes[b].textContent = activeVersion;

    var sizeNodes = document.querySelectorAll('.js-apk-size');
    for (var c = 0; c < sizeNodes.length; c++) sizeNodes[c].textContent = sizeMb;

    var downloadLinks = document.querySelectorAll('.apk-download-link');
    for (var d = 0; d < downloadLinks.length; d++) {
      downloadLinks[d].setAttribute('href', activeDownloadUrl);
      downloadLinks[d].setAttribute('download', 'Nova-Browser-' + activeVersion + '.apk');
    }

    var metaEl = document.getElementById('release-meta-line');
    if (metaEl && release.published_at) {
      var dateStr = new Date(release.published_at).toLocaleDateString('en-US', {
        year: 'numeric', month: 'short', day: 'numeric'
      });
      metaEl.textContent = 'Published ' + dateStr + ' • ' + (apkAsset ? apkAsset.name : 'app-debug.apk') + ' • ' + sizeMb;
    }

    var notesEl = document.getElementById('release-notes-list');
    if (notesEl && typeof release.body === 'string' && release.body.trim()) {
      var lines = release.body.split('\n')
        .map(function (l) { return l.trim(); })
        .filter(function (l) { return l.indexOf('- ') === 0 || l.indexOf('* ') === 0; })
        .slice(0, 5);
      if (lines.length) {
        notesEl.textContent = '';
        for (var n = 0; n < lines.length; n++) {
          var li = document.createElement('li');
          li.textContent = lines[n].replace(/^[-*]\s+/, '').replace(/\*\*/g, '');
          notesEl.appendChild(li);
        }
      }
    }
  }

  if (window.fetch) {
    fetch(GITHUB_API_LATEST, { headers: { Accept: 'application/vnd.github+json' } })
      .then(function (res) { return res.ok ? res.json() : null; })
      .then(applyReleaseData)
      .catch(function () {});
  }

  // Click feedback for all download buttons
  var dlLinks = Array.prototype.slice.call(document.querySelectorAll('.apk-download-link'));
  for (var dl = 0; dl < dlLinks.length; dl++) {
    dlLinks[dl].addEventListener('click', function () {
      showToast('Downloading Nova Browser ' + activeVersion + ' APK...');
    });
  }

  var copyBtn = document.getElementById('copy-link-btn');
  if (copyBtn) {
    copyBtn.addEventListener('click', function () {
      if (navigator.clipboard && navigator.clipboard.writeText) {
        navigator.clipboard.writeText(activeDownloadUrl).then(function () {
          showToast('Latest APK link copied (' + activeVersion + ')');
        }).catch(function () {
          showToast(activeDownloadUrl);
        });
      } else {
        showToast(activeDownloadUrl);
      }
    });
  }
})();
