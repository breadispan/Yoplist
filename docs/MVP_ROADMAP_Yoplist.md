# Plan de Etapas del MVP — Yoplist

Basado en [PRD_Yoplist_v1.0.md](./PRD_Yoplist_v1.0.md) y [ARQUITECTURA_Yoplist_v1.0.md](./ARQUITECTURA_Yoplist_v1.0.md). Cada etapa entrega un incremento funcional verificable de punta a punta.

---

## Etapa 0 — Fundamentos y Motor Financiero *(en curso)*
- **Objetivo:** dejar la base compilable del proyecto Android y validar el corazón aritmético sin depender de UI ni base de datos.
- **Entregables:**
  - Proyecto Gradle multi-módulo (`:core-domain` en Kotlin puro + `:app` Android/Compose) con Version Catalog (`libs.versions.toml`).
  - Modelos de dominio exactos (`Money` en centavos `Long`, `ShoppingItem`, `ItemDiscount`, `PaymentPromotion`, `PurchaseSummary`).
  - Motor `PurchaseCalculator` con cascada completa y tope de reintegro.
  - Suite de tests unitarios JVM para todos los casos de descuento, cantidades y redondeos.
- **Criterio de salida:** `:core-domain:test` pasando al 100%.

---

## Etapa 1 — Persistencia Local (Room) + Pantalla Principal (Ingreso Manual)
- **Objetivo:** app utilizable en el supermercado con carga manual rápida 100% offline.
- **Entregables:**
  - Base de datos Room (`YoplistDatabase`, entidades, DAOs, migraciones iniciales y DI con Hilt).
  - Repositorios reactivos con `Flow` conectados a `PurchaseCalculator`.
  - Pantalla principal para una sola mano: totales fijos arriba, lista scrolleable en el centro y barra inferior fija (campo numérico `es-AR` + botón confirmar).
  - Edición inline de cantidad (`-`/`+`), descripción, etiqueta (CRUD básico de etiquetas) y eliminación con *Undo*.
- **Criterio de salida:** cargar, editar y borrar ítems manualmente manteniendo persistencia tras cerrar/reiniciar la app.

---

## Etapa 2 — Descuentos, Promociones y Ciclo de Vida de Listas
- **Objetivo:** soportar toda la lógica de ahorro real en Argentina y cerrar/consultar compras.
- **Entregables:**
  - Selector de descuento individual por ítem (`%`, monto fijo, `N%` 2da unidad, `2x1`) con toggle activo/inactivo.
  - Panel de promociones de medio de pago (descuento directo vs. reintegro posterior con tope) + comparador *con vs. sin promo*.
  - Cierre de compra (`FINALIZED`): modo solo lectura, snapshot JSON congelado, carga opcional de *"Total real del ticket"* y botón *"Reabrir"*.
  - Pantalla de Historial (`Activas`, `Finalizadas`, `Archivadas`) + duplicar lista.
- **Criterio de salida:** los totales en caja y neto estimado coinciden con los tests de Etapa 0 y las compras finalizadas no mutan si se editan promos globales.

---

## Etapa 3 — Conectividad y Captura por Voz (Groq Whisper + Fallback Offline)
- **Objetivo:** sumar precios dictando con una mano sin comprometer datos móviles.
- **Entregables:**
  - `NetworkPolicyMonitor` (estados `WIFI_AVAILABLE`, `CELLULAR_BLOCKED`, `CELLULAR_ALLOWED`, `OFFLINE`) + botón explícito para habilitar datos móviles.
  - `SpanishVoicePurchaseParser` en `:core-domain` con suite de unit tests (`"mil doscientos"`, `"tres mil quinientos detergente"`, `"doce mil novecientos noventa con cincuenta"`).
  - Grabación temporal `.m4a` + cliente Groq (`whisper-large-v3-turbo`) con borrado inmediato en `finally`.
  - Fallback automático a Android `SpeechRecognizer` offline (`es-AR`) y pantalla de Configuración (API Key cifrada en Keystore).
- **Criterio de salida:** dictado funcional por Groq en Wi-Fi, bloqueo respetado en datos móviles sin permiso y fallback offline operativo.

---

## Etapa 4 — Fotografía y OCR Local (CameraX + ML Kit)
- **Objetivo:** capturar precios de carteles de góndola 100% offline.
- **Entregables:**
  - `ArPriceExtractor` en `:core-domain` con unit tests para múltiples precios (`$ 1.299,90`, tachados, por kilo, cuotas).
  - Visor CameraX con linterna, tap-to-focus y análisis en memoria RAM (`ImageProxy` → `InputImage`, sin guardar fotos).
  - ML Kit Text Recognition v2 (variante *bundled* offline).
  - BottomSheet con **chips tocables** de importes detectados para confirmar con 1 toque o editar.
- **Criterio de salida:** detección y confirmación de precios en menos de 3 segundos en modo avión, sin archivos residuales en disco.

---

## Etapa 5 — Exportación (CSV, XLSX, Google Sheets) y Respaldo
- **Objetivo:** sacar los datos de la app hacia planillas locales o en la nube y resguardar el historial.
- **Entregables:**
  - Exportador **CSV** offline (UTF-8 BOM) y exportador **XLSX** offline (escritor OOXML liviano en Kotlin puro con hojas `Detalle` y `Resumen`).
  - Respaldo/restauración manual en archivo `.json` versionado.
  - Autenticación Google (`AuthorizationClient`, scope `drive.file`) + cliente REST para crear/actualizar el Spreadsheet maestro **`"Yoplist"`** (`Resumen` + pestaña por compra), respetando `NetworkPolicyMonitor`.
- **Criterio de salida:** archivos CSV/XLSX abriendo correctamente en Excel/LibreOffice y sincronización verificada en Google Sheets.

---

## Etapa 6 — Pulido UX, Pruebas E2E y Release MVP
- **Objetivo:** endurecer confiabilidad, ergonomía y rendimiento antes del uso diario.
- **Entregables:**
  - Tests instrumentados Room y Compose UI para flujos críticos.
  - Verificación de contraste, tamaños táctiles ($\ge 48\text{dp}$), prevención de doble toque y pruebas reales en modo avión en supermercado.
  - Configuración ProGuard/R8 y generación de APK release firmado.
