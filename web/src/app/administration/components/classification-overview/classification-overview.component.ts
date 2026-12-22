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

import { Component, inject, OnDestroy, OnInit, signal } from '@angular/core';
import { ActivatedRoute, Router } from '@angular/router';
import { detailOutletParams } from 'app/administration/administration.routes';
import { Observable, Subject } from 'rxjs';
import { Store } from '@ngxs/store';
import { takeUntil } from 'rxjs/operators';
import { ClassificationSelectors } from 'app/shared/store/classification-store/classification.selectors';
import {
  CreateClassification,
  DeselectClassification,
  GetClassifications,
  SelectClassification
} from 'app/shared/store/classification-store/classification.actions';
import { Classification } from 'app/shared/models/classification';
import { ClassificationListComponent } from 'app/administration/components/classification-list/classification-list.component';

import { ClassificationDetailsComponent } from 'app/administration/components/classification-details/classification-details.component';
import { SvgIconComponent } from 'app/shared/components/svg-icon/svg-icon.component';

@Component({
  selector: 'kadai-administration-classification-overview',
  templateUrl: './classification-overview.component.html',
  styleUrls: ['./classification-overview.component.scss'],
  imports: [ClassificationListComponent, ClassificationDetailsComponent, SvgIconComponent]
})
export class ClassificationOverviewComponent implements OnInit, OnDestroy {
  showDetail = signal(false);
  selectedClassification$: Observable<Classification> = inject(Store).select(
    ClassificationSelectors.selectedClassification
  );
  routerParams: any;
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  private store = inject(Store);
  private destroy$ = new Subject<void>();

  ngOnInit() {
    detailOutletParams(this.route, this.router)
      .pipe(takeUntil(this.destroy$))
      .subscribe((params) => {
        this.routerParams = params;

        const id: string | undefined = this.routerParams.id;
        // the tree, the list and the details navigate here after they selected or created a classification
        const selectedClassification = this.store.selectSnapshot(ClassificationSelectors.selectedClassification);
        if (!id) {
          this.store.dispatch(new DeselectClassification());
        } else if (id.indexOf('new-classification') !== -1) {
          if (!selectedClassification || selectedClassification.classificationId) {
            this.store.dispatch(new CreateClassification());
          }
        } else if (selectedClassification?.classificationId !== id) {
          this.store
            .dispatch(new SelectClassification(id))
            .subscribe(() => this.store.dispatch(new GetClassifications()));
        }
      });

    this.selectedClassification$.pipe(takeUntil(this.destroy$)).subscribe((selectedClassification) => {
      this.showDetail.set(!!selectedClassification);
    });
  }

  ngOnDestroy() {
    this.destroy$.next();
    this.destroy$.complete();
  }
}
