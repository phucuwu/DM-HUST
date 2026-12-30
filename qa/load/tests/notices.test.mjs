// TC for Codex finding 5 (PR #312): the 5% mark-read share stays a write for the whole run.
// Run from the repository root: node --test qa/load/tests/
import test from 'node:test';
import assert from 'node:assert/strict';
import { NoticePool } from '../lib/notices.js';

// What the seed gives one student: 10 notices, 6 read and 4 unread (qa/seed/README.md).
const seeded = Array.from({ length: 10 }, (_, i) => ({ id: `n${i}`, read: i < 6 }));

test('every mark-read action yields a notice id, long after the unread ones are used', () => {
  const pool = new NoticePool();
  pool.remember(seeded);
  const ids = Array.from({ length: 100 }, () => pool.next());
  assert.equal(ids.filter((id) => id === null).length, 0);
  assert.equal(new Set(ids).size, 10);
});

test('unread notices come first, then read ones, then it cycles', () => {
  const pool = new NoticePool();
  pool.remember(seeded);
  const first = Array.from({ length: 12 }, () => pool.next());
  assert.deepEqual(first.slice(0, 4), ['n6', 'n7', 'n8', 'n9']);
  assert.deepEqual(first.slice(4, 10), ['n0', 'n1', 'n2', 'n3', 'n4', 'n5']);
  assert.deepEqual(first.slice(10), ['n6', 'n7']);
});

test('a student without notices yields null, and a refreshed list replaces the pool', () => {
  const pool = new NoticePool();
  assert.equal(pool.next(), null);
  pool.remember(undefined);
  assert.equal(pool.next(), null);
  pool.remember([{ id: 'a', read: true }]);
  assert.equal(pool.next(), 'a');
  assert.equal(pool.next(), 'a');
});
