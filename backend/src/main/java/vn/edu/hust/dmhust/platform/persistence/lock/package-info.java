/**
 * Transaction-scoped key locks shared by business modules (contract C-14, S2-F14 [DEC5] L-15,
 * [DEC6] Q-LD-3). {@link vn.edu.hust.dmhust.platform.persistence.lock.TransactionKeyLock}
 * serializes transactions on one (namespace, UUID) pair until they end. Depends on no business
 * module.
 */
package vn.edu.hust.dmhust.platform.persistence.lock;
