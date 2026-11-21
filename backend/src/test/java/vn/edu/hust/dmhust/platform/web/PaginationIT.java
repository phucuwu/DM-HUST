package vn.edu.hust.dmhust.platform.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import vn.edu.hust.dmhust.support.SharedPostgres;
import vn.edu.hust.fixtures.FixtureConfig;
import vn.edu.hust.fixtures.FixtureItem;
import vn.edu.hust.fixtures.FixtureItemRepository;
import vn.edu.hust.fixtures.FixtureSecurity;

/**
 * AC-S1-F01-003-04: standard pagination. The class has its own database, so the row counts below
 * are exact.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(FixtureConfig.class)
class PaginationIT {

  private static final String DATABASE = SharedPostgres.freshDatabase();
  private static final String ITEMS = "/api/fixtures/items";

  /** 45 rows: 30 share one name, so their order depends only on the tie-breaker. */
  private static final int ROWS = 45;

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @Autowired FixtureItemRepository repository;

  @DynamicPropertySource
  static void database(DynamicPropertyRegistry registry) {
    registry.add("DB_URL", () -> DATABASE);
    registry.add("DB_USERNAME", SharedPostgres.CONTAINER::getUsername);
    registry.add("DB_PASSWORD", SharedPostgres.CONTAINER::getPassword);
  }

  @BeforeEach
  void seed() {
    if (repository.count() == ROWS) {
      return;
    }
    repository.deleteAll();
    List<FixtureItem> rows = new ArrayList<>();
    for (int i = 0; i < 30; i++) {
      rows.add(new FixtureItem(UUID.randomUUID(), "same"));
    }
    for (int i = 0; i < 15; i++) {
      rows.add(new FixtureItem(UUID.randomUUID(), "name-" + (char) ('a' + i)));
    }
    repository.saveAll(rows);
  }

  @Test
  @Tag("AC-S1-F01-003-04")
  void omittedParametersGivePageZeroOfTwenty() throws Exception {
    JsonNode page = page("");
    assertThat(page.get("page").asInt()).isZero();
    assertThat(page.get("size").asInt()).isEqualTo(20);
    assertThat(page.get("items")).hasSize(20);
    assertThat(page.get("totalElements").asLong()).isEqualTo(ROWS);
    assertThat(page.get("totalPages").asInt()).isEqualTo(3);
  }

  @Test
  @Tag("AC-S1-F01-003-04")
  void sizeOneHundredIsTheLargestAccepted() throws Exception {
    JsonNode page = page("?size=100");
    assertThat(page.get("size").asInt()).isEqualTo(100);
    assertThat(page.get("items")).hasSize(ROWS);

    assertThat(page("?size=1").get("items")).hasSize(1);
  }

  @Test
  @Tag("AC-S1-F01-003-04")
  void invalidPagingParametersAreRejected() throws Exception {
    for (String query :
        List.of(
            "?size=101",
            "?size=0",
            "?size=-1",
            "?size=abc",
            "?page=-1",
            "?page=abc",
            "?sort=version,asc",
            "?sort=id;drop,asc",
            "?sort=name,sideways",
            "?sort=name",
            "?sort=name,asc&sort=secret,desc")) {
      MockHttpServletResponse response = request(query);
      assertThat(response.getStatus()).as(query).isEqualTo(400);
      JsonNode body = json.readTree(response.getContentAsString());
      EnvelopeIT.assertErrorEnvelope(body, "VALIDATION_FAILED");
      assertThat(body.get("error").get("details")).as(query).isNotEmpty();
    }
  }

  @Test
  @Tag("AC-S1-F01-003-04")
  void equalSortKeysComeBackInIdOrderAcrossPages() throws Exception {
    List<String> seen = new ArrayList<>();
    for (int p = 0; p < 5; p++) {
      for (JsonNode item : page("?sort=name,asc&size=10&page=" + p).get("items")) {
        seen.add(item.get("id").asText());
      }
    }
    assertThat(seen).hasSize(ROWS).doesNotHaveDuplicates().isEqualTo(idsInDatabaseOrder("asc"));

    List<String> descending = new ArrayList<>();
    for (int p = 0; p < 5; p++) {
      for (JsonNode item : page("?sort=name,desc&size=10&page=" + p).get("items")) {
        descending.add(item.get("id").asText());
      }
    }
    assertThat(descending).isEqualTo(idsInDatabaseOrder("desc"));
  }

  @Test
  @Tag("AC-S1-F01-003-04")
  void aPageBeyondTheLastIsEmptyWithCorrectTotals() throws Exception {
    JsonNode page = page("?page=9&size=20");
    assertThat(page.get("items")).isEmpty();
    assertThat(page.get("page").asInt()).isEqualTo(9);
    assertThat(page.get("totalElements").asLong()).isEqualTo(ROWS);
    assertThat(page.get("totalPages").asInt()).isEqualTo(3);
  }

  /** The order PostgreSQL itself gives: name in {@code direction}, then id ascending. */
  private static List<String> idsInDatabaseOrder(String direction) throws Exception {
    List<String> ids = new ArrayList<>();
    try (Connection c = SharedPostgres.connect(DATABASE);
        Statement s = c.createStatement();
        ResultSet r =
            s.executeQuery("SELECT id FROM fixture_item ORDER BY name " + direction + ", id ASC")) {
      while (r.next()) {
        ids.add(r.getString(1));
      }
    }
    return ids;
  }

  private JsonNode page(String query) throws Exception {
    MockHttpServletResponse response = request(query);
    assertThat(response.getStatus()).as(query).isEqualTo(200);
    return json.readTree(response.getContentAsString()).get("data");
  }

  private MockHttpServletResponse request(String query) throws Exception {
    return mvc.perform(get(ITEMS + query).with(FixtureSecurity.testUser()))
        .andReturn()
        .getResponse();
  }
}
