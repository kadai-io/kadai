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

import { DebugElement } from '@angular/core';
import { SvgIconRegistryService } from 'app/shared/components/svg-icon/svg-icon-registry.service';
import { ClassificationsService } from 'app/shared/services/classifications/classifications.service';
import { EMPTY, firstValueFrom, Observable, of, throwError } from 'rxjs';
import { ClassificationCategoriesService } from 'app/shared/services/classification-categories/classification-categories.service';
import { DomainService } from 'app/shared/services/domain/domain.service';
import { DomainState } from 'app/shared/store/domain-store/domain.state';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router } from '@angular/router';
import { Actions, ofActionDispatched, provideStore, Store } from '@ngxs/store';
import { ClassificationState } from 'app/shared/store/classification-store/classification.state';
import { EngineConfigurationState } from 'app/shared/store/engine-configuration-store/engine-configuration.state';
import { classificationStateMock, engineConfigurationMock } from 'app/shared/store/mock-data/mock-store';
import { ClassificationDetailsComponent } from './classification-details.component';
import { RequestInProgressService } from 'app/shared/services/request-in-progress/request-in-progress.service';
import { NotificationService } from 'app/shared/services/notifications/notification.service';
import {
  CopyClassification,
  RemoveSelectedClassification,
  RestoreSelectedClassification,
  SaveCreatedClassification,
  SaveModifiedClassification
} from 'app/shared/store/classification-store/classification.actions';
import { By } from '@angular/platform-browser';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { provideHttpClientTesting } from '@angular/common/http/testing';

const classificationServiceSpy: Partial<ClassificationsService> = {
  getClassification: vi.fn().mockReturnValue(EMPTY),
  getClassifications: vi.fn().mockReturnValue(EMPTY),
  postClassification: vi.fn().mockReturnValue(EMPTY),
  putClassification: vi.fn().mockReturnValue(EMPTY),
  deleteClassification: vi.fn().mockReturnValue(EMPTY)
};

const classificationCategoriesServiceSpy: Partial<ClassificationCategoriesService> = {
  getCustomisation: vi.fn().mockReturnValue(EMPTY)
};

const domainServiceSpy: Partial<DomainService> = {
  getDomains: vi.fn().mockReturnValue(of(['A', '']))
};

const notificationServiceSpy: Partial<NotificationService> = {
  showError: vi.fn(),
  showSuccess: vi.fn(),
  showDialog: vi.fn()
};

describe('ClassificationDetailsComponent', () => {
  let fixture: ComponentFixture<ClassificationDetailsComponent>;
  let debugElement: DebugElement;
  let component: ClassificationDetailsComponent;
  let store: Store;
  let navigateSpy: ReturnType<typeof vi.spyOn>;
  let actions$: Observable<any>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [ClassificationDetailsComponent],
      providers: [
        { provide: SvgIconRegistryService, useValue: { loadSvg: () => of(null) } },
        provideStore([ClassificationState, EngineConfigurationState, DomainState]),
        provideHttpClientTesting(),
        { provide: ClassificationsService, useValue: classificationServiceSpy },
        { provide: ClassificationCategoriesService, useValue: classificationCategoriesServiceSpy },
        { provide: DomainService, useValue: domainServiceSpy },
        { provide: NotificationService, useValue: notificationServiceSpy }
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(ClassificationDetailsComponent);
    debugElement = fixture.debugElement;
    component = fixture.debugElement.componentInstance;
    store = TestBed.inject(Store);
    navigateSpy = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    actions$ = TestBed.inject(Actions);
    store.reset({
      ...store.snapshot(),
      classification: classificationStateMock,
      engineConfiguration: engineConfigurationMock,
      domain: { domains: ['A', ''], selectedDomain: 'A' }
    });
    fixture.detectChanges();
  });

  it('should create component', () => {
    expect(component).toBeTruthy();
  });

  it('should trigger onSave() when value exists and onSubmit() is called', async () => {
    vi.spyOn(component, 'onSave').mockImplementation(async () => undefined);
    const form = component.classificationForm();
    expect(form).toBeDefined();
    vi.spyOn(form!.control, 'valid', 'get').mockReturnValue(true);
    component.onSubmit();
    await fixture.whenStable();
    expect(component.onSave).toHaveBeenCalled();
  });

  it('should show warning when onCopy() is called and isCreatingNewClassification is true', () => {
    component.classification.set({ name: 'Test', type: 'TASK' });
    const notificationService = TestBed.inject(NotificationService);
    const showErrorSpy = vi.spyOn(notificationService, 'showError');
    component.onCopy();
    expect(showErrorSpy).toHaveBeenCalled();
  });

  it('should dispatch action when onCopy() is called and isCreatingNewClassification is false', async () => {
    component.classification.set({ classificationId: 'ID01' });
    let isActionDispatched = false;
    actions$.pipe(ofActionDispatched(CopyClassification)).subscribe(() => (isActionDispatched = true));
    component.onCopy();
    expect(isActionDispatched).toBe(true);
  });

  it('should return icon for category when getCategoryIcon() is called and category exists', async () => {
    const iconPair = await firstValueFrom(component.getCategoryIcon('AUTOMATIC'));
    expect(iconPair.left).toBe('assets/icons/categories/automatic.svg');
    expect(iconPair.right).toBe('AUTOMATIC');
  });

  it('should return icon when getCategoryIcon() is called and category does not exist', async () => {
    const iconPair = await firstValueFrom(component.getCategoryIcon('WATER'));
    expect(iconPair.left).toBe('assets/icons/categories/missing-icon.svg');
  });

  it('should dispatch SaveCreatedClassification action in onSave() when classificationId is undefined', async () => {
    component.classification.set({});
    let isActionDispatched = false;
    actions$.pipe(ofActionDispatched(SaveCreatedClassification)).subscribe(() => (isActionDispatched = true));
    await component.onSave();
    expect(isActionDispatched).toBe(true);
  });

  it('should dispatch SaveModifiedClassification action in onSave() when classificationId is defined', async () => {
    component.classification.set({ classificationId: 'ID01' });
    let isActionDispatched = false;
    actions$.pipe(ofActionDispatched(SaveModifiedClassification)).subscribe(() => (isActionDispatched = true));
    await component.onSave();
    expect(isActionDispatched).toBe(true);
  });

  it('should dispatch action in removeClassificationConfirmation() when classification and classificationId exist', () => {
    component.classification.set({ classificationId: 'ID01' });
    const requestInProgressService = TestBed.inject(RequestInProgressService);
    const setRequestInProgressSpy = vi.spyOn(requestInProgressService, 'setRequestInProgress');
    let isActionDispatched = false;
    actions$.pipe(ofActionDispatched(RemoveSelectedClassification)).subscribe(() => (isActionDispatched = true));
    component.removeClassificationConfirmation();
    expect(setRequestInProgressSpy).toHaveBeenCalled();
    expect(isActionDispatched).toBe(true);
    expect(navigateSpy).toHaveBeenCalledWith(['/kadai/administration/classifications'], {
      queryParamsHandling: 'merge'
    });
  });

  it('should keep the classification open when deleting it fails', () => {
    vi.mocked(classificationServiceSpy.deleteClassification!).mockReturnValueOnce(
      throwError(() => new Error('the classification is still in use'))
    );
    component.classification.set({ classificationId: 'ID01' });
    const setRequestInProgressSpy = vi.spyOn(TestBed.inject(RequestInProgressService), 'setRequestInProgress');
    component.removeClassificationConfirmation();
    expect(navigateSpy).not.toHaveBeenCalled();
    expect(setRequestInProgressSpy).toHaveBeenLastCalledWith(false);
  });

  it('should name the deleted classification in the success message', () => {
    vi.mocked(classificationServiceSpy.deleteClassification!).mockReturnValueOnce(of(null));
    const showSuccessSpy = vi.spyOn(TestBed.inject(NotificationService), 'showSuccess');
    component.removeClassificationConfirmation();
    expect(showSuccessSpy).toHaveBeenCalledWith('CLASSIFICATION_REMOVE', { classificationKey: 'KEY01' });
  });

  it('should not show details when spinner is running', () => {
    const requestInProgressService = TestBed.inject(RequestInProgressService);
    vi.spyOn(requestInProgressService, 'getRequestInProgress').mockReturnValue(of(true));
    const componentFixture = TestBed.createComponent(ClassificationDetailsComponent);
    const componentInstance = componentFixture.componentInstance;
    componentInstance.classification.set({});
    componentFixture.detectChanges();
    expect(componentFixture.debugElement.nativeElement.querySelector('.action-toolbar')).toBeFalsy();
    expect(componentFixture.debugElement.nativeElement.querySelector('.detailed-fields')).toBeFalsy();
  });

  it('should not show details when classification does not exist', () => {
    component.classification.set(null as any);
    fixture.detectChanges();
    expect(debugElement.nativeElement.querySelector('.action-toolbar')).toBeFalsy();
    expect(debugElement.nativeElement.querySelector('.detailed-fields')).toBeFalsy();
  });

  it('should show details when classification exists and spinner is not running', () => {
    expect(debugElement.nativeElement.querySelector('.action-toolbar')).toBeTruthy();
    expect(debugElement.nativeElement.querySelector('.detailed-fields')).toBeTruthy();
  });

  it('should display headline with badge message when a new classification is created', () => {
    component.classification.set({ name: 'Recommendation', type: 'DOCUMENT' }); // no classificationId → isCreatingNewClassification = true
    fixture.detectChanges();
    const headline = debugElement.nativeElement.querySelector('.action-toolbar__headline');
    expect(headline).toBeTruthy();
    expect(headline.textContent).toContain('Recommendation');
    expect(headline.textContent).toContain('DOCUMENT');
    const badgeMessage = headline.children[1];
    expect(badgeMessage).toBeTruthy();
    expect(badgeMessage.textContent.trim()).toBe('Creating new classification');
  });

  it('should call onSubmit() when button is clicked', async () => {
    const button = debugElement.nativeElement.querySelector('.action-toolbar__save-button');
    expect(button).toBeTruthy();
    expect(button.textContent).toContain('Save');
    expect(button.textContent).toContain('save');
    component.onSubmit = vi.fn().mockImplementation(() => undefined);
    button.click();
    expect(component.onSubmit).toHaveBeenCalled();
  });

  it('should restore selected classification when button is clicked', async () => {
    const button = debugElement.nativeElement.querySelector('.action-toolbar').children[1].children[1];
    expect(button).toBeTruthy();
    expect(button.textContent).toContain('Undo Changes');
    expect(button.textContent).toContain('restore');

    let isActionDispatched = false;
    actions$.pipe(ofActionDispatched(RestoreSelectedClassification)).subscribe(() => (isActionDispatched = true));
    button.click();
    expect(isActionDispatched).toBe(true);
  });

  it('should display button to show more actions', () => {
    const button = debugElement.nativeElement.querySelector('#action-toolbar__more-buttons');
    expect(button).toBeTruthy();
    button.click();
    fixture.detectChanges();
    const buttonsInDropdown = debugElement.queryAll(By.css('.action-toolbar__dropdown'));
    expect(buttonsInDropdown.length).toEqual(3);
  });

  it('should not show delete button when creating or copying a Classification', () => {
    component.classification.update((classification) => ({ ...classification, classificationId: null as any }));
    const button = debugElement.nativeElement.querySelector('#action-toolbar__more-buttons');
    expect(button).toBeTruthy();
    button.click();
    fixture.detectChanges();
    const buttonsInDropdown = debugElement.queryAll(By.css('.action-toolbar__dropdown'));
    expect(buttonsInDropdown.length).toEqual(2);
  });

  it('should call onCopy() when button is clicked', () => {
    const button = debugElement.nativeElement.querySelector('#action-toolbar__more-buttons');
    expect(button).toBeTruthy();
    button.click();
    fixture.detectChanges();
    const copyButton = debugElement.queryAll(By.css('.action-toolbar__dropdown'))[0];
    expect(copyButton.nativeElement.textContent).toContain('content_copy');
    expect(copyButton.nativeElement.textContent).toContain('Copy');
    component.onCopy = vi.fn().mockImplementation(() => undefined);
    copyButton.nativeElement.click();
    expect(component.onCopy).toHaveBeenCalled();
  });

  it('should call onRemoveClassification() when button is clicked', () => {
    const button = debugElement.nativeElement.querySelector('#action-toolbar__more-buttons');
    expect(button).toBeTruthy();
    button.click();
    fixture.detectChanges();
    const deleteButton = debugElement.queryAll(By.css('.action-toolbar__dropdown'))[1];
    expect(deleteButton.nativeElement.textContent).toContain('delete');
    expect(deleteButton.nativeElement.textContent).toContain('Delete');

    const onRemoveClassificationSpy = vi.spyOn(component, 'onRemoveClassification');
    deleteButton.nativeElement.click();
    expect(onRemoveClassificationSpy).toHaveBeenCalled();
    onRemoveClassificationSpy.mockReset();

    const notificationService = TestBed.inject(NotificationService);
    const showDialogSpy = vi.spyOn(notificationService, 'showDialog');
    button.click();
    expect(showDialogSpy).toHaveBeenCalled();
  });

  it('should call onClose() when button is clicked', () => {
    const button = debugElement.nativeElement.querySelector('#action-toolbar__more-buttons');
    expect(button).toBeTruthy();
    button.click();
    fixture.detectChanges();
    const closeButton = debugElement.queryAll(By.css('.action-toolbar__dropdown'))[2];
    expect(closeButton.nativeElement.textContent).toContain('close');
    expect(closeButton.nativeElement.textContent).toContain('close');
    component.onCloseClassification = vi.fn().mockImplementation(() => undefined);
    closeButton.nativeElement.click();
    expect(component.onCloseClassification).toHaveBeenCalled();
  });

  it('should display field-error-display component', () => {
    expect(debugElement.nativeElement.querySelector('kadai-shared-field-error-display')).toBeTruthy();
  });

  it('should display form field for key', () => {
    expect(debugElement.nativeElement.querySelector('#classification-key')).toBeTruthy();
  });

  it('should display form field for name', () => {
    expect(debugElement.nativeElement.querySelector('#classification-name')).toBeTruthy();
  });

  it('should display form field for service level', () => {
    expect(debugElement.nativeElement.querySelector('#classification-service-level')).toBeTruthy();
  });

  it('should display form field for priority', () => {
    expect(debugElement.nativeElement.querySelector('#classification-priority')).toBeTruthy();
  });

  it('should display form field for domain', () => {
    expect(debugElement.nativeElement.querySelector('#classification-domain')).toBeTruthy();
  });

  it('should display form field for application entry point', () => {
    expect(debugElement.nativeElement.querySelector('#classification-application-entry-point')).toBeTruthy();
  });

  it('should display form field for description', () => {
    expect(debugElement.nativeElement.querySelector('#classification-description')).toBeTruthy();
  });

  it('should change isValidInDomain when button is clicked', () => {
    const button = debugElement.nativeElement.querySelector('.detailed-fields__domain-checkbox-icon').parentNode;
    expect(button).toBeTruthy();
    component.classification.update((classification) => ({ ...classification, isValidInDomain: false }));
    button.click();
    expect(component.classification()!.isValidInDomain).toBe(true);
    button.click();
    expect(component.classification()!.isValidInDomain).toBe(false);
  });

  it('should not show custom fields with attribute visible = false', () => {
    const inputCustoms = debugElement.queryAll(By.css('.detailed-fields__input-custom-field'));
    expect(inputCustoms).toHaveLength(7);
  });

  it('should save custom field input at position 4 when custom field at position 3 is not visible', async () => {
    const newValue = 'New value';

    let inputCustom3 = debugElement.nativeElement.querySelector('#classification-custom-3');
    let inputCustom4 = debugElement.nativeElement.querySelector('#classification-custom-4');
    expect(inputCustom3).toBeFalsy();
    expect(inputCustom4).toBeTruthy();
    inputCustom4.value = newValue;
    inputCustom4.dispatchEvent(new Event('input'));

    await fixture.whenStable();

    expect(component.classification()!['custom3']).toBe(undefined);
    expect(component.classification()!['custom4']).toBe(newValue);
  });

  it('should hide Valid-in-Domain checkbox when masterDomainSelected returns true', () => {
    store.reset({ ...store.snapshot(), domain: { domains: ['A', ''], selectedDomain: '' } });
    const lf = TestBed.createComponent(ClassificationDetailsComponent);
    lf.detectChanges();
    const checkbox = lf.nativeElement.querySelector('.detailed-fields__domain-checkbox');
    expect(checkbox).toBeFalsy();
  });

  it('should show Valid-in-Domain checkbox when masterDomainSelected returns false', () => {
    store.reset({ ...store.snapshot(), domain: { domains: ['A', ''], selectedDomain: 'A' } });
    const lf = TestBed.createComponent(ClassificationDetailsComponent);
    lf.detectChanges();
    const checkbox = lf.nativeElement.querySelector('.detailed-fields__domain-checkbox');
    expect(checkbox).toBeTruthy();
  });

  it('should show badge message span when isCreatingNewClassification is true', () => {
    const lf = TestBed.createComponent(ClassificationDetailsComponent);
    const lc = lf.componentInstance;
    store.reset({
      ...store.snapshot(),
      classification: { ...classificationStateMock, selectedClassification: { name: 'New', type: 'TASK' } },
      engineConfiguration: engineConfigurationMock
    });
    lc.classification.set({ name: 'New', type: 'TASK' });
    lf.detectChanges();
    const badge = lf.nativeElement.querySelector('.action-toolbar__badge-message');
    expect(badge).toBeTruthy();
  });

  it('should not show badge message span when isCreatingNewClassification is false', () => {
    const lf = TestBed.createComponent(ClassificationDetailsComponent);
    const lc = lf.componentInstance;
    lc.classification.set({ classificationId: 'ID01' });
    lf.detectChanges();
    const badge = lf.nativeElement.querySelector('.action-toolbar__badge-message');
    expect(badge).toBeFalsy();
  });

  it('should show overflow error when key exceeds character limit', () => {
    const keyInput: HTMLInputElement = debugElement.nativeElement.querySelector('#classification-key');
    expect(keyInput).toBeTruthy();

    keyInput.value = 'a'.repeat(33);
    keyInput.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    const errorEl = debugElement.nativeElement.querySelector('.error');
    expect(errorEl).toBeTruthy();
  });

  it('should show overflow error when name exceeds character limit', () => {
    const nameInput: HTMLInputElement = debugElement.nativeElement.querySelector('#classification-name');
    expect(nameInput).toBeTruthy();

    nameInput.value = 'a'.repeat(256);
    nameInput.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    const errorEl = debugElement.nativeElement.querySelector('.error');
    expect(errorEl).toBeTruthy();
  });

  it('should show overflow error when description textarea exceeds character limit', () => {
    const descInput: HTMLTextAreaElement = debugElement.nativeElement.querySelector('#classification-description');
    expect(descInput).toBeTruthy();

    descInput.value = 'a'.repeat(256);
    descInput.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    const errorEl = debugElement.nativeElement.querySelector('.error');
    expect(errorEl).toBeTruthy();
  });

  it('should show overflow error when service level exceeds character limit', () => {
    const slInput: HTMLInputElement = debugElement.nativeElement.querySelector('#classification-service-level');
    expect(slInput).toBeTruthy();

    slInput.value = 'a'.repeat(256);
    slInput.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    const errorEl = debugElement.nativeElement.querySelector('.error');
    expect(errorEl).toBeTruthy();
  });

  it('should show overflow error when app entry point exceeds character limit', () => {
    const aepInput: HTMLInputElement = debugElement.nativeElement.querySelector(
      '#classification-application-entry-point'
    );
    expect(aepInput).toBeTruthy();

    aepInput.value = 'a'.repeat(256);
    aepInput.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    const errorEl = debugElement.nativeElement.querySelector('.error');
    expect(errorEl).toBeTruthy();
  });

  it('should call validChanged when valid-in-domain icon is clicked', () => {
    const validChangedSpy = vi.spyOn(component, 'validChanged');
    const iconAnchor = debugElement.nativeElement.querySelector('.detailed-fields__domain-checkbox-icon').parentNode;
    expect(iconAnchor).toBeTruthy();
    iconAnchor.click();
    expect(validChangedSpy).toHaveBeenCalled();
  });

  it('should complete destroy$ on ngOnDestroy', () => {
    const nextSpy = vi.spyOn(component.destroy$, 'next');
    const completeSpy = vi.spyOn(component.destroy$, 'complete');
    component.ngOnDestroy();
    expect(nextSpy).toHaveBeenCalled();
    expect(completeSpy).toHaveBeenCalled();
  });

  it('should not display any error divs when limit is not exceeded for any field', () => {
    fixture.detectChanges();

    const errorDivs = debugElement.nativeElement.querySelectorAll('.error');
    expect(errorDivs.length).toBe(0);
  });
});
