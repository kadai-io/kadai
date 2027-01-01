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
    // The proxy of the Angular dev server adds this header to every request, see proxy.conf.mjs.
    HttpRequest request =
        HttpRequest.newBuilder(
                URI.create("http://localhost:" + port + "/kadai/api/v1/tasks/TKI-unknown/claim"))
            .header(
                HttpHeaders.AUTHORIZATION,
                "Basic " + HttpHeaders.encodeBasicAuth("admin", "admin", null))
            .POST(BodyPublishers.noBody())
            .build();

    HttpResponse<Void> response =
        HttpClient.newHttpClient().send(request, BodyHandlers.discarding());

    // The request reaches the REST API, which does not know the Task.
    assertThat(response.statusCode()).isEqualTo(HttpStatus.NOT_FOUND.value());
  }
}
