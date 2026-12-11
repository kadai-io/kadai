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
import { FormsModule } from '@angular/forms';
import { ErrorStateMatcher } from '@angular/material/core';
import { MatButton } from '@angular/material/button';
import {
  MatDialogActions,
  MatDialogClose,
  MatDialogContent,
  MatDialogRef,
  MatDialogTitle
} from '@angular/material/dialog';
import { MatError, MatFormField, MatHint, MatLabel } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatProgressBar } from '@angular/material/progress-bar';
import { from, of } from 'rxjs';
import { catchError, filter, finalize, map, mergeMap, toArray } from 'rxjs/operators';
import { AccessIdsService } from 'app/shared/services/access-ids/access-ids.service';

const MAX_PARALLEL_VALIDATIONS = 5;

@Component({
  selector: 'kadai-administration-add-multiple-access-dialog',
  templateUrl: './add-multiple-access-dialog.component.html',
  styleUrls: ['./add-multiple-access-dialog.component.scss'],
  imports: [
    FormsModule,
    MatButton,
    MatDialogActions,
    MatDialogClose,
    MatDialogContent,
    MatDialogTitle,
    MatError,
    MatFormField,
    MatHint,
    MatInput,
    MatLabel,
    MatProgressBar
  ]
})
export class AddMultipleAccessDialogComponent {
  accessIdsText = signal('');
  accessIds = computed(() =>
    this.accessIdsText()
      .split(/\r?\n/)
      .map((accessId) => accessId.trim())
      .filter((accessId) => accessId !== '')
  );
  invalidAccessIds = signal<string[]>([]);
  formattedInvalidAccessIds = computed(() => this.invalidAccessIds().join('; '));
  isValidating = signal(false);
  invalidAccessIdsMatcher: ErrorStateMatcher = { isErrorState: () => this.invalidAccessIds().length > 0 };
  private accessIdsService = inject(AccessIdsService);
  private dialogRef = inject(MatDialogRef<AddMultipleAccessDialogComponent>);

  clearInvalidAccessIds() {
    this.invalidAccessIds.set([]);
  }

  submit() {
    const accessIds = this.accessIds();
    const uniqueAccessIds = accessIds.filter(
      (accessId, index) => accessIds.findIndex((other) => other.toLowerCase() === accessId.toLowerCase()) === index
    );
    this.isValidating.set(true);
    from(uniqueAccessIds)
      .pipe(
        mergeMap(
          (accessId) =>
            this.accessIdsService.validateAccessId(accessId).pipe(
              catchError(() => of(false)),
              map((exists) => ({ accessId, exists }))
            ),
          MAX_PARALLEL_VALIDATIONS
        ),
        filter(({ exists }) => !exists),
        map(({ accessId }) => accessId),
        toArray(),
        finalize(() => this.isValidating.set(false))
      )
      .subscribe((invalidIds) => {
        const invalidAccessIds = uniqueAccessIds.filter((accessId) => invalidIds.includes(accessId));
        if (invalidAccessIds.length > 0) {
          this.invalidAccessIds.set(invalidAccessIds);
        } else {
          this.dialogRef.close(accessIds);
        }
      });
  }
}
