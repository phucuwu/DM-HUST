/**
 * Shared platform code used by every business module: security baseline, HTTP conventions,
 * persistence helpers, audit and time. Classes here must never import a business module
 * (Constitution Principle IV; enforced by ArchUnit).
 */
package vn.edu.hust.dmhust.platform;
