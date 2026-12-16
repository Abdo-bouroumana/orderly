# GestionApp frontend

Angular 22, Tailwind CSS 4 and [spartan-ui](https://www.spartan.ng).

## Commands

| Command                              | What it does                                                                                                     |
| ------------------------------------ | ---------------------------------------------------------------------------------------------------------------- |
| `npm install`                        | Installs the dependencies                                                                                        |
| `npm start`                          | Development server on http://localhost:4200. `/api` is forwarded to the backend on port 8080 (`proxy.conf.json`) |
| `npm test`                           | Tests (Vitest)                                                                                                   |
| `npm run build`                      | Production build, in `dist/`                                                                                     |
| `npx ng g @spartan-ng/cli:ui dialog` | Adds a spartan component (here: dialog) to `libs/ui`                                                             |

## Structure

| Folder                | Contents                                                                                                                                        |
| --------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------- |
| `src/app/core`        | Used once by the whole app: session, HTTP interceptor, guards, API errors, models, icons                                                        |
| `src/app/features`    | The pages and their logic, by subject, like the backend: `auth`, `orders`, `returns`, `users`, `audit`, `dashboard`, `notifications`, `profile` |
| `src/app/layout`      | The frame around the pages: menu, breadcrumb, bell, account                                                                                     |
| `src/app/shared/ui`   | Reused pieces: status badge, form field, notice, the confirmation dialog                                                                        |
| `src/app/shared/list` | What every list needs: filters, sorting and pages kept in the address                                                                           |
| `src/app/*.routes.ts` | The addresses. `my` and `admin` are downloaded on demand                                                                                        |
| `libs/ui`             | spartan components. Copied into the project: they can be edited                                                                                 |
