const fs = require('node:fs');
const assert = require('node:assert/strict');
const c = JSON.parse(fs.readFileSync('app/src/manual/assets/manual-catalog-v2.json','utf8'));
const r = JSON.parse(fs.readFileSync(process.argv[2],'utf8'));
const source = new Map(r.profiles.map(p=>[p.profileId,p]));
const review = new Map(JSON.parse(fs.readFileSync('docs/maint-v1.0.2/default-variant-review.json','utf8')).map(p=>[p.profileId,p]));
assert.equal(c.profiles.length,348);
assert.equal(new Set(c.profiles.map(p=>p.id)).size,348);
let count=0, timed=0;
for (const p of c.profiles) {
  const expected=source.get(p.id);
  assert(expected,p.id);
  assert.equal(p.captureVariants.length,expected.variants.length);
  assert.equal(review.get(p.id).previous,expected.defaultVariantId);
  assert.equal(p.captureVariants[0].id,review.get(p.id).recommended);
  assert.equal(p.defaultVariantId,review.get(p.id).recommended);
  assert.deepEqual(p.initialParameters,p.captureVariants[0].parameters);
  const initialKeys=new Set(p.initialParameters.map(x=>x.key));
  for (const row of [...p.manualGuideV2.primary,...p.manualGuideV2.advanced,...p.manualGuideV2.manufacturerOptions]) {
    if (row.parameterReference) assert(initialKeys.has(row.parameterReference),p.id+'/'+row.key);
  }
  assert.equal(p.photographicKnowledge.exposurePolicy.defaultVariantId,p.defaultVariantId);
  assert(p.photographicKnowledge.parameters.every(x=>initialKeys.has(x.parameterKey)),p.id);
  assert.equal(new Set(p.captureVariants.map(v=>v.id)).size,p.captureVariants.length);
  for (const v of p.captureVariants) {
    const original=expected.variants.find(x=>x.id===v.id);
    const expectedParameters=structuredClone(original.parameters);
    if(v.id==='motion-natural' && original.referenceAperture && original.referenceEV100!=null) {
      const iso=expectedParameters.find(p=>p.key==='exposure.iso');
      const t=expectedParameters.find(p=>p.key==='exposure.shutter_speed')?.value?.value;
      if(t && iso?.value?.value && Math.log2(original.referenceAperture**2/t*100/iso.value.value)>original.referenceEV100+0.15)
        iso.value.value=Math.round(original.referenceAperture**2/t*100/2**original.referenceEV100);
    }
    assert.deepEqual(v.parameters,expectedParameters);
    const keys=v.parameters.map(x=>x.key).sort();
    assert.deepEqual(keys,p.initialParameters.map(x=>x.key).sort());
    const value=k=>v.parameters.find(x=>x.key===k)?.value?.value;
    const shutter=value('exposure.shutter_speed'),fps=value('video.capture_fps'),interval=value('time_lapse.interval');
    if (shutter && fps) {assert(shutter<=1/fps+1e-9,p.id);timed++;}
    if (shutter && interval) assert(shutter<interval,p.id);
    for(const x of v.parameters) if(x.value?.kind==='numeric') assert(Number.isFinite(x.value.value),p.id);
    assert.equal(v.solarFilterRequired,!!expected.safetyGate);
    assert.equal(v.executionPolicy,'DISPLAY_ONLY');
    assert.equal(v.capabilityStatus,'UNKNOWN');
    if(expected.safetyGate) assert(v.caution.includes('filtro solar certificado'));
    const iso=value('exposure.iso');
    if (v.referenceAperture && v.referenceEv100 != null && shutter && iso) {
      const effectiveEv=Math.log2(v.referenceAperture**2/shutter*100/iso)+(v.requiredNdStops||0);
      assert(Math.abs(effectiveEv-v.referenceEv100)<0.15,`${p.id}/${v.id}: EV ${effectiveEv}`);
    }
    count++;
  }
}
assert.equal(count,1570);
console.log('PASS',c.profiles.length,'profiles,',count,'configurations,',timed,'timing checks');
