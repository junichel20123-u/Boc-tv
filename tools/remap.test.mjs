// Testes do script de remapeamento (sem dependências): node --test tools/
import { test } from 'node:test';
import assert from 'node:assert/strict';
import vm from 'node:vm';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const here = path.dirname(fileURLToPath(import.meta.url));
const SRC = fs.readFileSync(path.join(here, '../app/src/main/assets/boctv-remap.js'), 'utf8');

function withConfig(cfg) {
  return SRC.replace(/\/\*BOCTV_CONFIG\*\/[\s\S]*?\/\*FIM\*\//, '/*BOCTV_CONFIG*/' + JSON.stringify(cfg) + '/*FIM*/');
}

/** Monta um ambiente com Navigator falso; `pads` é uma função que devolve a lista "nativa". */
function env(cfg, pads, storage = {}) {
  let t = 0;
  class Navigator {}
  Navigator.prototype.getGamepads = function () { return pads(); };
  const ctx = {
    Navigator,
    performance: { now: () => t },
    localStorage: {
      getItem: (k) => (k in storage ? storage[k] : null),
      setItem: (k, v) => { storage[k] = String(v); },
    },
  };
  ctx.navigator = new Navigator();
  ctx.globalThis = ctx;
  vm.createContext(ctx);
  vm.runInContext(withConfig(cfg), ctx);
  return { ctx, get: () => ctx.navigator.getGamepads(), advance: (ms) => { t += ms; }, storage };
}

function pad({ axes = [0, 0, 0, 0], pressed = [], id = '8BitDo Ultimate 2', n = 17, values = {} } = {}) {
  const buttons = Array.from({ length: n }, (_, i) => {
    const v = values[i] ?? (pressed.includes(i) ? 1 : 0);
    return { pressed: v > 0.5, touched: v > 0, value: v };
  });
  return { id, index: 0, connected: true, timestamp: 1, mapping: '', axes, buttons };
}

test('padrao: força mapping standard e preserva id/botões', () => {
  const e = env({ perfil: 'padrao' }, () => [pad({ pressed: [0], values: { 6: 0.4 } }), null]);
  const [g, empty] = e.get();
  assert.equal(empty, null);
  assert.equal(g.mapping, 'standard');
  assert.equal(g.id, '8BitDo Ultimate 2');
  assert.equal(g.buttons.length, 17);
  assert.equal(g.buttons[0].pressed, true);
  assert.equal(g.buttons[6].value, 0.4);
  assert.equal(g.axes.length, 4);
});

test('z-rz-menos1: axes[4]/[5] (-1..1) viram buttons[6]/[7] (0..1)', () => {
  let axes = [0, 0, 0.2, -0.3, -1, -1];
  const e = env({ perfil: 'z-rz-menos1' }, () => [pad({ axes })]);
  let g = e.get()[0];
  assert.equal(g.buttons[6].value, 0);
  assert.equal(g.buttons[6].pressed, false);
  axes = [0, 0, 0.2, -0.3, 0, 1];
  g = e.get()[0];
  assert.equal(g.buttons[6].value, 0.5);
  assert.equal(g.buttons[6].pressed, true);
  assert.equal(g.buttons[7].value, 1);
  assert.deepEqual([...g.axes], [0, 0, 0.2, -0.3]);
});

test('auto: detecta Z/RZ com repouso -1 em axes[4]/[5]', () => {
  let axes = [0, 0, 0, 0, -1, -1];
  const e = env({ perfil: 'auto' }, () => [pad({ axes })]);
  e.get();
  axes = [0, 0, 0, 0, 1, -1];
  const g = e.get()[0];
  assert.equal(g.buttons[6].value, 1);
  assert.equal(g.buttons[7].value, 0);
});

test('auto: RX/RY como gatilho (axes[2]/[3] em -1) e direito em axes[4]/[5]', () => {
  let axes = [0, 0, -1, -1, 0, 0];
  const e = env({ perfil: 'auto' }, () => [pad({ axes })]);
  e.get();
  axes = [0, 0, 0, -1, 0.7, -0.6];
  const g = e.get()[0];
  assert.equal(g.buttons[6].value, 0.5);
  assert.deepEqual([...g.axes], [0, 0, 0.7, -0.6]);
});

test('auto: controle já padrão (4 eixos) não muda gatilhos', () => {
  const e = env({ perfil: 'auto' }, () => [pad({ values: { 6: 0.3, 7: 0.9 } })]);
  const g = e.get()[0];
  assert.equal(g.buttons[6].value, 0.3);
  assert.equal(g.buttons[7].value, 0.9);
});

test('so-botao: gatilho vira 0/1', () => {
  const e = env({ perfil: 'so-botao' }, () => [pad({ values: { 6: 0.7, 7: 0.2 } })]);
  const g = e.get()[0];
  assert.equal(g.buttons[6].value, 1);
  assert.equal(g.buttons[7].value, 0);
});

test('calibrado: usa índices medidos no app', () => {
  let axes = [0, 0, 0, 0, 0, 0, -1];
  const calib = { l2: { tipo: 'eixo', indice: 6, repouso: -1 }, r2: { tipo: 'botao', indice: 10 }, direito: { x: 4, y: 5 } };
  const e = env({ perfil: 'calibrado', calib }, () => [pad({ axes, pressed: [10] })]);
  axes = [0, 0, 0, 0, 0.3, 0.4, 0];
  const g = e.get()[0];
  assert.equal(g.buttons[6].value, 0.5);
  assert.equal(g.buttons[7].value, 1);
  assert.deepEqual([...g.axes], [0, 0, 0.3, 0.4]);
});

test('desligado: devolve o objeto nativo intacto', () => {
  const raw = pad();
  const e = env({ perfil: 'desligado' }, () => [raw]);
  assert.equal(e.get()[0], raw);
});

test('patch fica no protótipo e encadeia com reatribuição na instância (Better xCloud MKB)', () => {
  const e = env({ perfil: 'z-rz-menos1' }, () => [pad({ axes: [0, 0, 0, 0, 1, -1] })]);
  const bound = e.ctx.navigator.getGamepads.bind(e.ctx.navigator);
  e.ctx.navigator.getGamepads = () => bound();
  assert.equal(e.ctx.navigator.getGamepads()[0].buttons[6].value, 1);
  assert.ok(e.ctx.__bocTvRemap);
});

test('mini launcher na página: View+Menu 1,5 s abre; RB troca perfil; ↓↓↓ + A fecha; jogo recebe neutro', () => {
  const ax = [0.5, 0, 0, 0, -1, -1];
  let p = pad({ axes: ax, pressed: [8, 9] });
  const e = env({ perfil: 'auto' }, () => [p]);
  e.get();
  e.advance(1600);
  let g = e.get()[0];
  const api = e.ctx.__bocTvRemap;
  assert.equal(api.isMenuOpen(), true);
  assert.equal(api.combo, 'View + Menu');
  assert.equal(api.menuItem(), 0, 'abre focado em Correção');
  assert.equal(g.buttons[8].pressed, false, 'neutro enquanto o painel está aberto');
  assert.equal(g.axes[0], 0);
  p = pad({ axes: ax }); e.get();
  p = pad({ axes: ax, pressed: [5] }); e.get();          // RB → próximo perfil
  assert.equal(api.getPerfil(), 'padrao');
  p = pad({ axes: ax }); e.get();
  p = pad({ axes: ax, pressed: [13] }); e.get();         // ↓ Perfil
  p = pad({ axes: ax }); e.get();
  p = pad({ axes: ax, pressed: [13] }); e.get();         // ↓ Layout
  p = pad({ axes: ax }); e.get();
  p = pad({ axes: ax, pressed: [13] }); e.get();         // ↓ Fechar
  assert.equal(api.menuItem(), 3);
  p = pad({ axes: ax }); e.get();
  p = pad({ axes: ax, pressed: [0] }); g = e.get()[0];   // A em Fechar
  assert.equal(api.isMenuOpen(), false);
  assert.equal(g.buttons[0].pressed, false, 'o A do painel não vaza para o jogo');
  p = pad({ axes: ax });
  g = e.get()[0];
  assert.equal(g.axes[0], 0.5, 'volta ao normal depois de soltar');
  assert.equal(JSON.parse(e.storage['boctv.perfil']).p, 'padrao');
});

test('mini launcher na página: A em Correção desliga e religa no mesmo perfil', () => {
  let p = pad({ pressed: [8, 9] });
  const e = env({ perfil: 'z-rz-menos1' }, () => [p]);
  e.get(); e.advance(1600); e.get();
  const api = e.ctx.__bocTvRemap;
  p = pad(); e.get();
  p = pad({ pressed: [0] }); e.get();
  assert.equal(api.getPerfil(), 'desligado');
  p = pad(); e.get();
  p = pad({ pressed: [5] }); e.get();                    // trocar perfil com a correção desligada não religa
  assert.equal(api.getPerfil(), 'desligado');
  p = pad(); e.get();
  p = pad({ pressed: [0] }); e.get();
  assert.equal(api.getPerfil(), 'z-rz-0a1', 'religa no perfil escolhido');
});

test('mini launcher na página: combinação configurável (L3 + R3)', () => {
  let p = pad({ pressed: [8, 9] });
  const e = env({ perfil: 'auto', combo: 'l3-r3' }, () => [p]);
  e.get(); e.advance(1600); e.get();
  assert.equal(e.ctx.__bocTvRemap.isMenuOpen(), false, 'View + Menu não abre');
  p = pad({ pressed: [10, 11] });
  e.get(); e.advance(1600); e.get();
  assert.equal(e.ctx.__bocTvRemap.isMenuOpen(), true);
  assert.equal(e.ctx.__bocTvRemap.combo, 'L3 + R3');
});

test('perfil salvo só vale enquanto o perfil inicial do script não muda', () => {
  const storage = { 'boctv.perfil': JSON.stringify({ p: 'so-botao', base: 'auto' }) };
  assert.equal(env({ perfil: 'auto' }, () => [], { ...storage }).ctx.__bocTvRemap.getPerfil(), 'so-botao');
  assert.equal(env({ perfil: 'z-rz-0a1' }, () => [], { ...storage }).ctx.__bocTvRemap.getPerfil(), 'z-rz-0a1');
});

test('favorito: instalado depois de a página já usar getGamepads, passa a corrigir', () => {
  let t = 0;
  class Navigator {}
  Navigator.prototype.getGamepads = () => [pad({ axes: [0, 0, 0, 0, 1, -1] })];
  const ctx = { Navigator, performance: { now: () => t }, localStorage: { getItem: () => null, setItem() {} } };
  ctx.navigator = new Navigator();
  ctx.globalThis = ctx;
  vm.createContext(ctx);
  assert.equal(ctx.navigator.getGamepads()[0].mapping, '', 'antes: nativo');
  vm.runInContext(withConfig({ perfil: 'z-rz-menos1' }), ctx);
  const g = ctx.navigator.getGamepads()[0];
  assert.equal(g.mapping, 'standard');
  assert.equal(g.buttons[6].value, 1);
  vm.runInContext(withConfig({ perfil: 'desligado' }), ctx);  // rodar o favorito de novo não duplica o patch
  assert.equal(ctx.navigator.getGamepads()[0].buttons[6].value, 1);
});

test('perfil do usuário (CONFIG.meus): eixo extra vira L2 e botão digital vira R2', () => {
  let axes = [0, 0, 0, 0, 0, 0, -1];
  const meus = [{ id: 'meu-1', nome: 'Meu perfil 1',
    l2: { tipo: 'eixo', indice: 6, repouso: -1 }, r2: { tipo: 'botao', indice: 11, digital: true }, direito: { x: 4, y: 5 } }];
  const e = env({ perfil: 'meu-1', calib: null, meus }, () => [pad({ axes, values: { 11: 0.7 } })]);
  assert.equal(e.ctx.__bocTvRemap.getPerfil(), 'meu-1');
  assert.ok(e.ctx.__bocTvRemap.perfis.includes('meu-1'));
  assert.equal(e.ctx.__bocTvRemap.nomes['meu-1'], 'Meu perfil 1');
  axes = [0, 0, 0, 0, 0.2, -0.4, 0];
  const g = e.get()[0];
  assert.equal(g.buttons[6].value, 0.5);
  assert.equal(g.buttons[7].value, 1);
  assert.deepEqual([...g.axes], [0, 0, 0.2, -0.4]);
});

test('perfil do usuário entra antes de "calibrado" na lista do menu', () => {
  const meus = [{ id: 'meu-2', nome: 'X', l2: { tipo: 'botao', indice: 6 }, r2: { tipo: 'botao', indice: 7 } }];
  const p = env({ perfil: 'auto', meus }, () => []).ctx.__bocTvRemap.perfis;
  assert.equal(p.indexOf('meu-2') + 1, p.indexOf('calibrado'));
});

test('layout Nintendo → Xbox: troca A↔B e X↔Y; Xbox (padrão) não troca', () => {
  const raw = pad({ pressed: [0, 2] });                  // modo Switch: botões A e X do Android
  const x = env({ perfil: 'auto' }, () => [raw]).get()[0];
  assert.deepEqual([0, 1, 2, 3].map((i) => x.buttons[i].pressed), [true, false, true, false]);
  const e = env({ perfil: 'auto', layout: 'nintendo' }, () => [raw]);
  const n = e.get()[0];
  assert.deepEqual([0, 1, 2, 3].map((i) => n.buttons[i].pressed), [false, true, false, true]);
  assert.equal(e.ctx.__bocTvRemap.getLayout(), 'nintendo');
});

test('mini launcher: item Layout alterna Xbox ↔ Nintendo → Xbox e guarda a escolha', () => {
  let p = pad({ pressed: [8, 9] });
  const e = env({ perfil: 'auto' }, () => [p]);
  e.get(); e.advance(1600); e.get();
  const api = e.ctx.__bocTvRemap;
  for (let k = 0; k < 2; k++) { p = pad(); e.get(); p = pad({ pressed: [13] }); e.get(); }
  assert.equal(api.menuItem(), 2);
  p = pad(); e.get();
  p = pad({ pressed: [0] }); e.get();                    // A em Layout
  assert.equal(api.getLayout(), 'nintendo');
  p = pad({ pressed: [0] }); e.get();                    // A continua apertado (agora é o B): não fecha
  assert.equal(api.isMenuOpen(), true);
  p = pad(); e.get();
  p = pad({ pressed: [0] }); e.get();                    // o A bruto agora é o B do Xbox: fecha
  assert.equal(api.isMenuOpen(), false);
  assert.equal(JSON.parse(e.storage['boctv.layout']).l, 'nintendo');
});

test('Better xCloud MKB: função própria na instância continua corrigida, controle virtual passa direto', () => {
  const e = env({ perfil: 'z-rz-menos1' }, () => [pad({ axes: [0, 0, 0, 0, 1, -1] })]);
  const nav = e.ctx.navigator;
  const nativeBound = nav.getGamepads.bind(nav);          // como o construtor do MkbHandler
  const virtual = { id: 'Better xCloud Virtual Controller', index: 1, mapping: 'standard', axes: [0, 0, 0, 0], buttons: [] };
  nav.getGamepads = () => { const l = nativeBound(); l[1] = virtual; return l; }; // start()
  let l = nav.getGamepads();
  assert.equal(l[0].buttons[6].value, 1, 'gatilho corrigido com o MKB ligado');
  assert.equal(l[1], virtual);
  nav.getGamepads = nativeBound;                          // stop()
  l = nav.getGamepads();
  assert.equal(l[0].buttons[6].value, 1);
  assert.equal(l.length, 1);
});

test('Better xCloud: função colocada na instância antes do script também é embrulhada', () => {
  let t = 0;
  class Navigator {}
  const rawPads = () => [pad({ axes: [0, 0, 0, 0, 1, -1] })];
  Navigator.prototype.getGamepads = rawPads;
  const ctx = { Navigator, performance: { now: () => t }, localStorage: { getItem: () => null, setItem() {} } };
  ctx.navigator = new Navigator();
  ctx.navigator.getGamepads = () => rawPads();
  ctx.globalThis = ctx;
  vm.createContext(ctx);
  vm.runInContext(withConfig({ perfil: 'z-rz-menos1' }), ctx);
  assert.equal(ctx.navigator.getGamepads()[0].buttons[6].value, 1);
});

test('auto: eixos extras de 0 a 1 em axes[4]/[5] viram gatilho', () => {
  let axes = [0, 0, 0, 0, 0, 0];
  const e = env({ perfil: 'auto' }, () => [pad({ axes })]);
  e.get();
  axes = [0, 0, 0, 0, 0.6, 1];
  const g = e.get()[0];
  assert.equal(g.buttons[6].value, 0.6);
  assert.equal(g.buttons[7].value, 1);
});

test('mini launcher: abre pela leitura própria mesmo sem o jogo chamar getGamepads', () => {
  let t = 0, timer = null;
  class Navigator {}
  let p = pad({ pressed: [8, 9] });
  Navigator.prototype.getGamepads = () => [p];
  const ctx = { Navigator, performance: { now: () => t }, localStorage: { getItem: () => null, setItem() {} },
    setInterval: (fn) => { timer = fn; return 1; } };
  ctx.navigator = new Navigator();
  ctx.globalThis = ctx;
  vm.createContext(ctx);
  vm.runInContext(withConfig({ perfil: 'auto' }), ctx);
  assert.equal(typeof timer, 'function');
  timer(); t += 1600; timer();
  assert.equal(ctx.__bocTvRemap.isMenuOpen(), true);
});
