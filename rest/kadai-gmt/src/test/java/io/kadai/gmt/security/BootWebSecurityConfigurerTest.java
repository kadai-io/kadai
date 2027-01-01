/*
 * Copyright [2026] [envite consulting GmbH]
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

package io.kadai.gmt.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.web.header.HeaderWriter;

class BootWebSecurityConfigurerTest {

  private static final String CONTENT_SECURITY_POLICY = "Content-Security-Policy";

  private final HeaderWriter headerWriter =
      new BootWebSecurityConfigurer(
              "ldap://localhost:10389",
              "OU=Test,O=KADAI",
              "uid={0},cn=users",
              "cn=groups",
              "uniqueMember={0}",
              "cn=permissions",
              "uniqueMember={0}",
              false,
              false,
              BootWebSecurityConfigurer.DEFAULT_CONTENT_SECURITY_POLICY)
          .contentSecurityPolicyHeaderWriter();

  @ParameterizedTest
  @ValueSource(strings = {"/", "/index.html", "/login", "/api/v1/tasks", "/swagger-ui/index.html"})
  void should_WriteContentSecurityPolicy_For_RequestsOutsideTheExcludedPaths(String path) {
    MockHttpServletResponse response = writeHeaders(path);

    assertThat(response.getHeader(CONTENT_SECURITY_POLICY))
        .isEqualTo(BootWebSecurityConfigurer.DEFAULT_CONTENT_SECURITY_POLICY);
  }

  @ParameterizedTest
  @ValueSource(strings = {"/docs/java/kadai-core/index.html", "/h2-console/login.do"})
  void should_NotWriteContentSecurityPolicy_For_PagesWithInlineScripts(String path) {
    MockHttpServletResponse response = writeHeaders(path);

    assertThat(response.getHeader(CONTENT_SECURITY_POLICY)).isNull();
  }

  private MockHttpServletResponse writeHeaders(String path) {
    MockHttpServletRequest request = new MockHttpServletRequest("GET", "/kadai" + path);
    request.setContextPath("/kadai");
    MockHttpServletResponse response = new MockHttpServletResponse();
    headerWriter.writeHeaders(request, response);
    return response;
  }
}
