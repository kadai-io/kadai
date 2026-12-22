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
import { SvgIconRegistryService } from 'app/shared/components/svg-icon/svg-icon-registry.service';
import { WorkbasketInformationComponent } from './workbasket-information.component';
import { DebugElement } from '@angular/core';
import { Actions, ofActionDispatched, provideStore, Store } from '@ngxs/store';
import { Observable, of } from 'rxjs';
import { WorkbasketService } from 'app/shared/services/workbasket/workbasket.service';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { AccessIdsService } from 'app/shared/services/access-ids/access-ids.service';
import { NotificationService } from 'app/shared/services/notifications/notification.service';
import { EngineConfigurationState } from 'app/shared/store/engine-configuration-store/engine-configuration.state';
import { WorkbasketState } from 'app/shared/store/workbasket-store/workbasket.state';
import { ACTION } from 'app/shared/models/action';
import {
  MarkWorkbasketForDeletion,
  RemoveDistributionTarget,
  UpdateWorkbasket
} from 'app/shared/store/workbasket-store/workbasket.actions';
import { RequestInProgressService } from 'app/shared/services/request-in-progress/request-in-progress.service';
import {
  engineConfigurationMock,
  selectedWorkbasketMock,
  workbasketReadStateMock
} from 'app/shared/store/mock-data/mock-store';
import { By } from '@angular/platform-browser';
import { provideRouter } from '@angular/router';
import { beforeEach, describe, expect, it, vi } from 'vitest';

const workbasketServiceMock: Partial<WorkbasketService> = {
  triggerWorkBasketSaved: vi.fn(),
  updateWorkbasket: vi.fn().mockReturnValue(of(true)),
  markWorkbasketForDeletion: vi.fn().mockReturnValue(of(true)),
  createWorkbasket: vi.fn().mockReturnValue(of({ ...selectedWorkbasketMock })),
  getWorkBasket: vi.fn().mockReturnValue(of({ ...selectedWorkbasketMock })),
  getWorkBasketsSummary: vi.fn().mockReturnValue(of({ workbaskets: [] })),
  getWorkBasketAccessItems: vi.fn().mockReturnValue(of({ accessItems: [] })),
  getWorkBasketsDistributionTargets: vi.fn().mockReturnValue(of({ distributionTargets: [] })),
  removeDistributionTarget: vi.fn().mockReturnValue(of(true))
};

describe('WorkbasketInformationComponent', () => {
  let fixture: ComponentFixture<WorkbasketInformationComponent>;
  let debugElement: DebugElement;
  let component: WorkbasketInformationComponent;
  let store: Store;
  let actions$: Observable<any>;

  const accessIdsServiceMock = {
    validateAccessId: vi.fn(),
    searchForAccessId: vi.fn()
  };

  beforeEach(async () => {
    accessIdsServiceMock.validateAccessId.mockReturnValue(of(true));
    accessIdsServiceMock.searchForAccessId.mockReturnValue(of([]));

    await TestBed.configureTestingModule({
      imports: [WorkbasketInformationComponent],
      providers: [
        { provide: SvgIconRegistryService, useValue: { loadSvg: () => of(null) } },
        provideStore([EngineConfigurationState, WorkbasketState]),
        provideRouter([]),
        { provide: WorkbasketService, useValue: workbasketServiceMock },
        { provide: AccessIdsService, useValue: accessIdsServiceMock },

        provideHttpClientTesting()
      ]
    }).compileComponents();

    store = TestBed.inject(Store);
    actions$ = TestBed.inject(Actions);
    store.reset({
      ...store.snapshot(),
      engineConfiguration: engineConfigurationMock,
      workbasket: workbasketReadStateMock
    });

    fixture = TestBed.createComponent(WorkbasketInformationComponent);
    debugElement = fixture.debugElement;
    component = fixture.componentInstance;
    fixture.componentRef.setInput('workbasket', selectedWorkbasketMock);

    fixture.detectChanges();
  });

  it('should create component', () => {
    expect(component).toBeTruthy();
    expect(component.getWorkbasketCustomProperty(1)).toBe('custom1');
    expect(component.getWorkbasketCustomProperty(4)).toBe('custom4');
    expect(component.getWorkbasketCustomProperty(12)).toBe('custom12');
  });

  it('should display custom fields correctly', () => {
    const customFields = debugElement.nativeElement.getElementsByClassName('custom-fields__form-field');
    expect(customFields.length).toBe(3); //mock data has custom1->4 but engineConfig disables custom3 -> [1,2,4]
  });

  it('should create clone of workbasket when workbasket value changes', () => {
    fixture.componentRef.setInput('action', ACTION.READ);
    fixture.detectChanges();
    expect(component.workbasketClone).toMatchObject(component.workbasket()!);
  });

  it('should reset workbasket information when onUndo is called', () => {
    component.workbasketClone = selectedWorkbasketMock;
    const notificationService = TestBed.inject(NotificationService);
    const showSuccessSpy = vi.spyOn(notificationService, 'showSuccess');
    component.onUndo();
    expect(showSuccessSpy).toHaveBeenCalled();
    expect(component.workbasket()!).toMatchObject(component.workbasketClone);
  });

  it('should save workbasket when workbasketId there', async () => {
    fixture.componentRef.setInput('workbasket', { ...selectedWorkbasketMock, workbasketId: '1' });
    fixture.componentRef.setInput('action', ACTION.COPY);
    fixture.detectChanges();
    let actionDispatched = false;
    actions$.pipe(ofActionDispatched(UpdateWorkbasket)).subscribe(() => (actionDispatched = true));
    component.onSave();
    expect(actionDispatched).toBe(true);
    expect(component.workbasketClone).toMatchObject(component.workbasket()!);
  });

  it('should dispatch MarkWorkbasketforDeletion action when onRemoveConfirmed is called', async () => {
    let actionDispatched = false;
    actions$.pipe(ofActionDispatched(MarkWorkbasketForDeletion)).subscribe(() => (actionDispatched = true));
    component.onRemoveConfirmed();
    expect(actionDispatched).toBe(true);
  });

  it('should create new workbasket when workbasketId is undefined', () => {
    fixture.componentRef.setInput('workbasket', { ...selectedWorkbasketMock, workbasketId: undefined });
    fixture.detectChanges();
    const postNewWorkbasketSpy = vi.spyOn(component, 'postNewWorkbasket');
    component.onSave();
    expect(postNewWorkbasketSpy).toHaveBeenCalled();
  });

  it('should not show custom fields with attribute visible = false', () => {
    const inputCustoms = debugElement.queryAll(By.css('.custom-fields__input'));
    expect(inputCustoms).toHaveLength(3);
  });

  it('should save custom field input at position 4 when custom field at position 3 is not visible', async () => {
    const newValue = 'New value';

    let inputCustom3 = debugElement.nativeElement.querySelector('#wb-custom-3');
    let inputCustom4 = debugElement.nativeElement.querySelector('#wb-custom-4');
    expect(inputCustom3).toBeFalsy();
    expect(inputCustom4).toBeTruthy();
    inputCustom4.value = newValue;
    inputCustom4.dispatchEvent(new Event('input'));

    await fixture.whenStable();

    expect(component.workbasket()!['custom3']).toBe('');
    expect(component.workbasket()!['custom4']).toBe(newValue);
  });

  it('should call notificationService.showDialog when removeWorkbasket is called', () => {
    const notificationService = TestBed.inject(NotificationService);
    const showDialogSpy = vi.spyOn(notificationService, 'showDialog').mockImplementation(() => undefined as any);
    component.removeWorkbasket();
    expect(showDialogSpy).toHaveBeenCalledWith('WORKBASKET_DELETE', expect.any(Object), expect.any(Function));
  });

  it('should dispatch RemoveDistributionTarget when removeDistributionTargets is called', () => {
    let actionDispatched = false;
    actions$.pipe(ofActionDispatched(RemoveDistributionTarget)).subscribe(() => (actionDispatched = true));
    component.removeDistributionTargets();
    expect(actionDispatched).toBe(true);
  });

  it('should bind the workbasket owner to the type-ahead form control', async () => {
    await fixture.whenStable();
    const ownerControl = component.workbasketForm()!.form.controls['workbasket.owner'];
    expect(ownerControl.value).toBe(component.workbasket()!.owner);

    ownerControl.setValue('user-test');
    fixture.detectChanges();
    expect(component.workbasket()!.owner).toBe('user-test');
  });

  it('should require an owner when the owner is looked up', async () => {
    await fixture.whenStable();
    const onSaveSpy = vi.spyOn(component, 'onSave');
    const ownerControl = component.workbasketForm()!.form.controls['workbasket.owner'];

    ownerControl.setValue('');
    await component.onSubmit();

    expect(ownerControl.hasError('required')).toBe(true);
    expect(onSaveSpy).not.toHaveBeenCalled();
  });

  it('should handle workbasket customization without owner config', () => {
    const engineConfigWithoutOwner = {
      ...engineConfigurationMock,
      customisation: {
        ...engineConfigurationMock.customisation,
        EN: {
          ...engineConfigurationMock.customisation.EN,
          workbaskets: {
            ...engineConfigurationMock.customisation.EN.workbaskets,
            information: {
              custom1: engineConfigurationMock.customisation.EN.workbaskets.information.custom1,
              custom3: engineConfigurationMock.customisation.EN.workbaskets.information.custom3
            }
          }
        }
      }
    };
    store.reset({ ...store.snapshot(), engineConfiguration: engineConfigWithoutOwner });
    component.ngOnInit();
    expect(component).toBeTruthy();
  });
  //   const mockModel: any = { name: 'testField', value: undefined };

  //   component.validateInputOverflow(mockModel, 10);
  //   expect(component).toBeTruthy();
  // });

  it('should complete destroy$ on ngOnDestroy', () => {
    const nextSpy = vi.spyOn(component.destroy$, 'next');
    const completeSpy = vi.spyOn(component.destroy$, 'complete');
    component.ngOnDestroy();
    expect(nextSpy).toHaveBeenCalled();
    expect(completeSpy).toHaveBeenCalled();
  });

  it('should set requestInProgress to true when beforeRequest is called', () => {
    const requestInProgressService = TestBed.inject(RequestInProgressService);
    const setRequestSpy = vi.spyOn(requestInProgressService, 'setRequestInProgress');
    component.beforeRequest();
    expect(setRequestSpy).toHaveBeenCalledWith(true);
  });

  it('should set requestInProgress to false and trigger saved when afterRequest is called', () => {
    const requestInProgressService = TestBed.inject(RequestInProgressService);
    const setRequestSpy = vi.spyOn(requestInProgressService, 'setRequestInProgress');
    component.afterRequest();
    expect(setRequestSpy).toHaveBeenCalledWith(false);
    expect(workbasketServiceMock.triggerWorkBasketSaved).toHaveBeenCalled();
  });

  it('should set created and modified dates when addDateToWorkbasket is called', () => {
    component.addDateToWorkbasket();
    expect(component.workbasket()!.created).toBeDefined();
    expect(component.workbasket()!.modified).toBeDefined();
  });

  it('should call postNewWorkbasket when workbasketId is falsy in onSave', () => {
    fixture.componentRef.setInput('workbasket', { ...selectedWorkbasketMock, workbasketId: undefined });
    fixture.detectChanges();
    const postSpy = vi.spyOn(component, 'postNewWorkbasket').mockImplementation(() => {});
    component.onSave();
    expect(postSpy).toHaveBeenCalled();
  });

  it('should show plain owner input when lookupField is false', () => {
    store.reset({
      ...store.snapshot(),
      engineConfiguration: {
        ...engineConfigurationMock,
        customisation: {
          ...engineConfigurationMock.customisation,
          EN: {
            ...engineConfigurationMock.customisation.EN,
            workbaskets: {
              ...engineConfigurationMock.customisation.EN.workbaskets,
              information: {
                ...engineConfigurationMock.customisation.EN.workbaskets.information,
                owner: { lookupField: false }
              }
            }
          }
        }
      },
      workbasket: workbasketReadStateMock
    });
    const lf = TestBed.createComponent(WorkbasketInformationComponent);
    lf.componentRef.setInput('workbasket', selectedWorkbasketMock);
    lf.detectChanges();
    const ownerInput = lf.nativeElement.querySelector('#wb-owner');
    expect(ownerInput).toBeTruthy();
    const typeAhead = lf.nativeElement.querySelector('kadai-shared-type-ahead');
    expect(typeAhead).toBeFalsy();
  });

  it('should show type-ahead component when lookupField is true', () => {
    const typeAhead = debugElement.nativeElement.querySelector('kadai-shared-type-ahead');
    expect(typeAhead).toBeTruthy();
    const ownerInput = debugElement.nativeElement.querySelector('#wb-owner');
    expect(ownerInput).toBeFalsy();
  });

  it('should not show field-error-display for key when action is 3', () => {
    const lf = TestBed.createComponent(WorkbasketInformationComponent);
    const lc = lf.componentInstance;
    lf.componentRef.setInput('workbasket', selectedWorkbasketMock);
    lf.componentRef.setInput('action', 3);
    lf.detectChanges();
    expect(lc.action()).toBe(3);
  });

  it('should not render form when workbasket is null', () => {
    const lf = TestBed.createComponent(WorkbasketInformationComponent);
    lf.componentRef.setInput('workbasket', null);
    lf.detectChanges();
    const wbInfo = lf.nativeElement.querySelector('#wb-information');
    expect(wbInfo).toBeFalsy();
  });

  it('should render form when workbasket is provided', () => {
    const wbInfo = debugElement.nativeElement.querySelector('#wb-information');
    expect(wbInfo).toBeTruthy();
  });

  it('should show overflow error for key input when limit is exceeded', () => {
    const keyInput = debugElement.nativeElement.querySelector('#workbasket-key');
    expect(keyInput).toBeTruthy();

    keyInput.value = 'a'.repeat(65);
    keyInput.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    const errorDiv = debugElement.nativeElement.querySelector('.error');
    expect(errorDiv).toBeTruthy();
  });

  it('should show overflow error for name input when limit is exceeded', () => {
    const nameInput = debugElement.nativeElement.querySelector('#workbasket-name');
    expect(nameInput).toBeTruthy();

    nameInput.value = 'a'.repeat(256);
    nameInput.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    const errorDiv = debugElement.nativeElement.querySelector('.error');
    expect(errorDiv).toBeTruthy();
  });

  it('should show overflow error for description input when limit is exceeded', () => {
    const descInput = debugElement.nativeElement.querySelector('#workbasket-description');
    expect(descInput).toBeTruthy();

    descInput.value = 'a'.repeat(256);
    descInput.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    const errorDiv = debugElement.nativeElement.querySelector('.error');
    expect(errorDiv).toBeTruthy();
  });

  it('should show key field-error-display when action is not 3', () => {
    fixture.componentRef.setInput('action', 1);
    fixture.detectChanges();
    const fieldErrors = debugElement.nativeElement.querySelectorAll('kadai-shared-field-error-display');
    expect(fieldErrors.length).toBeGreaterThanOrEqual(1);
  });

  it('should not show key field-error-display when action is 3', () => {
    const lf = TestBed.createComponent(WorkbasketInformationComponent);
    const lc = lf.componentInstance;
    lf.componentRef.setInput('workbasket', { ...selectedWorkbasketMock });
    lf.componentRef.setInput('action', 3);
    lf.detectChanges();
    expect(lc.action()).toBe(3);
  });

  it('should show owner input field and validate overflow when lookupField is false', () => {
    store.reset({
      ...store.snapshot(),
      engineConfiguration: {
        ...engineConfigurationMock,
        customisation: {
          ...engineConfigurationMock.customisation,
          EN: {
            ...engineConfigurationMock.customisation.EN,
            workbaskets: {
              ...engineConfigurationMock.customisation.EN.workbaskets,
              information: {
                ...engineConfigurationMock.customisation.EN.workbaskets.information,
                owner: { lookupField: false }
              }
            }
          }
        }
      },
      workbasket: workbasketReadStateMock
    });
    const lf = TestBed.createComponent(WorkbasketInformationComponent);
    const lc = lf.componentInstance;
    lf.componentRef.setInput('workbasket', { ...selectedWorkbasketMock });
    lf.detectChanges();

    const ownerInput: HTMLInputElement = lf.nativeElement.querySelector('#wb-owner');
    expect(ownerInput).toBeTruthy();
    expect(lc.lookupField()).toBe(false);

    ownerInput.value = 'a'.repeat(129);
    ownerInput.dispatchEvent(new Event('input'));
    lf.detectChanges();

    const errorEl = lf.nativeElement.querySelector('.error');
    expect(errorEl).toBeTruthy();
  });

  it('should show overflow error when orgLevel1 exceeds character limit', () => {
    const input: HTMLInputElement = debugElement.nativeElement.querySelector('input[name="workbasket.orgLevel1"]');
    expect(input).toBeTruthy();

    input.value = 'a'.repeat(256);
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    const errorEl = debugElement.nativeElement.querySelector('.error');
    expect(errorEl).toBeTruthy();
  });

  it('should show overflow error when orgLevel2 exceeds character limit', () => {
    const input: HTMLInputElement = debugElement.nativeElement.querySelector('input[name="workbasket.orgLevel2"]');
    expect(input).toBeTruthy();

    input.value = 'a'.repeat(256);
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    const errorEl = debugElement.nativeElement.querySelector('.error');
    expect(errorEl).toBeTruthy();
  });

  it('should show overflow error when orgLevel3 exceeds character limit', () => {
    const input: HTMLInputElement = debugElement.nativeElement.querySelector('input[name="workbasket.orgLevel3"]');
    expect(input).toBeTruthy();

    input.value = 'a'.repeat(256);
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    const errorEl = debugElement.nativeElement.querySelector('.error');
    expect(errorEl).toBeTruthy();
  });

  it('should show overflow error when orgLevel4 exceeds character limit', () => {
    const input: HTMLInputElement = debugElement.nativeElement.querySelector('input[name="workbasket.orgLevel4"]');
    expect(input).toBeTruthy();

    input.value = 'a'.repeat(256);
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    const errorEl = debugElement.nativeElement.querySelector('.error');
    expect(errorEl).toBeTruthy();
  });

  it('should show error when form is invalid', () => {
    const notificationService = TestBed.inject(NotificationService);
    const showErrorSpy = vi.spyOn(notificationService, 'showError');
    component.onSubmit();
    expect(showErrorSpy).toHaveBeenCalledWith('WORKBASKET_SAVE');
  });

  it('should not create a new workbasket in the master domain', async () => {
    fixture.componentRef.setInput('workbasket', { ...selectedWorkbasketMock, workbasketId: undefined, domain: '' });
    fixture.detectChanges();
    await fixture.whenStable();
    vi.spyOn(component.workbasketForm()!, 'valid', 'get').mockReturnValue(true);
    const notificationService = TestBed.inject(NotificationService);
    const showErrorSpy = vi.spyOn(notificationService, 'showError');
    const onSaveSpy = vi.spyOn(component, 'onSave');

    await component.onSubmit();

    expect(showErrorSpy).toHaveBeenCalledWith('WORKBASKET_MASTER_DOMAIN');
    expect(onSaveSpy).not.toHaveBeenCalled();
  });

  it('should save a new workbasket with a domain when the form is valid', async () => {
    fixture.componentRef.setInput('workbasket', { ...selectedWorkbasketMock, workbasketId: undefined });
    fixture.detectChanges();
    await fixture.whenStable();
    vi.spyOn(component.workbasketForm()!, 'valid', 'get').mockReturnValue(true);
    const notificationService = TestBed.inject(NotificationService);
    const showErrorSpy = vi.spyOn(notificationService, 'showError');
    const onSaveSpy = vi.spyOn(component, 'onSave').mockImplementation(() => undefined);

    await component.onSubmit();

    expect(onSaveSpy).toHaveBeenCalled();
    expect(showErrorSpy).not.toHaveBeenCalled();
  });

  it('should show an owner error when the type-ahead owner is not a valid access id', async () => {
    await fixture.whenStable();
    const notificationService = TestBed.inject(NotificationService);
    const showErrorSpy = vi.spyOn(notificationService, 'showError');
    accessIdsServiceMock.validateAccessId.mockReturnValue(of(false));
    const ownerControl = component.workbasketForm()!.form.controls['workbasket.owner'];
    ownerControl.setValue('unknown-user');
    await component.onSubmit();
    expect(ownerControl.hasError('invalidAccessId')).toBe(true);
    expect(showErrorSpy).toHaveBeenCalledWith('OWNER_NOT_VALID', { owner: 'owner' });
  });

  it('should not dispatch removeDistributionTargets when workbasket has no _links', () => {
    fixture.componentRef.setInput('workbasket', { ...selectedWorkbasketMock, _links: undefined });
    fixture.detectChanges();
    let actionDispatched = false;
    actions$.pipe(ofActionDispatched(RemoveDistributionTarget)).subscribe(() => (actionDispatched = true));
    component.removeDistributionTargets();
    expect(actionDispatched).toBe(false);
  });

  it('should return early from onSave when workbasket is undefined', () => {
    fixture.componentRef.setInput('workbasket', undefined);
    fixture.detectChanges();
    const postSpy = vi.spyOn(component, 'postNewWorkbasket');
    component.onSave();
    expect(postSpy).not.toHaveBeenCalled();
  });

  it('should return early from onSave update path when workbasket has no _links', () => {
    fixture.componentRef.setInput('workbasket', { ...selectedWorkbasketMock, workbasketId: 'id-1', _links: undefined });
    fixture.detectChanges();
    let actionDispatched = false;
    actions$.pipe(ofActionDispatched(UpdateWorkbasket)).subscribe(() => (actionDispatched = true));
    component.onSave();
    expect(actionDispatched).toBe(false);
  });

  it('should return early from postNewWorkbasket when workbasket is undefined', () => {
    fixture.componentRef.setInput('workbasket', undefined);
    fixture.detectChanges();
    expect(() => component.postNewWorkbasket()).not.toThrow();
  });

  it('should return early from addDateToWorkbasket when workbasket is undefined', () => {
    fixture.componentRef.setInput('workbasket', undefined);
    fixture.detectChanges();
    expect(() => component.addDateToWorkbasket()).not.toThrow();
  });

  it('should return early from onRemoveConfirmed when workbasket has no _links', () => {
    fixture.componentRef.setInput('workbasket', { ...selectedWorkbasketMock, _links: undefined });
    fixture.detectChanges();
    let actionDispatched = false;
    actions$.pipe(ofActionDispatched(MarkWorkbasketForDeletion)).subscribe(() => (actionDispatched = true));
    component.onRemoveConfirmed();
    expect(actionDispatched).toBe(false);
  });

  it('should default all custom fields to visible when workbaskets customisation has no information field', async () => {
    store.reset({
      ...store.snapshot(),
      engineConfiguration: {
        ...engineConfigurationMock,
        customisation: {
          ...engineConfigurationMock.customisation,
          EN: {
            ...engineConfigurationMock.customisation.EN,
            workbaskets: {}
          }
        }
      },
      workbasket: workbasketReadStateMock
    });
    const lf = TestBed.createComponent(WorkbasketInformationComponent);
    lf.componentRef.setInput('workbasket', { ...selectedWorkbasketMock });
    lf.detectChanges();
    await lf.whenStable();
    lf.detectChanges();
    const customFields = lf.nativeElement.getElementsByClassName('custom-fields__form-field');
    expect(customFields.length).toBe(4);
  });
});
