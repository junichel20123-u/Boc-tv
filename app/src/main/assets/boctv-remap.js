/* Boc-tv — correção de L2/R2 (gatilhos) para o Better xCloud / navegadores Chromium.
 * Intercepta navigator.getGamepads() e devolve um gamepad "standard" corrigido pelo perfil.
 * Mini launcher na página: segure a combinação (padrão View + Menu) por 1,5 s.
 * Layout: "xbox" (padrão) ou "nintendo" (controle em modo Switch: troca A↔B e X↔Y para as posições do Xbox).
 */
(function () {
  'use strict';
  var CONFIG = /*BOCTV_CONFIG*/{"perfil":"auto","calib":null}/*FIM*/;
  var VERSION = '0.7';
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
  var STORE_KEY = 'boctv.perfil', LAYOUT_KEY = 'boctv.layout';
  var LAYOUTS = { 'xbox': 'Xbox (padrão)', 'nintendo': 'Nintendo → Xbox' };
  var BASE_LAYOUT = LAYOUTS[CONFIG.layout] ? CONFIG.layout : 'xbox';
  // Nintendo → Xbox: o botão de baixo vira A, o da direita B, o da esquerda X e o de cima Y.
  var SWAP = { 0: 1, 1: 0, 2: 3, 3: 2 };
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
  function loadLayout() {
    try {
      var s = JSON.parse(G.localStorage.getItem(LAYOUT_KEY) || 'null');
      if (s && s.base === BASE_LAYOUT && LAYOUTS[s.l]) return s.l;
    } catch (e) { /* sem localStorage */ }
    return BASE_LAYOUT;
  }
  function saveLayout(l) {
    try { G.localStorage.setItem(LAYOUT_KEY, JSON.stringify({ l: l, base: BASE_LAYOUT })); } catch (e) { /* ignora */ }
  }

  var st = {
    perfil: loadPerfil(),
    layout: loadLayout(),
    lastUse: -1,      // última vez que o jogo leu o controle pela correção
    lastPad: null,    // último controle visto (diagnóstico do painel)
    toastMsg: '',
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
  /** Índice bruto do botão que ocupa a posição Xbox `i` no layout atual. */
  function raw(i) { return st.layout === 'nintendo' && SWAP[i] !== undefined ? SWAP[i] : i; }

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
        // Eixos extras (Z/RZ, BRAKE/GAS soltos…): viram gatilho com o repouso detectado (−1 ou 0).
        // O botão digital continua valendo junto (o maior dos dois).
        if (g.axes.length >= 6) return { l2: { t: 'eixo', i: 4, r: 'auto' }, r2: { t: 'eixo', i: 5, r: 'auto' } };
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
      var b = g.buttons[raw(i)];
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

  // ---------- mini launcher dentro da página ----------
  // Segurar a combinação (CONFIG.combo) abre um painel no canto superior direito:
  // Correção Ligada/Desligada, Perfil e Fechar. Navegação: ↑↓ escolhe, A confirma,
  // ←→ ou LB/RB trocam o perfil, B fecha. Enquanto aberto, o jogo recebe o controle parado.

  var COMBOS = {
    'view-menu': { b: [8, 9], nome: 'View + Menu' },
    'l3-r3': { b: [10, 11], nome: 'L3 + R3' },
    'lb-rb': { b: [4, 5], nome: 'LB + RB' }
  };
  var COMBO = COMBOS[CONFIG.combo] || COMBOS['view-menu'];
  var ITEMS = 4; // 0 = correção, 1 = perfil, 2 = layout, 3 = fechar

  function setLayout(l) {
    if (!LAYOUTS[l]) return;
    st.layout = l;
    saveLayout(l);
    st.relatch = true; // os botões mudam de índice: o que está apertado não conta como novo
    st.toastMsg = ''; st.toastUntil = now() + 2500;
    try { draw(true); } catch (e) { /* ignora */ }
  }

  function setPerfil(p) {
    if (PERFIS.indexOf(p) < 0) return;
    if (p !== 'desligado') st.lastOn = p;
    st.perfil = p;
    savePerfil(p);
    st.toastMsg = ''; st.toastUntil = now() + 2500;
    try { draw(true); } catch (e) { /* ignora */ }
  }
  function toggle() {
    if (st.perfil === 'desligado') setPerfil(st.lastOn || (CONFIG.perfil !== 'desligado' ? CONFIG.perfil : 'auto'));
    else { st.lastOn = st.perfil; setPerfil('desligado'); }
  }
  function step(dir) {
    var list = PERFIS.filter(function (p) { return p !== 'desligado'; });
    var base = st.perfil === 'desligado' ? (st.lastOn || 'auto') : st.perfil;
    var i = list.indexOf(base);
    var next = list[(i < 0 ? 0 : i + dir + list.length) % list.length];
    if (st.perfil === 'desligado') st.lastOn = next; // troca o perfil sem religar a correção
    else setPerfil(next);
    try { draw(true); } catch (e) { /* ignora */ }
  }

  function edge(gi, i, pressed) {
    var key = gi + ':' + i, was = !!st.prevBtn[key];
    st.prevBtn[key] = pressed;
    return pressed && !was;
  }

  function handleMenu(list) {
    var t = now(), comboNow = false, anyPressed = false;
    var relatch = st.relatch; st.relatch = false;
    for (var j = 0; j < list.length; j++) {
      var g = list[j];
      if (!g) continue;
      var p = function (i) { return bval(g.buttons[raw(i)]) > 0.5; };
      if (COMBO.b.every(p)) comboNow = true;
      for (var b = 0; b < g.buttons.length; b++) if (p(b)) anyPressed = true;
      if (st.menu && relatch) {
        for (var r = 0; r < g.buttons.length; r++) st.prevBtn[j + ':' + r] = p(r);
      } else if (st.menu) {
        var up = edge(j, 12, p(12)), down = edge(j, 13, p(13));
        var prev = edge(j, 4, p(4)) | edge(j, 14, p(14));
        var next = edge(j, 5, p(5)) | edge(j, 15, p(15));
        var ok = edge(j, 0, p(0)), cancel = edge(j, 1, p(1));
        if (up) st.sel = Math.max(0, st.sel - 1);
        if (down) st.sel = Math.min(ITEMS - 1, st.sel + 1);
        if (prev) step(-1);
        if (next) step(1);
        if (ok) {
          if (st.sel === 0) toggle();
          else if (st.sel === 1) step(1);
          else if (st.sel === 2) setLayout(st.layout === 'xbox' ? 'nintendo' : 'xbox');
          else closeMenu();
        } else if (cancel) closeMenu();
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
    st.sel = 0;
    st.prevBtn = {};
    // Marca os botões já pressionados para não disparar ao abrir.
    try {
      var l = nativeGet.call(G.navigator);
      for (var j = 0; j < l.length; j++) if (l[j]) for (var b = 0; b < l[j].buttons.length; b++) st.prevBtn[j + ':' + b] = bval(l[j].buttons[raw(b)]) > 0.5;
    } catch (e) { /* ignora */ }
    try { draw(true); } catch (e) { /* ignora */ }
  }
  function closeMenu() {
    st.menu = false;
    st.toastMsg = ''; st.toastUntil = now() + 2500;
    try { draw(true); } catch (e) { /* ignora */ }
  }

  // ---------- desenho (mesmo visual do app: tema escuro, acento verde) ----------

  var CSS =
    '.boctv-p{position:fixed;top:24px;right:40px;z-index:2147483647;width:420px;box-sizing:border-box;' +
    'background:rgba(14,17,22,.96);color:#f2f5f8;font:18px/1.35 Roboto,Arial,sans-serif;padding:20px 22px;' +
    'border-radius:20px;border:2px solid rgba(76,217,100,.7);pointer-events:none;' +
    'box-shadow:0 8px 32px rgba(0,0,0,.5);transition:opacity .2s,transform .2s cubic-bezier(.2,0,0,1)}' +
    '.boctv-p.off{opacity:0;transform:translateY(-12px) scale(.96)}' +
    '.boctv-p .h{display:flex;align-items:center;gap:10px;margin-bottom:12px}' +
    '.boctv-p .h b{font-size:22px}.boctv-p .h span{color:#b4bec9;font-size:18px}' +
    '.boctv-p .i{display:flex;align-items:center;justify-content:space-between;gap:12px;padding:12px 16px;margin:8px 0;' +
    'border-radius:16px;background:#181d25;border:2px solid #3a4452;transition:transform .18s cubic-bezier(.2,0,0,1),border-color .18s,box-shadow .18s}' +
    '.boctv-p .i.f{border-color:#4cd964;background:#232a35;transform:scale(1.04);box-shadow:0 0 0 6px rgba(76,217,100,.18)}' +
    '.boctv-p .t{font-size:20px;font-weight:600;white-space:nowrap}.boctv-p .s{color:#b4bec9;font-size:18px;white-space:nowrap}' +
    '.boctv-p .i>div:first-child{flex:none}.boctv-p .p-n,.boctv-p .l-n{text-align:right}' +
    '.boctv-p .sw{position:relative;width:60px;height:34px;border-radius:17px;background:#3a4452;transition:background .2s;flex:none}' +
    '.boctv-p .sw i{position:absolute;top:4px;left:4px;width:26px;height:26px;border-radius:50%;background:#fff;' +
    'transition:transform .25s cubic-bezier(.34,1.56,.64,1)}' +
    '.boctv-p .sw.on{background:#4cd964}.boctv-p .sw.on i{transform:translateX(26px)}' +
    '.boctv-p .st{font-weight:600;min-width:96px;text-align:right}.boctv-p .st.on{color:#4cd964}' +
    '.boctv-p .bars{display:flex;gap:14px;margin-top:12px;color:#b4bec9}' +
    '.boctv-p .bar{flex:1;height:12px;border-radius:6px;background:#181d25;overflow:hidden;margin-top:6px}' +
    '.boctv-p .bar b{display:block;height:12px;background:#4cd964;transition:width .12s}' +
    '.boctv-p .hint{color:#b4bec9;font-size:18px;margin-top:10px}' +
    '.boctv-p .dg{color:#b4bec9;font-size:16px;margin-top:10px;line-height:1.3;word-break:break-word}' +
    '.boctv-p .dg .w{color:#ffcc66}.boctv-p .dg .ok{color:#4cd964}' +
    '.boctv-p.mini{width:auto;padding:10px 18px}.boctv-p.mini .m{display:none}' +
    '@media (prefers-reduced-motion: reduce){.boctv-p,.boctv-p *{transition:none!important}}';

  var ui = null;
  function buildUi() {
    var style = document.createElement('style');
    style.textContent = CSS;
    (document.head || document.documentElement).appendChild(style);
    var p = document.createElement('div');
    p.className = 'boctv-p off';
    p.innerHTML =
      '<div class="h"><b>Boc-tv</b><span class="app"></span></div>' +
      '<div class="m">' +
      '<div class="i" data-i="0"><div><div class="t">Correção</div><div class="s c-s"></div></div>' +
      '<div class="st c-st"></div><div class="sw"><i></i></div></div>' +
      '<div class="i" data-i="1"><div><div class="t">Perfil</div><div class="s">A troca</div></div>' +
      '<div class="st p-n" style="min-width:0"></div></div>' +
      '<div class="i" data-i="2"><div><div class="t">Layout dos botões</div><div class="s">A troca</div></div>' +
      '<div class="st l-n" style="min-width:0"></div></div>' +
      '<div class="i" data-i="3"><div class="t">Fechar</div><div class="s">B também fecha</div></div>' +
      '<div class="hint">↑↓ escolhe · A confirma</div>' +
      '<div class="dg"></div>' +
      '</div>' +
      '<div class="mini-l"></div>' +
      '<div class="bars"><div style="flex:1">L2 <span class="l2v"></span><div class="bar"><b class="l2"></b></div></div>' +
      '<div style="flex:1">R2 <span class="r2v"></span><div class="bar"><b class="r2"></b></div></div></div>';
    document.body.appendChild(p);
    var q = function (sel) { return p.querySelector(sel); };
    ui = {
      p: p, app: q('.app'), cs: q('.c-s'), cst: q('.c-st'), sw: q('.sw'), pn: q('.p-n'), mini: q('.mini-l'), ln: q('.l-n'), dg: q('.dg'),
      items: p.querySelectorAll('.i'), l2: q('.l2'), r2: q('.r2'), l2v: q('.l2v'), r2v: q('.r2v')
    };
    ui.app.textContent = CONFIG.app || '';
  }

  function draw(force) {
    if (typeof document === 'undefined' || !document.body) return;
    var t = now();
    if (!force && t - st.lastDraw < 100) return;
    st.lastDraw = t;
    var visible = st.menu || t < st.toastUntil;
    if (!ui) {
      if (!visible) return;
      buildUi();
    }
    var on = st.perfil !== 'desligado';
    var perfilNome = NOMES[on ? st.perfil : (st.lastOn || 'auto')] || '';
    ui.p.classList.toggle('mini', !st.menu);
    ui.p.classList.toggle('off', !visible);
    ui.cs.textContent = on ? 'Corrigido' : 'Original';
    ui.cst.textContent = on ? 'Ligada' : 'Desligada';
    ui.cst.classList.toggle('on', on);
    ui.sw.classList.toggle('on', on);
    ui.pn.textContent = perfilNome;
    ui.ln.textContent = LAYOUTS[st.layout];
    ui.mini.textContent = st.toastMsg && t < st.toastUntil ? st.toastMsg
      : (on ? 'Perfil: ' + perfilNome + (st.layout === 'nintendo' ? ' · Nintendo → Xbox' : '') : 'Correção desligada');
    if (st.menu) diag(t);
    ui.mini.style.display = st.menu ? 'none' : 'block';
    for (var i = 0; i < ui.items.length; i++) ui.items[i].classList.toggle('f', st.menu && i === st.sel);
    ui.l2.style.width = Math.round(st.lastL2 * 100) + '%';
    ui.r2.style.width = Math.round(st.lastR2 * 100) + '%';
    ui.l2v.textContent = Math.round(st.lastL2 * 100) + '%';
    ui.r2v.textContent = Math.round(st.lastR2 * 100) + '%';
  }

  /** Linha de diagnóstico do painel: qual controle chegou e se o jogo está lendo pela correção. */
  function diag(t) {
    var g = st.lastPad, html;
    var esc = function (x) { return String(x).replace(/[&<>"]/g, function (c) { return '&#' + c.charCodeAt(0) + ';'; }); };
    if (!g) html = '<span class="w">Nenhum controle chegou à página ainda. Aperte um botão.</span>';
    else {
      var id = String(g.id || '').slice(0, 48);
      html = esc(id) + '<br>' + (g.mapping ? 'mapping ' + esc(g.mapping) : 'sem mapeamento') + ' · ' +
        g.axes.length + ' eixos · ' + g.buttons.length + ' botões<br>' +
        (st.perfil === 'desligado' ? 'Correção desligada.'
          : (st.lastUse >= 0 && t - st.lastUse < 3000 ? '<span class="ok">O jogo está lendo o controle pela correção.</span>'
            : '<span class="w">O jogo ainda não leu o controle pela correção. Feche o painel e jogue; se não mudar, cole o script de novo.</span>'));
    }
    if (ui.dg.innerHTML !== html) ui.dg.innerHTML = html;
  }

  // ---------- patch ----------

  /** Corrige a lista que o navegador (ou quem estiver por baixo) devolveu. */
  function process(list) {
    if (!list) return list;
    for (var a = 0; a < list.length; a++) if (list[a] && list[a].bocTv) return list; // já corrigida
    st.lastUse = now();
    handleMenu(list);
    var out = [], any = false;
    for (var i = 0; i < list.length; i++) {
      var g = list[i];
      if (!g) { out.push(null); continue; }
      // Controle virtual do Better xCloud (mouse e teclado): já é padrão, passa direto.
      if (/Better xCloud Virtual/.test(g.id)) { out.push(g); continue; }
      any = true;
      st.lastPad = g;
      if (st.menu || st.suppress) { fix(g); out.push(neutral(g)); }
      else if (st.perfil === 'desligado') out.push(g);
      else out.push(fix(g));
    }
    if (any && !st.shownToast) {
      st.shownToast = true;
      if (now() >= st.toastUntil) { st.toastMsg = ''; st.toastUntil = now() + 4000; } // não corta o aviso de carregado
    }
    try { draw(); } catch (e) { /* nunca quebrar o jogo por causa do overlay */ }
    return out;
  }

  function patched() { return process(nativeGet.apply(this, arguments)); }

  // O Better xCloud (modo mouse e teclado) troca navigator.getGamepads direto na instância.
  // Um getter/setter na instância embrulha qualquer função que for colocada ali,
  // para a correção continuar valendo por cima dela.
  var inner = null;
  function wrapped() { return process(inner.apply(G.navigator, arguments)); }
  function hookInstance(nav) {
    try {
      var own = Object.getOwnPropertyDescriptor(nav, 'getGamepads');
      if (own && !own.configurable) return false;
      if (own && typeof own.value === 'function' && own.value !== patched) inner = own.value;
      Object.defineProperty(nav, 'getGamepads', {
        configurable: true, enumerable: true,
        get: function () { return inner ? wrapped : patched; },
        set: function (f) { inner = (typeof f === 'function' && f !== patched && f !== wrapped) ? f : null; }
      });
      return true;
    } catch (e) { return false; }
  }

  NavProto.getGamepads = patched;
  if (G.navigator) hookInstance(G.navigator);

  // Leitura própria (20 vezes por segundo) para o painel abrir mesmo que o jogo
  // ainda não esteja lendo o controle, e para mostrar o diagnóstico.
  function tick() {
    try {
      if (typeof document !== 'undefined' && document.hidden) return;
      var list = nativeGet.call(G.navigator);
      if (list) {
        handleMenu(list);
        for (var i = 0; i < list.length; i++) if (list[i] && !/Better xCloud Virtual/.test(list[i].id)) st.lastPad = list[i];
      }
      draw();
    } catch (e) { /* ignora */ }
  }
  if (typeof G.setInterval === 'function') G.setInterval(tick, 50);

  // Aviso de que o script carregou (some sozinho).
  function hello() {
    st.toastMsg = 'Boc-tv ' + VERSION + ' ativo · segure ' + COMBO.nome + ' para abrir';
    st.toastUntil = now() + 6000;
    try { draw(true); } catch (e) { /* ignora */ }
  }
  if (typeof document !== 'undefined') {
    if (document.body) hello();
    else if (typeof document.addEventListener === 'function') document.addEventListener('DOMContentLoaded', hello);
  }

  G.__bocTvRemap = {
    version: VERSION,
    perfis: PERFIS.slice(),
    nomes: NOMES,
    getPerfil: function () { return st.perfil; },
    setPerfil: function (p) { setPerfil(p); },
    toggle: toggle,
    getLayout: function () { return st.layout; },
    setLayout: function (l) { setLayout(l); },
    nativeGetGamepads: nativeGet,
    isMenuOpen: function () { return st.menu; },
    closeMenu: function () { if (st.menu) closeMenu(); },
    menuItem: function () { return st.sel; },
    combo: COMBO.nome
  };
})();
