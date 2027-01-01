/*
 * Copyright [2027] [envite consulting GmbH]
 *
 *    Licensed under the Apache License, Version 2.0 (the "License");
 *    you may not use this file except in compliance with the License.
 *    You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 *    Unless required by applicable law or agreed to in writing, software
 *    distributed under the License is distributed on an "AS IS" BASIS,
 *    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *    See the License for the specific language governing permissions and
 *    limitations under the License.
 *
 *
 */

package io.kadai.example.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.filter.CorsFilter;

@SpringBootTest(
    classes = ExampleWebSecurityConfig.class,
    webEnvironment = SpringBootTest.WebEnvironment.NONE,
    properties =
        "kadai.cors.allowed-origins=https://ui.example.com, https://portal.example.com:8443")
class ExampleWebSecurityConfigTest {

  @Autowired private CorsConfigurationSource configuredOrigins;

  @Test
  void should_SendCorsHeaders_For_EveryConfiguredOrigin() throws Exception {
    for (String origin : List.of("https://ui.example.com", "https://portal.example.com:8443")) {
      MockHttpServletResponse response = sendRequest(configuredOrigins, origin);

      assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
      assertThat(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN)).isEqualTo(origin);
      assertThat(response.getHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS))
          .isEqualTo("true");
    }
  }

  @Test
  void should_RejectRequestWithoutCorsHeaders_When_OriginIsNotConfigured() throws Exception {
    MockHttpServletResponse response =
        sendRequest(configuredOrigins, "https://ui.example.com.attacker.example");

    assertThat(response.getStatus()).isEqualTo(HttpStatus.FORBIDDEN.value());
    assertNoCorsHeaders(response);
  }

  @Test
  void should_SendNoCorsHeaders_When_NoOriginIsConfigured() throws Exception {
    CorsConfigurationSource noOrigins =
        new ExampleWebSecurityConfig(List.of()).corsConfigurationSource();

    MockHttpServletResponse response = sendRequest(noOrigins, "https://ui.example.com");

    assertThat(response.getStatus()).isEqualTo(HttpStatus.OK.value());
    assertNoCorsHeaders(response);
  }

  @Test
  void should_ThrowException_When_WildcardIsConfigured() {
    ExampleWebSecurityConfig wildcard = new ExampleWebSecurityConfig(List.of("*"));

    assertThatThrownBy(wildcard::corsConfigurationSource)
        .isInstanceOf(IllegalArgumentException.class);
  }

  private static void assertNoCorsHeaders(MockHttpServletResponse response) {
    assertThat(response.getHeaderNames())
        .noneMatch(name -> name.toLowerCase(Locale.ROOT).startsWith("access-control-"));
  }

  private static MockHttpServletResponse sendRequest(CorsConfigurationSource source, String origin)
      throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/kadai/api/v1/tasks");
    request.addHeader(HttpHeaders.ORIGIN, origin);
    MockHttpServletResponse response = new MockHttpServletResponse();
    new CorsFilter(source).doFilter(request, response, new MockFilterChain());
    return response;
  }
}
