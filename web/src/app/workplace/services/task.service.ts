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

import { Task } from 'app/workplace/models/task';
import { Observable } from 'rxjs';
import { HttpClient } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { TaskResource } from 'app/workplace/models/task-resource';
import { Sorting, TaskQuerySortParameter } from 'app/shared/models/sorting';
import { RuntimeConfigService } from 'app/shared/services/runtime-config/runtime-config.service';
import { asUrlQueryString } from 'app/shared/util/query-parameters-v2';
import { encodePathSegment } from 'app/shared/util/url-encoding';
import { TaskQueryFilterParameter } from 'app/shared/models/task-query-filter-parameter';
import { QueryPagingParameter } from 'app/shared/models/query-paging-parameter';

@Injectable({
  providedIn: 'root'
})
export class TaskService {
  private httpClient = inject(HttpClient);
  private runtimeConfigService = inject(RuntimeConfigService);

  get url(): string {
    return this.runtimeConfigService.kadaiRestUrl + '/v1/tasks';
  }

  private static convertTasksDatesToGMT(task: Task): Task {
    const timeAttributes = ['created', 'claimed', 'completed', 'modified', 'planned', 'due'];
    timeAttributes.forEach((attributeName) => {
      if ((task as any)[attributeName]) {
        (task as any)[attributeName] = new Date((task as any)[attributeName]).toISOString();
      }
    });
    return task;
  }

  findTasksWithWorkbasket(
    filterParameter: TaskQueryFilterParameter,
    sortParameter: Sorting<TaskQuerySortParameter>,
    pagingParameter: QueryPagingParameter
  ): Observable<TaskResource> {
    const url = `${this.url}${asUrlQueryString({ ...filterParameter, ...sortParameter, ...pagingParameter })}`;
    return this.httpClient.get<TaskResource>(url);
  }

  getTask(id: string): Observable<Task> {
    return this.httpClient.get<Task>(`${this.url}/${encodePathSegment(id)}`);
  }

  completeTask(id: string): Observable<Task> {
    return this.httpClient.post<Task>(`${this.url}/${encodePathSegment(id)}/complete`, '');
  }

  claimTask(id: string): Observable<Task> {
    return this.httpClient.post<Task>(`${this.url}/${encodePathSegment(id)}/claim`, 'test');
  }

  cancelClaimTask(id: string): Observable<Task> {
    return this.httpClient.delete<Task>(`${this.url}/${encodePathSegment(id)}/claim`);
  }

  transferTask(taskId: string, workbasketId: string): Observable<Task> {
    return this.httpClient.post<Task>(
      `${this.url}/${encodePathSegment(taskId)}/transfer/${encodePathSegment(workbasketId)}`,
      ''
    );
  }

  updateTask(task: Task): Observable<Task> {
    const taskConv = TaskService.convertTasksDatesToGMT(task);
    return this.httpClient.put<Task>(`${this.url}/${encodePathSegment(task.taskId)}`, taskConv);
  }

  deleteTask(task: Task): Observable<Task> {
    return this.httpClient.delete<Task>(`${this.url}/${encodePathSegment(task.taskId)}`);
  }

  createTask(task: Task): Observable<Task> {
    return this.httpClient.post<Task>(this.url, task);
  }

  reopenTask(taskId: string): Observable<Task> {
    return this.httpClient.post<Task>(`${this.url}/${encodePathSegment(taskId)}/reopen`, '');
  }
}
