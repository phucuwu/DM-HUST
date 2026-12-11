package vn.edu.hust.dmhust.modules.accommodation.api.request;

/** S-3 body: the student's reason, checked by the domain (nonblank, at most 1000 code points). */
public record CancellationRequestBody(String reason) {}
