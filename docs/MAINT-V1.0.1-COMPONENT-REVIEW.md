# Pro Presets 1.0.1 — revisión estática de componentes heredados

Esta revisión describe el árbol fuente público y el APK firmado `ProPresets-v1.0.1.apk` (SHA-256 `D9AE86AFF7EFAF649194321DBFA92261BB98026D91C2F61499ECEEF6221CF4BE`). Se hizo mediante inspección estática de los source sets, recursos, manifiesto fusionado del APK y clases DEX; no implica análisis dinámico ni una auditoría general.

## Qué está en la fuente

La variante `manual` compila fuentes comunes de `app/src/main` y fuentes manuales de `app/src/manual`. El árbol común conserva clases heredadas de la exploración F6V, entre ellas:

- `CameraTreeProbe`, `CameraObservationRuntime` y `AccessibilityServiceState`.
- Modelos y políticas de `calibration/`, clases de `recognition/` y el catálogo `FactoryProfileAdaptationCatalog`.
- Referencias a `F6VAdaptationRule` dentro del modelo de capacidades.

No se añadió una edición experimental nueva. `app/src/manual/java/com/propresets/camera/AccessibilityServiceRuntime.kt` es un reemplazo manual con métodos sin operación y estado desconectado. `CalibrationEditionContent.kt` no muestra contenido en la edición manual.

## Qué se compila y qué está disponible

La inspección del APK firmado con `apkanalyzer` confirmó que DEX contiene clases como `CameraTreeProbe`, `CameraObservationRuntime`, `AccessibilityServiceState`, `CalibrationEditionContentKt` y `FactoryProfileAdaptationCatalog`. Por tanto, esas clases están **compiladas**; su presencia en DEX no demuestra por sí sola que una función esté **activa** o sea accesible desde la interfaz.

El recurso de la variante manual fija `experimental_edition=false`. La interfaz condiciona a esa bandera las entradas de calibración de Herramientas y los controles de estado/ajustes de Accesibilidad. El runtime manual es un stub. La búsqueda estática no encontró llamadas a `CameraTreeProbe` ni a `CameraObservationRuntime` fuera de sus propias definiciones; esas clases no tienen una ruta de invocación normal identificada en la edición manual.

Hay una sección informativa de compatibilidad/adaptación visible en el detalle de perfil: `ProfileDetailScreen` consulta `FactoryProfileAdaptationCatalog` y `ProfileApplicationPlanner`. En esa evaluación se pasa una lista vacía de evidencias de capacidades, y el resultado no ejecuta acciones sobre la cámara. La sección presenta estado de compatibilidad, necesidades y alternativas; no calibra ni cambia parámetros. El estado de capacidad desconocida no debe interpretarse como una medición del hardware.

## Manifiesto y permisos

El manifiesto fusionado del APK no declara ningún `AccessibilityService` ni servicio de Pro Presets exportado. El único componente de la app exportado es `MainActivity`, como punto de entrada launcher. AndroidX aporta `ProfileInstallReceiver`, protegido por `android.permission.DUMP`; los proveedores y servicios AndroidX observados están marcados como no exportados.

El APK solicita `SYSTEM_ALERT_WINDOW` para el panel flotante opcional y no solicita `INTERNET`. La declaración de permiso de difusión `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` pertenece a AndroidX y tiene protección de nivel firma. No se observó `android:debuggable=true`.

## Evaluación

En esta inspección estática no se encontró una ruta activa en la variante manual que lea o controle la interfaz de otra aplicación, ni un componente de Accesibilidad declarado, ni permisos adicionales de cámara, almacenamiento o red. Las clases heredadas siguen formando parte del código y algunas están en DEX; por eso la publicación no afirma que la fuente o el binario carezcan de todo código heredado F6V. El comportamiento manual descrito se refiere a la variante y a sus rutas accesibles, no a una ausencia total de esas clases.

La revisión no certifica la ausencia de defectos desconocidos ni sustituye pruebas dinámicas. El historial de QA-AUDIT-V1 se conserva en 29/36; no se reejecutaron pruebas, compilaciones o instalaciones para esta revisión.
