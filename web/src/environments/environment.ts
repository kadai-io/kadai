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

// The file contents for the current environment will overwrite these during build.
// This is the development environment. `ng build` and `yarn build` use the production configuration by default,
// which replaces this file with `environment.prod.ts`. Only `ng serve`, `ng test` and
// `ng build --configuration development` use this file.
// The list of which env maps to which file can be found in the `fileReplacements` of `angular.json`.

import { BuildEnvironment } from './build-environment';

export const environment: BuildEnvironment = Object.freeze({
  production: false,
  kadaiRestUrl: '',
  kadaiLogoutUrl: '',
  kadaiLoginUrl: ''
});
