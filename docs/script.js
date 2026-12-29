(() => {
  'use strict';

  const SCHEME_KEY = 'flacify-scheme';
  const AURA_KEY = 'flacify-aura';

  // 1. OLED Dark / Warm Paper theme toggle synced to html[data-theme] & <meta name="color-scheme">
  const root = document.documentElement;
  const schemeMeta = document.querySelector('meta[name="color-scheme"]');
  const themeToggle = document.querySelector('[data-theme-toggle]');
  const darkMedia = window.matchMedia('(prefers-color-scheme: dark)');

  function getRenderedScheme() {
    const attr = root.getAttribute('data-theme');
    if (attr === 'dark' || attr === 'light') return attr;
    return darkMedia.matches ? 'dark' : 'light';
  }

  function applyScheme(value) {
    if (value === 'dark' || value === 'light') {
      root.setAttribute('data-theme', value);
      if (schemeMeta) schemeMeta.setAttribute('content', value);
    } else {
      root.removeAttribute('data-theme');
      if (schemeMeta) schemeMeta.setAttribute('content', 'light dark');
    }
    if (themeToggle) {
      const next = getRenderedScheme() === 'dark' ? 'Switch to Warm Paper light theme' : 'Switch to OLED dark theme';
      themeToggle.setAttribute('aria-label', next);
      themeToggle.setAttribute('title', next);
    }
  }

  // Ensure initial label/state matches rendered theme
  applyScheme(root.getAttribute('data-theme'));

  if (themeToggle) {
    themeToggle.addEventListener('click', () => {
      const target = getRenderedScheme() === 'dark' ? 'light' : 'dark';
      applyScheme(target);
      try {
        localStorage.setItem(SCHEME_KEY, target);
      } catch {
        // Ignore storage restrictions in sandboxed previews
      }
    });

    darkMedia.addEventListener('change', () => {
      if (!root.getAttribute('data-theme')) {
        applyScheme(null);
      }
    });

    window.addEventListener('storage', (event) => {
      if (event.key === SCHEME_KEY) {
        applyScheme(event.newValue === 'dark' || event.newValue === 'light' ? event.newValue : null);
      }
    });
  }

  // 2. Passive GPU scroll-progress hairline
  const progressBar = document.querySelector('[data-scroll-progress]');
  if (progressBar) {
    let ticking = false;
    const updateProgress = () => {
      const maxScroll = Math.max(1, document.documentElement.scrollHeight - window.innerHeight);
      const ratio = Math.min(1, Math.max(0, window.scrollY / maxScroll));
      progressBar.style.transform = `scaleX(${ratio.toFixed(4)})`;
      ticking = false;
    };
    window.addEventListener(
      'scroll',
      () => {
        if (!ticking) {
          ticking = true;
          requestAnimationFrame(updateProgress);
        }
      },
      { passive: true }
    );
    updateProgress();
  }

  // 3. Header Download button appears after hero CTA leaves viewport
  const heroCta = document.getElementById('hero-cta');
  const headerDownload = document.querySelector('[data-header-download]');
  if (heroCta && headerDownload && 'IntersectionObserver' in window) {
    const ctaObserver = new IntersectionObserver(
      (entries) => {
        const entry = entries[0];
        const show = !entry.isIntersecting && entry.boundingClientRect.bottom < 0;
        headerDownload.classList.toggle('is-visible', show);
        headerDownload.setAttribute('aria-hidden', show ? 'false' : 'true');
        headerDownload.setAttribute('tabindex', show ? '0' : '-1');
      },
      { threshold: 0 }
    );
    ctaObserver.observe(heroCta);
  }

  // 4. Staggered, reduced-motion-safe scroll reveals (with viewport & failsafe fallback)
  const revealEls = Array.from(document.querySelectorAll('.reveal'));
  if (revealEls.length > 0) {
    const reduced = window.matchMedia('(prefers-reduced-motion: reduce)').matches;
    if (reduced || !('IntersectionObserver' in window)) {
      revealEls.forEach((el) => el.classList.add('is-inview'));
    } else {
      root.classList.add('has-reveal');
      const revealVisible = () => {
        const vh = window.innerHeight || document.documentElement.clientHeight || 900;
        revealEls.forEach((el) => {
          if (el.classList.contains('is-inview')) return;
          const rect = el.getBoundingClientRect();
          if (rect.top < vh + 60) {
            el.classList.add('is-inview');
          }
        });
      };
      const revealObserver = new IntersectionObserver(
        (entries, obs) => {
          entries.forEach((entry) => {
            if (entry.isIntersecting || entry.boundingClientRect.top < window.innerHeight) {
              entry.target.classList.add('is-inview');
              obs.unobserve(entry.target);
            }
          });
        },
        { threshold: 0.01, rootMargin: '0px 0px 80px 0px' }
      );
      revealEls.forEach((el) => revealObserver.observe(el));
      revealVisible();
      window.addEventListener('scroll', revealVisible, { passive: true });
      // Never leave sections hidden if an iframe/WebView throttles observers
      window.setTimeout(() => {
        revealEls.forEach((el) => el.classList.add('is-inview'));
      }, 900);
    }
  }

  // 5. Copy SHA-256 checksum with locked button footprint & explicit error state
  const copyBtn = document.querySelector('[data-copy-checksum]');
  if (copyBtn) {
    let timer = 0;
    const idleLabel = copyBtn.querySelector('.copy-state--idle')?.textContent || 'Copy checksum';
    copyBtn.addEventListener('click', async () => {
      const hash = copyBtn.getAttribute('data-copy-checksum') || '';
      if (!hash) return;
      copyBtn.classList.remove('is-copied', 'is-error');
      window.clearTimeout(timer);
      try {
        let copied = false;
        if (navigator.clipboard && navigator.clipboard.writeText) {
          await navigator.clipboard.writeText(hash);
          copied = true;
        } else {
          const area = document.createElement('textarea');
          area.value = hash;
          area.setAttribute('readonly', '');
          area.style.position = 'fixed';
          area.style.opacity = '0';
          document.body.appendChild(area);
          area.select();
          copied = document.execCommand('copy');
          area.remove();
        }
        if (!copied) throw new Error('Clipboard unavailable');
        copyBtn.classList.add('is-copied');
        copyBtn.setAttribute('aria-label', 'Copied SHA-256 checksum');
        timer = window.setTimeout(() => {
          copyBtn.classList.remove('is-copied');
          copyBtn.setAttribute('aria-label', idleLabel);
        }, 2000);
      } catch {
        copyBtn.classList.add('is-error');
        copyBtn.setAttribute('aria-label', `Copy failed. SHA-256: ${hash}`);
        timer = window.setTimeout(() => {
          copyBtn.classList.remove('is-error');
          copyBtn.setAttribute('aria-label', idleLabel);
        }, 2500);
      }
    });
  }

  // 6. Interactive 10-bar Aura Palette Keyboard
  const auraPicker = document.querySelector('[data-aura-picker]');
  if (auraPicker) {
    const keys = Array.from(auraPicker.querySelectorAll('[data-aura-choice]'));
    const labelEl = auraPicker.querySelector('[data-aura-name]');

    function selectAura(choice, { persist = true, focus = false } = {}) {
      const match = keys.find((k) => k.getAttribute('data-aura-choice') === choice);
      if (!match) return;
      document.documentElement.dataset.aura = choice;
      keys.forEach((k) => {
        const active = k === match;
        k.setAttribute('aria-checked', active ? 'true' : 'false');
        k.setAttribute('tabindex', active ? '0' : '-1');
      });
      if (labelEl) labelEl.textContent = match.getAttribute('data-label') || '';
      if (persist) {
        try {
          localStorage.setItem(AURA_KEY, choice);
        } catch {}
      }
      if (focus) match.focus();
    }

    selectAura(document.documentElement.dataset.aura || 'eid-serenity', { persist: false });

    keys.forEach((key) => {
      key.addEventListener('click', () => selectAura(key.getAttribute('data-aura-choice')));
    });

    auraPicker.addEventListener('keydown', (event) => {
      const current = keys.findIndex((k) => k.getAttribute('aria-checked') === 'true');
      let next = current;
      if (event.key === 'ArrowRight' || event.key === 'ArrowDown') next = (current + 1) % keys.length;
      else if (event.key === 'ArrowLeft' || event.key === 'ArrowUp') next = (current - 1 + keys.length) % keys.length;
      else if (event.key === 'Home') next = 0;
      else if (event.key === 'End') next = keys.length - 1;
      else return;
      event.preventDefault();
      selectAura(keys[next].getAttribute('data-aura-choice'), { focus: true });
    });
  }

  // 7. Accessible Interface Showcase tablist with GPU-sliding indicator
  const showcase = document.querySelector('[data-showcase]');
  if (!showcase) return;

  const tablist = showcase.querySelector('[role="tablist"]');
  const tabs = Array.from(showcase.querySelectorAll('[role="tab"]'));
  const panels = Array.from(showcase.querySelectorAll('[role="tabpanel"]'));
  const captions = Array.from(showcase.querySelectorAll('[data-caption]'));
  const indicator = showcase.querySelector('[data-tab-indicator]');
  const desktopQuery = window.matchMedia('(min-width: 860px)');

  if (!tablist || tabs.length === 0 || panels.length === 0) return;

  let activeIndex = Math.max(0, tabs.findIndex((t) => t.getAttribute('aria-selected') === 'true'));

  function updateIndicator(index) {
    if (!indicator) return;
    const tab = tabs[index];
    if (!tab) return;
    if (desktopQuery.matches) {
      indicator.style.setProperty('--ind-y', `${tab.offsetTop}px`);
      indicator.style.setProperty('--ind-sy', `${(tab.offsetHeight / 54).toFixed(4)}`);
    } else {
      indicator.style.setProperty('--ind-x', `${tab.offsetLeft}px`);
      indicator.style.setProperty('--ind-sx', `${(tab.offsetWidth / 100).toFixed(4)}`);
    }
  }

  function selectTab(index, { focusTab = false } = {}) {
    if (index < 0 || index >= tabs.length) return;
    activeIndex = index;

    tabs.forEach((tab, i) => {
      const selected = i === index;
      tab.setAttribute('aria-selected', selected ? 'true' : 'false');
      tab.setAttribute('tabindex', selected ? '0' : '-1');
    });

    panels.forEach((panel, i) => {
      const selected = i === index;
      if (selected) {
        panel.removeAttribute('hidden');
        panel.setAttribute('tabindex', '0');
        requestAnimationFrame(() => {
          if (activeIndex === i) panel.classList.add('is-active');
        });
      } else {
        panel.classList.remove('is-active');
        panel.removeAttribute('tabindex');
        panel.hidden = true;
      }
    });

    captions.forEach((cap, i) => {
      const selected = i === index;
      if (selected) {
        cap.removeAttribute('hidden');
        requestAnimationFrame(() => {
          if (activeIndex === i) cap.classList.add('is-active');
        });
      } else {
        cap.classList.remove('is-active');
        cap.hidden = true;
      }
    });

    updateIndicator(index);
    if (focusTab) tabs[index].focus();

    if (!desktopQuery.matches) {
      const tab = tabs[index];
      const left = tab.offsetLeft;
      const right = left + tab.offsetWidth;
      if (left < tablist.scrollLeft) tablist.scrollLeft = left;
      else if (right > tablist.scrollLeft + tablist.clientWidth) tablist.scrollLeft = right - tablist.clientWidth;
    }
  }

  tabs.forEach((tab, i) => tab.addEventListener('click', () => selectTab(i)));

  tablist.addEventListener('keydown', (event) => {
    const vertical = desktopQuery.matches;
    const prevKey = vertical ? 'ArrowUp' : 'ArrowLeft';
    const nextKey = vertical ? 'ArrowDown' : 'ArrowRight';
    let next = activeIndex;
    if (event.key === nextKey) next = (activeIndex + 1) % tabs.length;
    else if (event.key === prevKey) next = (activeIndex - 1 + tabs.length) % tabs.length;
    else if (event.key === 'Home') next = 0;
    else if (event.key === 'End') next = tabs.length - 1;
    else return;
    event.preventDefault();
    selectTab(next, { focusTab: true });
  });

  tablist.classList.add('has-js-indicator');
  updateIndicator(activeIndex);
  requestAnimationFrame(() => updateIndicator(activeIndex));
  if (document.fonts && document.fonts.ready) {
    document.fonts.ready.then(() => updateIndicator(activeIndex)).catch(() => {});
  }
  window.addEventListener('load', () => updateIndicator(activeIndex), { once: true });

  let resizeTimer = 0;
  window.addEventListener(
    'resize',
    () => {
      window.clearTimeout(resizeTimer);
      resizeTimer = window.setTimeout(() => updateIndicator(activeIndex), 80);
    },
    { passive: true }
  );

  desktopQuery.addEventListener('change', () => updateIndicator(activeIndex));
})();
