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
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { AddMultipleAccessDialogComponent } from './add-multiple-access-dialog.component';
import { MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { of, Subject, throwError } from 'rxjs';
import { AccessIdsService } from 'app/shared/services/access-ids/access-ids.service';
import { provideNoopAnimations } from '@angular/platform-browser/animations';

describe('AddMultipleAccessDialogComponent', () => {
  let component: AddMultipleAccessDialogComponent;
  let fixture: ComponentFixture<AddMultipleAccessDialogComponent>;
  let accessIdsServiceMock: { validateAccessId: ReturnType<typeof vi.fn> };
  let dialogRefMock: { close: ReturnType<typeof vi.fn> };

  beforeEach(async () => {
    accessIdsServiceMock = { validateAccessId: vi.fn().mockReturnValue(of(true)) };
    dialogRefMock = { close: vi.fn() };

    await TestBed.configureTestingModule({
      imports: [AddMultipleAccessDialogComponent, MatDialogModule],
      providers: [
        { provide: AccessIdsService, useValue: accessIdsServiceMock },
        { provide: MatDialogRef, useValue: dialogRefMock },
        provideNoopAnimations()
      ]
    }).compileComponents();

    fixture = TestBed.createComponent(AddMultipleAccessDialogComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
    expect(component.accessIds()).toEqual([]);
  });

  it('should create an access id for every line', () => {
    component.accessIdsText.set('group-1\ngroup-2\r\ngroup-3');
    expect(component.accessIds()).toEqual(['group-1', 'group-2', 'group-3']);
  });

  it('should trim access ids and skip empty lines', () => {
    component.accessIdsText.set('  group-1 \n\n   \ngroup-2');
    expect(component.accessIds()).toEqual(['group-1', 'group-2']);
  });

  it('should validate access ids that only differ in case once and return all of them', () => {
    component.accessIdsText.set('Group-1\ngroup-1');
    component.submit();
    expect(accessIdsServiceMock.validateAccessId).toHaveBeenCalledTimes(1);
    expect(dialogRefMock.close).toHaveBeenCalledWith(['Group-1', 'group-1']);
  });

  it('should disable the ok button while no access id is entered', () => {
    const okButton = fixture.nativeElement.querySelector('.add-multiple-access-dialog__ok-button');
    expect(okButton.disabled).toBe(true);

    component.accessIdsText.set('group-1');
    fixture.detectChanges();
    expect(okButton.disabled).toBe(false);
  });

  it('should close the dialog with the access ids when all of them exist', () => {
    component.accessIdsText.set('group-1\ngroup-2');
    fixture.detectChanges();
    fixture.nativeElement.querySelector('.add-multiple-access-dialog__ok-button').click();
    expect(accessIdsServiceMock.validateAccessId).toHaveBeenCalledTimes(2);
    expect(dialogRefMock.close).toHaveBeenCalledWith(['group-1', 'group-2']);
  });

  it('should highlight the field and disable the ok button when an access id does not exist', () => {
    accessIdsServiceMock.validateAccessId.mockImplementation((accessId: string) => of(accessId !== 'unknown'));
    component.accessIdsText.set('group-1\nunknown');
    component.submit();
    fixture.detectChanges();

    expect(dialogRefMock.close).not.toHaveBeenCalled();
    expect(component.invalidAccessIds()).toEqual(['unknown']);
    expect(fixture.nativeElement.querySelector('mat-form-field').classList).toContain('mat-form-field-invalid');
    expect(fixture.nativeElement.querySelector('mat-error').textContent).toContain('unknown');
    expect(fixture.nativeElement.querySelector('.add-multiple-access-dialog__ok-button').disabled).toBe(true);
  });

  it('should remove the highlighting when the text changes', () => {
    component.invalidAccessIds.set(['unknown']);
    fixture.detectChanges();
    const textarea = fixture.nativeElement.querySelector('textarea');

    textarea.value = 'group-1';
    textarea.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    expect(component.invalidAccessIds()).toEqual([]);
    expect(fixture.nativeElement.querySelector('mat-error')).toBeNull();
  });

  it('should list unknown access ids separated by semicolons, since group ids may contain commas', () => {
    accessIdsServiceMock.validateAccessId.mockReturnValue(of(false));
    component.accessIdsText.set('cn=group-1,ou=test\ncn=group-2,ou=test');
    component.submit();
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('mat-error').textContent).toContain(
      'cn=group-1,ou=test; cn=group-2,ou=test'
    );
  });

  it('should treat an access id whose validation fails as unknown', () => {
    accessIdsServiceMock.validateAccessId.mockImplementation((accessId: string) =>
      accessId === 'broken' ? throwError(() => new Error('lookup failed')) : of(true)
    );
    component.accessIdsText.set('group-1\nbroken');
    component.submit();

    expect(dialogRefMock.close).not.toHaveBeenCalled();
    expect(component.invalidAccessIds()).toEqual(['broken']);
  });

  it('should disable the text field while the access ids are validated', async () => {
    const validation = new Subject<boolean>();
    accessIdsServiceMock.validateAccessId.mockReturnValue(validation);
    component.accessIdsText.set('group-1');
    component.submit();
    fixture.detectChanges();
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('textarea').disabled).toBe(true);

    validation.next(true);
    validation.complete();
    fixture.detectChanges();
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('textarea').disabled).toBe(false);
  });

  it('should show a validation hint and progress bar only while the access ids are validated', async () => {
    const validation = new Subject<boolean>();
    accessIdsServiceMock.validateAccessId.mockReturnValue(validation);
    component.accessIdsText.set('group-1');
    component.submit();
    fixture.detectChanges();
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('mat-hint').textContent).toContain('Validating access IDs');
    expect(fixture.nativeElement.querySelector('mat-progress-bar')).not.toBeNull();

    validation.next(true);
    validation.complete();
    fixture.detectChanges();
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('mat-hint')).toBeNull();
    expect(fixture.nativeElement.querySelector('mat-progress-bar')).toBeNull();
  });
});
