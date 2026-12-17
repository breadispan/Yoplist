# Documento de Requerimientos de Producto y Especificación Funcional — Yoplist

- **Proyecto:** Yoplist
- **Versión:** 1.0 (Consolidado)
- **Estado:** Aprobado en definiciones funcionales — listo para diseño técnico y arquitectura
- **Plataforma objetivo:** Android (con posibilidad de extensión futura a iOS)
- **Mercado inicial:** Argentina
- **Moneda predeterminada:** Peso argentino (`ARS`, formato regional `$ 1.234,56`, configurable)

---

## 1. Descripción general y objetivo

**Yoplist** es una aplicación móvil *offline-first* diseñada para registrar y controlar en tiempo real el importe de una compra presencial mientras el usuario recorre un supermercado o comercio.

Su objetivo principal es permitir que el usuario conozca con precisión cuánto lleva gastado antes de llegar a la línea de cajas —contemplando precios unitarios, cantidades, descuentos por producto y promociones de medios de pago con o sin tope de reintegro— con la **menor cantidad de toques posible** y **operación cómoda con una sola mano**.

---

## 2. Contexto de uso y principios de diseño

- **Uso con una sola mano:** los controles de carga rápida deben ubicarse en la zona inferior accesible al pulgar.
- **Interacciones breves y frecuentes:** el usuario bloquea/desbloquea la pantalla entre góndolas; la app debe conservar el estado instantáneamente.
- **Entornos complejos:** iluminación variable en carteles de precios, ruido ambiental y conectividad nula o intermitente dentro del local.
- **Sin dependencia de internet para operar:** todas las funciones esenciales deben funcionar sin conexión.
- **Precisión financiera:** montos desde cientos hasta varios millones de pesos; los cálculos deben ejecutarse con aritmética decimal exacta (sin errores de punto flotante) y actualización inmediata.

---

## 3. Reglas de negocio y motor de cálculo

### 3.1 Estructura de un ítem de compra
Cada producto agregado a una lista contiene:
- **Importe unitario** (`> 0`).
- **Cantidad:** editable por ítem, valor inicial por defecto `1`, con controles rápidos `-` / `+` y edición directa (soporta enteros y, opcionalmente, decimales para productos por peso si el usuario lo habilita).
- **Descripción:** texto corto opcional (ej. *"detergente"*, *"leche"*). Nunca es obligatoria para guardar un precio.
- **Etiqueta / categoría:** opcional, seleccionable desde un catálogo reutilizable (crear, editar, eliminar etiquetas).
- **Descuento individual:** opcional y activable/desactivable de forma independiente sin borrar su configuración.
- **Metadatos:** fecha/hora de alta, método de captura (`manual`, `voz`, `ocr`) e indicador si requiere revisión manual.

### 3.2 Descuentos individuales por producto
Cada ítem puede configurar uno de los siguientes tipos de descuento individual:
1. **Porcentual:** `X%` sobre el total del ítem (`precio × cantidad`).
2. **Importe fijo:** descuento de monto fijo `$M` sobre la línea (o por unidad, claramente indicado).
3. **N% en la segunda unidad:** aplicado por pares completos (`floor(cantidad / 2)` unidades reciben el `N%` de descuento).
4. **2x1 (llevando 2, pagando 1):** equivalente a `100%` en la segunda unidad por cada par completo (`floor(cantidad / 2)` unidades bonificadas).

> Si `cantidad = 1` y el usuario aplica *2x1* o *N% en la 2da unidad*, la app debe mostrar claramente que el descuento aún no aplica hasta alcanzar 2 unidades (o sugerir subir la cantidad a `2` con un toque).

### 3.3 Promociones generales del medio de pago
El usuario puede configurar y activar una promoción general por compra (al inicio o en cualquier momento durante la compra):
- **Nombre identificador:** ej. *"Banco X Débito"*, *"Billetera Y"*, *"Efectivo local"*.
- **Porcentaje de descuento / devolución:** `P%`.
- **Tope máximo:** importe máximo de descuento o reintegro por compra (opcional; sin tope si queda vacío).
- **Modalidad (crítico):**
  - **Descuento directo:** se descuenta en la línea de cajas al momento de pagar.
  - **Reintegro posterior:** no reduce lo que se abona en caja, sino que se devuelve luego en cuenta/resumen.
- **Condiciones particulares:** nota libre informativa (ej. *"Solo miércoles"*, *"1 pago"*).
- **Estado:** activa / inactiva.

### 3.4 Orden de aplicación (Cascada) y totales visibles
Los descuentos se aplican siempre en **cascada** en el siguiente orden:
1. **Subtotal bruto** = $\sum (\text{importe unitario} \times \text{cantidad})$
2. **Descuentos individuales** = $\sum (\text{descuento individual activo de cada ítem})$
3. **Subtotal post-individuales** = $\text{Subtotal bruto} - \text{Descuentos individuales}$
4. **Aplicación de la promoción del medio de pago** sobre el **Subtotal post-individuales**:
   - Beneficio bruto = $\text{Subtotal post-individuales} \times \frac{P}{100}$
   - Beneficio real con tope = $\min(\text{Beneficio bruto}, \text{Tope})$ (si hay tope definido)

A partir de esto, la app muestra **separadamente y con claridad visual**:
- **Total en caja (a pagar hoy):**
  - Si la promoción es *descuento directo*: `Subtotal post-individuales - Beneficio real con tope`.
  - Si la promoción es *reintegro posterior* o no hay promoción activa: `Subtotal post-individuales`.
- **Reintegro estimado (si aplica):** monto que vuelve posteriormente, indicando visualmente si alcanzó el tope máximo configurado.
- **Costo neto estimado:** `Total en caja - Reintegro estimado`.

---

## 4. Mecanismos de incorporación de importes

### 4.1 Ingreso manual rápido
- Campo numérico dedicado siempre accesible en la barra inferior de la pantalla principal.
- Teclado numérico optimizado para `ARS` (soporte de separador decimal `,` y formateo visual de miles `.`).
- Confirmación con un toque (`OK` / `+`) que limpia el campo y deja listo el siguiente ingreso consecutivo.
- Posibilidad de agregar descripción/etiqueta en el mismo flujo de forma opcional o editarla luego en la lista.

### 4.2 Reconocimiento de voz (Híbrido: Groq Whisper + Fallback offline)
- **Alcance por dictado:** un producto por grabación, permitiendo dictar el importe solo o el importe junto a la descripción en español argentino.
  - Ejemplos válidos: *"Mil doscientos"*, *"Doce mil novecientos noventa"*, *"Tres mil quinientos, detergente"*, *"Leche dos mil cuatrocientos cincuenta"*.
- **Modo principal (con conexión habilitada):** captura de audio breve y transcripción mediante **Groq (Whisper)**, seguida de un parser local de expresiones numéricas en español para extraer `importe` y `descripción`.
- **Modo fallback (sin conexión / sin datos habilitados):** uso del reconocedor de voz local de Android (`SpeechRecognizer` offline `es-AR` cuando esté disponible en el dispositivo), indicando visualmente que opera en modo local.
- **Confirmación y seguridad:** se presenta el valor interpretado (y la descripción detectada) para confirmar o corregir con un toque antes de impactar definitivamente, o se inserta marcado para revisión rápida si hubo ambigüedad.
- Si el reconocimiento falla o no hay motor disponible, se informa el motivo específico y se ofrece pasar directo al ingreso manual sin perder la lista.

### 4.3 Fotografía y OCR local
- **Procesamiento 100% en dispositivo (offline):** análisis de imagen local (ej. ML Kit Text Recognition) optimizado para carteles de precios argentinos (símbolo `$`, separadores `.` y `,`, centavos, texto promocional).
- **Resolución de múltiples importes en un cartel:** cuando la cámara detecta varios números (precio anterior tachado, precio promocional, precio por kilo/litro, cuotas), la app muestra **todos los importes candidatos como chips tocables**, destacando/preseleccionando el más probable para que el usuario confirme con **1 toque** o edite el valor antes de guardarlo.
- **Privacidad y almacenamiento:** las fotografías capturadas son temporales y **se eliminan inmediatamente** tras extraer y confirmar/descartar el importe (con limpieza automática garantizada al finalizar la compra).

---

## 5. Gestión de listas y ciclo de vida de la compra

### 5.1 Estados de una lista
- **Activa:** compra en curso, totalmente editable. Puede haber una o más listas activas e intercambiables.
- **Finalizada:** compra cerrada en caja.
- **Archivada:** compra movida al archivo histórico para mantener ordenado el historial principal.

### 5.2 Reglas al finalizar una compra
Cuando el usuario marca una compra como **Finalizada**:
1. Pasa a modo **solo lectura** (protegiendo el registro histórico), manteniendo una acción explícita de **"Reabrir compra"** en caso de necesitar correcciones posteriores.
2. Se guarda un **snapshot congelado** de todos los ítems, cantidades, etiquetas, descuentos individuales, configuración de promoción del medio de pago vigente y totales calculados. Cambios futuros en promociones o etiquetas globales **no alteran** compras ya finalizadas.
3. Se habilita un campo opcional para ingresar el **"Total real del ticket"** (para comparar lo estimado en góndola vs. lo cobrado en caja).
4. Se ejecuta la limpieza de cualquier imagen temporal remanente.

### 5.3 Consulta, edición y deshacer
- Edición directa de cualquier ítem (importe, cantidad, descripción, etiqueta, descuento) sin necesidad de eliminarlo.
- Eliminación con barra/toast de **Deshacer (Undo)** durante algunos segundos.
- Vista de historial para consultar compras finalizadas/archivadas y opción para **duplicar** una lista anterior como base de una nueva compra.

---

## 6. Diseño de interfaz (GUI) y navegación

### 6.1 Pantalla principal de compra (foco 90% del tiempo)
Distribución vertical pensada para uso con una mano:
1. **Zona superior fija (consulta rápida):**
   - Nombre de la lista activa + acceso a listas/historial + acceso rápido al selector de promoción de medio de pago.
   - Panel de totales siempre visible: **Total en caja** (protagonista) y, cuando hay promoción con tope o reintegro, **Reintegro estimado / Costo neto estimado** + indicador de tope restante o alcanzado.
   - Contador de ítems/unidades y subtotal bruto compacto.
2. **Zona central scrolleable (detalle):**
   - Lista de productos cargados (orden configurable, por defecto más reciente arriba o abajo para verificación visual inmediata).
   - Cada fila muestra: descripción (o *"Sin descripción"*), etiqueta en chip, controles rápidos `- cantidad +`, importe original tachado si tiene descuento, descuento aplicado y neto de la línea.
3. **Barra inferior fija (zona de carga rápida):**
   - Campo numérico de ingreso rápido.
   - Botón grande de confirmación (`+` / `OK`).
   - Botón de **Voz** (con indicador de estado conectado/offline).
   - Botón de **Cámara / OCR**.

### 6.2 Pantallas complementarias
- **Panel de Descuentos / Medios de pago:** lista de promociones guardadas, alta/edición rápida, simulador comparativo (*sin promo vs. con promo*) y visualización clara del tope.
- **Historial de Listas:** activas, finalizadas y archivadas; búsqueda y duplicación.
- **Configuración:**
  - Administración de etiquetas.
  - Administración de promociones y medios de pago habituales.
  - Preferencias de voz (credencial/servicio Groq y comportamiento de fallback offline).
  - Moneda y formato numérico.
  - Política de conectividad (uso de datos móviles).
  - Respaldo manual y exportación.

---

## 7. Conectividad, persistencia y exportación

### 7.1 Persistencia local (v1)
- Almacenamiento **100% local en el dispositivo** (base de datos local relacional) para listas, ítems, etiquetas, promociones y snapshots de compras finalizadas.
- Sin sincronización remota en la nube en v1.
- Mecanismo de **respaldo y restauración manual** exportando/importando un archivo local (ej. JSON) para resguardar los datos ante cambio de dispositivo.

### 7.2 Política estricta de conectividad (Wi-Fi vs. Datos móviles)
- La app distingue claramente entre funciones locales y servicios externos:
  - **Siempre disponibles sin conexión:** crear/editar listas, carga manual, cantidades, OCR fotográfico local, etiquetas, cálculos, descuentos, historial, respaldo manual y exportación a CSV / XLSX.
  - **Dependientes de internet:** reconocimiento de voz en la nube (Groq Whisper) y exportación a Google Sheets.
- **Regla de datos móviles:**
  - Por defecto, la app **no utiliza datos móviles**.
  - Si no hay conexión Wi-Fi disponible, las funciones que requieren internet se muestran deshabilitadas (en gris) junto a un **botón explícito para habilitar el uso de datos móviles** durante la sesión o según preferencia del usuario.
  - Ante falta de conexión, la app informa la causa exacta (ej. *"Sin Wi-Fi. Habilitá datos móviles o usá modo local"*) sin errores genéricos ni pérdida de datos.

### 7.3 Exportación de datos
Todas las exportaciones incluyen tanto el detalle de productos (descripción, etiqueta, cantidad, importe unitario, descuento individual, subtotal línea) como el resumen de totales, promoción aplicada, reintegro estimado y total real de ticket (si fue cargado).
1. **CSV (offline):** generación de archivo `.csv` compatible con Excel / LibreOffice / Google Sheets (codificación UTF-8 con BOM y delimitador adecuado).
2. **XLSX (offline):** generación nativa de archivo `.xlsx` con formato tabular limpio (hoja de detalle + resumen).
3. **Google Sheets (online + OAuth):**
   - Exportación hacia un **único Spreadsheet maestro llamado `"Yoplist"`** en la cuenta de Google Drive del usuario (creado automáticamente la primera vez si no existe).
   - Estructura del Spreadsheet maestro:
     - Una **pestaña resumen (`Resumen`)** que acumula una fila por cada compra exportada (fecha, nombre de lista, cantidad de ítems, subtotal bruto, descuentos individuales, promoción, total en caja, reintegro estimado, neto estimado, total real de ticket).
     - Una **pestaña por compra** (o tabla detallada vinculada por ID/fecha) con el desglose completo de productos de esa compra.

---

## 8. Requisitos de confiabilidad y usabilidad

- **Cero pérdida de datos:** guardado automático ante cada acción (agregar, editar, eliminar, cambiar descuento) resistente a cierre de app o reinicio del teléfono.
- **Prevención de duplicados:** bloqueo temporal o debounce en botones de confirmación y envíos de red (voz / Google Sheets) para evitar registros duplicados ante toques repetidos.
- **Transparencia:** nunca modificar precios en silencio; distinguir visualmente ítems con revisión pendiente (ej. baja confianza en voz/OCR).
- **Velocidad:** el flujo manual desde abrir la app hasta agregar un precio debe tomar menos de 3 segundos.

---

## 9. Alcance v1 vs. ampliaciones futuras

- **Incluido en v1:** carga manual, voz (Groq Whisper + fallback offline), OCR local con chips de selección, cantidades editables, etiquetas, descuentos individuales (%, fijo, 2da unidad, 2x1), promociones de medio de pago (directo y reintegro con tope), cascada de cálculo, cierre con snapshot y ticket real, historial, política Wi-Fi/datos, respaldo local, exportación CSV, XLSX y Google Sheets maestro.
- **Fuera de v1 (ampliaciones futuras):** lector de códigos de barras, sincronización multi-dispositivo en la nube, presupuestos mensuales, comparación histórica de precios por comercio, importación de catálogos o promociones bancarias automáticas.

---

## 10. Criterios de aceptación (v1.0)

1. Creación, edición, finalización (solo lectura con snapshot + ticket real), reapertura y archivo de listas 100% offline.
2. Ingreso consecutivo de importes manuales con una sola mano y actualización instantánea de todos los totales.
3. Ingreso por voz de un producto (importe + descripción opcional) vía Groq Whisper cuando hay red permitida, y fallback local offline sin pérdida de flujo.
4. Captura por cámara con OCR local, selección entre múltiples importes mediante chips y borrado automático de la foto temporal.
5. Cálculo exacto en cascada: ítems × cantidad → descuentos individuales (incluyendo 2x1 y % en 2da unidad) → promoción de medio de pago (distinguiendo total en caja, reintegro con tope y costo neto estimado).
6. Respeto de la regla de conectividad: funciones online en gris sin Wi-Fi con botón explícito para habilitar datos móviles.
7. Exportación verificada a CSV, XLSX y Spreadsheet maestro `"Yoplist"` en Google Sheets.
