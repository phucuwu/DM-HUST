package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.*;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.application.port.read.MeterReplacementReadRepository;

class MeterReplacementReadRepositoryAdapterTest {
  @Test
  @Tag("AC-S2-F15-002-06")
  void repositoryCanUseTheActualApplicationClassProxyMode() {
    var factory =
        new ProxyFactory(
            new MeterReplacementReadRepositoryAdapter(
                mock(NamedParameterJdbcOperations.class), JsonMapper.builder().build()));
    factory.setProxyTargetClass(true);
    assertThat(factory.getProxy()).isInstanceOf(MeterReplacementReadRepository.class);
  }
}
