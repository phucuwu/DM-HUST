package vn.edu.hust.dmhust.modules.accommodation.api.request;

/** T-16 body; the reason is checked by the domain (nonblank, at most 1000 code points). */
public record ReversalBody(String reason) {}
