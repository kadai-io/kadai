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

import { Component, computed, inject, OnInit, signal } from '@angular/core';
import { Store } from '@ngxs/store';
import { FormBuilder, FormGroup, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { Observable, Subject } from 'rxjs';
import { toSignal } from '@angular/core/rxjs-interop';
import { customFieldCount, WorkbasketAccessItems } from 'app/shared/models/workbasket-access-items';
import {
  Direction,
  Sorting,
  WORKBASKET_ACCESS_ITEM_SORT_PARAMETER_NAMING,
  WorkbasketAccessItemQuerySortParameter
} from 'app/shared/models/sorting';
import { EngineConfigurationSelectors } from 'app/shared/store/engine-configuration-store/engine-configuration.selectors';
import { map, takeUntil } from 'rxjs/operators';
import { AccessId } from 'app/shared/models/access-id';
import { NotificationService } from 'app/shared/services/notifications/notification.service';
import { AccessItemsCustomisation, CustomField, CustomFields, getCustomFields } from 'app/shared/models/customisation';
import {
  LoadAccessItemsForAccessId,
  RemoveAccessItemsPermissions
} from 'app/shared/store/access-items-management-store/access-items-management.actions';
import { AccessItemsManagementSelector } from 'app/shared/store/access-items-management-store/access-items-management.selector';
import { MatDialog } from '@angular/material/dialog';
import { RequestInProgressService } from 'app/shared/services/request-in-progress/request-in-progress.service';
import { TypeAheadComponent } from 'app/shared/components/type-ahead/type-ahead.component';
import { AsyncPipe } from '@angular/common';
import { SvgIconComponent } from 'app/shared/components/svg-icon/svg-icon.component';
import { MatExpansionPanel, MatExpansionPanelHeader, MatExpansionPanelTitle } from '@angular/material/expansion';
import {
  MatCell,
  MatCellDef,
  MatColumnDef,
  MatHeaderCell,
  MatHeaderCellDef,
  MatHeaderRow,
  MatHeaderRowDef,
  MatRow,
  MatRowDef,
  MatTable
} from '@angular/material/table';
import { SortComponent } from 'app/shared/components/sort/sort.component';
import { MatFormField, MatLabel } from '@angular/material/form-field';
import { MatInput } from '@angular/material/input';
import { MatTooltip } from '@angular/material/tooltip';
import { MatCheckbox } from '@angular/material/checkbox';
import { MatButton } from '@angular/material/button';
import { MatIcon } from '@angular/material/icon';

export interface AccessItemRow {
  accessItem: WorkbasketAccessItems;
  form: FormGroup;
}

@Component({
  selector: 'kadai-administration-access-items-management',
  templateUrl: './access-items-management.component.html',
  styleUrls: ['./access-items-management.component.scss'],
  imports: [
    TypeAheadComponent,
    SvgIconComponent,
    MatExpansionPanel,
    MatExpansionPanelHeader,
    MatExpansionPanelTitle,
    MatTable,
    MatColumnDef,
    MatHeaderCellDef,
    MatHeaderCell,
    MatCellDef,
    MatCell,
    MatHeaderRowDef,
    MatHeaderRow,
    MatRowDef,
    MatRow,
    FormsModule,
    ReactiveFormsModule,
    SortComponent,
    MatFormField,
    MatLabel,
    MatInput,
    MatTooltip,
    MatCheckbox,
    MatButton,
    MatIcon,
    AsyncPipe
  ]
})
export class AccessItemsManagementComponent implements OnInit {
  dialog = inject(MatDialog);
  selectedAccessId = signal<AccessId | undefined>(undefined);
  defaultSortBy: WorkbasketAccessItemQuerySortParameter = WorkbasketAccessItemQuerySortParameter.ACCESS_ID;
  sortingFields: Map<WorkbasketAccessItemQuerySortParameter, string> = WORKBASKET_ACCESS_ITEM_SORT_PARAMETER_NAMING;
  sortModel: Sorting<WorkbasketAccessItemQuerySortParameter> = {
    'sort-by': this.defaultSortBy,
    order: Direction.DESC
  };
  isGroup: boolean = false;
  accessItemsCustomization$: Observable<AccessItemsCustomisation | undefined> = inject(Store).select(
    EngineConfigurationSelectors.accessItemsCustomisation
  );
  customFields$!: Observable<CustomField[]>;
  destroy$ = new Subject<void>();
  private formBuilder = inject(FormBuilder);
  private notificationService = inject(NotificationService);
  private store = inject(Store);
  private requestInProgressService = inject(RequestInProgressService);
  groups = toSignal(this.store.select(AccessItemsManagementSelector.groups).pipe(map((groups) => groups ?? [])), {
    initialValue: []
  });
  permissions = toSignal(
    this.store.select(AccessItemsManagementSelector.permissions).pipe(map((permissions) => permissions ?? [])),
    { initialValue: [] }
  );
  filterForm = this.formBuilder.nonNullable.group({ workbasketKeyFilter: '', accessIdFilter: '' });
  accessItemRows = signal<AccessItemRow[]>([]);
  private appliedFilter = signal({ workbasketKey: '', accessName: '' });
  visibleAccessItemRows = computed(() => {
    const { workbasketKey, accessName } = this.appliedFilter();
    return this.accessItemRows().filter(
      ({ accessItem }) =>
        accessItem.workbasketKey.toLowerCase().includes(workbasketKey.toLowerCase()) &&
        accessItem.accessName.toLowerCase().includes(accessName.toLowerCase())
    );
  });

  ngOnInit() {
    this.store
      .select(AccessItemsManagementSelector.accessItems)
      .pipe(takeUntil(this.destroy$))
      .subscribe((accessItems) => {
        this.accessItemRows.set(accessItems.map((accessItem) => this.createAccessItemRow(accessItem)));
      });

    this.requestInProgressService.setRequestInProgress(false);
  }

  onSelectAccessId(selected: AccessId | null) {
    if (!selected) {
      this.selectedAccessId.set(undefined);
      return;
    }
    if (this.selectedAccessId()?.accessId === selected.accessId) {
      return;
    }
    this.selectedAccessId.set(selected);
    this.accessItemRows.set([]);
    this.customFields$ = this.accessItemsCustomization$.pipe(
      map((c) => c ?? ({} as CustomFields)),
      getCustomFields(customFieldCount)
    );
    this.loadAccessItems();
  }

  loadAccessItems() {
    const accessId = this.selectedAccessId()?.accessId;
    if (!accessId) {
      return;
    }
    this.removeFocus();
    this.store
      .dispatch(new LoadAccessItemsForAccessId(accessId, this.sortModel))
      .pipe(takeUntil(this.destroy$))
      .subscribe();
  }

  applyFilter() {
    const { workbasketKeyFilter, accessIdFilter } = this.filterForm.getRawValue();
    this.appliedFilter.set({ workbasketKey: workbasketKeyFilter, accessName: accessIdFilter });
  }

  revokeAccess() {
    const accessId = this.selectedAccessId()?.accessId;
    if (!accessId) {
      return;
    }
    this.notificationService.showDialog('ACCESS_ITEM_MANAGEMENT_REVOKE_ACCESS', { accessId }, () => {
      this.store
        .dispatch(new RemoveAccessItemsPermissions(accessId))
        .pipe(takeUntil(this.destroy$))
        .subscribe(() => {
          this.loadAccessItems();
        });
    });
  }

  sorting(sort: Sorting<WorkbasketAccessItemQuerySortParameter>) {
    this.sortModel = sort;
    this.loadAccessItems();
  }

  removeFocus() {
    if (document.activeElement instanceof HTMLElement) {
      document.activeElement.focus();
    }
  }

  clearFilter() {
    this.filterForm.reset();
    this.applyFilter();
  }

  ngOnDestroy() {
    this.destroy$.next();
    this.destroy$.complete();
  }

  private createAccessItemRow(accessItem: WorkbasketAccessItems): AccessItemRow {
    const form = this.formBuilder.group(accessItem);
    form.controls.accessId.setValidators(Validators.required);
    form.disable();
    return { accessItem, form };
  }
}
