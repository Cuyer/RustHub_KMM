# Reference mechanics and offline item details

The October 2026 reference update adds optional `mechanics` to item and monument
responses. Old responses remain valid. The data layer maps JSON into the pure
`ReferenceMechanics`/`MechanicValue` tree, preserving source keys, units, numeric
precision, and future fields. Presentation selects useful facts into localized
cards; it does not render a raw field dump. `MechanicLink` resolves direct links
and the source's `itemLink`/`entityLink` wrappers.

The same models, mapping, Room cache, and Compose views serve Android and iOS.
The item cache saves opened pages without prefetching the catalogue.

## Item details cache

`CachedItemRepository` decorates the existing `ItemsClientImpl`; catalogue paging
continues through the existing remote mediator. Each successful detail response
is stored as a complete `RustItem`, including crafting, recycling, raiding,
mechanics, and image URLs.

- Every online open refreshes from the API. There is no freshness window that
  suppresses an online request and no expiry that removes useful offline data.
- An explicit offline connectivity result returns a cached page immediately.
  The connectivity probe is bounded to 500 ms. A missing page still permits a
  network request, since connectivity probes can be inaccurate.
- Network/time-out failures and typed service outages can use the cached page.
  Authentication, forbidden, missing-resource, and unexpected failures remain
  errors; they do not become successful cached responses.
- Keys are `(item_id, language)`. Polish follows the API's English fallback;
  other languages never fall back to a different translation.
- Storage retains at most **100 recently opened language variants**, each at
  most **1 MiB of UTF-8 JSON**. Pruning runs in SQLite in the write transaction.
  These are payload bounds; SQLite file/WAL overhead is additional. Oversized
  pages still display online but are not saved.
- Storage errors never discard a successful network response. Damaged or
  mismatched cache entries are discarded and treated as cache misses.
- The cache contains public reference data and survives logout/account changes,
  as do the existing reference catalogues. Image bytes remain managed by the
  existing image loader; storing a page does not predownload every linked icon.

## Room migration and refreshing monuments

Schema **35**, registered by both database factories, preserves existing data:
`Room34To35Migration` adds nullable `monumentEntity.mechanics` with no SQL default,
creates `itemDetailsEntity` with a composite item/language primary key and an
index on `last_accessed_at`, and marks existing monument sync metadata `PENDING`.
Startup schedules a pending sync immediately instead of waiting for the weekly
job. Existing monument rows remain readable while offline or during that sync.

Deploy the backend fields and import the updated reference data to supply the
new content. Item details refresh on the next online open; pull to refresh the
monument list after an import. An old backend simply yields no mechanics pages.

For a feature rollback, retain schema 35 and its migration even if the new UI or
cache use is removed. Both existing database factories enable destructive
downgrade: shipping schema 34 to a device already on 35 can delete the database,
including unrelated data. Do not use a database downgrade as a feature rollback.

## Backup and verification

Android's explicit backup/transfer allowlists exclude the database. The portable
preferences and clone-library snapshots are unchanged, and the clone snapshot
reader still queries only `cloneEntity`. The cache starts empty on a restored
Android installation. On iOS it resides in the existing Documents database,
with no new cache-specific backup or exclusion policy.

Regression coverage lives in `ReferenceMechanicsMappingTest`,
`CachedItemRepositoryTest`, `ItemDetailsCacheCodecTest`, and
`Room34To35MigrationTest`; presentation coverage lives in `ReferenceMechanicsMapperTest`.
These cover old/malformed payloads, fractional values, complete-page persistence,
language isolation, offline and auth behavior, byte limits, LRU pruning, and
preservation of the monument primary key/index during migration.
