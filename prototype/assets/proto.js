/* 清流串口 · 原型交互脚本（零依赖、离线可用） */
(function () {
  'use strict';
  var ICONS = {
    bluetooth: '<path d="M7 7l10 10-5 5V2l5 5L7 17"/>',
    'bluetooth-off': '<path d="M3 3l18 18M7 7l10 10-5 5V2l5 5-4 4"/>',
    ble: '<circle cx="12" cy="12" r="2"/><path d="M7.8 7.8a6 6 0 0 0 0 8.4M16.2 7.8a6 6 0 0 1 0 8.4M4.9 4.9a10 10 0 0 0 0 14.2M19.1 4.9a10 10 0 0 1 0 14.2"/>',
    radio: '<circle cx="12" cy="12" r="2"/><path d="M7.8 7.8a6 6 0 0 0 0 8.4M16.2 7.8a6 6 0 0 1 0 8.4M4.9 4.9a10 10 0 0 0 0 14.2M19.1 4.9a10 10 0 0 1 0 14.2"/>',
    search: '<circle cx="11" cy="11" r="7"/><path d="M16.6 16.6 21 21"/>',
    scan: '<path d="M4 8V5a1 1 0 0 1 1-1h3M16 4h3a1 1 0 0 1 1 1v3M20 16v3a1 1 0 0 1-1 1h-3M8 20H5a1 1 0 0 1-1-1v-3M4 12h16"/>',
    sliders: '<path d="M4 6h9M17 6h3M4 12h3M11 12h9M4 18h11M19 18h1"/><circle cx="15" cy="6" r="2"/><circle cx="8" cy="12" r="2"/><circle cx="16" cy="18" r="2"/>',
    'chevron-right': '<path d="m9 5 7 7-7 7"/>',
    'chevron-left': '<path d="m15 5-7 7 7 7"/>',
    'chevron-down': '<path d="m5 9 7 7 7-7"/>',
    'chevron-up': '<path d="m5 15 7-7 7 7"/>',
    more: '<circle cx="5" cy="12" r="1.4" fill="currentColor" stroke="none"/><circle cx="12" cy="12" r="1.4" fill="currentColor" stroke="none"/><circle cx="19" cy="12" r="1.4" fill="currentColor" stroke="none"/>',
    'more-vertical': '<circle cx="12" cy="5" r="1.4" fill="currentColor" stroke="none"/><circle cx="12" cy="12" r="1.4" fill="currentColor" stroke="none"/><circle cx="12" cy="19" r="1.4" fill="currentColor" stroke="none"/>',
    star: '<path d="M12 3.6l2.55 5.17 5.7.83-4.13 4.02.98 5.68L12 16.62 6.9 19.3l.98-5.68L3.75 9.6l5.7-.83z"/>',
    'star-filled': '<path d="M12 3.6l2.55 5.17 5.7.83-4.13 4.02.98 5.68L12 16.62 6.9 19.3l.98-5.68L3.75 9.6l5.7-.83z" fill="currentColor" stroke="none"/>',
    send: '<path d="M21 3 10.5 13.5M21 3l-6.5 18-4-7.5L3 9.5z"/>',
    stop: '<rect x="6" y="6" width="12" height="12" rx="2.2" fill="currentColor" stroke="none"/>',
    play: '<path d="M8 5v14l11-7z" fill="currentColor" stroke="none"/>',
    pause: '<rect x="7" y="5" width="3.5" height="14" rx="1" fill="currentColor" stroke="none"/><rect x="13.5" y="5" width="3.5" height="14" rx="1" fill="currentColor" stroke="none"/>',
    trash: '<path d="M4 7h16M10 11v6M14 11v6M6 7l1 12a2 2 0 0 0 2 2h6a2 2 0 0 0 2-2l1-12M9 7V4h6v3"/>',
    shield: '<path d="M12 3l7 3v5c0 4.6-2.9 8.3-7 10-4.1-1.7-7-5.4-7-10V6z"/>',
    'shield-check': '<path d="M12 3l7 3v5c0 4.6-2.9 8.3-7 10-4.1-1.7-7-5.4-7-10V6z"/><path d="m9 12 2 2 4-4"/>',
    alert: '<path d="M10.3 4.2 2.9 17a2 2 0 0 0 1.7 3h14.8a2 2 0 0 0 1.7-3L13.7 4.2a2 2 0 0 0-3.4 0zM12 9v4M12 17h.01"/>',
    info: '<circle cx="12" cy="12" r="9"/><path d="M12 11v5M12 7.8h.01"/>',
    check: '<path d="m5 12.5 4.5 4.5L19 7.5"/>',
    x: '<path d="M6 6l12 12M18 6 6 18"/>',
    plus: '<path d="M12 5v14M5 12h14"/>',
    minus: '<path d="M5 12h14"/>',
    edit: '<path d="M4 20h4l11-11a2.8 2.8 0 0 0-4-4L4 16zM13.5 6.5l4 4"/>',
    download: '<path d="M12 3v12m0 0 4.5-4.5M12 15l-4.5-4.5M4 19v1a1 1 0 0 0 1 1h14a1 1 0 0 0 1-1v-1"/>',
    upload: '<path d="M12 16V4m0 0 4.5 4.5M12 4 7.5 8.5M4 19v1a1 1 0 0 0 1 1h14a1 1 0 0 0 1-1v-1"/>',
    share: '<circle cx="18" cy="5" r="2.5"/><circle cx="6" cy="12" r="2.5"/><circle cx="18" cy="19" r="2.5"/><path d="m8.2 10.8 7.6-4.4M8.2 13.2l7.6 4.4"/>',
    'file-text': '<path d="M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8zM14 3v5h5M9 13h6M9 17h6"/>',
    'file-code': '<path d="M14 3H7a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8zM14 3v5h5M10 12l-2 2.5 2 2.5M14 12l2 2.5-2 2.5"/>',
    clock: '<circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/>',
    timer: '<circle cx="12" cy="13" r="8"/><path d="M12 9v4l2.5 1.5M9 2h6M12 2v3"/>',
    repeat: '<path d="M17 2l3 3-3 3M4 11V9a4 4 0 0 1 4-4h12M7 22l-3-3 3-3M20 13v2a4 4 0 0 1-4 4H4"/>',
    cpu: '<rect x="7" y="7" width="10" height="10" rx="2"/><rect x="10" y="10" width="4" height="4"/><path d="M9 3v4M15 3v4M9 17v4M15 17v4M3 9h4M3 15h4M17 9h4M17 15h4"/>',
    'wifi-off': '<path d="M3 3l18 18M8.5 16.5a5 5 0 0 1 7 0M5.5 13.2a10 10 0 0 1 3.6-2.3M2.5 9.4a15 15 0 0 1 5-3.1M18.5 10.2a15 15 0 0 0-3.6-2.5M21.5 9.4a18 18 0 0 0-2.6-2M12 20h.01"/>',
    lock: '<rect x="4.5" y="10.5" width="15" height="10" rx="2.5"/><path d="M8 10.5V7.5a4 4 0 0 1 8 0v3"/>',
    copy: '<rect x="9" y="9" width="11" height="11" rx="2"/><path d="M5 15H4a2 2 0 0 1-2-2V4a2 2 0 0 1 2-2h9a2 2 0 0 1 2 2v1"/>',
    refresh: '<path d="M20 11a8 8 0 0 0-14.3-4.3L4 8.5M4 4v4.5h4.5M4 13a8 8 0 0 0 14.3 4.3L20 15.5M20 20v-4.5h-4.5"/>',
    link: '<path d="M10 13.5a4 4 0 0 0 5.7 0l3-3a4 4 0 0 0-5.7-5.7l-1.2 1.2M14 10.5a4 4 0 0 0-5.7 0l-3 3a4 4 0 0 0 5.7 5.7l1.2-1.2"/>',
    unlink: '<path d="M9 15l-2.5 2.5a4 4 0 0 1-5.7-5.7L3.5 9M15 9l2.5-2.5a4 4 0 0 1 5.7 5.7L20.5 15M4 4l16 16"/>',
    filter: '<path d="M4 6h16M7 12h10M10 18h4"/>',
    book: '<path d="M4 5a2 2 0 0 1 2-2h13v16H6a2 2 0 0 0-2 2zM4 19a2 2 0 0 0 2 2h13v-2M8 7h7M8 11h5"/>',
    tag: '<path d="M3 12V4a1 1 0 0 1 1-1h8l9 9-9 9z"/><circle cx="7.5" cy="7.5" r="1.4"/>',
    user: '<circle cx="12" cy="8" r="4"/><path d="M4.5 21a7.5 7.5 0 0 1 15 0"/>',
    'map-pin': '<path d="M12 21s7-6.2 7-11.5a7 7 0 1 0-14 0C5 14.8 12 21 12 21z"/><circle cx="12" cy="9.5" r="2.5"/>',
    flask: '<path d="M9 3h6M10 3v6.5L4.8 18.6A2 2 0 0 0 6.5 21h11a2 2 0 0 0 1.7-2.4L14 9.5V3M7.5 15h9"/>',
    history: '<path d="M3.5 12a8.5 8.5 0 1 0 2.6-6.1L3.5 8.5M3.5 4v4.5H8M12 7.5V12l3 2"/>',
    folder: '<path d="M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"/>',
    activity: '<path d="M3 12h4l2.5-7 5 14 2.5-7h4"/>',
    zap: '<path d="M13 2 4 14h7l-1 8 9-12h-7z"/>',
    siren: '<path d="M7 18v-6a5 5 0 0 1 10 0v6M4 18h16v3H4zM12 2v2M4.9 5.9l1.5 1.5M19.1 5.9l-1.5 1.5M12 11v3"/>',
    grid: '<rect x="4" y="4" width="7" height="7" rx="2"/><rect x="13" y="4" width="7" height="7" rx="2"/><rect x="4" y="13" width="7" height="7" rx="2"/><rect x="13" y="13" width="7" height="7" rx="2"/>',
    'arrow-right': '<path d="M4 12h16m0 0-6-6m6 6-6 6"/>',
    'arrow-left': '<path d="M20 12H4m0 0 6-6m-6 6 6 6"/>',
    'check-circle': '<circle cx="12" cy="12" r="9"/><path d="m8 12.3 2.6 2.6L16 9.5"/>',
    'x-circle': '<circle cx="12" cy="12" r="9"/><path d="m9 9 6 6M15 9l-6 6"/>',
    eye: '<path d="M2 12s3.6-7 10-7 10 7 10 7-3.6 7-10 7-10-7-10-7z"/><circle cx="12" cy="12" r="3"/>',
    layers: '<path d="m12 2 9 5-9 5-9-5zM3 12l9 5 9-5M3 17l9 5 9-5"/>',
    gauge: '<path d="M12 14l4-4M4.5 19a9 9 0 1 1 15 0"/><circle cx="12" cy="14" r="1.2" fill="currentColor" stroke="none"/>',
    droplet: '<path d="M12 2.8s6.5 7.2 6.5 11.7a6.5 6.5 0 0 1-13 0C5.5 10 12 2.8 12 2.8z"/>',
    plug: '<path d="M9 2v6M15 2v6M6 8h12v3a6 6 0 0 1-12 0zM12 17v5"/>',
    power: '<path d="M12 3v9M6.3 6.3a8 8 0 1 0 11.4 0"/>',
    'signal': '<path d="M5 20v-4M10 20v-7M15 20V9M20 20V4"/>',
    hash: '<path d="M5 9h14M5 15h14M10 3 8 21M16 3l-2 18"/>',
    terminal: '<path d="m4 17 6-5-6-5M12 19h8"/>',
    list: '<path d="M8 6h12M8 12h12M8 18h12M4 6h.01M4 12h.01M4 18h.01"/>',
    settings: '<circle cx="12" cy="12" r="3.2"/><path d="M19.4 15a1.6 1.6 0 0 0 .3 1.8l.1.1a2 2 0 1 1-2.8 2.8l-.1-.1a1.6 1.6 0 0 0-1.8-.3 1.6 1.6 0 0 0-1 1.5V21a2 2 0 1 1-4 0v-.2a1.6 1.6 0 0 0-1-1.5 1.6 1.6 0 0 0-1.8.3l-.1.1a2 2 0 1 1-2.8-2.8l.1-.1a1.6 1.6 0 0 0 .3-1.8 1.6 1.6 0 0 0-1.5-1H3a2 2 0 1 1 0-4h.2a1.6 1.6 0 0 0 1.5-1 1.6 1.6 0 0 0-.3-1.8l-.1-.1a2 2 0 1 1 2.8-2.8l.1.1a1.6 1.6 0 0 0 1.8.3h.1a1.6 1.6 0 0 0 1-1.5V3a2 2 0 1 1 4 0v.2a1.6 1.6 0 0 0 1 1.5 1.6 1.6 0 0 0 1.8-.3l.1-.1a2 2 0 1 1 2.8 2.8l-.1.1a1.6 1.6 0 0 0-.3 1.8v.1a1.6 1.6 0 0 0 1.5 1H21a2 2 0 1 1 0 4h-.2a1.6 1.6 0 0 0-1.4 1z"/>',
    clipboard: '<rect x="5" y="4" width="14" height="17" rx="2.5"/><path d="M9 4V3h6v1M9 10h6M9 14h6M9 18h3"/>',
    save: '<path d="M5 3h11l3 3v13a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2zM7 3v6h8V3M7 21v-7h10v7"/>',
    external: '<path d="M14 4h6v6M20 4l-9 9M10 5H6a2 2 0 0 0-2 2v11a2 2 0 0 0 2 2h11a2 2 0 0 0 2-2v-4"/>',
    'circle': '<circle cx="12" cy="12" r="8.5"/>',
    'circle-dot': '<circle cx="12" cy="12" r="8.5"/><circle cx="12" cy="12" r="2" fill="currentColor" stroke="none"/>',
    'flask-check': '<path d="M9 3h6M10 3v6.5L4.8 18.6A2 2 0 0 0 6.5 21h11a2 2 0 0 0 1.7-2.4L14 9.5V3M8.5 16l2.2 2.2L15 14"/>',
    'rotate-ccw': '<path d="M3 4v6h6M3.5 10a9 9 0 1 1 1.4 8"/>',
    'navigation': '<path d="M3 11l18-8-8 18-2.5-7.5z"/>',
    'help': '<circle cx="12" cy="12" r="9"/><path d="M9.4 9.2a2.8 2.8 0 1 1 4.4 2.3c-.9.6-1.8 1.2-1.8 2.5M12 17.2h.01"/>',
    'radar-none': '<circle cx="11" cy="11" r="7"/><path d="M16.6 16.6 21 21M8.5 11h5"/>'
  };
  function hydrateIcons(root) {
    (root || document).querySelectorAll('i[data-icon]').forEach(function (el) {
      var name = el.getAttribute('data-icon');
      var inner = ICONS[name] || ICONS.circle;
      var svgNS = 'http://www.w3.org/2000/svg';
      var svg = document.createElementNS(svgNS, 'svg');
      var cls = el.getAttribute('class') || '';
      svg.setAttribute('class', (cls.indexOf('ic') >= 0 ? cls : ('ic ' + cls).trim()));
      svg.setAttribute('viewBox', '0 0 24 24');
      svg.setAttribute('fill', 'none');
      svg.setAttribute('stroke', 'currentColor');
      svg.setAttribute('stroke-width', el.getAttribute('data-stroke') || '1.8');
      svg.setAttribute('stroke-linecap', 'round');
      svg.setAttribute('stroke-linejoin', 'round');
      svg.setAttribute('aria-hidden', 'true');
      svg.innerHTML = inner;
      el.replaceWith(svg);
    });
  }
  window.hydrateIcons = hydrateIcons;

  // switches
  document.addEventListener('click', function (e) {
    var sw = e.target.closest && e.target.closest('.switch');
    if (!sw || sw.disabled) return;
    var v = sw.getAttribute('aria-checked') === 'true';
    sw.setAttribute('aria-checked', String(!v));
    sw.dispatchEvent(new CustomEvent('switchchange', { bubbles: true, detail: { checked: !v } }));
  });

  // sheets
  function openLayer(id) {
    var el = typeof id === 'string' ? document.getElementById(id) : id;
    if (!el) return;
    el.classList.add('open');
    el.setAttribute('aria-hidden', 'false');
  }
  function closeLayer(el) {
    if (!el) return;
    el.classList.remove('open');
    el.setAttribute('aria-hidden', 'true');
  }
  window.openSheet = openLayer;
  window.closeSheet = closeLayer;
  document.addEventListener('click', function (e) {
    var o = e.target.closest && e.target.closest('[data-open-sheet]');
    if (o) { e.preventDefault(); openLayer(o.getAttribute('data-open-sheet')); return; }
    var c = e.target.closest && e.target.closest('[data-close-sheet]');
    if (c) { e.preventDefault(); closeLayer(c.closest('.sheet-layer')); return; }
    if (e.target.classList && e.target.classList.contains('scrim')) closeLayer(e.target.closest('.sheet-layer'));
  });
  document.addEventListener('keydown', function (e) {
    if (e.key === 'Escape') document.querySelectorAll('.sheet-layer.open').forEach(closeLayer);
  });

  // toast
  var toastTimer = null;
  window.toast = function (msg, opts) {
    opts = opts || {};
    var t = document.querySelector('.toast');
    if (!t) return;
    t.textContent = msg;
    t.classList.toggle('top', !!opts.top);
    t.classList.add('show');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(function () { t.classList.remove('show'); }, opts.ms || 2300);
  };

  // exclusive chip/seg groups: buttons with data-group inside a [data-group-wrap] or auto by parent
  document.addEventListener('click', function (e) {
    var b = e.target.closest && e.target.closest('[data-toggle-group] button');
    if (!b || b.disabled) return;
    var wrap = b.closest('[data-toggle-group]');
    if (wrap.getAttribute('data-multi') === 'true') {
      b.classList.toggle('active');
    } else {
      wrap.querySelectorAll('button').forEach(function (x) { x.classList.remove('active'); x.setAttribute('aria-pressed', 'false'); });
      b.classList.add('active'); b.setAttribute('aria-pressed', 'true');
    }
    wrap.dispatchEvent(new CustomEvent('groupchange', { bubbles: true, detail: { button: b, value: b.getAttribute('data-value') || b.textContent.trim() } }));
  });

  // query helper
  window.QS = new URLSearchParams(location.search);

  // hold-to-confirm buttons
  window.bindHoldButton = function (btn, onComplete, holdMs) {
    if (!btn) return;
    holdMs = holdMs || 1400;
    var fill = btn.querySelector('.hold-fill');
    var label = btn.querySelector('.hold-text');
    var original = label ? label.textContent : '';
    var raf = null, start = 0, active = false;
    function tick(ts) {
      if (!active) return;
      if (!start) start = ts;
      var p = Math.min(1, (ts - start) / holdMs);
      if (fill) fill.style.width = (p * 100) + '%';
      if (p >= 1) {
        active = false; btn.classList.remove('holding');
        if (fill) fill.style.width = '100%';
        setTimeout(function () { if (fill) fill.style.width = '0%'; if (label) label.textContent = original; }, 180);
        onComplete && onComplete();
        return;
      }
      raf = requestAnimationFrame(tick);
    }
    function begin(e) {
      if (btn.disabled) return;
      e.preventDefault();
      active = true; start = 0;
      btn.classList.add('holding');
      if (label) label.textContent = '继续按住…';
      raf = requestAnimationFrame(tick);
    }
    function end() {
      if (!active) return;
      active = false; cancelAnimationFrame(raf);
      if (fill) fill.style.width = '0%';
      if (label) label.textContent = original;
      btn.classList.remove('holding');
    }
    btn.addEventListener('pointerdown', begin);
    btn.addEventListener('pointerup', end);
    btn.addEventListener('pointercancel', end);
    btn.addEventListener('pointerleave', end);
    btn.addEventListener('contextmenu', function (e) { e.preventDefault(); });
    btn.addEventListener('keydown', function (e) {
      if ((e.key === ' ' || e.key === 'Enter') && !e.repeat && !active) { e.preventDefault(); begin(e); }
    });
    btn.addEventListener('keyup', function (e) { if (e.key === ' ' || e.key === 'Enter') end(); });
  };

  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', function () { hydrateIcons(); });
  else hydrateIcons();
})();
