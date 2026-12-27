// Port of EscapeFromBlockov first-person hand choreography (MedicalMotion + Dose/Fixation/DressingMotion).
// All matrices are column-major 4x4, matching JOML / Three.js conventions.
export const DEG = Math.PI / 180;
export const ARM_SCALE = 0.75;
export const WRIST = 0.21;

export function ease(t, from, to) {
	const x = Math.min(1, Math.max(0, (t - from) / (to - from)));
	return x * x * (3 - 2 * x);
}
export function windowF(t, a, b, c, d) {
	return ease(t, a, b) * (1 - ease(t, c, d));
}
export function beatDressing(t, center) {
	return 1 - ease(Math.abs(t - center), 0, 0.044);
}

export class Vec3 {
	constructor(x = 0, y = 0, z = 0) { this.x = x; this.y = y; this.z = z; }
	set(x, y, z) { this.x = x; this.y = y; this.z = z; return this; }
	copy(v) { this.x = v.x; this.y = v.y; this.z = v.z; return this; }
	clone() { return new Vec3(this.x, this.y, this.z); }
	lerp(v, t) { this.x += (v.x - this.x) * t; this.y += (v.y - this.y) * t; this.z += (v.z - this.z) * t; return this; }
	add(x, y, z) {
		if (typeof x === 'object') { this.x += x.x; this.y += x.y; this.z += x.z; }
		else { this.x += x; this.y += y; this.z += z; }
		return this;
	}
}

export class Mat4 {
	constructor(other) {
		this.e = new Float64Array(16);
		if (other) this.e.set(other.e); else { this.e[0] = this.e[5] = this.e[10] = this.e[15] = 1; }
	}
	identity() { const e = this.e; e.fill(0); e[0] = e[5] = e[10] = e[15] = 1; return this; }
	set(m) { this.e.set(m.e); return this; }
	clone() { return new Mat4(this); }
	setTranslation(x, y, z) { this.identity(); this.e[12] = x; this.e[13] = y; this.e[14] = z; return this; }
	translate(x, y, z) {
		const e = this.e;
		e[12] += e[0] * x + e[4] * y + e[8] * z;
		e[13] += e[1] * x + e[5] * y + e[9] * z;
		e[14] += e[2] * x + e[6] * y + e[10] * z;
		return this;
	}
	translateLocal(x, y, z) {
		// JOML translateLocal pre-multiplies: M = T * M (world-space offset)
		const e = this.e;
		e[12] += x * e[15]; e[13] += y * e[15]; e[14] += z * e[15];
		return this;
	}
	scale(x, y, z) {
		const e = this.e;
		for (let i = 0; i < 4; i++) { e[i] *= x; e[i + 4] *= y; e[i + 8] *= z; }
		return this;
	}
	rotateX(rad) {
		const e = this.e, c = Math.cos(rad), s = Math.sin(rad);
		for (let i = 0; i < 4; i++) {
			const a = e[i + 4], b = e[i + 8];
			e[i + 4] = a * c + b * s;
			e[i + 8] = -a * s + b * c;
		}
		return this;
	}
	rotateY(rad) {
		const e = this.e, c = Math.cos(rad), s = Math.sin(rad);
		for (let i = 0; i < 4; i++) {
			const a = e[i], b = e[i + 8];
			e[i] = a * c - b * s;
			e[i + 8] = a * s + b * c;
		}
		return this;
	}
	rotateZ(rad) {
		const e = this.e, c = Math.cos(rad), s = Math.sin(rad);
		for (let i = 0; i < 4; i++) {
			const a = e[i], b = e[i + 4];
			e[i] = a * c + b * s;
			e[i + 4] = -a * s + b * c;
		}
		return this;
	}
	multiply(m) {
		const a = this.e, b = m.e, r = new Float64Array(16);
		for (let c = 0; c < 4; c++) {
			for (let row = 0; row < 4; row++) {
				r[c * 4 + row] = a[row] * b[c * 4] + a[4 + row] * b[c * 4 + 1] + a[8 + row] * b[c * 4 + 2] + a[12 + row] * b[c * 4 + 3];
			}
		}
		this.e.set(r);
		return this;
	}
	determinant() {
		const e = this.e;
		const a00 = e[0], a01 = e[1], a02 = e[2], a03 = e[3];
		const a10 = e[4], a11 = e[5], a12 = e[6], a13 = e[7];
		const a20 = e[8], a21 = e[9], a22 = e[10], a23 = e[11];
		const a30 = e[12], a31 = e[13], a32 = e[14], a33 = e[15];
		const b00 = a00 * a11 - a01 * a10, b01 = a00 * a12 - a02 * a10, b02 = a00 * a13 - a03 * a10;
		const b03 = a01 * a12 - a02 * a11, b04 = a01 * a13 - a03 * a11, b05 = a02 * a13 - a03 * a12;
		const b06 = a20 * a31 - a21 * a30, b07 = a20 * a32 - a22 * a30, b08 = a20 * a33 - a23 * a30;
		const b09 = a21 * a32 - a22 * a31, b10 = a21 * a33 - a23 * a31, b11 = a22 * a33 - a23 * a32;
		return b00 * b11 - b01 * b10 + b02 * b09 + b03 * b08 - b04 * b07 + b05 * b06;
	}
	invert() { return Mat4.invertInto(this, new Mat4()); }
	static invertInto(src, out) {
		const e = src.e, o = out.e;
		const a00 = e[0], a01 = e[1], a02 = e[2], a03 = e[3];
		const a10 = e[4], a11 = e[5], a12 = e[6], a13 = e[7];
		const a20 = e[8], a21 = e[9], a22 = e[10], a23 = e[11];
		const a30 = e[12], a31 = e[13], a32 = e[14], a33 = e[15];
		const b00 = a00 * a11 - a01 * a10, b01 = a00 * a12 - a02 * a10, b02 = a00 * a13 - a03 * a10;
		const b03 = a01 * a12 - a02 * a11, b04 = a01 * a13 - a03 * a11, b05 = a02 * a13 - a03 * a12;
		const b06 = a20 * a31 - a21 * a30, b07 = a20 * a32 - a22 * a30, b08 = a20 * a33 - a23 * a30;
		const b09 = a21 * a32 - a22 * a31, b10 = a21 * a33 - a23 * a31, b11 = a22 * a33 - a23 * a32;
		let det = b00 * b11 - b01 * b10 + b02 * b09 + b03 * b08 - b04 * b07 + b05 * b06;
		if (!det) return out;
		det = 1.0 / det;
		o[0] = (a11 * b11 - a12 * b10 + a13 * b09) * det;
		o[1] = (a02 * b10 - a01 * b11 - a03 * b09) * det;
		o[2] = (a31 * b05 - a32 * b04 + a33 * b03) * det;
		o[3] = (a22 * b04 - a21 * b05 - a23 * b03) * det;
		o[4] = (a12 * b08 - a10 * b11 - a13 * b07) * det;
		o[5] = (a00 * b11 - a02 * b08 + a03 * b07) * det;
		o[6] = (a32 * b02 - a30 * b05 - a33 * b01) * det;
		o[7] = (a20 * b05 - a22 * b02 + a23 * b01) * det;
		o[8] = (a10 * b10 - a11 * b08 + a13 * b06) * det;
		o[9] = (a01 * b08 - a00 * b10 - a03 * b06) * det;
		o[10] = (a30 * b04 - a31 * b02 + a33 * b00) * det;
		o[11] = (a21 * b02 - a20 * b04 - a23 * b00) * det;
		o[12] = (a11 * b07 - a10 * b09 - a12 * b06) * det;
		o[13] = (a00 * b09 - a01 * b07 + a02 * b06) * det;
		o[14] = (a31 * b01 - a30 * b03 - a32 * b00) * det;
		o[15] = (a20 * b03 - a21 * b01 + a22 * b00) * det;
		return out;
	}
	transformPoint(x, y, z) {
		if (typeof x === 'object') { z = x.z; y = x.y; x = x.x; }
		const e = this.e;
		return new Vec3(
			e[0] * x + e[4] * y + e[8] * z + e[12],
			e[1] * x + e[5] * y + e[9] * z + e[13],
			e[2] * x + e[6] * y + e[10] * z + e[14]
		);
	}
	decompose() {
		const e = this.e;
		let sx = Math.hypot(e[0], e[1], e[2]);
		const sy = Math.hypot(e[4], e[5], e[6]);
		const sz = Math.hypot(e[8], e[9], e[10]);
		if (this.determinant() < 0) sx = -sx;
		const m = new Mat4(this);
		const invSx = 1 / sx, invSy = 1 / sy, invSz = 1 / sz;
		for (let i = 0; i < 4; i++) { m.e[i] *= invSx; m.e[i + 4] *= invSy; m.e[i + 8] *= invSz; }
		return { pos: [e[12], e[13], e[14]], quat: quatFromRotationMatrix(m), scale: [sx, sy, sz] };
	}
	static compose(pos, quat, scale) {
		const m = Mat4.fromQuaternion(quat);
		const e = m.e;
		for (let i = 0; i < 4; i++) { e[i] *= scale[0]; e[i + 4] *= scale[1]; e[i + 8] *= scale[2]; }
		e[12] = pos[0]; e[13] = pos[1]; e[14] = pos[2];
		return m;
	}
	static fromQuaternion(q) {
		const [x, y, z, w] = q;
		const m = new Mat4();
		const e = m.e;
		const x2 = x + x, y2 = y + y, z2 = z + z;
		const xx = x * x2, xy = x * y2, xz = x * z2;
		const yy = y * y2, yz = y * z2, zz = z * z2;
		const wx = w * x2, wy = w * y2, wz = w * z2;
		e[0] = 1 - (yy + zz); e[4] = xy - wz; e[8] = xz + wy;
		e[1] = xy + wz; e[5] = 1 - (xx + zz); e[9] = yz - wx;
		e[2] = xz - wy; e[6] = yz + wx; e[10] = 1 - (xx + yy);
		return m;
	}
}

export function quatFromRotationMatrix(m) {
	const te = m.e;
	const m11 = te[0], m12 = te[4], m13 = te[8];
	const m21 = te[1], m22 = te[5], m23 = te[9];
	const m31 = te[2], m32 = te[6], m33 = te[10];
	const trace = m11 + m22 + m33;
	let x, y, z, w;
	if (trace > 0) {
		const s = 0.5 / Math.sqrt(trace + 1.0);
		w = 0.25 / s; x = (m32 - m23) * s; y = (m13 - m31) * s; z = (m21 - m12) * s;
	} else if (m11 > m22 && m11 > m33) {
		const s = 2.0 * Math.sqrt(1.0 + m11 - m22 - m33);
		w = (m32 - m23) / s; x = 0.25 * s; y = (m12 + m21) / s; z = (m13 + m31) / s;
	} else if (m22 > m33) {
		const s = 2.0 * Math.sqrt(1.0 + m22 - m11 - m33);
		w = (m13 - m31) / s; x = (m12 + m21) / s; y = 0.25 * s; z = (m23 + m32) / s;
	} else {
		const s = 2.0 * Math.sqrt(1.0 + m33 - m11 - m22);
		w = (m21 - m12) / s; x = (m13 + m31) / s; y = (m23 + m32) / s; z = 0.25 * s;
	}
	return [x, y, z, w];
}

export function quatSlerp(a, b, t) {
	let ax = a[0], ay = a[1], az = a[2], aw = a[3];
	let bx = b[0], by = b[1], bz = b[2], bw = b[3];
	let cos = ax * bx + ay * by + az * bz + aw * bw;
	if (cos < 0) { cos = -cos; bx = -bx; by = -by; bz = -bz; bw = -bw; }
	if (cos > 0.9995) {
		const x = ax + (bx - ax) * t, y = ay + (by - ay) * t, z = az + (bz - az) * t, w = aw + (bw - aw) * t;
		const len = Math.hypot(x, y, z, w) || 1;
		return [x / len, y / len, z / len, w / len];
	}
	const angle = Math.acos(Math.min(1, Math.max(-1, cos)));
	const sin = Math.sin(angle);
	const w1 = Math.sin((1 - t) * angle) / sin, w2 = Math.sin(t * angle) / sin;
	return [ax * w1 + bx * w2, ay * w1 + by * w2, az * w1 + bz * w2, aw * w1 + bw * w2];
}

export function blend(a, b, t, x, y, z) {
	if (t === 0) return a;
	if (t === 1) return b;
	const pa = a.transformPoint(x, y, z), pb = b.transformPoint(x, y, z);
	const pivot = pa.lerp(pb, t);
	const da = a.decompose(), db = b.decompose();
	const q = quatSlerp(da.quat, db.quat, t);
	const sa = da.scale, sb = db.scale;
	const scale = [sa[0] + (sb[0] - sa[0]) * t, sa[1] + (sb[1] - sa[1]) * t, sa[2] + (sb[2] - sa[2]) * t];
	const m = Mat4.compose([pivot.x, pivot.y, pivot.z], q, scale);
	return m.translate(-x, -y, -z);
}

function point(m, x, y, z) { return m.transformPoint(x, y, z); }

export class MedicalMotion {
	constructor(model, id, t, slim = false, sleeve = true) {
		this.model = model;
		this.id = id || '';
		this.t = t;
		const padding = sleeve ? 0.25 : 0;
		this.height = ((slim ? 1.5 : 2) + padding) * ARM_SCALE / 16;
		this.depth = (2 + padding) * ARM_SCALE / 16;
		this.forearm = new Mat4().setTranslation(-0.068, -0.175, -0.71)
			.rotateY(36 * DEG).rotateZ(18 * DEG).rotateX(14 * DEG);
		this.item = new Mat4();
		this.props = new Map();
		this.bands = [];
		this.operating = null;
		this.supporting = null;
		switch (model) {
			case 'injector': case 'blister': case 'salve': doseMotion(this); break;
			case 'strap': case 'splint': fixationMotion(this); break;
			case 'wrap': case 'surgery': case 'pouch': dressingMotion(this); break;
			// Unknown / new model names fall back to the generic hold instead of
			// throwing, so preview and export stay usable (this.fallback marks it).
			default: genericMotion(this); this.fallback = true; break;
		}
		if (this.supporting == null) this.supporting = new Mat4(this.forearm).translate(WRIST, 0, 0);
	}
	grip(end, yaw, down, roll) {
		this.operating = new Mat4().setTranslation(end.x + 0.023, end.y, end.z - 0.068)
			.rotateY((yaw - 81) * DEG).rotateZ(-down * DEG).rotateX(roll * DEG);
	}
	support(end, yaw, down, roll) {
		this.supporting = new Mat4().setTranslation(end.x, end.y, end.z)
			.rotateY((90 - yaw) * DEG).rotateZ(down * DEG).rotateX(roll * DEG);
	}
	prop(name, placement) { this.props.set(name, placement); }
	cuff(centerX, width, fraction) {
		if (fraction > 0) this.bands.push({ start: centerX, width, pitch: 0, turns: Math.min(1, fraction), tail: null });
	}
}

function doseMotion(f) {
	switch (f.model) {
		case 'injector': inject(f); break;
		case 'blister': tablet(f); break;
		case 'salve': balm(f); break;
	}
}

function inject(f) {
	const t = f.t;
	const pull = ease(t, .14, .238);
	const turn = ease(t, .245, .391);
	const aim = ease(t, .257, .382);
	const pin = ease(t, .376, .432) - ease(t, .737, .809);
	const push = ease(t, .45, .695);
	const away = ease(t, .794, .936);
	const manual = f.id === 'morphine';
	const click = manual ? 0 : ease(t, .428, .458) - ease(t, .458, .52);
	f.forearm.setTranslation(-.055 - .12 * away, -.239 - .012 * pin - .009 * click - .06 * away, -.707)
		.rotateY(36 * DEG).rotateZ(14 * DEG).rotateX(16 * DEG);
	const tip = new Vec3(.014 + .062 * pull, -.18 + .074 * pull, -.655)
		.lerp(point(f.forearm, -.039, f.height, .026), aim)
		.add(.344 * away, -.106 * away, -.046 * away);
	const tilt = 26 + 14 * pull - (manual ? 10 : 18) * aim + 22 * away;
	f.item.setTranslation(tip.x, tip.y, tip.z).rotateZ(-tilt * DEG).rotateX((6 + 7 * aim) * DEG)
		.rotateY((165 + 15 * pull - 12 * away) * DEG)
		.translate(0, .097 * aim - .113 * pin, 0).scale(.0225, .0225, .0225).translate(0, -1, 0);
	f.grip(point(f.item, -1.6, (manual ? 10.9 : 9.7) - .8 * push, -.69),
		54 + 6 * aim, tilt + 5, -13 + 21 * pull - 14 * aim + 9 * push);
	if (turn < 1) {
		const cap = point(f.item, .95 + 2.3 * ease(t, .23, .307), 2.5 - 3.7 * pull, -.48);
		f.support(cap.lerp(point(f.forearm, WRIST, 0, 0), turn), 40 + 14 * turn, 29 - 15 * turn, -19 + 35 * turn);
	}
}

function tablet(f) {
	const t = f.t;
	const brace = ease(t, .097, .31);
	const press = ease(t, .317, .432) - ease(t, .432, .51);
	const clear = ease(t, .534, .722);
	const mouth = ease(t, .561, .778) - ease(t, .824, .97);
	const arc = 4 * mouth * (1 - mouth);
	const lower = ease(t, .827, .97);
	const catchAt = new Vec3(-.041, -.19, -.638);
	f.item.setTranslation(catchAt.x, catchAt.y, catchAt.z)
		.translate(.115 * (1 - brace) + .171 * clear, .054 * (1 - brace) - .015 * press - .061 * clear, -.06 * clear)
		.rotateZ((-9 + 9 * brace - 11 * press + 24 * clear) * DEG)
		.rotateX((32 - 24 * brace + 27 * clear) * DEG).rotateY(180 * DEG)
		.scale(.022, .022, .022).translate(-3, -.45, 2);
	f.grip(point(f.item, -4.7, 2.85, -.6), 43 + 12 * brace, 21 - 9 * press, 13 - 24 * press + 26 * clear);
	const palm = catchAt.add(-.145 * (1 - brace) - .053 * arc + .037 * mouth - .108 * lower,
		-.07 * (1 - brace) + .026 * mouth + .025 * arc - .063 * lower, .476 * mouth);
	f.forearm.setTranslation(palm.x, palm.y, palm.z).rotateY((43 + 10 * mouth) * DEG)
		.rotateZ((4 + 22 * mouth) * DEG).rotateX((6 + 23 * mouth) * DEG)
		.translate(-.121, -f.height - .01, 0);
	if (t >= .47) {
		const pill = point(f.item, 3, 1.9, -2).lerp(palm, ease(t, .47, .532));
		f.prop('press', new Mat4().setTranslation(pill.x, pill.y, pill.z).rotateX((8 + 37 * mouth) * DEG)
			.rotateY(180 * DEG).scale(.022 * (1 - .999 * ease(t, .764, .8)), .022 * (1 - .999 * ease(t, .764, .8)), .022 * (1 - .999 * ease(t, .764, .8))).translate(-3, -3.5, 2));
	}
}

function balm(f) {
	const t = f.t;
	const twist = ease(t, .17, .292) - ease(t, .84, .923);
	const tight = f.id === 'golden_star_balm' ? ease(t, .105, .16) - ease(t, .16, .217) : 0;
	const slide = ease(t, .36, .424) - ease(t, .742, .8);
	const park = ease(t, .402, .463) - ease(t, .692, .749);
	const dip = ease(t, .445, .505) - ease(t, .696, .745);
	const wipe = ease(t, .531, .625) - ease(t, .685, .735);
	const across = ease(t, .615, .671);
	f.forearm.setTranslation(-.085 - .057 * wipe, -.275 - .055 * wipe - .012 * tight, -.674)
		.rotateY(24 * DEG).rotateZ((7 - 5 * tight) * DEG).rotateX((17 + 7 * twist) * DEG);
	f.item.set(f.forearm).translate(-.024, f.height, 0).rotateY(180 * DEG).scale(.021, .021, .021).translate(0, -2, 0);
	const lift = .9 * ease(t, .185, .295) + 2.7 * ease(t, .295, .36)
		- .9 * ease(t, .69, .8) - 2 * ease(t, .8, .855) - .7 * ease(t, .855, .925);
	const lidY = 7 + lift - (5 + lift) * park;
	if (t >= .36 && t <= .80) {
		f.prop('lid', new Mat4(f.item).translate(-8.7 * slide, lidY, 0)
			.rotateY((-92 + 9 * ease(t, .71, .8)) * DEG).translate(0, -7, 0));
	}
	const hand = point(f.item, -3.6 - 8.7 * slide, lidY + 1.6, -1);
	hand.lerp(point(f.item, 1.6 - 3.2 * ease(t, .49, .55), 7 + f.height / .021, -.65), dip)
		.lerp(new Vec3(.054 - .105 * across, -.168, -.197), wipe);
	f.grip(hand, 47 + 13 * twist + 13 * dip, 21 - 18 * dip + 11 * wipe, 21 * tight - 47 * twist + 32 * dip + 23 * wipe);
}

function fixationMotion(f) {
	if (f.model === 'strap') tourniquet(f); else splint(f);
}

function tourniquet(f) {
	const t = f.t;
	const loose = 1 - ease(t, .07, .23);
	const draw = ease(t, .22, .405) - ease(t, .405, .48);
	const lever = ease(t, .397, .47) - ease(t, .78, .85);
	const regrip = ease(t, .565, .643);
	const turn = ease(t, .432, .56) - regrip + ease(t, .643, .78);
	const lift = 4 * regrip * (1 - regrip);
	const lock = ease(t, .785, .837) - ease(t, .84, .91);
	const reach = f.id === 'esmarch' ? 1.25 : 1;
	f.forearm.translate(-.034 * draw * reach, -.012 * lock, -.024 * draw)
		.rotateX((12 * loose - 9 * draw * reach + 7 * turn + 4 * lock) * DEG);
	f.cuff(-.04, .084, ease(t, .16, .39));
	f.item.set(f.forearm).translate(-.04 + .115 * loose, f.height + .002 + .064 * loose, .062 * loose)
		.rotateY((-90 + 27 * loose) * DEG).scale(.0195, .0195, .0195).translate(0, -4, 0);
	const fold = ease(t, .14, .245) - ease(t, .25, .4);
	const length = 2.7 + 3.4 * ease(t, .14, .30) + 1.3 * ease(t, .30, .405)
		- 3.3 * ease(t, .405, .46) - 1.4 * ease(t, .815, .875);
	const angle = (-53 * fold - 12 * ease(t, .26, .395) + 12 * ease(t, .78, .835)) * DEG;
	const sin = Math.sin(angle), cos = Math.cos(angle);
	const hand = point(f.item, 5 + length * cos + sin, 7.9 + length * sin - cos, -.45);
	const sweep = Math.sin(Math.PI * turn);
	const rod = point(f.item, 4.8 - 6.5 * turn, 11.5 + 2.5 * lift, -1 - 3.4 * sweep);
	const away = ease(t, .862, .982);
	hand.lerp(rod, lever).add(.016 + .025 * lever + .17 * away, .008 - .07 * away, .008 + .08 * away);
	f.grip(hand, 49 - 14 * draw + 9 * sweep, 22 + 13 * lever - 5 * draw, -24 * fold + 14 * draw + lever * (33 - 69 * turn) - 15 * lock);
}

function splint(f) {
	const t = f.t;
	const open = ease(t, .137, .225) - ease(t, .48, .62);
	const loose = 1 - ease(t, .226, .412);
	const edge = ease(t, .202, .337) - ease(t, .45, .594);
	const snap = ease(t, .554, .645) - ease(t, .65, .704);
	const raise = ease(t, .697, .754) - ease(t, .754, .799);
	const tap = ease(t, .76, .8) - ease(t, .8, .84);
	const away = ease(t, .848, .982);
	const tilt = f.id === 'alu_splint' ? 32 : f.id === 'tigzresq' ? 14 : 22;
	f.forearm.translate(-.022 * edge, -.011 * snap, -.018 * tap - .014 * snap)
		.rotateX((-12 + tilt * loose - 6 * edge + 5 * snap) * DEG);
	f.item.set(f.forearm).translate(-.038 + .085 * loose, .068 * loose, f.depth + .025 + .08 * loose)
		.rotateX(-tilt * loose * DEG).rotateZ(-18 * loose * DEG)
		.rotateY(180 * DEG).scale(.022, .022, .022).translate(0, -8, 0);
	f.cuff(-.134, .041, ease(t, .35, .506));
	f.cuff(.058, .041, ease(t, .46, .64));
	const hand = point(f.item, -1.55, 12.4 + 1.1 * open - .25 * tap, -1.7);
	hand.lerp(point(f.item, -6.6, 8.9, -.95), edge)
		.add(.011 + .045 * raise + .18 * away, .042 * raise - .085 * away, .058 * raise + .09 * away);
	f.grip(hand, 44 + 11 * edge - 9 * open, 26 - 11 * edge + 6 * snap, -16 + 37 * open + 13 * edge - 9 * snap + 12 * raise);
}

function dressingMotion(f) {
	const t = f.t;
	if (f.model === 'wrap') {
		if (f.id === 'calok_b') compress(f); else wind(f, t, false, 1);
		return;
	}
	const surgery = f.model === 'surgery';
	const tool = surgery ? windowF(t, .177, .258, .477, .553) : 0;
	const dressing = surgery ? windowF(t, .58, .645, .848, .905) : windowF(t, .335, .49, .69, .79);
	const working = tool + dressing;
	const torque = surgery ? dressing * (beatDressing(t, .683) - beatDressing(t, .772)) : 0;
	f.forearm.rotateX((8 * torque - 5 * tool) * DEG);
	const open = surgery ? windowF(t, .065, .142, .865, .946) : windowF(t, .12, .265, .8, .922);
	f.item.setTranslation(-.025 - .195 * working, -.155 - .61 * working, -.75 + .045 * working)
		.rotateZ((-6 + 9 * open - 11 * working) * DEG)
		.rotateX((12 + 13 * open) * DEG).rotateY(166 * DEG).scale(.024, .024, .024).translate(0, -8, 0);
	const reach = new Mat4(f.item).translateLocal(.195 * working, .61 * working, 0);
	const left = point(reach, 6.6, 6, -.8);
	f.support(left, 41, 26, 0);
	f.supporting = blend(f.supporting, new Mat4(f.forearm).translate(WRIST, 0, 0), working, 0, 0, 0);
	const hand = point(reach, -6 + open, 10 + 2 * open, -3 + 3 * open);
	if (surgery && t < .558) {
		forceps(f, hand, reach, tool);
	} else if (surgery) {
		const draw = windowF(t, .56, .604, .877, .92);
		const inBag = new Mat4(reach).translate(0, 6 * draw, 0);
		const roll = wind(f, (t - .598) / .27, true, dressing);
		const held = blend(inBag, roll, dressing, 0, 7.5, 0);
		f.prop('bandage', held);
		const pickup = point(inBag, -1.6, 9.8, 0);
		if (dressing < 1) {
			const gripOld = f.operating;
			f.grip(hand.lerp(pickup, draw), 40, 23, -8);
			f.operating = blend(f.operating, gripOld, dressing, 0, 0, 0);
		}
	} else {
		const draw = windowF(t, .268, .385, .733, .81);
		const inBag = new Mat4(reach).translate(0, 6 * draw, 0);
		const pressure = windowF(t, .474, .543, .564, .6) + windowF(t, .596, .638, .665, .71);
		const pad = new Mat4(f.forearm).translate(.048 - .093 * ease(t, .48, .69), f.height + .065 - .04 * pressure, .015)
			.rotateX(-90 * DEG).rotateZ(-9 * DEG).scale(.028, .028, .028).translate(0, -7.5, 0);
		const held = blend(inBag, pad, dressing, 0, 7.5, 0);
		f.prop('supply', held);
		hand.lerp(point(held, -1.4, 9.9, 0), draw)
			.lerp(point(f.forearm, .074, f.height + .131 - .043 * pressure, .028), dressing);
		f.grip(hand, 39 + 10 * dressing, 23 - 15 * dressing, -17 * pressure);
	}
}

function forceps(f, hand, from, out) {
	const t = f.t;
	const lift = windowF(t, .135, .196, .521, .556);
	const pinch = windowF(t, .26, .297, .31, .343) + windowF(t, .345, .375, .39, .416)
		+ windowF(t, .418, .45, .465, .498);
	const pull = windowF(t, .301, .337, .345, .37) + windowF(t, .38, .409, .419, .449);
	const along = -.04 + .042 * ease(t, .315, .361) + .038 * ease(t, .394, .44);
	const tip = point(f.forearm, along, f.height + .044 - .048 * pinch + .022 * pull, .036);
	const toolM = new Mat4().setTranslation(tip.x, tip.y, tip.z).rotateZ((-37 + 12 * pinch - 8 * pull) * DEG)
		.rotateX(9 * DEG).rotateY((166 - 14 * pull) * DEG).scale(.039, .039, .039).translate(0, -3.2, -1.75);
	const pickup = new Mat4(from).translate(0, 7 * lift, 0);
	const held = blend(pickup, toolM, out, 0, 6, 1.75);
	f.prop('tool', held);
	const reach = windowF(t, .107, .15, .519, .555);
	hand.lerp(point(held, -1.25, 9, 1.75), reach);
	f.grip(hand, 38 + 14 * out, 23 - 12 * out, 7 * pinch - 12 * pull);
}

function wind(f, t, surgery, out) {
	const turns = 1.07 * ease(t, .164, .524) + 1.08 * ease(t, .466, .82);
	const start = .067, pitch = -.068;
	const angle = turns * Math.PI * 2;
	const approach = ease(t, .045, .189);
	const tear = ease(t, .795, .88);
	const press = windowF(t, .832, .902, .931, .997);
	const radius = .2 + .068 * (1 - approach) + .023 * windowF(t, .46, .5, .53, .56);
	const y = Math.cos(angle), z = Math.sin(angle);
	const center = new Vec3(start + pitch * turns + .073 * (1 - approach) + .17 * tear,
		y * radius - z * .125 + .043 * tear, z * radius + y * .125);
	center.lerp(new Vec3(-.036, f.height + .055, .093), press);
	if (out > 0 && t > .074) {
		const free = ease(t, .074, .16) * (1 - ease(t, .824, .875));
		const tail = free > 0 ? new Vec3(center.x, center.y, center.z).lerp(new Vec3(start + pitch * turns, f.height, 0), 1 - free) : null;
		f.bands.push({ start, width: .111, pitch, turns, tail });
	}
	const roll = new Mat4(f.forearm).translate(center.x, center.y, center.z).rotateZ(-90 * DEG);
	if (surgery) roll.rotateY(angle * 2).scale(.025, .023, .043);
	else roll.scale(.0138, .0138, .0138);
	roll.translate(0, -7.5, 0);
	const hand = point(f.forearm, center.x + .075, center.y, center.z);
	f.grip(hand, 57 - 9 * z, 21 + 12 * y - 10 * press, -15 * z + 12 * press);
	if (!surgery) f.item.set(roll);
	return roll;
}

function compress(f) {
	const t = f.t;
	const settle = windowF(t, .18, .37, .75, .88);
	const push = windowF(t, .35, .45, .51, .59) + windowF(t, .59, .665, .735, .805);
	f.item.set(f.forearm).translate(.125 * (1 - settle), f.height + .17 - .11 * settle - .017 * push, 0)
		.rotateY(166 * DEG).rotateX((16 * (1 - settle)) * DEG).scale(.0108, .0108, .0108).translate(0, -7.5, 0);
	f.grip(point(f.item, -5, 12, -1).add(.028, .015, -.008), 44 + 9 * settle, 22 - 12 * push, -10 * push);
}

// Generic two-handed hold for models without a hand-ported Java motion (new or
// unknown model names). Keeps preview, camera presets and key baking usable
// with the same pose source instead of failing; artists can borrow a closer
// Java motion family in the plugin panel or bake this pose into custom keys.
function genericMotion(f) {
	const t = f.t;
	const lift = ease(t, .1, .32) * (1 - ease(t, .78, .94));
	const away = ease(t, .86, .99);
	const sway = Math.sin(t * Math.PI * 2);
	f.forearm.setTranslation(-.064 - .012 * sway - .05 * away, -.256 + .024 * lift - .075 * away, -.69)
		.rotateY((33 + 5 * sway) * DEG).rotateZ(13 * DEG).rotateX((13 + 9 * lift) * DEG);
	f.item.set(f.forearm).translate(-.02, f.height, 0).rotateY(166 * DEG)
		.scale(.022, .022, .022).translate(0, -5, 0);
	f.grip(point(f.item, -2.1, 7.2, -.6).add(.014 * away, -.06 * away, .01 * away),
		45 + 6 * sway, 21 - 9 * lift, -7);
	if (t < .84) {
		f.support(point(f.item, 3.4, 6.4, -.4), 40 - 4 * lift, 25 - 10 * lift, -12);
	}
}
