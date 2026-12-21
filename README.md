# AuraGallery

Projeto base Android em Kotlin + Jetpack Compose + Material 3 pronto para gerar APK via **GitHub Actions** sem precisar do Android Studio.

## Como gerar o APK no GitHub

1. Descompacte este arquivo `.zip`.
2. Crie um repositório no GitHub.
3. Envie **todos os arquivos e pastas** (incluindo a pasta oculta `.github/`) para a branch `main`.
4. Vá até a aba **Actions** no GitHub.
5. Se necessário, clique em **Build Android APK** > **Run workflow**.
6. Ao finalizar, abra a execução concluída e baixe o arquivo em **Artifacts > AuraGallery-debug-apk**.
7. Extraia o `.zip` baixado e instale o `app-debug.apk` no seu Android.
