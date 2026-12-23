/**
 * Outgoing email for every module (S2-F17 T104; research R-09 and R-16; record 13 L-7). {@code
 * MailPort} sends one plain-text message; {@code SmtpMailPort} sends it over SMTP with the {@code
 * DMS_MAIL_*} settings and STARTTLS required. A failure is a {@code MailDeliveryException} that
 * names a short failure class and never the address. Imports no business module.
 */
package vn.edu.hust.dmhust.platform.mail;
