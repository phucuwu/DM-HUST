package vn.edu.hust.probe;

import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Test-only handler at {@code /api/anything} that counts its calls, so a test can prove no handler
 * ran. It lives outside every scanned package; only a test that imports it sees it.
 */
@RestController
public class ProbeController {

  public static final AtomicInteger CALLS = new AtomicInteger();

  @RequestMapping("/api/anything")
  public String anything() {
    CALLS.incrementAndGet();
    return "reached";
  }
}
