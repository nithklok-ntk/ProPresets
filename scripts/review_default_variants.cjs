// Editorial default review. Selects existing complete R8 variants without changing exposure values.
const fs = require('node:fs');
const file = 'app/src/manual/assets/manual-catalog-v2.json';
const catalog = JSON.parse(fs.readFileSync(file, 'utf8'));
if (catalog.editorialRevision !== 5) throw Error('Expected R8 revision 5 input');
const report = [];
for (const p of catalog.profiles) {
  const previous = p.defaultVariantId;
  const context = p.photographicKnowledge.context;
  const name = p.name.toLowerCase();
  let id = previous, reason;
  if (previous !== 'metered') {
    reason = 'La variante existente define el efecto o la protección específica; se conserva.';
  } else if (p.captureType === 'TIME_LAPSE' && /transici|cambiante|noche al día/.test(name)) {
    reason = 'La iluminación cambia durante la secuencia; la medición permite seguir la transición sin fijar una exposición de una sola escena.';
  } else if (/relámp|torment|fuegos artificiales|conciertos|espectáculos|neón|contraluz|silueta|low key|high key|dark moody|gótic|noir|rgb|ventanas luminosas/.test(name)) {
    reason = 'El contraste, las luces cambiantes o la intención tonal requieren medir el sujeto y revisar altas luces; ajustar manualmente según la escena.';
  } else if (context.ambientIllumination.state === 'DAWN_DUSK') {
    id = 'light-10'; reason = 'Luz de amanecer o atardecer: referencia moderada inicial; ajustar cuando cambie la luz.';
  } else if (context.ambientIllumination.state === 'NIGHT' || /nocturn|noche|luz tenue|bosque húmedo|bioluminisc|luciernag/.test(name)) {
    id = 'light-6'; reason = 'Escena nocturna: referencia de luz baja; revisar estabilidad, movimiento y ruido.';
  } else if (/en movimiento|en vuelo|saltando|cámara lenta|salpicaduras|deportes|ciclismo|patinaje|atletismo|viento|acción|pescando|colibrí|vapor/.test(name) || p.captureType === 'SLOW_MOTION') {
    id = 'light-14'; reason = 'Movimiento o cámara lenta: exterior luminoso como punto de partida para exposición corta; ajustar luz e ISO según necesidad.';
  } else if (context.ambientIllumination.state === 'DAYLIGHT' && p.captureType !== 'TIME_LAPSE' && !/retrato|selfie|autorretrato|callejera|motocicletas/.test(name)) {
    id = 'light-14'; reason = 'Exterior diurno luminoso como referencia inicial; elegir sol directo, nublado o sombra si corresponde.';
  } else if (/retrato|selfie|autorretrato|entrevista|presentación personal/.test(name) || context.ambientIllumination.state === 'INDOOR' && p.categoryId.includes('person')) {
    id = 'light-13'; reason = 'Luz exterior moderada como referencia para el rostro; revisar piel y altas luces con la luz real.';
  } else if (context.ambientIllumination.state === 'TRANSITION') {
    reason = 'La luz varía durante la captura; mantener medición y verificar la exposición a lo largo de la secuencia.';
  } else if (p.captureType === 'STANDARD_VIDEO' && p.captureVariants.some(v => v.id === 'motion-natural') && /cinematogr|cinema/.test(name)) {
    id = 'motion-natural'; reason = 'Cadencia y obturación de movimiento natural con luz controlada; usar ND si la luz lo exige.';
  } else if (/paisaje|montaña|ciudad|arquitectura|motocicleta|camping|senderismo|viaje/.test(name) && p.captureVariants.some(v => v.id === 'light-14')) {
    id = 'light-14'; reason = 'Referencia de exterior luminoso para el encuadre; ajustar a sombra o sol directo según la luz real.';
  } else {
    id = 'light-12'; reason = 'Luz difusa como referencia inicial para detalles o escena controlable; seleccionar otra alternativa si cambia la iluminación.';
  }
  if (!p.captureVariants.some(v => v.id === id)) {
    const fallback = p.captureVariants.find(v => v.id.startsWith('light-'));
    if (fallback) { id = fallback.id; reason += ' Se usa la referencia disponible más próxima del perfil.'; }
  }
  const selected = p.captureVariants.find(v => v.id === id);
  if (!selected) throw Error('Missing ' + p.id + '/' + id);
  if (id !== previous) {
    p.captureVariants = [selected, ...p.captureVariants.filter(v => v.id !== id)];
    p.defaultVariantId = id;
    p.initialParameters = selected.parameters;
    const params = new Map(selected.parameters.map(x => [x.key, x]));
    for (const row of [...p.manualGuideV2.primary, ...p.manualGuideV2.advanced]) {
      const param = params.get(row.parameterReference);
      if (!param || !['exposure.iso','exposure.shutter_speed','color.white_balance','exposure.compensation'].includes(param.key)) continue;
      row.recommendation = param.state === 'AUTO' ? 'Auto o medición de la cámara, si está disponible.' :
        param.value?.kind === 'numeric' ? (param.key === 'exposure.shutter_speed' && param.value.value < 1 ? '1/' + Number((1 / param.value.value).toFixed(1)) + ' s' : String(param.value.value) + ' ' + (param.value.unit === '1' ? 'ISO' : param.value.unit)) : 'Consulta el conjunto seleccionado.';
      row.condition = selected.caution;
      row.fallback = 'Si no está disponible, utiliza medición automática y revisa las altas luces.';
    }
    p.manualGuideV2.adjustment = selected.caution;
    for (const k of p.photographicKnowledge.parameters) {
      const param = params.get(k.parameterKey);
      if (param) { k.state = param.state; k.applicability = param.state === 'AUTO' ? 'NATIVE_AUTO_RECOMMENDATION' : 'RECOMMEND_IF_CAPABILITY_SUPPORTED'; }
    }
    p.photographicKnowledge.candidateVariants = p.captureVariants.slice(1).map(v => ({id:v.id, source:'captureVariants', rangePolicy:'USE_COMPLETE_VARIANT'}));
  }
  p.photographicKnowledge.exposurePolicy.defaultVariantId = id;
  report.push({profileId:p.id, name:p.name, previous, recommended:id, reason});
}
catalog.editorialRevision = 6;
fs.writeFileSync(file, JSON.stringify(catalog) + '\n');
fs.writeFileSync('docs/maint-v1.0.2/default-variant-review.json', JSON.stringify(report, null, 2) + '\n');
console.log('Reviewed', report.length, 'previous metered', report.filter(x=>x.previous==='metered').length,
  'changed', report.filter(x=>x.previous!==x.recommended).length, 'retained metered', report.filter(x=>x.recommended==='metered').length);
