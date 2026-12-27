/*
 * EFB GeckoLib Workflow - Blockbench plugin for EscapeFromBlockov
 *
 * This section is concatenated with src/motion-core.mjs by build.mjs so the
 * procedural hand choreography, the Three.js overlay, the Vue panel and the
 * project sync helpers all live in one installable plugin file.
 */
const PLUGIN_ID = 'efb_geckolib_workflow';
const VERSION = '1.2.0';
const MODID = 'escapefromblockov';
const ASSET_REL = 'src/main/resources/assets/' + MODID;
const STORE_KEY = 'efb_hand_action';
const PANEL_ID = 'efb_geckolib_workflow';
const PLUGIN_UPDATE_URLS = [
	'https://cdn.jsdelivr.net/gh/Starfallplain/EscapeFromBlockov@main/tools/blockbench-efb/efb_geckolib_workflow.js',
	'https://raw.githubusercontent.com/Starfallplain/EscapeFromBlockov/main/tools/blockbench-efb/efb_geckolib_workflow.js',
];

// ---------------------------------------------------------------------------
// Project-specific data tables (kept in sync with the Java side)
// ---------------------------------------------------------------------------

const FAMILIES = {
	injector: { label: '针剂', variants: [
		{ id: '', label: '自动注射器（默认）', ticksRange: [40, 40] },
		{ id: 'morphine', label: '吗啡 · 手动推杆', ticksRange: [40, 40] },
	] },
	blister: { label: '药片', variants: [
		{ id: '', label: '泡罩包装（通用）', ticksRange: [30, 35] },
	] },
	salve: { label: '外用药', variants: [
		{ id: '', label: '凡士林 / 通用', ticksRange: [45, 45] },
		{ id: 'golden_star_balm', label: '金星软膏', ticksRange: [45, 45] },
	] },
	strap: { label: '止血带', variants: [
		{ id: '', label: 'CAT（默认）', ticksRange: [35, 35] },
		{ id: 'esmarch', label: 'Esmarch 旋杆式', ticksRange: [55, 55] },
	] },
	splint: { label: '夹板', variants: [
		{ id: '', label: '标准夹板', ticksRange: [45, 45] },
		{ id: 'alu_splint', label: '铝制夹板', ticksRange: [55, 55] },
		{ id: 'tigzresq', label: 'TIGZ ResQ', ticksRange: [65, 65] },
	] },
	wrap: { label: '绷带', variants: [
		{ id: '', label: '卷式绷带（默认）', ticksRange: [30, 35] },
		{ id: 'calok_b', label: 'CALOK-B 压迫敷料', ticksRange: [30, 30] },
	] },
	pouch: { label: '急救包', variants: [
		{ id: '', label: '急救包（通用）', ticksRange: [50, 90] },
	] },
	surgery: { label: '手术包', variants: [
		{ id: '', label: '手术包（通用）', ticksRange: [160, 220] },
	] },
};

const REQUIRED_BONES = {
	injector: ['handle', 'cap', 'piston'],
	blister: ['handle'],
	pouch: ['handle', 'lid', 'supply'],
	salve: ['handle', 'lid'],
	splint: ['handle', 'clasp'],
	strap: ['handle', 'spindle', 'tail'],
	surgery: ['handle', 'lid', 'tool', 'bandage', 'forceps_left', 'forceps_right'],
	wrap: ['handle', 'strip'],
};

const PHASES = {
	injector: [
		{ from: 0, to: .14, name: '取针' },
		{ from: .14, to: .245, name: '拔帽' },
		{ from: .245, to: .39, name: '翻腕 / 对准' },
		{ from: .39, to: .45, name: '扎入' },
		{ from: .45, to: .70, name: '推注' },
		{ from: .70, to: .80, name: '停留 / 拔针' },
		{ from: .80, to: 1, name: '收手' },
	],
	blister: [
		{ from: 0, to: .097, name: '持泡罩' },
		{ from: .097, to: .317, name: '扶稳 / 对准' },
		{ from: .317, to: .432, name: '按压泡罩' },
		{ from: .432, to: .534, name: '取药片' },
		{ from: .534, to: .778, name: '送入口中' },
		{ from: .778, to: .827, name: '吞咽' },
		{ from: .827, to: 1, name: '放下 / 收手' },
	],
	salve: [
		{ from: 0, to: .17, name: '持罐 / 拧盖前' },
		{ from: .17, to: .36, name: '拧开盖子' },
		{ from: .36, to: .445, name: '移开盖子' },
		{ from: .445, to: .531, name: '蘸取药膏' },
		{ from: .531, to: .685, name: '涂抹' },
		{ from: .685, to: .84, name: '收手回盖' },
		{ from: .84, to: 1, name: '合盖收手' },
	],
	strap: [
		{ from: 0, to: .07, name: '持带' },
		{ from: .07, to: .22, name: '放置' },
		{ from: .22, to: .397, name: '拉带' },
		{ from: .397, to: .565, name: '上旋杆 / 旋紧' },
		{ from: .565, to: .643, name: '换握' },
		{ from: .643, to: .78, name: '再旋' },
		{ from: .78, to: .862, name: '锁定' },
		{ from: .862, to: 1, name: '收手' },
	],
	splint: [
		{ from: 0, to: .137, name: '持夹板' },
		{ from: .137, to: .226, name: '展开' },
		{ from: .226, to: .45, name: '贴合' },
		{ from: .45, to: .554, name: '扣合前' },
		{ from: .554, to: .697, name: '按扣固定' },
		{ from: .697, to: .848, name: '检查 / 轻拍' },
		{ from: .848, to: 1, name: '收手' },
	],
	wrap: [
		{ from: 0, to: .07, name: '起卷' },
		{ from: .07, to: .164, name: '贴近手臂' },
		{ from: .164, to: .466, name: '绕第一圈' },
		{ from: .466, to: .795, name: '绕第二圈' },
		{ from: .795, to: .832, name: '撕断' },
		{ from: .832, to: .88, name: '压平' },
		{ from: .88, to: 1, name: '收手' },
	],
	pouch: [
		{ from: 0, to: .12, name: '持包' },
		{ from: .12, to: .335, name: '开包' },
		{ from: .335, to: .474, name: '取敷料' },
		{ from: .474, to: .69, name: '按压处理' },
		{ from: .69, to: .80, name: '收回 / 合包' },
		{ from: .80, to: 1, name: '收手' },
	],
	surgery: [
		{ from: 0, to: .065, name: '持包' },
		{ from: .065, to: .177, name: '开包' },
		{ from: .177, to: .477, name: '取钳 / 夹取' },
		{ from: .477, to: .58, name: '放回 / 换工具' },
		{ from: .58, to: .848, name: '取绷带 / 缠绕' },
		{ from: .848, to: .946, name: '收纳 / 合包' },
		{ from: .946, to: 1, name: '收手' },
	],
};

const PHASES_CALOK_B = [
	{ from: 0, to: .18, name: '持敷料' },
	{ from: .18, to: .35, name: '放置' },
	{ from: .35, to: .51, name: '按压' },
	{ from: .51, to: .59, name: '松压' },
	{ from: .59, to: .735, name: '再压' },
	{ from: .735, to: .88, name: '压平 / 松手' },
	{ from: .88, to: 1, name: '收手' },
];

const marker = (t, label) => ({ t, label });
const GENERIC_PHASES = [
	{ from: 0, to: .1, name: '起手' },
	{ from: .1, to: .8, name: '持握展示' },
	{ from: .8, to: 1, name: '收手' },
];
const GENERIC_MARKERS = [marker(.1, '持握'), marker(.8, '收手')];
const MARKERS = {
	blister: [marker(.097, '扶稳'), marker(.317, '按压泡罩'), marker(.432, '压出'), marker(.534, '送服'), marker(.778, '吞咽'), marker(.827, '放下')],
	salve: [marker(.17, '拧盖'), marker(.36, '移盖'), marker(.445, '蘸取'), marker(.531, '涂抹'), marker(.685, '收手'), marker(.84, '合盖')],
	strap: [marker(.07, '放置'), marker(.22, '拉带'), marker(.397, '上旋杆'), marker(.432, '旋紧'), marker(.565, '换握'), marker(.643, '再旋'), marker(.78, '锁定'), marker(.862, '收手')],
	splint: [marker(.137, '展开'), marker(.202, '贴合'), marker(.554, '按扣'), marker(.697, '检查'), marker(.76, '轻拍'), marker(.848, '收手')],
	wrap: [marker(.07, '起卷'), marker(.164, '绕第一圈'), marker(.466, '绕第二圈'), marker(.795, '撕断'), marker(.832, '压平'), marker(.88, '收手')],
	wrap_calok_b: [marker(.18, '放置'), marker(.35, '按压'), marker(.51, '松压'), marker(.59, '再压'), marker(.735, '松压'), marker(.75, '收手')],
	pouch: [marker(.12, '开包'), marker(.335, '取敷料'), marker(.474, '按压'), marker(.564, '松压'), marker(.596, '再压'), marker(.665, '松压'), marker(.80, '合包'), marker(.922, '收手')],
	surgery: [marker(.065, '开包'), marker(.177, '取钳'), marker(.26, '夹取'), marker(.301, '提拉'), marker(.345, '再夹'), marker(.418, '再提拉'), marker(.477, '放回'), marker(.58, '取绷带'), marker(.645, '缠绕'), marker(.772, '拉紧'), marker(.848, '收纳'), marker(.865, '合包')],
};

function getPhaseList(familyKey, variantId) {
	if (familyKey === 'wrap' && variantId === 'calok_b') return PHASES_CALOK_B;
	return PHASES[familyKey] || [{ from: 0, to: 1, name: '—' }];
}

function getMarkerList(familyKey, variantId) {
	if (familyKey === 'injector') {
		const list = [marker(.14, '拔帽'), marker(.245, '翻腕')];
		if (variantId === 'morphine') list.push(marker(.45, '推注 / 手动推杆'));
		else { list.push(marker(.428, '自动点击')); list.push(marker(.45, '推注')); }
		list.push(marker(.695, '推完'), marker(.794, '收手'));
		return list.sort((a, b) => a.t - b.t);
	}
	if (familyKey === 'wrap' && variantId === 'calok_b') return MARKERS.wrap_calok_b.slice();
	return (MARKERS[familyKey] || []).slice().sort((a, b) => a.t - b.t);
}

// Which motion drives the procedural hand preview:
// - known model names use their own Java family;
// - unknown names can borrow a family picked in the panel (data.motionFamily);
// - otherwise they fall back to the generic hold from motion-core.
// Variants are always validated against the resolved family so preview,
// keyframes and export never see a variant id outside the table.
function resolveMotionSelection(familyKey, variantId, data) {
	if (familyKey) {
		const fam = FAMILIES[familyKey];
		const variant = fam.variants.find(v => v.id === variantId) || fam.variants[0];
		return { familyKey, variantId: variant.id, borrowed: false, generic: false };
	}
	const pick = typeof data.motionFamily === 'string' ? data.motionFamily : '';
	if (pick && FAMILIES[pick]) {
		const fam = FAMILIES[pick];
		const variant = fam.variants.find(v => v.id === (typeof data.variant === 'string' ? data.variant : '')) || fam.variants[0];
		return { familyKey: pick, variantId: variant.id, borrowed: true, generic: false };
	}
	return { familyKey: null, variantId: '', borrowed: false, generic: true };
}

function getPhaseListForMotion(sel) {
	if (!sel || !sel.familyKey) return GENERIC_PHASES;
	return getPhaseList(sel.familyKey, sel.variantId);
}

function getMarkerListForMotion(sel) {
	if (!sel || !sel.familyKey) return GENERIC_MARKERS;
	return getMarkerList(sel.familyKey, sel.variantId);
}

// ---------------------------------------------------------------------------
// Small helpers
// ---------------------------------------------------------------------------

function clampNum(v, min, max) { return v < min ? min : v > max ? max : v; }
function round(v, digits) { const p = Math.pow(10, digits); return Math.round(v * p) / p; }
function fmtNum(v, digits = 2) { const n = Number(v); return Number.isFinite(n) ? n.toFixed(digits) : '—'; }
function notify(msg, ms = 2600) {
	try { Blockbench.showQuickMessage(msg, ms); } catch (err) { console.log('[EFB] ' + msg); }
}
function normalizeQuat(q) {
	const len = Math.hypot(q[0], q[1], q[2], q[3]) || 1;
	return [q[0] / len, q[1] / len, q[2] / len, q[3] / len];
}
function cleanPose(pose) {
	if (!pose || !Array.isArray(pose.p) || pose.p.length < 3 || !Array.isArray(pose.q) || pose.q.length < 4) return null;
	const p = pose.p.slice(0, 3).map(Number);
	const q = pose.q.slice(0, 4).map(Number);
	if (!p.every(Number.isFinite) || !q.every(Number.isFinite)) return null;
	const s = Number.isFinite(Number(pose.s)) && Number(pose.s) > 0 ? Number(pose.s) : 44.4444;
	return { p, q: normalizeQuat(q), s };
}
function cleanKeys(keys) {
	const out = [];
	for (const k of Array.isArray(keys) ? keys : []) {
		if (!k || !Number.isFinite(Number(k.t))) continue;
		const op = cleanPose(k.op), sup = cleanPose(k.sup);
		if (!op || !sup) continue;
		out.push({ t: round(clampNum(Number(k.t), 0, 1), 4), op, sup });
	}
	out.sort((a, b) => a.t - b.t);
	return out;
}
function clonePose(pose) { return { p: pose.p.slice(), q: pose.q.slice(), s: pose.s }; }
function lerpPose(a, b, f) {
	if (!a) return clonePose(b);
	if (!b) return clonePose(a);
	return {
		p: [0, 1, 2].map(i => a.p[i] + (b.p[i] - a.p[i]) * f),
		q: quatSlerp(a.q, b.q, f),
		s: a.s + (b.s - a.s) * f,
	};
}
function evalPoseAt(keys, t) {
	if (!keys || !keys.length) return null;
	if (t <= keys[0].t) return { op: clonePose(keys[0].op), sup: clonePose(keys[0].sup) };
	const last = keys[keys.length - 1];
	if (t >= last.t) return { op: clonePose(last.op), sup: clonePose(last.sup) };
	let a = keys[0], b = last;
	for (let i = 0; i < keys.length - 1; i++) {
		if (t >= keys[i].t && t <= keys[i + 1].t) { a = keys[i]; b = keys[i + 1]; break; }
	}
	const span = b.t - a.t;
	const u = span > 1e-7 ? (t - a.t) / span : 1;
	const f = u * u * (3 - 2 * u);
	return { op: lerpPose(a.op, b.op, f), sup: lerpPose(a.sup, b.sup, f) };
}

// ---------------------------------------------------------------------------
// Plugin state, project data and context
// ---------------------------------------------------------------------------

const ui = {
	lastProjectKey: '',
	selectedKeyT: null,
	dragMode: 'translate',
	exportStatus: null,
	overlayErrorAt: 0,
	update: { status: 'idle', remoteVersion: '', content: '', error: '' },
};

const ov = {
	root: null,
	op: null,
	sup: null,
	skinTex: null,
	skinName: '内置默认皮肤',
	skinCustom: false,
	builtSlim: null,
	active: false,
	activeView: null,
	cloneRoot: null,
	clonePairs: null,
	cloneSrc: null,
	cloneSig: '',
	cameraSaved: null,
	cameraSnapped: false,
	drag: { active: false },
};

const CAM_SCALE = 64;
const CAM_FOV = 70;
const CAM_TARGET_Z = -32;
// Java drops the whole hand view by .81 blocks while idle. That fully leaves the
// first-person frame at t=0; the preview keeps a visible rest pose by damping
// only the camera-space drop (roll stays at the Java value).
const CAM_DROP_SCALE = 0.42;

function getData() {
	if (typeof Project === 'undefined' || !Project || typeof Project !== 'object') return null;
	let d = Project[STORE_KEY];
	if (!d || typeof d !== 'object' || Array.isArray(d)) { d = {}; Project[STORE_KEY] = d; }
	if (d.version !== 1) d.version = 1;
	normalizeLinkData(d);
	if (d.mode !== 'custom') d.mode = 'auto';
	if (typeof d._clean !== 'boolean') d._clean = false;
	if (!d._clean) {
		d.keys = cleanKeys(d.keys);
		d._clean = true;
	} else if (!Array.isArray(d.keys)) d.keys = [];
	for (const k of ['showHands', 'showOperating', 'showSupporting', 'sleeve']) {
		if (typeof d[k] !== 'boolean') d[k] = true;
	}
	if (typeof d.slim !== 'boolean') d.slim = false;
	if (d.view !== 'camera' && d.view !== 'local') d.view = 'camera';
	if (typeof d.root !== 'string') d.root = '';
	return d;
}

function markDirty() {
	if (typeof Project !== 'undefined' && Project && typeof Project === 'object') Project.saved = false;
}

function modelName() {
	if (typeof Project === 'undefined' || !Project || typeof Project !== 'object') return '';
	return String(Project.name || '').trim().toLowerCase();
}

function getActiveAnim() {
	if (typeof Animation === 'undefined' || !Animation) return null;
	const all = Animation.all || [];
	return Animation.selected || all.find(a => a.name === 'use') || all[0] || null;
}

function findUseAnimation() {
	if (typeof Animation === 'undefined' || !Animation) return null;
	return (Animation.all || []).find(a => a.name === 'use') || null;
}

function detectRootFromPath() {
	if (typeof Project === 'undefined' || !Project || typeof Project !== 'object') return '';
	const candidates = [Project.save_path, Project.export_path, Blockbench && Blockbench.file_path];
	for (const p of candidates) {
		if (!p) continue;
		const norm = String(p).replace(/\\/g, '/');
		let m = norm.match(/^(.*?)\/models\/medical\/[^/]+$/i);
		if (m) return (m[1] || '').replace(/\/+$/, '');
		m = norm.match(/^(.*?)\/src\/main\/resources\/assets\/escapefromblockov\//i);
		if (m) return (m[1] || '').replace(/\/+$/, '');
	}
	return '';
}

function resolveRoot(data) {
	const manual = String((data && data.root) || '').trim();
	if (manual) return manual.replace(/\\/g, '/').replace(/\/+$/, '');
	return detectRootFromPath();
}

function projectPaths(data) {
	const root = resolveRoot(data);
	const name = safeFileName(effectiveModelId(data && data.modelId, modelName()));
	// The bbmodel source is the project file itself when saved; only fall back
	// to the derived name for unsaved projects.
	let source = '';
	try {
		const save = String((typeof Project !== 'undefined' && Project && Project.save_path) || '').replace(/\\/g, '/').trim();
		if (save) source = save;
	} catch (err) {}
	if (!source) source = root ? root + '/models/medical/' + name + '.bbmodel' : '';
	const geoDerived = root ? root + '/' + ASSET_REL + '/geo/medical/' + name + '.geo.json' : '';
	const animDerived = root ? root + '/' + ASSET_REL + '/animations/medical/' + name + '.animation.json' : '';
	const geo = normalizeFilePath(data && data.geoPath) ? resolveExportPath(data.geoPath, root) : geoDerived;
	const anim = normalizeFilePath(data && data.animPath) ? resolveExportPath(data.animPath, root) : animDerived;
	const relOf = (p) => root && p && p.startsWith(root + '/') ? p.slice(root.length + 1) : p;
	return {
		root, name,
		source,
		geo, anim, geoDerived, animDerived,
		sourceRel: relOf(source) || ('models/medical/' + name + '.bbmodel'),
		geoRel: relOf(geo),
		animRel: relOf(anim),
	};
}

function getContext() {
	if (typeof Project === 'undefined' || !Project || typeof Project !== 'object') return null;
	if (!Project.format || Project.format.id !== 'geckolib_model') return null;
	const data = getData();
	if (!data) return null;
	const name = effectiveModelId(data.modelId, modelName());
	const familyKey = FAMILIES[name] ? name : null;
	const motion = resolveMotionSelection(familyKey, typeof data.variant === 'string' ? data.variant : '', data);
	const family = motion.familyKey ? FAMILIES[motion.familyKey] : null;
	const variant = family ? (family.variants.find(v => v.id === motion.variantId) || null) : null;
	return { data, name, familyKey, family, variantId: motion.variantId, variant, motion, anim: getActiveAnim() };
}

// Single motion resolver for preview, camera presets and key baking so the
// panel preview and every derived pose use exactly the same pose source.
function createMotion(ctx, t) {
	const sel = ctx.motion || resolveMotionSelection(ctx.familyKey, ctx.variantId, ctx.data);
	const motion = sel.familyKey
		? new MedicalMotion(sel.familyKey, sel.variantId, t, !!ctx.data.slim, !!ctx.data.sleeve)
		: new MedicalMotion(null, '', t, !!ctx.data.slim, !!ctx.data.sleeve); // generic fallback in motion-core
	motion.motionSource = sel;
	return motion;
}

// Single link-model input for issue hints, export checks and the panel
// summary, derived from the same context that drives preview and keyframes.
function getLinkInput(ctx) {
	const d = ctx && ctx.data ? ctx.data : {};
	const motion = ctx && ctx.motion ? ctx.motion : { familyKey: '', variantId: '', borrowed: false };
	const paths = projectPaths(d);
	return {
		hasFormat: true,
		modelIdRaw: d.modelId,
		projectName: modelName(),
		familyKey: motion.familyKey || '',
		motionFamily: typeof d.motionFamily === 'string' ? d.motionFamily : '',
		variantRaw: typeof d.variant === 'string' ? d.variant : '',
		variantResolved: motion.variantId || '',
		borrowed: !!motion.borrowed,
		javaActionIdRaw: d.javaActionId,
		geoPathRaw: d.geoPath,
		animPathRaw: d.animPath,
		root: resolveRoot(d),
		geoDerived: paths.geoDerived,
		animDerived: paths.animDerived,
	};
}

function getLinkIssues(ctx) {
	return collectLinkIssues(getLinkInput(ctx), FAMILIES);
}

function getExportChecks(ctx) {
	return buildExportChecks(getLinkInput(ctx), FAMILIES);
}

// ---------------------------------------------------------------------------
// Timeline clock, phases and snapshot for the panel
// ---------------------------------------------------------------------------

function getClock() {
	const empty = { t: 0, time: 0, len: 2, playing: false, phaseName: '', phaseRange: '', segments: [], markers: [] };
	const ctx = getContext();
	if (!ctx || typeof Timeline === 'undefined') return empty;
	const anim = ctx.anim;
	const len = anim && Number(anim.length) > 0 ? Number(anim.length) : 2;
	const rawTime = Number(Timeline.time) || 0;
	const time = clampNum(rawTime, 0, len);
	const t = time / len;
	const out = { t, time, len, playing: !!Timeline.playing, phaseName: '', phaseRange: '', segments: [], markers: [] };
	out.segments = getPhaseListForMotion(ctx.motion);
	out.markers = getMarkerListForMotion(ctx.motion);
	const eps = 1e-9;
	let phase = out.segments[out.segments.length - 1];
	for (const s of out.segments) {
		if (t >= s.from - eps && (t < s.to - eps || (s.to >= 1 - eps && t <= 1 + eps && t >= s.from - eps))) { phase = s; break; }
	}
	if (!phase) phase = { from: 0, to: 1, name: '—' };
	out.phaseName = phase.name;
	out.phaseRange = `${fmtNum(phase.from * len)}–${fmtNum(phase.to * len)}s`;
	return out;
}

function eulerFromQuatFull(q) {
	const e = new THREE.Euler().setFromQuaternion(new THREE.Quaternion(q[0], q[1], q[2], q[3]).normalize(), 'YXZ');
	return [e.x / DEG, e.y / DEG, e.z / DEG];
}
function quatFromEuler(e) {
	const q = new THREE.Quaternion().setFromEuler(new THREE.Euler(e[0] * DEG, e[1] * DEG, e[2] * DEG, 'YXZ'));
	return [q.x, q.y, q.z, q.w];
}

function findMissingRestKeys(use) {
	const missing = [];
	if (!use) return missing;
	const L = Number(use.length) || 0;
	const groups = (typeof Group !== 'undefined' && Group.all) || [];
	for (const [uuid, ba] of Object.entries(use.animators || {})) {
		if (!ba || !ba.keyframes || !ba.keyframes.length) continue;
		const group = groups.find(g => g.uuid === uuid);
		const bone = (group && group.name) || ba.name || uuid;
		for (const ch of ['rotation', 'position', 'scale']) {
			const arr = ba[ch];
			if (!Array.isArray(arr) || !arr.length) continue;
			if (!arr.some(k => Math.abs(k.time) < 1e-4)) missing.push({ ba, bone, channel: ch, time: 0 });
			if (!arr.some(k => Math.abs(k.time - L) < 1e-4)) missing.push({ ba, bone, channel: ch, time: L });
		}
	}
	return missing;
}

function computeChecks(ctx, data, family) {
	const out = [];
	const push = (level, text) => out.push({ level, text });
	if (!ctx) return out;
	push('ok', '格式：GeckoLib Animated Model');
	if (!family) {
		const sel = ctx.motion;
		const source = sel && sel.familyKey ? `借用的「${FAMILIES[sel.familyKey].label}」动作` : '通用回退动作';
		push('warn', `模型「${ctx.name}」未注册 Java 手部动作：手部预览使用${source}（可在「项目关联 → 医疗动作族」切换），导出不受影响`);
	} else {
		const required = REQUIRED_BONES[ctx.name] || [];
		const groups = new Set((Group.all || []).map(g => g.name));
		const missing = required.filter(n => !groups.has(n));
		if (missing.length) push('err', `缺少 Java 引用的骨骼：${missing.join('、')}`);
		else push('ok', `骨骼齐全：${required.join('、')}`);
	}
	const use = findUseAnimation();
	if (!use) {
		push('err', '缺少名为 use 的动画（MedicalItem 固定触发 "use"）');
		return out;
	}
	if (Math.abs((Number(use.length) || 0) - 2) <= 1e-4) push('ok', 'use 时长为 2.0s');
	else push('warn', `use 时长为 ${use.length}s，项目约定 2.0s（Java 用 40/ticks 倍速适配）`);
	if (use.loop === 'once') push('ok', 'use 循环模式为 once');
	else push('warn', `use 循环模式为 ${use.loop || '?'}，项目约定 once`);
	let bones = 0, totalKeys = 0, outOfRange = 0;
	const orphans = [];
	for (const [uuid, ba] of Object.entries(use.animators || {})) {
		if (!ba || !ba.keyframes || !ba.keyframes.length) continue;
		bones++;
		if (!(Group.all || []).some(g => g.uuid === uuid)) orphans.push(ba.name || uuid);
		for (const kf of ba.keyframes) {
			totalKeys++;
			if (!(kf.time >= -1e-4 && kf.time <= (Number(use.length) || 0) + 1e-4)) outOfRange++;
		}
	}
	if (!bones) push('err', 'use 动画没有任何骨骼关键帧');
	else push('ok', `${bones} 根动画骨骼 / ${totalKeys} 个关键帧`);
	if (orphans.length) push('warn', `动画包含已删除骨骼的轨道：${orphans.join('、')}`);
	if (outOfRange) push('warn', `${outOfRange} 个关键帧时间超出 0–${use.length}s`);
	const missing = findMissingRestKeys(use);
	if (missing.length) {
		const shown = missing.slice(0, 4).map(m => `${m.bone}.${m.channel}`).join('、');
		push('warn', `首/尾静止键缺失 ${missing.length} 处：${shown}${missing.length > 4 ? ' …' : ''}`);
	}
	if (data && data.mode === 'custom' && data.keys && data.keys.length) {
		push('ok', `自定义手部关键帧 ${data.keys.length} 个（覆盖 Java 程序动作）`);
	}
	return out;
}

function buildSelectedKeySnapshot(key, len) {
	const arm = (pose) => ({
		p: pose.p.map(v => round(v, 2)),
		e: eulerFromQuatFull(pose.q).map(v => round(v, 1)),
	});
	return { t: key.t, time: key.t * len, op: arm(key.op), sup: arm(key.sup) };
}

function safeSnapshot() {
	try { return getSnapshot(); } catch (err) { console.warn('[EFB] snapshot failed', err); return emptySnapshot(); }
}
function emptySnapshot() {
	return {
		gecko: false,
		projectKey: '',
		dragMode: 'translate',
		checks: [],
		checkSummary: { level: 'none', text: '' },
		version: VERSION,
		pluginPath: '',
		updateStatus: 'idle',
		updateRemoteVersion: '',
		projectUnnamed: false,
	};
}

function getSnapshot() {
	if (typeof Project === 'undefined' || !Project || typeof Project !== 'object' || !Project.format) return emptySnapshot();
	const projectKey = `${Project.uuid || ''}|${Project.save_path || ''}|${Project.name || ''}`;
	if (projectKey !== ui.lastProjectKey) {
		ui.lastProjectKey = projectKey;
		ui.selectedKeyT = null;
		ui.exportStatus = null;
	}
	if (Project.format.id !== 'geckolib_model') return emptySnapshot();
	const ctx = getContext();
	if (!ctx) return emptySnapshot();
	const d = ctx.data;
	const projectName = modelName();
	const projectUnnamed = (!projectName || projectName === 'geckolib entity') && !String(d.modelId || '').trim();
	const family = ctx.family;
	const sel = ctx.motion;
	const motionFamily = sel && sel.familyKey ? FAMILIES[sel.familyKey] : null;
	const variant = motionFamily ? (motionFamily.variants.find(v => v.id === sel.variantId) || motionFamily.variants[0]) : null;
	const anim = ctx.anim;
	const len = anim && Number(anim.length) > 0 ? Number(anim.length) : 2;
	const keys = Array.isArray(d.keys) ? d.keys : [];
	const selKey = ui.selectedKeyT == null ? null : keys.find(k => Math.abs(k.t - ui.selectedKeyT) < 1e-4) || null;
	if (!selKey && ui.selectedKeyT != null) ui.selectedKeyT = null;
	// Own-family registration only; a borrowed family must not pass bone checks.
	const checks = computeChecks(ctx, d, ctx.familyKey ? FAMILIES[ctx.familyKey] : null);
	const errors = checks.filter(c => c.level === 'err').length;
	const warns = checks.filter(c => c.level === 'warn').length;
	const use = findUseAnimation();
	const restMissing = findMissingRestKeys(use).length > 0;
	const paths = projectPaths(d);
	const linkInput = getLinkInput(ctx);
	const linkIssues = collectLinkIssues(linkInput, FAMILIES);
	const exportChecks = buildExportChecks(linkInput, FAMILIES);
	const linkSummary = buildLinkSummary(linkInput, FAMILIES);
	const linkErr = linkIssues.some(i => i.level === 'err');
	const ticks = variant && variant.ticksRange ? variant.ticksRange : null;
	let realTimeText = '', speedText = '';
	if (ticks) {
		if (ticks[0] === ticks[1]) {
			realTimeText = `实机 ${fmtNum(ticks[0] / 20)}s（${ticks[0]} tick）`;
			speedText = `倍速 ${fmtNum(40 / ticks[0])}×`;
		} else {
			realTimeText = `实机 ${fmtNum(ticks[0] / 20)}–${fmtNum(ticks[1] / 20)}s（${ticks[0]}–${ticks[1]} tick）`;
			speedText = `倍速 ${fmtNum(40 / ticks[1])}–${fmtNum(40 / ticks[0])}×`;
		}
	}
	return {
		gecko: true,
		projectKey,
		version: VERSION,
		pluginPath: currentPluginPath(),
		updateStatus: ui.update.status,
		updateRemoteVersion: ui.update.remoteVersion,
		projectUnnamed,
		name: ctx.name,
		projectName,
		motionKnown: !!ctx.familyKey,
		motionFamily: sel.familyKey || '',
		motionBorrowed: !!sel.borrowed,
		motionGeneric: !!sel.generic,
		motionOptions: Object.keys(FAMILIES).map(k => ({ id: k, label: FAMILIES[k].label })),
		familyLabel: family ? family.label : '',
		familyKey: sel.familyKey || '',
		variants: motionFamily ? motionFamily.variants.map(v => ({ id: v.id, label: v.label })) : [],
		variant: variant ? variant.id : '',
		modelIdRaw: d.modelId,
		modelId: linkSummary.modelId,
		javaActionIdRaw: d.javaActionId,
		javaActionId: linkSummary.javaActionId,
		javaActionIdDerived: linkSummary.javaActionIdSource === 'derived',
		geoPathRaw: d.geoPath,
		animPathRaw: d.animPath,
		linkBadge: {
			level: linkErr ? 'err' : (ctx.familyKey ? 'ok' : 'warn'),
			text: linkErr ? '关联待修复' : (ctx.familyKey ? '已注册' : '未注册 · 回退'),
		},
		linkIssues,
		linkSummary,
		exportChecks,
		modelOptions: buildModelOptions(d.modelId),
		view: d.view,
		inAnimate: !!(typeof Modes !== 'undefined' && Modes.selected && Modes.selected.id === 'animate'),
		mode: d.mode,
		dragMode: ui.dragMode === 'rotate' ? 'rotate' : 'translate',
		keyCount: keys.length,
		keys: keys.map(k => ({ t: k.t, time: k.t * len, selected: k === selKey })),
		selectedKey: selKey ? buildSelectedKeySnapshot(selKey, len) : null,
		showHands: d.showHands,
		showOperating: d.showOperating,
		showSupporting: d.showSupporting,
		slim: d.slim,
		sleeve: d.sleeve,
		skinName: ov.skinName,
		skinCustom: !!ov.skinCustom,
		animName: anim ? anim.name : '(未选择动画)',
		realTimeText, speedText,
		checks,
		checkSummary: {
			level: errors ? 'err' : warns ? 'warn' : 'ok',
			text: errors ? `${errors} 项错误` : warns ? `${warns} 项警告` : '全部通过',
		},
		canNormalize: !!use && (Math.abs((Number(use.length) || 0) - 2) > 1e-4 || use.loop !== 'once'),
		canFixRestKeys: restMissing,
		root: paths.root,
		rootAuto: !d.root && !!detectRootFromPath(),
		paths: { sourceRel: paths.sourceRel, geoRel: paths.geoRel, animRel: paths.animRel, geo: paths.geo, anim: paths.anim, source: paths.source, geoDerived: paths.geoDerived, animDerived: paths.animDerived },
		exportStatus: ui.exportStatus,
	};
}

// Quick-pick options for the model id select: current project name, every
// registered family, plus whatever the artist typed.
function buildModelOptions(rawModelId) {
	const options = [];
	const seen = new Set();
	const push = (id, label) => {
		if (id && !seen.has(id)) { seen.add(id); options.push({ id, label }); }
	};
	const projectName = modelName();
	push(projectName, projectName + '（当前工程名）');
	for (const k of Object.keys(FAMILIES)) push(k, k + '（注册动作族 · 按 ' + k + ' 命名导出）');
	const custom = String(rawModelId || '').trim();
	if (custom) push(custom.toLowerCase(), custom + '（当前填写）');
	return options;
}

// ---------------------------------------------------------------------------
// Hand overlay: geometry, skin, Three.js objects
// ---------------------------------------------------------------------------

function paintDefaultSkin() {
	const canvas = document.createElement('canvas');
	canvas.width = 64; canvas.height = 64;
	const g = canvas.getContext('2d');
	g.clearRect(0, 0, 64, 64);
	const paint = (u, v, w, h, d, overlay) => {
		const regionW = 2 * d + 2 * w, regionH = d + h;
		g.clearRect(u, v, regionW, regionH);
		const sides = [
			[u, v + d, d, h], [u + d, v + d, w, h], [u + d + w, v + d, d, h], [u + d + w + d, v + d, w, h],
		];
		for (const [sx, sy, sw, sh] of sides) {
			for (let r = 0; r < sh; r++) {
				if (overlay && r > 5) continue;
				let col;
				if (r === 0) col = '#3d7f8a';
				else if (r <= 3) col = '#2f6570';
				else if (r === 4) col = overlay ? '#234f58' : '#ded5c8';
				else col = ((r + sx) % 5 === 0) ? '#bd8161' : (((r + sx) % 7 === 0) ? '#d29a78' : '#c98e6b');
				g.fillStyle = col;
				g.fillRect(sx, sy + r, sw, 1);
			}
		}
		// shoulder face (bottom of the cube) = shirt / sleeve
		for (let r = 0; r < d; r++) {
			g.fillStyle = r === 0 ? '#3d7f8a' : '#2b626c';
			g.fillRect(u + d + w, v + r, w, 1);
		}
		// hand end (top of the cube) = skin on the base layer only
		if (!overlay) {
			for (let r = 0; r < d; r++) {
				g.fillStyle = r === 0 ? '#d6a07e' : (r === d - 1 ? '#b97d5c' : '#c98e6b');
				g.fillRect(u + d, v + r, w, 1);
			}
			g.fillStyle = '#b47859';
			g.fillRect(u + d + 1, v + 1, Math.max(1, w - 2), 1);
		}
	};
	paint(40, 16, 4, 12, 4, false); // right arm base
	paint(32, 48, 4, 12, 4, false); // left arm base
	paint(40, 32, 4, 12, 4, true);  // right arm overlay
	paint(48, 48, 4, 12, 4, true);  // left arm overlay
	return canvas;
}

function setupSkinTexture(tex) {
	tex.magFilter = THREE.NearestFilter;
	tex.minFilter = THREE.NearestFilter;
	tex.generateMipmaps = false;
	tex.flipY = true;
	if (THREE.sRGBEncoding !== undefined) tex.encoding = THREE.sRGBEncoding;
	return tex;
}

function refreshSkinMaterials() {
	for (const key of ['op', 'sup']) {
		const arm = ov[key];
		if (!arm) continue;
		for (const mesh of [arm.base, arm.sleeveMesh]) {
			if (!mesh) continue;
			mesh.material.map = ov.skinTex;
			mesh.material.needsUpdate = true;
		}
	}
}

function installSkinTexture(tex, name, custom) {
	const old = ov.skinTex;
	ov.skinTex = tex;
	ov.skinName = name;
	ov.skinCustom = !!custom;
	if (old && old !== tex) { try { old.dispose(); } catch (err) {} }
	refreshSkinMaterials();
}

function installDefaultSkin() {
	if (typeof document === 'undefined' || typeof THREE === 'undefined') return;
	const tex = setupSkinTexture(new THREE.CanvasTexture(paintDefaultSkin()));
	installSkinTexture(tex, '内置默认皮肤', false);
}

function installSkinImage(img, name) {
	if (typeof THREE === 'undefined') return;
	const tex = setupSkinTexture(new THREE.Texture(img));
	tex.needsUpdate = true;
	installSkinTexture(tex, name || '自定义皮肤', true);
}
function resetSkinToDefault() {
	installDefaultSkin();
	updateOverlay();
}

// Build a cuboid BufferGeometry in vanilla arm pixel units (1 px = 1/16 block).
// Layout matches Minecraft's box-UV unwrap for 64x64 arm regions.
function buildArmGeometry(sideLeft, slim, overlay) {
	const geo = new THREE.BufferGeometry();
	let x0, x1;
	if (sideLeft) { x0 = -1; x1 = slim ? 2 : 3; }
	else { x0 = slim ? -2 : -3; x1 = 1; }
	const y0 = -2, y1 = 10, z0 = -2, z1 = 2;
	const grow = overlay ? 0.25 : 0;
	const bx0 = x0 - grow, bx1 = x1 + grow, by0 = y0 - grow, by1 = y1 + grow, bz0 = z0 - grow, bz1 = z1 + grow;
	const u = overlay ? (sideLeft ? 48 : 40) : (sideLeft ? 32 : 40);
	const v = overlay ? (sideLeft ? 48 : 32) : (sideLeft ? 48 : 16);
	const w = slim ? 3 : 4, h = 12, d = 4;
	const pos = [], uv = [], norm = [], idx = [];
	const pushVert = (x, y, z, px, py, nx, ny, nz) => {
		pos.push(x, y, z);
		uv.push(px / 64, 1 - py / 64);
		norm.push(nx, ny, nz);
	};
	const quad = (nx, ny, nz, verts) => {
		const base = pos.length / 3;
		for (const it of verts) pushVert(it[0], it[1], it[2], it[3], it[4], nx, ny, nz);
		idx.push(base, base + 1, base + 2, base, base + 2, base + 3);
	};
	// side faces: v texture top row = shoulder (y0), bottom row = hand end (y1)
	quad(1, 0, 0, [
		[bx1, by0, bz1, u, v + d], [bx1, by0, bz0, u + d, v + d],
		[bx1, by1, bz0, u + d, v + d + h], [bx1, by1, bz1, u, v + d + h],
	]);
	quad(-1, 0, 0, [
		[bx0, by0, bz0, u + d + w, v + d], [bx0, by0, bz1, u + d + w + d, v + d],
		[bx0, by1, bz1, u + d + w + d, v + d + h], [bx0, by1, bz0, u + d + w, v + d + h],
	]);
	quad(0, 0, 1, [
		[bx0, by0, bz1, u + d, v + d], [bx1, by0, bz1, u + d + w, v + d],
		[bx1, by1, bz1, u + d + w, v + d + h], [bx0, by1, bz1, u + d, v + d + h],
	]);
	quad(0, 0, -1, [
		[bx1, by0, bz0, u + d + w + d, v + d], [bx0, by0, bz0, u + d + w + d + w, v + d],
		[bx0, by1, bz0, u + d + w + d + w, v + d + h], [bx1, by1, bz0, u + d + w + d, v + d + h],
	]);
	quad(0, 1, 0, [
		[bx0, by1, bz1, u + d, v], [bx1, by1, bz1, u + d + w, v],
		[bx1, by1, bz0, u + d + w, v + d], [bx0, by1, bz0, u + d, v + d],
	]);
	quad(0, -1, 0, [
		[bx0, by0, bz0, u + d + w, v], [bx1, by0, bz0, u + d + w + w, v],
		[bx1, by0, bz1, u + d + w + w, v + d], [bx0, by0, bz1, u + d + w, v + d],
	]);
	geo.setAttribute('position', new THREE.Float32BufferAttribute(pos, 3));
	geo.setAttribute('uv', new THREE.Float32BufferAttribute(uv, 2));
	geo.setAttribute('normal', new THREE.Float32BufferAttribute(norm, 3));
	geo.setIndex(idx);
	return geo;
}

function makeArmMaterial(overlay) {
	return new THREE.MeshLambertMaterial({
		map: ov.skinTex,
		side: THREE.DoubleSide,
		transparent: !!overlay,
		alphaTest: overlay ? 0.05 : 0,
	});
}

function ensureOverlayRoot() {
	if (typeof THREE === 'undefined' || typeof Canvas === 'undefined' || !Canvas.scene) return null;
	if (ov.root) {
		if (ov.root.parent !== Canvas.scene) Canvas.scene.add(ov.root);
		return ov.root;
	}
	const root = new THREE.Group();
	root.name = 'efb_hand_overlay';
	root.matrixAutoUpdate = false;
	root.matrix.identity();
	root.visible = false;
	Canvas.scene.add(root);
	ov.root = root;
	if (!ov.skinTex) installDefaultSkin();
	return root;
}

function ensureArmObjects(slim) {
	const root = ensureOverlayRoot();
	if (!root) return null;
	if (!ov.skinTex) installDefaultSkin();
	if (!ov.op) {
		for (const key of ['op', 'sup']) {
			const group = new THREE.Group();
			group.name = 'efb_arm_' + key;
			group.matrixAutoUpdate = false;
			group.matrix.identity();
			const base = new THREE.Mesh(new THREE.BufferGeometry(), makeArmMaterial(false));
			const sleeveMesh = new THREE.Mesh(new THREE.BufferGeometry(), makeArmMaterial(true));
			for (const m of [base, sleeveMesh]) {
				m.name = 'efb_arm_' + key + (m === sleeveMesh ? '_sleeve' : '_base');
				m.frustumCulled = false;
				m.matrixAutoUpdate = false;
				group.add(m);
			}
			root.add(group);
			ov[key] = { group, base, sleeveMesh };
		}
	}
	if (ov.builtSlim !== slim) {
		const defs = [['op', false, false], ['op', false, true], ['sup', true, false], ['sup', true, true]];
		for (const [key, sideLeft, overlay] of defs) {
			const mesh = overlay ? ov[key].sleeveMesh : ov[key].base;
			if (mesh.geometry) mesh.geometry.dispose();
			mesh.geometry = buildArmGeometry(sideLeft, slim, overlay);
		}
		ov.builtSlim = slim;
	}
	return root;
}

// Java arm() transforms: Rz(operating ? 90 : -90) * [mirror] * S(.75, 1.2, .75) * T(offset, -10/16, 0) * S(1/16)
// Rendered in the right-handed view: operating = right arm, supporting = left arm.
function computeBakedArm(sideLeft, slim) {
	const operating = !sideLeft;
	const m = new Mat4().rotateZ((operating ? 90 : -90) * DEG);
	m.scale(.75, 1.2, .75);
	m.translate((sideLeft ? -1 : 1) * (slim ? .5 : 1) / 16, -10 / 16, 0);
	m.scale(1 / 16, 1 / 16, 1 / 16);
	return m;
}

// MedicalHands.render's shared camera-space offset: the whole hand view dips and
// rolls while not "working". down = 1 - lift(t), surgery uses its own lift window.
function cameraDown(familyKey, t) {
	const lifted = familyKey === 'surgery'
		? ease(t, 0, .07) * (1 - ease(t, .93, 1))
		: ease(t, 0, .125) * (1 - ease(t, .9, 1));
	return 1 - lifted;
}

function applyArmPose(key, pose, visible, sleeve, slim, itemMatrix) {
	const arm = ov[key];
	if (!arm) return;
	arm.group.visible = !!visible;
	if (!visible) return;
	const baked = computeBakedArm(key === 'sup', slim);
	const local = Mat4.compose(pose.p, normalizeQuat(pose.q), [pose.s, pose.s, pose.s]);
	const m = itemMatrix ? new Mat4(itemMatrix).multiply(local).multiply(baked) : local.multiply(baked);
	const arr = Array.from(m.e);
	arm.sleeveMesh.visible = !!sleeve;
	for (const mesh of [arm.base, arm.sleeveMesh]) {
		mesh.matrix.fromArray(arr);
		mesh.matrixWorldNeedsUpdate = true;
	}
}

// --- Camera-space preview: a live clone of Project.model_3d moves with motion.item ---

function collectNodeSignature(node, out) {
	out.push(node.uuid || '', node.type || '', node.children.length);
	for (const c of node.children) collectNodeSignature(c, out);
}
function modelSignature(base) {
	const out = [];
	collectNodeSignature(base, out);
	return out.join('|');
}

function ensureModelClone(base) {
	const sig = modelSignature(base);
	if (ov.cloneRoot && ov.cloneSrc === base && ov.cloneSig === sig) return ov.cloneRoot;
	if (ov.cloneRoot && ov.cloneRoot.parent) ov.cloneRoot.parent.remove(ov.cloneRoot);
	const clone = base.clone(true);
	clone.name = 'efb_item_clone';
	clone.matrixAutoUpdate = false;
	clone.visible = true;
	const pairs = [];
	const walk = (a, b) => {
		pairs.push([a, b]);
		const n = Math.min(a.children.length, b.children.length);
		for (let i = 0; i < n; i++) walk(a.children[i], b.children[i]);
	};
	walk(base, clone);
	ov.cloneRoot = clone;
	ov.clonePairs = pairs;
	ov.cloneSrc = base;
	ov.cloneSig = sig;
	if (ov.root) ov.root.add(clone);
	return clone;
}

function syncModelClone() {
	const pairs = ov.clonePairs;
	if (!pairs || !ov.cloneRoot) return;
	for (let i = 1; i < pairs.length; i++) {
		const a = pairs[i][0], b = pairs[i][1];
		a.updateMatrix();
		b.matrixAutoUpdate = false;
		b.matrix.copy(a.matrix);
		b.matrixWorldNeedsUpdate = true;
		if (b.visible !== a.visible) b.visible = a.visible;
		if (a.isMesh && b.isMesh) {
			if (b.geometry !== a.geometry) b.geometry = a.geometry;
			if (b.material !== a.material) b.material = a.material;
		}
	}
}

function saveOverlayCamera() {
	if (ov.cameraSaved || typeof main_preview === 'undefined' || !main_preview) return;
	const mp = main_preview;
	ov.cameraSaved = {
		pos: mp.camera.position.clone(),
		up: mp.camera.up.clone(),
		target: mp.controls.target.clone(),
		fov: mp.camera.fov,
		near: mp.camera.near,
		grid: typeof three_grid !== 'undefined' && three_grid ? three_grid.visible : null,
	};
}

// Snap the orbit camera for the active preview view:
// - camera: sit at the Java first-person eye (origin) looking down -Z with game FOV.
// - local: view the item from the side opposite the Java eye, so the item stays
//   in front of the hands and every grip can be inspected without orbiting.
function snapOverlayCamera(view, motion) {
	if (typeof main_preview === 'undefined' || !main_preview) return;
	saveOverlayCamera();
	const mp = main_preview;
	if (view === 'camera') {
		mp.camera.position.set(0, 0, 0);
		mp.camera.up.set(0, 1, 0);
		mp.controls.target.set(0, 0, CAM_TARGET_Z);
		mp.camera.fov = CAM_FOV;
		if (mp.camera.near > 0.05) mp.camera.near = 0.05;
		if (typeof three_grid !== 'undefined' && three_grid) three_grid.visible = false;
	} else {
		const C = new Vec3(0, 10, 0);
		let E = new Vec3(0, 10, 20);
		try { if (motion && motion.item) E = motion.item.clone().invert().transformPoint(0, 0, 0); } catch (err) {}
		let dx = E.x - C.x, dy = E.y - C.y, dz = E.z - C.z;
		let len = Math.hypot(dx, dy, dz);
		if (len < 1e-3) { dx = 0; dy = 0; dz = -1; len = 1; }
		dx /= len; dy /= len; dz /= len;
		const dist = clampNum(len * 1.65 + 40, 70, 150);
		mp.camera.position.set(C.x - dx * dist, C.y - dy * dist, C.z - dz * dist);
		mp.camera.up.set(0, 1, 0);
		mp.controls.target.set(C.x, C.y, C.z);
		mp.camera.fov = 45;
		if (mp.camera.near > 0.1) mp.camera.near = 0.1;
		if (typeof three_grid !== 'undefined' && three_grid) three_grid.visible = true;
	}
	mp.camera.updateProjectionMatrix();
	mp.controls.update();
}

function restoreOverlayCamera() {
	if (!ov.cameraSaved) return;
	const s = ov.cameraSaved;
	const mp = typeof main_preview !== 'undefined' ? main_preview : null;
	if (mp) {
		mp.camera.position.copy(s.pos);
		mp.camera.up.copy(s.up);
		mp.controls.target.copy(s.target);
		mp.camera.fov = s.fov;
		mp.camera.near = s.near;
		mp.camera.updateProjectionMatrix();
		mp.controls.update();
	}
	if (typeof three_grid !== 'undefined' && three_grid && s.grid !== null) three_grid.visible = s.grid;
	ov.cameraSaved = null;
}

function setOriginalModelVisible(visible) {
	if (typeof Project !== 'undefined' && Project && Project.model_3d) Project.model_3d.visible = !!visible;
}

function deactivateOverlayView() {
	if (ov.root) ov.root.visible = false;
	if (ov.cloneRoot) ov.cloneRoot.visible = false;
	const wasActive = ov.active;
	const hadCamera = !!ov.cameraSaved;
	restoreOverlayCamera();
	if (wasActive || hadCamera) setOriginalModelVisible(true);
	ov.active = false;
	ov.activeView = null;
}

function realignFirstPersonCamera() {
	const ctx = getContext();
	if (!ctx) return;
	const view = ctx.data.view === 'local' ? 'local' : 'camera';
	try {
		const motion = createMotion(ctx, clampNum(getClock().t, 0, 1));
		snapOverlayCamera(view, motion);
	} catch (err) { console.warn('[EFB] realign camera failed', err); }
}

function updateOverlay() {
	if (typeof Canvas === 'undefined' || !Canvas || !Canvas.scene || typeof THREE === 'undefined') return;
	const ctx = getContext();
	const data = ctx && ctx.data;
	const inAnimate = typeof Modes !== 'undefined' && Modes.selected && Modes.selected.id === 'animate';
	const enabled = !!(ctx && data && data.showHands && inAnimate);
	if (!enabled) {
		deactivateOverlayView();
		return;
	}
	const root = ensureArmObjects(!!data.slim);
	if (!root) return;
	const clock = getClock();
	const t = clampNum(clock.t, 0, 1);
	const slim = !!data.slim, sleeve = !!data.sleeve;
	const view = data.view === 'local' ? 'local' : 'camera';
	const motion = createMotion(ctx, t);
	const invItem = motion.item.clone().invert();
	const toLocal = (arm) => {
		const d = invItem.clone().multiply(arm).decompose();
		return { p: d.pos, q: d.quat, s: (d.scale[0] + d.scale[1] + d.scale[2]) / 3 };
	};
	let pose = { op: toLocal(motion.operating), sup: toLocal(motion.supporting) };
	if (data.mode === 'custom' && data.keys.length) {
		const custom = evalPoseAt(data.keys, t);
		if (custom) pose = custom;
	}
	root.matrixAutoUpdate = false;
	const needSnap = !ov.cameraSaved || ov.activeView !== view;
	if (view === 'camera') {
		if (needSnap) snapOverlayCamera('camera', motion);
		const base = typeof Project !== 'undefined' && Project ? Project.model_3d : null;
		if (base) {
			const clone = ensureModelClone(base);
			base.visible = false;
			if (clone) {
				clone.visible = true;
				clone.matrixAutoUpdate = false;
				clone.matrix.fromArray(Array.from(motion.item.e));
				clone.matrixWorldNeedsUpdate = true;
				syncModelClone();
			}
		}
		const down = cameraDown(motion.motionSource.familyKey, t);
		const drop = down * CAM_DROP_SCALE;
		const r0 = new Mat4().setTranslation(.09 * drop, -.81 * drop, .05 * drop).rotateZ(-12 * down * DEG);
		const rootM = new Mat4().scale(CAM_SCALE, CAM_SCALE, CAM_SCALE).multiply(r0);
		root.matrix.fromArray(Array.from(rootM.e));
		root.matrixWorldNeedsUpdate = true;
		applyArmPose('op', pose.op, data.showOperating, sleeve, slim, motion.item);
		applyArmPose('sup', pose.sup, data.showSupporting, sleeve, slim, motion.item);
		ov.active = true;
		ov.activeView = 'camera';
	} else {
		if (needSnap) {
			snapOverlayCamera('local', motion);
			setOriginalModelVisible(true);
		}
		if (ov.cloneRoot) ov.cloneRoot.visible = false;
		root.matrix.identity();
		root.matrixWorldNeedsUpdate = true;
		applyArmPose('op', pose.op, data.showOperating, sleeve, slim, null);
		applyArmPose('sup', pose.sup, data.showSupporting, sleeve, slim, null);
		ov.active = true;
		ov.activeView = 'local';
	}
	root.visible = true;
}

function disposeOverlay() {
	try { deactivateOverlayView(); } catch (err) {}
	if (ov.root && ov.root.parent) ov.root.parent.remove(ov.root);
	for (const key of ['op', 'sup']) {
		const arm = ov[key];
		if (!arm) continue;
		for (const mesh of [arm.base, arm.sleeveMesh]) {
			if (!mesh) continue;
			try { if (mesh.geometry) mesh.geometry.dispose(); } catch (err) {}
			try { if (mesh.material) mesh.material.dispose(); } catch (err) {}
		}
	}
	if (ov.skinTex) { try { ov.skinTex.dispose(); } catch (err) {} }
	ov.root = null; ov.op = null; ov.sup = null; ov.skinTex = null;
	ov.skinName = '内置默认皮肤'; ov.skinCustom = false; ov.builtSlim = null;
	ov.cloneRoot = null; ov.clonePairs = null; ov.cloneSrc = null; ov.cloneSig = '';
	ov.cameraSaved = null; ov.cameraSnapped = false;
	ov.active = false; ov.activeView = null;
}

// ---------------------------------------------------------------------------
// Hand preview actions
// ---------------------------------------------------------------------------

function ensureAnimateTarget() {
	const anim = getActiveAnim();
	if (!anim) return null;
	try {
		if (typeof Modes !== 'undefined' && Modes.selected && Modes.selected.id !== 'animate' && Modes.options && Modes.options.animate && Modes.options.animate.select) {
			Modes.options.animate.select();
		}
	} catch (err) { console.warn('[EFB] switch to animate mode failed', err); }
	if (Animation.selected !== anim && anim.select) {
		try { anim.select(); } catch (err) { console.warn('[EFB] select animation failed', err); }
	}
	return anim;
}

function seekToNormalized(t) {
	const anim = ensureAnimateTarget();
	if (!anim) return;
	const len = Number(anim.length) > 0 ? Number(anim.length) : 2;
	const time = clampNum(t, 0, 1) * len;
	try {
		if (typeof Timeline !== 'undefined') {
			Timeline.setTime(time);
			if (!Timeline.playing && typeof Animator !== 'undefined' && Animator.preview) Animator.preview();
		}
	} catch (err) { console.warn('[EFB] seek failed', err); }
	updateOverlay();
}

function togglePlayback() {
	try {
		if (Timeline.playing) { Timeline.pause(); return; }
		const anim = ensureAnimateTarget();
		if (!anim) { notify('没有可播放的动画'); return; }
		const len = Number(anim.length) > 0 ? Number(anim.length) : 2;
		if ((Number(Timeline.time) || 0) >= len - 0.005) Timeline.setTime(0);
		Timeline.start();
	} catch (err) { console.warn('[EFB] toggle playback failed', err); }
}

function jumpMarker(dir) {
	const clock = getClock();
	const list = clock.markers || [];
	if (!list.length) return;
	const time = clock.time;
	const eps = 0.015;
	let target = null;
	if (dir > 0) target = list.find(m => m.t * clock.len > time + eps) || list[0];
	else {
		const before = list.filter(m => m.t * clock.len < time - eps);
		target = before.length ? before[before.length - 1] : list[list.length - 1];
	}
	if (target) seekToNormalized(target.t);
}

function setHandFlag(name, value) {
	const ctx = getContext();
	if (!ctx) return;
	ctx.data[name] = !!value;
	markDirty();
	updateOverlay();
}

function setVariant(variantId) {
	const ctx = getContext();
	if (!ctx) return;
	const fam = ctx.motion && ctx.motion.familyKey ? FAMILIES[ctx.motion.familyKey] : null;
	if (!fam) return;
	ctx.data.variant = fam.variants.some(v => v.id === variantId) ? variantId : fam.variants[0].id;
	markDirty();
	updateOverlay();
}

// Unknown model names only: pick which Java motion family the preview borrows,
// or clear it to use the generic fallback hold. Known models always use their
// own family.
function setMotionFamily(key) {
	const ctx = getContext();
	if (!ctx || ctx.familyKey) return;
	const k = key && FAMILIES[key] ? key : '';
	ctx.data.motionFamily = k;
	ctx.data.variant = k ? FAMILIES[k].variants[0].id : '';
	markDirty();
	updateOverlay();
}

function setMode(mode) {
	const ctx = getContext();
	if (!ctx) return;
	ctx.data.mode = mode === 'custom' ? 'custom' : 'auto';
	if (ctx.data.mode === 'custom' && !ctx.data.keys.length) {
		notify('还没有自定义关键帧：先烘焙或取键；预览暂时沿用 Java 程序动作');
	}
	if (ctx.data.mode === 'auto') ui.selectedKeyT = null;
	markDirty();
	updateOverlay();
}

function applyViewMode(view) {
	const ctx = getContext();
	if (!ctx) return;
	ctx.data.view = view === 'local' ? 'local' : 'camera';
	markDirty();
	try { updateOverlay(); } catch (err) { console.warn('[EFB] update overlay failed', err); }
}

function enterAnimateModeForPreview() {
	ensureAnimateTarget();
	try { updateOverlay(); } catch (err) { console.warn('[EFB] update overlay failed', err); }
}

function realignViewCamera() {
	realignFirstPersonCamera();
}

function setManualRoot(path) {
	const ctx = getContext();
	if (!ctx) return;
	ctx.data.root = String(path || '').trim();
	markDirty();
}

function setManualModelId(v) {
	const ctx = getContext();
	if (!ctx) return;
	ctx.data.modelId = String(v || '').trim();
	markDirty();
	updateOverlay();
}

function setManualJavaActionId(v) {
	const ctx = getContext();
	if (!ctx) return;
	ctx.data.javaActionId = String(v || '').trim();
	markDirty();
}

function setManualExportPath(field, v) {
	const ctx = getContext();
	if (!ctx) return;
	if (field !== 'geoPath' && field !== 'animPath') return;
	ctx.data[field] = String(v || '').trim();
	markDirty();
}

// One-click link for new/unknown models: write the current project name into
// the link, keep an already borrowed family or fall back to the generic hold.
function createModelLink() {
	const ctx = getContext();
	if (!ctx) return;
	const name = modelName();
	if (!name) {
		notify('当前工程没有名字：请先另存为 models/medical/<模型名>.bbmodel，或在上方填写模型 ID', 4200);
		return;
	}
	if (name === 'geckolib entity') {
		notify('当前工程还是默认名 geckolib entity：请先另存为 models/medical/<模型名>.bbmodel，或在上方填写模型 ID', 4200);
		return;
	}
	ctx.data.modelId = name;
	const borrow = ctx.data.motionFamily;
	if (borrow && FAMILIES[borrow]) {
		const fam = FAMILIES[borrow];
		if (!fam.variants.some(v => v.id === ctx.data.variant)) ctx.data.variant = fam.variants[0].id;
		notify(`已创建关联：${name} → 预览借用「${fam.label}」`);
	} else {
		ctx.data.motionFamily = '';
		ctx.data.variant = '';
		notify(`已创建关联：${name} → 通用回退动作`);
	}
	markDirty();
	updateOverlay();
}

// Turn the current procedural motion into editable custom keys in one step.
function promoteToCustomKeys(interval) {
	const ctx = getContext();
	if (!ctx) return;
	if (ctx.data.keys.length) {
		ctx.data.mode = 'custom';
		markDirty();
		updateOverlay();
		notify('已切到自定义关键帧模式');
		return;
	}
	bakeHandKeys(interval);
	notify('已转为自定义关键帧（烘焙当前程序动作）');
}

function selectHandKey(t, seek = true) {
	const ctx = getContext();
	if (!ctx) return;
	const key = ctx.data.keys.find(k => Math.abs(k.t - t) < 1e-4);
	if (!key) { ui.selectedKeyT = null; return; }
	ui.selectedKeyT = key.t;
	if (seek) seekToNormalized(key.t);
	else updateOverlay();
}

function getSelectedKey(ctx) {
	if (!ctx || ui.selectedKeyT == null) return null;
	return ctx.data.keys.find(k => Math.abs(k.t - ui.selectedKeyT) < 1e-4) || null;
}

function makeProceduralKey(ctx, t) {
	const tt = clampNum(t, 0, 1);
	const motion = createMotion(ctx, tt);
	const inv = motion.item.clone().invert();
	const convert = (arm) => {
		const d = inv.clone().multiply(arm).decompose();
		const q = normalizeQuat(d.quat);
		return {
			p: d.pos.map(v => round(v, 4)),
			q: q.map(v => round(v, 6)),
			s: round((d.scale[0] + d.scale[1] + d.scale[2]) / 3, 4),
		};
	};
	return { t: round(tt, 4), op: convert(motion.operating), sup: convert(motion.supporting) };
}

function captureProceduralKey() {
	const ctx = getContext();
	if (!ctx) return;
	const t = getClock().t;
	const key = makeProceduralKey(ctx, t);
	const keys = ctx.data.keys;
	const i = keys.findIndex(k => Math.abs(k.t - key.t) <= 0.003);
	if (i >= 0) keys[i] = key; else keys.push(key);
	keys.sort((a, b) => a.t - b.t);
	ctx.data.mode = 'custom';
	ui.selectedKeyT = key.t;
	markDirty();
	updateOverlay();
}

function bakeHandKeys(interval) {
	const ctx = getContext();
	if (!ctx) return;
	const step = clampNum(Number(interval) || 0.05, 0.01, 1);
	const n = Math.max(1, Math.round(1 / step));
	const keys = [];
	for (let i = 0; i <= n; i++) keys.push(makeProceduralKey(ctx, i / n));
	ctx.data.keys = keys;
	ctx.data.mode = 'custom';
	ui.selectedKeyT = null;
	markDirty();
	updateOverlay();
}

function clearHandKeys() {
	const ctx = getContext();
	if (!ctx) return;
	ctx.data.keys = [];
	ctx.data.mode = 'auto';
	ui.selectedKeyT = null;
	markDirty();
	updateOverlay();
}

function deleteSelectedKey() {
	const ctx = getContext();
	if (!ctx) return;
	const key = getSelectedKey(ctx);
	if (!key) return;
	ctx.data.keys = ctx.data.keys.filter(k => k !== key);
	ui.selectedKeyT = null;
	markDirty();
	updateOverlay();
}

function retimeSelectedKey() {
	const ctx = getContext();
	if (!ctx) return;
	const key = getSelectedKey(ctx);
	if (!key) return;
	const t = round(getClock().t, 4);
	ctx.data.keys = ctx.data.keys.filter(k => k === key || Math.abs(k.t - t) > 0.003);
	key.t = t;
	ctx.data.keys.sort((a, b) => a.t - b.t);
	ui.selectedKeyT = t;
	markDirty();
	updateOverlay();
}

function editSelectedPos(armKey, axis, raw) {
	const ctx = getContext();
	if (!ctx) return;
	const key = getSelectedKey(ctx);
	if (!key) return;
	const v = Number(raw);
	if (!Number.isFinite(v)) return;
	key[armKey].p[axis] = round(v, 4);
	markDirty();
	updateOverlay();
}

function editSelectedEuler(armKey, axis, raw) {
	const ctx = getContext();
	if (!ctx) return;
	const key = getSelectedKey(ctx);
	if (!key) return;
	const v = Number(raw);
	if (!Number.isFinite(v)) return;
	const e = eulerFromQuatFull(key[armKey].q);
	e[axis] = v;
	key[armKey].q = normalizeQuat(quatFromEuler(e)).map(x => round(x, 6));
	markDirty();
	updateOverlay();
}

// ---------------------------------------------------------------------------
// In-preview hand dragging
// ---------------------------------------------------------------------------

function emptyHandDragState() {
	return {
		active: false,
		pointerId: null,
		arm: null,
		key: null,
		mode: 'translate',
		startX: 0,
		startY: 0,
		startP: null,
		startQ: null,
		worldFromLocal: null,
		localFromWorld: null,
		localRot: null,
		localRotInv: null,
		right: null,
		up: null,
		back: null,
		wpp: 0,
		controls: null,
		controlsWasEnabled: null,
		cursorOwned: false,
		cursorSaved: '',
	};
}

function getPreviewCanvas() {
	if (typeof main_preview === 'undefined' || !main_preview) return null;
	return main_preview.canvas || null;
}

function getHandDragContext() {
	if (typeof Modes === 'undefined' || !Modes || !Modes.selected || Modes.selected.id !== 'animate') return null;
	const ctx = getContext();
	if (!ctx || ctx.data.mode !== 'custom' || !ctx.data.showHands) return null;
	const key = getSelectedKey(ctx);
	if (!key) return null;
	if (!ov.root || !ov.root.visible || !ov.op || !ov.sup) return null;
	return { ctx, key };
}

function setCanvasDragCursor(cursor) {
	const canvas = getPreviewCanvas();
	if (!canvas) return;
	const drag = ov.drag;
	if (cursor) {
		if (!drag.cursorOwned) {
			drag.cursorSaved = canvas.style.cursor || '';
			drag.cursorOwned = true;
		}
		if (canvas.style.cursor !== cursor) canvas.style.cursor = cursor;
		return;
	}
	if (!drag.cursorOwned) return;
	if (canvas.style.cursor === 'grab' || canvas.style.cursor === 'grabbing') canvas.style.cursor = drag.cursorSaved || '';
	drag.cursorOwned = false;
	drag.cursorSaved = '';
}

function pickDraggableHand(event) {
	const valid = getHandDragContext();
	if (!valid) return null;
	if (typeof Canvas === 'undefined' || !Canvas || !Canvas.scene || typeof THREE === 'undefined') return null;
	if (typeof main_preview === 'undefined' || !main_preview || !main_preview.canvas || !main_preview.camera) return null;
	const canvas = main_preview.canvas;
	const rect = canvas.getBoundingClientRect();
	if (!(rect.width > 0) || !(rect.height > 0)) return null;
	const data = valid.ctx.data;
	const meshes = [];
	for (const armKey of ['op', 'sup']) {
		const allowed = armKey === 'op' ? data.showOperating : data.showSupporting;
		const arm = ov[armKey];
		if (!allowed || !arm || !arm.group || !arm.group.visible) continue;
		for (const mesh of [arm.base, arm.sleeveMesh]) {
			if (mesh && mesh.visible && mesh.parent === arm.group) meshes.push(mesh);
		}
	}
	if (!meshes.length) return null;
	try {
		Canvas.scene.updateMatrixWorld(true);
		main_preview.camera.updateMatrixWorld(true);
		const ndcX = ((event.clientX - rect.left) / rect.width) * 2 - 1;
		const ndcY = -((event.clientY - rect.top) / rect.height) * 2 + 1;
		const raycaster = new THREE.Raycaster();
		raycaster.setFromCamera(new THREE.Vector2(ndcX, ndcY), main_preview.camera);
		const hit = raycaster.intersectObjects(meshes, false)[0];
		if (!hit || !hit.object || !hit.object.parent) return null;
		let arm = null;
		if (hit.object.parent === ov.op.group) arm = 'op';
		else if (hit.object.parent === ov.sup.group) arm = 'sup';
		if (!arm) return null;
		return {
			arm,
			ctx: valid.ctx,
			key: valid.key,
			object: hit.object,
			point: hit.point ? hit.point.clone() : null,
		};
	} catch (err) {
		console.warn('[EFB] hand pick failed', err);
		return null;
	}
}

function beginHandDrag(event, hit) {
	if (typeof main_preview === 'undefined' || !main_preview || !main_preview.canvas || !main_preview.camera) return false;
	const canvas = main_preview.canvas;
	const camera = main_preview.camera;
	const controls = main_preview.controls || null;
	const key = hit.key;
	const arm = hit.arm;
	try {
		if (typeof Timeline !== 'undefined' && Timeline && Timeline.playing && typeof Timeline.pause === 'function') Timeline.pause();
		const clock = getClock();
		if (Math.abs((Number(clock.t) || 0) - key.t) > 0.003) seekToNormalized(key.t);
		const t = clampNum(Number(getClock().t) || 0, 0, 1);
		const ctx = getContext() || hit.ctx;
		const motion = createMotion(ctx, t);
		const view = ctx.data.view === 'local' ? 'local' : 'camera';
		const rootM = new THREE.Matrix4().copy(ov.root.matrix);
		const itemM = view === 'camera'
			? new THREE.Matrix4().fromArray(Array.from(motion.item.e))
			: new THREE.Matrix4();
		const worldFromLocal = rootM.clone().multiply(itemM);
		const localFromWorld = worldFromLocal.clone().invert();
		const localRot = new THREE.Quaternion().setFromRotationMatrix(
			new THREE.Matrix4().extractRotation(worldFromLocal),
		);
		const localRotInv = localRot.clone().invert();
		camera.updateMatrixWorld(true);
		const right = new THREE.Vector3().setFromMatrixColumn(camera.matrixWorld, 0).normalize();
		const up = new THREE.Vector3().setFromMatrixColumn(camera.matrixWorld, 1).normalize();
		const back = new THREE.Vector3().setFromMatrixColumn(camera.matrixWorld, 2).normalize();
		const rect = canvas.getBoundingClientRect();
		if (!(rect.height > 0)) return false;
		const startP = key[arm].p.slice();
		const fallbackWorldPos = () => new THREE.Vector3(startP[0], startP[1], startP[2]).applyMatrix4(worldFromLocal);
		const worldPos = hit.point && typeof hit.point.clone === 'function'
			? hit.point.clone()
			: (hit.point || fallbackWorldPos());
		let wpp = 0;
		if (camera.isPerspectiveCamera) {
			const forward = back.clone().negate();
			const camPos = new THREE.Vector3().setFromMatrixPosition(camera.matrixWorld);
			const depth = Math.abs(worldPos.clone().sub(camPos).dot(forward));
			wpp = 2 * Math.tan((Number(camera.fov) || 45) * DEG / 2) * depth / rect.height;
		} else if (camera.isOrthographicCamera) {
			const zoom = Number(camera.zoom) || 1;
			wpp = ((Number(camera.top) - Number(camera.bottom)) / zoom) / rect.height;
		}
		if (!Number.isFinite(wpp) || wpp <= 0) return false;
		const previous = ov.drag || {};
		const next = emptyHandDragState();
		next.active = true;
		next.pointerId = event.pointerId;
		next.arm = arm;
		next.key = key;
		next.mode = ui.dragMode === 'rotate' ? 'rotate' : 'translate';
		next.startX = event.clientX;
		next.startY = event.clientY;
		next.startP = startP;
		next.startQ = key[arm].q.slice();
		next.worldFromLocal = worldFromLocal;
		next.localFromWorld = localFromWorld;
		next.localRot = localRot;
		next.localRotInv = localRotInv;
		next.right = right;
		next.up = up;
		next.back = back;
		next.wpp = wpp;
		next.controls = controls;
		next.controlsWasEnabled = controls ? controls.enabled : null;
		next.cursorOwned = !!previous.cursorOwned;
		next.cursorSaved = previous.cursorSaved || '';
		ov.drag = next;
		if (controls) controls.enabled = false;
		setCanvasDragCursor('grabbing');
		return true;
	} catch (err) {
		console.warn('[EFB] begin hand drag failed', err);
		return false;
	}
}

function transformDirectionByMatrix4(matrix, vector, target) {
	const e = matrix.elements;
	const x = vector.x, y = vector.y, z = vector.z;
	target.set(
		e[0] * x + e[4] * y + e[8] * z,
		e[1] * x + e[5] * y + e[9] * z,
		e[2] * x + e[6] * y + e[10] * z,
	);
	return target;
}

function updateHandDrag(event) {
	const drag = ov.drag;
	if (!drag || !drag.active || event.pointerId !== drag.pointerId) return false;
	const key = drag.key;
	const arm = drag.arm;
	if (!key || !arm || !key[arm]) return false;
	const dx = event.clientX - drag.startX;
	const dy = event.clientY - drag.startY;
	if (drag.mode === 'translate') {
		const slow = event.shiftKey ? 0.2 : 1;
		const worldDelta = new THREE.Vector3().copy(drag.right).multiplyScalar(dx * drag.wpp * slow);
		worldDelta.addScaledVector(drag.up, -dy * drag.wpp * slow);
		const localDelta = transformDirectionByMatrix4(drag.localFromWorld, worldDelta, new THREE.Vector3());
		key[arm].p = [
			round(drag.startP[0] + localDelta.x, 4),
			round(drag.startP[1] + localDelta.y, 4),
			round(drag.startP[2] + localDelta.z, 4),
		];
	} else {
		const qDelta = new THREE.Quaternion();
		if (event.shiftKey) {
			qDelta.setFromAxisAngle(drag.back, -dx * 0.008);
		} else {
			const qPitch = new THREE.Quaternion().setFromAxisAngle(drag.right, dy * 0.008);
			const qYaw = new THREE.Quaternion().setFromAxisAngle(drag.up, -dx * 0.008);
			qDelta.copy(qPitch).multiply(qYaw);
		}
		const qLocalDelta = new THREE.Quaternion()
			.copy(drag.localRotInv)
			.multiply(qDelta)
			.multiply(drag.localRot);
		const startQ = new THREE.Quaternion(drag.startQ[0], drag.startQ[1], drag.startQ[2], drag.startQ[3]);
		const nextQ = qLocalDelta.multiply(startQ).normalize();
		key[arm].q = [nextQ.x, nextQ.y, nextQ.z, nextQ.w].map(v => round(v, 6));
	}
	updateOverlay();
	return true;
}

function finishHandDrag(mark = true, refresh = true) {
	const drag = ov.drag;
	if (!drag || !drag.active) {
		setCanvasDragCursor(null);
		return;
	}
	drag.active = false;
	if (drag.controls) drag.controls.enabled = drag.controlsWasEnabled;
	setCanvasDragCursor(null);
	ov.drag = emptyHandDragState();
	if (mark) markDirty();
	if (refresh) {
		try { updateOverlay(); } catch (err) { console.warn('[EFB] refresh after hand drag failed', err); }
	}
}

function isPreviewCanvasEvent(event) {
	const canvas = getPreviewCanvas();
	return !!canvas && event.target === canvas;
}

function onHandPointerDown(event) {
	if (ov.drag.active || event.button !== 0 || !isPreviewCanvasEvent(event)) return;
	const hit = pickDraggableHand(event);
	if (!hit) return;
	event.preventDefault();
	event.stopImmediatePropagation();
	if (!beginHandDrag(event, hit)) setCanvasDragCursor(null);
}

function onHandPointerMove(event) {
	const drag = ov.drag;
	if (drag && drag.active) {
		if (event.pointerId !== drag.pointerId) return;
		if (isPreviewCanvasEvent(event)) {
			event.preventDefault();
			event.stopImmediatePropagation();
		}
		try {
			if (!updateHandDrag(event)) finishHandDrag(true, true);
		} catch (err) {
			console.warn('[EFB] hand drag update failed', err);
			finishHandDrag(true, true);
		}
		return;
	}
	if (!isPreviewCanvasEvent(event)) {
		if (ov.drag.cursorOwned) setCanvasDragCursor(null);
		return;
	}
	if (event.pointerType === 'touch' || event.buttons) {
		setCanvasDragCursor(null);
		return;
	}
	setCanvasDragCursor(pickDraggableHand(event) ? 'grab' : null);
}

function onHandMouseMove(event) {
	if (ov.drag.active && isPreviewCanvasEvent(event)) event.stopImmediatePropagation();
}

function onHandPointerUp(event) {
	const drag = ov.drag;
	if (!drag || !drag.active || event.pointerId !== drag.pointerId) return;
	if (isPreviewCanvasEvent(event)) {
		event.preventDefault();
		event.stopImmediatePropagation();
	}
	finishHandDrag(true, true);
}

function onHandWindowBlur() {
	if (ov.drag.active) finishHandDrag(true, true);
	else setCanvasDragCursor(null);
}

let handDragBound = false;

function bindHandDragHandlers() {
	if (handDragBound || typeof window === 'undefined' || !window.addEventListener) return;
	const dragOptions = { capture: true, passive: false };
	window.addEventListener('pointerdown', onHandPointerDown, dragOptions);
	window.addEventListener('pointermove', onHandPointerMove, dragOptions);
	window.addEventListener('mousemove', onHandMouseMove, dragOptions);
	window.addEventListener('pointerup', onHandPointerUp, dragOptions);
	window.addEventListener('pointercancel', onHandPointerUp, dragOptions);
	window.addEventListener('blur', onHandWindowBlur, true);
	handDragBound = true;
}

function unbindHandDragHandlers() {
	if (!handDragBound || typeof window === 'undefined' || !window.removeEventListener) return;
	window.removeEventListener('pointerdown', onHandPointerDown, true);
	window.removeEventListener('pointermove', onHandPointerMove, true);
	window.removeEventListener('mousemove', onHandMouseMove, true);
	window.removeEventListener('pointerup', onHandPointerUp, true);
	window.removeEventListener('pointercancel', onHandPointerUp, true);
	window.removeEventListener('blur', onHandWindowBlur, true);
	handDragBound = false;
}

// ---------------------------------------------------------------------------
// Checks & quick fixes
// ---------------------------------------------------------------------------

function normalizeUseAnimation() {
	const use = findUseAnimation();
	if (!use) { notify('没有名为 use 的动画'); return; }
	if (Math.abs((Number(use.length) || 0) - 2) <= 1e-4 && use.loop === 'once') return;
	try { Undo.initEdit({ animations: [use] }); } catch (err) {}
	use.length = 2;
	use.loop = 'once';
	if (typeof Animation !== 'undefined' && Animation.selected === use) {
		try {
			if (Timeline.vue && Timeline.vue._data) Timeline.vue._data.animation_length = 2;
			if (BarItems.slider_animation_length && BarItems.slider_animation_length.update) BarItems.slider_animation_length.update();
			if (Timeline.updateSize) Timeline.updateSize();
		} catch (err) {}
	}
	try { Undo.finishEdit('EFB: 规范 use 动画'); } catch (err) {}
	updateOverlay();
	notify('已规范 use 动画：2.0s / once');
}

function addMissingRestKeys() {
	const use = findUseAnimation();
	if (!use) return 0;
	const jobs = findMissingRestKeys(use);
	if (!jobs.length) return 0;
	try { Undo.initEdit({ keyframes: [] }); } catch (err) {}
	let added = 0;
	for (const j of jobs) {
		try {
			const kf = j.ba.createKeyframe(null, j.time, j.channel, false, false);
			if (!kf) continue;
			const rest = j.channel === 'scale' ? [1, 1, 1] : [0, 0, 0];
			kf.set('x', rest[0]);
			kf.set('y', rest[1]);
			kf.set('z', rest[2]);
			added++;
		} catch (err) { console.warn('[EFB] add rest key failed', j, err); }
	}
	try { Undo.finishEdit('EFB: 补齐首尾静止键'); } catch (err) {}
	if (added) updateOverlay();
	return added;
}

// ---------------------------------------------------------------------------
// Export / sync to the mod project
// ---------------------------------------------------------------------------

function toCrlf(text) { return String(text).replace(/\r?\n/g, '\r\n'); }
function jsonText(obj, indent) { return toCrlf(JSON.stringify(obj, null, indent)) + '\r\n'; }
function projectText(obj) {
	let body;
	try { body = autoStringify(obj); } catch (err) { body = JSON.stringify(obj, null, '\t'); }
	return toCrlf(body);
}

function normalizeAnimationValue(value) {
	if (Array.isArray(value)) return value.map(normalizeAnimationValue);
	if (value && typeof value === 'object') {
		const keys = Object.keys(value);
		if (keys.length === 1 && keys[0] === 'vector' && Array.isArray(value.vector)) {
			return value.vector.map(normalizeAnimationValue);
		}
		const out = {};
		for (const k of keys) out[k] = normalizeAnimationValue(value[k]);
		return out;
	}
	return value;
}

function compileGeoObject(name) {
	const obj = JSON.parse(Codecs.bedrock.compile({}));
	const geos = obj['minecraft:geometry'] || [];
	for (const g of geos) {
		if (g && g.description) g.description.identifier = 'geometry.' + name;
	}
	return obj;
}

function compileAnimationObject() {
	const compiled = Formats.geckolib_model.animation_codec.compileFile(Animation.all);
	return normalizeAnimationValue(compiled);
}

function compileProjectObject() {
	return JSON.parse(Codecs.project.compile({}));
}

function exportToProject() {
	const ctx = getContext();
	if (!ctx) {
		ui.exportStatus = { ok: false, text: '当前项目不是 GeckoLib Animated Model，无法导出' };
		notify('EFB: 当前项目不支持导出');
		return false;
	}
	const paths = projectPaths(ctx.data);
	const exportChecks = getExportChecks(ctx);
	const warnTexts = exportChecks.filter(c => c.level === 'warn').map(c => c.text);
	if (!paths.root) {
		ui.exportStatus = { ok: false, text: '未找到项目根目录，请先设置项目根目录' };
		notify('EFB: 未找到项目根目录');
		return false;
	}
	let geoText, animText, sourceText;
	let prevTime = null, prevPlaying = false, savedVisibleBox = null;
	try {
		if (typeof Timeline !== 'undefined' && typeof Animation !== 'undefined' && Animation.selected) {
			prevTime = Number(Timeline.time) || 0;
			prevPlaying = !!Timeline.playing;
			if (prevPlaying) Timeline.pause();
			try { if (Array.isArray(Project.visible_box)) savedVisibleBox = Project.visible_box.slice(); } catch (err) {}
			// Blockbench computes visible_bounds from the current world transforms of
			// the cubes. Sample the geo in the rest pose so the result is deterministic
			// and matches what a freshly opened project exports.
			Timeline.setTime(0);
			try { if (typeof Animator !== 'undefined' && Animator.preview) Animator.preview(); } catch (err) {}
		}
		const geoObj = compileGeoObject(paths.name);
		if (prevTime !== null) {
			Timeline.setTime(prevTime);
			try { if (typeof Animator !== 'undefined' && Animator.preview) Animator.preview(); } catch (err) {}
			if (prevPlaying) { try { Timeline.start(); } catch (err) {} }
			prevTime = null;
		}
		if (savedVisibleBox) {
			try { if (typeof Project.visible_box.replace === 'function') Project.visible_box.replace(savedVisibleBox); else Project.visible_box = savedVisibleBox.slice(); } catch (err) {}
			savedVisibleBox = null;
		}
		geoText = jsonText(geoObj, 2);
		animText = jsonText(compileAnimationObject(), 2);
		sourceText = projectText(compileProjectObject());
	} catch (err) {
		console.error('[EFB] compile for export failed', err);
		ui.exportStatus = { ok: false, text: '编译失败：' + ((err && err.message) || err) };
		notify('EFB: 编译失败，详见控制台');
		return false;
	} finally {
		if (prevTime !== null) {
			try {
				Timeline.setTime(prevTime);
				if (typeof Animator !== 'undefined' && Animator.preview) Animator.preview();
				if (prevPlaying) Timeline.start();
			} catch (err) {}
		}
		if (savedVisibleBox) {
			try { if (typeof Project.visible_box.replace === 'function') Project.visible_box.replace(savedVisibleBox); else Project.visible_box = savedVisibleBox.slice(); } catch (err) {}
		}
	}
	const jobs = [['geo', paths.geo, geoText], ['animation', paths.anim, animText], ['source', paths.source, sourceText]];
	const failed = [];
	const labels = { geo: 'geo', animation: 'animation', source: 'bbmodel' };
	for (const [kind, path, text] of jobs) {
		let ok = false;
		try {
			Filesystem.writeFile(path, { content: text }, (p) => { ok = !!p; });
		} catch (err) {
			console.warn('[EFB] write failed: ' + path, err);
		}
		if (!ok) failed.push(labels[kind] || kind);
	}
	if (failed.length) {
		ui.exportStatus = { ok: false, text: '写入失败：' + failed.join('、') + '（确认目录存在且文件未被占用）' };
		notify('EFB: 导出失败：' + failed.join('、'), 3200);
		return false;
	}
	const t = new Date().toLocaleTimeString();
	ui.exportStatus = { ok: true, text: `已同步 ${paths.name}（geo / animation / bbmodel）· ${t}` + (warnTexts.length ? '｜注意：' + warnTexts.join('；') : '') };
	try {
		const current = String(Project.save_path || '').replace(/\\/g, '/').toLowerCase();
		if (current && current === paths.source.toLowerCase()) Project.saved = true;
	} catch (err) {}
	notify('EFB: 已同步到项目资源目录', 2600);
	return true;
}

// ---------------------------------------------------------------------------
// Plugin self-update (version bar at the top of the panel)
// ---------------------------------------------------------------------------

function currentPluginPath() {
	try {
		const all = (typeof Plugins !== 'undefined' && Plugins && Array.isArray(Plugins.all)) ? Plugins.all : [];
		for (const p of all) {
			if (p && p.id === PLUGIN_ID && p.path) return String(p.path);
		}
	} catch (err) {}
	return '';
}

async function checkPluginUpdate() {
	if (ui.update.status === 'checking') return;
	ui.update.status = 'checking';
	ui.update.remoteVersion = '';
	ui.update.content = '';
	ui.update.error = '';
	for (const base of PLUGIN_UPDATE_URLS) {
		try {
			const res = await fetch(base + '?t=' + Date.now(), { cache: 'no-store' });
			if (!res || !res.ok) continue;
			const text = await res.text();
			const remote = parsePluginVersion(text);
			if (!remote) continue;
			if (compareVersions(remote, VERSION) > 0) {
				ui.update.status = 'available';
				ui.update.remoteVersion = remote;
				ui.update.content = text;
				notify(`发现新版本 v${remote}（当前 v${VERSION}），可在面板顶部更新`, 3200);
			} else {
				ui.update.status = 'latest';
				ui.update.remoteVersion = remote;
				notify(`已是最新版 v${VERSION}`);
			}
			return;
		} catch (err) {
			console.warn('[EFB] update check failed: ' + base, err);
		}
	}
	ui.update.status = 'error';
	ui.update.error = '检查更新失败：请检查网络，或按 README 手动更新';
	notify('检查更新失败：请检查网络，或按 README 手动更新', 3200);
}

async function applyPluginUpdate() {
	if (ui.update.status !== 'available' || !ui.update.content) return;
	const path = currentPluginPath();
	if (!path) {
		notify('无法自动更新：未找到已加载的插件文件路径（网页版或未从文件加载），请按 README 手动更新', 3800);
		return;
	}
	const ok = await new Promise((resolve) => {
		let settled = false;
		let timer = 0;
		const finish = (v) => {
			if (settled) return;
			settled = true;
			if (timer) clearTimeout(timer);
			resolve(!!v);
		};
		timer = setTimeout(() => finish(false), 5000);
		try {
			Filesystem.writeFile(path, { content: ui.update.content }, (p) => finish(p));
		} catch (err) {
			console.warn('[EFB] update write failed', err);
			finish(false);
		}
	});
	if (ok) {
		ui.update.status = 'applied';
		notify(`已更新到 v${ui.update.remoteVersion}，请完全退出并重新打开 Blockbench 生效`, 5200);
	} else {
		ui.update.status = 'error';
		ui.update.error = '自动更新写入失败：请按 README 手动更新';
		notify('自动更新写入失败：请按 README 手动更新', 3600);
	}
}

// ---------------------------------------------------------------------------
// Vue panel
// ---------------------------------------------------------------------------

const PANEL_CSS = `
#panel_${PANEL_ID} .panel_vue_wrapper { height: 100%; min-height: 0; display: flex; flex-direction: column; }
#panel_${PANEL_ID} .efb-panel { flex: 1; min-height: 0; overflow-y: auto; padding: 8px; display: flex; flex-direction: column; gap: 8px; font-size: 12px; line-height: 1.45; color: var(--color-text, #d8dde3); box-sizing: border-box; }
#panel_${PANEL_ID} .efb-panel * { box-sizing: border-box; }
#panel_${PANEL_ID} .efb-panel button { min-width: 0; }
#panel_${PANEL_ID} .efb-panel select { min-width: 0; }
#panel_${PANEL_ID} .efb-card { background: rgba(0, 0, 0, 0.18); border: 1px solid rgba(255, 255, 255, 0.08); border-radius: 6px; padding: 8px; display: flex; flex-direction: column; gap: 6px; }
#panel_${PANEL_ID} .efb-empty { padding: 10px 4px; display: flex; flex-direction: column; gap: 6px; }
#panel_${PANEL_ID} .efb-empty-title { font-weight: 600; font-size: 13px; }
#panel_${PANEL_ID} .efb-versionbar { display: flex; flex-direction: column; gap: 4px; padding: 6px 8px; background: rgba(255, 255, 255, 0.04); border: 1px solid rgba(255, 255, 255, 0.08); border-radius: 6px; font-size: 11px; }
#panel_${PANEL_ID} .efb-versionbar-head { display: flex; align-items: center; gap: 6px; flex-wrap: wrap; }
#panel_${PANEL_ID} .efb-versionbar-name { font-weight: 600; font-size: 12px; margin-right: auto; }
#panel_${PANEL_ID} .efb-versionbar .efb-note { word-break: break-all; }
#panel_${PANEL_ID} .efb-guide { background: rgba(0, 0, 0, 0.14); border: 1px solid rgba(255, 255, 255, 0.08); border-radius: 6px; padding: 5px 8px; font-size: 11px; }
#panel_${PANEL_ID} .efb-guide summary { cursor: pointer; font-weight: 600; color: var(--color-text, #d8dde3); }
#panel_${PANEL_ID} .efb-guide ol { margin: 5px 0 0; padding-left: 18px; display: flex; flex-direction: column; gap: 3px; }
#panel_${PANEL_ID} .efb-guide .efb-note { margin-top: 4px; }
#panel_${PANEL_ID} .efb-head { display: flex; justify-content: space-between; align-items: center; gap: 6px; }
#panel_${PANEL_ID} .efb-card-title { display: flex; justify-content: space-between; align-items: center; font-weight: 600; gap: 6px; }
#panel_${PANEL_ID} .efb-tag { font-size: 10px; padding: 1px 6px; border-radius: 8px; background: rgba(104, 177, 255, 0.16); color: #8fc4ff; white-space: nowrap; }
#panel_${PANEL_ID} .efb-badge { font-size: 10px; font-weight: 500; padding: 1px 6px; border-radius: 8px; background: rgba(255, 255, 255, 0.08); color: var(--color-subtle_text, #9aa3b0); white-space: nowrap; }
#panel_${PANEL_ID} .efb-badge.ok { background: rgba(80, 180, 110, 0.18); color: #8fdc9f; }
#panel_${PANEL_ID} .efb-badge.warn { background: rgba(230, 170, 70, 0.18); color: #f0c26a; }
#panel_${PANEL_ID} .efb-badge.err { background: rgba(230, 90, 90, 0.2); color: #ff9a9a; }
#panel_${PANEL_ID} .efb-badge-custom { background: rgba(140, 120, 240, 0.25); color: #c8bcff; }
#panel_${PANEL_ID} .efb-note { font-size: 10.5px; line-height: 1.45; color: var(--color-subtle_text, #9aa3b0); }
#panel_${PANEL_ID} .efb-warn { color: #f0c26a; }
#panel_${PANEL_ID} .efb-ok-note { color: #8fdc9f; }
#panel_${PANEL_ID} code { font-family: var(--font-code, Consolas, monospace); font-size: 10.5px; }
#panel_${PANEL_ID} .efb-panel select, #panel_${PANEL_ID} .efb-panel input[type="text"], #panel_${PANEL_ID} .efb-panel input[type="number"] { background: rgba(0, 0, 0, 0.28); color: var(--color-text, #d8dde3); border: 1px solid rgba(255, 255, 255, 0.13); border-radius: 4px; padding: 3px 5px; font-size: 11.5px; min-width: 0; font-family: inherit; outline: none; }
#panel_${PANEL_ID} .efb-panel select:focus, #panel_${PANEL_ID} .efb-panel input:focus { border-color: var(--color-accent, #4a9eff); }
#panel_${PANEL_ID} .efb-field { display: flex; flex-direction: column; gap: 2px; font-size: 10.5px; color: var(--color-subtle_text, #9aa3b0); }
#panel_${PANEL_ID} .efb-field > select, #panel_${PANEL_ID} .efb-field > input { width: 100%; }
#panel_${PANEL_ID} .efb-field em { font-style: normal; opacity: 0.75; }
#panel_${PANEL_ID} .efb-toggles { display: grid; grid-template-columns: 1fr 1fr; gap: 3px 8px; }
#panel_${PANEL_ID} .efb-toggles label, #panel_${PANEL_ID} .efb-switch { display: flex; align-items: center; gap: 4px; cursor: pointer; user-select: none; }
#panel_${PANEL_ID} input[type="checkbox"] { accent-color: var(--color-accent, #4a9eff); margin: 0; }
#panel_${PANEL_ID} .efb-skin-row { display: flex; justify-content: space-between; align-items: center; gap: 6px; flex-wrap: wrap; }
#panel_${PANEL_ID} .efb-hidden-file { display: none; }
#panel_${PANEL_ID} .efb-phase-line { display: flex; justify-content: space-between; align-items: baseline; gap: 8px; padding-top: 2px; }
#panel_${PANEL_ID} .efb-phase-name { font-weight: 600; color: #ffd58a; font-size: 12.5px; }
#panel_${PANEL_ID} .efb-strip { width: 100%; height: 44px; display: block; cursor: ew-resize; touch-action: none; border-radius: 4px; background: rgba(0, 0, 0, 0.25); }
#panel_${PANEL_ID} .efb-row { display: flex; align-items: center; gap: 6px; }
#panel_${PANEL_ID} .efb-between { justify-content: space-between; }
#panel_${PANEL_ID} .efb-wrap { flex-wrap: wrap; }
#panel_${PANEL_ID} .efb-meta { display: flex; justify-content: space-between; gap: 8px; flex-wrap: wrap; font-size: 10.5px; color: var(--color-subtle_text, #9aa3b0); }
#panel_${PANEL_ID} .efb-btn { background: var(--color-dark, #2a3038); color: var(--color-text, #d8dde3); border: 1px solid rgba(255, 255, 255, 0.13); border-radius: 4px; padding: 4px 8px; font-size: 11.5px; line-height: 1.3; cursor: pointer; font-family: inherit; }
#panel_${PANEL_ID} .efb-btn:hover:not(:disabled) { background: rgba(255, 255, 255, 0.1); }
#panel_${PANEL_ID} .efb-btn:disabled { opacity: 0.45; cursor: default; }
#panel_${PANEL_ID} .efb-btn-primary { background: var(--color-accent, #3f7fd6); border-color: transparent; color: #fff; }
#panel_${PANEL_ID} .efb-btn-primary:hover:not(:disabled) { background: #4f8fe6; }
#panel_${PANEL_ID} .efb-btn-danger { color: #ff9c9c; }
#panel_${PANEL_ID} .efb-btn-mini { padding: 2px 6px; font-size: 10.5px; }
#panel_${PANEL_ID} .efb-btn-wide { width: 100%; padding: 6px 8px; }
#panel_${PANEL_ID} .efb-seg { display: flex; border: 1px solid rgba(255, 255, 255, 0.13); border-radius: 5px; overflow: hidden; }
#panel_${PANEL_ID} .efb-seg-btn { flex: 1; padding: 4px 6px; background: transparent; border: none; color: var(--color-subtle_text, #9aa3b0); cursor: pointer; font-size: 11.5px; font-family: inherit; }
#panel_${PANEL_ID} .efb-seg-btn.active { background: var(--color-accent, #3f7fd6); color: #fff; }
#panel_${PANEL_ID} .efb-select-inline { max-width: 84px; }
#panel_${PANEL_ID} .efb-keychips { display: flex; flex-wrap: wrap; gap: 3px; max-height: 82px; overflow-y: auto; padding: 1px 0; }
#panel_${PANEL_ID} .efb-keychip { font-size: 10px; padding: 2px 5px; border-radius: 9px; border: 1px solid rgba(255, 255, 255, 0.14); background: rgba(255, 255, 255, 0.04); color: #b9c2cd; cursor: pointer; font-family: var(--font-code, Consolas, monospace); }
#panel_${PANEL_ID} .efb-keychip:hover { background: rgba(255, 255, 255, 0.1); }
#panel_${PANEL_ID} .efb-keychip.active { background: var(--color-accent, #3f7fd6); border-color: transparent; color: #fff; }
#panel_${PANEL_ID} .efb-editor { display: flex; flex-direction: column; gap: 6px; background: rgba(255, 255, 255, 0.035); border: 1px solid rgba(255, 255, 255, 0.08); border-radius: 5px; padding: 6px; }
#panel_${PANEL_ID} .efb-editor-head { display: flex; justify-content: space-between; align-items: center; gap: 6px; font-size: 11px; }
#panel_${PANEL_ID} .efb-arm-edit { display: flex; flex-direction: column; gap: 4px; }
#panel_${PANEL_ID} .efb-arm-title { font-size: 11px; font-weight: 600; }
#panel_${PANEL_ID} .efb-arm-title .efb-muted { font-weight: 400; font-size: 10px; color: var(--color-subtle_text, #9aa3b0); }
#panel_${PANEL_ID} .efb-muted { color: var(--color-subtle_text, #9aa3b0); font-size: 10.5px; }
#panel_${PANEL_ID} .efb-vec { display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 4px; }
#panel_${PANEL_ID} .efb-vec label { display: flex; align-items: center; gap: 3px; font-size: 10px; color: var(--color-subtle_text, #9aa3b0); white-space: nowrap; }
#panel_${PANEL_ID} .efb-vec input { width: 100%; padding: 2px 3px; font-size: 10.5px; }
#panel_${PANEL_ID} .efb-checks { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; gap: 3px; font-size: 11px; }
#panel_${PANEL_ID} .efb-checks li { display: flex; gap: 5px; align-items: flex-start; line-height: 1.35; }
#panel_${PANEL_ID} .efb-check-ico { flex: 0 0 13px; text-align: center; font-weight: 700; }
#panel_${PANEL_ID} .efb-check-ok .efb-check-ico { color: #7fd693; }
#panel_${PANEL_ID} .efb-check-warn { color: #e9c377; }
#panel_${PANEL_ID} .efb-check-err { color: #ff9a9a; }
#panel_${PANEL_ID} .efb-paths { display: flex; flex-direction: column; gap: 2px; background: rgba(0, 0, 0, 0.16); border-radius: 4px; padding: 5px 6px; }
#panel_${PANEL_ID} .efb-paths div { display: flex; gap: 6px; font-size: 10px; align-items: baseline; }
#panel_${PANEL_ID} .efb-paths span { flex: 0 0 34px; color: var(--color-subtle_text, #9aa3b0); text-transform: uppercase; font-size: 9px; letter-spacing: 0.03em; }
#panel_${PANEL_ID} .efb-paths code { word-break: break-all; color: #c8d3df; }
`;

function createPanel() {
	if (panel) return panel;
	try {
		panel = new Panel(PANEL_ID, {
			id: PANEL_ID,
			name: 'EFB 动画',
			icon: 'pan_tool',
			growable: true,
			resizable: true,
			min_height: 260,
			expand_button: true,
			default_side: 'right',
			default_position: { slot: 'right_bar', float_position: [0, 0], float_size: [400, 820], height: 760, folded: false },
			component: {
				data: () => ({ snap: safeSnapshot(), clock: getClock(), bakeInterval: '0.05' }),
				mounted() {
					this.raf = 0;
					this.force = true;
					this.lastSnapAt = 0;
					this.dragging = false;
					const tick = (ts) => {
						this.raf = requestAnimationFrame(tick);
						try {
							const c = getClock();
							this.clock = c;
							this.drawStrip(c);
							if (this.force || ts - this.lastSnapAt > 150) {
								this.force = false;
								this.lastSnapAt = ts;
								this.snap = getSnapshot();
							}
						} catch (err) { console.warn('[EFB] panel refresh failed', err); }
					};
					this.raf = requestAnimationFrame(tick);
				},
				beforeDestroy() {
					if (this.raf) cancelAnimationFrame(this.raf);
					this.raf = 0;
				},
				methods: {
					refreshNow() {
						try {
							this.snap = getSnapshot();
							this.clock = getClock();
							this.lastSnapAt = performance.now();
							this.force = false;
							this.drawStrip(this.clock);
						} catch (err) { console.warn('[EFB] refreshNow failed', err); }
					},
					checkUpdate() { checkPluginUpdate().finally(() => this.refreshNow()); this.refreshNow(); },
					applyUpdate() { applyPluginUpdate().finally(() => this.refreshNow()); this.refreshNow(); },
					openPluginFolder() {
						const p = this.snap && this.snap.pluginPath;
						if (!p) return;
						try {
							if (typeof Filesystem !== 'undefined' && Filesystem && typeof Filesystem.showFileInFolder === 'function') Filesystem.showFileInFolder(p);
						} catch (err) { console.warn('[EFB] showFileInFolder failed', err); }
					},
					fmt(v, digits = 2) { return fmtNum(v, digits); },
					flag(name, value) { setHandFlag(name, value); this.refreshNow(); },
					setVariant(v) { setVariant(v); this.refreshNow(); },
					setMotionFamily(v) { setMotionFamily(v); this.refreshNow(); },
					setModelId(v) { setManualModelId(v); this.refreshNow(); },
					pickModelId(v) { setManualModelId(v); this.refreshNow(); },
					setJavaActionId(v) { setManualJavaActionId(v); this.refreshNow(); },
					setGeoPath(v) { setManualExportPath('geoPath', v); this.refreshNow(); },
					setAnimPath(v) { setManualExportPath('animPath', v); this.refreshNow(); },
					createLink() { createModelLink(); this.refreshNow(); },
					promoteCustom() { promoteToCustomKeys(Number(this.bakeInterval) || 0.1); this.refreshNow(); },
					setView(v) { applyViewMode(v); this.refreshNow(); },
					enterAnimate() { enterAnimateModeForPreview(); this.refreshNow(); },
					realignView() { realignViewCamera(); this.refreshNow(); },
					setMode(m) { setMode(m); this.refreshNow(); },
					setDragMode(m) { ui.dragMode = m === 'rotate' ? 'rotate' : 'translate'; this.refreshNow(); },
					setRoot(v) { setManualRoot(v); this.refreshNow(); },
					togglePlay() { togglePlayback(); this.refreshNow(); },
					jumpMarker(dir) { jumpMarker(dir); this.refreshNow(); },
					selectKey(t) { selectHandKey(t, true); this.refreshNow(); },
					captureKey() { captureProceduralKey(); this.refreshNow(); },
					bake() { bakeHandKeys(this.bakeInterval); this.refreshNow(); },
					clearKeys() { clearHandKeys(); this.refreshNow(); },
					deleteSelected() { deleteSelectedKey(); this.refreshNow(); },
					retimeSelected() { retimeSelectedKey(); this.refreshNow(); },
					editPos(arm, axis, raw) { editSelectedPos(arm, axis, raw); this.refreshNow(); },
					editEuler(arm, axis, raw) { editSelectedEuler(arm, axis, raw); this.refreshNow(); },
					fixUseAnimation() { normalizeUseAnimation(); this.refreshNow(); },
					fixRestKeys() {
						const added = addMissingRestKeys();
						this.refreshNow();
						notify(added ? `已补齐 ${added} 个首尾静止键` : '首尾静止键已齐全');
					},
					syncProject() { exportToProject(); this.refreshNow(); },
					pickSkin() {
						if (this.$refs.skinFile) { this.$refs.skinFile.value = ''; this.$refs.skinFile.click(); }
					},
					onSkinFile(ev) {
						const file = ev.target.files && ev.target.files[0];
						if (!file) return;
						const reader = new FileReader();
						reader.onload = () => {
							const img = new Image();
							img.onload = () => {
								try { installSkinImage(img, file.name); } catch (err) { console.warn('[EFB] skin load failed', err); }
								try { updateOverlay(); } catch (err) {}
								this.refreshNow();
							};
							img.onerror = () => notify('无法读取皮肤图片');
							img.src = reader.result;
						};
						reader.readAsDataURL(file);
					},
					resetSkin() { resetSkinToDefault(); this.refreshNow(); },
					stripFraction(ev) {
						const cv = this.$refs.strip;
						if (!cv) return 0;
						const r = cv.getBoundingClientRect();
						const x = clampNum((ev.clientX - r.left - 4) / Math.max(1, r.width - 8), 0, 1);
						return x;
					},
					stripDown(ev) {
						if (ev.button !== undefined && ev.button !== 0) return;
						this.dragging = true;
						try { ev.currentTarget.setPointerCapture(ev.pointerId); } catch (err) {}
						seekToNormalized(this.stripFraction(ev));
						this.refreshNow();
					},
					stripMove(ev) {
						if (!this.dragging) return;
						seekToNormalized(this.stripFraction(ev));
						this.refreshNow();
					},
					stripUp(ev) {
						this.dragging = false;
						try { ev.currentTarget.releasePointerCapture(ev.pointerId); } catch (err) {}
					},
					drawStrip(clk) {
						const cv = this.$refs.strip;
						if (!cv) return;
						const cssW = cv.clientWidth, cssH = 44;
						if (!cssW) return;
						const dpr = window.devicePixelRatio || 1;
						const W = Math.max(1, Math.round(cssW * dpr)), H = Math.round(cssH * dpr);
						if (cv.width !== W || cv.height !== H) { cv.width = W; cv.height = H; }
						const g = cv.getContext('2d');
						if (!g) return;
						g.setTransform(dpr, 0, 0, dpr, 0, 0);
						g.clearRect(0, 0, cssW, cssH);
						const pad = 4, x0 = pad, x1 = cssW - pad, w = x1 - x0, top = 8, bottom = 34;
						g.fillStyle = 'rgba(255,255,255,0.045)';
						g.beginPath();
						g.moveTo(4.5, 0.5); g.lineTo(cssW - 4.5, 0.5); g.quadraticCurveTo(cssW - 0.5, 0.5, cssW - 0.5, 4.5);
						g.lineTo(cssW - 0.5, cssH - 4.5); g.quadraticCurveTo(cssW - 0.5, cssH - 0.5, cssW - 4.5, cssH - 0.5);
						g.lineTo(4.5, cssH - 0.5); g.quadraticCurveTo(0.5, cssH - 0.5, 0.5, cssH - 4.5);
						g.lineTo(0.5, 4.5); g.quadraticCurveTo(0.5, 0.5, 4.5, 0.5);
						g.closePath(); g.fill();
						const segs = clk.segments || [];
						for (let i = 0; i < segs.length; i++) {
							const s = segs[i];
							const a = x0 + clampNum(s.from, 0, 1) * w, b = x0 + clampNum(s.to, 0, 1) * w;
							g.fillStyle = i % 2 ? 'rgba(255,255,255,0.055)' : 'rgba(255,255,255,0.02)';
							g.fillRect(a, top, Math.max(1, b - a), bottom - top);
						}
						g.fillStyle = 'rgba(255,255,255,0.16)';
						g.fillRect(x0, bottom, w, 1);
						for (let i = 0; i <= 10; i++) {
							const x = x0 + w * (i / 10);
							g.fillStyle = i % 5 === 0 ? 'rgba(255,255,255,0.35)' : 'rgba(255,255,255,0.16)';
							g.fillRect(x, bottom, 1, i % 5 === 0 ? 5 : 3);
						}
						for (const m of clk.markers || []) {
							const x = x0 + clampNum(m.t, 0, 1) * w;
							g.fillStyle = 'rgba(255,196,92,0.55)';
							g.fillRect(x, top, 1, bottom - top);
							g.beginPath(); g.arc(x, top + 3, 2, 0, Math.PI * 2); g.fill();
						}
						const px = x0 + clampNum(clk.t, 0, 1) * w;
						g.fillStyle = '#68b1ff';
						g.fillRect(px - 1, 3, 2, cssH - 6);
						g.beginPath(); g.arc(px, 3.5, 3, 0, Math.PI * 2); g.fill();
					},
				},
				template: `
<div class="efb-panel">
	<div class="efb-versionbar">
		<div class="efb-versionbar-head">
			<span class="efb-versionbar-name">EFB 动画插件 v{{ snap.version || '' }}</span>
			<button class="efb-btn efb-btn-mini" :disabled="snap.updateStatus === 'checking'" @click="checkUpdate">{{ snap.updateStatus === 'checking' ? '检查中…' : '检查更新' }}</button>
			<button v-if="snap.pluginPath" class="efb-btn efb-btn-mini" title="在文件管理器中显示当前加载的插件文件" @click="openPluginFolder">打开所在文件夹</button>
		</div>
		<div v-if="snap.pluginPath" class="efb-note">已加载：{{ snap.pluginPath }}</div>
		<div v-if="snap.updateStatus === 'checking'" class="efb-note">正在检查更新…</div>
		<div v-else-if="snap.updateStatus === 'latest'" class="efb-note efb-ok-note">已是最新版 v{{ snap.version }}</div>
		<template v-else-if="snap.updateStatus === 'available'">
			<div class="efb-note efb-warn">发现新版本 v{{ snap.updateRemoteVersion }}（当前 v{{ snap.version }}）</div>
			<button class="efb-btn efb-btn-primary efb-btn-wide" @click="applyUpdate">下载并更新（需重启 Blockbench）</button>
		</template>
		<div v-else-if="snap.updateStatus === 'applied'" class="efb-note efb-ok-note">已更新到 v{{ snap.updateRemoteVersion }}，请完全退出并重新打开 Blockbench 生效</div>
		<div v-else-if="snap.updateStatus === 'error'" class="efb-note efb-warn">检查更新失败：请检查网络，或按 README 手动更新</div>
	</div>
	<div v-if="!snap.gecko" class="efb-empty">
		<div class="efb-empty-title">EFB GeckoLib 工作流</div>
		<div class="efb-note">打开一个 GeckoLib Animated Model（模型格式 geckolib_model，例如 models/medical/injector.bbmodel）。</div>
		<div class="efb-note">面板提供：与 Java 代码同步的手部预览、可编辑手部关键帧、动画检查与一键同步到项目资源。</div>
	</div>
	<template v-else>
		<details class="efb-guide">
			<summary>新手 3 步（点开）</summary>
			<ol>
				<li>确认「模型 ID」与「项目根目录」：自动识别不到就填仓库根目录，如 E:/Dev/MC/Mods/EscapeFromBlockov。</li>
				<li>选「医疗动作族」：已注册模型自动锁定；新模型可用通用回退，或在上方「医疗动作族」快捷选择里借用已有族：injector 针剂 / blister 药片 / salve 外用药 / strap 止血带 / splint 夹板 / wrap 绷带 / pouch 急救包 / surgery 手术包。</li>
				<li>点「转为自定义关键帧」改手部姿势，最后用最下方「同步到项目」导出。</li>
			</ol>
			<div class="efb-note">旧版「不在 Java 手部动作表里…不可用」的提示在本版已取消，新模型可正常预览、编辑、导出。</div>
		</details>
		<section class="efb-card">
			<div v-if="snap.projectUnnamed" class="efb-note efb-warn">当前工程还没有命名（geckolib entity），请先 文件 → 另存为 到 models/medical/&lt;模型名&gt;.bbmodel，或在上面填写「模型 ID」。</div>
			<div class="efb-card-title">项目关联 <span class="efb-badge" :class="snap.linkBadge.level">{{ snap.linkBadge.text }}</span></div>
			<label class="efb-field"><span>模型 ID / 文件名（Java MedicalCatalog.model，同时决定 geo/动画导出文件名）</span>
				<input type="text" :value="snap.modelIdRaw" :placeholder="snap.projectName ? '留空跟随工程名：' + snap.projectName : '例如 injector'" @change="setModelId($event.target.value)">
			</label>
			<label class="efb-field"><span>快捷选择模型 ID</span>
				<select :value="snap.modelIdRaw" @change="pickModelId($event.target.value)">
					<option value="">跟随当前工程名{{ snap.projectName ? '（' + snap.projectName + '）' : '' }}</option>
					<option v-for="m in snap.modelOptions" :key="m.id" :value="m.id">{{ m.label }}</option>
				</select>
			</label>
			<label class="efb-field"><span>医疗动作族{{ snap.motionKnown ? '（按模型 ID 自动注册，不可改）' : '（预览来源，默认通用回退）' }}</span>
				<select v-if="!snap.motionKnown" :value="snap.motionFamily" @change="setMotionFamily($event.target.value)">
					<option value="">通用回退动作（默认）</option>
					<option v-for="f in snap.motionOptions" :key="f.id" :value="f.id">{{ f.label }}</option>
				</select>
				<select v-else disabled :value="snap.familyKey">
					<option :value="snap.familyKey">{{ snap.familyKey }}（{{ snap.familyLabel }}）</option>
				</select>
			</label>
			<label v-if="snap.variants.length" class="efb-field"><span>动作变体（Java 中的 id 分支）</span>
				<select :value="snap.variant" @change="setVariant($event.target.value)">
					<option v-for="v in snap.variants" :key="v.id" :value="v.id">{{ v.label }}</option>
				</select>
			</label>
			<label class="efb-field"><span>Java 侧动作 ID（MedicalCatalog.id，驱动变体分支；留空时按变体自动推导）</span>
				<input type="text" :value="snap.javaActionIdRaw" :placeholder="snap.javaActionId ? '当前生效：' + snap.javaActionId + (snap.javaActionIdDerived ? '（按变体自动）' : '') : '例如 vaseline、morphine'" @change="setJavaActionId($event.target.value)">
			</label>
			<label class="efb-field"><span>导出模型路径（留空 = 默认 geo/medical/&lt;模型ID&gt;.geo.json，可填相对根目录或绝对路径）</span>
				<input type="text" :value="snap.geoPathRaw" :placeholder="snap.paths.geoRel" @change="setGeoPath($event.target.value)">
			</label>
			<label class="efb-field"><span>导出动画路径（留空 = 默认 animations/medical/&lt;模型ID&gt;.animation.json）</span>
				<input type="text" :value="snap.animPathRaw" :placeholder="snap.paths.animRel" @change="setAnimPath($event.target.value)">
			</label>
			<label class="efb-field"><span>项目根目录 <em v-if="snap.rootAuto">（自动识别）</em></span>
				<input type="text" :value="snap.root" placeholder="E:/Dev/.../EscapeFromBlockov" @change="setRoot($event.target.value)">
			</label>
			<ul v-if="snap.linkIssues.length" class="efb-checks">
				<li v-for="(it, i) in snap.linkIssues" :key="i" :class="'efb-check-' + it.level"><span class="efb-check-ico">{{ it.level === 'err' ? '×' : it.level === 'warn' ? '!' : 'i' }}</span><span>{{ it.text }}</span></li>
			</ul>
			<div v-if="!snap.motionKnown" class="efb-row efb-wrap">
				<button class="efb-btn efb-btn-primary" @click="createLink">一键创建关联（写入工程名）</button>
				<button class="efb-btn" title="把当前程序动作烘焙成可编辑关键帧" @click="promoteCustom">转为自定义关键帧</button>
			</div>
			<div class="efb-note">关联保存在本工程的 efb_hand_action 数据里，随 .bbmodel 保存并在重新打开时自动恢复；医疗动作族/变体沿用原有 motionFamily/variant 字段，改名或填错值不会丢失，会在上面给出提示。</div>
		</section>
		<section class="efb-card">
			<div class="efb-head">
				<label class="efb-switch"><input type="checkbox" :checked="snap.showHands" @change="flag('showHands', $event.target.checked)"><span>显示手部预览</span></label>
				<span class="efb-tag">{{ snap.familyLabel || '未注册动作 · 回退预览' }}</span>
			</div>
			<div v-if="!snap.motionKnown" class="efb-note efb-warn">模型「{{ snap.name }}」未注册 Java 手部动作：预览使用{{ snap.motionGeneric ? '通用回退动作' : '「项目关联」里借用的动作族' }}，导出不受影响。</div>
			<template>
				<div class="efb-field"><span>预览视角</span>
					<div class="efb-seg">
						<button :class="['efb-seg-btn', snap.view === 'camera' ? 'active' : '']" @click="setView('camera')">第一人称（相机）</button>
						<button :class="['efb-seg-btn', snap.view === 'local' ? 'active' : '']" @click="setView('local')">物品局部</button>
					</div>
				</div>
				<div v-if="!snap.inAnimate" class="efb-row efb-between">
					<span class="efb-note efb-warn">当前不在动画模式，手部预览已暂停。</span>
					<button class="efb-btn efb-btn-mini" @click="enterAnimate">进入动画模式</button>
				</div>
				<div v-else class="efb-row efb-between">
					<span class="efb-note">{{ snap.view === 'camera' ? '已对齐游戏内第一人称视角。' : '物品局部：从手的对侧观察物品。' }}</span>
					<button class="efb-btn efb-btn-mini" :title="snap.view === 'camera' ? '重新对齐游戏第一人称相机' : '重新对齐物品局部预设视角'" @click="realignView">重置视角</button>
				</div>
				<div class="efb-toggles">
					<label><input type="checkbox" :checked="snap.showOperating" @change="flag('showOperating', $event.target.checked)"> 操作手</label>
					<label><input type="checkbox" :checked="snap.showSupporting" @change="flag('showSupporting', $event.target.checked)"> 辅助手</label>
					<label><input type="checkbox" :checked="snap.slim" @change="flag('slim', $event.target.checked)"> 纤细手臂</label>
					<label><input type="checkbox" :checked="snap.sleeve" @change="flag('sleeve', $event.target.checked)"> 袖口层</label>
				</div>
				<div class="efb-skin-row">
					<span class="efb-muted">手臂皮肤：{{ snap.skinName }}</span>
					<span>
						<button class="efb-btn efb-btn-mini" @click="pickSkin">载入皮肤</button>
						<button v-if="snap.skinCustom" class="efb-btn efb-btn-mini" @click="resetSkin">默认</button>
						<input ref="skinFile" type="file" accept="image/png,image/*" class="efb-hidden-file" @change="onSkinFile">
					</span>
				</div>
				<div class="efb-phase-line">
					<span class="efb-phase-name">{{ clock.phaseName }}</span>
					<span class="efb-muted">{{ clock.phaseRange }}</span>
				</div>
				<canvas ref="strip" class="efb-strip" title="黄点 = 手部事件；点击或拖动可跳转时间轴" @pointerdown="stripDown" @pointermove="stripMove" @pointerup="stripUp" @pointercancel="stripUp"></canvas>
				<div class="efb-row efb-between">
					<button class="efb-btn" @click="jumpMarker(-1)">上一个事件</button>
					<button class="efb-btn efb-btn-primary" @click="togglePlay">{{ clock.playing ? '暂停' : '播放' }}</button>
					<button class="efb-btn" @click="jumpMarker(1)">下一个事件</button>
				</div>
				<div class="efb-meta">
					<span>动画 {{ snap.animName }} · {{ fmt(clock.time) }}s / {{ fmt(clock.len) }}s</span>
					<span>t = {{ fmt(clock.t, 3) }}</span>
				</div>
				<div class="efb-meta" v-if="snap.realTimeText">
					<span>{{ snap.realTimeText }}</span><span>{{ snap.speedText }}</span>
				</div>
				<div class="efb-note" v-if="snap.view === 'camera'">第一人称：整件物品按 Java motion.item 在相机空间移动，双手在相机空间配合，并包含收手时的下沉/偏转；与所选动画（{{ snap.animName }}）同步。</div>
				<div class="efb-note" v-else>物品局部：物品固定在原点，双手按相对物品的位置绘制，便于对齐握点与骨骼关键帧；与所选动画（{{ snap.animName }}）同步。</div>
			</template>
		</section>

		<section class="efb-card">
			<div class="efb-card-title">手部关键帧 <span class="efb-badge" :class="snap.mode === 'custom' ? 'efb-badge-custom' : ''">{{ snap.mode === 'custom' ? '自定义' : 'Java 程序动作' }}</span></div>
			<div class="efb-seg">
				<button :class="['efb-seg-btn', snap.mode === 'auto' ? 'active' : '']" @click="setMode('auto')">程序动作</button>
				<button :class="['efb-seg-btn', snap.mode === 'custom' ? 'active' : '']" @click="setMode('custom')">自定义关键帧</button>
			</div>
			<template v-if="snap.mode === 'custom'">
				<div class="efb-row efb-wrap">
					<button class="efb-btn" @click="captureKey">在播放头取键</button>
					<span class="efb-muted">烘焙间隔</span>
					<select class="efb-select-inline" v-model="bakeInterval">
						<option value="0.025">0.05s</option>
						<option value="0.05">0.10s</option>
						<option value="0.1">0.20s</option>
						<option value="0.2">0.40s</option>
					</select>
					<button class="efb-btn" @click="bake">烘焙程序动作</button>
					<button class="efb-btn efb-btn-danger" :disabled="!snap.keyCount" @click="clearKeys">清空</button>
				</div>
				<div v-if="!snap.keyCount" class="efb-note efb-warn">还没有自定义关键帧，预览暂时沿用{{ snap.motionGeneric ? '通用回退动作' : 'Java 程序动作' }}。点击「烘焙程序动作」生成整套关键帧，或用「在播放头取键」逐点添加。</div>
				<template v-else>
					<div class="efb-keychips">
						<button v-for="k in snap.keys" :key="k.t" :class="['efb-keychip', k.selected ? 'active' : '']" :title="'跳到 ' + fmt(k.time) + 's'" @click="selectKey(k.t)">{{ fmt(k.time) }}s</button>
					</div>
					<div v-if="snap.selectedKey" class="efb-editor">
						<div class="efb-editor-head">
							<span>选中 <b>{{ fmt(snap.selectedKey.time) }}s</b> <span class="efb-muted">t={{ fmt(snap.selectedKey.t, 3) }}</span></span>
							<span>
								<button class="efb-btn efb-btn-mini" title="把该关键帧移动到当前播放头" @click="retimeSelected">移到播放头</button>
								<button class="efb-btn efb-btn-mini efb-btn-danger" @click="deleteSelected">删除</button>
							</span>
						</div>
						<div class="efb-field">
							<span>3D 拖动</span>
							<div class="efb-seg">
								<button :class="['efb-seg-btn', snap.dragMode === 'translate' ? 'active' : '']" @click="setDragMode('translate')">移动</button>
								<button :class="['efb-seg-btn', snap.dragMode === 'rotate' ? 'active' : '']" @click="setDragMode('rotate')">旋转</button>
							</div>
						</div>
						<div class="efb-note">在右侧 3D 预览里直接按住要调整的手拖动：移动 = 屏幕平面移动（按住 Shift 微调 0.2 倍速）；旋转 = 左右偏航 / 上下俯仰（按住 Shift 变为翻滚）。</div>
						<div v-for="arm in ['op', 'sup']" :key="arm" class="efb-arm-edit">
							<div class="efb-arm-title">{{ arm === 'op' ? '操作手' : '辅助手' }} <span class="efb-muted">物品局部坐标 · px / 度</span></div>
							<div class="efb-vec">
								<label>X <input type="number" step="0.1" :value="snap.selectedKey[arm].p[0]" @change="editPos(arm, 0, $event.target.value)"></label>
								<label>Y <input type="number" step="0.1" :value="snap.selectedKey[arm].p[1]" @change="editPos(arm, 1, $event.target.value)"></label>
								<label>Z <input type="number" step="0.1" :value="snap.selectedKey[arm].p[2]" @change="editPos(arm, 2, $event.target.value)"></label>
							</div>
							<div class="efb-vec">
								<label>俯仰 <input type="number" step="1" :value="snap.selectedKey[arm].e[0]" @change="editEuler(arm, 0, $event.target.value)"></label>
								<label>偏航 <input type="number" step="1" :value="snap.selectedKey[arm].e[1]" @change="editEuler(arm, 1, $event.target.value)"></label>
								<label>翻滚 <input type="number" step="1" :value="snap.selectedKey[arm].e[2]" @change="editEuler(arm, 2, $event.target.value)"></label>
							</div>
						</div>
					</div>
					<div v-else class="efb-note">点击上方时间标签选中关键帧，即可微调操作手/辅助手的位置与旋转；选中后还可在 3D 预览里直接拖动手。修改实时反映到 3D 预览。</div>
				</template>
			</template>
			<div v-else class="efb-note">当前显示{{ snap.motionGeneric ? '通用回退动作' : '项目 Java 的双手程序动作（DoseMotion / FixationMotion / DressingMotion）' }}。切到「自定义关键帧」后可烘焙成可编辑关键帧并微调。</div>
		</section>

		<section class="efb-card">
			<div class="efb-card-title">动画检查 <span class="efb-badge" :class="snap.checkSummary.level">{{ snap.checkSummary.text }}</span></div>
			<ul class="efb-checks">
				<li v-for="(c, i) in snap.checks" :key="i" :class="'efb-check-' + c.level"><span class="efb-check-ico">{{ c.level === 'ok' ? '✓' : c.level === 'warn' ? '!' : c.level === 'err' ? '×' : 'i' }}</span><span>{{ c.text }}</span></li>
			</ul>
			<div v-if="snap.canNormalize || snap.canFixRestKeys" class="efb-row efb-wrap">
				<button v-if="snap.canNormalize" class="efb-btn" @click="fixUseAnimation">规范 use 为 2.0s / once</button>
				<button v-if="snap.canFixRestKeys" class="efb-btn" title="为缺失首/尾键的通道补上静止值：旋转/位置 0，缩放 1" @click="fixRestKeys">补齐首尾静止键</button>
			</div>
		</section>

		<section class="efb-card">
			<div class="efb-card-title">同步到项目</div>
			<div class="efb-paths">
				<div title="Java 侧动作 ID（MedicalCatalog.id）"><span>id</span><code>{{ snap.linkSummary.javaActionId || '（未填写，导出不受影响）' }}</code></div>
				<div title="动作族 / 变体"><span>动作</span><code>{{ snap.linkSummary.familyLabel ? snap.linkSummary.familyLabel + (snap.linkSummary.variantLabel ? ' · ' + snap.linkSummary.variantLabel : '') : '通用回退动作' }}</code></div>
				<div title="几何模型"><span>geo</span><code>{{ snap.paths.geoRel }}</code></div>
				<div title="动画"><span>anim</span><code>{{ snap.paths.animRel }}</code></div>
				<div title="Blockbench 源工程"><span>source</span><code>{{ snap.paths.sourceRel }}</code></div>
			</div>
			<ul class="efb-checks">
				<li v-for="(c, i) in snap.exportChecks" :key="i" :class="'efb-check-' + c.level"><span class="efb-check-ico">{{ c.level === 'ok' ? '✓' : c.level === 'warn' ? '!' : '×' }}</span><span>{{ c.text }}</span></li>
			</ul>
			<div v-if="!snap.root" class="efb-note efb-warn">未检测到项目根目录：请在「项目关联」里填写仓库根目录，或把 .bbmodel 保存在 models/medical/ 下。</div>
			<button class="efb-btn efb-btn-primary efb-btn-wide" :disabled="!snap.root" @click="syncProject">导出 geo + animation + bbmodel 到项目</button>
			<div v-if="snap.exportStatus" class="efb-note" :class="snap.exportStatus.ok ? 'efb-ok-note' : 'efb-warn'">{{ snap.exportStatus.text }}</div>
			<div class="efb-note">按当前 Blockbench 项目重新编译，覆盖写入项目资源目录；不会修改贴图与 Java 源码。导出模型/动画路径可在「项目关联」里覆盖（留空用默认推导）。</div>
		</section>
	</template>
</div>
`,
			},
		});
	} catch (err) {
		console.error('[EFB] failed to create panel', err);
		panel = null;
	}
	return panel;
}

// ---------------------------------------------------------------------------
// Plugin lifecycle
// ---------------------------------------------------------------------------

let handProperty = null;
let panel = null;
let cssHandle = null;
let active = false;

function onRenderFrame() {
	if (!active) return;
	try { updateOverlay(); } catch (err) {
		const now = Date.now();
		if (now - ui.overlayErrorAt > 5000) {
			ui.overlayErrorAt = now;
			console.error('[EFB] hand overlay update failed', err);
			try { if (ov.root) ov.root.visible = false; } catch (e) {}
			notify('手部预览出错，详见控制台', 2600);
		}
	}
}

function onSelectProject() {
	try { if (ov.drag.active) finishHandDrag(false, false); } catch (err) {}
	ui.selectedKeyT = null;
	ui.exportStatus = null;
	ui.lastProjectKey = '';
	onRenderFrame();
}

function onPluginLoad() {
	if (active) return;
	active = true;
	try { bindHandDragHandlers(); } catch (err) { console.warn('[EFB] bind drag handlers failed', err); }
	try {
		if (typeof Blockbench !== 'undefined' && Blockbench.addCSS) cssHandle = Blockbench.addCSS(PANEL_CSS);
	} catch (err) { console.warn('[EFB] addCSS failed', err); }
	try {
		if (handProperty) { try { handProperty.delete(); } catch (err) {} handProperty = null; }
		handProperty = new Property(ModelProject, 'object', STORE_KEY, {
			exposed: false,
			condition: { formats: ['geckolib_model'] },
			default: {},
			label: 'EFB Hand Action',
		});
	} catch (err) { console.error('[EFB] register project property failed', err); }
	try {
		if (typeof Blockbench !== 'undefined' && Blockbench.on) {
			Blockbench.on('render_frame', onRenderFrame);
			Blockbench.on('display_animation_frame', onRenderFrame);
			Blockbench.on('select_project', onSelectProject);
		}
	} catch (err) { console.warn('[EFB] event registration failed', err); }
	try { createPanel(); } catch (err) { console.error('[EFB] panel creation failed', err); }
	try {
		window.EFBWorkflow = {
			version: VERSION,
			motion: { MedicalMotion, Mat4, Vec3, ease, windowF },
			getContext, getClock, getSnapshot, updateOverlay, seekToNormalized, togglePlayback,
		};
	} catch (err) {}
	if (typeof Blockbench !== 'undefined' && Blockbench.showQuickMessage) {
		console.log('[EFB] GeckoLib workflow plugin loaded v' + VERSION);
	}
}

function onPluginUnload() {
	if (!active) return;
	active = false;
	try { unbindHandDragHandlers(); } catch (err) {}
	try { finishHandDrag(true, false); } catch (err) {}
	try {
		if (typeof Blockbench !== 'undefined' && Blockbench.removeListener) {
			Blockbench.removeListener('render_frame', onRenderFrame);
			Blockbench.removeListener('display_animation_frame', onRenderFrame);
			Blockbench.removeListener('select_project', onSelectProject);
		}
	} catch (err) {}
	try { if (panel) { panel.vue && panel.vue.$destroy && panel.vue.$destroy(); panel.delete(); } } catch (err) { console.warn('[EFB] panel delete failed', err); }
	panel = null;
	try { disposeOverlay(); } catch (err) {}
	try { if (cssHandle && cssHandle.delete) cssHandle.delete(); } catch (err) {}
	cssHandle = null;
	try { if (handProperty) handProperty.delete(); } catch (err) {}
	handProperty = null;
	ui.lastProjectKey = '';
	ui.selectedKeyT = null;
	ui.exportStatus = null;
	ui.update.status = 'idle';
	ui.update.remoteVersion = '';
	ui.update.content = '';
	ui.update.error = '';
	try { delete window.EFBWorkflow; } catch (err) { window.EFBWorkflow = undefined; }
}

Plugin.register(PLUGIN_ID, {
	title: 'EFB GeckoLib 工作流',
	author: 'EscapeFromBlockov',
	description: '为 EscapeFromBlockov 的 GeckoLib 医疗模型提供手部动作预览与编辑、动画检查和项目资源同步。',
	about: '手部动作与项目 Java 的 MedicalMotion / DoseMotion / FixationMotion / DressingMotion 同步；可在面板内烘焙并编辑自定义手部关键帧，检查 use 动画规范，并一键同步 geo / animation / bbmodel 到项目。',
	icon: 'pan_tool',
	version: VERSION,
	variant: 'both',
	min_version: '5.0.0',
	tags: ['EscapeFromBlockov', 'GeckoLib', 'Animation', 'Hands', 'Workflow'],
	onload: onPluginLoad,
	onunload: onPluginUnload,
});
