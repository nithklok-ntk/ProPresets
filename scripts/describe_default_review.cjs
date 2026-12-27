// Enrich the editorial review without changing the catalog or photographic values.
const fs = require('node:fs');
const catalog = JSON.parse(fs.readFileSync('app/src/manual/assets/manual-catalog-v2.json', 'utf8'));
const path = 'docs/maint-v1.0.2/default-variant-review.json';
const report = JSON.parse(fs.readFileSync(path, 'utf8'));
const profiles = new Map(catalog.profiles.map(p => [p.id, p]));
const reasons = {
  'astro-0': 'Prioriza el detalle del objeto astronómico y la protección de altas luces.',
  'sky-0': 'Prioriza el cielo y el control de estelas con soporte estable.',
  'effect-0': 'La exposición del efecto requiere duración deliberada y revisión de altas luces.',
  'filtered': 'La separación de altas luces y sombras exige la estrategia tonal indicada.',
  'filtered-bracket': 'La escena de alto contraste requiere la estrategia de exposición indicada.',
  'motion-natural': 'La obturación sigue la cadencia de vídeo con iluminación controlada; puede requerir ND.',
  'light-14': 'Punto de partida de exterior luminoso; comprobar el histograma y cambiar a sol directo, sombra u otra alternativa según la escena.',
  'light-13': 'Referencia de luz moderada para el sujeto; medir piel o pelaje y adaptar a la iluminación real.',
  'light-12': 'Referencia de luz difusa o controlada; comprobar exposición y movimiento antes de usarla.',
  'light-10': 'Referencia de luz moderada durante la transición; revisar la exposición a medida que cambia.',
  'light-6': 'Referencia de luz baja; revisar ruido, movimiento y estabilidad antes de usarla.',
  'metered': 'La medición de la cámara permite responder al contraste o a la luz cambiante; bloquear o compensar según el sujeto y el efecto.'
};
for (const row of report) {
  const p = profiles.get(row.profileId);
  const v = p.captureVariants.find(v => v.id === row.recommended);
  if (!v || p.defaultVariantId !== v.id) throw Error(row.profileId);
  row.selectedLabel = v.name;
  row.referenceParameters = v.parameters.filter(x => ['exposure.iso','exposure.shutter_speed','color.white_balance','video.capture_fps'].includes(x.key));
  const name = p.name.toLowerCase();
  let rationale = reasons[v.id] || `La variante «${v.name}» conserva el efecto editorial específico.`;
  if (v.id === 'metered') {
    if (/transici|cambiante|noche al día/.test(name)) rationale = 'La iluminación cambia durante la secuencia; una exposición fija de una sola condición puede perder el inicio o el final. Revisar las transiciones y evitar saltos de exposición.';
    else if (/silueta|contraluz/.test(name)) rationale = 'El contraste entre sujeto y fondo depende de la escena. Medir las altas luces para silueta o el rostro para retrato, y compensar o bloquear la exposición según el resultado.';
    else if (/gótic|dark moody|low key|high key|noir|ventanas luminosas/.test(name)) rationale = 'El efecto depende de la distribución real de luces y sombras. Medir la zona de interés y ajustar la compensación para conservar la intención tonal.';
    else if (/torment|relámp/.test(name)) rationale = 'Las descargas y las nubes cambian de luminosidad. Medir el fondo y revisar altas luces sin asumir una exposición fija para el relámpago.';
    else if (/neón|rgb|concierto/.test(name)) rationale = 'Los focos de color y el escenario cambian de intensidad. Medir el sujeto, proteger los canales saturados y bloquear cuando convenga.';
  }
  row.reason = `${p.name}: ${rationale}`;
  row.evidenceScope = 'Editorial reference; not a measured scene or verified device capability.';
}
fs.writeFileSync(path, JSON.stringify(report, null, 2) + '\n');
