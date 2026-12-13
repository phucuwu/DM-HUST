package vn.edu.hust.dmhust.modules.identity.application.google;

/**
 * Where to send the browser, and the browser binding secret to set as an HttpOnly cookie, so only
 * this browser can complete the request (AC-S2-F12-006-01, 006-03).
 */
public record GoogleStart(String authorizationUrl, String binding) {}
