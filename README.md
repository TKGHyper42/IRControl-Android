# IR Control Testing

App Android para controlar el emisor infrarrojo mediante `ConsumerIrManager`.

## Funciones

- Detección del emisor IR.
- Frecuencia portadora configurable según el hardware.
- Ciclo de actividad de ráfaga ajustable del 0 al 100 %; 0 % no emite.
- Temporizador de 15 s a 10 min en 40 pasos de 15 s.
- Siempre encendido supervisado: sin temporizador, con confirmación de riesgos, parada al salir y protección térmica.
- Rangos del hardware y frecuencia personalizada experimental: entero positivo en Hz, incluso fuera del rango informado; el HAL puede rechazarla.
- Diagnóstico de estado térmico del sistema, frecuencia, patrones enviados, tiempo de sesión y tiempo activo programado.
- Bloqueo térmico a partir del estado moderado (Android 10+); no mide la temperatura del LED.
- Sesiones superiores a 30 s o actividad superior al 20 % requieren diagnóstico térmico disponible. Las configuraciones experimentales requieren confirmación.
- La emisión sigue siendo pulsada, no corriente continua. Las lecturas no verifican emisión óptica.
- Prueba rápida de 100 ms.
- Pausa de 3 segundos entre sesiones y apagado al salir.

## Descargar

[Releases](https://github.com/TKGHyper42/IRControl-Android/releases) · [Builds de prueba](https://github.com/TKGHyper42/IRControl-Android/actions/workflows/build-apk.yml)

## Compilar

Requiere JDK 17 y Android SDK API 37.

```bash
gradle :app:assembleDebug
```

## Licencia

[MIT](LICENSE)
