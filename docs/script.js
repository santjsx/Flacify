(() => {
  'use strict';

  const SCHEME_KEY = 'flacify-scheme';
  const AURA_KEY = 'flacify-aura';

  // 1. Two-state Paper / OLED theme toggle synced to <meta name="color-scheme">
  const schemeMeta = document.querySelector('meta[name="color-scheme"]');
  const themeToggle = document.querySelector('[data-theme-toggle]');
  const darkMedia = window.matchMedia('(prefers-color-scheme: dark)');

  function getRenderedScheme() {
    const content = schemeMeta ? schemeMeta.getAttribute('content') : 'light dark';
    if (content === 'dark' || content === 'light') return content;
    return darkMedia.matches ? 'dark' : 'light';
  }

  function applyScheme(value) {
    if (!schemeMeta) return;
    schemeMeta.setAttribute('content', value || 'light dark');
  }

  if (themeToggle && schemeMeta) {
    themeToggle.addEventListener('click', () => {
      const target = getRenderedScheme() === 'dark' ? 'light' : 'dark';
      const system = darkMedia.matches ? 'dark' : 'light';
      try {
        if (target === system) {
          localStorage.removeItem(SCHEME_KEY);
          applyScheme('light dark');
        } else {
          localStorage.setItem(SCHEME_KEY, target);
          applyScheme(target);
        }
      } catch {
        applyScheme(target === system ? 'light dark' : target);
      }
    });

    window.addEventListener('storage', (event) => {
      if (event.key === SCHEME_KEY) {
        applyScheme(event.newValue === 'dark' || event.newValue === 'light' ? event.newValue : 'light dark');
      }
    });
  }

  // 2. Compact header Download link appears only after hero CTA scrolls out of view
  const heroCta = document.getElementById('hero-cta');
  const headerDownload = document.querySelector('[data-header-download]');

  if (heroCta && headerDownload && 'IntersectionObserver' in window) {
    const observer = new IntersectionObserver(
      (entries) => {
        const entry = entries[0];
        const show = !entry.isIntersecting && entry.boundingClientRect.bottom < 0;
        headerDownload.classList.toggle('is-visible', show);
        headerDownload.setAttribute('aria-hidden', show ? 'false' : 'true');
        headerDownload.setAttribute('tabindex', show ? '0' : '-1');
      },
      { threshold: 0 }
    );
    observer.observe(heroCta);
  }

  // 3. Copy SHA-256 checksum with fixed-footprint state swap
  const copyBtn = document.querySelector('[data-copy-checksum]');
  if (copyBtn) {
    let copyTimer = 0;
    copyBtn.addEventListener('click', async () => {
      const hash = copyBtn.getAttribute('data-copy-checksum') || '';
      if (!hash) return;
      try {
        if (navigator.clipboard && navigator.clipboard.writeText) {
          await navigator.clipboard.writeText(hash);
        } else {
          const area = document.createElement('textarea');
          area.value = hash;
          area.setAttribute('readonly', '');
          area.style.position = 'fixed';
          area.style.opacity = '0';
          document.body.appendChild(area);
          area.select();
          document.execCommand('copy');
          area.remove();
        }
        copyBtn.classList.add('is-copied');
        window.clearTimeout(copyTimer);
        copyTimer = window.setTimeout(() => copyBtn.classList.remove('is-copied'), 1800);
      } catch {
        // Ignore clipboard denials silently
      }
    });
  }

  // 4. Interactive 10-bar Aura Palette Keyboard (mirrors FlacifyAura.kt)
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
      if (labelEl) {
        labelEl.textContent = match.getAttribute('data-label') || '';
      }
      if (persist) {
        try {
          localStorage.setItem(AURA_KEY, choice);
        } catch {}
      }
      if (focus) match.focus();
    }

    const initialAura = document.documentElement.dataset.aura || 'eid-serenity';
    selectAura(initialAura, { persist: false });

    keys.forEach((key) => {
      key.addEventListener('click', () => {
        selectAura(key.getAttribute('data-aura-choice'));
      });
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

  // 5. Accessible Interface Showcase tablist with compositor-only indicator
  const showcase = document.querySelector('[data-showcase]');
  if (!showcase) return;

  const tablist = showcase.querySelector('[role="tablist"]');
  const tabs = Array.from(showcase.querySelectorAll('[role="tab"]'));
  const panels = Array.from(showcase.querySelectorAll('[role="tabpanel"]'));
  const captions = Array.from(showcase.querySelectorAll('[data-caption]'));
  const indicator = showcase.querySelector('[data-tab-indicator]');
  const desktopQuery = window.matchMedia('(min-width: 820px)');

  if (!tablist || tabs.length === 0 || panels.length === 0) return;

  let activeIndex = Math.max(
    0,
    tabs.findIndex((t) => t.getAttribute('aria-selected') === 'true')
  );

  function updateIndicator(index) {
    if (!indicator) return;
    const tab = tabs[index];
    if (!tab) return;

    if (desktopQuery.matches) {
      indicator.style.setProperty('--ind-y', `${tab.offsetTop}px`);
      indicator.style.setProperty('--ind-sy', `${(tab.offsetHeight / 52).toFixed(4)}`);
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
        panel.hidden = 'until-found';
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
      // Scroll only the horizontal tab strip so vertical page momentum is never interrupted
      const tab = tabs[index];
      const left = tab.offsetLeft;
      const right = left + tab.offsetWidth;
      if (left < tablist.scrollLeft) {
        tablist.scrollLeft = left;
      } else if (right > tablist.scrollLeft + tablist.clientWidth) {
        tablist.scrollLeft = right - tablist.clientWidth;
      }
    }
  }

  tabs.forEach((tab, i) => {
    tab.addEventListener('click', () => selectTab(i));
  });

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

  panels.forEach((panel, i) => {
    panel.addEventListener('beforematch', () => selectTab(i));
  });

  tablist.classList.add('has-js-indicator');
  updateIndicator(activeIndex);
  requestAnimationFrame(() => {
    requestAnimationFrame(() => tablist.classList.add('indicator-ready'));
  });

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
