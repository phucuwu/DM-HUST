package vn.edu.hust.dmhust.modules.student.infrastructure.web;

import java.util.List;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.student.application.ListPendingProfiles;
import vn.edu.hust.dmhust.modules.student.application.ProfileView;
import vn.edu.hust.dmhust.modules.student.application.ReviewProfile;
import vn.edu.hust.dmhust.platform.web.ApiError;
import vn.edu.hust.dmhust.platform.web.ApiResponse;
import vn.edu.hust.dmhust.platform.web.InvalidRequestException;
import vn.edu.hust.dmhust.platform.web.PageQuery;
import vn.edu.hust.dmhust.platform.web.PageResponse;

/** The Housing Manager's review (contracts/identity-api.yaml, tag {@code profile-review}). */
@RestController
@RequestMapping("/api/student-profiles")
public class ProfileReviewController {

  private final ListPendingProfiles list;
  private final ReviewProfile review;

  public ProfileReviewController(ListPendingProfiles list, ReviewProfile review) {
    this.list = list;
    this.review = review;
  }

  /** Operation {@code listProfilesForReview}: {@code status=PENDING} only. */
  // TRACE: US-S1-F02-013 AC-S1-F02-013-11 AC-S1-F02-013-07
  @GetMapping
  public ApiResponse<PageResponse<ProfileView>> list(
      @RequestParam(name = "status", required = false) String status, PageQuery page) {
    if (!"PENDING".equals(status)) {
      throw new InvalidRequestException(
          List.of(new ApiError.FieldError("status", "NOT_ALLOWED", "Must be PENDING.")));
    }
    return ApiResponse.ok(PageResponse.of(list.list(page.page(), page.size())));
  }

  /** Operation {@code approveProfile}. */
  // TRACE: US-S1-F02-013 AC-S1-F02-013-05 AC-S1-F02-013-07 AC-S1-F02-013-09
  @PostMapping("/{accountId}/approve")
  public ApiResponse<ProfileView> approve(
      @PathVariable UUID accountId, @RequestBody ReviewRequest request) {
    request.rejectUnknownFields();
    return ApiResponse.ok(review.approve(accountId, request.version(), request.reason()));
  }

  /** Operation {@code rejectProfile}. */
  // TRACE: US-S1-F02-013 AC-S1-F02-013-06 AC-S1-F02-013-07 AC-S1-F02-013-09
  @PostMapping("/{accountId}/reject")
  public ApiResponse<ProfileView> reject(
      @PathVariable UUID accountId, @RequestBody ReviewRequest request) {
    request.rejectUnknownFields();
    return ApiResponse.ok(review.reject(accountId, request.version(), request.reason()));
  }
}
