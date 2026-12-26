#!/usr/bin/env node
// Minimal MCP stdio test client for minecraft-dev-mcp.
// Usage:
//   node test/mcp-smoke.mjs list
//   node test/mcp-smoke.mjs call minecraft_window_state "{}"
//   node test/mcp-smoke.mjs call minecraft_key "{\"key\":\"E\"}"
import { spawn } from 'node:child_process';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const here = path.dirname(fileURLToPath(import.meta.url));
const serverPath = path.join(here, '..', 'server.mjs');

const child = spawn(process.execPath, [serverPath], {
  stdio: ['pipe', 'pipe', 'pipe'],
  windowsHide: true,
});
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
    try { msg = JSON.parse(line); } catch (e) {
      console.error('Non-JSON line from server:', line.slice(0, 300));
      continue;
    }
    if (msg.id !== undefined && pending.has(msg.id)) {
      const { resolve } = pending.get(msg.id);
      pending.delete(msg.id);
      resolve(msg);
    }
  }
});

function request(method, params) {
  const id = nextId++;
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => {
      pending.delete(id);
      reject(new Error(`Timeout waiting for ${method} (id=${id})`));
    }, 1800000);
    pending.set(id, { resolve: (msg) => { clearTimeout(timer); resolve(msg); } });
    child.stdin.write(JSON.stringify({ jsonrpc: '2.0', id, method, params }) + '\n');
  });
}

const argv = process.argv.slice(2);
const mode = argv[0] || 'list';

const init = await request('initialize', {
  protocolVersion: '2025-06-18',
  capabilities: {},
  clientInfo: { name: 'minecraft-dev-mcp-smoke', version: '1.0.0' },
});
child.stdin.write(JSON.stringify({ jsonrpc: '2.0', method: 'notifications/initialized' }) + '\n');
console.log('serverInfo:', JSON.stringify(init.result?.serverInfo));

if (mode === 'list') {
  const res = await request('tools/list', {});
  const tools = res.result?.tools || [];
  console.log(`tools (${tools.length}):`);
  for (const t of tools) console.log(' -', t.name);
} else if (mode === 'call') {
  const name = argv[1];
  const args = argv[2] ? JSON.parse(argv[2]) : {};
  if (!name) {
    console.error('Usage: node test/mcp-smoke.mjs call <tool_name> <json_args>');
    process.exit(2);
  }
  const res = await request('tools/call', { name, arguments: args });
  if (res.error) {
    console.error('JSON-RPC error:', JSON.stringify(res.error));
    process.exitCode = 1;
  } else {
    const text = res.result?.content?.[0]?.text;
    console.log(text !== undefined ? text : JSON.stringify(res.result, null, 2));
    if (res.result?.isError) process.exitCode = 1;
  }
} else {
  console.error('Unknown mode:', mode);
  process.exitCode = 2;
}

child.stdin.end();
setTimeout(() => child.kill(), 300).unref();
