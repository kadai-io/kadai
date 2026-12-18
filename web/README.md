# Admin

This project was generated with [Angular CLI](https://github.com/angular/angular-cli) version 1.0.3.

## Development server

Start the backend on `http://localhost:8080` in dev mode (the `Start Demo App DevMode` run configuration, i.e. the properties `devMode=true` and `enableCsrf=false`), then run `yarn start` (`ng serve`) for a dev server. Navigate to `http://localhost:4200/`. The app will automatically reload if you change any of the source files.

The dev server forwards every request to `/kadai` to the backend and logs in as the example user `admin` while doing so (see `proxy.conf.mjs`). That is why no login is needed during development. The credentials are added by the dev server and are never part of an application bundle.

## Code scaffolding

Run `ng generate component component-name` to generate a new component. You can also use `ng generate directive|pipe|service|class|module`.

## Build

Run `yarn build` (`ng build`) to build the project. The build artifacts will be stored in the `dist/` directory. The production configuration is the default; use `--configuration development` for an unoptimized build.

## Running unit tests

Run `ng test` to execute the unit tests via [Karma](https://karma-runner.github.io).

## Further help

To get more help on the Angular CLI use `ng help` or go check out the [Angular CLI README](https://github.com/angular/angular-cli/blob/master/README.md).
