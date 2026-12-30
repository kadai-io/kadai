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

package acceptance.workbasket.query;

import static io.kadai.testapi.DefaultTestEntities.defaultTestWorkbasket;
import static io.kadai.workbasket.api.WorkbasketCustomField.CUSTOM_1;
import static io.kadai.workbasket.api.WorkbasketCustomField.CUSTOM_2;
import static io.kadai.workbasket.api.WorkbasketCustomField.CUSTOM_3;
import static io.kadai.workbasket.api.WorkbasketCustomField.CUSTOM_4;
import static io.kadai.workbasket.api.WorkbasketCustomField.CUSTOM_5;
import static io.kadai.workbasket.api.WorkbasketCustomField.CUSTOM_6;
import static io.kadai.workbasket.api.WorkbasketCustomField.CUSTOM_7;
import static io.kadai.workbasket.api.WorkbasketCustomField.CUSTOM_8;
import static io.kadai.workbasket.api.WorkbasketQueryColumnName.ID;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

import io.kadai.common.api.TimeInterval;
import io.kadai.testapi.KadaiInject;
import io.kadai.testapi.KadaiIntegrationTest;
import io.kadai.testapi.builder.WorkbasketAccessItemBuilder;
import io.kadai.testapi.builder.WorkbasketBuilder;
import io.kadai.testapi.security.WithAccessId;
import io.kadai.workbasket.api.WorkbasketCustomField;
import io.kadai.workbasket.api.WorkbasketPermission;
import io.kadai.workbasket.api.WorkbasketQuery;
import io.kadai.workbasket.api.WorkbasketService;
import io.kadai.workbasket.api.WorkbasketType;
import io.kadai.workbasket.api.models.WorkbasketSummary;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Compares {@code list()}, {@code count()} and {@code listValues()} of the workbasket query. */
@KadaiIntegrationTest
class QueryWorkbasketConsistencyAccTest {

  private static final Instant ALPHA_TIMESTAMP = Instant.parse("2026-01-01T12:00:00Z");
  private static final Instant BETA_TIMESTAMP = Instant.parse("2026-06-01T12:00:00Z");
  private static final TimeInterval AROUND_ALPHA_TIMESTAMP =
      new TimeInterval(ALPHA_TIMESTAMP.minusSeconds(60), ALPHA_TIMESTAMP.plusSeconds(60));

  @KadaiInject WorkbasketService workbasketService;

  String alphaId;
  String betaId;

  @WithAccessId(user = "businessadmin")
  @BeforeAll
  void setup() throws Exception {
    alphaId =
        workbasket("Alpha")
            .domain("DOMAIN_A")
            .type(WorkbasketType.GROUP)
            .created(ALPHA_TIMESTAMP)
            .modified(ALPHA_TIMESTAMP)
            .markedForDeletion(false)
            .buildAndStore(workbasketService)
            .getId();
    betaId =
        workbasket("Beta")
            .domain("DOMAIN_B")
            .type(WorkbasketType.TOPIC)
            .created(BETA_TIMESTAMP)
            .modified(BETA_TIMESTAMP)
            .markedForDeletion(true)
            .buildAndStore(workbasketService)
            .getId();

    grant(alphaId, WorkbasketPermission.READ, WorkbasketPermission.APPEND);
    grant(betaId, WorkbasketPermission.READ);
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("filtersMatchingAlpha")
  @WithAccessId(user = "user-1-1")
  void should_ReturnSameWorkbaskets_For_EveryFilter(
      String description, UnaryOperator<WorkbasketQuery> filter) {
    assertResult(filter, alphaId);
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("inFiltersWithValuesInOtherCase")
  @WithAccessId(user = "user-1-1")
  void should_ReturnNothing_When_ValueOfInFilterDiffersInCase(
      String description, UnaryOperator<WorkbasketQuery> filter) {
    assertResult(filter);
  }

  @WithAccessId(user = "user-1-1")
  @Test
  void should_ReturnOnlyMarkedWorkbaskets_When_FilteringForMarkedForDeletion() {
    assertResult(query -> query.markedForDeletion(true), betaId);
  }

  @WithAccessId(user = "user-1-1")
  @Test
  void should_ReturnAllWorkbaskets_When_NotFiltering() {
    assertResult(query -> query, alphaId, betaId);
  }

  @WithAccessId(user = "user-1-1")
  @Test
  void should_CheckOnlyReadPermission_When_CallerHasPermissionsGetsNoPermission() {
    assertResult(query -> query.callerHasPermissions(), alphaId, betaId);
  }

  @WithAccessId(user = "businessadmin")
  @Test
  void should_ReturnSameWorkbaskets_When_FilteringForAccessIdsWithPermissions() throws Exception {
    List<WorkbasketPermission> permissions = List.of(WorkbasketPermission.APPEND);

    assertThat(query().accessIdsHavePermissions(permissions, "User-1-1").list())
        .extracting(WorkbasketSummary::getId)
        .containsExactly(alphaId);
    assertThat(query().accessIdsHavePermissions(permissions, "User-1-1").count()).isEqualTo(1);
    assertThat(query().accessIdsHavePermissions(permissions, "User-1-1").listValues(ID, null))
        .containsExactly(alphaId);
  }

  Stream<Arguments> filtersMatchingAlpha() {
    return Stream.of(
        filter("idIn", query -> query.idIn(alphaId)),
        filter("keyIn", query -> query.keyIn("Key-Alpha")),
        filter("keyLike", query -> query.keyLike("kEY-aL%")),
        filter("nameIn", query -> query.nameIn("Name-Alpha")),
        filter("nameLike", query -> query.nameLike("nAME-aL%")),
        filter("keyOrNameLike", query -> query.keyOrNameLike("nAME-aL%")),
        filter("domainIn", query -> query.domainIn("DOMAIN_A")),
        filter("domainLike", query -> query.domainLike("%iN_a")),
        filter("typeIn", query -> query.typeIn(WorkbasketType.GROUP)),
        filter("createdWithin", query -> query.createdWithin(AROUND_ALPHA_TIMESTAMP)),
        filter("modifiedWithin", query -> query.modifiedWithin(AROUND_ALPHA_TIMESTAMP)),
        filter("descriptionLike", query -> query.descriptionLike("dESCRIPTION-aL%")),
        filter("ownerIn", query -> query.ownerIn("Owner-Alpha")),
        filter("ownerLike", query -> query.ownerLike("oWNER-aL%")),
        customIn(CUSTOM_1, "Custom1-Alpha"),
        customIn(CUSTOM_2, "Custom2-Alpha"),
        customIn(CUSTOM_3, "Custom3-Alpha"),
        customIn(CUSTOM_4, "Custom4-Alpha"),
        customIn(CUSTOM_5, "Custom5-Alpha"),
        customIn(CUSTOM_6, "Custom6-Alpha"),
        customIn(CUSTOM_7, "Custom7-Alpha"),
        customIn(CUSTOM_8, "Custom8-Alpha"),
        customLike(CUSTOM_1, "cUSTOM1-aL%"),
        customLike(CUSTOM_2, "cUSTOM2-aL%"),
        customLike(CUSTOM_3, "cUSTOM3-aL%"),
        customLike(CUSTOM_4, "cUSTOM4-aL%"),
        customLike(CUSTOM_5, "cUSTOM5-aL%"),
        customLike(CUSTOM_6, "cUSTOM6-aL%"),
        customLike(CUSTOM_7, "cUSTOM7-aL%"),
        customLike(CUSTOM_8, "cUSTOM8-aL%"),
        filter("orgLevel1In", query -> query.orgLevel1In("OrgLevel1-Alpha")),
        filter("orgLevel2In", query -> query.orgLevel2In("OrgLevel2-Alpha")),
        filter("orgLevel3In", query -> query.orgLevel3In("OrgLevel3-Alpha")),
        filter("orgLevel4In", query -> query.orgLevel4In("OrgLevel4-Alpha")),
        filter("orgLevel1Like", query -> query.orgLevel1Like("oRGlEVEL1-aL%")),
        filter("orgLevel2Like", query -> query.orgLevel2Like("oRGlEVEL2-aL%")),
        filter("orgLevel3Like", query -> query.orgLevel3Like("oRGlEVEL3-aL%")),
        filter("orgLevel4Like", query -> query.orgLevel4Like("oRGlEVEL4-aL%")),
        filter("markedForDeletion", query -> query.markedForDeletion(false)),
        filter(
            "callerHasPermissions",
            query -> query.callerHasPermissions(WorkbasketPermission.APPEND)));
  }

  Stream<Arguments> inFiltersWithValuesInOtherCase() {
    return Stream.of(
        filter("keyIn", query -> query.keyIn("key-alpha")),
        filter("nameIn", query -> query.nameIn("name-alpha")),
        filter("ownerIn", query -> query.ownerIn("owner-alpha")),
        customIn(CUSTOM_1, "custom1-alpha"),
        customIn(CUSTOM_2, "custom2-alpha"),
        customIn(CUSTOM_3, "custom3-alpha"),
        customIn(CUSTOM_4, "custom4-alpha"),
        customIn(CUSTOM_5, "custom5-alpha"),
        customIn(CUSTOM_6, "custom6-alpha"),
        customIn(CUSTOM_7, "custom7-alpha"),
        customIn(CUSTOM_8, "custom8-alpha"),
        filter("orgLevel1In", query -> query.orgLevel1In("orglevel1-alpha")),
        filter("orgLevel2In", query -> query.orgLevel2In("orglevel2-alpha")),
        filter("orgLevel3In", query -> query.orgLevel3In("orglevel3-alpha")),
        filter("orgLevel4In", query -> query.orgLevel4In("orglevel4-alpha")));
  }

  private static Arguments filter(String description, UnaryOperator<WorkbasketQuery> filter) {
    return arguments(description, filter);
  }

  private static Arguments customIn(WorkbasketCustomField field, String value) {
    return filter(field + " in " + value, query -> query.customAttributeIn(field, value));
  }

  private static Arguments customLike(WorkbasketCustomField field, String value) {
    return filter(field + " like " + value, query -> query.customAttributeLike(field, value));
  }

  private static WorkbasketBuilder workbasket(String suffix) {
    WorkbasketBuilder builder =
        defaultTestWorkbasket()
            .key("Key-" + suffix)
            .name("Name-" + suffix)
            .description("Description-" + suffix)
            .owner("Owner-" + suffix)
            .orgLevel1("OrgLevel1-" + suffix)
            .orgLevel2("OrgLevel2-" + suffix)
            .orgLevel3("OrgLevel3-" + suffix)
            .orgLevel4("OrgLevel4-" + suffix);
    Arrays.stream(WorkbasketCustomField.values())
        .forEach(field ->
            builder.customAttribute(
                field, field.name().replace("CUSTOM_", "Custom") + "-" + suffix));
    return builder;
  }

  private void grant(String workbasketId, WorkbasketPermission... permissions) throws Exception {
    WorkbasketAccessItemBuilder builder =
        WorkbasketAccessItemBuilder.newWorkbasketAccessItem()
            .workbasketId(workbasketId)
            .accessId("user-1-1");
    Arrays.stream(permissions).forEach(builder::permission);
    builder.buildAndStore(workbasketService);
  }

  private WorkbasketQuery query() {
    return workbasketService.createWorkbasketQuery();
  }

  private void assertResult(UnaryOperator<WorkbasketQuery> filter, String... expectedIds) {
    assertThat(filter.apply(query()).list())
        .extracting(WorkbasketSummary::getId)
        .containsExactlyInAnyOrder(expectedIds);
    assertThat(filter.apply(query()).count()).isEqualTo(expectedIds.length);
    assertThat(filter.apply(query()).listValues(ID, null)).containsExactlyInAnyOrder(expectedIds);
  }
}
