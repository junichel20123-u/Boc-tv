# Boc-tv — controle de videogame na Google TV

App para Android TV / Google TV que **corrige os gatilhos L2/R2** de controles que o Better xCloud e os navegadores não reconhecem direito. Feito para o 8BitDo Ultimate 2, mas serve para outros controles. **Não precisa de root.**

- Testa o controle ao vivo: frente, traseira, gatilhos e botões extras.
- Descobre sozinho como o seu controle envia L2/R2 e sugere o perfil certo.
- Aplica a correção dentro do **Better xCloud** e do **TV Bro**, com um perfil para cada app.
- Tem um **mini launcher dentro do jogo**: segurando View + Menu, abre um painel para ligar/desligar a correção e trocar o perfil sem sair do Better xCloud ou do TV Bro.
- **Instala sem bloqueio do Play Protect:** o app só pede acesso à internet (não usa Acessibilidade, SMS nem notificações).

Versão atual: **0.10.0**

![Tela inicial](docs/screenshots/50-marca-inicio-1080p.png)

## Instalar na TV

APK pronto: [`dist/boctv.apk`](dist/boctv.apk). É o build *release*, que roda mais liso, e instala por cima das versões anteriores.

**Pelo navegador ou pelo app Downloader, na própria TV**
1. Em Configurações → Sistema → Sobre, clique 7× em "Build do SO" para ativar as opções de desenvolvedor.
2. Em Configurações → Apps → Segurança e restrições → **Fontes desconhecidas**, permita o navegador ou o Downloader.
3. Abra o endereço abaixo e instale:
   `https://github.com/junichel20123-u/Boc-tv/raw/ccr-8ae0e430-4vufiy/dist/boctv.apk`
4. O app aparece no launcher como **Boc-tv Controle**.

**Pelo celular:** baixe o APK pelo mesmo link e envie para a TV com o app **Send Files to TV**.

**Com PC (referência)**
```bash
adb connect IP-DA-TV:5555        # ou o par/porta da "Depuração sem fio"
adb install -r dist/boctv.apk
adb shell am start -n com.boctv.gamepadfix/.ui.TvActivity
```

## Primeiros passos

1. **Testar controle:** aperte os botões e os gatilhos e veja se tudo acende.
2. **Corrigir L2/R2** (botão no Testar controle): o assistente pede para apertar L2, depois R2, e sugere o perfil. Toque em **Usar no Better xCloud** e/ou **Usar no TV Bro**.
3. **Meus apps → Instalar:** coloque a correção no app.
   - **Better xCloud:** no celular, abra `http://IP-DA-TV:8080/script`, copie o script e cole em Better xCloud → Configurações → **Custom userscript**, pelo teclado do app Google TV no celular.
   - **TV Bro:** ative a **Navegação direta** do TV Bro e use o favorito de `http://IP-DA-TV:8080/favorito`.
4. **No jogo:** segure **View + Menu por 1,5 s** para abrir o mini launcher. A combinação pode ser trocada em Meus apps.

O endereço `http://IP-DA-TV:8080` aparece em **Configurar**. O celular precisa estar na mesma rede Wi-Fi.

## Telas do app

Tudo funciona só com o controle remoto ou com o controle de videogame:
- o item focado cresce e ganha borda verde;
- as letras são grandes para ler a 3 metros;
- cada estado aparece também em texto, não só pela cor;
- VOLTAR sai de qualquer tela, e ao voltar o foco fica onde estava;
- clique de mouse também funciona (para quando o controle aparece como mouse).

| Tela | O que faz |
|---|---|
| **Início** | Faixa de status: controle detectado, correção e perfil em uso. Avisa quando o controle também aparece como mouse. |
| **Testar controle** | Controle desenhado ao vivo, **de frente e de trás**. Os botões acendem, as barras de L2/R2 enchem e os analógicos se mexem. A vista vira para a traseira quando você aperta uma pá ou um botão extra, ou pelo botão "Ver trás". **Identificar pás** aprende qual botão cada pá (L4/R4) envia. **Detalhes** mostra IDs, eixos e de onde vem cada gatilho. Nesta tela os botões do controle de videogame não movem o foco; para sair por ele, segure **B** ou **View + Menu** por 1,5 s (uma barra mostra a saída). O VOLTAR do controle remoto sai na hora. Se o controle parecer estar no modo Switch, a tela sugere o layout Nintendo → Xbox. |
| **Assistente de correção** | Passo a passo (solte tudo → L2 → R2 → analógico direito): detecta o eixo, explica o que encontrou, sugere o perfil e aplica no app. |
| **Meus apps** | Better xCloud e TV Bro: correção **Corrigido/Original**, perfil de cada um e **Instalar**. Também escolhe a combinação que abre o mini launcher no jogo (View + Menu, L3 + R3 ou LB + RB) e o **layout dos botões**: **Xbox (padrão)** ou **Nintendo → Xbox**. |
| **Perfis** | Perfis prontos e os seus, com **prévia ao vivo**, "Usar em", **Duplicar e editar** e Apagar. |
| **Configurar** | **Animações reduzidas** (para TVs e boxes mais lentos), endereço do relatório e **Ferramentas avançadas** (o diagnóstico completo). |

As animações ficam entre 150 e 300 ms e seguem a velocidade de animação do sistema. O modo reduzido liga sozinho em aparelhos com pouca memória.

Screenshots (720p e 1080p) e GIFs das animações estão em [`docs/screenshots/`](docs/screenshots/).

## Como a correção funciona

### Por que o Better xCloud não reconhece L2/R2
O Better xCloud roda o Xbox Cloud Gaming dentro de um WebView (motor do Chrome). O Chromium só conhece o mapeamento de alguns controles (Xbox, DualShock, Stadia…). O 8BitDo (fabricante `2dc8`) cai no **mapeamento genérico**. Nele, os gatilhos só viram os botões 6 e 7 se o Android entregar os eixos LTRIGGER/BRAKE **e** RTRIGGER/GAS. Se o controle usa Z/RZ (ou RX/RY) como gatilho, eles vão parar num eixo solto (`axes[4]/[5]`) ou no analógico direito. O ajuste manual do Better xCloud só remapeia botões que o xCloud já reconhece, então não consegue transformar esse eixo em gatilho.

### O que o script faz
O script de correção (`app/src/main/assets/boctv-remap.js`) roda dentro do app e intercepta `navigator.getGamepads()`. Ele entrega o controle no **layout padrão do Xbox** (`mapping: "standard"`, 17 botões e 4 eixos), com L2/R2 e o analógico direito corrigidos conforme o perfil. O nome do controle não muda, então as customizações que você já fez no Better xCloud continuam valendo.

A interceptação vale no protótipo `Navigator` e também na própria instância `navigator`. Quando o Better xCloud troca `navigator.getGamepads` por uma função dele (no modo mouse e teclado), o script embrulha essa função, e a correção continua valendo.

**Layout dos botões:** no modo Switch, o 8BitDo troca A↔B e X↔Y. Com **Nintendo → Xbox** (em Meus apps ou no mini launcher), o script devolve o botão de baixo como A, o da direita como B, o da esquerda como X e o de cima como Y, como no Xbox. O padrão é **Xbox**, que não troca nada. Com a correção em "Original", o controle vai sem mudanças, inclusive no layout.

| Perfil | Quando usar | O que faz |
|---|---|---|
| Automático | padrão | detecta Z/RZ com repouso −1 ou RX/RY como gatilho; se o controle já for padrão, não mexe nos gatilhos |
| Padrão (LTRIGGER/RTRIGGER, BRAKE/GAS) | o Android já entrega certo | só força o layout padrão |
| Z/RZ repouso −1 | gatilho em Z/RZ de −1 a 1 | L2/R2 = `axes[4]/[5]` convertidos para 0..1 |
| Z/RZ 0 a 1 | gatilho em Z/RZ de 0 a 1 | L2/R2 = `axes[4]/[5]` |
| RX/RY como gatilho | gatilho em RX/RY | L2/R2 = `axes[2]/[3]`; analógico direito vem de `axes[4]/[5]` |
| Só botão | gatilho digital ou instável | L2/R2 = 0 ou 1 |
| Calibrado | usa o que o "Teste no WebView" mediu | índices e repouso medidos no seu controle |
| Seus perfis | criados na tela Perfis | o que você configurou |
| Desligado (Original) | para comparar | não altera nada |

**Mini launcher dentro do jogo:** segure **View + Menu por 1,5 s** (ou a combinação escolhida em Meus apps). Abre um painel no canto superior direito com:
- **Correção** Ligada/Desligada (Corrigido/Original);
- **Perfil** (A ou ←→, ou LB/RB, trocam);
- **Layout dos botões**: Xbox (padrão) ou Nintendo → Xbox;
- **Fechar**;
- um **diagnóstico**: o nome do controle, quantos eixos e botões chegam à página e se o jogo já está lendo o controle pela correção;
- e as barras ao vivo de L2/R2.

Use ↑↓ para escolher, **A** para confirmar e **B** para fechar. O perfil e o layout ficam salvos. Enquanto o painel está aberto, o jogo recebe o controle parado.

Ao carregar a página, aparece por alguns segundos o aviso **"Boc-tv 0.7 ativo · segure View + Menu para abrir"**. Se esse aviso não aparecer, o script não foi carregado: cole de novo em Better xCloud → Configurações → Custom userscript e reabra o jogo. O painel lê o controle por conta própria, então abre mesmo antes de o jogo começar a ler o controle.

![Mini launcher dentro do jogo](docs/screenshots/34-painel-no-jogo.png)

O script também funciona em Tampermonkey/Kiwi: `http://IP-DA-TV:8080/boctv-remap.user.js`.

### TV Bro
- **Por que o controle vira "mouse":** o cursor virtual do TV Bro consome todo movimento do controle e não repassa nada para a página.
- **Navegação direta:** é uma opção do próprio TV Bro, no menu do cursor. Ela esconde o cursor e manda o controle para a página. Para sair: VOLTAR no remoto ou segurar B no controle.
- **Favorito com o script:** o TV Bro não aceita userscript, mas executa favoritos `javascript:`. Por isso a correção vai num **favorito** (`/favorito` no celular). Cole na barra de endereço do TV Bro com o site do jogo aberto e salve para reusar. É preciso rodar de novo a cada página carregada.
- O **favorito curto** carrega o script direto do app Boc-tv: é mais fácil de colar, mas só funciona com o Boc-tv aberto, e o site pode bloquear.

### Perfis
- **Prontos:** os da tabela acima.
- **Seus:** uma cópia editável de um perfil pronto. Para L2 e R2 você escolhe:
  - **eixo ou botão**;
  - o **número** (− / +);
  - a **faixa** (de −1 a 1, de 0 a 1 ou automática), ou "liga/desliga" no caso de botão.

  Também escolhe de quais eixos vem o **analógico direito**.
- Os seus perfis entram no script e aparecem no mini launcher dentro do jogo. **Cole o script de novo** depois de criar ou editar um perfil.
- **Prévia ao vivo:** mostra o L2/R2 e o analógico direito que o jogo receberia com aquele perfil. É uma aproximação, que imita o mapeamento do Chromium. A confirmação definitiva continua sendo o "Teste no WebView".

### Botões extras
- **Botões extras** (pás traseiras L4/R4, C/Z, captura…): o Testar controle reconhece e mostra cada um. O Chromium **descarta** esses botões em controles que ele não conhece, então o Better xCloud e o TV Bro nunca os recebem. Para usar uma pá como outro botão em qualquer app, mapeie no app **8BitDo Ultimate Software**, que grava no próprio controle.
- O mini launcher abre só com botões que chegam à página. Por isso uma pá sozinha não o abre, a não ser que você a mapeie para a combinação no app da 8BitDo, se ele permitir.

### Por que o app não usa Acessibilidade
No Brasil, o **Play Protect** bloqueia a instalação, pelo navegador ou pelo Downloader, de apps que pedem **Acessibilidade**, leitura de SMS ou de notificações: "O app foi bloqueado para proteger seu dispositivo". As versões 0.7 a 0.9.1 tinham um mini launcher com serviço de Acessibilidade e eram bloqueadas. A partir da 0.10.0, o mini launcher é desenhado pelo próprio script dentro da página. Assim, o app não pede nenhuma permissão sensível e instala normalmente, sem contornar a proteção.

## Limitações conhecidas

- Se o Android nem entrega o gatilho (o assistente diz "O controle não enviou o gatilho"), nenhum perfil resolve. Tente o outro modo de conexão do controle.
- O modo mouse e teclado (MKB) do Better xCloud usa um controle virtual próprio, que passa sem correção (os controles reais continuam corrigidos).
- Se o diagnóstico do painel disser que o jogo ainda não leu o controle pela correção, o xCloud guardou a função do navegador antes de o script carregar. Cole o script de novo e reabra o jogo.
- Botões extras não chegam ao Better xCloud nem ao TV Bro (veja acima).
- A prévia ao vivo da tela Perfis é uma aproximação.
- Depois de mudar perfis, a combinação do mini launcher ou o layout no app, é preciso **colar o script de novo**. Trocar o perfil pelo mini launcher, dentro do jogo, não precisa.

## Para desenvolvedores

### Compilar
Requisitos: JDK 17+ e Android SDK (platform 35).
```bash
echo "sdk.dir=/caminho/do/Android/Sdk" > local.properties
./gradlew assembleRelease
# APK em app/build/outputs/apk/release/app-release.apk (o dist/boctv.apk é este)
```
O APK é assinado com `keystore/boctv-debug.jks`, uma chave de teste versionada de propósito, para versões novas instalarem por cima das antigas. **Não use essa chave para nada sério.**

O `settings.gradle.kts` usa primeiro o espelho público do Google para o Maven Central (`maven-central.storage-download.googleapis.com`), porque o repositório oficial às vezes recusa downloads com HTTP 429.

### Testes
```bash
node --test tools/remap.test.mjs   # script: perfis, layout, mini launcher no jogo, Better xCloud MKB
node tools/e2e-remap.cjs           # ponta a ponta no Chromium headless, inclui o mini launcher (precisa do playwright)
./gradlew testDebugUnitTest        # Kotlin: sugestão de perfil, perfis do usuário, prévia + screenshots
```
Os screenshots são gerados sem emulador (Robolectric + Roborazzi) em 1280×720 e 1920×1080, e salvos em `docs/screenshots/`.

### Dependências
Interface em **Compose for TV**:
- Compose BOM 2024.12.01;
- `androidx.tv:tv-material` 1.0.0;
- activity-compose e lifecycle;
- profileinstaller.

Testes: JUnit, Robolectric 4.14.1, Roborazzi 1.32.2 e `ui-test-junit4`. minSdk 26, targetSdk 34.

### Estrutura

| Arquivo / pacote | Função |
|---|---|
| `assets/boctv-remap.js` | Script de correção: perfis, mini launcher dentro da página, perfis do usuário (`CONFIG.meus`) |
| `assets/gamepad.html` | Página de teste da Gamepad API (WebView e TV Bro) e calibração |
| `ScriptBuilder.kt` | Monta o script e o favorito com o perfil de cada app, a calibração e os perfis do usuário |
| `Store.kt` | Preferências: perfil e Corrigido/Original por app, combinação do mini launcher, pás, resultados |
| `MeusPerfis.kt` | Perfis criados pelo usuário (salvar, modelos para "Duplicar", JSON para o script) |
| `DeviceInfo.kt` | Descreve cada controle (sources, fabricante/produto, eixos, teclas) e gera alertas |
| `TriggerAnalyzer.kt` / `ProfileSuggester.kt` | Análise de como L2/R2 chegam e a sugestão de perfil |
| `ReportServer.kt` / `Report.kt` | Servidor local (relatório, `/script`, `/favorito`, `/boctv-remap.user.js`) e relatório |
| `ui/TvActivity.kt` / `ui/BocApp.kt` | Entrada do app, navegação, captura do controle por tela |
| `ui/theme/BocTheme.kt` | **Tema único:** cores, tipografia, espaçamentos, durações, modo reduzido |
| `ui/components/` | Foco animado, cartões, chips, toggle com mola, check de confirmação, ícones |
| `ui/home`, `ui/test`, `ui/wizard`, `ui/apps`, `ui/profiles`, `ui/settings` | Uma pasta por tela (estado/ViewModel + UI) |
| `ui/input/InputHub.kt` | Entrada ao vivo do controle (botões, eixos, extras) |
| `MainActivity`, `LiveTestActivity`, `WebGamepadActivity`, `FixActivity`, … | Telas antigas (Ferramentas avançadas) |

## Próximas fases

- Validar na TV real: assistente, mini launcher e perfis com o Better xCloud.
- **Nível do sistema** (Shizuku + controle virtual): só se os scripts não bastarem ou para corrigir outros apps.
