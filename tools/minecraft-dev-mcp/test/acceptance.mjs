#!/usr/bin/env node
// End-to-end acceptance for minecraft-dev-mcp.
// Steps: background start -> wait main menu -> focus/restore -> capture main menu ->
// enter existing world "New World" via mouse -> wait world -> open inventory (E) ->
// capture inventory -> latest screenshot -> stop only owned process tree.
//
// Usage:
//   node tools/minecraft-dev-mcp/test/acceptance.mjs
//   node tools/minecraft-dev-mcp/test/acceptance.mjs --keep   (do not stop on success)
//   node tools/minecraft-dev-mcp/test/acceptance.mjs --f8     (also press F8 and check mod_latest)
import { spawn, spawnSync } from 'node:child_process';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const here = path.dirname(fileURLToPath(import.meta.url));
const toolDir = path.resolve(here, '..');
const workspace = path.resolve(toolDir, '..', '..');
const serverPath = path.join(toolDir, 'server.mjs');
const runtimeDir = path.join(toolDir, '.runtime');
const shotsDir = path.join(runtimeDir, 'screenshots');
const helperPath = path.join(toolDir, 'bin', 'Win32Helper.exe');
fs.mkdirSync(shotsDir, { recursive: true });

const argv = process.argv.slice(2);
const keepRunning = argv.includes('--keep');
const testF8 = argv.includes('--f8');
// Background mode is the default: the client window is hidden, input is posted with
// PostMessage and screenshots use PrintWindow, so the user's foreground app is never disturbed.
const background = !argv.includes('--foreground');

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));
const stamp = () => {
  const d = new Date();
  const p = (n, w = 2) => String(n).padStart(w, '0');
  return `${d.getFullYear()}${p(d.getMonth() + 1)}${p(d.getDate())}-${p(d.getHours())}${p(d.getMinutes())}${p(d.getSeconds())}`;
};

function listJavaProcesses() {
  const ps = spawnSync('powershell.exe', [
    '-NoProfile', '-Command',
    "Get-CimInstance Win32_Process -Filter \"Name like 'java%'\" | Select-Object ProcessId,Name,CreationDate | ConvertTo-Json -Compress",
  ], { encoding: 'utf8', windowsHide: true, timeout: 30000 });
  const text = (ps.stdout || '').trim();
  if (!text) return [];
  try {
    const parsed = JSON.parse(text);
    return Array.isArray(parsed) ? parsed : [parsed];
  } catch {
    return [];
  }
}

function helperCall(payload) {
  const res = spawnSync(helperPath, [], {
    input: JSON.stringify(payload),
    encoding: 'utf8',
    windowsHide: true,
    timeout: 30000,
  });
  const line = (res.stdout || '').trim().split(/\r?\n/).filter(Boolean).pop();
  return line ? JSON.parse(line) : { ok: false, error_code: 'HELPER_NO_OUTPUT' };
}

function pngInfo(file) {
  const buf = fs.readFileSync(file);
  const sig = [0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a];
  for (let i = 0; i < sig.length; i++) if (buf[i] !== sig[i]) throw new Error(`Not a PNG: ${file}`);
  return { path: file, width: buf.readUInt32BE(16), height: buf.readUInt32BE(20), size_bytes: buf.length };
}

// ---------------------------------------------------------------- MCP client
const child = spawn(process.execPath, [serverPath], { stdio: ['pipe', 'pipe', 'pipe'], windowsHide: true });
child.stderr.on('data', (d) => process.stderr.write(d));
let nextId = 1;
const pending = new Map();
let buffer = '';
child.stdout.on('data', (chunk) => {
  buffer += chunk.toString('utf8');
  let idx;
  while ((idx = buffer.indexOf('\n')) >= 0) {
    const line = buffer.slice(0, idx).trim();
    buffer = buffer.slice(idx + 1);
    if (!line) continue;
    let msg;
    try { msg = JSON.parse(line); } catch { continue; }
    if (msg.id !== undefined && pending.has(msg.id)) {
      const { resolve } = pending.get(msg.id);
      pending.delete(msg.id);
      resolve(msg);
    }
  }
});

function request(method, params, timeoutMs = 600000) {
  const id = nextId++;
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => {
      pending.delete(id);
      reject(new Error(`MCP timeout waiting for ${method} (id=${id})`));
    }, timeoutMs);
    pending.set(id, { resolve: (msg) => { clearTimeout(timer); resolve(msg); } });
    child.stdin.write(JSON.stringify({ jsonrpc: '2.0', id, method, params }) + '\n');
  });
}

async function callTool(name, args = {}) {
  const res = await request('tools/call', { name, arguments: args });
  if (res.error) throw new Error(`JSON-RPC error from ${name}: ${JSON.stringify(res.error)}`);
  const text = res.result?.content?.[0]?.text;
  let payload;
  try { payload = text ? JSON.parse(text) : res.result?.structuredContent; } catch { payload = { raw: text }; }
  return { isError: !!res.result?.isError, payload };
}

async function mustCall(name, args = {}) {
  const { isError, payload } = await callTool(name, args);
  if (isError || payload?.ok === false) {
    const err = new Error(`${name} failed: ${payload?.error_code || 'ERROR'} ${payload?.message || ''}`);
    err.payload = payload;
    throw err;
  }
  return payload;
}

// ---------------------------------------------------------------- acceptance
const results = {
  started_at: new Date().toISOString(),
  workspace,
  steps: {},
  screenshots: {},
  checks: {},
};
let started = false;
let exitCode = 0;

try {
  const init = await request('initialize', {
    protocolVersion: '2025-06-18',
    capabilities: {},
    clientInfo: { name: 'minecraft-dev-mcp-acceptance', version: '1.0.0' },
  });
  child.stdin.write(JSON.stringify({ jsonrpc: '2.0', method: 'notifications/initialized' }) + '\n');
  results.server = init.result?.serverInfo;

  const list = await request('tools/list', {});
  const toolNames = (list.result?.tools || []).map((t) => t.name);
  results.steps.tools_list = { count: toolNames.length, names: toolNames };
  const expectedTools = [
    'minecraft_dev_start', 'minecraft_window_state', 'minecraft_window_focus', 'minecraft_key',
    'minecraft_mouse', 'minecraft_wait_screen', 'minecraft_open_inventory', 'minecraft_screenshot',
    'minecraft_latest_screenshot', 'minecraft_dev_stop',
  ];
  const missing = expectedTools.filter((t) => !toolNames.includes(t));
  if (missing.length) throw new Error(`Missing tools: ${missing.join(', ')}`);
  console.log(`[1/10] tools/list ok (${toolNames.length} tools)`);

  // Clean any stale managed state first (does not touch unrelated instances).
  await callTool('minecraft_dev_stop', {});
  const optionsFile = path.join(workspace, 'run', 'options.txt');
  const optionsBefore = fs.existsSync(optionsFile) ? fs.readFileSync(optionsFile, 'utf8') : null;
  const preJava = listJavaProcesses();
  results.pre_existing_java = preJava;
  results.mode = background ? 'background' : 'foreground';
  console.log(`      mode: ${results.mode}; pre-existing java processes: ${preJava.map((p) => p.ProcessId).join(', ') || '(none)'}`);

  // 1. Start in background.
  const start = await mustCall('minecraft_dev_start', background ? { background: true } : {});
  started = true;
  results.steps.start = {
    log_path: start.log_path,
    minecraft_log: start.minecraft_log,
    pids: start.pids,
    elapsed_ms: start.elapsed_ms,
    background: start.background,
    hidden: start.hidden,
    options_backup: start.options_backup,
    window_state: start.window_state,
    processes: start.processes,
  };
  console.log(`[2/10] dev_start ok: pid=${start.pids.minecraft_pid} hidden=${start.hidden} log=${start.log_path}`);

  // 2. Wait main menu.
  const mainMenu = await mustCall('minecraft_wait_screen', { target: 'main_menu', timeout_ms: 180000 });
  results.steps.wait_main_menu = { elapsed_ms: mainMenu.elapsed_ms, log_state: mainMenu.log_state };
  console.log(`[3/10] main_menu ready in ${mainMenu.elapsed_ms}ms`);

  // 3. Locate window (background mode never activates it; foreground mode restores/focuses).
  let focus;
  if (background) {
    focus = await mustCall('minecraft_window_state', {});
    results.steps.window_state = {
      visible: focus.visible, minimized: focus.minimized, foreground: focus.foreground,
      window_rect: focus.window_rect, client_rect: focus.client_rect, dpi_scale: focus.dpi_scale, gui_scale: focus.gui_scale,
    };
    console.log(`[4/10] window located (background, no focus): visible=${focus.visible} foreground=${focus.foreground} client=${focus.client_rect.width}x${focus.client_rect.height}`);
  } else {
    focus = await mustCall('minecraft_window_focus', {});
    results.steps.focus = {
      focused: focus.focused, actions: focus.actions, restored: focus.restored, moved: focus.moved,
      window_rect: focus.window_rect, client_rect: focus.client_rect, dpi_scale: focus.dpi_scale, gui_scale: focus.gui_scale,
    };
    console.log(`[4/10] window focused: actions=${JSON.stringify(focus.actions)} client=${focus.client_rect.width}x${focus.client_rect.height}`);
  }

  // 4. Capture main menu.
  const mainShot = await mustCall('minecraft_screenshot', {
    filename: 'acceptance-main-menu.png', overwrite: true, background,
  });
  const mainInfo = pngInfo(mainShot.path);
  results.screenshots.main_menu = { ...mainInfo, capture_method: mainShot.capture_method, captured_rect: mainShot.captured_rect };
  console.log(`[5/10] main menu screenshot: ${mainInfo.path} (${mainInfo.width}x${mainInfo.height}, ${mainInfo.size_bytes} bytes, ${mainShot.capture_method})`);

  // 5. Enter world "New World" through the real UI (client coordinates at 854x480, GUI scale 2).
  const clientW = focus.client_rect.width;
  const clientH = focus.client_rect.height;
  const sx = clientW / 854;
  const sy = clientH / 480;
  const click = async (x, y, label) => {
    const res = await mustCall('minecraft_mouse', {
      x: Math.round(x * sx), y: Math.round(y * sy), space: 'client', button: 'left', action: 'click', hold_ms: 60, wait_ms: 0, background,
    });
    const where = background
      ? `client (${res.client_point?.x}, ${res.client_point?.y}) via PostMessage`
      : `screen (${res.screen_point.x}, ${res.screen_point.y}) via SendInput`;
    console.log(`      click ${label} at ${where}`);
    return res;
  };
  await click(427, 207, '单人游戏');
  await sleep(1200);
  const spShot = await mustCall('minecraft_screenshot', { filename: 'acceptance-singleplayer.png', overwrite: true, background });
  results.screenshots.singleplayer = pngInfo(spShot.path);
  await click(427, 136, 'New World entry');
  await sleep(500);
  await click(269, 396, '进入选中的世界');
  console.log('[6/10] clicked singleplayer -> New World -> play; waiting for world join...');

  const world = await mustCall('minecraft_wait_screen', { target: 'world', timeout_ms: 45000, background });
  results.steps.wait_world = { elapsed_ms: world.elapsed_ms, log_state: world.log_state, baseline_saved: world.baseline_saved };
  console.log(`[7/10] world joined in ${world.elapsed_ms}ms (baseline_saved=${world.baseline_saved})`);

  // 6. Open inventory (E) and capture.
  const inv = await mustCall('minecraft_open_inventory', { timeout_ms: 8000, background });
  const invInfo = pngInfo(inv.screenshot.path);
  results.steps.open_inventory = {
    elapsed_ms: inv.elapsed_ms, key_sent: inv.key_sent, diff: inv.diff, screenshot: inv.screenshot,
  };
  results.screenshots.inventory = invInfo;
  console.log(`[8/10] inventory opened: ${invInfo.path} (${invInfo.width}x${invInfo.height}, diff changed_ratio=${inv.diff.changed_ratio.toFixed(3)})`);

  // 7. Latest screenshot tool.
  const latest = await mustCall('minecraft_latest_screenshot', { source: 'tool' });
  results.steps.latest_screenshot = latest;
  console.log(`[9/10] latest tool screenshot: ${latest.path}`);

  if (testF8) {
    await mustCall('minecraft_key', { key: 'F8', action: 'press', hold_ms: 60, wait_ms: 0, background });
    let modLatest = null;
    for (let i = 0; i < 20; i++) {
      await sleep(300);
      const r = await callTool('minecraft_screenshot', { source: 'mod_latest' });
      if (!r.isError && r.payload?.ok) { modLatest = r.payload; break; }
    }
    if (!modLatest) throw new Error('F8 was pressed but no efb-ui-*.png appeared in run/screenshots');
    results.screenshots.mod_f8 = pngInfo(modLatest.path);
    console.log(`      F8 mod screenshot: ${modLatest.path}`);
  }

  // 8. Stop only owned process tree.
  const stop = await mustCall('minecraft_dev_stop', {});
  started = false;
  results.steps.stop = stop;
  console.log(`[10/10] dev_stop: terminated=${stop.terminated.length} skipped=${stop.skipped.length}`);

  // Checks after stop.
  const ownedPids = new Set((start.processes || []).map((p) => p.pid));
  const stillAlive = [];
  for (const pid of ownedPids) {
    const r = helperCall({ cmd: 'proc_get', pid });
    if (r.found) stillAlive.push(pid);
  }
  const postJava = listJavaProcesses();
  const preIds = new Set(preJava.map((p) => p.ProcessId));
  const preStillAlive = postJava.filter((p) => preIds.has(p.ProcessId)).map((p) => p.ProcessId);
  const preKilled = preJava.filter((p) => !postJava.some((q) => q.ProcessId === p.ProcessId)).map((p) => p.ProcessId);
  const optionsAfter = fs.existsSync(optionsFile) ? fs.readFileSync(optionsFile, 'utf8') : null;
  results.checks = {
    mode: results.mode,
    owned_pids_all_gone: stillAlive.length === 0,
    owned_pids_still_alive: stillAlive,
    pre_existing_java_pids: [...preIds],
    pre_existing_java_still_alive: preStillAlive,
    pre_existing_java_no_longer_running: preKilled,
    options_restored: optionsBefore === optionsAfter,
    main_menu_screenshot_exists: fs.existsSync(mainInfo.path),
    inventory_screenshot_exists: fs.existsSync(invInfo.path),
    inventory_diff_changed_ratio: inv.diff.changed_ratio,
  };
  if (stillAlive.length) throw new Error(`Owned processes still alive after stop: ${stillAlive.join(', ')}`);
  if (preKilled.length) throw new Error(`Pre-existing java processes were terminated: ${preKilled.join(', ')}`);
  if (optionsBefore !== optionsAfter) throw new Error('run/options.txt was not restored to its original content after stop');

  results.ok = true;
  results.finished_at = new Date().toISOString();
  console.log('\nACCEPTANCE PASSED');
  console.log(`main menu screenshot: ${mainInfo.path}`);
  console.log(`inventory screenshot: ${invInfo.path}`);
} catch (e) {
  exitCode = 1;
  results.ok = false;
  results.error = { message: e.message, payload: e.payload || null };
  results.finished_at = new Date().toISOString();
  console.error('\nACCEPTANCE FAILED:', e.message);
  if (e.payload) console.error(JSON.stringify(e.payload, null, 2).slice(0, 4000));
  if (started) {
    try {
      const failShot = await callTool('minecraft_screenshot', { filename: 'acceptance-failure.png', overwrite: true });
      if (!failShot.isError && failShot.payload?.path) {
        results.screenshots.failure = pngInfo(failShot.payload.path);
        console.error('failure screenshot:', failShot.payload.path);
      }
    } catch { /* ignore */ }
  }
} finally {
  if (started && !keepRunning) {
    try {
      const stop = await callTool('minecraft_dev_stop', {});
      results.cleanup_stop = stop.payload;
      console.error('cleanup: minecraft_dev_stop called');
    } catch (e) {
      console.error('cleanup stop failed:', e.message);
    }
  }
  try {
    const outFile = path.join(runtimeDir, `acceptance-${stamp()}.json`);
    fs.writeFileSync(outFile, JSON.stringify(results, null, 2));
    console.log(`result json: ${outFile}`);
  } catch { /* ignore */ }
  child.stdin.end();
  setTimeout(() => { try { child.kill(); } catch { /* ignore */ } process.exit(exitCode); }, 300).unref();
}
