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

package io.kadai.spi.task.api;

import io.kadai.common.api.KadaiInitializable;
import io.kadai.task.api.exceptions.TransferCheckException;
import io.kadai.task.api.models.Task;
import io.kadai.workbasket.api.models.Workbasket;

/**
 * The BeforeTransferTaskProvider allows to implement customized validation logic before a
 * {@linkplain Task} is transferred to a destination {@linkplain Workbasket}.
 *
 * <p>Implementations can deny the transfer by throwing a {@linkplain TransferCheckException}.
 */
public interface BeforeTransferTaskProvider extends KadaiInitializable {

  /**
   * Validate whether the transfer of a {@linkplain Task} to the given destination {@linkplain
   * Workbasket} is allowed.
   *
   * <p>This SPI is executed within the same transaction staple as the transfer operation (e.g.
   * {@linkplain io.kadai.task.api.TaskService#transfer(String, String)} or {@linkplain
   * io.kadai.task.api.TaskService#transferTasks(String, java.util.List)}).
   *
   * <p>This SPI is executed with the same {@linkplain io.kadai.common.api.security.UserPrincipal}
   * and {@linkplain io.kadai.common.api.security.GroupPrincipal} as in the transfer operation.
   *
   * <p>If the {@linkplain Task} is modified concurrently, the operation reads the {@linkplain Task}
   * again and retries. Therefore, this SPI may be called more than once per operation.
   *
   * <p>When {@linkplain Task Tasks} are transferred in bulk, all {@linkplain Task Tasks} are
   * checked before any of them is transferred. If the transfer of any {@linkplain Task} is denied,
   * none of them is transferred. {@linkplain Task Tasks} which are modified concurrently are
   * checked again when their transfer is retried, after the other {@linkplain Task Tasks} have
   * been transferred. If the transfer of such a {@linkplain Task} is denied then, only this
   * {@linkplain Task} is not transferred.
   *
   * @param task the {@linkplain Task} that is about to be transferred
   * @param destinationWorkbasket the destination {@linkplain Workbasket} the {@linkplain Task} will
   *     be transferred to
   * @throws TransferCheckException if the transfer is not allowed
   */
  void checkTransferAllowed(Task task, Workbasket destinationWorkbasket)
      throws TransferCheckException;
}
