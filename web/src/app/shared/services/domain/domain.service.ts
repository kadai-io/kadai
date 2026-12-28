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

import { inject, Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { RuntimeConfigService } from 'app/shared/services/runtime-config/runtime-config.service';

@Injectable({
  providedIn: 'root'
})
export class DomainService {
  private httpClient = inject(HttpClient);
  private runtimeConfigService = inject(RuntimeConfigService);

  get url(): string {
    return this.runtimeConfigService.kadaiRestUrl + '/v1/domains';
  }

  getDomains(): Observable<string[]> {
    return this.httpClient.get<string[]>(this.url);
  }
}
