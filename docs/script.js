(() => {
  'use strict';

  const SCHEME_KEY = 'flacify-scheme';
  const AURA_KEY = 'flacify-aura';
  const root = document.documentElement;
  const reducedMotion = window.matchMedia('(prefers-reduced-motion: reduce)');

  // 1. Header surface separation on scroll
  const header = document.querySelector('[data-site-header]');
  if (header) {
    const syncHeader = () => {
      header.classList.toggle('is-scrolled', window.scrollY > 36);
    };
    window.addEventListener('scroll', syncHeader, { passive: true });
    syncHeader();
  }

  // 2. Smooth, interruptible anchor scrolling (easeOutQuint; cancels immediately on user input)
  let scrollRaf = 0;
  function cancelSmoothScroll() {
    if (scrollRaf) {
      cancelAnimationFrame(scrollRaf);
      scrollRaf = 0;
    }
  }
  window.addEventListener('wheel', cancelSmoothScroll, { passive: true });
  window.addEventListener('touchstart', cancelSmoothScroll, { passive: true });
  window.addEventListener('keydown', cancelSmoothScroll, { passive: true });

  function smoothScrollTo(targetY) {
    cancelSmoothScroll();
    const startY = window.scrollY;
    const distance = targetY - startY;
    if (Math.abs(distance) < 2 || reducedMotion.matches) {
      window.scrollTo(0, targetY);
      return;
    }
    const duration = Math.min(720, Math.max(360, Math.abs(distance) * 0.35));
    const startTime = performance.now();
    const easeOutQuint = (t) => 1 - Math.pow(1 - t, 5);

    const step = (now) => {
      const progress = Math.min(1, (now - startTime) / duration);
      window.scrollTo({ top: startY + distance * easeOutQuint(progress), behavior: 'instant' });
      if (progress < 1) scrollRaf = requestAnimationFrame(step);
      else scrollRaf = 0;
    };
    scrollRaf = requestAnimationFrame(step);
  }

  document.querySelectorAll('a[href^="#"]').forEach((link) => {
    link.addEventListener('click', (event) => {
      const hash = link.getAttribute('href');
      if (!hash || hash === '#') return;
      const target = hash === '#top' ? document.body : document.querySelector(hash);
      if (!target) return;
      event.preventDefault();
      const offset = hash === '#top' ? 0 : (header ? header.offsetHeight + 16 : 64);
      const dest = hash === '#top'
        ? 0
        : Math.max(0, target.getBoundingClientRect().top + window.scrollY - offset);
      smoothScrollTo(dest);
      if (history.replaceState) history.replaceState(null, '', hash);
    });
  });

  // 3. Subtle GPU scroll-linked depth on hero orbits & floating callouts (desktop, no text parallax)
  const hero = document.querySelector('.hero');
  const orbits = document.querySelector('.hero-orbits');
  const floatLeft = document.querySelector('.float-card--left');
  const floatRight = document.querySelector('.float-card--right');
  const floatRightBottom = document.querySelector('.float-card--right-bottom');
  const floatBottom = document.querySelector('.float-card--bottom');

  if (hero && orbits && !reducedMotion.matches) {
    let parallaxRaf = 0;
    const applyParallax = () => {
      parallaxRaf = 0;
      const y = window.scrollY;
      const max = hero.offsetHeight || 900;
      if (y > max + 120) return;
      const clamped = Math.max(0, Math.min(max, y));
      orbits.style.transform = `translate3d(0, ${(clamped * 0.08).toFixed(1)}px, 0) scale(${(1 + clamped * 0.00018).toFixed(4)})`;
      if (floatLeft) floatLeft.style.transform = `translate3d(0, ${(-clamped * 0.06).toFixed(1)}px, 0)`;
      if (floatRight) floatRight.style.transform = `translate3d(0, ${(-clamped * 0.09).toFixed(1)}px, 0)`;
      if (floatRightBottom) floatRightBottom.style.transform = `translate3d(0, ${(-clamped * 0.05).toFixed(1)}px, 0)`;
      if (floatBottom) floatBottom.style.transform = `translate3d(0, ${(-clamped * 0.045).toFixed(1)}px, 0)`;
    };
    window.addEventListener('scroll', () => {
      if (!parallaxRaf) parallaxRaf = requestAnimationFrame(applyParallax);
    }, { passive: true });
  }

  // 4. Gentle entrance on main visual stages (never stays hidden on fallback)
  const stageEls = Array.from(document.querySelectorAll('.showcase-panel, .story-visual, .download-card'));
  if (stageEls.length > 0 && !reducedMotion.matches && 'IntersectionObserver' in window) {
    root.classList.add('has-smooth-motion');
    stageEls.forEach((el) => el.classList.add('reveal-stage'));
    const markVisible = () => {
      const vh = window.innerHeight || 900;
      stageEls.forEach((el) => {
        if (!el.classList.contains('is-visible') && el.getBoundingClientRect().top < vh + 40) {
          el.classList.add('is-visible');
        }
      });
    };
    const stageObserver = new IntersectionObserver((entries, obs) => {
      entries.forEach((entry) => {
        if (entry.isIntersecting || entry.boundingClientRect.top < window.innerHeight) {
          entry.target.classList.add('is-visible');
          obs.unobserve(entry.target);
        }
      });
    }, { threshold: 0.02, rootMargin: '0px 0px 40px 0px' });
    stageEls.forEach((el) => stageObserver.observe(el));
    markVisible();
    window.addEventListener('scroll', markVisible, { passive: true });
    window.setTimeout(() => stageEls.forEach((el) => el.classList.add('is-visible')), 900);
  }

  // 5. Light / OLED Dark theme toggle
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
      const next = getRenderedScheme() === 'dark'
        ? 'Switch to light theme'
        : 'Switch to OLED dark theme';
      themeToggle.setAttribute('aria-label', next);
      themeToggle.setAttribute('title', next);
    }
  }

  applyScheme(root.getAttribute('data-theme'));

  if (themeToggle) {
    themeToggle.addEventListener('click', () => {
      const target = getRenderedScheme() === 'dark' ? 'light' : 'dark';
      applyScheme(target);
      try {
        localStorage.setItem(SCHEME_KEY, target);
      } catch {}
    });

    darkMedia.addEventListener('change', () => {
      if (!root.getAttribute('data-theme')) applyScheme(null);
    });

    window.addEventListener('storage', (event) => {
      if (event.key === SCHEME_KEY) {
        applyScheme(event.newValue === 'dark' || event.newValue === 'light' ? event.newValue : null);
      }
    });
  }

  // 6. Mobile navigation menu
  const menuToggle = document.querySelector('[data-menu-toggle]');
  const mobileMenu = document.querySelector('[data-mobile-menu]');

  if (menuToggle && mobileMenu && header) {
    const setMenuOpen = (open) => {
      menuToggle.setAttribute('aria-expanded', open ? 'true' : 'false');
      menuToggle.setAttribute('aria-label', open ? 'Close menu' : 'Open menu');
      header.classList.toggle('is-menu-open', open);
      document.body.classList.toggle('is-menu-open', open);
      if (open) mobileMenu.removeAttribute('hidden');
      else mobileMenu.setAttribute('hidden', '');
    };

    menuToggle.addEventListener('click', () => {
      setMenuOpen(menuToggle.getAttribute('aria-expanded') !== 'true');
    });

    mobileMenu.querySelectorAll('a').forEach((link) => {
      link.addEventListener('click', () => setMenuOpen(false));
    });

    document.addEventListener('keydown', (event) => {
      if (event.key === 'Escape' && menuToggle.getAttribute('aria-expanded') === 'true') {
        setMenuOpen(false);
        menuToggle.focus();
      }
    });

    window.matchMedia('(min-width: 820px)').addEventListener('change', (e) => {
      if (e.matches) setMenuOpen(false);
    });
  }

  // 7. Copy SHA-256 checksum
  const copyBtn = document.querySelector('[data-copy-checksum]');
  if (copyBtn) {
    let timer = 0;
    const idleLabel = copyBtn.querySelector('.copy-state--idle')?.textContent || 'Copy SHA-256';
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

  // 8. Interactive 10-palette Aura theme switcher
  const auraPicker = document.querySelector('[data-aura-picker]');
  if (auraPicker) {
    const keys = Array.from(auraPicker.querySelectorAll('[data-aura-choice]'));
    const labelEl = auraPicker.querySelector('[data-aura-name]');

    function selectAura(choice, { persist = true, focus = false } = {}) {
      const match = keys.find((k) => k.getAttribute('data-aura-choice') === choice);
      if (!match) return;
      root.dataset.aura = choice;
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

    selectAura(root.dataset.aura || 'eid-serenity', { persist: false });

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

  // 9. Accessible screen showcase tabs with smooth GPU sliding pill
  const showcase = document.querySelector('[data-showcase]');
  if (!showcase) return;

  const tablist = showcase.querySelector('[role="tablist"]');
  const tabPill = showcase.querySelector('[data-tab-pill]');
  const tabs = Array.from(showcase.querySelectorAll('[role="tab"]'));
  const panels = Array.from(showcase.querySelectorAll('[role="tabpanel"]'));
  const captions = Array.from(showcase.querySelectorAll('[data-caption]'));
  if (!tablist || tabs.length === 0 || panels.length === 0) return;

  let activeIndex = Math.max(0, tabs.findIndex((t) => t.getAttribute('aria-selected') === 'true'));

  function positionPill(index) {
    if (!tabPill) return;
    const tab = tabs[index];
    if (!tab) return;
    const scaleX = tab.offsetWidth / 100;
    tabPill.style.transform = `translate3d(${tab.offsetLeft}px, 0, 0) scaleX(${scaleX.toFixed(4)})`;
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

    positionPill(index);
    if (focusTab) tabs[index].focus();

    const activeTab = tabs[index];
    const left = activeTab.offsetLeft;
    const right = left + activeTab.offsetWidth;
    if (left < tablist.scrollLeft) tablist.scrollLeft = left;
    else if (right > tablist.scrollLeft + tablist.clientWidth) {
      tablist.scrollLeft = right - tablist.clientWidth;
    }
  }

  tabs.forEach((tab, i) => tab.addEventListener('click', () => selectTab(i)));

  tablist.addEventListener('keydown', (event) => {
    let next = activeIndex;
    if (event.key === 'ArrowRight') next = (activeIndex + 1) % tabs.length;
    else if (event.key === 'ArrowLeft') next = (activeIndex - 1 + tabs.length) % tabs.length;
    else if (event.key === 'Home') next = 0;
    else if (event.key === 'End') next = tabs.length - 1;
    else return;
    event.preventDefault();
    selectTab(next, { focusTab: true });
  });

  if (tabPill) {
    positionPill(activeIndex);
    requestAnimationFrame(() => {
      positionPill(activeIndex);
      tablist.classList.add('has-pill');
    });
    if (document.fonts && document.fonts.ready) {
      document.fonts.ready.then(() => positionPill(activeIndex)).catch(() => {});
    }
    window.addEventListener('load', () => positionPill(activeIndex), { once: true });
    let resizeTimer = 0;
    window.addEventListener('resize', () => {
      window.clearTimeout(resizeTimer);
      resizeTimer = window.setTimeout(() => positionPill(activeIndex), 80);
    }, { passive: true });
  }
})();
