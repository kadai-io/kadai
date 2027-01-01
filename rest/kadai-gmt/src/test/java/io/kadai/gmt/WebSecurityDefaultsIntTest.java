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

package io.kadai.gmt;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.CookieManager;
import java.net.HttpCookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.Locale;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

/** Tests the CORS, CSRF and session cookie defaults of the application over HTTP. */
@SpringBootTest(
    classes = {GmtApplication.class, TaskTestDataEndpointIntTest.TestSecurityConfiguration.class},
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "spring.datasource.url=jdbc:h2:mem:web-security-defaults;NON_KEYWORDS=KEY,VALUE;"
          + "IGNORECASE=TRUE;DB_CLOSE_ON_EXIT=FALSE;LOCK_MODE=0",
      "spring.datasource.driverClassName=org.h2.Driver",
      "spring.datasource.username=sa",
      "spring.datasource.password=sa",
      "kadai.schemaName=KADAI",
      "management.server.port=0",
      // The contexts of other tests stay open and keep the configured port in use.
      "spring.ldap.embedded.port=0"
    })
class WebSecurityDefaultsIntTest {

  private static final String CLAIM_UNKNOWN_TASK = "/api/v1/tasks/TKI-unknown/claim";
  private static final String FOREIGN_ORIGIN = "https://attacker.example.com";

  private final CookieManager cookies = new CookieManager();
  private final HttpClient browser = HttpClient.newBuilder().cookieHandler(cookies).build();

  @LocalServerPort private int port;

  @Test
  void should_SendSessionCookieWithSameSiteLax_When_UserLogsIn() throws Exception {
    HttpResponse<Void> login = logIn();

    assertThat(login.headers().allValues(HttpHeaders.SET_COOKIE))
        .filteredOn(cookie -> cookie.startsWith("JSESSIONID="))
        .isNotEmpty()
        .allMatch(cookie -> cookie.contains("SameSite=Lax"));
  }

  @Test
  void should_RejectStateChangingRequest_When_SessionSendsNoCsrfToken() throws Exception {
    logIn();

    HttpResponse<Void> response = send(request(CLAIM_UNKNOWN_TASK).POST(BodyPublishers.noBody()));

    assertThat(response.statusCode()).isEqualTo(HttpStatus.FORBIDDEN.value());
  }

  @Test
  void should_AcceptStateChangingRequest_When_SessionSendsCsrfToken() throws Exception {
    logIn();

    HttpResponse<Void> response =
        send(
            request(CLAIM_UNKNOWN_TASK)
                .header("X-XSRF-TOKEN", csrfToken())
                .POST(BodyPublishers.noBody()));

    // The request reaches the REST API, which does not know the Task.
    assertThat(response.statusCode()).isEqualTo(HttpStatus.NOT_FOUND.value());
  }

  @Test
  void should_AcceptStateChangingRequestWithoutCsrfToken_When_ClientUsesBasicAuth()
      throws Exception {
    HttpResponse<Void> response =
        send(
            request(CLAIM_UNKNOWN_TASK)
                .header(HttpHeaders.AUTHORIZATION, basicAuth("admin"))
                .POST(BodyPublishers.noBody()));

    assertThat(response.statusCode()).isEqualTo(HttpStatus.NOT_FOUND.value());
  }

  @Test
  void should_SendNoBasicAuthChallenge_When_CredentialsAreWrong() throws Exception {
    HttpResponse<Void> response =
        send(
            request(CLAIM_UNKNOWN_TASK)
                .header(HttpHeaders.AUTHORIZATION, basicAuth("wrong"))
                .POST(BodyPublishers.noBody()));

    assertUnauthorizedWithoutChallenge(response);
  }

  @Test
  void should_SendNoBasicAuthChallenge_When_CredentialsAreMissing() throws Exception {
    HttpResponse<Void> response =
        send(
            request("/api/v1/tasks")
                .header(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .GET());

    assertUnauthorizedWithoutChallenge(response);
  }

  @ParameterizedTest
  @ValueSource(strings = {"GET", "OPTIONS"})
  void should_SendNoCorsHeaders_For_ForeignOrigin(String method) throws Exception {
    logIn();

    HttpResponse<Void> response =
        send(
            request("/api/v1/tasks")
                .header(HttpHeaders.ORIGIN, FOREIGN_ORIGIN)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST")
                .method(method, BodyPublishers.noBody()));

    assertThat(response.headers().map().keySet())
        .noneMatch(name -> name.toLowerCase(Locale.ROOT).startsWith("access-control-"));
  }

  /** Logs in with the login form and fetches the CSRF token of the new session. */
  private HttpResponse<Void> logIn() throws IOException, InterruptedException {
    send(request("/login").GET());
    HttpResponse<Void> login =
        send(
            request("/login")
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_FORM_URLENCODED_VALUE)
                .header("X-XSRF-TOKEN", csrfToken())
                .POST(BodyPublishers.ofString("username=admin&password=admin")));
    assertThat(login.headers().firstValue(HttpHeaders.LOCATION))
        .hasValueSatisfying(location -> assertThat(location).endsWith("/kadai/index.html"));
    send(request("/login").GET());
    return login;
  }

  private String csrfToken() {
    return cookies.getCookieStore().getCookies().stream()
        .filter(cookie -> "XSRF-TOKEN".equals(cookie.getName()))
        .map(HttpCookie::getValue)
        .findFirst()
        .orElseThrow();
  }

  private HttpRequest.Builder request(String path) {
    return HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/kadai" + path));
  }

  private HttpResponse<Void> send(HttpRequest.Builder request)
      throws IOException, InterruptedException {
    return browser.send(request.build(), BodyHandlers.discarding());
  }

  private static String basicAuth(String password) {
    return "Basic " + HttpHeaders.encodeBasicAuth("admin", password, null);
  }

  private static void assertUnauthorizedWithoutChallenge(HttpResponse<Void> response) {
    assertThat(response.statusCode()).isEqualTo(HttpStatus.UNAUTHORIZED.value());
    assertThat(response.headers().firstValue(HttpHeaders.WWW_AUTHENTICATE)).isEmpty();
  }
}
