package vn.edu.hust.probe;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Test-only handlers at {@code /api/open} and {@code /api/closed}, for the security-contribution
 * tests. Outside every scanned package; only a test that imports it sees it.
 */
@RestController
public class OpenProbeController {

  @PostMapping("/api/open")
  public String open() {
    return "open";
  }

  @GetMapping("/api/closed")
  public String closed() {
    return "closed";
  }
}
