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

// Proxy configuration of the development server (`yarn start`, configuration "development" of `ng serve`).
//
// The UI (http://localhost:4200) reaches the backend through this proxy, so that the browser only talks to the
// development server. The proxy logs in as the example user `admin`, which means that no login is needed during
// development. The credentials live in this file and are added by the development server to the proxied requests;
// they are never part of an application bundle. Use it only against a local backend started in dev mode.
// Everybody who can reach the dev server works as `admin` on that backend, so do not expose the dev server to other
// machines (`ng serve --host ...`).
const DEV_USER = 'admin';
const DEV_PASSWORD = 'admin';

export default {
  '/kadai': {
    target: 'http://localhost:8080',
    secure: false,
    headers: {
      Authorization: `Basic ${Buffer.from(`${DEV_USER}:${DEV_PASSWORD}`).toString('base64')}`
    }
  }
};
