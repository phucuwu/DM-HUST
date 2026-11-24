/**
 * Published contract of the identity module: queries about the current account and its roles,
 * account administration ({@code AccountLifecycle}, {@code AccountAdministration}), and the {@code
 * StudentAccessGate} service-provider interface that the student module implements. Other modules
 * use identity only through this package.
 *
 * <p>Identity also publishes one read-only database view, {@code account_directory} ({@code
 * account_id}, {@code login_email}, {@code classification}, {@code is_active}), so the student
 * module can filter and sort students by email and account state in SQL (ERD v1 revision 4;
 * 10-approval-record.md K-2). It exposes no password, lockout or session data; no other identity
 * relation may be read outside identity.
 */
package vn.edu.hust.dmhust.modules.identity.contract;
