# Boc-tv — correção de L2/R2 do controle na Google TV

Objetivo: fazer o **Better xCloud** e o **TV Bro** reconhecerem o controle (8BitDo Ultimate 2) como gamepad, com L2/R2 funcionando, numa Google TV **sem root**.

O projeto vai por fases. Esta é a **Fase 1: diagnóstico**. Ela descobre em que ponto o L2/R2 se perde: no Android (classificação do controle) ou no WebView/Chromium (mapeamento da Gamepad API).

## Instalar na TV (sem PC)

APK pronto: [`dist/boctv-diagnostico.apk`](dist/boctv-diagnostico.apk)

**Opção A — app Downloader na TV**
1. Instale o **Downloader** (AFTVnews) pela Play Store da TV.
2. Em Configurações → Sistema → Sobre, clique 7× em "Build do SO" para ativar as opções de desenvolvedor.
3. Em Configurações → Apps → Segurança e restrições → **Fontes desconhecidas**, permita o Downloader.
4. No Downloader, digite a URL:
   `https://github.com/junichel20123-u/Boc-tv/raw/ccr-8ae0e430-4vufiy/dist/boctv-diagnostico.apk`
5. Instale. O app aparece no launcher como **Boc-tv Controle**.

**Opção B — pelo celular**
Baixe o APK no celular pelo link acima e envie para a TV com o app **Send Files to TV**. Depois abra o arquivo na TV com um gerenciador de arquivos que tenha permissão de fontes desconhecidas.

**Com PC (referência)**
```bash
adb connect IP-DA-TV:5555        # ou o par/porta da "Depuração sem fio"
adb install -r dist/boctv-diagnostico.apk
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

## Compilar

Requisitos: JDK 17+ e Android SDK (platform 35).

```bash
echo "sdk.dir=/caminho/do/Android/Sdk" > local.properties
./gradlew assembleDebug
# APK em app/build/outputs/apk/debug/app-debug.apk
```

O APK é assinado com `keystore/boctv-debug.jks`, uma chave de teste versionada de propósito. Assim, versões novas instalam por cima das antigas. **Não use essa chave para nada sério.**

## Estrutura

| Arquivo | Função |
|---|---|
| `DeviceInfo.kt` | Descreve cada `InputDevice` (sources, vendor/product, eixos, teclas) e gera alertas |
| `LiveTestActivity.kt` | Captura KeyEvent/MotionEvent ao vivo + assistente L2/R2 |
| `WebGamepadActivity.kt` + `assets/gamepad.html` | Teste da Gamepad API no WebView do sistema |
| `ReportServer.kt` | Servidor HTTP local: relatório e recebimento dos resultados da página |
| `Report.kt` / `Store.kt` | Monta, salva e persiste o relatório e as conclusões |

Sem dependências externas: só o framework Android e o stdlib do Kotlin. minSdk 26.

## Próximas fases (dependem do relatório)

- **Better xCloud**: script que remapeia `navigator.getGamepads()` com perfis prontos (LTRIGGER/RTRIGGER, BRAKE/GAS, Z/RZ com repouso −1, RX/RY, só botão).
- **TV Bro**: só tem correção no nível do sistema. Caminho: Shizuku (via depuração sem fio) criando um gamepad virtual, com um experimento mínimo antes para ver se a TV permite.
