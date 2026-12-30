// TRACE: US-S3-F22-003 AC-S3-F22-003-01 AC-S3-F22-003-02
// The mark-read pool of one VU (Codex finding 5 on PR #312). The seed gives each student 10
// notices, only 4 of them unread; taking unread ones only would leave nothing to mark after four
// writes, and the agreed 5% write share would silently turn into reads. `POST
// /api/me/notices/{id}/read` is idempotent and answers 204 for any own notice, read or not
// (specs/017-s2-notifications-reports/contracts/http-api.md), so the pool keeps every own notice,
// unread first, and cycles through it: every mark-read action stays a write for the whole run.
// No k6 import, so Node can test it (qa/load/tests/notices.test.mjs).

export class NoticePool {
  constructor() {
    this.ids = [];
    this.cursor = 0;
  }

  /** Replaces the pool with the notices of a list response (`data.items`), unread first. */
  remember(items) {
    const list = Array.isArray(items) ? items : [];
    const unread = list.filter((n) => n && n.id && !n.read).map((n) => n.id);
    const read = list.filter((n) => n && n.id && n.read).map((n) => n.id);
    this.ids = [...unread, ...read];
    this.cursor = 0;
  }

  get size() {
    return this.ids.length;
  }

  /** The next own notice to mark read, cycling; null only when the student has no notice. */
  next() {
    if (!this.ids.length) return null;
    const id = this.ids[this.cursor % this.ids.length];
    this.cursor += 1;
    return id;
  }
}
