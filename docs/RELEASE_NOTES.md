App para Android TV / Google TV que corrige os gatilhos **L2/R2** de controles que o Better xCloud e o TV Bro não reconhecem direito (feito para o 8BitDo Ultimate 2). **Não precisa de root.**

### Instalar
Baixe o **`boctv.apk`** abaixo, ou pela própria TV no endereço fixo da versão mais recente:
`https://github.com/junichel20123-u/Boc-tv/releases/latest/download/boctv.apk`

Na TV, permita "Fontes desconhecidas" para o navegador ou o Downloader. A instalação vai por cima das versões anteriores.

### O que tem
- **Testar controle:** desenho ao vivo de frente e de trás, gatilhos L2/R2, analógicos, botões extras e identificação das pás.
- **Assistente de correção:** detecta como o controle envia L2/R2 e sugere o perfil certo.
- **Meus apps:** correção Corrigido/Original e perfil para o Better xCloud e o TV Bro.
- **Perfis:** perfis prontos e os seus, com prévia ao vivo, duplicar, editar e apagar.
- **Mini launcher dentro do jogo:** segurando View + Menu (ou outra combinação escolhida em Meus apps), abre um painel no Better xCloud ou no TV Bro para ligar/desligar a correção e trocar o perfil.
- **Ferramentas avançadas:** diagnóstico completo e relatório pelo celular em `http://IP-DA-TV:8080`.

### Primeiros passos
1. Testar controle → **Corrigir L2/R2** → **Usar no Better xCloud**.
2. Meus apps → **Instalar**: no celular, abra `http://IP-DA-TV:8080/script` e cole o script em Better xCloud → Configurações → Custom userscript.
3. No jogo, segure **View + Menu por 1,5 s** para abrir o mini launcher.

### Novidades da 0.11.0
- **Layout Nintendo → Xbox:** se o controle estiver no modo Switch (A↔B e X↔Y trocados), ligue em Meus apps → **Layout dos botões** ou no mini launcher. O padrão é **Xbox**.
- **Mini launcher mais confiável:** o script agora lê o controle por conta própria, então o painel abre mesmo antes de o jogo ler o controle. Ao carregar, aparece o aviso **"Boc-tv 0.7 ativo"**: se ele não aparecer, o script não carregou.
- **A correção continua valendo quando o Better xCloud troca a leitura do controle** (modo mouse e teclado).
- **Diagnóstico no painel:** mostra o controle que chegou à página e se o jogo está lendo pela correção.
- **Automático melhorado:** gatilhos em eixos extras de 0 a 1 também são reconhecidos.
- **Testar controle:** para sair, segure **B** ou **View + Menu** por 1,5 s (com barra de progresso); o VOLTAR do controle remoto sai na hora. A tela avisa quando o controle parece estar no modo Switch.
- **Cole o script de novo** (Meus apps → Instalar) para ter tudo isso no Better xCloud e no TV Bro.

### Avisos
- Ainda não foi validado numa TV real. Se algo não funcionar, envie o relatório (`http://IP-DA-TV:8080`).
- O APK é assinado com uma chave de teste.

Detalhes completos no [README](https://github.com/junichel20123-u/Boc-tv#readme).
