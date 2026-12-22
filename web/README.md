# KADAI Web

The Angular UI of KADAI (workplace, administration, monitor, history). Conventions for the whole
repository, including this module, are in [`AGENTS.md`](../AGENTS.md).

Use Yarn 4 via Corepack (`corepack enable`), not npm. Install the dependencies with
`yarn install --immutable`.

## Development server

Start the backend on `http://localhost:8080` in dev mode (the `Start Demo App DevMode` run configuration, i.e. the properties `devMode=true` and `enableCsrf=false`), then run `yarn start` (`ng serve`) for a dev server. Navigate to `http://localhost:4200/`. The app will automatically reload if you change any of the source files.

The dev server forwards every request to `/kadai` to the backend and logs in as the example user `admin` while doing so (see `proxy.conf.mjs`). That is why no login is needed during development. The credentials are added by the dev server and are never part of an application bundle.

## Code scaffolding

Run `ng generate component component-name` to generate a new standalone component. You can also use `ng generate directive|pipe|service|class`.

## Build

Run `yarn build` (`ng build`) to build the project. The build artifacts will be stored in the `dist/` directory. The production configuration is the default; use `--configuration development` for an unoptimized build. CI runs `yarn build:prod`.

## Lint and format

Run `yarn lint` (ESLint) and `yarn format` (Prettier). CI fails on lint errors.

## Running unit tests

Run `yarn test` (`ng test`) to execute the unit tests via [Vitest](https://vitest.dev/). Coverage is collected on every run and each file has to reach 80 % statements, branches, functions and lines.

## Running end-to-end tests

Start the demo app with history on `http://localhost:8080` (from the repository root: `./mvnw -B spring-boot:run -P history.plugin -pl :kadai-rest-spring-example-boot`), then run `yarn e2e-dev` to execute the [Cypress](https://www.cypress.io/) tests in `cypress/e2e`, or `yarn e2e-dev:open` for the interactive runner.

## Further help

To get more help on the Angular CLI use `ng help` or go check out the [Angular CLI documentation](https://angular.dev/tools/cli).
