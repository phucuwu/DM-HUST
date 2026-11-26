package vn.edu.hust.archfixture.modules.naming.api;

import org.springframework.web.bind.annotation.RestController;

class ControllerFixtures {
  @RestController
  static class ItemController {}

  @RestController
  static class UnnamedEndpoint {}
}
