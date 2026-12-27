# Pro Presets

<p align="center"><img src="app/src/main/res/drawable-nodpi/pro_presets_logo.jpg" alt="Logo de Pro Presets" width="360"></p>

Pro Presets es una aplicación gratuita, local e informativa para consultar recomendaciones mientras configuras manualmente la cámara nativa de Android. No controla la cámara ni aplica ajustes automáticamente.

## Descargar
[Pro Presets 1.0.2 — GitHub Release](https://github.com/nithklok-ntk/ProPresets/releases/tag/v1.0.2) · [Descargar APK](https://github.com/nithklok-ntk/ProPresets/releases/download/v1.0.2/ProPresets-v1.0.2.apk)

[Notas de lanzamiento en español](docs/releases/v1.0.2/RELEASE-NOTES.es.md) · [Release notes in English](docs/releases/v1.0.2/RELEASE-NOTES.en.md)

Android 12 o superior (API 31+), target SDK 36. Paquete `com.propresets.camera`, versión 1.0.2, código 92.

- APK SHA-256: 2A2EA5AE7EC3FA37DB3C4FE739D170C79AD1C9DC43873A024B751CDC11465E8F
- Certificado SHA-256: 734E46DBDDE6F068AA6DCED006F214B5962E548270FD2EBB203530E448D2E4C5

Mantén Play Protect activo y verifica el checksum antes de instalar.

## Funciones
- 348 perfiles y 1.570 configuraciones, con valores iniciales revisados.
- Nueve apariencias para la aplicación y el panel flotante.
- Configuraciones múltiples en perfiles personalizados y persistencia del catálogo.
- Contrato de interoperabilidad informativo para un futuro proyecto independiente.
- 348 perfiles e imágenes locales para fotografía, vídeo, time-lapse y cámara lenta.
- Categorías, subcategorías, búsqueda, filtros, favoritos e historial.
- Recomendaciones principales y avanzadas, con unidades y alternativas.
- Perfiles personalizados: crear, editar, duplicar, comparar, importar y exportar.
- Panel flotante manual y redimensionable para consultar recomendaciones junto a la cámara.
- Ayuda, instrucciones y créditos incluidos. Funciona offline.

Las recomendaciones son valores iniciales y dependen de la cámara y el dispositivo. La app no captura imágenes ni ofrece cámara propia. El panel flotante requiere el permiso especial de Android si el usuario decide activarlo.

La apertura de cámaras nativas depende de Android y del fabricante. Se validó físicamente en Redmi Note 11 y Samsung Galaxy A16; no se afirma compatibilidad universal.

## Capturas
| Catálogo | Recomendaciones |
|---|---|
| <img src="docs/releases/v1.0.0/screenshots/01-catalog.png" alt="Catálogo" width="240"> | <img src="docs/releases/v1.0.0/screenshots/03-characteristics.png" alt="Recomendaciones" width="240"> |

| Búsqueda | Categorías |
|---|---|
| <img src="docs/releases/v1.0.0/screenshots/04-search.png" alt="Búsqueda" width="240"> | <img src="docs/releases/v1.0.0/screenshots/06-categories.png" alt="Categorías" width="240"> |

| Panel sobre cámara | Panel ajustado |
|---|---|
| <img src="docs/releases/v1.0.0/screenshots/10-floating-camera.png" alt="Panel flotante sobre cámara nativa" width="240"> | <img src="docs/releases/v1.0.0/screenshots/11-floating-resized.png" alt="Panel flotante ajustado" width="240"> |

[Características del perfil en el panel](docs/releases/v1.0.0/screenshots/12-floating-profile.png) · [Inventario de capturas](docs/releases/v1.0.0/screenshots/README.md)

## Compilar
Requisitos: JDK 17 y Android SDK Platform 36, Build Tools 36.0.0 y Platform Tools.

~~~powershell
.\gradlew.bat :app:testManualQaUnitTest
.\gradlew.bat :app:lintManualRelease :app:assembleManualRelease
~~~

La compilación release desde código es unsigned; el APK oficial firmado se distribuye mediante GitHub Releases. Consulta [instalación](docs/INSTALL.md), [compilación](docs/BUILDING.md), [pruebas](docs/TESTING.md), [privacidad](docs/PRIVACY.md) y [seguridad](SECURITY.md).

## Arquitectura y evolución futura

Pro Presets es una aplicación independiente de asistencia fotográfica para Android, diseñada para proporcionar recomendaciones de configuración, perfiles fotográficos y herramientas de apoyo durante la captura de fotografías y vídeos.

La versión 1.0.1 funciona completamente en modo manual, sin depender de servicios externos ni de motores de automatización. Las configuraciones recomendadas deben aplicarse manualmente en la cámara del dispositivo.

### Lux Noctis — Photography Engine

Durante el desarrollo de Pro Presets se exploraron mecanismos experimentales de asistencia y automatización fotográfica, anteriormente identificados internamente como la fase F6V.

Esta línea de investigación continuará como un proyecto tecnológico independiente denominado Lux Noctis — Photography Engine.

Lux Noctis tendrá su propia arquitectura, repositorio, documentación, identidad, versionado y ciclo de desarrollo.

Su objetivo será investigar mecanismos seguros y compatibles de asistencia y automatización fotográfica, respetando las capacidades de los dispositivos, los permisos del usuario y las restricciones de Android.

Una futura integración de Lux Noctis con Pro Presets estará condicionada a su viabilidad técnica, estabilidad, seguridad y compatibilidad.

Pro Presets conservará siempre su funcionamiento manual independiente, sin requerir Lux Noctis para ofrecer sus funcionalidades principales.

Lux Noctis — Photography Engine no forma parte de Pro Presets 1.0.1. Su desarrollo independiente está planificado y actualmente no existe una fecha comprometida para su publicación o integración.

La fuente pública conserva algunas clases internas de compatibilidad/diagnóstico heredadas de la fuente 1.0.0. En la variante manual no se declara AccessibilityService ni se aplican ajustes automáticamente; el detalle del perfil sí muestra información de compatibilidad/adaptación que puede ser desconocida si Android no aporta evidencia. Consulta la [revisión estática de componentes heredados](docs/MAINT-V1.0.1-COMPONENT-REVIEW.md).
## Licencia y créditos
El código propio usa Apache License 2.0. El logo y cada imagen tienen condiciones independientes. El catálogo contiene 19 recursos AltPhotos según su declaración CC0, 27 recursos Wikimedia Commons con licencias por archivo, 300 ilustraciones SDXL Turbo y dos ilustraciones sintéticas del propietario. Las ilustraciones no afirman que una foto real se haya capturado con los valores sugeridos.

Consulta el [manifiesto de procedencia](docs/manual-catalog-v2/image-provenance-v2.csv), [licencias](docs/ASSET_LICENSES.md), [avisos de terceros](docs/THIRD_PARTY_NOTICES.md), [política de marca](docs/TRADEMARKS.md) y [créditos](CREDITS.md). Apache-2.0 no cubre automáticamente las imágenes ni el logo.

Autor: Johan Nicolas Amaya Acuña, Nithklok (NTK) · nithklok-ntk@outlook.com · “Built with curiosity, shared with purpose”.
