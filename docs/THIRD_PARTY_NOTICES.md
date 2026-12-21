# Avisos de terceros · Pro Presets V1 Manual

La licencia del código propio está en `LICENSE` (Apache-2.0), aprobada por el propietario. Las dependencias, recursos gráficos y el logo conservan sus condiciones propias y no se relicencian por estar dentro del proyecto.

## Dependencias

El SBOM de `manualReleaseRuntimeClasspath` registra 115 coordenadas Maven; la metadata POM normalizada declara Apache-2.0 para ellas. Es una lectura de metadata y no una auditoría independiente de cada paquete. Los avisos AndroidX incluidos en el APK deben conservarse.

JUnit 4.13.2/EPL-1.0 se usa en AndroidTest y no se empaqueta en `manualRelease`. El framework conserva EPL-1.0. El código propio del proyecto se publica bajo Apache-2.0 conforme al archivo `LICENSE`; no se afirma que Apache relicencie JUnit.

Una consulta OSV anterior de 247 coordenadas registró 11 avisos en seis dependencias o artefactos de build. El escaneo posterior archivado en `docs/oss-v1/sbom/osv-current-findings.csv` tiene cero filas de hallazgos para ese SBOM. Los avisos anteriores corresponden al entorno/cadena de compilación y no fueron hallazgos reportados para runtime release; el resultado posterior no prueba que builds futuros estén libres de vulnerabilidades ni sustituye revisión de advisories nuevos. No hubo cambios de dependencias en el cierre V1-FINAL; el SBOM vigente se conserva en `docs/oss-v1/sbom/`.

## Imágenes del catálogo

El catálogo V1-FINAL actual contiene 348 imágenes: 300 salidas ilustrativas SDXL Turbo, 2 ilustraciones sintéticas suministradas por el propietario sin fuente/herramienta exacta registrada, 19 AltPhotos CC0 según la fuente y 27 recursos de Commons sujetos a licencia individual. El manifiesto y hashes están en `docs/manual-catalog-v2/image-provenance-v2.csv`; los créditos offline ES/EN están en `app/src/manual/res/raw/image_credits.txt` y `raw-en/image_credits.txt`.

Las 27 entradas Commons se clasifican según las páginas actuales del manifiesto: 18 CC0/dominio público y nueve con atribución (3 CC BY 4.0, 3 CC BY-SA 4.0, 2 CC BY-SA 3.0, 1 CC BY 2.0). Los créditos preservan autor, enlace y licencia; las adaptaciones CC BY-SA conservan su licencia compatible. Wikimedia indica que la licencia se determina por archivo y que quien reutiliza debe comprobar las condiciones de la ficha.

Las 19 imágenes de AltPhotos están basadas en la declaración de licencia CC0 del sitio y las fichas vinculadas en el CSV. Las 302 ilustraciones sintéticas (300 SDXL Turbo y 2 suministradas por el propietario) se marcan ilustrativas. El propietario autoriza su redistribución únicamente hasta donde pueda conceder derechos; no se declara que sean CC0, GPL o estén libres de derechos de terceros. Los términos del modelo y sus límites se detallan en `ASSET_LICENSES.md` y `manual-catalog-v2/IMAGE_GENERATION.md`.

Las cinco fotografías de Commons incorporadas en V1-FINAL se revisaron contra sus fichas individuales: Eclipse solar filtrado (Matt Hecht, dominio público según la ficha de U.S. Air National Guard); Flores con viento (Flashflash, CC BY-SA 3.0); Libélula (Michael Palmer, CC BY-SA 4.0); Bioluminiscencia (Niels Olson, CC BY-SA 3.0); Luciérnagas (Mikhail Kapychka, CC BY 4.0). Sus recortes/normalizaciones se registran en el manifiesto; las adaptaciones BY-SA conservan sus condiciones indicadas. Las URLs originales y hashes están en el CSV. Esta revisión de fichas no es una garantía sobre titularidad o ausencia de derechos de terceros.

## Identidad visual

El propietario declara autoría del logo y autoriza su reutilización en los términos de `TRADEMARKS.md`, en la medida de sus derechos. No se afirma registro de marca ni se extiende Apache-2.0 al logo.

## Autoría y referencias

Autor del proyecto: Johan Nicolas Amaya Acuña / Nithklok (NTK). Los agradecimientos y enlaces de crédito figuran en `CREDITS.md`, `docs/AUTHOR.md` y `docs/ACKNOWLEDGMENTS.md`.

Referencias oficiales: [Apache-2.0](https://www.apache.org/licenses/LICENSE-2.0.txt), [Commons: reutilización](https://commons.wikimedia.org/wiki/Commons:Reuse), [AltPhotos](https://altphotos.com/about/), [Stability AI SDXL Turbo](https://huggingface.co/stabilityai/sdxl-turbo/blob/main/LICENSE.md) y [OpenAI Terms of Use](https://openai.com/policies/terms-of-use/).
