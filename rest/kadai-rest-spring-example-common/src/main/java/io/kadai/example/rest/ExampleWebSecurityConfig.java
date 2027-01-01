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

package io.kadai.example.rest;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
public class ExampleWebSecurityConfig {

  private final List<String> allowedOrigins;

  /**
   * Creates the configuration.
   *
   * @param allowedOrigins the exact origins of other web applications whose pages may call the REST
   *     API with the credentials of the user, e.g. {@code https://portal.example.com}. Empty by
   *     default: a UI that is served by this application needs no CORS configuration.
   */
  public ExampleWebSecurityConfig(
      @Value("${kadai.cors.allowed-origins:}") List<String> allowedOrigins) {
    this.allowedOrigins = allowedOrigins;
  }

  @Bean
  public CorsConfigurationSource corsConfigurationSource() {
    final UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    if (allowedOrigins.isEmpty()) {
      // Without a CORS configuration no Access-Control-* headers are sent, so browsers keep the
      // responses from every other origin. An empty configuration would additionally reject each
      // request whose Origin header differs from the URL the application sees, e.g. the requests of
      // the UI itself behind a reverse proxy that does not forward the original host and scheme.
      return source;
    }
    CorsConfiguration config = new CorsConfiguration();
    config.setAllowCredentials(true);
    config.setAllowedOrigins(allowedOrigins);
    config.addAllowedHeader("*");
    config.addAllowedMethod("*");
    // Fail on startup instead of on the first request if the wildcard "*" is configured.
    config.validateAllowCredentials();
    source.registerCorsConfiguration("/**", config);
    return source;
  }
}
