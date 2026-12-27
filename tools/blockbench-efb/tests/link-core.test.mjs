// Regression tests for src/link-core.mjs (pure JS, no Blockbench needed).
// Run: node tools/blockbench-efb/tests/link-core.test.mjs
import assert from 'node:assert/strict';
import {
	normalizeText, normalizeRootPath, normalizeFilePath, isAbsolutePath, resolveExportPath,
	safeFileName, effectiveModelId, deriveJavaActionId, normalizeLinkData,
	collectLinkIssues, buildExportChecks, buildLinkSummary,
	parsePluginVersion, compareVersions,
} from '../src/link-core.mjs';

const FAMILIES = {
	injector: { label: '针剂', variants: [
		{ id: '', label: '自动注射器（默认）', ticksRange: [40, 40] },
		{ id: 'morphine', label: '吗啡 · 手动推杆', ticksRange: [40, 40] },
	] },
	salve: { label: '外用药', variants: [
		{ id: '', label: '凡士林 / 通用', ticksRange: [45, 45] },
		{ id: 'golden_star_balm', label: '金星软膏', ticksRange: [45, 45] },
	] },
};

// 1. Path helpers keep the existing export layout stable and accept overrides.
assert.equal(normalizeRootPath('E:\\Dev\\Repo\\'), 'E:/Dev/Repo');
assert.equal(normalizeFilePath(' geo/medical/x.geo.json '), 'geo/medical/x.geo.json');
assert.equal(normalizeFilePath('./geo/medical/x.geo.json'), 'geo/medical/x.geo.json');
assert.equal(isAbsolutePath('C:/repo/x'), true);
assert.equal(isAbsolutePath('/repo/x'), true);
assert.equal(isAbsolutePath('geo/medical/x.geo.json'), false);
assert.equal(resolveExportPath('src/main/resources/assets/escapefromblockov/geo/medical/x.geo.json', 'E:/Repo'), 'E:/Repo/src/main/resources/assets/escapefromblockov/geo/medical/x.geo.json');
assert.equal(resolveExportPath('D:/out/x.geo.json', 'E:/Repo'), 'D:/out/x.geo.json');
assert.equal(resolveExportPath('', 'E:/Repo'), '');
assert.equal(safeFileName('Golden Star Balm!'), 'golden_star_balm_');
assert.equal(safeFileName(''), 'model');

// 2. Effective model id: explicit link wins, otherwise the project name.
assert.equal(effectiveModelId('Salve', 'goldenstarbalm'), 'salve');
assert.equal(effectiveModelId('  ', 'GoldenStarbalm'), 'goldenstarbalm');
assert.equal(effectiveModelId(null, ''), '');
assert.equal(deriveJavaActionId('Golden_Star_Balm'), 'golden_star_balm');
assert.equal(deriveJavaActionId(''), '');

// 3. Link data normalization: type coercion only, invalid values are kept so
// they can be reported instead of silently erased. Idempotent.
const d = { modelId: 5, motionFamily: 'not_a_family', variant: 'morphine', javaActionId: null, geoPath: 'geo\\x.json', animPath: undefined, root: 'E:\\Repo\\' };
normalizeLinkData(d);
assert.equal(d.modelId, '');
assert.equal(d.motionFamily, 'not_a_family');
assert.equal(d.variant, 'morphine');
assert.equal(d.javaActionId, '');
assert.equal(d.geoPath, 'geo/x.json');
assert.equal(d.animPath, '');
assert.equal(d.root, 'E:/Repo');
normalizeLinkData(d);
assert.equal(d.geoPath, 'geo/x.json', 'normalization must be idempotent');

// Legacy data without the new fields normalizes cleanly.
const legacy = { version: 1, motionFamily: 'salve', variant: 'golden_star_balm', keys: [] };
normalizeLinkData(legacy);
assert.equal(legacy.modelId, '');
assert.equal(legacy.javaActionId, '');
assert.equal(legacy.motionFamily, 'salve');
assert.equal(legacy.variant, 'golden_star_balm');

// 4. Issue hints for unknown/invalid link values.
const unknownInput = {
	modelIdRaw: '', projectName: 'my_lotion',
	familyKey: '', motionFamily: 'not_a_family', variantRaw: '', variantResolved: '',
	javaActionIdRaw: '', geoPathRaw: '', animPathRaw: '', root: '',
};
const unknownIssues = collectLinkIssues(unknownInput, FAMILIES);
assert.ok(unknownIssues.some(i => i.level === 'warn' && i.text.includes('not_a_family')), 'unknown family must warn');
assert.ok(unknownIssues.some(i => i.level === 'err' && i.text.includes('根目录')), 'missing root must error');
assert.ok(unknownIssues.some(i => i.level === 'warn' && i.text.includes('动作 ID')), 'missing action id must warn');

const borrowedInput = {
	modelIdRaw: 'My_Lotion', projectName: 'my_lotion',
	familyKey: 'salve', motionFamily: 'salve', variantRaw: 'morphine', variantResolved: '',
	javaActionIdRaw: '', geoPathRaw: '', animPathRaw: '', root: 'E:/Repo',
};
const borrowedIssues = collectLinkIssues(borrowedInput, FAMILIES);
assert.ok(borrowedIssues.some(i => i.level === 'warn' && i.text.includes('morphine')), 'variant outside borrowed family must warn');

const knownInput = {
	modelIdRaw: '', projectName: 'injector',
	familyKey: 'injector', motionFamily: '', variantRaw: 'morphine', variantResolved: 'morphine',
	javaActionIdRaw: '', geoPathRaw: '', animPathRaw: '', root: 'E:/Repo',
};
assert.deepEqual(collectLinkIssues(knownInput, FAMILIES), [], 'valid known config must have no issues');

const overrideInput = { ...knownInput, modelIdRaw: 'salve' };
assert.ok(collectLinkIssues(overrideInput, FAMILIES).some(i => i.level === 'info' && i.text.includes('salve')), 'model id mismatch must inform');

// 5. Export preflight gates: format, root, action id.
assert.deepEqual(buildExportChecks({ hasFormat: false }, FAMILIES).map(c => c.level), ['err']);
const noRoot = buildExportChecks({ ...knownInput, hasFormat: true, root: '' }, FAMILIES);
assert.ok(noRoot.some(c => c.level === 'err' && c.text.includes('根目录')), 'missing root must be an export error');
const ready = buildExportChecks({ ...knownInput, hasFormat: true }, FAMILIES);
assert.ok(ready.some(c => c.level === 'ok' && c.text.includes('morphine')), 'derived action id must show in checks');
assert.ok(!ready.some(c => c.level === 'err'), 'ready config must have no export errors');
const overrideChecks = buildExportChecks({ ...knownInput, hasFormat: true, geoPathRaw: 'geo/custom.geo.json', animPathRaw: 'C:/out/custom.animation.json' }, FAMILIES);
assert.ok(overrideChecks.some(c => c.level === 'ok' && c.text.includes('E:/Repo/geo/custom.geo.json')), 'relative override resolves against root');
assert.ok(overrideChecks.some(c => c.level === 'ok' && c.text.includes('C:/out/custom.animation.json')), 'absolute override stays absolute');

// 6. Link summary for the panel.
const summary = buildLinkSummary(knownInput, FAMILIES);
assert.equal(summary.modelId, 'injector');
assert.equal(summary.familyKey, 'injector');
assert.equal(summary.familyLabel, '针剂');
assert.equal(summary.variantId, 'morphine');
assert.equal(summary.javaActionId, 'morphine');
assert.equal(summary.javaActionIdSource, 'derived');
assert.equal(summary.generic, false);
const genericSummary = buildLinkSummary(unknownInput, FAMILIES);
assert.equal(genericSummary.generic, true);
assert.equal(genericSummary.familyLabel, '');
assert.equal(genericSummary.javaActionIdSource, 'missing');

assert.equal(normalizeText(null), '');

// 7. Plugin version parsing and numeric comparison for update checks.
assert.equal(parsePluginVersion("const VERSION = '1.1.0';"), '1.1.0', 'single quotes');
assert.equal(parsePluginVersion('const VERSION = "1.1.0";'), '1.1.0', 'double quotes');
assert.equal(parsePluginVersion('/* no version declaration here */'), '', 'missing declaration returns empty');
assert.equal(parsePluginVersion('const VERSION_NAME = \'1.0.0\';'), '', 'other names do not match');
assert.equal(parsePluginVersion(''), '');
assert.equal(parsePluginVersion(null), '');
assert.equal(compareVersions('1.10.0', '1.9.0'), 1, 'numeric segment comparison');
assert.equal(compareVersions('1.9.0', '1.10.0'), -1);
assert.equal(compareVersions('1.1.0', '1.1.0'), 0, 'equal versions');
assert.equal(compareVersions('1.1', '1.1.0'), 0, 'missing trailing segment treated as zero');
assert.equal(compareVersions('1.1.1', '1.1'), 1);
assert.equal(compareVersions('abc', '1.0.0'), 0, 'invalid input');
assert.equal(compareVersions('1.x.0', '1.0.0'), 0, 'non-numeric segment');
assert.equal(compareVersions('', '1.0.0'), 0);
assert.equal(compareVersions(null, undefined), 0);
console.log('link-core tests passed');
