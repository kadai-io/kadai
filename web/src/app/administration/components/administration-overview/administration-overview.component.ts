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

import { Component, computed, inject, signal } from '@angular/core';
import { PRIMARY_OUTLET, Router, RouterLink, RouterOutlet } from '@angular/router';
import { Subject } from 'rxjs';
import { Store } from '@ngxs/store';
import { DomainSelectors } from 'app/shared/store/domain-store/domain.selectors';
import { SelectDomain } from 'app/shared/store/domain-store/domain.actions';
import { MASTER_DOMAIN } from 'app/shared/store/domain-store/domain.state';
import { takeUntil } from 'rxjs/operators';
import { KadaiEngineService } from 'app/shared/services/kadai-engine/kadai-engine.service';
import { MatTabLink, MatTabNav, MatTabNavPanel } from '@angular/material/tabs';
import { MatFormField } from '@angular/material/form-field';
import { MatSelect } from '@angular/material/select';
import { MatTooltip } from '@angular/material/tooltip';
import { MatOption } from '@angular/material/core';

@Component({
  selector: 'kadai-administration-overview',
  templateUrl: './administration-overview.component.html',
  styleUrls: ['./administration-overview.component.scss'],
  imports: [
    MatTabNav,
    MatTabLink,
    RouterLink,
    MatFormField,
    MatSelect,
    MatTooltip,
    MatOption,
    MatTabNavPanel,
    RouterOutlet
  ]
})
export class AdministrationOverviewComponent {
  private store = inject(Store);
  selectedTab = signal('');
  domains = this.store.selectSignal(DomainSelectors.domains);
  offeredDomains = computed(() =>
    this.selectedTab() === 'workbaskets' ? this.domains().filter((domain) => domain !== MASTER_DOMAIN) : this.domains()
  );
  selectedDomain = this.store.selectSignal(DomainSelectors.selectedDomain);
  destroy$ = new Subject<void>();
  routingAccess = signal(false);
  private router = inject(Router);
  private kadaiEngineService = inject(KadaiEngineService);

  constructor() {
    const router = this.router;

    router.events.pipe(takeUntil(this.destroy$)).subscribe(() => {
      this.selectedTab.set(this.tabOf(this.router.url));
    });

    this.kadaiEngineService
      .isCustomRoutingRulesEnabled()
      .pipe(takeUntil(this.destroy$))
      .subscribe((value) => {
        this.routingAccess.set(value);
      });
  }

  switchDomain(domain: string) {
    this.store.dispatch(new SelectDomain(domain));
  }

  // the path segment after administration, so query params, detail outlets and ids don't matter
  private tabOf(url: string): string {
    const segments = this.router.parseUrl(url).root.children[PRIMARY_OUTLET]?.segments ?? [];
    const index = segments.findIndex((segment) => segment.path === 'administration');
    return index === -1 ? '' : (segments[index + 1]?.path ?? '');
  }
}
