// Teste ponta a ponta da página de teste + script de correção no Chromium headless.
// Uso: node tools/e2e-remap.cjs   (precisa do pacote "playwright" com Chromium instalado)
// Simula um controle cujo L2/R2 chegam como axes[4]/[5] (Z/RZ, repouso -1) e
// buttons[6]/[7] só digitais — o caso do UnknownGamepadMappings do Chromium.
const http = require('http');
const fs = require('fs');
const path = require('path');
const { chromium } = require('playwright');

const ASSETS = path.join(__dirname, '../app/src/main/assets');
let config = { perfil: 'auto', calib: null };
let lastResult = null;

const server = http.createServer((req, res) => {
  const url = new URL(req.url, 'http://x');
  if (req.method === 'POST' && url.pathname === '/result') {
    let body = '';
    req.on('data', (c) => (body += c));
    req.on('end', () => { lastResult = JSON.parse(body); res.end('ok'); });
    return;
  }
  if (url.pathname === '/gamepad.html') {
    res.setHeader('Content-Type', 'text/html; charset=utf-8');
    return res.end(fs.readFileSync(path.join(ASSETS, 'gamepad.html')));
  }
  if (url.pathname === '/remap.js') {
    const src = fs.readFileSync(path.join(ASSETS, 'boctv-remap.js'), 'utf8')
      .replace(/\/\*BOCTV_CONFIG\*\/[\s\S]*?\/\*FIM\*\//, '/*BOCTV_CONFIG*/' + JSON.stringify(config) + '/*FIM*/');
    res.setHeader('Content-Type', 'application/javascript');
    return res.end(src);
  }
  res.statusCode = 404; res.end();
});

/** Igual a ScriptBuilder.compact (Kotlin): tira o comentário inicial e as linhas só de comentário. */
function compact(code) {
  return code.replace(/^\s*\/\*[\s\S]*?\*\//, '')
    .split('\n').map((l) => l.trim()).filter((l) => l && !l.startsWith('//')).join('\n');
}

const FAKE = () => {
  const t0 = performance.now();
  Navigator.prototype.getGamepads = function () {
    const t = (performance.now() - t0) / 1000;
    const wave = Math.abs(Math.sin(t * 2));
    const axes = [0, 0, 0, 0, -1, -1];
    if (t > 4 && t < 12) axes[4] = -1 + 2 * wave;
    if (t > 13 && t < 21) axes[5] = -1 + 2 * wave;
    if (t > 22 && t < 27) { axes[2] = Math.cos(t * 3); axes[3] = Math.sin(t * 3); }
    const buttons = Array.from({ length: 17 }, () => ({ value: 0, pressed: false, touched: false }));
    if (t > 0.3 && t < 0.5) buttons[0] = { value: 1, pressed: true, touched: true };
    if (axes[4] > 0.8) buttons[6] = { value: 1, pressed: true, touched: true };
    if (axes[5] > 0.8) buttons[7] = { value: 1, pressed: true, touched: true };
    return [{ index: 0, id: '8BitDo Ultimate 2 (Vendor: 2dc8 Product: 6012)', mapping: '', connected: true, timestamp: t, buttons, axes }];
  };
};

async function run(browser, query) {
  lastResult = null;
  const page = await browser.newPage();
  await page.addInitScript(FAKE);
  await page.goto('http://127.0.0.1:' + server.address().port + '/gamepad.html?src=webview' + query);
  await page.waitForFunction(() => document.getElementById('msg').textContent.includes('Resultado salvo'), null, { timeout: 45000 });
  const info = await page.textContent('#info');
  await page.close();
  return { info, ...lastResult };
}

(async () => {
  await new Promise((r) => server.listen(0, '127.0.0.1', r));
  const browser = await chromium.launch();
  let fails = 0;
  const check = (name, cond, detail) => { console.log((cond ? 'OK   ' : 'FALHA') + ' ' + name + (detail ? ' — ' + detail : '')); if (!cond) fails++; };

  const sem = await run(browser, '');
  check('sem correção: L2 não é OK', sem.l2code !== 'OK', sem.l2code + ': ' + sem.l2);
  check('sem correção: calibração deduzida = eixo 4 (repouso -1)', sem.calib && sem.calib.l2 && sem.calib.l2.tipo === 'eixo' && sem.calib.l2.indice === 4 && sem.calib.l2.repouso === -1, JSON.stringify(sem.calib));

  config = { perfil: 'auto', calib: null };
  const auto = await run(browser, '&remap=1');
  check('correção "auto" carregou', auto.info.includes('CORREÇÃO ATIVA'), auto.info.slice(-60));
  check('auto: L2 OK', auto.l2code === 'OK', auto.l2);
  check('auto: R2 OK', auto.r2code === 'OK', auto.r2);
  check('auto: L2 analógico', /analógico/.test(auto.l2), auto.l2);

  config = { perfil: 'calibrado', calib: sem.calib };
  const cal = await run(browser, '&remap=1');
  check('calibrado: L2 OK', cal.l2code === 'OK', cal.l2);
  check('calibrado: R2 OK', cal.r2code === 'OK', cal.r2);

  // TV Bro: a página de teste com a correção do alvo tvbro
  config = { perfil: 'auto', calib: null };
  const tvbro = await run(browser, '&remap=1&alvo=tvbro');
  check('tvbro com correção: L2 OK', tvbro.l2code === 'OK', tvbro.l2);
  check('tvbro com correção: R2 OK', tvbro.r2code === 'OK', tvbro.r2);

  // Favorito: mesmo formato do ScriptBuilder.bookmarklet (compact + encodeURIComponent + void 0),
  // executado numa página que já carregou e já leu o controle nativo.
  config = { perfil: 'auto', calib: null };
  const code = await (await fetch('http://127.0.0.1:' + server.address().port + '/remap.js?alvo=tvbro')).text();
  const bm = 'javascript:' + encodeURIComponent(compact(code)) + 'void%200';
  const page = await browser.newPage();
  await page.addInitScript(FAKE);
  await page.goto('http://127.0.0.1:' + server.address().port + '/gamepad.html?src=teste-favorito');
  const before = await page.evaluate(() => navigator.getGamepads()[0].mapping);
  const res = await page.evaluate(async (js) => {
    (0, eval)(js);                                   // o que o navegador faz com a URL javascript:
    await new Promise((r) => setTimeout(r, 4600));   // L2 da simulação começa em t=4 s
    let max = 0, mid = false, g;
    for (let i = 0; i < 60; i++) {
      g = navigator.getGamepads()[0];
      max = Math.max(max, g.buttons[6].value);
      if (g.buttons[6].value > 0.1 && g.buttons[6].value < 0.9) mid = true;
      await new Promise((r) => setTimeout(r, 50));
    }
    return { mapping: g.mapping, max, mid, flag: !!window.__bocTvRemap };
  }, decodeURIComponent(bm.slice('javascript:'.length)));
  await page.close();
  check('favorito: antes era mapping vazio', before === '', JSON.stringify(before));
  check('favorito: tamanho razoável para colar', bm.length < 40000, bm.length + ' caracteres');
  check('favorito: instala e força standard', res.flag && res.mapping === 'standard', JSON.stringify(res));
  check('favorito: L2 analógico em buttons[6]', res.max > 0.9 && res.mid, JSON.stringify(res));

  // Ponte do mini launcher: controles invisíveis expostos na árvore de acessibilidade
  config = { perfil: 'auto', calib: null };
  const pb = await browser.newPage();
  await pb.addInitScript(FAKE);
  await pb.goto('http://127.0.0.1:' + server.address().port + '/gamepad.html?src=teste-ponte&remap=1');
  await pb.waitForFunction(() => !!document.querySelector('[data-boctv]'));
  const roles = await Promise.all(['boctv-alternar', 'boctv-proximo', 'boctv-anterior']
    .map((n) => pb.getByRole('button', { name: n, exact: true }).count()));
  check('ponte: 3 botões na árvore de acessibilidade', roles.every((c) => c === 1), JSON.stringify(roles));
  check('ponte: campo de perfil na árvore', (await pb.getByRole('textbox', { name: 'boctv-perfil' }).count()) === 1);
  const estado = () => pb.evaluate(() => document.querySelector('[data-boctv] [role=status]').getAttribute('aria-label'));
  check('ponte: estado inicial', (await estado()).includes('perfil=auto ativo=1'), await estado());
  await pb.getByRole('button', { name: 'boctv-alternar', exact: true }).dispatchEvent('click');
  check('ponte: alternar desliga', (await estado()).includes('perfil=desligado ativo=0'), await estado());
  await pb.getByRole('button', { name: 'boctv-alternar', exact: true }).dispatchEvent('click');
  check('ponte: alternar religa no perfil anterior', (await estado()).includes('perfil=auto ativo=1'), await estado());
  await pb.getByRole('button', { name: 'boctv-proximo', exact: true }).dispatchEvent('click');
  check('ponte: próximo perfil', (await estado()).includes('perfil=padrao'), await estado());
  await pb.getByRole('textbox', { name: 'boctv-perfil' }).fill('so-botao');
  check('ponte: texto define perfil (ACTION_SET_TEXT)', (await estado()).includes('perfil=so-botao'), await estado());
  const visible = await pb.evaluate(() => { const r = document.querySelector('[data-boctv]').getBoundingClientRect(); return r.width <= 1 && r.height <= 1; });
  check('ponte: invisível na tela (1px, recortado)', visible);
  await pb.close();

  await browser.close();
  server.close();
  console.log(fails ? fails + ' falha(s)' : 'tudo OK');
  process.exit(fails ? 1 : 0);
})();
