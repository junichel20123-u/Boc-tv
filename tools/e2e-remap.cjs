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

  // Mini launcher na página: segurar View + Menu abre o painel (screenshot em docs/screenshots)
  config = { perfil: 'z-rz-menos1', calib: null, app: 'Better xCloud', combo: 'view-menu' };
  const pm = await browser.newPage({ viewport: { width: 1280, height: 720 } });
  await pm.addInitScript(() => {
    const t0 = performance.now();
    Navigator.prototype.getGamepads = function () {
      const t = (performance.now() - t0) / 1000;
      const buttons = Array.from({ length: 17 }, () => ({ value: 0, pressed: false }));
      const hold = t > 0.3 && t < 2.2;
      if (hold) { buttons[8] = { value: 1, pressed: true }; buttons[9] = { value: 1, pressed: true }; }
      const axes = [0, 0, 0, 0, -1, t > 2.4 ? 0.3 : -1];
      return [{ index: 0, id: '8BitDo Ultimate 2 (Vendor: 2dc8 Product: 6012)', mapping: '', connected: true, timestamp: t, buttons, axes }];
    };
    // "jogo": xCloud chama getGamepads a cada quadro
    const loop = () => { navigator.getGamepads(); requestAnimationFrame(loop); };
    requestAnimationFrame(loop);
  });
  const port = server.address().port;
  const scriptJs = await (await fetch('http://127.0.0.1:' + port + '/remap.js')).text();
  await pm.route('http://jogo.local/remap.js', (r) => r.fulfill({ contentType: 'application/javascript; charset=utf-8', body: scriptJs }));
  await pm.route('http://jogo.local/', (r) => r.fulfill({ contentType: 'text/html; charset=utf-8', body:
    '<html><body style="margin:0;background:linear-gradient(135deg,#1b3a5c,#0b1320,#3b1e10);height:100vh">' +
    '<p style="font:32px sans-serif;color:rgba(255,255,255,.35);position:absolute;top:45%;width:100%;text-align:center">' +
    '(jogo rodando no Better xCloud)</p>' +
    '<script src="/remap.js"></scr' + 'ipt></body></html>' }));
  await pm.goto('http://jogo.local/');
  await pm.waitForFunction(() => window.__bocTvRemap && window.__bocTvRemap.isMenuOpen(), null, { timeout: 8000 });
  await pm.waitForTimeout(800);
  const painel = await pm.evaluate(() => {
    const p = document.querySelector('.boctv-p');
    return { texto: p.innerText, visivel: !p.classList.contains('off'), app: p.querySelector('.app').textContent };
  });
  check('painel: abre segurando View + Menu', painel.visivel, painel.texto.replace(/\s+/g, ' ').slice(0, 80));
  check('painel: mostra Correção, Perfil, Layout e Fechar', /Correção/.test(painel.texto) && /Perfil/.test(painel.texto) &&
    /Layout dos botões/.test(painel.texto) && /Xbox \(padrão\)/.test(painel.texto) && /Fechar/.test(painel.texto));
  check('painel: diagnóstico mostra o controle e que o jogo lê pela correção',
    /8BitDo Ultimate 2/.test(painel.texto) && /lendo o controle pela correção/.test(painel.texto), painel.texto.split('\n').slice(-4).join(' | '));
  const caixa = await pm.evaluate(() => document.querySelector('.boctv-p').getBoundingClientRect().bottom);
  check('painel: cabe em 720p', caixa < 700, String(caixa));
  check('painel: nome do app', painel.app === 'Better xCloud', painel.app);
  check('painel: perfil atual', painel.texto.includes('Z/RZ como gatilho (repouso −1)'));
  await pm.screenshot({ path: require('path').join(__dirname, '../docs/screenshots/34-painel-no-jogo.png') });
  // Better xCloud (mouse e teclado) troca navigator.getGamepads na instância: a correção continua por cima.
  await pm.evaluate(() => window.__bocTvRemap.closeMenu());
  await pm.waitForTimeout(200);
  const mkb = await pm.evaluate(() => {
    const nativo = navigator.getGamepads.bind(navigator);
    navigator.getGamepads = function () { return nativo(); };
    const g = navigator.getGamepads()[0];
    return { mapping: g.mapping, r2: g.buttons[7].value, flag: !!g.bocTv };
  });
  check('Better xCloud MKB: reatribuição na instância continua corrigida', mkb.flag && mkb.mapping === 'standard' && mkb.r2 > 0.6, JSON.stringify(mkb));
  await pm.close();

  // Sem o jogo ler o controle: o aviso de carregado aparece e o painel abre pela leitura própria.
  const pq = await browser.newPage({ viewport: { width: 1280, height: 720 } });
  await pq.addInitScript(() => {
    const t0 = performance.now();
    Navigator.prototype.getGamepads = function () {
      const t = (performance.now() - t0) / 1000;
      const buttons = Array.from({ length: 17 }, () => ({ value: 0, pressed: false }));
      if (t > 1.5 && t < 3.5) { buttons[8] = { value: 1, pressed: true }; buttons[9] = { value: 1, pressed: true }; }
      return [{ index: 0, id: 'Pro Controller (Vendor: 057e Product: 2009)', mapping: '', connected: true, timestamp: t, buttons, axes: [0, 0, 0, 0] }];
    };
  });
  await pq.route('http://jogo.local/remap.js', (r) => r.fulfill({ contentType: 'application/javascript; charset=utf-8', body: scriptJs }));
  await pq.route('http://jogo.local/', (r) => r.fulfill({ contentType: 'text/html; charset=utf-8',
    body: '<html><body style="margin:0;background:#0b1320;height:100vh"><script src="/remap.js"></scr' + 'ipt></body></html>' }));
  await pq.goto('http://jogo.local/');
  await pq.waitForTimeout(600);
  const aviso = await pq.evaluate(() => { const p = document.querySelector('.boctv-p'); return p ? { t: p.innerText, v: !p.classList.contains('off') } : null; });
  check('aviso: "Boc-tv ativo" aparece ao carregar', aviso && aviso.v && /Boc-tv 0\.7 ativo · segure View \+ Menu/.test(aviso.t), aviso && aviso.t);
  await pq.waitForFunction(() => window.__bocTvRemap.isMenuOpen(), null, { timeout: 8000 });
  await pq.waitForTimeout(400);
  const semJogo = await pq.evaluate(() => document.querySelector('.boctv-p').innerText);
  check('painel: abre mesmo sem o jogo chamar getGamepads', /Layout dos botões/.test(semJogo));
  check('painel: avisa que o jogo ainda não leu pela correção', /ainda não leu o controle/.test(semJogo), semJogo.split('\n').slice(-3).join(' | '));
  await pq.close();

  await browser.close();
  server.close();
  console.log(fails ? fails + ' falha(s)' : 'tudo OK');
  process.exit(fails ? 1 : 0);
})();
