# iOS Migration — Block Index

Skill entry point: [`SKILL.md`](./SKILL.md).

| #   | Block        | Runbook                                       | Touches Koin? | Status |
|-----|--------------|-----------------------------------------------|---------------|--------|
| 00  | Foundation   | [blocks/00-foundation.md](./blocks/00-foundation.md) | yes (helper)  | required first |
| 01  | Onboarding   | [blocks/01-onboarding.md](./blocks/01-onboarding.md) | no            |        |
| 02  | Auth         | [blocks/02-auth.md](./blocks/02-auth.md)             | no            |        |
| 03  | Server       | [blocks/03-server.md](./blocks/03-server.md)         | **yes — adds 2 VM factories** |        |
| 04  | Item         | [blocks/04-item.md](./blocks/04-item.md)             | no            |        |
| 05  | Monument     | [blocks/05-monument.md](./blocks/05-monument.md)     | no            |        |
| 06  | Raid         | [blocks/06-raid.md](./blocks/06-raid.md)             | **yes — adds 3 VM factories + use cases** |        |
| 07  | Settings     | [blocks/07-settings.md](./blocks/07-settings.md)     | no            |        |
| 08  | About        | [blocks/08-about.md](./blocks/08-about.md)           | no            |        |
| 09  | Subscription | [blocks/09-subscription.md](./blocks/09-subscription.md) | no        |        |

Recommended order: **00 → 03 → 04 → 05 → 02 → 01 → 07 → 09 → 06 → 08**.

Shared docs to read once before block 00:

- [shared/conventions.md](./shared/conventions.md)
- [shared/koin-helpers.md](./shared/koin-helpers.md)
- [shared/viewmodel-bridge.md](./shared/viewmodel-bridge.md)
