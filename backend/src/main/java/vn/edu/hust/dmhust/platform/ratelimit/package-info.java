/**
 * Shared rate limiting (S2-PLAT-RL, S2-F12 US-S2-F12-011, contract C-06): {@code RateLimiter}
 * decides and records attempts per {@code RateLimitPolicy} and key in the caller's transaction,
 * serialized across instances by a PostgreSQL advisory lock. Keys are HMAC digests from {@code
 * RateLimitKeys}; no raw email, address or token is stored or logged. Depends on no business
 * module.
 */
package vn.edu.hust.dmhust.platform.ratelimit;
