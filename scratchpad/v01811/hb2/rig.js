// Shared maths for the Hulkbuster V2 clips: easing, keyed values, module flights, leg IK, damped knocks.
'use strict';
const cl = (v, a = 0, b = 1) => Math.max(a, Math.min(b, v));
const E = {
	lin: u => u, in: u => u * u, in3: u => u * u * u, out: u => 1 - (1 - u) * (1 - u), out3: u => 1 - Math.pow(1 - u, 3), io: u => u * u * (3 - 2 * u),
	io5: u => u * u * u * (u * (u * 6 - 15) + 10), back: u => { const c = 1.4; return 1 + (c + 1) * Math.pow(u - 1, 3) + c * Math.pow(u - 1, 2); },
};
// key(t, [[t0, v0], [t1, v1, ease], ...]) : numbers or arrays, held outside
function key(t, ks) {
	if (t <= ks[0][0]) return ks[0][1]; for (let i = 1; i < ks.length; i++) if (t < ks[i][0]) { const [a, va] = ks[i - 1], [b, vb, e] = ks[i], u = (E[e] || E.io)((t - a) / (b - a)); return Array.isArray(va) ? va.map((v, j) => v + (vb[j] - v) * u) : va + (vb - va) * u; }
	return ks[ks.length - 1][1];
}
// a knock at time t0: rises in `rise` ticks, then a damped swing back (peak ~1)
const knock = (t, t0, per = 12, dec = 0.22, rise = 1.5) => { const d = t - t0; if (d <= 0) return 0; if (d < rise) return E.out(d / rise); return Math.cos((d - rise) / per * Math.PI * 2) * Math.exp(-(d - rise) * dec); };
// a module: hidden until launch, from -> hover (eased out), hover -> 0 (rammed home), then still
function fly(t, launch, hover, dock, from, hov, o = {}) {
	if (t < launch) return null;
	if (t >= dock) return [0, 0, 0];
	if (t < hover) { const u = (E[o.a] || E.out3)((t - launch) / (hover - launch)); return from.map((v, i) => v + (hov[i] - v) * u); }
	const u = (E[o.b] || E.in)((t - hover) / (dock - hover)); return hov.map(v => v * (1 - u));
}
const L1 = 10.4, L2 = 18.2, LEG = 28.2; // hip-knee, knee-ankle, and the hip's height over the ankle standing
// ankle target relative to the hip pivot: z (+ back), y (down, positive) -> [thighX, shinX, footX]; footPitch = extra toe pitch (+ = toe down)
function leg(z, y, footPitch = 0) {
	const d = cl(Math.hypot(z, y), 3, L1 + L2 - 0.02), k = Math.acos(cl((d * d - L1 * L1 - L2 * L2) / (2 * L1 * L2), -1, 1)), t = Math.atan2(z, y) - Math.atan2(L2 * Math.sin(k), L1 + L2 * Math.cos(k)), D = 180 / Math.PI;
	return [t * D, k * D, -(t + k) * D + footPitch];
}
module.exports = { cl, E, key, knock, fly, leg, LEG };
