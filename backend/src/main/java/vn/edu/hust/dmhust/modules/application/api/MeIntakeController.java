package vn.edu.hust.dmhust.modules.application.api;

import io.swagger.v3.oas.annotations.Operation;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import vn.edu.hust.dmhust.modules.application.api.response.PublishedIntakeResponse;
import vn.edu.hust.dmhust.modules.application.application.intake.ReadIntakeHandler;
import vn.edu.hust.dmhust.platform.web.ApiResponse;
import vn.edu.hust.dmhust.platform.web.PageQuery;
import vn.edu.hust.dmhust.platform.web.PageResponse;

/** The students' intake list (contracts/http-api.md, student). */
@RestController
public class MeIntakeController {

  private final ReadIntakeHandler readIntakes;

  public MeIntakeController(ReadIntakeHandler readIntakes) {
    this.readIntakes = readIntakes;
  }

  @Operation(operationId = "myIntakes", summary = "List published intakes, latest opening first")
  @GetMapping("/api/me/intakes")
  public ApiResponse<PageResponse<PublishedIntakeResponse>> intakes(PageQuery page) {
    return ApiResponse.ok(
        PageResponse.of(
            readIntakes.publishedIntakes(page.pageable()), PublishedIntakeResponse::from));
  }
}
