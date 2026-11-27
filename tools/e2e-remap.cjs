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

  await browser.close();
  server.close();
  console.log(fails ? fails + ' falha(s)' : 'tudo OK');
  process.exit(fails ? 1 : 0);
})();
