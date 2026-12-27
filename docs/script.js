(() => {
  'use strict';

  // 1. Compact header Download link appears only after hero CTA scrolls out of view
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

  // 2. Accessible Interface Showcase tablist with compositor-only indicator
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
      indicator.style.setProperty('--ind-h', `${tab.offsetHeight}`);
    } else {
      indicator.style.setProperty('--ind-x', `${tab.offsetLeft}px`);
      indicator.style.setProperty('--ind-w', `${tab.offsetWidth}`);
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
        // Force style commit so opacity/transform transitions cleanly on rapid switching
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

    if (focusTab) {
      tabs[index].focus();
    }

    if (!desktopQuery.matches) {
      tabs[index].scrollIntoView({ block: 'nearest', inline: 'nearest' });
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

    if (event.key === nextKey) {
      next = (activeIndex + 1) % tabs.length;
    } else if (event.key === prevKey) {
      next = (activeIndex - 1 + tabs.length) % tabs.length;
    } else if (event.key === 'Home') {
      next = 0;
    } else if (event.key === 'End') {
      next = tabs.length - 1;
    } else {
      return;
    }

    event.preventDefault();
    selectTab(next, { focusTab: true });
  });

  panels.forEach((panel, i) => {
    panel.addEventListener('beforematch', () => selectTab(i));
  });

  // Enable compositor-transformed indicator once JS is active
  tablist.classList.add('has-js-indicator');
  updateIndicator(activeIndex);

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
