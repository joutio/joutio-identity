## [0.5.0](https://github.com/joutio/joutio-identity/compare/v0.4.4...v0.5.0) (2026-12-23)

### ⚠ BREAKING CHANGES

* domain contracts reshaped for the BFF screens; schema reset (V1 only).
Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>
Claude-Session: https://claude.ai/code/session_01SY4koa9iWd37JKs7uutTNQ

### Features

* own account rulings, staff and sign-in records for the BFF screens ([dd3317e](https://github.com/joutio/joutio-identity/commit/dd3317e342bdbd8276681c2c9c84430c68156bdf))

## [0.4.4](https://github.com/joutio/joutio-identity/compare/v0.4.3...v0.4.4) (2026-12-15)

### Bug Fixes

* **deps:** bump joutio-parent to 0.8.1 ([a6d0973](https://github.com/joutio/joutio-identity/commit/a6d0973860e65419c7fb120aab0096a547588963))

## [0.4.3](https://github.com/joutio/joutio-identity/compare/v0.4.2...v0.4.3) (2026-12-15)

### Bug Fixes

* **identity:** publish the image on the gRPC command bus ([70253d5](https://github.com/joutio/joutio-identity/commit/70253d5d4e23cccc2195a995b500210c88df7378))

## [0.4.2](https://github.com/joutio/joutio-identity/compare/v0.4.1...v0.4.2) (2026-12-15)

### Bug Fixes

* **identity:** drop the HTTP command bus endpoints with joutio-parent 0.8.0 ([4fb862f](https://github.com/joutio/joutio-identity/commit/4fb862f539236a2ea2cc4151193358205ea701e0))

## [0.4.1](https://github.com/joutio/joutio-identity/compare/v0.4.0...v0.4.1) (2026-12-14)

### Bug Fixes

* **deps:** bump joutio-parent to 0.6.0 ([e26c4bc](https://github.com/joutio/joutio-identity/commit/e26c4bcf6614d25e84b5bd1bdc61f86025e2a6e7))

## [0.4.0](https://github.com/joutio/joutio-identity/compare/v0.3.1...v0.4.0) (2026-12-10)

### ⚠ BREAKING CHANGES

* **identity:** live query updates carry the query record; the read-only event types are removed.

### Features

* **identity:** emit the account and status values to their live queries ([7405b30](https://github.com/joutio/joutio-identity/commit/7405b30db0af336961d0a746fcf8fa0f2f471068))

## [0.3.1](https://github.com/joutio/joutio-identity/compare/v0.3.0...v0.3.1) (2026-12-09)

### Bug Fixes

* **identity:** serialise value objects with SDK 0.4.2 ([dde37c7](https://github.com/joutio/joutio-identity/commit/dde37c7fb31ca3407c15f18a0dd02ef5f6f16bad))

## [0.3.0](https://github.com/joutio/joutio-identity/compare/v0.2.0...v0.3.0) (2026-12-09)

### ⚠ BREAKING CHANGES

* **identity:** model the account with value objects and jMolecules stereotypes

### Code Refactoring

* **identity:** model the account with value objects and jMolecules stereotypes ([26d7f34](https://github.com/joutio/joutio-identity/commit/26d7f3482f3b385065451b902efc2d9feb5ba5e2))

## [0.2.0](https://github.com/joutio/joutio-identity/compare/v0.1.0...v0.2.0) (2026-12-09)

### ⚠ BREAKING CHANGES

* **identity:** model the account as a DDD aggregate with domain facts

### Bug Fixes

* **deps:** pin the published joutio-parent 0.3.0 ([0af6500](https://github.com/joutio/joutio-identity/commit/0af65008caf045650a82fb09a71578da4bbc6d35))

### Code Refactoring

* **identity:** model the account as a DDD aggregate with domain facts ([0743561](https://github.com/joutio/joutio-identity/commit/0743561d5561dbdb5a0184b25ac01511e9d73ba2))

## [0.1.0](https://github.com/joutio/joutio-identity/compare/v0.0.3...v0.1.0) (2026-12-08)

### ⚠ BREAKING CHANGES

* **identity:** serve the account record, the public status and their domain events

### Features

* **identity:** serve the account record, the public status and their domain events ([280284e](https://github.com/joutio/joutio-identity/commit/280284ec1801ff6c530e2794f2f0cecb08536ae3))

## [0.0.3](https://github.com/joutio/joutio-identity/compare/v0.0.2...v0.0.3) (2026-12-03)

### Performance Improvements

* **deps:** bump joutio-parent to 0.0.3 ([06c2aa8](https://github.com/joutio/joutio-identity/commit/06c2aa8a65265fed3c63316b842f7ba836bced1d))

## [0.0.2](https://github.com/joutio/joutio-identity/compare/v0.0.1...v0.0.2) (2026-12-03)

### Bug Fixes

* **deps:** bump joutio-parent to 0.0.2 ([bd24b23](https://github.com/joutio/joutio-identity/commit/bd24b23537cf017c5e39427719bdd124b45a6a90))

## [0.0.1](https://github.com/joutio/joutio-identity/compare/v0.0.0...v0.0.1) (2026-12-02)

### Bug Fixes

* first release ([a9f599f](https://github.com/joutio/joutio-identity/commit/a9f599ff56c4a8afdae8eb3b6a97067d1e4cd72b))
