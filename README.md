# Boc-tv — correção de L2/R2 do controle na Google TV

Objetivo: fazer o **Better xCloud** e o **TV Bro** reconhecerem o controle (8BitDo Ultimate 2) como gamepad, com L2/R2 funcionando, numa Google TV **sem root**.

O projeto vai por fases:
- **Fase 1, diagnóstico** (itens 1–5 do app): descobre em que ponto o L2/R2 se perde, no Android (classificação do controle) ou no WebView/Chromium (mapeamento da Gamepad API).
- **Fase 2, correção no Better xCloud** (item 6): script que corrige L2/R2 dentro do Better xCloud, sem root.
- **Fase 2b, TV Bro** (item 7): Navegação direta + favorito (bookmarklet) com o mesmo script. Cada app tem o seu perfil.

## Instalar na TV (sem PC)

APK pronto: [`dist/boctv.apk`](dist/boctv.apk)

**Opção A — app Downloader na TV**
1. Instale o **Downloader** (AFTVnews) pela Play Store da TV.
2. Em Configurações → Sistema → Sobre, clique 7× em "Build do SO" para ativar as opções de desenvolvedor.
3. Em Configurações → Apps → Segurança e restrições → **Fontes desconhecidas**, permita o Downloader.
4. No Downloader, digite a URL:
   `https://github.com/junichel20123-u/Boc-tv/raw/ccr-8ae0e430-4vufiy/dist/boctv.apk`
5. Instale. O app aparece no launcher como **Boc-tv Controle**.

**Opção B — pelo celular**
Baixe o APK no celular pelo link acima e envie para a TV com o app **Send Files to TV**. Depois abra o arquivo na TV com um gerenciador de arquivos que tenha permissão de fontes desconhecidas.

**Com PC (referência)**
```bash
adb connect IP-DA-TV:5555        # ou o par/porta da "Depuração sem fio"
adb install -r dist/boctv.apk
adb shell am start -n com.boctv.gamepadfix/.MainActivity
```

## Roteiro do teste

Faça tudo primeiro com o **dongle 2.4G** e depois repita com o controle em **Bluetooth**. Os resultados se acumulam e cada teste registra o nome e o vendor/product ID do dispositivo, então dá para distinguir as conexões.

1. **Dispositivos de entrada**: mostra como a TV classifica o controle (sources GAMEPAD/JOYSTICK/MOUSE…, eixos, teclas).
2. **Teste ao vivo — Android**: aperte A/OK para iniciar o assistente (repouso → L2 → R2 → analógico direito). Para sair, segure VOLTAR 2 s ou aperte VOLTAR 3×.
3. **Teste no WebView**: mesmo assistente, agora pela Gamepad API, que é o que o Better xCloud usa. Aperte um botão para o controle aparecer e depois A/OK.
4. **Teste no TV Bro**: abre a mesma página de teste no TV Bro (`http://127.0.0.1:8080/gamepad.html?src=tvbro`).
5. **Enviar o relatório**: no celular, na mesma rede Wi-Fi, abra o endereço que aparece na tela inicial do app (ex.: `http://192.168.0.20:8080`), toque em **Copiar relatório** e cole na conversa. O item 5 do menu também salva o relatório em `Download/`.

Ao abrir, o app inicia um pequeno servidor HTTP só na rede local (porta 8080). Ele serve apenas o relatório e a página de teste.

## Fase 2 — corrigir L2/R2 no Better xCloud

### Por que o ajuste manual do Better xCloud não resolve
O Chromium/WebView só conhece o mapeamento de alguns controles (Xbox, DualShock, Stadia…). O 8BitDo (vendor `2dc8`) cai no mapeamento genérico, com `mapping=""`. Nele, os gatilhos só viram `buttons[6]/[7]` analógicos se o Android expuser os eixos LTRIGGER/BRAKE **e** RTRIGGER/GAS. Se o controle usa Z/RZ (ou RX/RY) como gatilho, eles vão parar em `axes[4]/[5]` (ou no analógico direito), e os botões 6/7 ficam só digitais ou mudos. O "controller customization" do Better xCloud só remapeia botões que o xCloud já reconhece, então não tem como transformar esse eixo em gatilho.

### A correção
Um script (`app/src/main/assets/boctv-remap.js`) intercepta `navigator.getGamepads()` e devolve o controle em formato padrão (`mapping: "standard"`), com L2/R2 corrigidos conforme o perfil:

| Perfil | Quando usar | O que faz |
|---|---|---|
| Automático | padrão | detecta Z/RZ com repouso −1 ou RX/RY como gatilho; se o controle já for padrão, não mexe nos gatilhos |
| Padrão (LTRIGGER/RTRIGGER, BRAKE/GAS) | Android já entrega certo | só força `mapping: "standard"` |
| Z/RZ repouso −1 | gatilho em Z/RZ de −1 a 1 | L2/R2 = `axes[4]/[5]` convertidos para 0..1 |
| Z/RZ 0 a 1 | gatilho em Z/RZ de 0 a 1 | L2/R2 = `axes[4]/[5]` |
| RX/RY como gatilho | gatilho em RX/RY | L2/R2 = `axes[2]/[3]`; analógico direito vem de `axes[4]/[5]` |
| Só botão | gatilho digital ou instável | L2/R2 = 0 ou 1 |
| Calibrado | usa o que o "Teste no WebView" mediu | índices e repouso medidos no seu controle |
| Desligado | comparação | não altera nada |

O `id` do controle é mantido, então as customizações que você já fez no Better xCloud continuam valendo.

### Passo a passo
1. No app, rode o **3. Teste no WebView** sem a correção. Ele salva a calibração.
2. Abra **6. Corrigir no Better xCloud**, escolha o perfil (comece pelo Automático) e use **Testar a correção aqui**. L2 e R2 devem aparecer como `OK`.
3. No celular (mesma Wi-Fi), abra `http://IP-DA-TV:8080/script` e toque em **Copiar script**.
4. Na TV: Better xCloud → Configurações → **Custom userscript** → selecione o campo de texto. Cole pelo teclado do app **Google TV** do celular (ícone de teclado no controle remoto).
5. Salve e reinicie o Better xCloud. Quando o controle é detectado, aparece "Boc-tv" no canto da tela.
6. Para trocar de perfil dentro do jogo: segure **View + Menu por 1,5 s**, escolha com **LB/RB** (ou ←/→) e confirme com **A** (B cancela). O perfil fica salvo. Enquanto o menu está aberto, o jogo recebe o controle parado.

O script também funciona em Tampermonkey/Kiwi: `http://IP-DA-TV:8080/boctv-remap.user.js`.

Limitações:
- Se o Android nem entrega o gatilho ao WebView (a fase 1 mostra L2 = `NENHUM`), nenhum script resolve.
- Se você usar o modo mouse e teclado (MKB) do Better xCloud, ele pode passar por cima da correção.

### Testes
```bash
node --test tools/remap.test.mjs   # unidade: perfis, overlay, encadeamento com o Better xCloud
node tools/e2e-remap.cjs           # ponta a ponta no Chromium headless (precisa do playwright)
```

## Fase 2b — TV Bro

### Por que o controle vira "mouse" no TV Bro
O cursor virtual do TV Bro consome **todo** movimento do controle (`DPADNavigationEventsAdapter`, no código do TV Bro), e o WebView dele não repassa eventos de gamepad para a página enquanto o cursor está ativo. Por isso a página (Gamepad API) não vê o controle.

### A correção
1. **Navegação direta** (opção do próprio TV Bro, no menu do cursor): esconde o cursor e envia o controle direto para a página. Para sair: VOLTAR no controle remoto ou segurar B no controle. Se a opção não aparecer, atualize o TV Bro.
2. Com o controle chegando à página, o L2/R2 tem o mesmo problema do Better xCloud. O TV Bro não tem userscript, mas executa URLs `javascript:`. Por isso a correção é um **favorito (bookmarklet)** com o mesmo script.

### Passo a passo
1. No app, abra **7. Corrigir no TV Bro** e escolha o perfil (separado do perfil do Better xCloud).
2. **Testar no TV Bro SEM correção**: com a Navegação direta ativa, o controle deve aparecer na página. Se não aparecer, o relatório avisa.
3. **Testar no TV Bro COM a correção**: L2 e R2 devem dar `OK`.
4. Nos sites de jogo: no celular, abra `http://IP-DA-TV:8080/favorito` e copie o **favorito completo**. Com o site aberto no TV Bro, selecione a barra de endereço, cole pelo teclado do app **Google TV** e confirme. Quando o controle é detectado, aparece "Boc-tv" no canto.
5. Salve como favorito do TV Bro para reusar. É preciso rodar de novo a cada página carregada.

O **favorito curto** da mesma página carrega o script direto do app Boc-tv. Ele é mais fácil de colar, mas só funciona com o Boc-tv aberto, e o site pode bloquear.

## Interface nova (Compose for TV) — em andamento

Feita para usar só com o controle remoto ou o controle de videogame, a 3 metros da TV:
- **Tema único** em `ui/theme/BocTheme.kt`: cores (acento verde `#4CD964`), tipografia (mínimo 18sp), espaçamentos, margem contra overscan e durações das animações.
- **Foco sempre visível:** o item focado cresce (1,08), sobe um pouco e ganha borda e brilho verdes.
- **Transições:** fade com leve deslizamento entre telas, e o ícone do cartão "voa" até o cabeçalho da tela.
- **Animações:** respeitam a escala de animação do sistema. Há um modo **Animações reduzidas** (Configurar), ligado sozinho em aparelhos de pouca RAM.
- **Navegação:** a tela lembra o item focado ao voltar. VOLTAR sai da tela. Clique de mouse também funciona.
- **Assistente de correção** (Testar controle → Corrigir L2/R2): pede "solte tudo", L2, R2 e analógico direito; detecta o eixo com a mesma análise do teste ao vivo (`TriggerAnalyzer`) e sugere o perfil (`ProfileSuggester`): LTRIGGER/BRAKE → Padrão, Z/RZ em −1 → Z/RZ repouso −1, Z/RZ em 0 → Z/RZ 0 a 1, RX/RY → RX/RY como gatilho, só tecla → Só botão. Aplica no Better xCloud e/ou TV Bro, e grava no relatório.
- **Testar controle:** nesta tela os botões do controle de videogame acendem o desenho em vez de mover o foco. O controle remoto continua navegando. Para sair pelo controle de videogame, segure B por 2 s.
- **Separação:** a UI só lê estado (`HomeUiState`, `SettingsUiState`) e pede ações. A lógica de correção não mudou.

| Tela | Situação |
|---|---|
| Início (faixa de status + 4 cartões) | pronta |
| Configurar (animações reduzidas, ferramentas avançadas) | pronta |
| Testar controle (controle desenhado ao vivo, barras de L2/R2, detalhes avançados) | pronta |
| Assistente de correção (passo a passo, detecção, perfil sugerido, aplicar) | pronta |
| Meus apps (Better xCloud e TV Bro: Corrigido/Original, perfil, instalar; botão do mini launcher) | pronta |
| Mini launcher (painel por cima do app registrado, aberto por um botão do controle) | pronto (experimental) |
| Perfis (prontos + seus, prévia ao vivo, usar no app, duplicar/editar/apagar) | pronta |

Screenshots (720p e 1080p) e uma animação em [`docs/screenshots/`](docs/screenshots/). Para gerar de novo, sem emulador:
`./gradlew testDebugUnitTest --tests '*ScreenshotTest*'` (Robolectric + Roborazzi).

A versão anterior do app continua acessível em **Configurar → Ferramentas avançadas**.

## Perfis

- **Prontos:** Automático, Padrão, Z/RZ (−1), Z/RZ (0 a 1), RX/RY como gatilho, Só botão e Calibrado.
- **Seus:** cópia editável de um perfil pronto. Para cada um de L2 e R2 você escolhe **eixo ou botão**, o **número** (− / +) e a **faixa** (de −1 a 1, de 0 a 1 ou automática) ou "liga/desliga". Também escolhe de quais eixos vem o **analógico direito**.
- Os perfis seus entram no script (`CONFIG.meus`), no menu dentro do jogo (View + Menu) e no mini launcher. Por isso é preciso colar o script de novo depois de criar ou editar um perfil.
- **Prévia ao vivo:** mostra o L2/R2 e o analógico direito que o jogo receberia com o perfil focado ou em edição. É uma aproximação: o app imita como o Chromium monta um controle desconhecido (`WebPadPreview`) e aplica o perfil como o script faz. A confirmação definitiva continua sendo o "Teste no navegador".

## Botões extras e mini launcher

**Botões extras** (pás traseiras L4/R4, C/Z, captura…): o Testar controle mostra cada um acendendo ao vivo, e o desenho tem **frente e traseira**. A traseira mostra gatilhos L2/R2 enchendo, LB/RB e as pás L4/R4, do jeito que você segura o controle. A vista vira sozinha (giro 3D, ou fade no modo reduzido) quando um botão extra é apertado, ou pelo botão **Ver trás/Ver frente**. **Identificar pás** pede para apertar a pá esquerda e depois a direita, e guarda qual botão cada uma envia. O Chromium/WebView **descarta** esses botões em controles que ele não conhece, então o Better xCloud e o TV Bro nunca os recebem. Para usar uma pá como outro botão em qualquer app, mapeie no app oficial **8BitDo Ultimate Software**, que grava no próprio controle.

**Mini launcher:** escolha um botão (de preferência um extra) em **Meus apps → Definir botão**. Dentro do Better xCloud ou do TV Bro, apertar esse botão abre um painel no canto superior da tela com:
- **Correção** Corrigido/Original;
- **Perfil** (OK passa para o próximo);
- atalhos para o **Assistente** e o **Testar controle**.

Ele só abre nos apps registrados; em qualquer outro app o botão funciona normalmente. Para fechar: VOLTAR, B ou o mesmo botão.

Como funciona, sem root e sem Shizuku:
- Um **serviço de Acessibilidade** do Boc-tv recebe o botão antes do app, sabe qual app está aberto e desenha o painel por cima.
- O script de correção cria na página controles invisíveis (`boctv-estado`, `boctv-alternar`, `boctv-proximo`, `boctv-anterior`, `boctv-perfil`). O serviço os lê e aciona pela árvore de acessibilidade.
- Por que não por rede: o Chromium atual bloqueia que uma página https (como o xbox.com) acesse `127.0.0.1`.

Para ativar o serviço: Meus apps → **Ativar serviço**, que abre Configurações → Acessibilidade → Boc-tv → ativar. O script precisa ser **colado de novo** (versão 0.4 ou mais nova) para ter a ponte.

Limitações:
- O painel só controla a correção se o script estiver na página. Sem o script, ele avisa e oferece o Assistente.
- Ainda não foi testado num Better xCloud de verdade: depende de o WebView do app expor a página à acessibilidade, o que costuma ser o padrão.

## Compilar

Requisitos: JDK 17+ e Android SDK (platform 35).

```bash
echo "sdk.dir=/caminho/do/Android/Sdk" > local.properties
./gradlew assembleRelease
# APK em app/build/outputs/apk/release/app-release.apk (o dist/boctv.apk é este: release roda bem mais liso na TV)
```

O APK é assinado com `keystore/boctv-debug.jks`, uma chave de teste versionada de propósito. Assim, versões novas instalam por cima das antigas. **Não use essa chave para nada sério.**

## Estrutura

| Arquivo | Função |
|---|---|
| `DeviceInfo.kt` | Descreve cada `InputDevice` (sources, vendor/product, eixos, teclas) e gera alertas |
| `LiveTestActivity.kt` | Captura KeyEvent/MotionEvent ao vivo + assistente L2/R2 |
| `WebGamepadActivity.kt` + `assets/gamepad.html` | Teste da Gamepad API no WebView do sistema |
| `ReportServer.kt` | Servidor HTTP local: relatório, script de correção e recebimento dos resultados da página |
| `assets/boctv-remap.js` | Script de correção de L2/R2 (perfis + overlay de troca de perfil) |
| `ScriptBuilder.kt` | Monta o script e o favorito (bookmarklet) com o perfil do app-alvo e a calibração |
| `FixActivity.kt` / `TvBro.kt` | Tela de correção por app (Better xCloud / TV Bro) e abertura de páginas no TV Bro |
| `Report.kt` / `Store.kt` | Monta, salva e persiste o relatório e as conclusões |

Sem dependências externas: só o framework Android e o stdlib do Kotlin. minSdk 26.

## Próximas fases

- **Perfil por app** já existe para os dois alvos (Better xCloud e TV Bro), porque a correção roda dentro de cada app. Detectar o app em foco só faria sentido com uma correção no nível do sistema.
- **Nível do sistema** (Shizuku + gamepad virtual): só se os scripts não bastarem ou para corrigir outros apps.
