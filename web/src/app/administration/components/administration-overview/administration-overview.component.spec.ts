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

import { ComponentFixture, TestBed } from '@angular/core/testing';
import { AdministrationOverviewComponent } from './administration-overview.component';
import { DomainService } from 'app/shared/services/domain/domain.service';
import { KadaiEngineService } from 'app/shared/services/kadai-engine/kadai-engine.service';
import { of } from 'rxjs';
import { provideRouter, Router } from '@angular/router';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { NgxsModule, Store } from '@ngxs/store';
import { By } from '@angular/platform-browser';
import { MatSelect } from '@angular/material/select';
import { DomainState } from 'app/shared/store/domain-store/domain.state';

const domainServiceSpy: Partial<DomainService> = {
  getDomains: vi.fn().mockReturnValue(of(['domain a', 'domain b']))
};

const kadaiEngineServiceSpy = {
  isCustomRoutingRulesEnabled: vi.fn().mockReturnValue(of(false))
};

describe('AdministrationOverviewComponent', () => {
  let component: AdministrationOverviewComponent;
  let fixture: ComponentFixture<AdministrationOverviewComponent>;
  let store: Store;

  const setDomains = (domains: string[], selectedDomain = domains[0]) => {
    store.reset({ ...store.snapshot(), domain: { domains, selectedDomain } });
  };

  beforeEach(async () => {
    vi.clearAllMocks();
    await TestBed.configureTestingModule({
      imports: [AdministrationOverviewComponent, NgxsModule.forRoot([DomainState])],
      providers: [
        { provide: DomainService, useValue: domainServiceSpy },
        { provide: KadaiEngineService, useValue: kadaiEngineServiceSpy },
        provideHttpClientTesting(),
        provideRouter([{ path: '**', children: [] }])
      ]
    }).compileComponents();
  });

  beforeEach(() => {
    store = TestBed.inject(Store);
    setDomains(['domain a', 'domain b']);
    fixture = TestBed.createComponent(AdministrationOverviewComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create component', () => {
    expect(component).toBeTruthy();
  });

  it('should render 3 tabs in navbar', () => {
    const navbar = fixture.debugElement.nativeElement.getElementsByClassName('administration-overview__navbar-links');
    expect(navbar).toHaveLength(3);
  });

  it('should display current domain', () => {
    const domainElem = fixture.debugElement.nativeElement.querySelector('.administration-overview__domain');
    expect(domainElem).toBeTruthy();

    fixture.detectChanges();
    expect(domainElem.textContent).toMatch('domain a');
  });

  it('should show the domains from the store', () => {
    expect(component.domains()).toEqual(['domain a', 'domain b']);
  });

  it('should show the selected domain from the store', () => {
    expect(component.selectedDomain()).toBe('domain a');
  });

  it('should call isCustomRoutingRulesEnabled on init', () => {
    expect(kadaiEngineServiceSpy.isCustomRoutingRulesEnabled).toHaveBeenCalled();
    expect(component.routingAccess()).toBe(false);
  });

  it('should select the domain in the store when switchDomain is invoked', () => {
    component.switchDomain('domain b');
    expect(component.selectedDomain()).toBe('domain b');
  });

  it('should set routingAccess to true when routing rules enabled', async () => {
    kadaiEngineServiceSpy.isCustomRoutingRulesEnabled.mockReturnValue(of(true));
    fixture = TestBed.createComponent(AdministrationOverviewComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
    expect(component.routingAccess()).toBe(true);
  });

  it('should render task routing tab when routingAccess is true', () => {
    component.routingAccess.set(true);
    fixture.detectChanges();
    const tabs = fixture.nativeElement.querySelectorAll('.administration-overview__navbar-links');
    expect(tabs.length).toBe(4);
  });

  it('should not render task routing tab when routingAccess is false', () => {
    component.routingAccess.set(false);
    fixture.detectChanges();
    const tabs = fixture.nativeElement.querySelectorAll('.administration-overview__navbar-links');
    expect(tabs.length).toBe(3);
  });

  it('should show MASTER DOMAIN when domain is empty string', () => {
    setDomains(['']);
    fixture.detectChanges();
    expect(component.domains()).toContain('');
    expect(component.domains()[0] ? component.domains()[0] : 'MASTER DOMAIN').toBe('MASTER DOMAIN');
  });

  it('should show domain name when domain is non-empty', () => {
    setDomains(['DOMAIN_A']);
    fixture.detectChanges();
    expect(component.domains()).toContain('DOMAIN_A');
    expect(component.domains()[0] ? component.domains()[0] : 'MASTER DOMAIN').toBe('DOMAIN_A');
  });

  it('should not offer the master domain on the workbaskets', async () => {
    setDomains(['domain a', '']);
    await TestBed.inject(Router).navigateByUrl('/kadai/administration/workbaskets');
    expect(component.offeredDomains()).toEqual(['domain a']);
  });

  it('should offer the master domain on the classifications', async () => {
    setDomains(['domain a', '']);
    await TestBed.inject(Router).navigateByUrl('/kadai/administration/classifications');
    expect(component.offeredDomains()).toEqual(['domain a', '']);
  });

  it('should pick the tab from the url without its query params', async () => {
    await TestBed.inject(Router).navigateByUrl('/kadai/administration/workbaskets?domain=DOMAIN_A');
    expect(component.selectedTab()).toBe('workbaskets');
  });

  it('should pick the tab from the url of a selected classification', async () => {
    await TestBed.inject(Router).navigateByUrl('/kadai/administration/classifications/CLI:1?domain=');
    expect(component.selectedTab()).toBe('classifications');
  });

  it('should pick the tab from the url of a workbasket opened in the detail outlet', async () => {
    const router = TestBed.inject(Router);
    vi.spyOn(router, 'url', 'get').mockReturnValue('/kadai/administration/workbaskets/(detail:WBI:1)?domain=DOMAIN_A');
    await router.navigateByUrl('/kadai/administration/workbaskets');
    expect(component.selectedTab()).toBe('workbaskets');
  });

  it('should not pick a tab outside administration', async () => {
    await TestBed.inject(Router).navigateByUrl('/kadai/workplace');
    expect(component.selectedTab()).toBe('');
  });

  it('should set selectedTab to "workbaskets" when Workbaskets link is clicked', () => {
    component.selectedTab.set('');
    fixture.detectChanges();
    const links = fixture.nativeElement.querySelectorAll('.administration-overview__navbar-links');
    const workbasketsLink = Array.from(links).find((el: any) => el.textContent.includes('Workbaskets')) as HTMLElement;
    workbasketsLink.click();
    expect(component.selectedTab()).toBe('workbaskets');
  });

  it('should set selectedTab to "classifications" when Classifications link is clicked', () => {
    component.selectedTab.set('');
    fixture.detectChanges();
    const links = fixture.nativeElement.querySelectorAll('.administration-overview__navbar-links');
    const classificationsLink = Array.from(links).find((el: any) =>
      el.textContent.includes('Classifications')
    ) as HTMLElement;
    classificationsLink.click();
    expect(component.selectedTab()).toBe('classifications');
  });

  it('should set selectedTab to "access-items-management" when Access Items Management link is clicked', () => {
    component.selectedTab.set('');
    fixture.detectChanges();
    const links = fixture.nativeElement.querySelectorAll('.administration-overview__navbar-links');
    const accessItemsLink = Array.from(links).find((el: any) => el.textContent.includes('Access Items')) as HTMLElement;
    accessItemsLink.click();
    expect(component.selectedTab()).toBe('access-items-management');
  });

  it('should set selectedTab to "task-routing" when Task Routing link is clicked', () => {
    component.routingAccess.set(true);
    component.selectedTab.set('');
    fixture.detectChanges();
    const links = fixture.nativeElement.querySelectorAll('.administration-overview__navbar-links');
    const taskRoutingLink = Array.from(links).find((el: any) => el.textContent.includes('Task Routing')) as HTMLElement;
    taskRoutingLink.click();
    expect(component.selectedTab()).toBe('task-routing');
  });

  it('should select the domain in the store on every selection change, also one made with the keyboard', () => {
    fixture.debugElement.query(By.directive(MatSelect)).triggerEventHandler('selectionChange', { value: 'domain b' });
    expect(store.snapshot().domain.selectedDomain).toBe('domain b');
  });
});
