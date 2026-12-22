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

package io.kadai.common.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.kadai.classification.rest.models.ClassificationSummaryPagedRepresentationModel;
import io.kadai.common.api.exceptions.ErrorCode;
import io.kadai.common.api.exceptions.InvalidArgumentException;
import io.kadai.common.rest.KadaiRestExceptionHandler.MalformedQueryParameter;
import io.kadai.rest.test.KadaiSpringBootTest;
import io.kadai.rest.test.RestHelper;
import io.kadai.workbasket.api.WorkbasketPermission;
import io.kadai.workbasket.api.WorkbasketType;
import io.kadai.workbasket.rest.models.WorkbasketSummaryPagedRepresentationModel;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException.BadRequest;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

/** Test general Exception Handling. */
@KadaiSpringBootTest
class GeneralExceptionHandlingTest {

  private final RestHelper restHelper;
  private final JsonMapper jsonMapper;
  private final RestClient restClient;

  @Autowired
  GeneralExceptionHandlingTest(
      RestHelper restHelper, JsonMapper jsonMapper, RestClient restClient) {
    this.restHelper = restHelper;
    this.jsonMapper = jsonMapper;
    this.restClient = restClient;
  }

  @Test
  void testDeleteNonExisitingClassificationExceptionIsLogged() {
    String url = restHelper.toUrl(RestEndpoints.URL_CLASSIFICATIONS_ID, "non-existing-id");

    ThrowingCallable httpCall =
        () ->
            restClient
                .delete()
                .uri(url)
                .headers(headers -> headers.addAll(RestHelper.generateHeadersForUser("teamlead-1")))
                .retrieve()
                .toEntity(ClassificationSummaryPagedRepresentationModel.class);

    assertThatThrownBy(httpCall)
        .isInstanceOf(HttpStatusCodeException.class)
        .hasMessageContaining("non-existing-id");
  }

  @Test
  void should_ThrowExpressiveError_When_AQueryParameterIsInvalid() throws Exception {
    String url = restHelper.toUrl(RestEndpoints.URL_WORKBASKET) + "?required-permission=GROU";

    ThrowingCallable httpCall =
        () ->
            restClient
                .get()
                .uri(url)
                .headers(headers -> headers.addAll(RestHelper.generateHeadersForUser("admin")))
                .retrieve()
                .toEntity(WorkbasketSummaryPagedRepresentationModel.class);

    List<String> expectedValues =
        Arrays.stream(WorkbasketPermission.values()).map(Object::toString).toList();
    ErrorCode errorCode =
        ErrorCode.of(
            "QUERY_PARAMETER_MALFORMED",
            Map.of(
                "malformedQueryParameters",
                List.of(new MalformedQueryParameter("required-permission", "GROU", expectedValues))
                    .toArray(new MalformedQueryParameter[0])));

    assertThatThrownBy(httpCall)
        .isInstanceOf(BadRequest.class)
        .extracting(BadRequest.class::cast)
        .extracting(BadRequest::getResponseBodyAsString)
        .asString()
        .contains(jsonMapper.writeValueAsString(errorCode));
  }

  @Test
  void should_CombineErrors_When_SameQueryParameterDeclarationsAreInvalidMultipleTimes()
      throws Exception {
    String url = restHelper.toUrl(RestEndpoints.URL_WORKBASKET) + "?type=GROU&type=invalid";

    ThrowingCallable httpCall =
        () ->
            restClient
                .get()
                .uri(url)
                .headers(headers -> headers.addAll(RestHelper.generateHeadersForUser("admin")))
                .retrieve()
                .toEntity(WorkbasketSummaryPagedRepresentationModel.class);

    List<String> expectedValuesForQueryParameterType =
        Arrays.stream(WorkbasketType.values()).map(Object::toString).toList();
    ErrorCode errorCode =
        ErrorCode.of(
            "QUERY_PARAMETER_MALFORMED",
            Map.of(
                "malformedQueryParameters",
                List.of(
                        new MalformedQueryParameter(
                            "type", "GROU", expectedValuesForQueryParameterType),
                        new MalformedQueryParameter(
                            "type", "invalid", expectedValuesForQueryParameterType))
                    .toArray(new MalformedQueryParameter[0])));

    assertThatThrownBy(httpCall)
        .isInstanceOf(BadRequest.class)
        .extracting(BadRequest.class::cast)
        .extracting(BadRequest::getResponseBodyAsString)
        .asString()
        .contains(jsonMapper.writeValueAsString(errorCode));
  }

  @Test
  void should_FilterOutValidQueryParameters_When_OnlySomeQueryParametersDeclarationsAreInvalid()
      throws Exception {
    String url = restHelper.toUrl(RestEndpoints.URL_WORKBASKET) + "?type=GROUP&type=invalid";

    ThrowingCallable httpCall =
        () ->
            restClient
                .get()
                .uri(url)
                .headers(headers -> headers.addAll(RestHelper.generateHeadersForUser("admin")))
                .retrieve()
                .toEntity(WorkbasketSummaryPagedRepresentationModel.class);

    List<String> expectedValuesForQueryParameterType =
        Arrays.stream(WorkbasketType.values()).map(Object::toString).toList();
    ErrorCode errorCode =
        ErrorCode.of(
            "QUERY_PARAMETER_MALFORMED",
            Map.of(
                "malformedQueryParameters",
                List.of(
                        new MalformedQueryParameter(
                            "type", "invalid", expectedValuesForQueryParameterType))
                    .toArray(new MalformedQueryParameter[0])));

    assertThatThrownBy(httpCall)
        .isInstanceOf(BadRequest.class)
        .extracting(BadRequest.class::cast)
        .extracting(BadRequest::getResponseBodyAsString)
        .asString()
        .contains(jsonMapper.writeValueAsString(errorCode));
  }

  @Test
  void should_CombineErrors_When_DifferentQueryParametersAreInvalid() throws Exception {
    String url =
        restHelper.toUrl(RestEndpoints.URL_WORKBASKET) + "?type=GROU&required-permission=invalid";

    ThrowingCallable httpCall =
        () ->
            restClient
                .get()
                .uri(url)
                .headers(headers -> headers.addAll(RestHelper.generateHeadersForUser("admin")))
                .retrieve()
                .toEntity(WorkbasketSummaryPagedRepresentationModel.class);

    List<String> expectedValuesForQueryParameterType =
        Arrays.stream(WorkbasketType.values()).map(Object::toString).toList();
    List<String> expectedValuesForQueryParameterRequiredPermission =
        Arrays.stream(WorkbasketPermission.values()).map(Object::toString).toList();
    ErrorCode errorCode =
        ErrorCode.of(
            "QUERY_PARAMETER_MALFORMED",
            Map.of(
                "malformedQueryParameters",
                List.of(
                        new MalformedQueryParameter(
                            "type", "GROU", expectedValuesForQueryParameterType),
                        new MalformedQueryParameter(
                            "required-permission",
                            "invalid",
                            expectedValuesForQueryParameterRequiredPermission))
                    .toArray(new MalformedQueryParameter[0])));

    assertThatThrownBy(httpCall)
        .isInstanceOf(BadRequest.class)
        .extracting(BadRequest.class::cast)
        .extracting(BadRequest::getResponseBodyAsString)
        .asString()
        .contains(jsonMapper.writeValueAsString(errorCode));
  }

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "GET    | tasks?planned=x                           | planned          | x",
        "GET    | tasks?planned=2020-01-01T00:00:00Z&planned=x | planned       | x",
        "GET    | tasks?planned-from=x                      | planned-from     | x",
        "GET    | tasks?por=notjson                         | por              | notjson",
        "GET    | tasks?priority=1&priority=abc             | priority         | 1,abc",
        "GET    | tasks?is-read=abc                         | is-read          | abc",
        "DELETE | tasks/TKI:abc/claim?keepOwner=abc         | keepOwner        | abc",
        "GET    | monitor/workbasket-priority-report?columnHeader=notjson | columnHeader | notjson",
        "GET    | monitor/workbasket-priority-report?columnHeader=null | columnHeader  | null",
        "GET    | tasks?por=null                            | por              | null",
        "GET    | tasks?por=%7B%7D                          | por              | %7B%7D",
        "GET    | tasks?sor=%7B%22id%22:%22x%22%7D          | sor              |"
            + " %7B%22id%22:%22x%22%7D",
        "POST   | tasks/select-and-claim?por=null           | por              | null",
      })
  void should_NameMalformedQueryParameterAndHideJavaInternals(
      String method, String path, String queryParameter, String actualValue) {
    String body = getBodyOfBadRequest(HttpMethod.valueOf(method), path);

    assertThat(body)
        .contains("\"key\":\"QUERY_PARAMETER_MALFORMED\"")
        .contains("\"queryParameter\":\"" + queryParameter + "\"")
        .contains("\"actualValue\":\"" + actualValue + "\"")
        .contains("\"message\":\"Malformed query parameter(s): '" + queryParameter + "'\"")
        .doesNotContain("\"exception\":\"", "java.", "org.springframework", "public ");
  }

  @Test
  void should_ListExpectedValues_When_AnEnumRequestParameterIsMalformed() {
    String body =
        getBodyOfBadRequest(HttpMethod.GET, "monitor/task-status-report?state=READY&state=FOO");

    assertThat(body)
        .contains("\"key\":\"QUERY_PARAMETER_MALFORMED\"")
        .contains("\"queryParameter\":\"state\"")
        .contains("\"actualValue\":\"FOO\"")
        .contains("\"READY\",\"CLAIMED\"")
        .doesNotContain("\"exception\":\"", "java.", "org.springframework", "public ");
  }

  @Test
  void should_KeepMessage_When_RequestParametersAreUnknown() {
    String body = getBodyOfBadRequest(HttpMethod.GET, "tasks?foo=1");

    assertThat(body)
        .contains("\"key\":\"INVALID_ARGUMENT\"")
        .contains("\"message\":\"Unknown request parameters found: [foo]\"");
  }

  @Test
  void should_ReturnInvalidArgument_When_TimeIntervalIsInvalid() {
    String body =
        getBodyOfBadRequest(
            HttpMethod.GET, "tasks?planned=2021-01-01T00:00:00Z&planned=2020-01-01T00:00:00Z");

    assertThat(body)
        .contains("\"key\":\"INVALID_ARGUMENT\"")
        .contains(InvalidArgumentException.class.getName());
  }

  @Test
  void should_NotRevealParserDetails_When_RequestBodyIsNotReadable() {
    String body = getBodyOfBadRequest(HttpMethod.POST, "tasks", "notjson");

    assertThat(body).doesNotContain("java.", "org.springframework", "jackson", "Unrecognized");
  }

  private String getBodyOfBadRequest(HttpMethod method, String path) {
    return getBodyOfBadRequest(method, path, null);
  }

  private String getBodyOfBadRequest(HttpMethod method, String path, String requestBody) {
    RestClient.RequestBodySpec request =
        restClient
            .method(method)
            .uri(URI.create(restHelper.toUrl("/api/v1/") + path))
            .headers(headers -> headers.addAll(RestHelper.generateHeadersForUser("admin")));
    if (requestBody != null) {
      request.body(requestBody);
    }
    return request.exchange((req, res) -> {
      assertThat(res.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
      return new String(res.getBody().readAllBytes(), StandardCharsets.UTF_8);
    });
  }
}
