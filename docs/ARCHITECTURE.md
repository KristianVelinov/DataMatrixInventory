# Architecture

## Modules

```
inventory-parent
├── common            config, errors, validation, paging, JSON, HTTP server and client, access rules
├── common-db         connection pool, SQL helper, transactions, migrations
├── identity          accounts, sessions, groups; a library hosted by inventory-api
├── inventory-api     items, boxes, record lookup, label publishing
├── scanner-gateway   ECC 200 codec, sticker file, scanning, label files
├── document-api      files, links and their attachment to items
├── client-api        Java client of the three services, without any user interface
├── desktop-client    JavaFX program built on client-api
└── system-tests      all services and the client library together; not part of the application
```

| Service           | Depends on            | Owns                                  | Calls                  |
| ----------------- | --------------------- | ------------------------------------- | ---------------------- |
| `inventory-api`   | `common`, `common-db`, `identity` | `items`, `boxes`; through `identity`: `users`, `sessions`, `account_groups`, `group_members` | gateway (labels) |
| `scanner-gateway` | `common`              | the sticker file, **no database**     | inventory (token, lookup)     |
| `document-api`    | `common`, `common-db` | `documents`, `item_documents`, files  | inventory (token, item check) |
| `desktop-client`  | `client-api`          | the user's local settings             | all three                     |

No service depends on another's code. They share only the library modules and talk over
HTTP + JSON. The clients depend on no server module and never reach the database.

## Authentication and groups

```
client ── Bearer token + X-Group-Id ──► any service
                                          │ AccessGuard: who is this, and may they do this here?
                                          ├─ inventory-api: asks the identity module directly
                                          └─ gateway, documents: GET /api/v1/auth/session on inventory-api
inventory-api ── X-Service-Key ──► gateway /internal/v1/stickers
```

- Every route declares an `Access`: `PUBLIC`, `ACCOUNT`, `GROUP_READ`, `GROUP_WRITE` or
  `SERVICE`. Without a declaration, `GET` is `GROUP_READ` and everything else `GROUP_WRITE`, so a
  forgotten route is closed rather than open.
- The group of a request is passed as an argument through use cases and repositories. Every query
  filters by it, and a record of another group answers 404, like one that does not exist.
- The database enforces the same boundary: `group_id` on items, boxes and documents, composite
  foreign keys (an item cannot sit in another group's box, nor share a document across groups),
  and triggers that forbid moving a record to another group.
- The other services ask the inventory service on every request, so signing out or removing a
  member takes effect at once. If it is down, they answer 503.

## Desktop client

```
desktop-client                               client-api
├── DesktopApp   composition root, sign-in ↔ main window     InventoryClient ─ one API class per area
├── shell        sidebar, group switcher                     Transport       the only HTTP and JSON code
├── items, boxes, documents, scan, group, account, auth      model           records mirroring the JSON
├── labels       the label dialog that items, boxes and scan open
├── shared       what more than one screen uses: record pickers, item columns
└── ui           tables, forms, dialogs, background tasks
```

Screens see two small interfaces (`Workspace`, `AccountSession`), not the window. Requests run on
virtual threads through `Tasks`, which also handles an ended session in one place. Forms turn
text into values and show what the server refuses; the rules stay on the server. Hiding actions
from roles that may not use them is a convenience: the services enforce roles themselves.

Packages of the client depend on each other one way only (`ui` ← `shared` ← `documents` ←
`items` ← `boxes` ← `shell`). When two screens need the same piece, it goes in `shared`, so
neither screen imports the other; `ArchitectureTest` fails the build on a circle.

## Main flows

**Create an item or box.** The inventory service saves it and, after the commit, asks the
gateway for a sticker. A failure there is logged and never undoes or fails the save;
`POST /api/v1/labels/refresh` repairs any difference. A lock keeps a refresh from running
between "read all IDs" and a new item's sticker.

**Scan.** Raw bits → structure and size check (`frame`) → finder pattern and rotation →
codewords → Reed-Solomon correction → text (`datamatrix`) → ID format check → the gateway asks
`GET /api/v1/records/{id}` and passes the answer on.

**Delete an item.** The inventory service deletes the row; the database drops its document links
with it. After the commit the gateway is asked to remove the sticker.

**Upload a document.** Metadata and item are checked → the body is streamed into the file store
(size limit, SHA-256) → the record and item link are saved in one transaction → if that fails,
the file is removed. Deleting removes the record first, then the file.

## Layers inside a feature

```
box/                     documents/
├── domain               ├── domain
├── application          ├── application     use cases, and the interfaces they need
├── persistence          ├── persistence     handwritten PostgreSQL
└── http                 ├── storage         files on disk
                         ├── inventory       HTTP client for item checks
                         └── http            routes and JSON bodies
```

Dependencies point inwards: adapters (`http`, `persistence`, ...) → `application` → `domain`.
Composition roots (`IdentityModule`, `InventoryModule`, `DocumentModule`, `ScannerGateway`) are
the only places that choose implementations. `ArchitectureTest` (in the services, `identity` and
the desktop client) fails the build if a layer imports something it must not.

## How SOLID shows up

- **Single responsibility:** commands, queries, SQL, row mapping and HTTP are separate classes;
  encoding, error correction, module placement and framing are separate parts of the codec.
- **Open/closed:** new behaviour is a new implementation: `HttpModule`, `LabelRenderer`,
  `RecordResolver`, `DomainException`.
- **Liskov substitution:** services run unchanged against in-memory implementations in the tests.
- **Interface segregation:** management and catalog interfaces are separate for items, boxes and
  documents.
- **Dependency inversion:** use cases depend on `Transactions`, repositories, `LabelStore`,
  `BlobStore`, `ItemDirectory`, `ScanSource`, `PasswordHasher`, `Authenticator`, not on JDBC,
  files or HTTP.

## Extension points

| To add                      | Do this                                                                 |
| --------------------------- | ----------------------------------------------------------------------- |
| A USB scanner               | Implement `ScanSource` (or post its bits to `/api/v1/scans/raw`)        |
| A label format              | Implement `LabelRenderer` and register it in `ScannerGateway`           |
| A scannable record type     | Implement `RecordResolver`; extend `LabelIds` and `JdbcLabelIdSource`   |
| Another file storage        | Implement `BlobStore`                                                   |
| A view-only role            | Add `VIEWER` to `Role` (no write rights), extend the role check constraint in a new identity migration, add it to the desktop client's role choice |
| Another client (web, mobile) | Use the HTTP API; for Java, reuse `client-api`                         |
| A document type             | Add the constant to `DocumentType` and a migration for the constraint   |
| A bigger symbol             | Extend `Symbology`, `ModulePlacement` and `FinderPattern`               |
| A feature                   | Migration, `domain`, `application`, `persistence`, `http`, wire it in the composition root, extend `ArchitectureTest`, then a `client-api` class and a screen |

## Decisions

| Decision | Reason | Revisit when |
| --- | --- | --- |
| JDK `HttpServer`, virtual threads | No framework; replaceable behind `ApiServer` | TLS or heavy file traffic makes it limiting |
| No ORM yet | Few tables; handwritten SQL is easy to follow and test | Mapping gets repetitive: implement the repository interfaces with an ORM |
| Own small migrator, one history per module | Few lines; services upgrade their own tables | Migrations get complex: switch to Flyway |
| IDs from PostgreSQL sequences | Atomic and permanent; capped at 7 digits; gaps are normal | — |
| Version column | Two clients cannot silently overwrite each other | — |
| Only the system assigns IDs; a scanned unused code cannot become a record | IDs must stay A/B + 7 digits from the sequences | — |
| Items can be archived (kept) or deleted (gone) | The description asks for archiving; deletion removes mistakes | A history of deleted records is needed |
| Deleting an item cascades only to its document links | Documents may describe other items; the database does it atomically across both services' tables | Databases are split: the document service has to be told |
| Only empty boxes can be deleted | Items must never vanish or lose their place silently | The API should offer "empty, then delete" |
| Box contents are queried, never stored | One source of truth (`items.box_id`) | — |
| Data rules live in the backend and database | Clients are not trusted to validate | — |
| Labels published after commit, best effort | The gateway being off must not block cataloguing | Lost labels become a problem: use an outbox table and a retry job |
| One synchronous label call per new record | Simple; the sticker appears immediately | Bulk imports: publish in the background |
| Sticker file rewritten on each change | Always consistent; fine for thousands of stickers | Many more: index it or store it differently |
| Own ECC 200 codec, 12 × 12 only | The project asks for it; 9 characters need no more. Checked against ZXing and libdmtx | Longer content is needed |
| One database shared by both stateful services | As in the description; each table has one owner | Splitting databases: drop the foreign key in `item_documents` |
| Documents check items over HTTP | No reading of another service's tables | — |
| Groups own records, not people | Members share everything; leaving a group loses nothing | Per-record rights are needed |
| Opaque session tokens in the database | Revocable at once; nothing to sign or verify | Token checks become a bottleneck: cache briefly |
| `identity` as a library inside the inventory service | One process fewer; its only seam is `Authenticator` | Other applications need the accounts |
| PBKDF2 from the JDK | No extra dependency | A memory-hard hash is wanted: implement `PasswordHasher` |
| Attempt limit kept in memory | Enough for one instance | Several instances: store it in the database |
| JavaFX with screens written in Java and one stylesheet | Typed, no markup to keep in step | Screens are to be designed in Scene Builder (FXML) |
| Files on disk under generated names | Simple, safe against path tricks | Several machines: object storage behind `BlobStore` |
| Downloads are always attachments | An uploaded HTML or SVG file cannot run in the service's origin | A viewer needs inline display of safe types |

## Deliberate limits

- No TLS; services listen on loopback only.
- No password reset, no e-mail, no way to delete an account.
- The group invite code does not expire; an owner replaces it by hand.
- The desktop client does not refresh by itself when another member changes something, and a
  running transfer cannot be cancelled.
- Scanning covers a bit grid, not a camera image: finding a symbol in a photo is not done, and a
  USB scanner source is not written.
- A file left behind by a crash between storing and saving is not cleaned up automatically.

## Changing the schema

Never edit an applied script. Add the next `V..__name.sql` under the owning service's
`src/main/resources/db/migration/<module>/` and list it in that service's `MIGRATIONS`.

## Roadmap

1. A real `ScanSource` for USB hardware.
2. View-only members.
3. TLS, then Docker Compose, persistent volumes, backups and restore checks. Containers need
   `*_BIND_ADDRESS=0.0.0.0`, service URLs by container name, one shared `SERVICE_KEY`, and `TZ`
   (for example `Europe/Sofia`): they default to UTC, which shifts what counts as "today".
4. Later additions from the description, such as `parent_box_id`, `purchases` and
   `purchase_items`, as new migrations.
