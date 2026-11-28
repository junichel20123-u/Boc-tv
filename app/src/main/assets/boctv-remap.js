/* Boc-tv — correção de L2/R2 (gatilhos) para o Better xCloud / navegadores Chromium.
 * Intercepta navigator.getGamepads() e devolve um gamepad "standard" corrigido pelo perfil.
 * Trocar de perfil pelo controle: segure View + Menu por 1,5 s.
 */
(function () {
  'use strict';
  var CONFIG = /*BOCTV_CONFIG*/{"perfil":"auto","calib":null}/*FIM*/;
  var VERSION = '0.5';
  var G = typeof window !== 'undefined' ? window : globalThis;
  if (G.__bocTvRemap) return;
  var NavProto = G.Navigator && G.Navigator.prototype;
  if (!NavProto || typeof NavProto.getGamepads !== 'function') return;
  var nativeGet = NavProto.getGamepads;

  var PERFIS = ['auto', 'padrao', 'z-rz-menos1', 'z-rz-0a1', 'rx-ry-gatilho', 'so-botao', 'calibrado', 'desligado'];
  var NOMES = {
    'auto': 'Automático',
    'padrao': 'Padrão (LTRIGGER/RTRIGGER ou BRAKE/GAS)',
    'z-rz-menos1': 'Z/RZ como gatilho (repouso −1)',
    'z-rz-0a1': 'Z/RZ como gatilho (0 a 1)',
    'rx-ry-gatilho': 'RX/RY como gatilho',
    'so-botao': 'Só botão (digital)',
    'calibrado': 'Calibrado no app Boc-tv',
    'desligado': 'Desligado (sem correção)'
  };
  // Perfis do usuário (criados no app Boc-tv): entram antes de "calibrado"
  var MEUS = (CONFIG.meus || []).filter(function (m) { return m && /^meu-/.test(m.id) && m.l2 && m.r2; });
  MEUS.forEach(function (m) {
    PERFIS.splice(PERFIS.indexOf('calibrado'), 0, m.id);
    NOMES[m.id] = m.nome || m.id;
  });
  var STORE_KEY = 'boctv.perfil';
  var DEAD = 0.03, PRESS = 0.1, HOLD_MS = 1500;

  function now() { return (G.performance && G.performance.now) ? G.performance.now() : Date.now(); }

  // O perfil escolhido pelo overlay vale até um script com perfil inicial diferente ser colado.
  function loadPerfil() {
    try {
      var s = JSON.parse(G.localStorage.getItem(STORE_KEY) || 'null');
      if (s && s.base === CONFIG.perfil && PERFIS.indexOf(s.p) >= 0) return s.p;
    } catch (e) { /* sem localStorage */ }
    return PERFIS.indexOf(CONFIG.perfil) >= 0 ? CONFIG.perfil : 'auto';
  }
  function savePerfil(p) {
    try { G.localStorage.setItem(STORE_KEY, JSON.stringify({ p: p, base: CONFIG.perfil })); } catch (e) { /* ignora */ }
  }

  var st = {
    perfil: loadPerfil(),
    first: {},        // primeiro valor visto de cada eixo, por gamepad (repouso)
    minSeen: {},      // menor valor visto de cada eixo, por gamepad
    holdSince: null,
    menu: false, sel: 0, suppress: false, prevBtn: {},
    lastL2: 0, lastR2: 0, toastUntil: 0, shownToast: false, lastDraw: 0,
    lastOn: null
  };

  function keyOf(g) { return g.index + '|' + g.id; }
  // value tem prioridade: gatilhos analógicos ficam pressed=true já em ~0,1.
  function bval(b) { if (!b) return 0; var v = +b.value || 0; return v > 0 ? v : (b.pressed ? 1 : 0); }

  function track(g) {
    var k = keyOf(g);
    var f = st.first[k], m = st.minSeen[k];
    if (!f) { f = st.first[k] = []; m = st.minSeen[k] = []; }
    for (var i = 0; i < g.axes.length; i++) {
      var v = +g.axes[i] || 0;
      if (f[i] === undefined) f[i] = v;
      if (m[i] === undefined || v < m[i]) m[i] = v;
    }
    return k;
  }

  /** Converte o eixo bruto em 0..1. repouso: -1, 0 ou 'auto' (pelo menor valor já visto). */
  function axisToTrigger(g, k, i, repouso) {
    if (i == null || i >= g.axes.length) return 0;
    var v = +g.axes[i] || 0;
    var r = repouso;
    if (r === 'auto' || r === undefined) r = (st.minSeen[k][i] < -0.5) ? -1 : 0;
    var out = r === -1 ? (v + 1) / 2 : Math.max(0, v);
    out = Math.min(1, Math.max(0, out));
    return out < DEAD ? 0 : out;
  }

  /** Descreve de onde vêm L2, R2 e o analógico direito para o perfil atual. */
  function spec(perfil, g, k) {
    var f = st.first[k] || [];
    switch (perfil) {
      case 'z-rz-menos1': return { l2: { t: 'eixo', i: 4, r: -1 }, r2: { t: 'eixo', i: 5, r: -1 } };
      case 'z-rz-0a1': return { l2: { t: 'eixo', i: 4, r: 0 }, r2: { t: 'eixo', i: 5, r: 0 } };
      case 'rx-ry-gatilho': return { l2: { t: 'eixo', i: 2, r: 'auto' }, r2: { t: 'eixo', i: 3, r: 'auto' }, rs: { x: 4, y: 5 } };
      case 'so-botao': return { l2: { t: 'botao', i: 6, digital: true }, r2: { t: 'botao', i: 7, digital: true } };
      case 'calibrado':
        return CONFIG.calib ? fromConfig(CONFIG.calib) : {};
      case 'auto': {
        if (g.axes.length >= 6 && f[4] < -0.9 && f[5] < -0.9) return spec('z-rz-menos1', g, k);
        if (g.axes.length >= 6 && f[2] < -0.9 && f[3] < -0.9) return spec('rx-ry-gatilho', g, k);
        return {};
      }
      default: {
        for (var m = 0; m < MEUS.length; m++) if (MEUS[m].id === perfil) return fromConfig(MEUS[m]);
        return {};
      }
    }
  }

  /** Perfil descrito como {l2:{tipo,indice,repouso,digital}, r2, direito:{x,y}} (calibração ou perfil do usuário). */
  function fromConfig(c) {
    var conv = function (s) {
      if (!s) return null;
      return s.tipo === 'eixo' ? { t: 'eixo', i: s.indice, r: s.repouso === -1 ? -1 : (s.repouso === 0 ? 0 : 'auto') }
                               : { t: 'botao', i: s.indice, digital: !!s.digital };
    };
    var o = { l2: conv(c.l2), r2: conv(c.r2) };
    if (c.direito && c.direito.x != null && c.direito.y != null) o.rs = { x: c.direito.x, y: c.direito.y };
    return o;
  }

  function source(s, g, k, fallbackBtn) {
    var digital = bval(g.buttons[fallbackBtn]);
    if (!s) return digital;
    if (s.t === 'eixo') return Math.max(axisToTrigger(g, k, s.i, s.r), digital);
    var v = bval(g.buttons[s.i]);
    return s.digital ? (v >= 0.5 ? 1 : 0) : v;
  }

  function btn(v) { return { pressed: v > PRESS, touched: v > 0, value: v }; }

  function fix(g) {
    var k = track(g);
    var sp = spec(st.perfil, g, k);
    var axes = [+g.axes[0] || 0, +g.axes[1] || 0, +g.axes[2] || 0, +g.axes[3] || 0];
    if (sp.rs) {
      axes[2] = sp.rs.x < g.axes.length ? +g.axes[sp.rs.x] || 0 : 0;
      axes[3] = sp.rs.y < g.axes.length ? +g.axes[sp.rs.y] || 0 : 0;
    }
    var n = Math.max(17, g.buttons.length), buttons = [];
    for (var i = 0; i < n; i++) {
      var b = g.buttons[i];
      buttons.push(b ? { pressed: !!b.pressed, touched: !!(b.touched || b.pressed), value: +b.value || 0 } : btn(0));
    }
    var l2 = source(sp.l2, g, k, 6), r2 = source(sp.r2, g, k, 7);
    buttons[6] = btn(l2);
    buttons[7] = btn(r2);
    st.lastL2 = l2; st.lastR2 = r2;
    return wrap(g, axes, buttons);
  }

  function wrap(g, axes, buttons) {
    return {
      id: g.id, index: g.index, connected: g.connected, timestamp: g.timestamp,
      mapping: 'standard', axes: axes, buttons: buttons,
      vibrationActuator: g.vibrationActuator, hapticActuators: g.hapticActuators,
      bocTv: true
    };
  }

  function neutral(g) {
    var buttons = [];
    for (var i = 0; i < Math.max(17, g.buttons.length); i++) buttons.push(btn(0));
    return wrap(g, [0, 0, 0, 0], buttons);
  }

  // ---------- overlay de troca de perfil ----------

  function edge(gi, i, pressed) {
    var key = gi + ':' + i, was = !!st.prevBtn[key];
    st.prevBtn[key] = pressed;
    return pressed && !was;
  }

  function handleMenu(list) {
    var t = now(), comboNow = false, anyPressed = false;
    for (var j = 0; j < list.length; j++) {
      var g = list[j];
      if (!g) continue;
      var p = function (i) { return bval(g.buttons[i]) > 0.5; };
      if (p(8) && p(9)) comboNow = true;
      for (var b = 0; b < g.buttons.length; b++) if (p(b)) anyPressed = true;
      if (st.menu) {
        var prev = edge(j, 4, p(4)) | edge(j, 14, p(14));
        var next = edge(j, 5, p(5)) | edge(j, 15, p(15));
        var ok = edge(j, 0, p(0)), cancel = edge(j, 1, p(1));
        if (prev) st.sel = (st.sel + PERFIS.length - 1) % PERFIS.length;
        if (next) st.sel = (st.sel + 1) % PERFIS.length;
        if (ok) { setPerfil(PERFIS[st.sel]); closeMenu(); }
        else if (cancel) closeMenu();
      }
    }
    if (!st.menu) {
      if (comboNow) {
        if (st.holdSince === null) st.holdSince = t;
        else if (t - st.holdSince >= HOLD_MS) openMenu();
      } else st.holdSince = null;
    }
    if (st.suppress && !st.menu && !anyPressed) st.suppress = false;
  }

  function openMenu() {
    st.menu = true; st.suppress = true; st.holdSince = null;
    st.sel = Math.max(0, PERFIS.indexOf(st.perfil));
    st.prevBtn = {};
    // Marca os botões já pressionados para não disparar ao abrir.
    try {
      var l = nativeGet.call(G.navigator);
      for (var j = 0; j < l.length; j++) if (l[j]) for (var b = 0; b < l[j].buttons.length; b++) st.prevBtn[j + ':' + b] = bval(l[j].buttons[b]) > 0.5;
    } catch (e) { /* ignora */ }
  }
  function closeMenu() { st.menu = false; st.toastUntil = now() + 3000; }

  var box = null;
  function draw(force) {
    if (typeof document === 'undefined' || !document.body) return;
    var t = now();
    if (!force && t - st.lastDraw < 100) return;
    st.lastDraw = t;
    var visible = st.menu || t < st.toastUntil;
    if (!box) {
      if (!visible) return;
      box = document.createElement('div');
      box.style.cssText = 'position:fixed;top:16px;right:16px;z-index:2147483647;background:rgba(16,24,38,.94);color:#e8eef4;' +
        'font:15px/1.4 sans-serif;padding:12px 16px;border-radius:10px;border:2px solid #2e7dd7;min-width:280px;pointer-events:none';
      document.body.appendChild(box);
    }
    box.style.display = visible ? 'block' : 'none';
    if (!visible) return;
    var bar = function (v) { return '<span style="display:inline-block;width:120px;height:10px;background:#1c2635;border-radius:5px;vertical-align:middle">' +
      '<span style="display:block;height:10px;width:' + Math.round(v * 120) + 'px;background:#ffb74d;border-radius:5px"></span></span> ' + v.toFixed(2); };
    var html = '<b>Boc-tv</b> — correção L2/R2<br>';
    if (st.menu) {
      for (var i = 0; i < PERFIS.length; i++) {
        var on = i === st.sel;
        html += '<div style="padding:2px 6px;border-radius:4px;' + (on ? 'background:#2e7dd7' : '') + '">' +
          (PERFIS[i] === st.perfil ? '● ' : '○ ') + NOMES[PERFIS[i]] + (PERFIS[i] === 'calibrado' && !CONFIG.calib ? ' (sem calibração)' : '') + '</div>';
      }
      html += '<div style="color:#9aa7b4;font-size:13px;margin-top:6px">LB/RB ou ←/→ escolhem · A confirma · B cancela</div>';
    } else {
      html += 'Perfil: ' + NOMES[st.perfil] + '<br>';
    }
    html += 'L2 ' + bar(st.lastL2) + '<br>R2 ' + bar(st.lastR2);
    box.innerHTML = html;
  }

  // ---------- ponte com o app Boc-tv (mini launcher, via acessibilidade) ----------
  // Controles invisíveis na página: o serviço de acessibilidade do Boc-tv lê o estado e "clica"
  // neles. Assim o mini launcher liga/desliga a correção e troca o perfil sem rede.

  function setPerfil(p) {
    if (PERFIS.indexOf(p) < 0) return;
    if (p !== 'desligado') st.lastOn = p;
    st.perfil = p;
    savePerfil(p);
    st.toastUntil = now() + 2500;
    syncBridge();
    try { draw(true); } catch (e) { /* ignora */ }
  }
  function toggle() {
    if (st.perfil === 'desligado') setPerfil(st.lastOn || (CONFIG.perfil !== 'desligado' ? CONFIG.perfil : 'auto'));
    else { st.lastOn = st.perfil; setPerfil('desligado'); }
  }
  function step(dir) {
    var list = PERFIS.filter(function (p) { return p !== 'desligado'; });
    var i = list.indexOf(st.perfil);
    setPerfil(list[(i < 0 ? 0 : i + dir + list.length) % list.length]);
  }
  function stateText() {
    return 'boctv-estado perfil=' + st.perfil + ' ativo=' + (st.perfil === 'desligado' ? 0 : 1) + ' v=' + VERSION;
  }

  var bridge = null;
  function syncBridge() {
    if (!bridge) return;
    var t = stateText();
    bridge.status.setAttribute('aria-label', t);
    bridge.status.textContent = t;
  }
  function ensureBridge() {
    if (typeof document === 'undefined' || !document.body) return;
    if (bridge && bridge.root.isConnected) {
      // texto colocado pelo serviço (ACTION_SET_TEXT) = id do perfil
      var v = (bridge.input.value || '').trim();
      if (v) { bridge.input.value = ''; setPerfil(v); }
      return;
    }
    var root = document.createElement('div');
    root.setAttribute('data-boctv', '1');
    // visualmente escondido, mas presente na árvore de acessibilidade (display:none sairia dela)
    root.style.cssText = 'position:fixed;left:0;top:0;width:1px;height:1px;overflow:hidden;' +
      'clip-path:inset(50%);white-space:nowrap;z-index:2147483646';
    var status = document.createElement('div');
    status.setAttribute('role', 'status');
    root.appendChild(status);
    var mk = function (label, fn) {
      var b = document.createElement('button');
      b.type = 'button';
      b.tabIndex = -1;
      b.setAttribute('aria-label', label);
      b.textContent = label;
      b.addEventListener('click', function (e) { e.preventDefault(); fn(); });
      root.appendChild(b);
    };
    mk('boctv-alternar', toggle);
    mk('boctv-proximo', function () { step(1); });
    mk('boctv-anterior', function () { step(-1); });
    var input = document.createElement('input');
    input.tabIndex = -1;
    input.setAttribute('aria-label', 'boctv-perfil');
    input.addEventListener('input', function () { var v = input.value.trim(); if (PERFIS.indexOf(v) >= 0) { input.value = ''; setPerfil(v); } });
    root.appendChild(input);
    document.body.appendChild(root);
    bridge = { root: root, status: status, input: input };
    syncBridge();
  }
  if (typeof document !== 'undefined') {
    if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', ensureBridge);
    else ensureBridge();
    setInterval(ensureBridge, 1500);
  }

  // ---------- patch ----------

  function patched() {
    var list = nativeGet.apply(this, arguments);
    if (!list) return list;
    handleMenu(list);
    var out = [], any = false;
    for (var i = 0; i < list.length; i++) {
      var g = list[i];
      if (!g) { out.push(null); continue; }
      any = true;
      if (st.menu || st.suppress) { fix(g); out.push(neutral(g)); }
      else if (st.perfil === 'desligado') out.push(g);
      else out.push(fix(g));
    }
    if (any && !st.shownToast) { st.shownToast = true; st.toastUntil = now() + 4000; }
    try { draw(); } catch (e) { /* nunca quebrar o jogo por causa do overlay */ }
    return out;
  }

  NavProto.getGamepads = patched;
  G.__bocTvRemap = {
    version: VERSION,
    perfis: PERFIS.slice(),
    nomes: NOMES,
    getPerfil: function () { return st.perfil; },
    setPerfil: function (p) { setPerfil(p); },
    toggle: toggle,
    nativeGetGamepads: nativeGet,
    isMenuOpen: function () { return st.menu; }
  };
})();
