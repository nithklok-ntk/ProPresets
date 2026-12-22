# Pro Presets 1.0.1

Pro Presets 1.0.1 mantiene el uso manual, local y sin conexión de Pro Presets. Esta versión mejora la apertura de cámaras nativas y la experiencia opcional del panel flotante, y actualiza el catálogo fotográfico.

## Cambios

- Se mejoró la selección de rutas públicas de apertura de la cámara y se añadió una alternativa manual cuando Android no puede abrirla automáticamente. La validación física de esta versión se realizó en Redmi Note 11 y Samsung Galaxy A16; no implica compatibilidad física universal.
- El permiso «Mostrar sobre otras aplicaciones» continúa siendo opcional. El usuario puede habilitarlo, seguir sin el panel o cancelar. Después de concederlo, Pro Presets comprueba el permiso y continúa con la operación pendiente.
- Se corrigió el flujo del panel minimizado y la continuidad del panel durante la apertura de cámara. Las verificaciones de concesión y retorno incluyen evidencia automatizada en Samsung y evidencia física manual en Redmi.
- Se mejoró la búsqueda del catálogo para normalizar acentos, mayúsculas y espacios y ordenar coincidencias por relevancia.
- Se incluye el catálogo canónico actualizado de 348 perfiles, con recomendaciones y alternativas condicionadas a las capacidades del dispositivo.

## Compatibilidad y límites

- Android 12 o posterior (API 31+); target SDK 36.
- Pro Presets no captura imágenes, no modifica automáticamente los controles de cámara y no incluye AccessibilityService.
- La cámara y el panel dependen de las capacidades y restricciones de Android y del fabricante. Honor y otros fabricantes no probados físicamente no se declaran validados.
- La suite histórica QA-AUDIT-V1 conserva su resultado 29/36. Las pruebas focales automatizadas y las verificaciones manuales de esta versión se informan por separado.
- El propietario confirmó manualmente como correctas la conservación individual de datos y la comprobación de Google Play Protect. No son una certificación oficial ni un resultado universal.

## Distribución

El APK oficial conserva la firma de Pro Presets 1.0.0. Consulte el checksum publicado junto al APK y mantenga Google Play Protect activo. El propietario informó como correctas la conservación individual de datos y la comprobación manual de Google Play Protect; no son una certificación oficial ni se extienden a equipos no probados.

El código fuente conserva algunas clases internas heredadas de la investigación F6V que ya estaban en la fuente pública 1.0.0. En la variante manual no se declara AccessibilityService ni se aplican ajustes automáticamente; una sección informativa de compatibilidad/adaptación permanece visible en el detalle del perfil. Consulte `docs/MAINT-V1.0.1-COMPONENT-REVIEW.md` para distinguir código presente, compilado y accesible.
