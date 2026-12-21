# Licencias y procedencia de recursos visuales

Estado revisado el 20-dic-2026. La licencia `Apache-2.0` de `LICENSE` cubre el código propio indicado en sus avisos y no se extiende a recursos visuales de terceros ni automáticamente al logo.

## Catálogo Manual V2 · corte V1-FINAL · 20-dic-2026

`docs/manual-catalog-v2/image-provenance-v2.csv` es el manifiesto actual, con 348 IDs únicos y una fila por imagen:

| Fuente | Cantidad | Tratamiento |
|---|---:|---|
| SDXL Turbo, salidas ilustrativas | 300 | No se asigna una licencia abierta a cada salida. Véase `manual-catalog-v2/IMAGE_GENERATION.md`. |
| Ilustraciones sintéticas suministradas por el propietario | 2 | El registro no conserva fuente/herramienta, prompts, versión ni seed; no se afirma licencia independiente o despeje de derechos de terceros. |
| AltPhotos | 19 | CC0 según la declaración general de AltPhotos y las páginas individuales consignadas en el manifiesto. |
| Wikimedia Commons | 27 | Aplican la licencia y crédito de cada página individual enlazada en el manifiesto. |

Las fuentes externas suman 46 (19 AltPhotos + 27 Commons). En conjunto con 300 salidas SDXL y dos ilustraciones sintéticas suministradas, cubren los 348 perfiles. El manifiesto contiene URLs, declaración de licencia, autor/atribución cuando aparece, transformaciones, tamaño y SHA-256. Los créditos offline están en `app/src/manual/res/raw/image_credits.txt` y `app/src/manual/res/raw-en/image_credits.txt`. No sustituir el manifiesto V2 por `docs/V1-photo-manifest.csv`, que es un inventario histórico de solo parte del catálogo.

Las 29 filas con estado de procesamiento `verified-existing-source`/`existing-normalized` se solapan con esos grupos de origen; son un estado del archivo, no 29 imágenes adicionales.

En las 27 fichas de Commons, el manifiesto declara 18 recursos CC0/dominio público y 9 con atribución: tres CC BY 4.0, tres CC BY-SA 4.0, dos CC BY-SA 3.0 y uno CC BY 2.0. Las imágenes V1-FINAL nuevas son: `factory.v1f-eclipse-solar-filtrado` (eclipse parcial con filtro solar, dominio público en Estados Unidos; Matt Hecht/U.S. Air National Guard), `factory.v1f-libelula-en-vuelo` (CC BY-SA 4.0, Michael Palmer), `factory.v1f-bioluminiscencia-costera` (CC BY-SA 3.0, Niels Olson), `factory.v1f-flor-con-viento` (CC BY-SA 3.0, Flashflash) y `factory.v1f-luciernagas-en-bosque` (CC BY 4.0, Mikhail Kapychka). Se recortaron y normalizaron a 960 × 540 px; las tres adaptaciones CC BY-SA conservan esa licencia. La ficha `Lada-1.png` identifica una visualización altimétrica de Venus con fuente USGS/NASA y dominio público; sus avisos de uso de emblemas NASA no aplican a la imagen sin emblemas. La revisión de las páginas de Commons no sustituye una garantía independiente de titularidad.

AltPhotos declara que sus fotografías gratuitas se publican bajo CC0. El manifiesto conserva la referencia individual de cada recurso; esta declaración es la base de la clasificación, no una licencia concedida por el proyecto.

## Salidas generadas

El manifiesto identifica 300 ilustraciones SDXL Turbo y dos ilustraciones sintéticas suministradas por el propietario (302 generadas/ilustrativas en total). No se identifican como fotos reales, obras de dominio público, CC0, Apache-2.0 ni como prueba de que los ajustes recomendados produzcan esa imagen. Para las dos suministradas no se registró la fuente/herramienta de generación ni su versión; la autorización de redistribución del propietario se limita a derechos que pueda conceder legítimamente.

La licencia vigente publicada en el repositorio de SDXL Turbo es la Stability AI Community License Agreement, actualizada el 5-jul-2024; el model card conserva la etiqueta `sai-nc-community`. El acuerdo establece derechos de output solo en la medida permitida por la ley aplicable, no garantiza que la salida esté libre de derechos de terceros y deja la evaluación de su redistribución al distribuidor. La revisión no encontró una prohibición concreta sobre estas salidas, pero no demuestra autorización universal ni despeja todos los derechos. El checkpoint local tiene SHA-256 registrado, pero el manifiesto no liga ese archivo a una revisión inmutable del repositorio; la versión exacta del acuerdo aceptada durante su descarga no puede probarse solo con esos datos.

Para las dos ilustraciones sintéticas suministradas existe una declaración de procedencia del propietario, pero no el generador, prompts, versión del modelo ni seed. No se atribuyen términos de un proveedor concreto ni se afirma exclusividad o ausencia de derechos de terceros.

## Logo e identidad

El propietario declara ser el autor del logo y autoriza su reutilización y redistribución dentro de los derechos que pueda conceder. Su política de uso aprobada está en `TRADEMARKS.md`; no se afirma registro marcario. El logo no queda cubierto automáticamente por Apache-2.0.

## Fuentes de referencia

- [AltPhotos: licencia CC0 declarada](https://altphotos.com/about/)
- [Wikimedia Commons: reutilización](https://commons.wikimedia.org/wiki/Commons:Reuse)
- [SDXL Turbo: licencia vigente del repositorio](https://huggingface.co/stabilityai/sdxl-turbo/blob/main/LICENSE.md)
- [OpenAI: términos de uso](https://openai.com/policies/terms-of-use/)

Esto es un registro de procedencia y alcance de avisos, no una opinión legal ni una garantía sobre reclamaciones de terceros.
