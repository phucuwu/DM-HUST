package vn.edu.hust.dmhust;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import vn.edu.hust.dmhust.support.PostgresIT;

class ApplicationContextIT extends PostgresIT {

  @Autowired ApplicationContext context;

  @Test
  @Tag("AC-S1-F01-001-01")
  void contextStartsAgainstPostgres() {
    assertThat(context.getBean(DmsApplication.class)).isNotNull();
  }
}
