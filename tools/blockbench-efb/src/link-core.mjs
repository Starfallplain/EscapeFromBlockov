/*
 * EFB project-link helpers - pure JS shared by the Blockbench plugin and the
 * Node tests. No Blockbench / THREE / DOM dependencies.
 *
 * Java-side identity (MedicalCatalog): model = motion family + geo/animation
 * file stem, id = catalog item id that drives variant branches.
 */

export function normalizeText(v) {
	return String(v == null ? '' : v).trim();
}

export function normalizeRootPath(v) {
	return normalizeText(v).replace(/\\/g, '/').replace(/\/+$/, '');
}

export function normalizeFilePath(v) {
	return normalizeText(v).replace(/\\/g, '/').replace(/^\.\//, '');
}

export function isAbsolutePath(p) {
	return /^([a-z]:)?\//i.test(String(p || ''));
}

export function resolveExportPath(value, root) {
	const p = normalizeFilePath(value);
	if (!p) return '';
	if (isAbsolutePath(p)) return p;
	const r = normalizeRootPath(root);
	return r ? r + '/' + p : p;
}

export function safeFileName(name) {
	const n = normalizeText(name).toLowerCase().replace(/[^a-z0-9_\-]+/g, '_');
	return n || 'model';
}

// The identity used for family lookup and export naming: an explicit link
// modelId when set, otherwise the current Blockbench project name.
export function effectiveModelId(modelId, projectName) {
	return normalizeText(modelId).toLowerCase() || normalizeText(projectName).toLowerCase();
}

// Java variant branches key off the catalog item id, so a non-empty variant id
// doubles as the default catalog id.
export function deriveJavaActionId(variantId) {
	return normalizeText(variantId).toLowerCase();
}

export function variantIsValid(families, familyKey, variantId) {
	const fam = families && familyKey ? families[familyKey] : null;
	if (!fam || !Array.isArray(fam.variants)) return false;
	return fam.variants.some(v => v && v.id === variantId);
}

// First variant of a family, safe against malformed tables.
export function firstVariantId(families, familyKey) {
	const fam = families && familyKey ? families[familyKey] : null;
	const v = fam && Array.isArray(fam.variants) ? fam.variants[0] : null;
	return v && v.id != null ? v.id : '';
}

// In-place, idempotent type normalization for the project link data. Invalid
// values are kept (so nothing is silently erased) and reported as issues by
// collectLinkIssues instead.
export function normalizeLinkData(d) {
	if (!d || typeof d !== 'object' || Array.isArray(d)) return;
	for (const k of ['modelId', 'motionFamily', 'variant', 'javaActionId', 'geoPath', 'animPath', 'root']) {
		if (typeof d[k] !== 'string') d[k] = '';
	}
	for (const k of ['modelId', 'javaActionId', 'geoPath', 'animPath', 'root']) {
		d[k] = k === 'root' ? normalizeRootPath(d[k]) : normalizeFilePath(d[k]);
	}
}

// Readable hints for hand-edited or stale link values. Never mutates anything.
export function collectLinkIssues(input, families) {
	const issues = [];
	const add = (level, text) => issues.push({ level, text });
	const i = input || {};
	const fam = families || {};
	const modelId = effectiveModelId(i.modelIdRaw, i.projectName);
	if (!modelId) add('err', '还没有模型 ID：请填写模型 ID/文件名，或用「一键创建关联」写入当前工程名');
	else if (i.modelIdRaw && normalizeText(i.modelIdRaw).toLowerCase() !== normalizeText(i.projectName || '').toLowerCase() && i.projectName) {
		add('info', `模型 ID「${normalizeText(i.modelIdRaw)}」与当前工程名「${normalizeText(i.projectName)}」不一致：预览/导出/注册都以模型 ID 为准；清空该字段可重新跟随工程名`);
	}
	const motionFamily = normalizeText(i.motionFamily);
	if (motionFamily && !fam[motionFamily]) {
		add('warn', `动作族「${motionFamily}」未注册：预览已回退到通用动作；请从下拉里重新选择，或清空后保持回退`);
	}
	const resolvedFamily = i.familyKey && fam[i.familyKey] ? i.familyKey : '';
	const variantRaw = normalizeText(i.variantRaw);
	if (resolvedFamily && variantRaw && !variantIsValid(fam, resolvedFamily, variantRaw)) {
		add('warn', `变体「${variantRaw}」不在动作族「${resolvedFamily}」中：预览/烘焙已回退到该族默认变体；请从下拉里重新选择`);
	}
	const javaActionId = normalizeText(i.javaActionIdRaw);
	const derivedId = deriveJavaActionId(resolvedFamily ? i.variantResolved : '');
	const effectiveId = javaActionId || derivedId;
	if (!effectiveId) {
		add('warn', 'Java 侧动作 ID 未填写：导出不受影响；注册 MedicalCatalog 条目时需要它（如 vaseline、morphine）');
	} else if (javaActionId && !/^[a-z0-9_\-]+$/.test(javaActionId)) {
		add('warn', `Java 侧动作 ID「${javaActionId}」建议使用小写字母/数字/下划线（MedicalCatalog 的 id 风格）`);
	}
	if (!normalizeRootPath(i.root)) {
		add('err', '未设置项目根目录：请填写仓库根目录（如 E:/Dev/MC/Mods/EscapeFromBlockov），否则无法导出');
	}
	return issues;
}

// Export preflight: the three hard gates (format / root / action id) plus a
// summary line, consumed by the panel and by exportToProject.
export function buildExportChecks(input, families) {
	const checks = [];
	const add = (level, text) => checks.push({ level, text });
	const i = input || {};
	const fam = families || {};
	if (!i.hasFormat) {
		add('err', '当前项目不是 GeckoLib Animated Model，无法导出');
		return checks;
	}
	const root = normalizeRootPath(i.root);
	if (!root) add('err', '未设置项目根目录：导出会被阻止；请在「项目关联」填写仓库根目录');
	else add('ok', `项目根目录：${root}`);
	const modelId = effectiveModelId(i.modelIdRaw, i.projectName);
	if (i.familyKey && fam[i.familyKey]) {
		add('ok', `已关联注册动作族「${fam[i.familyKey].label}」（${modelId}）`);
	} else if (i.motionFamily && fam[normalizeText(i.motionFamily)]) {
		add('ok', `模型「${modelId}」借用动作族「${fam[normalizeText(i.motionFamily)].label}」做预览`);
	} else {
		add('warn', `模型「${modelId}」未注册 Java 手部动作族：预览使用通用回退动作；导出不受影响`);
	}
	const javaActionId = normalizeText(i.javaActionIdRaw);
	const variantId = normalizeText(i.variantResolved);
	const effectiveId = javaActionId || deriveJavaActionId(i.familyKey ? variantId : '');
	if (!effectiveId) add('warn', 'Java 侧动作 ID 未填写：导出不受影响；注册 MedicalCatalog 时需要动作 ID');
	else add('ok', `Java 侧动作 ID：${effectiveId}${javaActionId ? '' : '（按变体自动推导）'}`);
	if (root) {
		add('ok', `导出模型：${normalizeFilePath(i.geoPathRaw) ? resolveExportPath(i.geoPathRaw, root) : (i.geoDerived || '')}`);
		add('ok', `导出动画：${normalizeFilePath(i.animPathRaw) ? resolveExportPath(i.animPathRaw, root) : (i.animDerived || '')}`);
	}
	return checks;
}

// Flat text summary for the export card.
export function buildLinkSummary(input, families) {
	const i = input || {};
	const fam = families || {};
	const modelId = effectiveModelId(i.modelIdRaw, i.projectName);
	const familyKey = i.familyKey && fam[i.familyKey] ? i.familyKey : (normalizeText(i.motionFamily) && fam[normalizeText(i.motionFamily)] ? normalizeText(i.motionFamily) : '');
	const family = familyKey ? fam[familyKey] : null;
	const variantId = normalizeText(i.variantResolved);
	const variant = family && Array.isArray(family.variants) ? family.variants.find(v => v && v.id === variantId) || null : null;
	const javaExplicit = normalizeText(i.javaActionIdRaw);
	const javaDerived = deriveJavaActionId(i.familyKey ? variantId : '');
	const root = normalizeRootPath(i.root);
	return {
		modelId,
		familyKey,
		familyLabel: family ? family.label : '',
		variantId,
		variantLabel: variant ? variant.label : '',
		borrowed: !!i.borrowed,
		generic: !familyKey,
		javaActionId: javaExplicit || javaDerived,
		javaActionIdSource: javaExplicit ? 'explicit' : (javaDerived ? 'derived' : 'missing'),
		root,
		geoPath: root ? (normalizeFilePath(i.geoPathRaw) ? resolveExportPath(i.geoPathRaw, root) : (i.geoDerived || '')) : (normalizeFilePath(i.geoPathRaw) ? resolveExportPath(i.geoPathRaw, root) : ''),
		animPath: root ? (normalizeFilePath(i.animPathRaw) ? resolveExportPath(i.animPathRaw, root) : (i.animDerived || '')) : (normalizeFilePath(i.animPathRaw) ? resolveExportPath(i.animPathRaw, root) : ''),
	};
}

// Extract the plugin version from built plugin source (single or double quotes).
export function parsePluginVersion(text) {
	const m = String(text == null ? '' : text).match(/\bconst\s+VERSION\s*=\s*(['"])([^'"\r\n]+)\1/);
	return m ? m[2].trim() : '';
}

// Compare dotted numeric versions (1.10.0 > 1.9.0): 1 / -1, or 0 when equal
// or unparseable.
export function compareVersions(a, b) {
	const parse = (v) => {
		const s = String(v == null ? '' : v).trim();
		if (!s) return null;
		const parts = s.split('.');
		if (parts.some(p => !/^\d+$/.test(p))) return null;
		return parts.map(Number);
	};
	const pa = parse(a), pb = parse(b);
	if (!pa || !pb) return 0;
	const n = Math.max(pa.length, pb.length);
	for (let i = 0; i < n; i++) {
		const x = pa[i] || 0, y = pb[i] || 0;
		if (x > y) return 1;
		if (x < y) return -1;
	}
	return 0;
}
