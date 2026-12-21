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

import { TestBed } from '@angular/core/testing';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { TaskService } from './task.service';
import { RuntimeConfigService } from 'app/shared/services/runtime-config/runtime-config.service';
import { Task } from 'app/workplace/models/task';
import { Observable } from 'rxjs';

describe('TaskService', () => {
  let service: TaskService;
  let httpMock: HttpTestingController;

  const runtimeConfigServiceMock = { kadaiRestUrl: 'http://test' };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        TaskService,
        provideHttpClientTesting(),
        { provide: RuntimeConfigService, useValue: runtimeConfigServiceMock }
      ]
    });

    service = TestBed.inject(TaskService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });

  describe('url getter', () => {
    it('should return base url from startup service plus /v1/tasks', () => {
      expect(service.url).toBe('http://test/v1/tasks');
    });
  });

  describe('findTasksWithWorkbasket', () => {
    it('should make a GET request to tasks url with query params', () => {
      const filterParam = { workbasketId: ['wb-1'] };
      const sortParam = {};
      const pagingParam = { 'page-size': 10 };

      service.findTasksWithWorkbasket(filterParam as any, sortParam as any, pagingParam as any).subscribe();

      const req = httpMock.expectOne((r) => r.url.includes('/v1/tasks'));
      expect(req.request.method).toBe('GET');
      req.flush({ tasks: [] });
    });
  });

  describe('getTask', () => {
    it('should make a GET request to /tasks/{id}', () => {
      service.getTask('task-123').subscribe();

      const req = httpMock.expectOne('http://test/v1/tasks/task-123');
      expect(req.request.method).toBe('GET');
      req.flush({ taskId: 'task-123' });
    });
  });

  describe('completeTask', () => {
    it('should make a POST request to /tasks/{id}/complete', () => {
      service.completeTask('task-456').subscribe();

      const req = httpMock.expectOne('http://test/v1/tasks/task-456/complete');
      expect(req.request.method).toBe('POST');
      req.flush({ taskId: 'task-456' });
    });
  });

  describe('claimTask', () => {
    it('should make a POST request to /tasks/{id}/claim', () => {
      service.claimTask('task-789').subscribe();

      const req = httpMock.expectOne('http://test/v1/tasks/task-789/claim');
      expect(req.request.method).toBe('POST');
      req.flush({ taskId: 'task-789' });
    });
  });

  describe('cancelClaimTask', () => {
    it('should make a DELETE request to /tasks/{id}/claim', () => {
      service.cancelClaimTask('task-abc').subscribe();

      const req = httpMock.expectOne('http://test/v1/tasks/task-abc/claim');
      expect(req.request.method).toBe('DELETE');
      req.flush({});
    });
  });

  describe('transferTask', () => {
    it('should make a POST request to /tasks/{taskId}/transfer/{workbasketId}', () => {
      service.transferTask('task-1', 'wb-2').subscribe();

      const req = httpMock.expectOne('http://test/v1/tasks/task-1/transfer/wb-2');
      expect(req.request.method).toBe('POST');
      req.flush({});
    });
  });

  describe('reopenTask', () => {
    it('should make a POST request to /tasks/{taskId}/reopen', () => {
      const mockTask = new Task('task-789');

      service.reopenTask('task-789').subscribe((task) => {
        expect(task).toEqual(mockTask);
      });

      const req = httpMock.expectOne('http://test/v1/tasks/task-789/reopen');
      expect(req.request.method).toBe('POST');
      expect(req.request.body).toBe('');
      req.flush(mockTask);
    });
  });

  describe('updateTask', () => {
    it('should make a PUT request to /tasks/{taskId}', () => {
      const task = new Task('task-update');
      service.updateTask(task).subscribe();

      const req = httpMock.expectOne('http://test/v1/tasks/task-update');
      expect(req.request.method).toBe('PUT');
      req.flush({ taskId: 'task-update' });
    });

    it('should convert date attributes to ISO strings via convertTasksDatesToGMT', () => {
      const task = new Task('task-dates');
      task.created = '2024-01-15T10:00:00.000Z';
      task.planned = '2024-01-16T08:00:00.000Z';
      task.due = '2024-01-17T12:00:00.000Z';

      service.updateTask(task).subscribe();

      const req = httpMock.expectOne('http://test/v1/tasks/task-dates');
      expect(req.request.method).toBe('PUT');
      const body = req.request.body;
      expect(body.created).toBe(new Date('2024-01-15T10:00:00.000Z').toISOString());
      expect(body.planned).toBe(new Date('2024-01-16T08:00:00.000Z').toISOString());
      expect(body.due).toBe(new Date('2024-01-17T12:00:00.000Z').toISOString());
      req.flush({});
    });

    it('should leave undefined date attributes unchanged', () => {
      const task = new Task('task-no-dates');

      service.updateTask(task).subscribe();

      const req = httpMock.expectOne('http://test/v1/tasks/task-no-dates');
      const body = req.request.body;
      expect(body.created).toBeUndefined();
      expect(body.planned).toBeUndefined();
      req.flush({});
    });
  });

  describe('deleteTask', () => {
    it('should make a DELETE request to /tasks/{taskId}', () => {
      const task = new Task('task-del');
      service.deleteTask(task).subscribe();

      const req = httpMock.expectOne('http://test/v1/tasks/task-del');
      expect(req.request.method).toBe('DELETE');
      req.flush({});
    });
  });

  describe('createTask', () => {
    it('should make a POST request to /tasks', () => {
      const task = new Task('task-new');
      service.createTask(task).subscribe();

      const req = httpMock.expectOne('http://test/v1/tasks');
      expect(req.request.method).toBe('POST');
      expect(req.request.body).toBe(task);
      req.flush({ taskId: 'task-new' });
    });
  });

  describe('URL encoding', () => {
    // [ID as taken from the route or from user input, the same ID as one path segment of the URL]
    const IDS_WITH_SPECIAL_CHARACTERS: [string, string][] = [
      ['a/b', 'a%2Fb'],
      ['../claim', '..%2Fclaim'],
      ['a&b=c', 'a%26b%3Dc'],
      ['a#b', 'a%23b'],
      ['a?b', 'a%3Fb'],
      ['a+b', 'a%2Bb'],
      ['100%', '100%25'],
      ['%2F', '%252F']
    ];

    it.each(IDS_WITH_SPECIAL_CHARACTERS)('should encode the ID %j in the path of every endpoint', (id, encoded) => {
      const task = new Task(id);
      const base = `http://test/v1/tasks/${encoded}`;
      const requests: [Observable<Task>, string, string][] = [
        [service.getTask(id), 'GET', base],
        [service.completeTask(id), 'POST', `${base}/complete`],
        [service.claimTask(id), 'POST', `${base}/claim`],
        [service.cancelClaimTask(id), 'DELETE', `${base}/claim`],
        [service.transferTask(id, id), 'POST', `${base}/transfer/${encoded}`],
        [service.updateTask(task), 'PUT', base],
        [service.deleteTask(task), 'DELETE', base],
        [service.reopenTask(id), 'POST', `${base}/reopen`]
      ];

      requests.forEach(([request$, method, url]) => {
        request$.subscribe();
        const req = httpMock.expectOne(url);
        expect(req.request.method).toBe(method);
        req.flush({});
      });
    });

    it.each(['.', '..'])(
      'should not send a request for the ID %j, which would be resolved as a relative path',
      (id) => {
        const task = new Task(id);

        expect(() => service.getTask(id)).toThrowError(/cannot be used as a segment of a REST URL path/);
        expect(() => service.completeTask(id)).toThrowError(/cannot be used as a segment of a REST URL path/);
        expect(() => service.claimTask(id)).toThrowError(/cannot be used as a segment of a REST URL path/);
        expect(() => service.cancelClaimTask(id)).toThrowError(/cannot be used as a segment of a REST URL path/);
        expect(() => service.transferTask(id, 'wb-1')).toThrowError(/cannot be used as a segment of a REST URL path/);
        expect(() => service.transferTask('task-1', id)).toThrowError(/cannot be used as a segment of a REST URL path/);
        expect(() => service.updateTask(task)).toThrowError(/cannot be used as a segment of a REST URL path/);
        expect(() => service.deleteTask(task)).toThrowError(/cannot be used as a segment of a REST URL path/);
        expect(() => service.reopenTask(id)).toThrowError(/cannot be used as a segment of a REST URL path/);
        httpMock.expectNone(() => true);
      }
    );

    it('should encode the values of the filter parameters', () => {
      service
        .findTasksWithWorkbasket(
          { 'name-like': ['a&b=c#d'], 'custom-1': ['a+b', '100%'], owner: ['../x/y'] },
          { 'sort-by': 'name' } as any,
          { page: 2 } as any
        )
        .subscribe();

      const req = httpMock.expectOne(
        'http://test/v1/tasks?name-like=a%26b%3Dc%23d&custom-1=a%2Bb&custom-1=100%25&owner=..%2Fx%2Fy&sort-by=name&page=2'
      );
      expect(req.request.method).toBe('GET');
      req.flush({ tasks: [] });
    });
  });
});
