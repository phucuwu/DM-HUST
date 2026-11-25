package vn.edu.hust.dmhust.platform.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.data.domain.Sort;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.ServletWebRequest;

class PageRequestResolverTest {

  private final PageRequestResolver resolver = new PageRequestResolver();

  @SuppressWarnings("unused")
  void withSortable(@Sortable({"name", "id"}) PageQuery query) {}

  @SuppressWarnings("unused")
  void withoutSortable(PageQuery query) {}

  @Test
  void omitsTieBreakerWhenSortableAnnotationIsAbsent() throws Exception {
    PageQuery resolved = resolve("withoutSortable", new MockHttpServletRequest());
    assertThat(resolved.sort()).isEqualTo(Sort.unsorted());
  }

  @Test
  void keepsExplicitTieBreakerDirectionWithoutAppendingDuplicate() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setParameter("sort", "id,desc");
    PageQuery resolved = resolve("withSortable", request);
    assertThat(resolved.sort()).isEqualTo(Sort.by(Sort.Order.desc("id")));
  }

  @Test
  void appendsAscendingTieBreakerWhenSortableIsPresentAndTieBreakerAbsent() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.setParameter("sort", "name,asc");
    PageQuery resolved = resolve("withSortable", request);
    assertThat(resolved.sort()).isEqualTo(Sort.by(Sort.Order.asc("name"), Sort.Order.asc("id")));
  }

  private PageQuery resolve(String methodName, MockHttpServletRequest request) throws Exception {
    Method method = PageRequestResolverTest.class.getDeclaredMethod(methodName, PageQuery.class);
    MethodParameter parameter = new MethodParameter(method, 0);
    return resolver.resolveArgument(parameter, null, new ServletWebRequest(request), null);
  }
}
