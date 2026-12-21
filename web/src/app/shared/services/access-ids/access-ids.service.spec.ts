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
import { AccessIdsService } from './access-ids.service';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { RuntimeConfigService } from 'app/shared/services/runtime-config/runtime-config.service';
import { firstValueFrom, Observable } from 'rxjs';

const REST_URL = 'http://localhost:8080/kadai';

describe('AccessIdsService', () => {
  let service: AccessIdsService;
  let httpMock: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        AccessIdsService,
        provideHttpClientTesting(),
        { provide: RuntimeConfigService, useValue: { kadaiRestUrl: REST_URL } }
      ]
    });
    service = TestBed.inject(AccessIdsService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });

  describe('url getter', () => {
    it('should return correct URL', () => {
      expect(service.url).toBe(`${REST_URL}/v1/access-ids`);
    });
  });

  describe('searchForAccessId', () => {
    it('should return empty array when accessId is null', async () => {
      const result = await firstValueFrom(service.searchForAccessId(null as any));
      expect(result).toEqual([]);
    });

    it('should return empty array when accessId is empty string', async () => {
      const result = await firstValueFrom(service.searchForAccessId(''));
      expect(result).toEqual([]);
    });

    it('should return empty array when accessId length < 3', async () => {
      const result = await firstValueFrom(service.searchForAccessId('ab'));
      expect(result).toEqual([]);
    });

    it('should call GET with search param when accessId >= 3 chars', () => {
      const mockResult = [{ accessId: 'user1', name: 'User 1' }];
      service.searchForAccessId('user').subscribe((result) => {
        expect(result).toEqual(mockResult);
      });
      const req = httpMock.expectOne(`${REST_URL}/v1/access-ids?search-for=user`);
      expect(req.request.method).toBe('GET');
      req.flush(mockResult);
    });
  });

  describe('validateAccessId', () => {
    it('should return false without an HTTP request when accessId is null or empty', async () => {
      expect(await firstValueFrom(service.validateAccessId(null as any))).toBe(false);
      expect(await firstValueFrom(service.validateAccessId(''))).toBe(false);
    });

    it('should validate short and special-character IDs through a query parameter', () => {
      service.validateAccessId('kadai:callcenter:ab:ab/a:callcenter').subscribe((result) => {
        expect(result).toBe(true);
      });

      const req = httpMock.expectOne(
        `${REST_URL}/v1/access-ids/validation?access-id=kadai%3Acallcenter%3Aab%3Aab%2Fa%3Acallcenter`
      );
      expect(req.request.method).toBe('GET');
      req.flush(true);
    });

    it('should return false when the backend reports an invalid Access ID', () => {
      service.validateAccessId('ab').subscribe((result) => {
        expect(result).toBe(false);
      });

      const req = httpMock.expectOne(`${REST_URL}/v1/access-ids/validation?access-id=ab`);
      req.flush(false);
    });
  });

  describe('getGroupsByAccessId', () => {
    it('should return empty array when accessId is null', async () => {
      const result = await firstValueFrom(service.getGroupsByAccessId(null as any));
      expect(result).toEqual([]);
    });

    it('should return empty array when accessId length < 3', async () => {
      const result = await firstValueFrom(service.getGroupsByAccessId('ab'));
      expect(result).toEqual([]);
    });

    it('should call GET groups endpoint when accessId >= 3 chars', () => {
      const mockResult = [{ accessId: 'group1', name: 'Group 1' }];
      service.getGroupsByAccessId('user').subscribe((result) => {
        expect(result).toEqual(mockResult);
      });
      const req = httpMock.expectOne(`${REST_URL}/v1/access-ids/groups?access-id=user`);
      expect(req.request.method).toBe('GET');
      req.flush(mockResult);
    });
  });

  describe('getPermissionsByAccessId', () => {
    it('should return empty array when accessId is null', async () => {
      const result = await firstValueFrom(service.getPermissionsByAccessId(null as any));
      expect(result).toEqual([]);
    });

    it('should return empty array when accessId length < 3', async () => {
      const result = await firstValueFrom(service.getPermissionsByAccessId('ab'));
      expect(result).toEqual([]);
    });

    it('should call GET permissions endpoint when accessId >= 3 chars', () => {
      const mockResult = [{ accessId: 'perm1', name: 'Permission 1' }];
      service.getPermissionsByAccessId('user').subscribe((result) => {
        expect(result).toEqual(mockResult);
      });
      const req = httpMock.expectOne(`${REST_URL}/v1/access-ids/permissions?access-id=user`);
      expect(req.request.method).toBe('GET');
      req.flush(mockResult);
    });
  });

  describe('getAccessItems', () => {
    it('should call GET workbasket-access-items with no params', () => {
      const mockResult = { accessItems: [], _links: {} };
      service.getAccessItems().subscribe();
      const req = httpMock.expectOne((r) => r.url.includes('/v1/workbasket-access-items'));
      expect(req.request.method).toBe('GET');
      req.flush(mockResult);
    });
  });

  describe('removeAccessItemsPermissions', () => {
    it('should call DELETE with access-id', () => {
      service.removeAccessItemsPermissions('user1').subscribe();
      const req = httpMock.expectOne((r) => r.url.includes('/v1/workbasket-access-items') && r.method === 'DELETE');
      expect(req.request.method).toBe('DELETE');
      expect(req.request.urlWithParams).toContain('access-id=user1');
      req.flush({});
    });
  });

  describe('URL encoding', () => {
    // [Access ID as typed by the user, the same Access ID as a query value of the URL]
    const ACCESS_IDS_WITH_SPECIAL_CHARACTERS: [string, string][] = [
      ['a&b=c', 'a%26b%3Dc'],
      ['a#b', 'a%23b'],
      ['a+b', 'a%2Bb'],
      ['100%', '100%25'],
      ['../a/b', '..%2Fa%2Fb'],
      ['a b', 'a%20b'],
      ['cn=a,ou=b', 'cn%3Da%2Cou%3Db']
    ];

    it.each(ACCESS_IDS_WITH_SPECIAL_CHARACTERS)(
      'should encode the Access ID %j in every query',
      (accessId, encoded) => {
        const requests: [Observable<unknown>, string, string][] = [
          [service.searchForAccessId(accessId), 'GET', `${REST_URL}/v1/access-ids?search-for=${encoded}`],
          [service.validateAccessId(accessId), 'GET', `${REST_URL}/v1/access-ids/validation?access-id=${encoded}`],
          [service.getGroupsByAccessId(accessId), 'GET', `${REST_URL}/v1/access-ids/groups?access-id=${encoded}`],
          [
            service.getPermissionsByAccessId(accessId),
            'GET',
            `${REST_URL}/v1/access-ids/permissions?access-id=${encoded}`
          ],
          [
            service.getAccessItems({ 'access-id': [accessId], 'access-id-like': [accessId] }),
            'GET',
            `${REST_URL}/v1/workbasket-access-items?access-id=${encoded}&access-id-like=${encoded}`
          ],
          [
            service.removeAccessItemsPermissions(accessId),
            'DELETE',
            `${REST_URL}/v1/workbasket-access-items?access-id=${encoded}`
          ]
        ];

        requests.forEach(([request$, method, url]) => {
          request$.subscribe();
          const req = httpMock.expectOne(url);
          expect(req.request.method).toBe(method);
          req.flush({});
        });
      }
    );

    it('should encode the values of the sort and paging parameters of the access items', () => {
      service
        .getAccessItems(
          { 'workbasket-key-like': ['k&1'] },
          { 'sort-by': 'access-id', order: 'asc' } as any,
          {
            page: 3
          } as any
        )
        .subscribe();

      const req = httpMock.expectOne(
        `${REST_URL}/v1/workbasket-access-items?workbasket-key-like=k%261&sort-by=access-id&order=asc&page=3`
      );
      expect(req.request.method).toBe('GET');
      req.flush({});
    });
  });
});
