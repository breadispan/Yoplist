# Yoplist

**Versión actual:** `0.1.0` (`versionCode 1`)  
**Plataforma:** Android (`minSdk 26` / `targetSdk 35`) · **Moneda:** Peso argentino (`ARS`)

**Yoplist** es una aplicación Android *offline-first* pensada para registrar y controlar el gasto de una compra presencial mientras recorrés el supermercado o comercio con una sola mano, conociendo antes de llegar a la caja cuánto vas a pagar y cuál será el costo neto tras descuentos y reintegros.

---

## Qué hace actualmente (`v0.1.0`)

- **Ingreso rápido con una sola mano:** barra inferior fija para cargar importes en formato argentino (`1250`, `1.250,50`) sin formularios obligatorios, con opción de sumar descripción y etiqueta.
- **Cálculo inmediato en cascada:** suma y recalcula al instante cada ítem (`precio × cantidad`), los descuentos individuales y la promoción de medio de pago.
- **Descuentos por producto:** soporta porcentaje (`%`), monto fijo (`$` por línea o por unidad), `% en la 2da unidad` y `2x1`, con pausa/reactivación en 1 toque y botón rápido *"Subir a 2 u."*.
- **Promociones de medio de pago:** diferencia entre **descuento directo en caja** y **reintegro posterior con tope máximo**, mostrando en la cabecera el **Total en caja**, el **Reintegro estimado** y el **Costo neto estimado**, además de un comparador en vivo.
- **Etiquetas e historial completo:** catálogo de etiquetas reutilizables, múltiples listas activas, eliminación con **Deshacer (Undo)**, cierre en modo solo lectura con snapshot congelado, carga de **Total real del ticket**, reapertura, duplicación y archivado.
- **100% offline:** toda la persistencia corre localmente en el dispositivo mediante Room (SQLite).

---

## Estructura del proyecto

- `core-domain/`: módulo Kotlin puro con modelos financieros (`Money` en centavos `Long`), `PurchaseCalculator`, formateo/parseo `ARS` y tests unitarios (JUnit 5).
- `app/`: aplicación Android en Jetpack Compose + Material 3, MVVM/UDF, Hilt, Room y DataStore.
- `docs/`: documentación del producto y arquitectura ([PRD_Yoplist_v1.0.md](docs/PRD_Yoplist_v1.0.md), [ARQUITECTURA_Yoplist_v1.0.md](docs/ARQUITECTURA_Yoplist_v1.0.md), [MVP_ROADMAP_Yoplist.md](docs/MVP_ROADMAP_Yoplist.md)).

---

## Compilación y pruebas

Requisitos: **JDK 17 o 21** y **Android SDK (API 35)**.

```powershell
# Ejecutar tests unitarios y generar el APK debug
.\gradlew.bat :core-domain:test :app:testDebugUnitTest :app:assembleDebug
```

El APK debug compilado se genera en:

```text
app\build\outputs\apk\debug\app-debug.apk
```

---

## Próximas etapas planificadas

Según [MVP_ROADMAP_Yoplist.md](docs/MVP_ROADMAP_Yoplist.md), las siguientes iteraciones incorporarán:
- **Etapa 3:** política de conectividad (Wi-Fi / habilitación explícita de datos móviles) y carga por voz con **Groq Whisper** + fallback offline Android `es-AR`.
- **Etapa 4:** captura fotográfica y **OCR local** (CameraX + ML Kit) con chips de selección rápida de precios.
- **Etapa 5:** exportación offline a **CSV** / **XLSX**, respaldo manual JSON e integración con **Google Sheets**.
