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
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpRequest.BodyPublishers;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

/** Tests that devMode works together with the CSRF protection, which is on by default. */
@SpringBootTest(
    classes = {GmtApplication.class, TaskTestDataEndpointIntTest.TestSecurityConfiguration.class},
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "devMode=true",
      "spring.datasource.url=jdbc:h2:mem:web-security-dev-mode;NON_KEYWORDS=KEY,VALUE;"
          + "IGNORECASE=TRUE;DB_CLOSE_ON_EXIT=FALSE;LOCK_MODE=0",
      "spring.datasource.driverClassName=org.h2.Driver",
      "spring.datasource.username=sa",
      "spring.datasource.password=sa",
      "kadai.schemaName=KADAI",
      "management.server.port=0",
      // The contexts of other tests stay open and keep the configured port in use.
      "spring.ldap.embedded.port=0"
    })
class WebSecurityDevModeIntTest {

  @LocalServerPort private int port;

  @Test
  void should_AcceptStateChangingRequest_When_DevServerAddsBasicAuth() throws Exception {
    HttpResponse<Void> response =
        send(request("/api/v1/tasks/TKI-unknown/claim").POST(BodyPublishers.noBody()));

    // The request reaches the REST API, which does not know the Task.
    assertThat(response.statusCode()).isEqualTo(HttpStatus.NOT_FOUND.value());
  }

  @Test
  void should_RedirectToDevServer_When_UserLogsOutWithGetRequest() throws Exception {
    HttpResponse<Void> response =
        send(request("/logout").header(HttpHeaders.ACCEPT, MediaType.TEXT_HTML_VALUE).GET());

    assertThat(response.statusCode()).isEqualTo(HttpStatus.FOUND.value());
    assertThat(response.headers().firstValue(HttpHeaders.LOCATION))
        .contains("http://localhost:4200/#");
  }

  // The proxy of the Angular dev server adds Basic auth to every request, see proxy.conf.mjs.
  private HttpRequest.Builder request(String path) {
    return HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/kadai" + path))
        .header(
            HttpHeaders.AUTHORIZATION,
            "Basic " + HttpHeaders.encodeBasicAuth("admin", "admin", null));
  }

  private static HttpResponse<Void> send(HttpRequest.Builder request)
      throws IOException, InterruptedException {
    return HttpClient.newHttpClient().send(request.build(), BodyHandlers.discarding());
  }
}
