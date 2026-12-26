#!/usr/bin/env node
// Local Windows Minecraft dev-client MCP server (stdio JSON-RPC, zero npm dependencies).
import fs from 'node:fs';
import path from 'node:path';
import { spawn, spawnSync } from 'node:child_process';
import readline from 'node:readline';
import { fileURLToPath } from 'node:url';

const __filename = fileURLToPath(import.meta.url);
const TOOL_DIR = path.dirname(__filename);
const RUNTIME_DIR = path.join(TOOL_DIR, '.runtime');
const LOGS_DIR = path.join(RUNTIME_DIR, 'logs');
const SHOTS_DIR = path.join(RUNTIME_DIR, 'screenshots');
const STATE_FILE = path.join(RUNTIME_DIR, 'state.json');
const BASELINE_FILE = path.join(RUNTIME_DIR, 'world-baseline.json');
const MCP_LOG = path.join(RUNTIME_DIR, 'mcp-server.log');
const HELPER = path.join(TOOL_DIR, 'bin', 'Win32Helper.exe');
const HELPER_SRC = path.join(TOOL_DIR, 'win32', 'Win32Helper.cs');
const INSTALL_PS1 = path.join(TOOL_DIR, 'install.ps1');

const DEFAULT_WORKSPACE = process.env.MINECRAFT_DEV_WORKSPACE || 'E:\\Dev\\MC\\Mods\\EscapeFromBlockov';
const DEFAULT_TITLE = process.env.MINECRAFT_DEV_TITLE || 'Minecraft NeoForge';
const SERVER_NAME = 'minecraft-dev-client-mcp';
const SERVER_VERSION = '1.0.0';

for (const dir of [RUNTIME_DIR, LOGS_DIR, SHOTS_DIR]) {
  fs.mkdirSync(dir, { recursive: true });
}

// ---------------------------------------------------------------------------- basic utils

function log(...args) {
  try {
    fs.appendFileSync(MCP_LOG, `[${new Date().toISOString()}] ${args.map(String).join(' ')}\n`);
  } catch {
    // ignore logging failures
  }
}

function appError(code, message, extra = {}) {
  const err = new Error(message);
  err.code = code;
  err.extra = extra;
  return err;
}

function sleep(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms));
}

function timestamp() {
  const d = new Date();
  const p = (n, w = 2) => String(n).padStart(w, '0');
  return `${d.getFullYear()}${p(d.getMonth() + 1)}${p(d.getDate())}-${p(d.getHours())}${p(d.getMinutes())}${p(d.getSeconds())}-${p(d.getMilliseconds(), 3)}`;
}

function clampInt(value, min, max, fallback) {
  const n = Number(value);
  if (!Number.isFinite(n)) return fallback;
  return Math.max(min, Math.min(max, Math.round(n)));
}

function readTextSafe(file) {
  try {
    return fs.readFileSync(file, 'utf8');
  } catch {
    return '';
  }
}

function tailLines(file, maxLines = 80, maxBytes = 512 * 1024) {
  try {
    const stat = fs.statSync(file);
    const start = Math.max(0, stat.size - maxBytes);
    const len = stat.size - start;
    if (len <= 0) return [];
    const fd = fs.openSync(file, 'r');
    const buf = Buffer.alloc(len);
    try {
      fs.readSync(fd, buf, 0, len, start);
    } finally {
      fs.closeSync(fd);
    }
    const lines = buf.toString('utf8').replace(/^\uFEFF/, '').split(/\r?\n/);
    while (lines.length && lines[lines.length - 1] === '') lines.pop();
    return lines.slice(-maxLines);
  } catch {
    return [];
  }
}

// ---------------------------------------------------------------------------- Win32 helper bridge

let helperReady = false;

function ensureHelper() {
  if (process.platform !== 'win32') {
    throw appError('UNSUPPORTED_PLATFORM', 'This tool only supports Windows.');
  }
  if (helperReady && fs.existsSync(HELPER)) return;
  let rebuild = !fs.existsSync(HELPER);
  if (!rebuild && fs.existsSync(HELPER_SRC)) {
    rebuild = fs.statSync(HELPER_SRC).mtimeMs > fs.statSync(HELPER).mtimeMs;
  }
  if (rebuild) {
    log('building Win32Helper.exe via install.ps1');
    const res = spawnSync('powershell.exe', ['-NoProfile', '-ExecutionPolicy', 'Bypass', '-File', INSTALL_PS1], {
      encoding: 'utf8',
      windowsHide: true,
      timeout: 120000,
    });
    log('install.ps1 status', res.status, res.stdout || '', res.stderr || '');
    if (res.status !== 0 || !fs.existsSync(HELPER)) {
      throw appError('HELPER_BUILD_FAILED', `Failed to build Win32Helper.exe: ${res.stderr || res.stdout || 'unknown error'}`);
    }
  }
  helperReady = true;
}

function runHelper(payload, timeoutMs = 30000) {
  ensureHelper();
  return new Promise((resolve, reject) => {
    let settled = false;
    const child = spawn(HELPER, [], { stdio: ['pipe', 'pipe', 'pipe'], windowsHide: true });
    let out = Buffer.alloc(0);
    let err = '';
    const timer = setTimeout(() => {
      if (settled) return;
      settled = true;
      try { child.kill(); } catch { /* ignore */ }
      reject(appError('HELPER_TIMEOUT', `Win32Helper timed out after ${timeoutMs}ms for command ${payload.cmd}`));
    }, timeoutMs);
    child.stdout.on('data', (d) => { out = Buffer.concat([out, d]); });
    child.stderr.on('data', (d) => { err += d.toString('utf8'); });
    child.on('error', (e) => {
      if (settled) return;
      settled = true;
      clearTimeout(timer);
      reject(appError('HELPER_SPAWN_FAILED', `Failed to launch Win32Helper: ${e.message}`));
    });
    child.on('close', (code) => {
      if (settled) return;
      settled = true;
      clearTimeout(timer);
      const text = out.toString('utf8').trim();
      if (!text) {
        reject(appError('HELPER_NO_OUTPUT', `Win32Helper exited (${code}) without output. stderr: ${err}`));
        return;
      }
      const lastLine = text.split(/\r?\n/).filter(Boolean).pop();
      try {
        resolve(JSON.parse(lastLine));
      } catch (e) {
        reject(appError('HELPER_BAD_OUTPUT', `Win32Helper returned invalid JSON: ${e.message}. raw=${text.slice(0, 500)}`));
      }
    });
    try {
      child.stdin.end(JSON.stringify(payload));
    } catch {
      // close handler will report
    }
  });
}

// ---------------------------------------------------------------------------- workspace / state

function resolveWorkspace(input) {
  const raw = typeof input === 'string' && input.trim() ? input.trim() : DEFAULT_WORKSPACE;
  const abs = path.resolve(raw);
  if (!fs.existsSync(abs) || !fs.statSync(abs).isDirectory()) {
    throw appError('WORKSPACE_INVALID', `Workspace directory does not exist: ${abs}`);
  }
  if (!fs.existsSync(path.join(abs, 'gradlew.bat'))) {
    throw appError('WORKSPACE_INVALID', `gradlew.bat was not found in workspace: ${abs}`);
  }
  return abs;
}

function readState() {
  try {
    const data = JSON.parse(fs.readFileSync(STATE_FILE, 'utf8'));
    return data && typeof data === 'object' ? data : null;
  } catch {
    return null;
  }
}

function writeState(state) {
  fs.mkdirSync(RUNTIME_DIR, { recursive: true });
  const tmp = `${STATE_FILE}.tmp`;
  fs.writeFileSync(tmp, JSON.stringify(state, null, 2));
  fs.renameSync(tmp, STATE_FILE);
}

function clearState() {
  try { fs.unlinkSync(STATE_FILE); } catch { /* ignore */ }
  try { fs.unlinkSync(BASELINE_FILE); } catch { /* ignore */ }
}

function stateWorkspace(state) {
  try {
    return resolveWorkspace(state?.workspace);
  } catch {
    return DEFAULT_WORKSPACE;
  }
}

function targetSelector(state, overrides = {}) {
  const workspace = overrides.workspace ? resolveWorkspace(overrides.workspace) : stateWorkspace(state);
  const selector = {
    workspace,
    title_contains: typeof overrides.title_contains === 'string' && overrides.title_contains
      ? overrides.title_contains
      : (state?.window_title_contains || DEFAULT_TITLE),
  };
  if (overrides.pid) selector.pid = Number(overrides.pid);
  else if (state?.minecraft_pid) selector.pid = Number(state.minecraft_pid);
  return selector;
}

function optionsFilePath(workspace) {
  return path.join(workspace, 'run', 'options.txt');
}

function disablePauseOnLostFocus(workspace) {
  const file = optionsFilePath(workspace);
  if (!fs.existsSync(file)) return null;
  const original = fs.readFileSync(file, 'utf8');
  let updated = original;
  if (/^pauseOnLostFocus:true\s*$/m.test(updated)) {
    updated = updated.replace(/^pauseOnLostFocus:true\s*$/m, 'pauseOnLostFocus:false');
  } else if (/^pauseOnLostFocus:false\s*$/m.test(updated)) {
    return null;
  } else {
    updated = updated.replace(/\s*$/, '\n') + 'pauseOnLostFocus:false\n';
  }
  if (updated === original) return null;
  const backup = path.join(RUNTIME_DIR, `options-backup-${timestamp()}.txt`);
  fs.writeFileSync(backup, original);
  fs.writeFileSync(file, updated);
  return { backup, file };
}

function restoreOptionsBackup(workspace, backup) {
  if (!backup) return false;
  try {
    if (!fs.existsSync(backup)) return false;
    const file = optionsFilePath(workspace);
    fs.writeFileSync(file, fs.readFileSync(backup));
    fs.unlinkSync(backup);
    return true;
  } catch (e) {
    log('restoreOptionsBackup failed', e.message);
    return false;
  }
}

function readGuiScale(workspace) {
  try {
    const text = fs.readFileSync(path.join(workspace, 'run', 'options.txt'), 'utf8');
    const m = text.match(/^guiScale:(\d+)/m);
    if (m) {
      const v = Number(m[1]);
      return v === 0 ? 'auto' : v;
    }
  } catch { /* ignore */ }
  return null;
}

function makeBaseResult(res, state, workspace) {
  const out = {
    ok: res.ok === undefined ? !!res.window_found : !!res.ok,
    window_found: !!res.window_found,
    managed: !!state,
  };
  if (res.error_code) out.error_code = res.error_code;
  if (res.message) out.message = res.message;
  if (res.process_exists !== undefined) out.process_exists = !!res.process_exists;
  if (res.window) Object.assign(out, res.window);
  if (res.screen) out.screen = res.screen;
  out.dpi_scale = res.dpi_scale !== undefined ? res.dpi_scale : (res.screen ? res.screen.dpi_scale : null);
  out.gui_scale = readGuiScale(workspace);
  if (res.candidates) out.candidates = res.candidates;
  for (const key of ['sent', 'focused', 'moved', 'restored', 'actions']) {
    if (res[key] !== undefined) out[key] = res[key];
  }
  if (res.window_rect && !out.window_rect) out.window_rect = res.window_rect;
  if (res.client_rect && !out.client_rect) out.client_rect = res.client_rect;
  if (state) {
    out.managed_pids = {
      root_pid: state.root_pid ?? null,
      gradle_pid: state.gradle_pid ?? null,
      minecraft_pid: state.minecraft_pid ?? null,
    };
    if (state.start_log) out.start_log = state.start_log;
    if (state.minecraft_log) out.minecraft_log = state.minecraft_log;
  }
  return out;
}

function errorResult(payload) {
  return { error: true, payload };
}

function okResult(payload) {
  return { error: false, payload };
}

// ---------------------------------------------------------------------------- process ownership

function addTracked(state, proc, role) {
  if (!proc || !proc.pid) return;
  const entry = {
    pid: proc.pid,
    name: proc.name || proc.process_name || '',
    creation_date: proc.creation_date || '',
    role,
  };
  state.processes = Array.isArray(state.processes) ? state.processes : [];
  const existing = state.processes.find((p) => p.pid === entry.pid);
  if (existing) {
    if (!existing.creation_date && entry.creation_date) existing.creation_date = entry.creation_date;
    if (!existing.name && entry.name) existing.name = entry.name;
    if (entry.role === 'minecraft') existing.role = 'minecraft';
    return;
  }
  state.processes.push(entry);
}

function collectTrackedEntries(state) {
  const map = new Map();
  const add = (pid, name, creation, role) => {
    const p = Number(pid);
    if (!p) return;
    const existing = map.get(p) || { pid: p, name: name || '', creation_date: creation || '', role: role || 'child' };
    if (name) existing.name = name;
    if (creation) existing.creation_date = creation;
    if (role === 'minecraft' || role === 'gradle' || role === 'root') existing.role = role;
    map.set(p, existing);
  };
  for (const p of state?.processes || []) add(p.pid, p.name, p.creation_date, p.role);
  add(state?.minecraft_pid, state?.minecraft_name, state?.minecraft_creation_date, 'minecraft');
  add(state?.gradle_pid, state?.gradle_name, state?.gradle_creation_date, 'gradle');
  add(state?.root_pid, state?.root_name, state?.root_creation_date, 'root');
  const priority = { minecraft: 0, gradle: 1, root: 2, child: 3 };
  return [...map.values()].sort((a, b) => (priority[a.role] ?? 3) - (priority[b.role] ?? 3));
}

async function stateAlive(state) {
  const entries = collectTrackedEntries(state);
  for (const e of entries) {
    const res = await runHelper({ cmd: 'proc_get', pid: e.pid }, 15000).catch(() => null);
    if (res?.found && res.process) {
      if (!e.creation_date || res.process.creation_date === e.creation_date) return true;
    }
  }
  return false;
}

// ---------------------------------------------------------------------------- log / screen detection

function latestLogPath(workspace) {
  return path.join(workspace, 'run', 'logs', 'latest.log');
}

function analyzeLog(workspace) {
  const text = readTextSafe(latestLogPath(workspace));
  const resourceReady = /Sound engine started/i.test(text) && /textures\/atlas\/gui\.png-atlas/i.test(text);
  const entityAnimationsLoaded = /Loaded \d+ entity animations/i.test(text);
  const joinRe = /(joined the game|logged in with entity id)/gi;
  const leaveRe = /(left the game|Stopping singleplayer server|Stopping server)/gi;
  let lastJoin = -1;
  let lastLeave = -1;
  let m;
  while ((m = joinRe.exec(text))) lastJoin = m.index;
  while ((m = leaveRe.exec(text))) lastLeave = m.index;
  const worldActive = lastJoin >= 0 && lastJoin > lastLeave;
  const logSize = text.length;
  const windowMtime = (() => {
    try { return fs.statSync(latestLogPath(workspace)).mtimeMs; } catch { return null; }
  })();
  return {
    log_path: latestLogPath(workspace),
    log_size_chars: logSize,
    log_mtime_ms: windowMtime,
    resource_ready: resourceReady,
    entity_animations_loaded: entityAnimationsLoaded,
    world_active: worldActive,
    last_join_marker: lastJoin >= 0 ? text.slice(Math.max(0, lastJoin - 60), lastJoin + 80).split(/\r?\n/).pop().trim() : null,
    last_leave_marker: lastLeave >= 0 ? text.slice(Math.max(0, lastLeave - 60), lastLeave + 80).split(/\r?\n/).pop().trim() : null,
  };
}

function saveBaseline(workspace, grid) {
  try {
    fs.writeFileSync(BASELINE_FILE, JSON.stringify({
      workspace: workspace.toLowerCase(),
      cols: grid.cols,
      rows: grid.rows,
      cells: grid.cells,
      avg_brightness: grid.avg_brightness,
      captured_at: new Date().toISOString(),
    }));
  } catch (e) {
    log('saveBaseline failed', e.message);
  }
}

function loadBaseline(workspace) {
  try {
    const b = JSON.parse(fs.readFileSync(BASELINE_FILE, 'utf8'));
    if (b.workspace !== workspace.toLowerCase()) return null;
    if (!Array.isArray(b.cells)) return null;
    return b;
  } catch {
    return null;
  }
}

function diffGrids(a, b) {
  if (!a || !b || !Array.isArray(a.cells) || !Array.isArray(b.cells) || a.cells.length !== b.cells.length) return null;
  let changed = 0;
  let sum = 0;
  let max = 0;
  for (let i = 0; i < a.cells.length; i++) {
    const ca = a.cells[i];
    const cb = b.cells[i];
    const ar = (ca >> 16) & 255, ag = (ca >> 8) & 255, ab = ca & 255;
    const br = (cb >> 16) & 255, bg = (cb >> 8) & 255, bb = cb & 255;
    const dr = Math.abs(ar - br), dg = Math.abs(ag - bg), db = Math.abs(ab - bb);
    const d = Math.max(dr, dg, db);
    const avg = (dr + dg + db) / 3;
    if (d > 24) changed++;
    sum += avg;
    if (avg > max) max = avg;
  }
  return {
    cells: a.cells.length,
    changed_cells: changed,
    changed_ratio: changed / a.cells.length,
    mean_abs_diff: Number((sum / a.cells.length).toFixed(3)),
    max_abs_diff: Number(max.toFixed(3)),
  };
}

function isInventoryDiff(diff) {
  if (!diff) return false;
  return diff.changed_ratio >= 0.15 || diff.mean_abs_diff >= 5.0;
}

// ---------------------------------------------------------------------------- PNG / screenshots

function readPngMetadata(file) {
  const abs = path.resolve(file);
  const stat = fs.statSync(abs);
  const fd = fs.openSync(abs, 'r');
  const buf = Buffer.alloc(24);
  try {
    fs.readSync(fd, buf, 0, 24, 0);
  } finally {
    fs.closeSync(fd);
  }
  const sig = [0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a];
  for (let i = 0; i < sig.length; i++) {
    if (buf[i] !== sig[i]) throw appError('INVALID_PNG', `File is not a valid PNG: ${abs}`);
  }
  const width = buf.readUInt32BE(16);
  const height = buf.readUInt32BE(20);
  return { path: abs, width, height, size_bytes: stat.size, mtime_ms: stat.mtimeMs };
}

function listModScreenshots(workspace) {
  const dir = path.join(workspace, 'run', 'screenshots');
  let names = [];
  try {
    names = fs.readdirSync(dir);
  } catch {
    return [];
  }
  const files = [];
  for (const name of names) {
    if (!/^efb-ui-.*\.png$/i.test(name)) continue;
    const abs = path.join(dir, name);
    try {
      const stat = fs.statSync(abs);
      if (stat.isFile()) files.push({ path: abs, name, mtimeMs: stat.mtimeMs });
    } catch { /* ignore */ }
  }
  files.sort((a, b) => (b.mtimeMs - a.mtimeMs) || b.name.localeCompare(a.name));
  return files;
}

function latestModScreenshot(workspace) {
  const files = listModScreenshots(workspace);
  return files.length ? files[0].path : null;
}

function listToolScreenshots() {
  let names = [];
  try { names = fs.readdirSync(SHOTS_DIR); } catch { return []; }
  const files = [];
  for (const name of names) {
    if (!/\.png$/i.test(name)) continue;
    const abs = path.join(SHOTS_DIR, name);
    try {
      const stat = fs.statSync(abs);
      if (stat.isFile()) files.push({ path: abs, name, mtimeMs: stat.mtimeMs });
    } catch { /* ignore */ }
  }
  files.sort((a, b) => (b.mtimeMs - a.mtimeMs) || b.name.localeCompare(a.name));
  return files;
}

function resolveOutputPath(filename, defaultPrefix) {
  const name = typeof filename === 'string' && filename.trim() ? filename.trim() : `${defaultPrefix}-${timestamp()}.png`;
  const withExt = /\.png$/i.test(name) ? name : `${name}.png`;
  return path.isAbsolute(withExt) ? path.resolve(withExt) : path.join(SHOTS_DIR, withExt);
}

function normalizeCrop(crop) {
  if (crop === undefined || crop === null) return undefined;
  if (typeof crop !== 'object') throw appError('BAD_REQUEST', 'crop must be an object {x,y,width,height}');
  const out = {
    x: clampInt(crop.x, 0, 100000, 0),
    y: clampInt(crop.y, 0, 100000, 0),
    width: clampInt(crop.width, 1, 100000, 0),
    height: clampInt(crop.height, 1, 100000, 0),
  };
  if (out.width <= 0 || out.height <= 0) throw appError('BAD_REQUEST', 'crop.width and crop.height must be positive integers');
  return out;
}

// ---------------------------------------------------------------------------- start / stop handlers

let startInProgress = false;

function quoteCmdArg(arg) {
  const s = String(arg);
  if (s.length === 0) return '""';
  if (!/[\s"&|<>^()]/.test(s)) return s;
  // Windows cmd/batch friendly quoting.
  return '"' + s.replace(/"/g, '""') + '"';
}

function isMcProcess(proc) {
  const name = proc.name || '';
  if (!/^javaw?\.exe$/i.test(name)) return false;
  const cmd = proc.command_line || '';
  if (/GradleWrapperMain|GradleDaemon|gradle-launcher|org\.gradle\.launcher/i.test(cmd)) return false;
  return /net\.neoforged\.devlaunch\.Main|cpw\.mods\.bootstraplauncher\.BootstrapLauncher|-Dfml\.modFolders=/i.test(cmd);
}

function classifyProcRole(proc, rootPid, mcPid) {
  if (proc.pid === mcPid || isMcProcess(proc)) return 'minecraft';
  const cmd = proc.command_line || '';
  if (/GradleWrapperMain|GradleDaemon|gradle-launcher|org\.gradle\.launcher/i.test(cmd)) return 'gradle';
  if (proc.pid === rootPid) return 'root';
  return 'child';
}

async function handleDevStart(args) {
  if (startInProgress) throw appError('START_IN_PROGRESS', 'Another minecraft_dev_start is already in progress.');
  startInProgress = true;
  try {
    const workspace = resolveWorkspace(args.workspace);
    const titleContains = typeof args.window_title_contains === 'string' && args.window_title_contains.trim()
      ? args.window_title_contains.trim()
      : DEFAULT_TITLE;
    const timeoutMs = clampInt(args.wait_window_timeout_ms, 1000, 3600000, 300000);
    let launchArgs = args.launch_args;
    if (typeof launchArgs === 'string') {
      launchArgs = launchArgs.trim().split(/\s+/).filter(Boolean);
    }
    if (!Array.isArray(launchArgs) || launchArgs.length === 0) launchArgs = ['runClient', '--no-daemon'];
    launchArgs = launchArgs.map((a) => String(a));
    const background = args.background === true;
    const disablePause = args.disable_pause_on_lost_focus === true || background;

    const previous = readState();
    if (previous) {
      if (await stateAlive(previous)) {
        throw appError('ALREADY_RUNNING', 'This MCP tool already manages a running Minecraft dev client. Call minecraft_dev_stop first.', {
          state: previous,
        });
      }
      if (previous.options_backup) restoreOptionsBackup(previous.workspace || workspace, previous.options_backup);
      clearState();
    }

    let optionsBackup = null;
    if (disablePause) {
      const mod = disablePauseOnLostFocus(workspace);
      if (mod) optionsBackup = mod.backup;
    }
    let previousForegroundHwnd = 0;
    if (background) {
      const fg = await runHelper({ cmd: 'foreground' }, 10000).catch(() => null);
      if (fg && fg.ok) previousForegroundHwnd = Number(fg.hwnd) || 0;
    }

    const logPath = path.join(LOGS_DIR, `start-${timestamp()}.log`);
    const cmdLine = ['gradlew.bat', ...launchArgs].map(quoteCmdArg).join(' ');
    const header = [
      `# EFB Minecraft dev-client start log`,
      `# time: ${new Date().toISOString()}`,
      `# workspace: ${workspace}`,
      `# command: cmd.exe /d /s /c ${cmdLine}`,
      '',
    ].join('\n');
    fs.writeFileSync(logPath, header);
    const logFd = fs.openSync(logPath, 'a');
    let child;
    try {
      // Do NOT use detached:true here: on Windows it creates the child with
      // DETACHED_PROCESS, which makes the Java/Gradle child processes drop their
      // inherited stdout/stderr handles (the start log stays empty). A hidden
      // non-detached child keeps its log handles and still outlives this server.
      child = spawn('cmd.exe', ['/d', '/s', '/c', cmdLine], {
        cwd: workspace,
        detached: false,
        windowsHide: true,
        stdio: ['ignore', logFd, logFd],
      });
    } finally {
      fs.closeSync(logFd);
    }
    child.unref();
    const rootPid = child.pid;
    if (!rootPid) {
      if (optionsBackup) restoreOptionsBackup(workspace, optionsBackup);
      throw appError('GRADLE_START_FAILED', 'Failed to spawn cmd.exe for gradlew.bat.', { log_path: logPath, log_tail: tailLines(logPath) });
    }

    const state = {
      workspace,
      window_title_contains: titleContains,
      launch_args: launchArgs,
      launch_command: cmdLine,
      background,
      options_backup: optionsBackup,
      previous_foreground_hwnd: previousForegroundHwnd,
      root_pid: rootPid,
      gradle_pid: null,
      minecraft_pid: null,
      processes: [],
      start_log: logPath,
      minecraft_log: latestLogPath(workspace),
      started_at: new Date().toISOString(),
      status: 'starting',
    };
    writeState(state);

    const startTime = Date.now();
    let windowRes = null;
    let mcPid = null;
    let failureCode = null;
    let failureMessage = null;
    let lastTree = [];
    let lastHelperState = null;

    while (Date.now() - startTime < timeoutMs) {
      await sleep(600);

      const treeRes = await runHelper({ cmd: 'proc_tree', pid: rootPid }, 15000).catch((e) => ({ ok: false, processes: [], error: e.message }));
      lastTree = Array.isArray(treeRes.processes) ? treeRes.processes : [];
      const rootProc = lastTree.find((p) => p.pid === rootPid);
      if (rootProc) {
        state.root_creation_date = rootProc.creation_date;
        state.root_name = rootProc.name;
        addTracked(state, rootProc, 'root');
      }
      const gradleProc = lastTree.find((p) => /GradleWrapperMain|GradleDaemon|gradle-launcher|org\.gradle\.launcher/i.test(p.command_line || ''));
      if (gradleProc) {
        state.gradle_pid = gradleProc.pid;
        state.gradle_creation_date = gradleProc.creation_date;
        state.gradle_name = gradleProc.name;
        addTracked(state, gradleProc, 'gradle');
      }
      for (const p of lastTree) {
        addTracked(state, p, classifyProcRole(p, rootPid, mcPid));
      }
      const mcProc = lastTree.find((p) => isMcProcess(p));
      if (mcProc) {
        mcPid = mcProc.pid;
        state.minecraft_pid = mcPid;
        state.minecraft_creation_date = mcProc.creation_date;
        state.minecraft_name = mcProc.name;
        addTracked(state, mcProc, 'minecraft');
      }

      // Try to locate the Minecraft window: first by discovered PID, then by workspace.
      const candidates = [];
      if (mcPid) candidates.push({ pid: mcPid, title_contains: titleContains });
      for (const p of lastTree) {
        if (p.pid !== rootPid && p.pid !== mcPid && isMcProcess(p)) candidates.push({ pid: p.pid, title_contains: titleContains });
      }
      let st = null;
      for (const sel of candidates) {
        const r = await runHelper({ cmd: 'state', ...sel }, 15000).catch(() => null);
        if (r && r.window_found) { st = r; if (r.window && r.window.pid) mcPid = r.window.pid; break; }
      }
      if (!st) {
        const r = await runHelper({ cmd: 'state', workspace, title_contains: titleContains }, 15000).catch(() => null);
        lastHelperState = r;
        if (r && r.window_found) {
          st = r;
          if (r.window && r.window.pid) mcPid = r.window.pid;
        }
      } else {
        lastHelperState = st;
      }

      if (st && st.window_found) {
        windowRes = st;
        state.minecraft_pid = mcPid || st.window.pid;
        if (mcPid) {
          const pg = await runHelper({ cmd: 'proc_get', pid: mcPid }, 15000).catch(() => null);
          if (pg?.found && pg.process) {
            state.minecraft_creation_date = pg.process.creation_date;
            state.minecraft_name = pg.process.name;
            addTracked(state, pg.process, 'minecraft');
          }
        }
        if (background) {
          // Restore a minimized/hidden GLFW window without activating it. PrintWindow
          // needs the window to have rendered at least once, and PostMessage works
          // without activation, so the user's foreground application is not disturbed.
          const restoreRes = await runHelper({ cmd: 'restore_background', pid: state.minecraft_pid, title_contains: titleContains }, 15000).catch(() => null);
          if (restoreRes && restoreRes.window) windowRes = restoreRes;
          // If Windows activated the game window on launch, hand focus back to the
          // window the user had before starting the background test client.
          if (previousForegroundHwnd && windowRes && windowRes.window) {
            const fgRes = await runHelper({
              cmd: 'restore_foreground',
              hwnd: previousForegroundHwnd,
              avoid_hwnd: windowRes.window.hwnd,
            }, 10000).catch(() => null);
            state.foreground_restored = !!(fgRes && fgRes.restored);
          }
        }
        writeState(state);
        break;
      }

      const startText = readTextSafe(logPath);
      if (/BUILD FAILED|FAILURE: Build failed with an exception|Could not find or load main class|Error: Could not find or load main class|Exception in thread/i.test(startText)) {
        failureCode = 'GRADLE_BUILD_FAILED';
        failureMessage = 'Gradle reported a build/launch failure before the Minecraft window appeared.';
        break;
      }
      const rootAlive = !!(rootProc && (await runHelper({ cmd: 'proc_get', pid: rootPid }, 15000).catch(() => null))?.found);
      if (!rootAlive && lastTree.length === 0 && Date.now() - startTime > 6000) {
        failureCode = 'PROCESS_EXITED';
        failureMessage = 'The gradlew.bat process exited before a Minecraft window appeared.';
        break;
      }
      writeState(state);
    }

    if (!windowRes) {
      state.status = 'failed';
      state.failure_code = failureCode || 'WINDOW_TIMEOUT';
      if (failureCode && failureCode !== 'WINDOW_TIMEOUT' && state.options_backup) {
        restoreOptionsBackup(workspace, state.options_backup);
        state.options_backup = null;
      }
      writeState(state);
      const err = appError(
        failureCode || 'WINDOW_TIMEOUT',
        failureCode
          ? failureMessage
          : `Minecraft window (title containing "${titleContains}") did not appear within ${timeoutMs}ms. Processes may still be starting; check logs or call minecraft_dev_stop.`,
        {
          workspace,
          log_path: logPath,
          start_log_tail: tailLines(logPath, 80),
          minecraft_log: latestLogPath(workspace),
          minecraft_log_tail: tailLines(latestLogPath(workspace), 60),
          elapsed_ms: Date.now() - startTime,
          processes: state.processes,
          window_state: lastHelperState ? makeBaseResult(lastHelperState, state, workspace) : null,
        }
      );
      throw err;
    }

    // Final process snapshot for ownership tracking.
    const finalTree = await runHelper({ cmd: 'proc_tree', pid: rootPid }, 15000).catch(() => ({ processes: [] }));
    for (const p of finalTree.processes || []) addTracked(state, p, classifyProcRole(p, rootPid, mcPid));
    if (mcPid) {
      const pg = await runHelper({ cmd: 'proc_get', pid: mcPid }, 15000).catch(() => null);
      if (pg?.found && pg.process) {
        state.minecraft_creation_date = pg.process.creation_date;
        state.minecraft_name = pg.process.name;
        addTracked(state, pg.process, 'minecraft');
      }
    }
    state.status = 'running';
    state.window_found_at = new Date().toISOString();
    writeState(state);

    const windowState = makeBaseResult(windowRes, state, workspace);
    return okResult({
      ok: true,
      workspace,
      background: state.background,
      hidden: !!state.hidden,
      options_backup: state.options_backup || null,
      launch_args: launchArgs,
      launch_command: cmdLine,
      log_path: logPath,
      minecraft_log: latestLogPath(workspace),
      elapsed_ms: Date.now() - startTime,
      pids: {
        root_pid: state.root_pid ?? null,
        gradle_pid: state.gradle_pid ?? null,
        minecraft_pid: state.minecraft_pid ?? null,
      },
      processes: state.processes,
      window_state: windowState,
      log_tail: tailLines(logPath, 20),
    });
  } finally {
    startInProgress = false;
  }
}

async function handleDevStop() {
  const state = readState();
  if (!state) {
    return okResult({ ok: true, stopped: false, message: 'No managed Minecraft dev client was started by this MCP tool.', terminated: [] });
  }
  const entries = collectTrackedEntries(state);
  const terminated = [];
  const skipped = [];
  for (const entry of entries) {
    let res;
    try {
      res = await runHelper({
        cmd: 'kill_tree',
        pid: entry.pid,
        expected_creation_date: entry.creation_date || '',
        expected_name: entry.name || '',
      }, 20000);
    } catch (e) {
      skipped.push({ pid: entry.pid, role: entry.role, reason: e.message });
      continue;
    }
    if (!res.ok) {
      skipped.push({ pid: entry.pid, role: entry.role, reason: res.message || res.error_code || 'helper_failed', error_code: res.error_code });
      continue;
    }
    if (res.already_gone) {
      skipped.push({ pid: entry.pid, role: entry.role, reason: 'already_gone' });
      continue;
    }
    for (const k of res.killed || []) terminated.push({ ...k, role: entry.role });
    if (res.remaining && res.remaining.length) {
      skipped.push({ pid: entry.pid, role: entry.role, reason: 'still_running', remaining: res.remaining });
    }
  }
  await sleep(300);
  const optionsRestored = state.options_backup
    ? restoreOptionsBackup(state.workspace || DEFAULT_WORKSPACE, state.options_backup)
    : false;
  clearState();
  return okResult({
    ok: true,
    stopped: terminated.length > 0,
    options_restored: optionsRestored,
    workspace: state.workspace,
    log_path: state.start_log || null,
    managed_pids: {
      root_pid: state.root_pid ?? null,
      gradle_pid: state.gradle_pid ?? null,
      minecraft_pid: state.minecraft_pid ?? null,
    },
    terminated,
    skipped,
    message: terminated.length > 0
      ? 'Stopped the process tree started by this MCP tool only.'
      : 'No tracked process was still running; state cleared.',
  });
}

// ---------------------------------------------------------------------------- window / input handlers

async function handleWindowState(args) {
  const state = readState();
  const selector = targetSelector(state, {
    workspace: args.workspace,
    title_contains: args.title_contains,
    pid: args.pid,
  });
  const ws = selector.workspace;
  const res = await runHelper({ cmd: 'state', ...selector }, 20000);
  const payload = makeBaseResult(res, state, ws);
  if (!res.window_found) {
    return errorResult({
      ...payload,
      ok: false,
      hint: res.process_exists
        ? 'Process exists but no visible Minecraft window was found yet; wait for loading or call minecraft_window_focus after the window appears.'
        : 'No managed Minecraft process/window is running. Start it with minecraft_dev_start or check the title/workspace.',
    });
  }
  return okResult(payload);
}

async function handleWindowFocus(args) {
  const state = readState();
  const selector = targetSelector(state, {
    workspace: args.workspace,
    title_contains: args.title_contains,
    pid: args.pid,
  });
  const ws = selector.workspace;
  const res = await runHelper({ cmd: 'focus', ...selector }, 25000);
  const payload = makeBaseResult(res, state, ws);
  if (!res.ok || !res.focused) {
    return errorResult({
      ...payload,
      ok: false,
      focused: !!res.focused,
      error_code: res.error_code || 'WINDOW_FOCUS_FAILED',
      message: res.message || 'Failed to restore/move/activate the Minecraft window.',
    });
  }
  return okResult(payload);
}

async function handleKey(args) {
  const key = typeof args.key === 'string' ? args.key.trim() : '';
  if (!key) throw appError('BAD_REQUEST', 'key is required (for example "E", "F8", "ESC", "ENTER").');
  const modifiers = Array.isArray(args.modifiers) ? args.modifiers.map(String) : [];
  const action = typeof args.action === 'string' ? args.action.toLowerCase() : 'press';
  if (!['press', 'down', 'up'].includes(action)) throw appError('BAD_REQUEST', 'action must be one of: press, down, up');
  const holdMs = clampInt(args.hold_ms, 0, 10000, 60);
  const waitMs = clampInt(args.wait_ms, 0, 120000, 0);
  const background = args.background === true;
  const state = readState();
  const selector = targetSelector(state, { workspace: args.workspace, title_contains: args.title_contains, pid: args.pid });
  const ws = selector.workspace;
  const res = await runHelper({
    cmd: 'send_key',
    ...selector,
    key,
    modifiers,
    action,
    hold_ms: holdMs,
    wait_ms: waitMs,
    background,
  }, 30000);
  const payload = makeBaseResult(res, state, ws);
  for (const k of ['sent', 'key', 'vk', 'action', 'modifiers', 'background', 'focused_before_send', 'send_input_count', 'post_message_count']) {
    if (res[k] !== undefined) payload[k] = res[k];
  }
  const lostFocus = !background && res.focused === false;
  if (!res.ok || !res.sent || lostFocus) {
    return errorResult({
      ...payload,
      ok: false,
      error_code: res.error_code || (lostFocus ? 'WINDOW_NOT_FOREGROUND' : 'KEY_SEND_FAILED'),
      message: res.message || (lostFocus
        ? 'Minecraft window lost foreground while sending keyboard input.'
        : 'Keyboard input was not sent.'),
    });
  }
  return okResult(payload);
}

async function handleMouse(args) {
  const state = readState();
  const selector = targetSelector(state, { workspace: args.workspace, title_contains: args.title_contains, pid: args.pid });
  const ws = selector.workspace;
  const x = Number.isFinite(Number(args.x)) ? Math.round(Number(args.x)) : NaN;
  const y = Number.isFinite(Number(args.y)) ? Math.round(Number(args.y)) : NaN;
  if (!Number.isFinite(x) || !Number.isFinite(y)) throw appError('BAD_REQUEST', 'x and y are required integer coordinates.');
  const space = typeof args.space === 'string' ? args.space.toLowerCase() : 'client';
  if (!['window', 'client', 'screen'].includes(space)) throw appError('BAD_REQUEST', 'space must be one of: window, client, screen');
  const button = typeof args.button === 'string' ? args.button.toLowerCase() : 'left';
  if (!['left', 'right', 'middle', 'none'].includes(button)) throw appError('BAD_REQUEST', 'button must be one of: left, right, middle, none');
  const action = typeof args.action === 'string' ? args.action.toLowerCase() : 'click';
  if (!['move', 'click', 'down', 'up'].includes(action)) throw appError('BAD_REQUEST', 'action must be one of: move, click, down, up');
  const holdMs = clampInt(args.hold_ms, 0, 10000, 50);
  const waitMs = clampInt(args.wait_ms, 0, 120000, 0);
  const background = args.background === true;
  const res = await runHelper({
    cmd: 'send_mouse',
    ...selector,
    x,
    y,
    space,
    button,
    action,
    hold_ms: holdMs,
    wait_ms: waitMs,
    background,
  }, 30000);
  const payload = makeBaseResult(res, state, ws);
  for (const k of ['sent', 'action', 'button', 'space', 'input', 'screen_point', 'window_rect', 'client_rect', 'background', 'focused_before_send', 'send_input_counts', 'cursor_pos', 'client_point', 'post_message_count']) {
    if (res[k] !== undefined) payload[k] = res[k];
  }
  const lostFocus = !background && res.focused === false;
  if (!res.ok || !res.sent || lostFocus) {
    return errorResult({
      ...payload,
      ok: false,
      error_code: res.error_code || (lostFocus ? 'WINDOW_NOT_FOREGROUND' : 'MOUSE_SEND_FAILED'),
      message: res.message || (lostFocus
        ? 'Minecraft window lost foreground while sending mouse input.'
        : 'Mouse input was not sent.'),
    });
  }
  return okResult(payload);
}

// ---------------------------------------------------------------------------- screen waiting / inventory

function normalizeScreenTarget(target) {
  const t = String(target || '').trim();
  const lower = t.toLowerCase();
  if (['main_menu', 'main-menu', 'title', 'title_screen', 'menu'].includes(lower)) return { kind: 'main_menu', raw: t };
  if (['world', 'in_world', 'in_game', 'game', 'gameplay', 'loaded', 'ingame'].includes(lower)) return { kind: 'world', raw: t };
  if (['inventory', 'inventory_screen', 'backpack', 'inventory_gui'].includes(lower)) return { kind: 'inventory', raw: t };
  return { kind: 'window_title', raw: t };
}

async function focusManaged(selector) {
  return runHelper({ cmd: 'focus', ...selector }, 25000).catch((e) => ({ ok: false, error_code: 'HELPER_ERROR', message: e.message }));
}

async function handleWaitScreen(args) {
  const rawTarget = typeof args.target === 'string' ? args.target.trim() : '';
  if (!rawTarget) throw appError('BAD_REQUEST', 'target is required (main_menu | world | inventory | or a window title substring).');
  const timeoutMs = clampInt(args.timeout_ms, 200, 3600000, 120000);
  const pollMs = clampInt(args.poll_interval_ms, 50, 10000, 400);
  const background = args.background === true;
  const state = readState();
  const ws = stateWorkspace(state);
  const target = normalizeScreenTarget(rawTarget);
  const start = Date.now();
  let lastSummary = null;
  let baseline = target.kind === 'inventory' ? loadBaseline(ws) : null;
  let mainMenuReadySince = 0;
  let worldReadySince = 0;
  const screenSettleMs = 1800;

  while (Date.now() - start < timeoutMs) {
    if (target.kind === 'window_title') {
      const res = await runHelper({
        cmd: 'state',
        workspace: ws,
        title_contains: target.raw,
        ...(state?.minecraft_pid ? { pid: state.minecraft_pid } : {}),
      }, 15000).catch((e) => ({ ok: false, window_found: false, error_code: 'HELPER_ERROR', message: e.message }));
      if (res.window_found) {
        return okResult({
          ok: true,
          target: rawTarget,
          elapsed_ms: Date.now() - start,
          window_state: makeBaseResult(res, state, ws),
        });
      }
      lastSummary = { reason: 'window_not_found', error_code: res.error_code || 'WINDOW_NOT_FOUND', message: res.message };
      await sleep(pollMs);
      continue;
    }

    const selector = targetSelector(state);
    let res = await runHelper({ cmd: 'state', ...selector }, 15000).catch((e) => ({ ok: false, window_found: false, error_code: 'HELPER_ERROR', message: e.message }));
    if (!res.window_found) {
      lastSummary = {
        reason: 'window_not_found',
        window_state: makeBaseResult(res, state, ws),
        log: analyzeLog(ws),
      };
      await sleep(pollMs);
      continue;
    }
    const log = analyzeLog(ws);

    if (target.kind === 'main_menu') {
      // "Sound engine started" + gui atlas appear while the Mojang loading overlay is
      // still on screen. The last loading log line is "Loaded N entity animations";
      // wait for that plus a short settle period so the main menu is actually rendered.
      const ready = log.resource_ready && log.entity_animations_loaded && !log.world_active;
      if (ready) {
        if (!mainMenuReadySince) mainMenuReadySince = Date.now();
        const settleRemaining = screenSettleMs - (Date.now() - mainMenuReadySince);
        if (settleRemaining <= 0) {
          return okResult({
            ok: true,
            target: 'main_menu',
            elapsed_ms: Date.now() - start,
            window_state: makeBaseResult(res, state, ws),
            log_state: log,
          });
        }
        lastSummary = {
          reason: 'settling_main_menu',
          settle_remaining_ms: settleRemaining,
          window_state: makeBaseResult(res, state, ws),
          log,
        };
      } else {
        mainMenuReadySince = 0;
        lastSummary = {
          reason: 'waiting_main_menu',
          ready: log.resource_ready,
          entity_animations_loaded: log.entity_animations_loaded,
          world_active: log.world_active,
          window_state: makeBaseResult(res, state, ws),
          log,
        };
      }
      await sleep(pollMs);
      continue;
    }

    if (target.kind === 'world') {
      if (log.world_active) {
        if (!worldReadySince) worldReadySince = Date.now();
        const settleRemaining = screenSettleMs - (Date.now() - worldReadySince);
        if (settleRemaining <= 0) {
          // Store a world baseline so inventory detection has a reference. In background
          // mode PrintWindow works even when the window is hidden/unfocused.
          if (background || (res.window && res.window.foreground)) {
            const g = await runHelper({ cmd: 'grid', ...selector, cols: 32, rows: 18, background }, 15000).catch(() => null);
            if (g && g.ok) saveBaseline(ws, g);
          }
          return okResult({
            ok: true,
            target: 'world',
            elapsed_ms: Date.now() - start,
            window_state: makeBaseResult(res, state, ws),
            log_state: log,
            baseline_saved: !!loadBaseline(ws),
          });
        }
        lastSummary = {
          reason: 'settling_world',
          settle_remaining_ms: settleRemaining,
          world_active: true,
          window_state: makeBaseResult(res, state, ws),
          log,
        };
      } else {
        worldReadySince = 0;
        lastSummary = {
          reason: 'waiting_world',
          world_active: false,
          window_state: makeBaseResult(res, state, ws),
          log,
        };
      }
      await sleep(pollMs);
      continue;
    }

    // inventory
    if (!log.world_active) {
      lastSummary = { reason: 'not_in_world_yet', window_state: makeBaseResult(res, state, ws), log };
      await sleep(pollMs);
      continue;
    }
    if (!background && !res.window.foreground) {
      const focused = await focusManaged(selector);
      if (!focused.ok || !focused.focused) {
        lastSummary = { reason: 'window_not_foreground', window_state: makeBaseResult(focused, state, ws) };
        await sleep(pollMs);
        continue;
      }
      res = focused;
    }
    const grid = await runHelper({ cmd: 'grid', ...selector, cols: 32, rows: 18, background }, 15000).catch((e) => ({ ok: false, error_code: 'HELPER_ERROR', message: e.message }));
    if (!grid.ok) {
      lastSummary = { reason: 'grid_failed', error_code: grid.error_code, message: grid.message, window_state: makeBaseResult(res, state, ws), log };
      await sleep(pollMs);
      continue;
    }
    if (!baseline) {
      saveBaseline(ws, grid);
      baseline = loadBaseline(ws);
      lastSummary = { reason: 'baseline_captured_waiting_for_change', window_state: makeBaseResult(res, state, ws), log };
      await sleep(pollMs);
      continue;
    }
    const diff = diffGrids(baseline, grid);
    lastSummary = {
      reason: 'waiting_inventory_change',
      diff,
      window_state: makeBaseResult(res, state, ws),
      log,
    };
    if (isInventoryDiff(diff)) {
      return okResult({
        ok: true,
        target: 'inventory',
        elapsed_ms: Date.now() - start,
        diff,
        window_state: makeBaseResult(res, state, ws),
        log_state: log,
      });
    }
    await sleep(pollMs);
  }

  return errorResult({
    ok: false,
    error_code: 'SCREEN_WAIT_TIMEOUT',
    message: `Timed out after ${timeoutMs}ms waiting for screen target "${rawTarget}".`,
    target: rawTarget,
    elapsed_ms: Date.now() - start,
    last_state: lastSummary,
    workspace: ws,
  });
}

async function handleOpenInventory(args) {
  const timeoutMs = clampInt(args.timeout_ms, 500, 120000, 8000);
  const pollMs = clampInt(args.poll_interval_ms, 50, 2000, 200);
  const background = args.background === true;
  const state = readState();
  const selector = targetSelector(state);
  const ws = selector.workspace;

  let res = await runHelper({ cmd: 'state', ...selector }, 15000).catch((e) => ({ ok: false, window_found: false, error_code: 'HELPER_ERROR', message: e.message }));
  if (!res.window_found) {
    return errorResult({
      ok: false,
      error_code: res.error_code || 'WINDOW_NOT_FOUND',
      message: res.message || 'Minecraft window was not found.',
      state: makeBaseResult(res, state, ws),
    });
  }
  const log = analyzeLog(ws);
  if (!log.world_active) {
    return errorResult({
      ok: false,
      error_code: 'NOT_IN_WORLD',
      message: 'Minecraft is not in a loaded world yet (no integrated-server join marker in run/logs/latest.log). No key was sent. Enter/create a world or launch with quickPlaySingleplayer, wait for target "world", then retry.',
      window_state: makeBaseResult(res, state, ws),
      log_state: log,
    });
  }

  let focused = res;
  if (!background) {
    focused = await focusManaged(selector);
    if (!focused.ok || !focused.focused) {
      return errorResult({
        ok: false,
        error_code: focused.error_code || 'WINDOW_NOT_FOREGROUND',
        message: focused.message || 'Minecraft window could not be restored/activated; no key was sent.',
        window_state: makeBaseResult(focused, state, ws),
        log_state: log,
      });
    }
  }

  const baselineGrid = await runHelper({ cmd: 'grid', ...selector, cols: 32, rows: 18, background }, 15000);
  if (!baselineGrid.ok) {
    return errorResult({
      ok: false,
      error_code: baselineGrid.error_code || 'BASELINE_CAPTURE_FAILED',
      message: baselineGrid.message || 'Failed to capture a baseline frame before opening inventory.',
      window_state: makeBaseResult(baselineGrid, state, ws),
    });
  }
  saveBaseline(ws, baselineGrid);

  const sendRes = await runHelper({ cmd: 'send_key', ...selector, key: 'E', modifiers: [], action: 'press', hold_ms: 60, wait_ms: 0, background }, 20000);
  const sendLostFocus = !background && sendRes.focused === false;
  if (!sendRes.ok || !sendRes.sent || sendLostFocus) {
    return errorResult({
      ok: false,
      error_code: sendRes.error_code || (sendLostFocus ? 'WINDOW_NOT_FOREGROUND' : 'KEY_SEND_FAILED'),
      message: sendRes.message || 'Failed to send E key to Minecraft.',
      window_state: makeBaseResult(sendRes, state, ws),
      log_state: analyzeLog(ws),
    });
  }

  const start = Date.now();
  let lastDiff = null;
  let lastGrid = null;
  while (Date.now() - start < timeoutMs) {
    await sleep(pollMs);
    const grid = await runHelper({ cmd: 'grid', ...selector, cols: 32, rows: 18, background }, 15000).catch((e) => ({ ok: false, error_code: 'HELPER_ERROR', message: e.message }));
    if (!grid.ok) {
      if (!background && grid.error_code === 'WINDOW_NOT_FOREGROUND') {
        const refocus = await focusManaged(selector);
        if (!refocus.ok || !refocus.focused) {
          return errorResult({
            ok: false,
            error_code: 'WINDOW_NOT_FOREGROUND',
            message: 'Focus was lost while waiting for the inventory screen and could not be restored.',
            window_state: makeBaseResult(refocus, state, ws),
          });
        }
        continue;
      }
      return errorResult({
        ok: false,
        error_code: grid.error_code || 'GRID_FAILED',
        message: grid.message || 'Failed to sample Minecraft window while waiting for inventory.',
        window_state: makeBaseResult(grid, state, ws),
        log_state: analyzeLog(ws),
      });
    }
    lastGrid = grid;
    lastDiff = diffGrids(baselineGrid, grid);
    if (isInventoryDiff(lastDiff)) {
      await sleep(250);
      const outPath = path.join(SHOTS_DIR, `inventory-${timestamp()}.png`);
      const shot = await runHelper({ cmd: 'screenshot', ...selector, output_path: outPath, overwrite: false, background }, 20000);
      if (!shot.ok) {
        return errorResult({
          ok: false,
          error_code: shot.error_code || 'SCREENSHOT_FAILED',
          message: shot.message || 'Inventory appeared, but screenshot capture failed.',
          diff: lastDiff,
          window_state: makeBaseResult(shot, state, ws),
        });
      }
      return okResult({
        ok: true,
        in_world: true,
        background,
        key_sent: 'E',
        elapsed_ms: Date.now() - start,
        diff: lastDiff,
        screenshot: {
          path: shot.path,
          width: shot.width,
          height: shot.height,
          size_bytes: shot.size_bytes,
          captured_rect: shot.captured_rect,
          capture_method: shot.capture_method,
        },
        window_state: makeBaseResult(shot, state, ws),
        log_state: analyzeLog(ws),
      });
    }
  }

  return errorResult({
    ok: false,
    error_code: 'INVENTORY_OPEN_TIMEOUT',
    message: `Sent E while in world, but the game window did not change enough to look like an opened inventory within ${timeoutMs}ms. The game may have another screen/chat open, the key may have been ignored, or the screen did not render.`,
    last_diff: lastDiff,
    key_sent: 'E',
    background,
    window_state: lastGrid ? makeBaseResult(lastGrid, state, ws) : makeBaseResult(focused, state, ws),
    log_state: analyzeLog(ws),
  });
}

// ---------------------------------------------------------------------------- screenshot handlers

async function handleScreenshot(args) {
  const source = typeof args.source === 'string' ? args.source.toLowerCase() : 'window';
  if (!['window', 'mod_latest'].includes(source)) throw appError('BAD_REQUEST', 'source must be one of: window, mod_latest');
  const crop = normalizeCrop(args.crop);
  const overwrite = args.overwrite === true;
  const background = args.background === true;
  const state = readState();
  const selector = targetSelector(state);
  const ws = selector.workspace;

  if (source === 'mod_latest') {
    const latest = latestModScreenshot(ws);
    if (!latest) {
      const st = await runHelper({ cmd: 'state', ...selector }, 15000).catch(() => null);
      return errorResult({
        ok: false,
        error_code: 'NO_MOD_SCREENSHOT',
        message: `No mod screenshot matching ${path.join(ws, 'run', 'screenshots')}\\efb-ui-*.png was found. Press F8 in the debug client first.`,
        window_state: st ? makeBaseResult(st, state, ws) : null,
      });
    }
    const originalMeta = readPngMetadata(latest);
    if (!args.filename && !crop) {
      return okResult({ ok: true, source: 'mod_latest', ...originalMeta, original_path: latest });
    }
    const outPath = resolveOutputPath(args.filename, 'mod-latest');
    if (fs.existsSync(outPath) && !overwrite) {
      return errorResult({
        ok: false,
        error_code: 'FILE_EXISTS',
        message: `Screenshot file already exists and overwrite=false: ${outPath}`,
        path: outPath,
      });
    }
    if (crop) {
      const cropped = await runHelper({
        cmd: 'crop',
        input_path: latest,
        output_path: outPath,
        crop,
        overwrite,
      }, 20000);
      if (!cropped.ok) {
        return errorResult({ ok: false, error_code: cropped.error_code || 'CROP_FAILED', message: cropped.message || 'Failed to crop screenshot.', ...(cropped) });
      }
      return okResult({ ok: true, source: 'mod_latest', ...cropped, original_path: latest, crop });
    }
    fs.copyFileSync(latest, outPath);
    return okResult({ ok: true, source: 'mod_latest', ...readPngMetadata(outPath), original_path: latest });
  }

  // source === window
  const outPath = resolveOutputPath(args.filename, 'window');
  if (fs.existsSync(outPath) && !overwrite) {
    return errorResult({
      ok: false,
      error_code: 'FILE_EXISTS',
      message: `Screenshot file already exists and overwrite=false: ${outPath}`,
      path: outPath,
    });
  }
  const res = await runHelper({
    cmd: 'screenshot',
    ...selector,
    output_path: outPath,
    overwrite,
    background,
    ...(crop ? { crop } : {}),
  }, 30000);
  const payload = makeBaseResult(res, state, ws);
  if (!res.ok) {
    return errorResult({
      ...payload,
      ok: false,
      error_code: res.error_code || 'SCREENSHOT_FAILED',
      message: res.message || 'Failed to capture the Minecraft window.',
    });
  }
  return okResult({
    ...payload,
    ok: true,
    source: 'window',
    background: res.background === true,
    path: res.path,
    width: res.width,
    height: res.height,
    size_bytes: res.size_bytes,
    captured_rect: res.captured_rect,
    capture_method: res.capture_method,
    ...(crop ? { crop } : {}),
  });
}

async function handleLatestScreenshot(args) {
  const state = readState();
  const ws = stateWorkspace(state);
  const source = typeof args.source === 'string' ? args.source.toLowerCase() : 'mod';
  if (!['mod', 'tool', 'any'].includes(source)) throw appError('BAD_REQUEST', 'source must be one of: mod, tool, any');
  const modPath = ['mod', 'any'].includes(source) ? latestModScreenshot(ws) : null;
  const toolList = ['tool', 'any'].includes(source) ? listToolScreenshots() : [];
  const toolPath = toolList.length ? toolList[0].path : null;
  let chosen = null;
  if (modPath && toolPath) {
    chosen = fs.statSync(modPath).mtimeMs >= fs.statSync(toolPath).mtimeMs ? { path: modPath, source: 'mod' } : { path: toolPath, source: 'tool' };
  } else if (modPath) chosen = { path: modPath, source: 'mod' };
  else if (toolPath) chosen = { path: toolPath, source: 'tool' };
  if (!chosen) {
    return errorResult({
      ok: false,
      error_code: 'NO_SCREENSHOT',
      message: source === 'mod'
        ? `No mod screenshot was found in ${path.join(ws, 'run', 'screenshots')}.`
        : `No screenshots were found (${source}).`,
      mod_screenshots_dir: path.join(ws, 'run', 'screenshots'),
      tool_screenshots_dir: SHOTS_DIR,
    });
  }
  const meta = readPngMetadata(chosen.path);
  return okResult({ ok: true, source: chosen.source, ...meta, mod_latest_path: modPath, tool_latest_path: toolPath });
}

// ---------------------------------------------------------------------------- tool definitions

const TOOLS = [
  {
    name: 'minecraft_dev_start',
    description: '在后台用 gradlew.bat 启动 Minecraft NeoForge 1.21.1 开发客户端（默认 runClient --no-daemon），记录本工具启动的进程树与日志，并等待 Minecraft 窗口出现。不阻塞 MCP 服务。',
    inputSchema: {
      type: 'object',
      properties: {
        workspace: { type: 'string', description: '工作区绝对路径，默认 ' + DEFAULT_WORKSPACE },
        launch_args: { type: 'array', items: { type: 'string' }, description: '传给 gradlew.bat 的参数，默认 ["runClient","--no-daemon"]' },
        wait_window_timeout_ms: { type: 'integer', description: '等待窗口出现的超时毫秒数，默认 300000' },
        window_title_contains: { type: 'string', description: '窗口标题匹配子串，默认 "' + DEFAULT_TITLE + '"' },
        background: { type: 'boolean', description: '后台测试模式：不激活窗口；临时把 run/options.txt 的 pauseOnLostFocus 改为 false（停止时恢复），若启动时窗口被系统激活则把焦点还给原窗口；配合 background:true 的输入/截图工具使用' },
        disable_pause_on_lost_focus: { type: 'boolean', description: '临时关闭 pauseOnLostFocus，停止时恢复原 options.txt' },
      },
    },
  },
  {
    name: 'minecraft_window_state',
    description: '查询本工具管理的 Minecraft 进程/窗口状态：是否存在、标题、窗口句柄、位置大小、客户区、是否最小化、是否位于屏幕外、屏幕分辨率、DPI 缩放、GUI 缩放。',
    inputSchema: {
      type: 'object',
      properties: {
        workspace: { type: 'string', description: '可选，覆盖工作区绝对路径' },
        title_contains: { type: 'string', description: '可选，覆盖窗口标题子串' },
        pid: { type: 'integer', description: '可选，指定 Minecraft 进程 PID（默认使用本工具记录的 PID）' },
      },
    },
  },
  {
    name: 'minecraft_window_focus',
    description: '查找 Minecraft 开发窗口；若最小化则恢复，若移出屏幕或超出工作区则移回可见区域，然后激活到前台并返回窗口矩形。',
    inputSchema: {
      type: 'object',
      properties: {
        workspace: { type: 'string' },
        title_contains: { type: 'string' },
        pid: { type: 'integer' },
      },
    },
  },
  {
    name: 'minecraft_key',
    description: '向 Minecraft 窗口发送键盘输入。默认通过 Windows SendInput 发送到已激活窗口；background=true 时用 PostMessage 直接发给窗口，不激活、不抢焦点。参数：按键名（如 E、F8、ESC、ENTER、W）、修饰键数组（ctrl/shift/alt）、动作（press/down/up）、hold_ms、wait_ms。',
    inputSchema: {
      type: 'object',
      properties: {
        key: { type: 'string', description: '按键名：A-Z、0-9、F1-F24、ENTER、ESC、SPACE、TAB、BACKSPACE、方向键等' },
        modifiers: { type: 'array', items: { type: 'string' }, description: '修饰键数组，如 ["ctrl","shift"]' },
        action: { type: 'string', enum: ['press', 'down', 'up'], description: '默认 press' },
        hold_ms: { type: 'integer', description: '按下保持时间，默认 60' },
        wait_ms: { type: 'integer', description: '发送后等待毫秒，默认 0' },
        background: { type: 'boolean', description: '后台模式：用 PostMessage 直接发给窗口，不激活窗口、不抢焦点' },
      },
      required: ['key'],
    },
  },
  {
    name: 'minecraft_mouse',
    description: '向 Minecraft 窗口发送鼠标移动/点击。默认通过 Windows SendInput 发送到已激活窗口；background=true 时用 PostMessage 发给客户区，不激活、不抢焦点。支持坐标空间 window（相对可见窗口左上角）、client（相对游戏客户区左上角，物理像素，Minecraft 自动应用 GUI 缩放）、screen（桌面物理像素）；只在目标窗口矩形内发送，不会点击其他窗口。',
    inputSchema: {
      type: 'object',
      properties: {
        x: { type: 'integer', description: '横坐标' },
        y: { type: 'integer', description: '纵坐标' },
        space: { type: 'string', enum: ['window', 'client', 'screen'], description: '坐标空间，默认 client' },
        button: { type: 'string', enum: ['left', 'right', 'middle', 'none'], description: '鼠标按钮，默认 left' },
        action: { type: 'string', enum: ['move', 'click', 'down', 'up'], description: '默认 click' },
        hold_ms: { type: 'integer', description: '点击按住时长，默认 50' },
        wait_ms: { type: 'integer', description: '发送后等待毫秒，默认 0' },
        background: { type: 'boolean', description: '后台模式：用 PostMessage 发给窗口客户区，不激活窗口、不抢焦点' },
      },
      required: ['x', 'y'],
    },
  },
  {
    name: 'minecraft_wait_screen',
    description: '轮询等待目标窗口标题或界面标识：target 可为 "main_menu"、"world"、"inventory" 或窗口标题子串。超时可配置。main_menu 等待资源加载完成（Sound engine + gui atlas + entity animations）并稳定 1.8s；world 等待日志出现加入世界标记并稳定 1.8s；inventory 通过世界基线帧与当前帧的窗口采样差异判断。background=true 时用 PrintWindow 采样，不激活窗口。',
    inputSchema: {
      type: 'object',
      properties: {
        target: { type: 'string', description: 'main_menu | world | inventory | 窗口标题子串' },
        timeout_ms: { type: 'integer', description: '超时毫秒，默认 120000' },
        poll_interval_ms: { type: 'integer', description: '轮询间隔毫秒，默认 400' },
        background: { type: 'boolean', description: '后台模式：inventory 判定用 PrintWindow 采样，不激活窗口' },
      },
      required: ['target'],
    },
  },
  {
    name: 'minecraft_open_inventory',
    description: '确认 Minecraft 已在世界内，向游戏发送 E 打开背包，等待窗口画面出现显著变化，截取背包界面窗口截图并返回截图绝对路径。默认会先激活窗口；background=true 时不激活窗口，用 PostMessage 发 E、PrintWindow 采样和截图。若尚未进入世界则返回 NOT_IN_WORLD 且不发送任何按键。',
    inputSchema: {
      type: 'object',
      properties: {
        timeout_ms: { type: 'integer', description: '等待背包出现的超时毫秒，默认 8000' },
        poll_interval_ms: { type: 'integer', description: '轮询间隔毫秒，默认 200' },
        background: { type: 'boolean', description: '后台模式：不激活窗口，用 PostMessage 发 E、PrintWindow 采样和截图' },
      },
    },
  },
  {
    name: 'minecraft_screenshot',
    description: '截图。source=window 时只截取 Minecraft 窗口矩形（默认自动恢复/移回/激活；background=true 时用 PrintWindow 截取，不激活窗口、不抢焦点；绝不截取整个桌面）；source=mod_latest 时查找 run/screenshots 下最新的 efb-ui-*.png。支持 filename、crop {x,y,width,height}、overwrite，返回绝对路径、宽高和文件大小。',
    inputSchema: {
      type: 'object',
      properties: {
        filename: { type: 'string', description: '输出文件名（默认自动生成）；相对名保存在工具 .runtime/screenshots 下，也可传绝对路径' },
        source: { type: 'string', enum: ['window', 'mod_latest'], description: '默认 window' },
        crop: {
          type: 'object',
          properties: {
            x: { type: 'integer' },
            y: { type: 'integer' },
            width: { type: 'integer' },
            height: { type: 'integer' },
          },
          required: ['x', 'y', 'width', 'height'],
        },
        overwrite: { type: 'boolean', description: '默认 false' },
        background: { type: 'boolean', description: '后台模式：用 PrintWindow 截取窗口，不激活窗口、不抢焦点（窗口隐藏时也可用）' },
      },
    },
  },
  {
    name: 'minecraft_latest_screenshot',
    description: '直接返回最新截图（默认 mod 的 efb-ui-*.png；可选 source=tool/any）的绝对路径和元数据。',
    inputSchema: {
      type: 'object',
      properties: {
        source: { type: 'string', enum: ['mod', 'tool', 'any'], description: '默认 mod' },
      },
    },
  },
  {
    name: 'minecraft_dev_stop',
    description: '只停止本 MCP 工具启动并记录的 Gradle 与 Minecraft 进程树（按记录的 PID、创建时间与名称校验，不按进程名误杀其他实例）。',
    inputSchema: { type: 'object', properties: {} },
  },
];

// ---------------------------------------------------------------------------- dispatch / MCP loop

async function callTool(name, args) {
  const safeArgs = args && typeof args === 'object' ? args : {};
  try {
    switch (name) {
      case 'minecraft_dev_start': return await handleDevStart(safeArgs);
      case 'minecraft_window_state': return await handleWindowState(safeArgs);
      case 'minecraft_window_focus': return await handleWindowFocus(safeArgs);
      case 'minecraft_key': return await handleKey(safeArgs);
      case 'minecraft_mouse': return await handleMouse(safeArgs);
      case 'minecraft_wait_screen': return await handleWaitScreen(safeArgs);
      case 'minecraft_open_inventory': return await handleOpenInventory(safeArgs);
      case 'minecraft_screenshot': return await handleScreenshot(safeArgs);
      case 'minecraft_latest_screenshot': return await handleLatestScreenshot(safeArgs);
      case 'minecraft_dev_stop': return await handleDevStop(safeArgs);
      default: return errorResult({ ok: false, error_code: 'UNKNOWN_TOOL', message: `Unknown tool: ${name}` });
    }
  } catch (e) {
    const payload = {
      ok: false,
      error_code: e.code || 'TOOL_ERROR',
      message: e.message || String(e),
      ...(e.extra && typeof e.extra === 'object' ? e.extra : {}),
    };
    log('tool error', name, payload.error_code, payload.message);
    return errorResult(payload);
  }
}

function mcpToolResult(outcome) {
  const payload = outcome.payload ?? {};
  return {
    content: [{ type: 'text', text: JSON.stringify(payload, null, 2) }],
    structuredContent: payload,
    isError: !!outcome.error,
  };
}

function send(message) {
  process.stdout.write(JSON.stringify(message) + '\n');
}

function handleRequest(msg) {
  if (!msg || typeof msg !== 'object') return;
  const { id, method, params } = msg;
  if (method === 'notifications/initialized' || method === 'initialized' || (typeof method === 'string' && method.startsWith('notifications/'))) {
    return; // notification, no response
  }
  if (method === 'initialize') {
    send({
      jsonrpc: '2.0',
      id,
      result: {
        protocolVersion: params?.protocolVersion || '2025-06-18',
        capabilities: { tools: { listChanged: false } },
        serverInfo: { name: SERVER_NAME, version: SERVER_VERSION },
        instructions: 'Windows Minecraft NeoForge dev client automation. Recommended non-intrusive background workflow (does not steal focus): minecraft_dev_start {background:true} -> minecraft_wait_screen {target:"main_menu"} -> minecraft_screenshot {background:true} -> minecraft_mouse {background:true} to enter a world -> minecraft_wait_screen {target:"world", background:true} -> minecraft_open_inventory {background:true} -> minecraft_dev_stop. Foreground mode (minecraft_window_focus + SendInput) is available when explicit activation is required. Screenshots only capture the managed Minecraft window. Read the minecraft-dev-client skill for details.',
      },
    });
    return;
  }
  if (method === 'ping') {
    send({ jsonrpc: '2.0', id, result: {} });
    return;
  }
  if (method === 'tools/list') {
    send({ jsonrpc: '2.0', id, result: { tools: TOOLS } });
    return;
  }
  if (method === 'tools/call') {
    const toolName = params?.name;
    const toolArgs = params?.arguments || {};
    Promise.resolve(callTool(toolName, toolArgs)).then((outcome) => {
      send({ jsonrpc: '2.0', id, result: mcpToolResult(outcome) });
    }).catch((e) => {
      send({ jsonrpc: '2.0', id, result: mcpToolResult(errorResult({ ok: false, error_code: 'INTERNAL_ERROR', message: e?.message || String(e) })) });
    });
    return;
  }
  if (method === 'resources/list') {
    send({ jsonrpc: '2.0', id, result: { resources: [] } });
    return;
  }
  if (method === 'prompts/list') {
    send({ jsonrpc: '2.0', id, result: { prompts: [] } });
    return;
  }
  if (id !== undefined) {
    send({ jsonrpc: '2.0', id, error: { code: -32601, message: `Method not found: ${method}` } });
  }
}

function main() {
  try {
    ensureHelper();
  } catch (e) {
    log('helper init failed', e.message);
  }
  const rl = readline.createInterface({ input: process.stdin, crlfDelay: Infinity });
  rl.on('line', (line) => {
    const text = line.trim();
    if (!text) return;
    let msg;
    try {
      msg = JSON.parse(text);
    } catch (e) {
      log('invalid json input', text.slice(0, 200));
      return;
    }
    try {
      handleRequest(msg);
    } catch (e) {
      log('request handling error', e.message);
      if (msg && msg.id !== undefined) {
        send({ jsonrpc: '2.0', id: msg.id, error: { code: -32603, message: e.message } });
      }
    }
  });
  rl.on('close', () => {
    // Let in-flight async tool calls finish if any; stdio will close after event loop drains.
  });
}

main();
