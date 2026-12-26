// Loads everything, builds the scene's world, then renders stills or a whole video, frame by frame.
'use strict';
(async () => {
	const Q = new URLSearchParams(location.search), W = +Q.get('w') || 1920, H = +Q.get('h') || 1080, t0 = performance.now(), T = s => LOG(((performance.now() - t0) / 1000).toFixed(1) + 's ' + s);
	B = await (await fetch('/bundle')).json(); await loadFont(); await loadEntities(); T('assets');
	const R = new Renderer(W, H, +Q.get('ss') || 2), sc = SCENES[Q.get('scene')]; if (!sc) throw new Error('no scene ' + Q.get('scene'));
	const w = await sc.world(Q); T('world, ' + ST.str.length + ' states'); w.connect(); w.light(); T('light');
	const cv = document.createElement('canvas'); cv.width = W; cv.height = H; const x = cv.getContext('2d');
	const ctx = { R, w, W, H, x, d: new Draw(w), Q, T };
	ctx.mesh = (cx, cz) => { let top = 0; for (let z = cz * 16; z < Math.min(w.sz, cz * 16 + 16); z++) for (let q = cx * 16; q < Math.min(w.sx, cx * 16 + 16); q++) top = Math.max(top, w.top[z * w.sx + q]); R.chunk(cx + cz * w.cx, cx * 16, cz * 16, top, w.mesh(cx, cz, ctx.clip)); };
	ctx.meshAll = () => { for (let cz = 0; cz < w.cz; cz++) for (let cx = 0; cx < w.cx; cx++) ctx.mesh(cx, cz); let q = 0; for (const c of R.chunks.values()) for (const p of c.p) if (p) q += p.n; T('mesh ' + (q / 1e6).toFixed(2) + 'M quads'); };
	/** Applies block edits made since the last call: joins, relights and remeshes only what changed. */
	ctx.edit = () => { const e = w.track; if (!w.dirty.size) return; w.track = null; w.connect(Math.max(0, e[0] - 1), Math.max(0, e[1] - 1), Math.max(0, e[2] - 1), Math.min(w.sx - 1, e[3] + 1), Math.min(w.sy - 1, e[4] + 1), Math.min(w.sz - 1, e[5] + 1)); w.light(e[0], e[1], e[2], e[3], e[4], e[5]); const m = e[3] - e[0] > 40 ? 15 : 6; for (let cz = Math.max(0, (e[2] - m) >> 4); cz <= Math.min(w.cz - 1, (e[5] + m) >> 4); cz++) for (let cx = Math.max(0, (e[0] - m) >> 4); cx <= Math.min(w.cx - 1, (e[3] + m) >> 4); cx++) ctx.mesh(cx, cz); w.dirty.clear(); ctx.watch(); };
	ctx.watch = () => { w.track = [1e9, 1e9, 1e9, -1, -1, -1]; w.dirty.clear(); };
	ctx.show = (cam, env, focus, o = {}) => {        // draws the 3D picture into the 2D canvas
		const f = V.norm(V.sub(cam.at, cam.eye)); R.upload(0, ctx.d.f[0], ctx.d.n[0]); R.upload(1, ctx.d.f[1], ctx.d.n[1]); R.frame(cam, env, focus, o); x.drawImage(R.cv, 0, 0);
	};
	ctx.camera = (eye, at, fov = 60) => { const f = V.norm(V.sub(at, eye)), right = V.norm(V.cross(f, [0, 1, 0])); return { eye, at, fov, right, upv: V.cross(right, f) }; };
	if (sc.setup) await sc.setup(ctx); ctx.meshAll(); { const ims = await Promise.all(TEX.list.map(n => IMG('data:image/png;base64,' + B.tex[n]))); await R.textures(ims, ENT.images); } ctx.watch(); T('textures ' + TEX.list.length);
	ctx.retex = () => retex(); const nTex = TEX.list.length, post = (u, b) => fetch(u, { method: 'POST', body: b }), blob = (ty, q) => new Promise(r => cv.toBlob(r, ty, q));
	const retex = async () => { if (TEX.list.length !== ctx.nTex) { const ims = await Promise.all(TEX.list.map(n => IMG('data:image/png;base64,' + B.tex[n]))); await R.textures(ims, null); ctx.nTex = TEX.list.length; } }; ctx.nTex = nTex;
	if (sc.pictures) { const only = Q.get('only'); for (const [n, fn] of Object.entries(sc.pictures)) { if (only && !only.split(',').some(o => n.includes(o))) continue; x.clearRect(0, 0, W, H); ctx.d.begin(); await retex(); await fn(ctx); await post('/still?name=' + n + '.png', await blob('image/png')); } }
	if (sc.frame) {
		const fps = 30, N = Math.round(sc.length * fps), shots = Q.get('shots'); const want = shots ? new Set(shots.split(',').map(s => Math.min(N - 1, Math.round(+s * fps)))) : null; let last = want ? Math.max(...want) : N - 1;
		for (let i = 0; i <= last; i++) { const show = !want || want.has(i); ctx.d.begin(); if (sc.step) sc.step(ctx, i / fps, 1 / fps); if (!show && !sc.always) continue; if (!show) continue; await retex(); sc.frame(ctx, i / fps, 1 / fps); if (want) await post('/still?name=' + Q.get('scene') + '_' + (i / fps).toFixed(1).padStart(4, '0') + '.jpg', await blob('image/jpeg', .9)); else await post('/frame?fps=30&name=' + sc.file, await blob('image/jpeg', .95)); }
	}
	T('finished'); await post('/done', '');
})();
