# Super Kart TV 3D

Jogo de corrida de kart em 3D para Android TV, com controles por gamepad (DualShock 4 e similares), 3 pistas, 6 pilotos e 10 tipos de itens.

## Requisitos

- JDK 17
- Android SDK (compileSdk 36)
- Gradle 8.14.3

## Compilar e instalar

Ajuste os caminhos de `JAVA_HOME`, `ANDROID_HOME`, Gradle e o IP da TV em `compilar_e_instalar.bat` e execute:

```bat
compilar_e_instalar.bat
```

Ou compile apenas o APK:

```bat
gradle assembleDebug
```

O APK gerado fica em `app/build/outputs/apk/debug/app-debug.apk`.

## Controles (gamepad)

| Ação | Botão |
|---|---|
| Acelerar | R2 / Cruz |
| Frear | D-pad baixo |
| Virar | Analógico esquerdo / D-pad |
| Drift / Mini-turbo | R1 / L2 |
| Usar item | L1 / Quadrado / Círculo |
| Trocar câmera | Triângulo (Y) |
| Pausar | Options / Start |
