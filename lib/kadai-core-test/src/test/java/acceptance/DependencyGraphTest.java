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

package acceptance;

import static org.assertj.core.api.Assertions.assertThat;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;

class DependencyGraphTest {

  @Test
  void should_FindNothing_When_DependenciesHaveNoCycle() {
    DependencyGraph graph = graphOf("a -> b", "b -> c", "a -> c");

    assertThat(graph.findCyclicDependencies()).isEmpty();
  }

  @Test
  void should_FindAllDependenciesOfCycle_When_CycleHasSeveralNodes() {
    DependencyGraph graph = graphOf("a -> b", "b -> c", "c -> a");

    assertThat(graph.findCyclicDependencies()).containsOnlyKeys("a -> b", "b -> c", "c -> a");
  }

  @Test
  void should_IgnoreDependenciesFromAndToCycle_When_TheyAreNotPartOfIt() {
    DependencyGraph graph = graphOf("x -> a", "a -> b", "b -> a", "b -> y", "x -> y");

    assertThat(graph.findCyclicDependencies()).containsOnlyKeys("a -> b", "b -> a");
  }

  @Test
  void should_FindNewDependency_When_ItClosesAnotherCycleOfAlreadyCyclicNodes() {
    DependencyGraph graph = graphOf("a -> b", "b -> c", "c -> a", "a -> c");

    assertThat(graph.findCyclicDependencies())
        .containsOnlyKeys("a -> b", "b -> c", "c -> a", "a -> c");
  }

  @Test
  void should_IgnoreDependency_When_NodeDependsOnItself() {
    DependencyGraph graph = graphOf("a -> a", "a -> b", "b -> a");

    assertThat(graph.findCyclicDependencies()).containsOnlyKeys("a -> b", "b -> a");
  }

  @Test
  void should_FindSameDependencies_When_OrderChanges() {
    DependencyGraph graph = graphOf("a -> b", "b -> c", "c -> a");
    DependencyGraph reorderedGraph = graphOf("c -> a", "b -> c", "a -> b");

    assertThat(reorderedGraph.findCyclicDependencies().keySet())
        .containsExactlyElementsOf(graph.findCyclicDependencies().keySet());
  }

  @Test
  void should_DescribeCauseOfDependency_When_ClassesDependOnEachOther() {
    DependencyGraph graph =
        DependencyGraph.of(
            new ClassFileImporter().importClasses(Ping.class, Pong.class),
            JavaClass::getSimpleName);

    assertThat(graph.findCyclicDependencies())
        .containsOnlyKeys("Ping -> Pong", "Pong -> Ping")
        .hasEntrySatisfying(
            "Ping -> Pong", description -> assertThat(description).contains("Ping.pongs"));
  }

  private static DependencyGraph graphOf(String... dependencies) {
    DependencyGraph graph = new DependencyGraph();
    for (String dependency : dependencies) {
      String[] nodes = dependency.split(" -> ");
      graph.addDependency(nodes[0], nodes[1], dependency);
    }
    return graph;
  }

  private static class Ping {
    Pong[] pongs;
  }

  private static class Pong {
    Ping ping;
  }
}
