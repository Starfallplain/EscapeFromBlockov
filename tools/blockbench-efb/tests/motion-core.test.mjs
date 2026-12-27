// Regression tests for src/motion-core.mjs (pure JS, no Blockbench needed).
// Run: node tools/blockbench-efb/tests/motion-core.test.mjs
import assert from 'node:assert/strict';
import { MedicalMotion } from '../src/motion-core.mjs';

const FAMILIES = ['injector', 'blister', 'salve', 'strap', 'splint', 'wrap', 'pouch', 'surgery'];
const VARIANTS = {
	injector: ['', 'morphine'],
	salve: ['', 'golden_star_balm'],
	strap: ['', 'esmarch'],
	splint: ['', 'alu_splint', 'tigzresq'],
	wrap: ['', 'calok_b'],
};
const SAMPLE_T = [0, .1, .25, .5, .75, .9, 1];

function assertFiniteMotion(m, label) {
	for (const key of ['forearm', 'item', 'operating', 'supporting']) {
		const mat = m[key];
		assert.ok(mat && mat.e && mat.e.length === 16, `${label}: missing ${key}`);
		assert.ok([...mat.e].every(Number.isFinite), `${label}: ${key} has non-finite values`);
	}
}

// 1. Every registered family/variant still resolves to its Java-ported motion.
for (const family of FAMILIES) {
	for (const id of VARIANTS[family] || ['']) {
		for (const t of SAMPLE_T) {
			const m = new MedicalMotion(family, id, t, true, false);
			assert.equal(m.fallback, undefined, `${family}/${id} must not use the fallback`);
			assertFiniteMotion(m, `${family}/${id}@t=${t}`);
		}
	}
}

// 2. Unknown model names fall back to the generic hold instead of throwing.
for (const name of ['new_med_item', 'my_lotion', null, '', 'unregistered']) {
	for (const t of SAMPLE_T) {
		const m = new MedicalMotion(name, '', t);
		assert.equal(m.fallback, true, `unknown model ${String(name)} must fall back`);
		assertFiniteMotion(m, `fallback ${String(name)}@t=${t}`);
	}
}

// 3. The fallback stays pose-stable with slim arms and no sleeve too.
for (const t of SAMPLE_T) {
	assertFiniteMotion(new MedicalMotion('brand_new_model', 'variant_x', t, false, false), `fallback slim=false t=${t}`);
}

console.log('motion-core tests passed');
