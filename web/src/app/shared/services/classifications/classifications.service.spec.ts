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
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { Observable, of } from 'rxjs';
import { ClassificationsService } from './classifications.service';
import { RuntimeConfigService } from 'app/shared/services/runtime-config/runtime-config.service';
import { DomainService } from 'app/shared/services/domain/domain.service';
import { Classification } from 'app/shared/models/classification';

describe('ClassificationsService', () => {
  let service: ClassificationsService;
  let httpMock: HttpTestingController;

  const runtimeConfigServiceMock = { kadaiRestUrl: 'http://test' };

  const mockDomainService = {
    getSelectedDomain: vi.fn().mockReturnValue(of('DOMAIN_A')),
    domainChangedComplete: vi.fn()
  };

  beforeEach(() => {
    vi.clearAllMocks();

    TestBed.configureTestingModule({
      providers: [
        ClassificationsService,

        provideHttpClientTesting(),
        { provide: RuntimeConfigService, useValue: runtimeConfigServiceMock },
        { provide: DomainService, useValue: mockDomainService }
      ]
    });

    service = TestBed.inject(ClassificationsService);
    httpMock = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpMock.verify();
  });

  it('should be created', () => {
    expect(service).toBeTruthy();
  });

  describe('url getter', () => {
    it('should return base URL from the runtime configuration plus /v1/classifications', () => {
      expect(service.url).toBe('http://test/v1/classifications');
    });
  });

  describe('getClassifications', () => {
    it('should make a GET request to the classifications URL', () => {
      service.getClassifications().subscribe();

      const req = httpMock.expectOne((r) => r.url.includes('/v1/classifications'));
      expect(req.request.method).toBe('GET');
      req.flush({ classifications: [] });
    });

    it('should append filter parameters as query string', () => {
      const filterParam = { key: ['TASK'] };
      service.getClassifications(filterParam as any).subscribe();

      const req = httpMock.expectOne((r) => r.url.includes('/v1/classifications'));
      expect(req.request.urlWithParams).toContain('key=TASK');
      req.flush({ classifications: [] });
    });

    it('should work with no parameters', () => {
      service.getClassifications().subscribe();

      const req = httpMock.expectOne('http://test/v1/classifications');
      expect(req.request.method).toBe('GET');
      req.flush({ classifications: [] });
    });
  });

  describe('getClassification', () => {
    it('should make a GET request to /v1/classifications/{id}', () => {
      service.getClassification('clf-123').subscribe();

      const req = httpMock.expectOne('http://test/v1/classifications/clf-123');
      expect(req.request.method).toBe('GET');
      req.flush({ classificationId: 'clf-123' });
    });
  });

  describe('postClassification', () => {
    it('should make a POST request to /v1/classifications', () => {
      const classification: Classification = {
        classificationId: 'new-clf',
        key: 'KEY1',
        domain: 'DOMAIN_A'
      } as Classification;

      service.postClassification(classification).subscribe();

      const req = httpMock.expectOne('http://test/v1/classifications');
      expect(req.request.method).toBe('POST');
      expect(req.request.body).toEqual(classification);
      req.flush({ classificationId: 'new-clf' });
    });
  });

  describe('putClassification', () => {
    it('should make a PUT request to /v1/classifications/{classificationId}', () => {
      const classification: Classification = {
        classificationId: 'clf-upd',
        key: 'KEY2',
        domain: 'DOMAIN_A'
      } as Classification;

      service.putClassification(classification).subscribe();

      const req = httpMock.expectOne('http://test/v1/classifications/clf-upd');
      expect(req.request.method).toBe('PUT');
      expect(req.request.body).toEqual(classification);
      req.flush({ classificationId: 'clf-upd' });
    });

    it('should use classificationId from the classification object in URL', () => {
      const classification: Classification = {
        classificationId: 'specific-id',
        key: 'KEY3',
        domain: 'DOMAIN_B'
      } as Classification;

      service.putClassification(classification).subscribe();

      const req = httpMock.expectOne('http://test/v1/classifications/specific-id');
      expect(req.request.url).toContain('specific-id');
      req.flush({});
    });
  });

  describe('deleteClassification', () => {
    it('should make a DELETE request to /v1/classifications/{id}', () => {
      service.deleteClassification('clf-del').subscribe();

      const req = httpMock.expectOne('http://test/v1/classifications/clf-del');
      expect(req.request.method).toBe('DELETE');
      req.flush({});
    });
  });

  describe('URL encoding', () => {
    // [ID as taken from the route or from user input, the same ID as one path segment of the URL]
    const IDS_WITH_SPECIAL_CHARACTERS: [string, string][] = [
      ['a/b', 'a%2Fb'],
      ['../b', '..%2Fb'],
      ['a&b=c', 'a%26b%3Dc'],
      ['a#b', 'a%23b'],
      ['a?b', 'a%3Fb'],
      ['a+b', 'a%2Bb'],
      ['100%', '100%25']
    ];

    it.each(IDS_WITH_SPECIAL_CHARACTERS)('should encode the ID %j in the path of every endpoint', (id, encoded) => {
      const classification = { classificationId: id } as Classification;
      const url = `http://test/v1/classifications/${encoded}`;
      const requests: [Observable<unknown>, string][] = [
        [service.getClassification(id), 'GET'],
        [service.putClassification(classification), 'PUT'],
        [service.deleteClassification(id), 'DELETE']
      ];

      requests.forEach(([request$, method]) => {
        request$.subscribe();
        const req = httpMock.expectOne(url);
        expect(req.request.method).toBe(method);
        req.flush({});
      });
    });

    it.each(['.', '..'])(
      'should not send a request for the ID %j, which would be resolved as a relative path',
      (id) => {
        expect(() => service.getClassification(id)).toThrowError(/cannot be used as a segment of a REST URL path/);
        expect(() => service.putClassification({ classificationId: id } as Classification)).toThrowError(
          /cannot be used as a segment of a REST URL path/
        );
        expect(() => service.deleteClassification(id)).toThrowError(/cannot be used as a segment of a REST URL path/);
        httpMock.expectNone(() => true);
      }
    );

    it('should encode the values of the filter parameters', () => {
      service.getClassifications({ 'name-like': ['a&b=c#d'], key: ['a+b', '100%'], domain: ['../x'] }).subscribe();

      const req = httpMock.expectOne(
        'http://test/v1/classifications?name-like=a%26b%3Dc%23d&key=a%2Bb&key=100%25&domain=..%2Fx'
      );
      expect(req.request.method).toBe('GET');
      req.flush({ classifications: [] });
    });
  });
});
