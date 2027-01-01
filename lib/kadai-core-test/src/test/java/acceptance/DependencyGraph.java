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

import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.Function;

/**
 * Directed graph of the dependencies between parts of the code, e.g. packages or classes.
 *
 * <p>It answers which dependencies are part of a cycle instead of listing the cycles. The number of
 * cycles grows exponentially with the number of dependencies, while every new cycle still shows up
 * here: it needs at least one dependency which did not exist before, and that one is part of a
 * cycle.
 */
class DependencyGraph {

  /** Maps source to target to a description of one place in the code causing the dependency. */
  private final SortedMap<String, SortedMap<String, String>> dependencies = new TreeMap<>();

  /**
   * Creates the graph of the dependencies of all given classes.
   *
   * @param classes the classes to analyze
   * @param nodeNaming determines the node a class belongs to
   * @return the graph
   */
  static DependencyGraph of(JavaClasses classes, Function<JavaClass, String> nodeNaming) {
    DependencyGraph graph = new DependencyGraph();
    for (JavaClass javaClass : classes) {
      for (Dependency dependency : javaClass.getDirectDependenciesFromSelf()) {
        graph.addDependency(
            nodeNaming.apply(javaClass),
            nodeNaming.apply(dependency.getTargetClass().getBaseComponentType()),
            dependency.getDescription());
      }
    }
    return graph;
  }

  void addDependency(String source, String target, String description) {
    dependencies.computeIfAbsent(source, s -> new TreeMap<>()).putIfAbsent(target, description);
  }

  /**
   * Finds all dependencies which are part of at least one cycle. Dependencies of a node on itself
   * are no cycle.
   *
   * @return the dependencies as <code>source -> target</code>, mapped to the description of one
   *     place in the code causing them
   */
  SortedMap<String, String> findCyclicDependencies() {
    Map<String, Set<String>> reachableNodes = new HashMap<>();
    SortedMap<String, String> cyclicDependencies = new TreeMap<>();
    dependencies.forEach((source, targets) ->
        targets.forEach((target, description) -> {
          if (!source.equals(target)
              && reachableNodes
                  .computeIfAbsent(target, this::findReachableNodes)
                  .contains(source)) {
            cyclicDependencies.put(source + " -> " + target, description);
          }
        }));
    return cyclicDependencies;
  }

  private Set<String> findReachableNodes(String start) {
    Set<String> reachableNodes = new HashSet<>();
    Deque<String> nodesToVisit = new ArrayDeque<>(Set.of(start));
    while (!nodesToVisit.isEmpty()) {
      for (String target :
          dependencies.getOrDefault(nodesToVisit.pop(), Collections.emptySortedMap()).keySet()) {
        if (reachableNodes.add(target)) {
          nodesToVisit.push(target);
        }
      }
    }
    return reachableNodes;
  }
}
