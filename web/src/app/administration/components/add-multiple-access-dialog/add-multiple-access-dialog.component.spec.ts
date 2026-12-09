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
import { beforeEach, describe, expect, it } from 'vitest';
import { AddMultipleAccessDialogComponent } from './add-multiple-access-dialog.component';
import { MatDialogModule } from '@angular/material/dialog';
import { provideNoopAnimations } from '@angular/platform-browser/animations';

describe('AddMultipleAccessDialogComponent', () => {
  let component: AddMultipleAccessDialogComponent;
  let fixture: ComponentFixture<AddMultipleAccessDialogComponent>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [AddMultipleAccessDialogComponent, MatDialogModule],
      providers: [provideNoopAnimations()]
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

  it('should trim access ids and skip empty lines and duplicates', () => {
    component.accessIdsText.set('  group-1 \n\n   \ngroup-2\ngroup-1');
    expect(component.accessIds()).toEqual(['group-1', 'group-2']);
  });

  it('should disable the ok button while no access id is entered', () => {
    const okButton = fixture.nativeElement.querySelectorAll('mat-dialog-actions button')[1];
    expect(okButton.disabled).toBe(true);

    component.accessIdsText.set('group-1');
    fixture.detectChanges();
    expect(okButton.disabled).toBe(false);
  });
});
