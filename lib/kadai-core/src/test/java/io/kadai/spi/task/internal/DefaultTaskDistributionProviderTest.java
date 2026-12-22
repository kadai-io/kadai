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

package io.kadai.spi.task.internal;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.kadai.common.api.exceptions.InvalidArgumentException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class DefaultTaskDistributionProviderTest {

  private final DefaultTaskDistributionProvider provider = new DefaultTaskDistributionProvider();

  @Test
  void should_ThrowInvalidArgumentException_When_ThereAreNoTasks() {
    assertThatThrownBy(() -> provider.distributeTasks(List.of(), List.of("WBI:1"), Map.of()))
        .isInstanceOf(InvalidArgumentException.class)
        .hasMessage("Task Ids list cannot be null or empty.");
  }

  @Test
  void should_ThrowInvalidArgumentException_When_ThereAreNoDestinations() {
    assertThatThrownBy(() -> provider.distributeTasks(List.of("TKI:1"), List.of(), Map.of()))
        .isInstanceOf(InvalidArgumentException.class)
        .hasMessage("Ids of destinationWorkbaskets cannot be null or empty.");
  }
}
