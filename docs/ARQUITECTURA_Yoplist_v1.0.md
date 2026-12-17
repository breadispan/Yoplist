# Arquitectura Técnica y Stack Tecnológico — Yoplist (v1.0)

Este documento traduce las definiciones funcionales de [PRD_Yoplist_v1.0.md](./PRD_Yoplist_v1.0.md) en una arquitectura concreta para **Android** enfocada en operación *offline-first*, respuesta inmediata con una sola mano, precisión financiera y bajo peso de dependencias.

---

## 1. Stack Tecnológico Recomendado

| Capa / Capacidad | Tecnología elegida | Justificación técnica |
| :--- | :--- | :--- |
| **Lenguaje y SDK** | Kotlin 2.x · `minSdk 26` (Android 8.0) · `targetSdk 35` | Cobertura >97% de dispositivos Android activos; habilita `java.time`, `Autofill` y APIs modernas de audio/cámara sin compatibilidad heredada pesada. |
| **UI** | Jetpack Compose + Material 3 + Navigation Compose | UI declarativa ideal para actualizaciones reactivas instantáneas de totales, BottomSheets de confirmación y ergonomía inferior para una sola mano. |
| **Arquitectura y DI** | MVVM + UDF (Unidirectional Data Flow) + Hilt | Estado predecible (`StateFlow<UiState>`), separación estricta de dominio puro e inyección estándar en Android. |
| **Concurrencia** | Kotlin Coroutines + Flow | Pipelines reactivos de cálculo (`combine`) y ejecución asíncrona no bloqueante para Room, audio, OCR y red. |
| **Persistencia local** | Room (SQLite) + Jetpack DataStore (Preferences) | Consultas relacionales rápidas, integridad transaccional y guardado instantáneo; DataStore para preferencias simples (formato, política de datos). |
| **Seguridad local** | Android Keystore + Tink / EncryptedSharedPreferences | Almacenamiento cifrado de la API Key de Groq y tokens OAuth en el dispositivo. |
| **Cámara y OCR** | CameraX (`camera-camera2`, `camera-lifecycle`, `camera-view`) + **ML Kit Text Recognition v2 (Bundled)** | La variante *bundled* incluye el modelo dentro del APK: funciona **100% offline desde el primer uso**, sin esperar descargas de Google Play Services. |
| **Voz (Nube + Offline)** | **Ktor Client** (u OkHttp) → Groq Whisper (`whisper-large-v3-turbo`) + Android `SpeechRecognizer` (`es-AR` offline) | `whisper-large-v3-turbo` ofrece latencia muy baja y alta precisión en español; `SpeechRecognizer` sirve como fallback local sin conexión. |
| **Red y Serialización** | OkHttp / Ktor + `kotlinx.serialization` | Cliente liviano sin reflexión pesada ni sobrecarga de memoria. |
| **Exportación local** | Generador **CSV** (UTF-8 + BOM) y **XLSX** OOXML liviano en Kotlin puro (`ZipOutputStream`) + `FileProvider` / SAF | Evita Apache POI (muy pesado en DEX/memoria para Android). Un escritor OOXML puro pesa <15 KB y genera `.xlsx` nativos offline. |
| **Google Sheets** | `AuthorizationClient` (Play Services Auth) + REST API v4 (`Sheets` + `Drive v3` con scope `drive.file`) | Evita el SDK Java pesado (`google-api-client-android` + Guava/Jackson); el scope `drive.file` limita acceso solo al Spreadsheet `"Yoplist"` creado por la app. |

---

## 2. Arquitectura General (Clean Architecture + Módulos)

Se recomienda una estructura de **2 módulos** (simple de mantener, pero con dominio 100% aislado de Android para tests ultrarrápidos en JVM):

```text
Yoplist/
├── core-domain/                  # Kotlin puro (sin dependencias de Android)
│   ├── model/                    # Money, ShoppingList, ShoppingItem, Discounts, Promotion
│   ├── calculator/               # PurchaseCalculator (cascada exacta de totales y topes)
│   ├── parser/
│   │   ├── SpanishVoicePurchaseParser.kt
│   │   └── ArPriceExtractor.kt   # Lógica pura de scoring de precios desde bloques de texto
│   └── export/                   # Modelos y formateadores tabulares agnósticos
│
└── app/                          # Módulo Android
    ├── di/                       # Módulos Hilt (Database, Network, Audio, Ocr, Export)
    ├── data/
    │   ├── local/
    │   │   ├── db/               # YoplistDatabase, Entities, DAOs, TypeConverters
    │   │   ├── datastore/        # UserPreferencesDataStore
    │   │   └── security/         # SecureCredentialStore (API key Groq)
    │   ├── network/              # NetworkPolicyMonitor (Wi-Fi vs Datos móviles)
    │   ├── voice/                # AudioRecorder, GroqWhisperDataSource, OfflineSpeechDataSource
    │   ├── ocr/                  # MlKitOcrProcessor (adapta ImageProxy -> TextBlocks)
    │   ├── export/               # CsvExporter, XlsxExporter, GoogleSheetsExporter, BackupManager
    │   └── repository/           # Implementaciones de repositorios
    └── ui/
        ├── theme/                # Tipografía grande, alto contraste, esquema Material 3
        ├── components/           # Barra inferior rápida, chips de precio OCR, panel de totales
        ├── shopping/             # Pantalla principal de compra activa
        ├── discounts/            # Panel / pantalla de promociones y medios de pago
        ├── history/              # Listas activas, finalizadas y archivadas
        └── settings/             # Etiquetas, voz/Groq, datos móviles, respaldo y export
```

### Flujo Unidireccional de Datos (UDF)
```text
[UI Compose] --(UiAction)--> [ViewModel] --> [Domain UseCase / Repository]
     ^                                                   |
     |______________(StateFlow<UiState>)_________________|
```
- **Regla de oro:** la UI nunca calcula descuentos ni parsea precios; observa un `StateFlow` emitido por el `ViewModel`, donde `PurchaseCalculator` recalcula los totales en memoria de forma determinística ante cualquier cambio en Room.

---

## 3. Diseño del Dominio Financiero (`core-domain`)

### 3.1 Representación monetaria exacta
- Todos los importes se almacenan y operan internamente en **centavos (`Long`)** mediante un `@JvmInline value class Money(val cents: Long)` (soporta hasta $\approx 9 \times 10^{16}$ pesos sin pérdida de precisión) y se operan con `BigDecimal` (`RoundingMode.HALF_UP`) al aplicar porcentajes.
- Nunca se utiliza `Double` o `Float` para precios, descuentos ni totales.

### 3.2 Modelo de descuentos y motor `PurchaseCalculator`
```kotlin
sealed interface ItemDiscount {
    data class Percentage(val percent: BigDecimal) : ItemDiscount
    data class FixedAmount(val amount: Money, val perUnit: Boolean = false) : ItemDiscount
    data class SecondUnitPercentage(val percent: BigDecimal) : ItemDiscount
    data object TwoForOne : ItemDiscount
}

enum class PromotionType { DIRECT_DISCOUNT, CASHBACK_REBATE }

data class PaymentPromotion(
    val id: String,
    val name: String,
    val percent: BigDecimal,
    val maxCap: Money?,              // null = sin tope
    val type: PromotionType,
    val conditions: String?
)
```

**Algoritmo de cálculo en cascada:**
1. Por cada ítem:
   - `lineGross = unitPrice * quantity`
   - Si `isDiscountActive` y hay `discount`:
     - `Percentage(p)`: `lineGross * p / 100`
     - `FixedAmount(m, perUnit)`: `min(lineGross, if (perUnit) m * quantity else m)`
     - `SecondUnitPercentage(p)`: `pairs = floor(quantity / 2)`; descuento = `pairs * unitPrice * p / 100`
     - `TwoForOne`: equivalente a `SecondUnitPercentage(100)`
   - `lineNet = lineGross - lineDiscount`
2. Agregación de lista:
   - `grossSubtotal = sum(lineGross)`
   - `individualDiscountsTotal = sum(lineDiscount)`
   - `subtotalAfterIndividual = grossSubtotal - individualDiscountsTotal`
3. Promoción de medio de pago (si está activa):
   - `rawBenefit = subtotalAfterIndividual * promo.percent / 100`
   - `cappedBenefit = promo.maxCap?.let { min(rawBenefit, it) } ?: rawBenefit`
   - `capReached = promo.maxCap != null && rawBenefit >= promo.maxCap`
   - Si `DIRECT_DISCOUNT`:
     - `checkoutTotal = subtotalAfterIndividual - cappedBenefit`
     - `estimatedCashback = Money.ZERO`
   - Si `CASHBACK_REBATE`:
     - `checkoutTotal = subtotalAfterIndividual`
     - `estimatedCashback = cappedBenefit`
   - `estimatedNetCost = checkoutTotal - estimatedCashback`

---

## 4. Base de Datos Local (Room) y Snapshots

### 4.1 Entidades principales
1. **`shopping_lists`**
   - `id` (UUID String, PK)
   - `name` (String?)
   - `status` (`ACTIVE`, `FINALIZED`, `ARCHIVED`)
   - `currencyCode` (`"ARS"`)
   - `createdAt`, `updatedAt`, `finalizedAt` (Long epoch ms)
   - `activePromotionId` (String?, FK soft)
   - `frozenPromotionJson` (String? — poblado al finalizar)
   - `frozenSummaryJson` (String? — totales congelados al finalizar)
   - `realTicketTotalCents` (Long? — carga opcional en compras finalizadas)
2. **`shopping_items`**
   - `id` (UUID String, PK)
   - `listId` (FK → `shopping_lists.id`, `onDelete = CASCADE`, indexado)
   - `unitPriceCents` (Long)
   - `quantity` (BigDecimal serializado como String o Long en milésimas para soportar decimales opcionales)
   - `description` (String?)
   - `tagId` (String?, FK → `tags.id`, `onDelete = SET_NULL`)
   - `tagNameSnapshot` (String? — conserva el nombre si luego se renombra/borra la etiqueta en listas cerradas)
   - `discountType`, `discountValue`, `discountPerUnit`, `isDiscountActive`
   - `inputSource` (`MANUAL`, `VOICE_GROQ`, `VOICE_OFFLINE`, `OCR`)
   - `needsReview` (Boolean)
   - `createdAt`, `sortOrder`
3. **`tags`**
   - `id`, `name` (unique), `colorHex`, `usageCount`
4. **`payment_promotions`**
   - `id`, `name`, `percent`, `maxCapCents`, `promotionType`, `conditions`, `isArchived`

### 4.2 Garantía de inmutabilidad en compras finalizadas
- Al marcar una lista como `FINALIZED`, una transacción Room (`@Transaction`):
  1. Actualiza `status = FINALIZED` y `finalizedAt`.
  2. Persiste en `frozenPromotionJson` y `frozenSummaryJson` el snapshot exacto de la promoción y totales calculados.
  3. Bloquea mutaciones en el `Repository` si `status != ACTIVE` (salvo actualizar `realTicketTotalCents`, archivar o ejecutar explícitamente `reopenList()`).

---

## 5. Política de Conectividad (`NetworkPolicyMonitor`)

Para cumplir la regla estricta de la sección 7.2 del PRD (no consumir datos móviles sin autorización explícita):

- `NetworkPolicyMonitor` escucha cambios del sistema mediante `ConnectivityManager.registerDefaultNetworkCallback` y expone:
  ```kotlin
  enum class NetworkAccessState {
      WIFI_AVAILABLE,          // Red online permitida automáticamente
      CELLULAR_BLOCKED,        // Solo datos móviles; bloqueado por política
      CELLULAR_ALLOWED,        // Solo datos móviles; usuario habilitó acceso
      OFFLINE                  // Sin conectividad física
  }
  ```
- **Comportamiento de UI y Data:**
  - Los botones de **Google Sheets** y modo nube de **Groq Whisper** observan `NetworkAccessState`.
  - Si el estado es `CELLULAR_BLOCKED`, las acciones online aparecen deshabilitadas (en gris) y la barra superior/panel muestra el botón **"Habilitar datos móviles"** (con alcance configurable: *"Solo por esta compra"* o *"Permitir siempre"*).
  - Ningún cliente HTTP (`OkHttp` / `Ktor`) ejecuta una petición externa sin pasar por un `Interceptor` que valide `state == WIFI_AVAILABLE || state == CELLULAR_ALLOWED`.

---

## 6. Pipeline de Reconocimiento de Voz (Groq Whisper + Fallback)

### 6.1 Flujo operativo
```text
[Botón Mic]
   ├──(Wi-Fi o Datos habilitados + API Key presente)──> Grabación AAC .m4a (16kHz mono)
   │                                                          │
   │                                                          v
   │                                                 POST Groq Whisper API
   │                                                          │
   │                                            (Error red / timeout 8s / sin key)
   │                                                          │
   └──(Offline / Datos bloqueados / Fallback)─────────────────┴──> Android SpeechRecognizer (es-AR offline)
                                                                          │
                                                                          v
                                                            SpanishVoicePurchaseParser
                                                                          │
                                                                          v
                                                       BottomSheet / Preview editable (1 toque)
```

### 6.2 Detalles de integración Groq Whisper
- **Endpoint:** `POST https://api.groq.com/openai/v1/audio/transcriptions` (`multipart/form-data`).
- **Parámetros:**
  - `model`: `"whisper-large-v3-turbo"`
  - `language`: `"es"`
  - `temperature`: `"0"`
  - `response_format`: `"json"`
  - `prompt`: *"Precios en pesos argentinos y productos de supermercado: mil doscientos, tres mil quinientos detergente, doce mil novecientos noventa con cincuenta."* (sesga el vocabulario hacia importes y productos locales).
- **Audio temporal:** grabado en `context.cacheDir/voice_tmp.m4a` y eliminado obligatoriamente en un bloque `finally` inmediatamente después de recibir la respuesta HTTP.
- **Credencial:** en v1 (sin backend propio), el usuario configura su API Key de Groq en *Configuración → Voz*, almacenada cifrada con Android Keystore. En versiones futuras puede reemplazarse por un endpoint proxy sin cambiar la interfaz `VoiceTranscriptionDataSource`.

### 6.3 Parser determinístico `SpanishVoicePurchaseParser`
- Normaliza el texto (minúsculas, quita signos de puntuación redundantes y símbolos `$`).
- Detecta tokens numéricos en dígitos (`"3500"`, `"3.500,50"`) o palabras en español (`"ciento cincuenta mil"`, `"dos mil cuatrocientos cincuenta con veinte"`, `"un millón doscientos mil"`).
- Extrae el bloque numérico como `Money` y el texto restante (limpiando conectores iniciales/finales como *"de"*, *"por"*, *"pesos"*) como `description`.
- Si no encuentra importe válido o detecta múltiples números ambiguos, marca `needsReview = true` y abre edición rápida sin descartar el texto transcrito.

---

## 7. Pipeline de Fotografía y OCR Local (CameraX + ML Kit)

### 7.1 Captura sin almacenamiento persistente
- Se utiliza `CameraX` con `ImageCapture.takePicture(executor, OnImageCapturedCallback)` para recibir un `ImageProxy` **directamente en memoria RAM** (sin guardar archivos `.jpg` en galería ni en almacenamiento interno), convirtiéndolo a `InputImage.fromMediaImage(...)` para ML Kit y cerrando `imageProxy.close()` en `finally`.
- Controles en visor: botón de **linterna (torch)** para góndolas con poca luz y **tap-to-focus**.

### 7.2 Heurística `ArPriceExtractor`
ML Kit devuelve `Text.TextBlock` → `Line` → `Element` junto con su `boundingBox` (`Rect`). `ArPriceExtractor` procesa esa estructura con las siguientes reglas:
1. **Normalización OCR numérica:** corrige confusiones típicas solo dentro de tokens candidatos a precio (`$` seguido de texto o secuencias numéricas), ej. `O → 0`, `l/I → 1`, `S → 5`.
2. **Detección de formato `es-AR`:**
   - Miles con punto y decimales con coma (`1.299,90`, `14.500`).
   - Casos sin separador de miles o con punto decimal por carteles mal impresos (`1299.90` vs `1.299`).
3. **Scoring de candidatos (para ordenar los chips):**
   - **+Puntos:** tiene símbolo `$` cercano, mayor altura relativa de `boundingBox` (precio principal del cartel), alineación central/inferior típica del precio vigente.
   - **-Puntos (etiquetado secundario):** línea contiene indicadores de precio unitario (`"x kg"`, `"x lt"`, `"x 100g"`, `"c/u"`), precio anterior (`"antes"`, `"lista"`, `"regular"`), o cuotas (`"cuotas"`, `"sin interés"`).
4. **UI de confirmación en 1 toque:**
   - Se presenta un BottomSheet compacto sobre la vista congelada con **chips tocables** para cada importe detectado (ej. `[$ 2.490]`, `$ 3.100`, `$ 4.980/kg`), preseleccionando el de mayor puntaje.
   - El usuario confirma con 1 toque (`Agregar`), cambia de chip si eligió otro número del cartel, o edita el monto antes de guardar.

---

## 8. Exportación (CSV, XLSX y Google Sheets)

| Formato | Conectividad | Implementación | Estructura generada |
| :--- | :--- | :--- | :--- |
| **CSV** | Offline | Kotlin puro + UTF-8 con BOM (`\uFEFF`) | Columnas por ítem + bloque final con totales, descuento individual, promoción, reintegro y total real del ticket. Compartido vía `FileProvider` o guardado por SAF. |
| **XLSX** | Offline | Escritor OOXML liviano (`ZipOutputStream` + XML válidos) | Libro con 2 hojas: `Detalle` (productos, etiquetas, cantidades, descuentos, netos) y `Resumen` (totales en cascada, promoción, reintegro y ticket real). |
| **Google Sheets** | Online (`WIFI` o `CELLULAR_ALLOWED`) + OAuth | `AuthorizationClient` (scope `drive.file`) + Drive/Sheets REST API | Busca (o crea si no existe) el Spreadsheet maestro **`"Yoplist"`**. Agrega/actualiza la fila de la compra en la pestaña **`Resumen`** y crea una pestaña por compra (ej. `2026-12-09 Supermercado`) con el detalle completo. |

### Respaldo local (Backup)
- Exportación/importación de un archivo `.json` versionado (`schemaVersion: 1`) que incluye listas, ítems, etiquetas y promociones para restauración manual ante cambio de dispositivo.

---

## 9. Estrategia de Testing

1. **Tests unitarios JVM (`core-domain`) — Alta cobertura obligatoria:**
   - `PurchaseCalculatorTest`: validación de los 4 descuentos individuales, cantidades `1..N`, cascada con descuento directo vs. reintegro con tope, topes alcanzados y no alcanzados, redondeos en ARS.
   - `SpanishVoicePurchaseParserTest`: 50+ frases reales argentinas (*"mil doscientos"*, *"ciento cincuenta mil trescientos detergente"*, *"doce mil novecientos noventa con cincuenta"*, frases ambiguas o sin número).
   - `ArPriceExtractorTest`: bloques simulados con múltiples precios (vigente, tachado, por kilo, cuotas, `$ 1.299,90`).
2. **Tests de integración Android (`app/androidTest`):**
   - `YoplistDatabaseTest` con Room in-memory: cascada de borrado, congelamiento de snapshot al finalizar compra y reapertura.
   - `XlsxExporterTest` y `CsvExporterTest`: validación estructural del ZIP/XML generado y BOM UTF-8.
3. **Tests de UI (Compose):**
   - Flujo de carga rápida manual consecutiva, actualización inmediata de totales y bloqueo/desbloqueo por estado de conectividad (`CELLULAR_BLOCKED` → `CELLULAR_ALLOWED`).
