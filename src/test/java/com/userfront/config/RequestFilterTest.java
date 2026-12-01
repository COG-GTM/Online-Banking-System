package com.userfront.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import javax.servlet.FilterChain;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterConfig;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestFilterTest {

    private final RequestFilter filter = new RequestFilter();

    @Test
    void nonPreflightRequestGetsCorsHeadersAndContinuesChain() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/user/all");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        assertThat(response.getHeader("Access-Control-Allow-Origin")).isEqualTo("http://localhost:4200");
        assertThat(response.getHeader("Access-Control-Allow-Methods")).isEqualTo("POST, PUT, GET, OPTIONS, DELETE");
        assertThat(response.getHeader("Access-Control-Allow-Headers")).isEqualTo("x-requested-with");
        assertThat(response.getHeader("Access-Control-Max-Age")).isEqualTo("3600");
        assertThat(response.getHeader("Access-Control-Allow-Credentials")).isEqualTo("true");
    }

    @Test
    void preflightRequestIsAnsweredWithoutCallingChain() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("options", "/api/user/all");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verifyNoInteractions(chain);
        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getHeader("Access-Control-Allow-Methods")).isEqualTo("POST,GET,DELETE");
        assertThat(response.getHeader("Access-Control-Allow-Headers"))
                .startsWith("authorization, content-type,")
                .contains("x-requested-with");
        assertThat(response.getHeader("Access-Control-Allow-Origin")).isEqualTo("http://localhost:4200");
    }

    @Test
    void exceptionFromChainIsSwallowed() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/transfer/toSomeoneElse");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);
        doThrow(new ServletException("boom")).when(chain).doFilter(any(ServletRequest.class), any(ServletResponse.class));

        assertThatCode(() -> filter.doFilter(request, response, chain)).doesNotThrowAnyException();
        verify(chain).doFilter(request, response);
    }

    @Test
    void initAndDestroyAreNoOps() {
        assertThatCode(() -> {
            filter.init(new MockFilterConfig());
            filter.destroy();
        }).doesNotThrowAnyException();
    }
}
