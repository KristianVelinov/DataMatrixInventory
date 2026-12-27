# Inventory with Data Matrix

A shared catalogue of physical items and storage boxes, labelled with Data Matrix ECC 200
stickers. A group of people (a family, a lab, a school…) sees and changes the same records.
Plain Java, HTTP + JSON, PostgreSQL, and a JavaFX desktop client.

| Service           | Does                                               | Port |
| ----------------- | -------------------------------------------------- | ---- |
| `inventory-api`   | Items, boxes, record lookup                        | 8080 |
| `scanner-gateway` | Decodes scans, generates labels, keeps the stickers | 8081 |
| `document-api`    | Files and links attached to items                  | 8082 |
| `desktop-client`  | The graphical program; talks to the three services |  —   |

`inventory-api` also handles accounts, sign-in and groups.

## Architecture

Three small HTTP services and a desktop client. The services share code only through library
modules, never through each other's classes.

```mermaid
flowchart LR
    desktop["desktop-client<br/>JavaFX screens"] --> clientapi["client-api<br/>HTTP + JSON client"]
    clientapi -->|HTTP + JSON| inventory["inventory-api :8080<br/>items, boxes, accounts, groups"]
    clientapi -->|HTTP + JSON| gateway["scanner-gateway :8081<br/>decode scans, make labels"]
    clientapi -->|HTTP + JSON| documents["document-api :8082<br/>files and links"]
    inventory -->|add or remove stickers| gateway
    gateway -->|check token, look up record| inventory
    documents -->|check token and item| inventory
    inventory --> db[("PostgreSQL")]
    documents --> db
    gateway --> stickers[/"data/stickers.txt"/]
    documents --> files[/"data/documents/"/]
```

Inside each service the code is split into layers, and every arrow points inwards:

```mermaid
flowchart LR
    http["http<br/>routes and JSON"] --> application["application<br/>use cases and the<br/>interfaces they need"]
    persistence["persistence, storage<br/>SQL and files"] --> application
    application --> domain["domain<br/>rules, no input or output"]
```

- **`domain`** holds the rules (for example what a valid purchase date is) and knows nothing
  about HTTP, SQL or files.
- **`application`** holds the use cases and declares the interfaces they need, such as
  `ItemRepository`. It never imports JDBC, files or HTTP.
- **`persistence` and `storage`** implement those interfaces. The data layer depends on the
  logic's interfaces, so the logic never depends on the database.
- **`http`** turns requests into use case calls and answers into JSON. It holds no business
  rules and no SQL.
- A **composition root** per service (`InventoryModule`, `IdentityModule`, `DocumentModule`,
  `ScannerGateway`) is the only place that picks implementations and passes them in through
  constructors.
- `ArchitectureTest` in each module fails the build if a layer imports what it must not.

The desktop client only calls the services over HTTP, through `client-api`. More detail,
decisions and extension points: [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md).

## Requirements

- JDK 21 or newer
- Maven 3.9 or newer (the one bundled with IntelliJ IDEA is fine)
- PostgreSQL 16 or newer, with a UTF-8 locale

## Set up and run

1. Create the databases and the `inventory` user (once):

   ```bash
   psql -U postgres -f database/create-databases.sql     # Windows
   sudo -u postgres psql < database/create-databases.sql # Linux
   ```

2. Build and test:

   ```bash
   mvn clean package
   ```

   This also runs the tests, which use the database from step 1; see [Tests](#tests).

3. Start each service in its own terminal, **from the project folder**, and `inventory-api`
   first (`document-api` needs the tables it creates):

   ```bash
   java -jar inventory-api/target/inventory-api.jar
   java -jar scanner-gateway/target/scanner-gateway.jar
   java -jar document-api/target/document-api.jar
   ```

   Database tables are created and upgraded automatically.

4. Start the desktop client:

   ```bash
   java -jar desktop-client/target/desktop-client.jar
   ```

   Choose **Create a new account**, then create a group or join one with its invite code.

The services answer health checks at <http://localhost:8080/health>,
<http://localhost:8081/health> and <http://localhost:8082/health>. Example calls are in
[`requests.http`](requests.http) (runs in IntelliJ IDEA Ultimate or the VS Code *REST Client*
extension).

### Visual Studio Code reports build path problems

After modules are added or a `pom.xml` changes, the Java extension may still use its old project
model (*Missing artifact com.inventory:…*, *references non existing library*). Open the Command
Palette (Ctrl+Shift+P) and run **Java: Reload Projects**; if the entries stay, run **Java: Clean
Java Language Server Workspace** and let it restart. The folder to open is the one with the root
`pom.xml`.

### Upgrading an existing installation

Stop all services and the client, build, and start the services again in the order above. The
database is upgraded on start. Items can only be deleted while attached to documents once the new
`document-api` has started.

### Upgrading a database from before accounts and groups

Stop all services, back up the database, build, and start the new `inventory-api` **before** the
new `document-api`. Existing items, boxes and documents are put in a group called
*Existing records*, which has no members until **the first account that signs up** becomes its
owner. Create your own account first. Then use **Scan → Refresh from database** once if any
sticker is missing.

Files created while running go to `data/` (ignored by Git):

- `data/stickers.txt`: the emulated stickers
- `data/documents/`: uploaded files. **Back this up together with the database**; each is
  useless without the other.
- `data/service.key`: a generated secret the services use among themselves. Keep it private.

All services listen only on this computer. Traffic is not encrypted, so put a TLS proxy in
front of them before using them over a network: passwords and tokens would otherwise be readable.

## Desktop client

| Screen        | What you can do there                                                       |
| ------------- | --------------------------------------------------------------------------- |
| Sign in       | Sign in, create an account, set and test the server addresses               |
| Items         | Search and filter, create, edit, move, archive, restore, delete; documents; labels |
| Boxes         | Search, create, edit, move, delete; contents; put items in and out; labels  |
| Documents     | Search and filter, upload, add links, open, save, edit, delete, attach      |
| Scan          | Scan stickers, decode raw bits; list, add, remove and refresh stickers      |
| Group         | Invite code, members and roles, rename, leave, delete; create or join       |
| Account       | Change name or password, sign out, check the services                       |

The top bar switches between your groups, opens any record by its ID and reloads the screen
(also **F5**). Other members' changes appear when a screen is opened or reloaded.

- **Delete** removes an item for good, **Archive** keeps its record. See [Archiving and deleting](#archiving-and-deleting).
- Saving a record that someone else changed meanwhile is refused; **Reload** shows their version.
- Files that could run a program (`.exe`, `.bat`, `.html`, …) are not opened from the client,
  only saved.
- *Keep me signed in* stores the session token in your user preferences (the registry on
  Windows). Do not use it on a shared Windows account. The password is never stored.
- To run a second copy with its own settings, for example to try another member:
  `java -Dinventory.profile=second -jar desktop-client/target/desktop-client.jar`.
- The jar contains the JavaFX libraries of the system it was built on. Build on each kind of
  system you want to run it on. Java may print a warning about an *unsupported JavaFX
  configuration* at start; it can be ignored.

## Accounts, groups and sign-in

Anyone can create an account. Items, boxes and documents belong to a **group**, never to a
person. Each account can belong to several groups.

| Role     | Records                 | Group                                                  |
| -------- | ----------------------- | ------------------------------------------------------ |
| `OWNER`  | See and change          | Rename, delete, invite code, roles, remove members     |
| `MEMBER` | See and change          | See members, leave                                     |

A group keeps at least one owner, and only an empty group can be deleted. A view-only role is
planned.

Sign up or sign in to get a **token**, then send it with every request:

```
Authorization: Bearer <token>
X-Group-Id: <group id>          for items, boxes, records, labels, stickers, scans, documents
```

Account and group calls need only the token, and so does downloading a label.

| Method and path (port 8080)                  | Purpose                                      |
| -------------------------------------------- | -------------------------------------------- |
| `POST /api/v1/auth/signup`                   | `{username, password, displayName}` → token  |
| `POST /api/v1/auth/login`                    | `{username, password}` → token and groups    |
| `GET /api/v1/auth/session`                   | The account and its groups                   |
| `POST /api/v1/auth/logout`                   | End this session                             |
| `PUT /api/v1/account`                        | `{displayName}`                              |
| `PUT /api/v1/account/password`               | `{currentPassword, newPassword}`             |
| `GET /api/v1/groups`                         | Your groups                                  |
| `POST /api/v1/groups`                        | `{name}`: create; you are its owner          |
| `POST /api/v1/groups/join`                   | `{inviteCode}`: join as a member             |
| `GET /api/v1/groups/{id}`                    | Members; owners also see the invite code     |
| `PUT /api/v1/groups/{id}`                    | `{name}` (owner)                             |
| `DELETE /api/v1/groups/{id}`                 | Delete an empty group (owner)                |
| `POST /api/v1/groups/{id}/invite-code`       | Replace the invite code (owner)              |
| `PUT /api/v1/groups/{id}/members/{userId}`   | `{role}` (owner)                             |
| `DELETE /api/v1/groups/{id}/members/{userId}`| Remove a member (owner), or leave            |

- Username: 3–32 Latin letters, digits, `.`, `_`, `-`; not case-sensitive. Password: 8–128
  characters, different from the username.
- A session lasts `AUTH_SESSION_DAYS`. Changing the password ends all other sessions.
- Password hashes use PBKDF2-HMAC-SHA256; only a digest of each token is stored.
- After 10 attempts within 5 minutes (sign-in, password check, invite code) the answer is 429.
  The count is kept in memory and is cleared by a success or a restart.
- There is no password reset: nothing sends e-mail.

## Stickers without a scanner

With no scanner hardware, a text file plays the part of the printed stickers. Each sticker is
the 12 × 12 symbol as bits (`1` = dark), with a blank line between stickers:

```
# A0000001
101010101010
110010000011
...
111111111111
```

- Creating an item or a box adds its sticker at once. Deleting one removes it. Archived items
  keep theirs.
- If the gateway is not running, the item or box is still saved and a warning is logged.
  `POST /api/v1/labels/refresh` on the inventory API then repairs the file: it adds missing
  stickers and removes unused, unreadable and duplicate ones.
- You may edit the file by hand. A sticker can be 12 rows of 12 (144 bits) or only the data
  region, 10 rows of 10 (100 bits), also written on a single line. `#` starts a comment. Save it
  as UTF-8.
- The comment is only for you: the gateway always decodes the bits. Up to three damaged
  codewords (bytes) are repaired.

`POST http://localhost:8081/api/v1/scans` "pulls the trigger": it scans the next sticker in the
file, starting over at the end, and returns the decoded ID with the inventory record. Send
`{"position": 2}` to scan a particular one.

## Configuration

Environment variables; every one has a default.

| Variable                 | Default                                      | Used by   |
| ------------------------ | -------------------------------------------- | --------- |
| `INVENTORY_DB_URL`       | `jdbc:postgresql://localhost:5432/inventory` | inventory |
| `INVENTORY_DB_USER`      | `inventory`                                  | inventory |
| `INVENTORY_DB_PASSWORD`  | `inventory`                                  | inventory |
| `INVENTORY_DB_POOL_SIZE` | `10`                                         | inventory |
| `INVENTORY_BIND_ADDRESS` | `127.0.0.1`                                  | inventory |
| `INVENTORY_PORT`         | `8080`                                       | inventory |
| `SCANNER_GATEWAY_URL`    | `http://127.0.0.1:8081` (`off` = no labels)  | inventory |
| `SCANNER_STICKER_FILE`   | `data/stickers.txt`                          | gateway   |
| `SCANNER_BIND_ADDRESS`   | `127.0.0.1`                                  | gateway   |
| `SCANNER_PORT`           | `8081`                                       | gateway   |
| `DOCUMENT_DB_URL`        | `jdbc:postgresql://localhost:5432/inventory` | documents |
| `DOCUMENT_DB_USER`       | `inventory`                                  | documents |
| `DOCUMENT_DB_PASSWORD`   | `inventory`                                  | documents |
| `DOCUMENT_DB_POOL_SIZE`  | `10`                                         | documents |
| `DOCUMENT_BIND_ADDRESS`  | `127.0.0.1`                                  | documents |
| `DOCUMENT_PORT`          | `8082`                                       | documents |
| `DOCUMENT_STORE_DIR`     | `data/documents`                             | documents |
| `DOCUMENT_MAX_FILE_MB`   | `200`                                        | documents |
| `INVENTORY_API_URL`      | `http://127.0.0.1:8080`                      | gateway, documents |
| `AUTH_SESSION_DAYS`      | `30` (1–365)                                 | inventory |
| `SERVICE_KEY`            | empty: use the key file                      | inventory, gateway |
| `SERVICE_KEY_FILE`       | `data/service.key`                           | inventory, gateway |

The inventory service and the gateway must share one service key: run them from the same folder,
or give both the same `SERVICE_KEY` (at least 24 characters without spaces).

## Tests

```bash
mvn clean package
```

One command builds the project and runs **all** tests: the unit tests, the database tests and
the end-to-end tests of the services and the client.

The database and end-to-end tests use the `inventory_test` database and the `inventory` user
that step 1 of [Set up and run](#set-up-and-run) created, so PostgreSQL must be running.
**They erase all accounts, groups and records in that database**, and refuse any database whose
name does not end in `_test`. They use their own ports and temporary folders.

If PostgreSQL cannot be reached, those tests are skipped and a warning names the reason; the
unit tests still run. A build that shows `Skipped` tests in the Maven summary did not reach the
database.

To use another test database, set these environment variables:

| Variable                     | Default                                           |
| ---------------------------- | ------------------------------------------------- |
| `INVENTORY_TEST_DB_URL`      | `jdbc:postgresql://localhost:5432/inventory_test` |
| `INVENTORY_TEST_DB_USER`     | `inventory`                                       |
| `INVENTORY_TEST_DB_PASSWORD` | `inventory`                                       |

## Design patterns

### Repository

- **Problem.** Use cases must load and save items, but SQL must not leak into the business
  rules, and the rules must be testable without a database.
- **Pattern.** Repository: the use cases talk to an interface that looks like a collection of
  items. `JdbcItemRepository` implements it with handwritten PostgreSQL. Boxes, documents,
  groups, users and sessions have the same shape.
- **Why it fits.** The data store can be replaced by writing one class and changing the
  composition root; the use cases stay untouched. The tests exploit this: `ItemCommandServiceTest`
  runs the real `ItemCommandService` against an in-memory `ItemRepository`, with no database.
- **Where.** `inventory-api/.../item/application/ItemRepository.java` (interface),
  `inventory-api/.../item/persistence/JdbcItemRepository.java` (implementation),
  `inventory-api/.../item/application/ItemCommandService.java` (user), wired in `InventoryModule`.
  The same pairs exist in `box`, `documents` and `identity`.

### Strategy

- **Problem.** Labels are offered as SVG, PDF and PNG. A `LabelService` with an `if` for each
  format would have to change every time a format is added.
- **Pattern.** Strategy: `LabelRenderer` is the interface, and each format is its own
  implementation. `LabelService` is given the available renderers, keeps them by `format()` and
  hands the work to the one the caller asked for.
- **Why it fits.** The format really is chosen at run time, from the request. A new format is a
  new class plus one line in `ScannerGateway`; `LabelService` does not change. An unknown format
  is refused with the list of the formats that exist.
- **Where.** `scanner-gateway/.../label/LabelRenderer.java`, `SvgLabelRenderer.java`,
  `PdfLabelRenderer.java`, `PngLabelRenderer.java`, `LabelService.java`; the renderers are
  registered in `ScannerGateway.java`. Tested in `LabelRendererTest`.

### Adapter

- **Problem.** The real scanner hardware does not exist yet, but scanning, decoding and the
  record lookup must already work and be tested, and must not care where the bits come from.
- **Pattern.** Adapter: `ScanSource` is the interface the scan endpoint needs ("give me the raw
  bits of the next scan"). `EmulatedScanner` adapts a different interface, the sticker file
  (`StickerStore`), to it. A source that cannot number its scans does not override `at(position)`
  and the default refuses it.
- **Why it fits.** A camera or USB reader has a completely different interface from a text file.
  Wrapping each in a `ScanSource` keeps `ScanController`, `ScanService` and the Data Matrix
  decoder identical for both. The planned hardware scanner will be one more implementation, and
  the controller never names a concrete scanner (an `ArchitectureTest` rule enforces this).
- **Where.** `scanner-gateway/.../scan/ScanSource.java` (interface),
  `scanner-gateway/.../scan/EmulatedScanner.java` (adapter over `StickerStore`),
  `scanner-gateway/.../http/ScanController.java` (user), chosen in `ScannerGateway.java`. Tested
  in `ScanServiceTest`.

## Inventory API (port 8080)

| Method and path                      | Purpose                                   | Success |
| ------------------------------------ | ----------------------------------------- | ------- |
| `POST /api/v1/items`                 | Create an item                            | 201     |
| `GET /api/v1/items`                  | List and search                           | 200     |
| `GET /api/v1/items/{id}`             | Read one item                             | 200     |
| `PUT /api/v1/items/{id}`             | Replace all editable fields               | 200     |
| `PUT /api/v1/items/{id}/placement`   | Move to a box or a location               | 200     |
| `POST /api/v1/items/{id}/archive`    | Archive                                   | 200     |
| `POST /api/v1/items/{id}/restore`    | Undo archiving                            | 200     |
| `DELETE /api/v1/items/{id}`          | Delete for good, archived or not          | 204     |
| `POST /api/v1/boxes`                 | Create a box                              | 201     |
| `GET /api/v1/boxes`                  | List by name and search                   | 200     |
| `GET /api/v1/boxes/{id}`             | Read one box with its item counts         | 200     |
| `PUT /api/v1/boxes/{id}`             | Replace all editable fields               | 200     |
| `PUT /api/v1/boxes/{id}/location`    | Move the box and everything in it         | 200     |
| `DELETE /api/v1/boxes/{id}`          | Delete an **empty** box                   | 204     |
| `GET /api/v1/boxes/{id}/items`       | What is in the box                        | 200     |
| `GET /api/v1/records/{id}`           | Item or box behind a scanned ID           | 200     |
| `GET /api/v1/labels`                 | The IDs of the group that need a label    | 200     |
| `POST /api/v1/labels/refresh`        | Make the sticker file match the database  | 200     |

### Item body

```json
{
  "title": "Oscilloscope",
  "description": "Two channels",
  "category": "Instruments",
  "manufacturer": "Rigol",
  "quantity": 1,
  "notes": null,
  "purchase": { "date": "2026-03-14", "price": 699.90, "supplier": "Shop", "url": "https://shop.example/p/1" },
  "placement": { "boxId": null, "location": "Desk" }
}
```

- Required: `title`, `quantity` (at least 1), `purchase.price` (total for the whole quantity, may be 0).
- `purchase.date` is optional, from 1900-01-01 up to today (the server's local date). The API and
  the database both enforce this.
- `placement` holds a `boxId` **or** a `location`, not both.

### Box body

```json
{ "name": "Cables", "description": "USB and HDMI", "location": "Cellar" }
```

Only `name` is required. Moving takes `{ "location": "Attic" }`. A box that still holds items,
archived ones included, cannot be deleted.

### Archiving and deleting

Archive a thing you no longer have but want on record; it can be restored. Delete a record made by
mistake: it cannot be undone, its sticker is removed and its ID is never used again. Documents
attached to it stay in the document library. To move a printed sticker to another thing, edit
the record instead: the sticker holds only the ID.

### Updating

`PUT` replaces the record: an optional field you leave out is cleared. It must include the
`version` you last read; if someone else saved in between you get 409.

### Lists

Items: `q` (all words must appear), `category`, `manufacturer`, `boxId`, `archive` (`active`
default, `archived`, `all`), `page` (from 0), `size` (1–100, default 20). Without `q`, the most
recently changed items come first. Boxes: `q`, `page`, `size`.

## Scanner gateway (port 8081)

| Method and path                  | Purpose                                                    |
| -------------------------------- | ---------------------------------------------------------- |
| `POST /api/v1/scans`             | Scan the next sticker in the file, or `{"position": n}`    |
| `POST /api/v1/scans/raw`         | Decode bits sent as `text/plain`                           |
| `GET /api/v1/labels/{id}`        | Download a label: `format` = `svg`, `pdf` or `png`         |
| `GET /api/v1/stickers`           | What every sticker in the file reads as                    |
| `PUT /api/v1/stickers/{id}`      | Add a sticker for an ID                                    |
| `DELETE /api/v1/stickers/{id}`   | Remove it                                                  |

Every list and change concerns only the selected group's stickers. The inventory service updates
the file through `/internal/v1/stickers`, which requires the service key.

A scan answers with `status`: `FOUND` (with the record), `UNKNOWN_ID` or `INVENTORY_UNAVAILABLE`. Unreadable data gives 422.

Label options: `moduleMm`, the printed size of one square (0.25–10, default 1.0, so the label
is 16 mm wide), and `caption=false` to leave out the ID text. PNG never has a caption. Print at
100 % ("actual size"). Downloading a label creates no record and adds no sticker.

## Document API (port 8082)

| Method and path                               | Purpose                       | Success |
| --------------------------------------------- | ----------------------------- | ------- |
| `POST /api/v1/documents/files?...`            | Upload a file                 | 201     |
| `POST /api/v1/documents/links`                | Add an `https://` link        | 201     |
| `GET /api/v1/documents`                       | List and search, newest first | 200     |
| `GET /api/v1/documents/{id}`                  | Read the details              | 200     |
| `GET /api/v1/documents/{id}/content`          | Download the file             | 200     |
| `PUT /api/v1/documents/{id}`                  | Change title, type or URL     | 200     |
| `DELETE /api/v1/documents/{id}`               | Delete, with its file         | 204     |
| `PUT /api/v1/documents/{id}/items/{itemId}`   | Attach to an item             | 200     |
| `DELETE /api/v1/documents/{id}/items/{itemId}`| Detach                        | 200     |

Types: `SPECIFICATION`, `MANUAL`, `WARRANTY`, `RECEIPT`, `PHOTO`, `OTHER`. One document can
belong to many items.

**Upload:** the request body is the file itself (not a form). Query parameters: `fileName` and
`type` are required, `title` and `itemId` optional. In PowerShell:

```powershell
curl.exe --data-binary "@manual.pdf" -H "Content-Type: application/pdf" -H "Authorization: Bearer $token" -H "X-Group-Id: $group" "http://localhost:8082/api/v1/documents/files?fileName=manual.pdf&type=MANUAL&itemId=A0000001"
```

**Link:** `{ "url": "https://...", "type": "MANUAL", "title": "User manual", "itemIds": ["A0000001"] }`

**Update:** `{ "version": 0, "type": "MANUAL", "title": "...", "url": "..." }`; `url` only for
links. A file's content never changes: upload the new revision as a new document.

List filters: `itemId`, `type`, `q`, `page`, `size`.

## Errors

All services answer errors as `application/problem+json`, with `field` when one input is at fault:

```json
{ "type": "about:blank", "title": "Bad Request", "status": 400, "detail": "quantity must be at least 1", "field": "quantity" }
```

400 invalid input · 401 not signed in · 403 not allowed for your role · 429 too many attempts ·
404 unknown record or path · 405 wrong method · 409 conflicting change ·
413 body or file too large · 415 wrong content type · 422 refers to something unknown, or
unreadable scan · 503 a needed service is unavailable

See [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) for the structure, decisions and next steps.