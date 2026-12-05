# GZI TOOLS (Open Source Edition)

Utilitário open source em Kotlin para Android voltado a ajuste gráfico, taxa de atualização, resolução/DPI, sensibilidade, mira flutuante e monitoramento de FPS/CPU em tempo real via **Shizuku**.

## Funcionalidades

- **Biblioteca de Jogos**: adicione e gerencie jogos instalados com busca rápida, status dos ajustes ativos por jogo e lançamento direto.
- **Pixel Lab (Android 15+)**: ajustes via ANGLE (`forceNearestFiltering`, `forceNearestMipFiltering`, `forceTextureLodOffset`) com presets (`Suave`, `Arcade`, `Block Max`, `Manual`) e preview interativo antes/depois.
- **Modo Leve / Grafik Burik (Android 11+)**: redução de escala de renderização por jogo via `cmd game` (com fallback `am compat`) + trava na maior taxa de atualização suportada.
- **Sensibilidade**: ajuste rápido de velocidade do ponteiro (`pointer_speed`) com restauração automática para o valor original.
- **Painel Flutuante em Jogo (`OverlayService`)**:
  - Alça lateral posicionável na borda esquerda ou direita.
  - Gauge de **FPS em tempo real** (`SurfaceFlinger --latency`), **CPU %** (`/proc/stat`) e **Temperatura da Bateria**.
  - Seletor de taxa de atualização (`60 / 90 / 120 / 144 Hz`).
  - Controle de **Áudio** (mídia) e **Brilho** (manual ou automático).
  - **Mira Flutuante (Crosshair)**: 8 estilos vetoriais + miras PNG (`assets/crosshair/` ou `Android/data/com.gzitools/files/crosshair`), controle de tamanho, opacidade, deslocamento fino X/Y e cor (aplicada tanto em vetores quanto em PNGs).
  - **Resolução & DPI**: presets rápidos (`75%`, `85%`, `100%`) e campos manuais com proteção contra inversão de orientação e restauração (`RESET`).
  - **Auto-reversão de segurança**: restaura alterações automaticamente após 5 minutos fora do jogo (configurável).

## Requisitos

- Android 8.0+ (`minSdk 26`, `targetSdk 34`).
- [Shizuku](https://shizuku.rikka.app/) instalado e ativo (ADB sem fio ou root).
- Permissões de sobreposição (`SYSTEM_ALERT_WINDOW`) e escrita de configurações (`WRITE_SETTINGS`).

## Compilação

### Via Android Studio / Gradle
Abra a pasta raiz do projeto no Android Studio e execute `./gradlew assembleRelease` (ou `assembleDebug`).

### Via linha de comando (Termux / Linux com `aapt2`, `kotlinc`, `d8`, `apksigner`)
Veja o script `build_apk.sh` na raiz do repositório.

## Licença

Distribuído sob a licença **MIT**. Veja [LICENSE](LICENSE).
