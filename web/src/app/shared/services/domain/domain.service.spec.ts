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
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { DomainService } from './domain.service';
import { RuntimeConfigService } from 'app/shared/services/runtime-config/runtime-config.service';

const REST_URL = 'http://localhost:8080/kadai';
const DOMAINS_URL = `${REST_URL}/v1/domains`;

describe('DomainService', () => {
  let service: DomainService;
  let httpTesting: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: RuntimeConfigService, useValue: { kadaiRestUrl: REST_URL } }
      ]
    });

    service = TestBed.inject(DomainService);
    httpTesting = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    httpTesting.verify();
  });

  it('should return the domains url', () => {
    expect(service.url).toBe(DOMAINS_URL);
  });

  it('should get the domains from the backend', () => {
    let domains: string[] | undefined;
    service.getDomains().subscribe((value) => (domains = value));

    const req = httpTesting.expectOne(DOMAINS_URL);
    expect(req.request.method).toBe('GET');
    req.flush(['DOMAIN_A', 'DOMAIN_B', '']);

    expect(domains).toEqual(['DOMAIN_A', 'DOMAIN_B', '']);
  });
});
