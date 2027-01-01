/* Run the real OnTimer/SendTradeUpdate/SendHttpPostWithTimeout bodies of both clients against a terminal shim. */
const fs = require('node:fs');
const os = require('node:os');
const path = require('node:path');
const { spawnSync } = require('node:child_process');
const assert = require('node:assert/strict');

const root = path.join(__dirname, '..', '..');
const sources = process.argv.length > 2 ? process.argv.slice(2)
  : [path.join(root, 'mql5', 'TradeMonitorClient.mq5'), path.join(root, 'mql4', 'TradeMonitorClient.mq4')];
const shim = fs.readFileSync(path.join(__dirname, 'reconnect_mock.cpp'), 'utf8');
let failed = 0;

for (const sourcePath of sources) {
  const source = fs.readFileSync(sourcePath, 'utf8').replace(/\r\n/g, '\n');
  const extract = name => source.match(new RegExp(`^(?:void|bool|int) ${name}\\([^;\\n]*\\)\\s*\\{[^]*?^ ?\\}`, 'm'))?.[0];
  const required = ['OnTimer', 'SendTradeUpdate', 'SendHttpPostWithTimeout'].map(name => {
    const body = extract(name);
    assert.ok(body, `Could not extract ${name} from ${sourcePath}`);
    return body;
  });
  // Older clients do not have these helpers yet.
  const helpers = ['ScheduleRetry', 'RetrySecondsRemaining'].map(extract).filter(Boolean);
  const defines = source.match(/^#define (?:MAX_INIT_RETRIES|\w+_RETRY_INTERVAL)\s+\d+/gm);
  const globals = source.match(/^(?:uint|int|bool|datetime|long|string) (?:g_|last|isRegistered|httpTimeout|GV_)\w*\s*=[^;]*;/gm);
  const code = [...defines, ...globals, ...helpers, ...required.reverse()].join('\n')
    .replace(/\bchar (\w+)\[\];/g, 'std::vector<char> $1;')
    .replace(/\blong\b/g, 'int64_t');
  const temp = fs.mkdtempSync(path.join(os.tmpdir(), 'mt-reconnect-test-'));
  try {
    const cpp = path.join(temp, 'reconnect.cpp');
    const exe = path.join(temp, process.platform === 'win32' ? 'reconnect.exe' : 'reconnect');
    fs.writeFileSync(cpp, shim.replace('// PRODUCTION_CODE', () => code));
    const compiled = spawnSync(process.env.CXX || 'g++', ['-std=c++17', '-O1', cpp, '-o', exe], { encoding: 'utf8' });
    assert.equal(compiled.status, 0, `C++ harness compilation failed: ${compiled.error || ''}\n${compiled.stderr}`);
    const run = scenario => {
      const result = spawnSync(exe, [scenario], { encoding: 'utf8', timeout: 20000 });
      assert.equal(result.status, 0, `Harness failed: ${result.error || ''}\n${result.stderr}`);
      return JSON.parse(result.stdout);
    };
    const gaps = list => list.slice(1).map((t, i) => t - list[i]);
    const test = (name, fn) => {
      try { fn(); console.log(`PASS ${path.basename(sourcePath)}: ${name}`); }
      catch (e) { failed++; console.error(`FAIL ${path.basename(sourcePath)}: ${name}\n  ${e.message.split('\n')[0]}`); }
    };
    for (const [scenario, name] of [['restart', 'market closed (quote clock stands still)'], ['open', 'market open'],
      ['wrap', 'GetTickCount wraps during the outage']]) {
      test(`server restart, ${name}: client is back within a minute`, () => {
        const r = run(scenario);
        assert.ok(r.online, `client stayed offline after ${r.registers.length} reconnect attempt(s)`);
        assert.ok(r.recoveredAfter > 0 && r.recoveredAfter <= 60, `recovered after ${r.recoveredAfter}s`);
        assert.ok(gaps(r.registers).every(g => g >= 30), 'attempts must not hammer the server');
      });
    }
    test('10 h outage while the market is closed: keeps trying at least every 15 minutes', () => {
      const r = run('long-outage');
      assert.ok(r.registers.length > 40, `only ${r.registers.length} reconnect attempt(s) in 10 hours`);
      assert.ok(gaps(r.registers).every(g => g >= 30 && g <= 901), `gaps: ${Math.max(...gaps(r.registers))}s`);
      assert.ok(r.online && r.recoveredAfter <= 920, `recovered after ${r.recoveredAfter}s`);
    });
    test('rejected API key: tries again every hour instead of stopping', () => {
      const r = run('auth');
      assert.ok(r.online, 'client never tried again');
      assert.ok(r.recoveredAfter <= 3620, `recovered after ${r.recoveredAfter}s`);
      assert.ok(r.registers.filter(t => t <= r.restored).length <= 25, 'a bad key must not hammer the server');
    });
    test('failed initial sync: tries again every hour instead of stopping', () => {
      const r = run('init');
      assert.ok(r.online, `gave up after ${r.inits.length} attempts`);
      assert.ok(r.recoveredAfter <= 3620, `recovered after ${r.recoveredAfter}s`);
      assert.ok(Math.max(...gaps(r.inits)) <= 3601 && r.inits.length <= 15, `${r.inits.length} attempts`);
    });
  } finally {
    fs.rmSync(temp, { recursive: true, force: true });
  }
}
if (failed) { console.error(`${failed} test(s) failed`); process.exit(1); }
