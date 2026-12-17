# Changelog

Todas las modificaciones relevantes de **Yoplist** se documentan en este archivo.

El formato sigue la convención [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/) y el versionado de la aplicación en `app/build.gradle.kts` (`versionName` / `versionCode`).

---

## [0.1.0] - 2026-12-16 (versionCode 1)

Primera versión funcional probada en dispositivo físico Android, correspondiente a las **Etapas 0, 1 y 2** del roadmap del MVP (operación 100% offline).

### Agregado

#### Motor financiero y formato regional (`:core-domain`)
- Representación monetaria exacta en centavos (`Money`, `Long`) con redondeo financiero `RoundingMode.HALF_UP` y soporte para importes en pesos argentinos (`ARS`) desde centavos hasta millones sin errores de punto flotante.
- Formateador `ArsMoneyFormatter` (`$ 1.250` / `$ 1.250,50`) y parser `ArsAmountParser` compatible con entradas en formato argentino (`1250`, `1.250`, `1.250,50`, `$ 1.250,50` y `1299.90`).
- Motor de cálculo en cascada (`PurchaseCalculator`):
  1. Subtotal bruto (`precio unitario × cantidad`).
  2. Descuentos individuales por producto.
  3. Subtotal posterior a descuentos individuales.
  4. Promoción general del medio de pago, diferenciando **descuento directo en caja** de **reintegro posterior con tope**.
- Etiquetador corto de descuentos (`DiscountFormatter`).

#### Carga rápida y gestión de productos
- Barra inferior fija ergonómica pensada para uso con una sola mano: ingreso numérico rápido `es-AR`, botón `Sumar`, confirmación por teclado (`Done`) y protección contra doble toque.
- Panel colapsable opcional para cargar descripción y etiqueta sin hacer obligatorios los formularios durante la compra.
- Lista de productos con orden más reciente arriba, stepper rápido `-` / `+` de cantidades (y soporte de decimales en edición para productos por peso).
- Hoja de edición completa (`EditItemSheet`) para modificar precio unitario, cantidad, descripción, etiqueta y descuento individual.
- Eliminación de productos con opción inmediata de **Deshacer (Undo)** vía Snackbar.

#### Etiquetas reutilizables
- Catálogo persistente con 5 etiquetas iniciales (*Almacén*, *Lácteos*, *Limpieza*, *Carnicería*, *Verdulería*).
- Creación, renombrado y eliminación de etiquetas (`TagsManagementSheet`), preservando el nombre histórico en ítems ya cargados (`tagNameSnapshot`).

#### Descuentos individuales por producto
- Soporte para 4 modalidades:
  - Porcentual (`X%`).
  - Importe fijo (`$M` sobre la línea o por cada unidad).
  - Porcentaje en la segunda unidad (`N% 2da u.`) calculado por pares completos.
  - `2x1` (llevando 2, pagando 1) por pares completos.
- Activación/pausa rápida con 1 toque desde el chip en la tarjeta del producto sin perder la regla configurada.
- Aviso contextual y botón rápido **"Subir a 2 u."** cuando se aplica `2x1` o `% 2da u.` con cantidad menor a `2`.
- Visualización de precio bruto tachado, descuento aplicado y total neto de línea.

#### Promociones de medio de pago y cabecera de totales
- Panel `PromotionsSheet` para crear, editar, seleccionar y archivar promociones de medio de pago, tarjetas o billeteras.
- Presets de carga rápida (`15% Directo`, `30% Reintegro $5.000`, `25% Reintegro $8.000`).
- Distinción entre **Descuento directo en caja** (`DIRECT_DISCOUNT`) y **Reintegro posterior** (`CASHBACK_REBATE`) con tope máximo opcional y notas de condiciones.
- Comparador en vivo dentro del panel (*Sin promoción vs. En caja vs. Reintegro estimado vs. Costo neto estimado*) e indicador de tope alcanzado.
- Cabecera fija siempre visible con **Total en caja**, ahorro acumulado en productos, descuento o reintegro estimado del medio de pago y costo neto estimado.

#### Persistencia local, ciclo de vida e historial
- Base de datos local Room (`YoplistDatabase` v1) con inyección Hilt para listas, ítems, etiquetas y promociones, 100% operativa sin conexión a Internet.
- Múltiples listas activas intercambiables, creación y renombrado (`ListsSheet`).
- Finalización de compra (`FinalizePurchaseDialog`): pasa a modo **solo lectura**, congela un snapshot JSON de promoción y totales (`FrozenSnapshotCodec`) para proteger compras pasadas ante futuros cambios de promos, y permite cargar el **Total real del ticket** mostrando la diferencia respecto a lo estimado.
- Reapertura de compras finalizadas, duplicación como nueva lista activa, archivado/desarchivado, eliminación e historial filtrado por **Activas**, **Finalizadas** y **Archivadas** (`HistorySheet`).

#### Calidad y pruebas
- Suite de 22 tests unitarios automatizados (`:core-domain:test` 16 tests + `:app:testDebugUnitTest` 6 tests) verificando cálculos financieros, parseo/formateo `ARS`, snapshots y flujos de `ShoppingViewModel`.
