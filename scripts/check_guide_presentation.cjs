// Catalog-wide presentation contract. Does not rewrite the catalog.
const assert = require('node:assert/strict');
const { profiles } = require('../app/src/manual/assets/manual-catalog-v2.json');
const primary = new Set(['camera','lens','iso','shutter','wb','white_balance','focus','ev','fps','playback','fps_playback','interval','duration','speed']);
const keys = { lens:'optics.lens', iso:'exposure.iso', shutter:'exposure.shutter_speed', wb:'color.white_balance', white_balance:'color.white_balance', focus:'focus.mode', ev:'exposure.compensation', fps:'video.capture_fps', playback:'video.playback_fps', fps_playback:'video.playback_fps', interval:'time_lapse.interval', duration:'time_lapse.duration', speed:'time_lapse.speed' };
let variants = 0;
for (const p of profiles) {
  assert(p.name && p.intent && p.manualGuideV2 && p.captureVariants.length, p.id);
  const references = new Set(p.manualGuideV2.primary.filter(r => primary.has(r.key)).map(r => r.parameterReference || keys[r.key]).filter(Boolean));
  for (const v of p.captureVariants) {
    variants++;
    const stored = new Set(v.parameters.map(t => t.key));
    assert.equal(stored.size, v.parameters.length, p.id + '/' + v.id);
    assert([...references].some(k => stored.has(k)), p.id + '/' + v.id + ' has no visible primary values');
    assert.equal(v.executionPolicy, 'DISPLAY_ONLY');
  }
}
assert.equal(profiles.length, 348);
assert.equal(variants, 1570);
console.log(`PASS ${profiles.length} profiles / ${variants} variants; unique parameter keys and primary references`);
