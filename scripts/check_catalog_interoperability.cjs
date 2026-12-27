// Independent read-only consumer of the packaged advisory contract. No Android runtime.
const fs = require('node:fs');
const assert = require('node:assert/strict');
const catalog = JSON.parse(fs.readFileSync('app/src/manual/assets/manual-catalog-v2.json', 'utf8'));
const byId = new Map(catalog.profiles.map(p => [p.id, p]));
assert.equal(byId.size, 348);
let variants = 0, parameters = 0, guarded = 0;
for (const p of byId.values()) {
  const knowledge = p.photographicKnowledge;
  assert.equal(knowledge.contractVersion, 1);
  assert.equal(knowledge.context.basis, 'EDITORIAL_PROFILE_TARGET_NOT_MEASURED_CAPTURE_CONTEXT');
  const selected = p.captureVariants.find(v => v.id === p.defaultVariantId);
  assert(selected, p.id);
  assert.deepEqual(selected.parameters, p.initialParameters);
  for (const v of p.captureVariants) {
    variants++;
    assert.equal(v.executionPolicy, 'DISPLAY_ONLY');
    assert.equal(v.capabilityStatus, 'UNKNOWN');
    const values = new Map(v.parameters.map(x => [x.key, x]));
    assert.equal(values.size, v.parameters.length, p.id);
    for (const x of values.values()) {
      parameters++;
      assert(['AUTO','MANUAL','UNCHANGED','UNSUPPORTED','UNKNOWN'].includes(x.state));
      assert.equal(x.state === 'MANUAL', x.value != null, p.id + '/' + x.key);
      if (x.value?.kind === 'numeric') assert(Number.isFinite(x.value.value) && x.value.unit);
    }
    if (v.solarFilterRequired) {
      guarded++;
      assert(knowledge.rules.some(r => r.action.operator === 'BLOCK_VARIANT_DISPLAY' && r.unknownPolicy === 'BLOCK'));
    }
    for (const row of knowledge.parameters) assert(values.has(row.parameterKey), p.id);
  }
  for (const candidate of knowledge.candidateVariants) assert(p.captureVariants.some(v => v.id === candidate.id));
}
assert.equal(variants, 1570);
assert(guarded > 0);
console.log(JSON.stringify({result:'PASS',profiles:byId.size,variants,parameters,guarded,
  scope:'Independent structural contract reader; no device capabilities or physical exposure verified'}));
