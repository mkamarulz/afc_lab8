# PY Tap Phone

A native Android (Kotlin + Jetpack Compose + Material 3) **teaching demo** illustrating how an NFC smartphone can act as either a **Card** (`HostApduService`) or a **Gate** (`IsoDep` reader mode) on the MRT Putrajaya Line.

> **Disclaimer:** Mock data only. This app is **not** a real payment card, stores no real financial data, uses no official transit logos, and uses a **demo fare, not official**.

---

## Station Dataset (`app/src/main/assets/stations.json`)

Contains **exactly 36 operating stations** in order from `PY01 Kwasa Damansara` to `PY41 Putrajaya Sentral`.

The code gaps are intentional — **PY02, PY25, PY26, PY30, and PY35** are excluded. Distance/fare calculations use **list position** (`0..35`), not numeric station code subtraction. For example, `PY01` (index `0`) → `PY03` (index `1`) counts as **1 station travelled**.

---

## APDU Protocol Specification

Private test AID: **`F0010203040506`** (7 bytes, declared in `res/xml/apduservice.xml`).

### 1. `SELECT AID` (Gate → Card)
| Field | Value | Description |
|-------|-------|-------------|
| CLA | `0x00` | ISO 7816-4 standard class |
| INS | `0xA4` | SELECT |
| P1 | `0x04` | Select by DF name (AID) |
| P2 | `0x00` | First or only occurrence |
| Lc | `0x07` | Length of AID |
| Data | `F0 01 02 03 04 05 06` | Private test AID |
| Le | `0x00` | Optional expected response length (Card accepts with or without `Le`) |

**Card Response (Success):**
```
<4-byte random mock token> 90 00
```
Example: `A3 F1 9C 02 90 00`

The Card generates a random 4-byte token (`SecureRandom`) and keeps it for the session so Entry → Exit taps refer to the same mock card. Use **New Token** on the Card screen to rotate to a fresh random token (which starts at `RM20.00` on the Gate).

### 2. `SET_GATE_RESULT` (Gate → Card)
| Field | Value | Description |
|-------|-------|-------------|
| CLA | `0x80` | Proprietary demo class |
| INS | `0x10` | SET_GATE_RESULT |
| P1 | `0x00` / `0x01` | Mode: `0x00` = Entry, `0x01` = Exit |
| P2 | `0x00` / `0x01` | Gate status: `0x00` = CLOSED, `0x01` = OPEN |
| Lc | `10 + codeLen` | Payload byte length (14 bytes for a 4-char code like `PY23`) |

**Payload Layout (big-endian):**
| Offset | Size | Field |
|--------|------|-------|
| `0` | 1 byte | `stationIndex` (`0..35`) |
| `1..4` | 4 bytes | `fareCents` (int32 big-endian, e.g. `135` = `RM1.35`) |
| `5..8` | 4 bytes | `balanceCents` (int32 big-endian, e.g. `1865` = `RM18.65`) |
| `9` | 1 byte | `reasonCode` (`0x00` ENTRY_OK, `0x01` EXIT_OK, `0x10` DOUBLE_ENTRY, `0x11` EXIT_WITHOUT_ENTRY, `0x12` INSUFFICIENT_ENTRY_BALANCE, `0x13` INSUFFICIENT_EXIT_BALANCE, `0xFF` ERROR) |
| `10..N` | UTF-8 | `stationCode` (e.g. `PY23`) |

**Card Response (Success):** `90 00`

### 3. Status Words (SW1 SW2)
| Status | Meaning |
|--------|---------|
| `9000` | OK / success |
| `6700` | Wrong length (truncated APDU or malformed `Lc`) |
| `6A80` | Incorrect parameters in command data (invalid `P1`/`P2`) |
| `6A82` | File / AID not found (wrong AID on `SELECT`) |
| `6D00` | Instruction not supported (unknown `INS`) |
| `6E00` | Class not supported (unknown `CLA`) |

---

## Gate Rules & Demo Fare (`demo fare, not official`)

Stored locally on the Gate phone using **Room** (`card_accounts` and `gate_tap_events` tables):

- **New token balance:** `RM20.00` (`2000` sen)
- **Entry requirement:** Balance must be at least **`RM5.00`** (`500` sen)
- **Exit fare:** `RM1.20` base + `RM0.15` × `abs(exitIndex - entryIndex)`, capped at **`RM6.00`** (`600` sen)
- **Rejections:**
  - **Double Entry** → `CLOSED` (already inside)
  - **Exit without Entry** → `CLOSED` (no active journey)
  - **Insufficient Balance** → `CLOSED` (entry `< RM5.00`, or exit `< calculated fare`)
- **Repeat Read Guard:** Ignores repeat reads of the same token within **3 seconds**

---

## Testing Steps on Two NFC Phones

1. **Install the app** on two Android phones with NFC (and HCE support for the Card phone).
2. **Enable NFC** on both phones (the app shows a warning banner + **Open NFC settings** button if NFC is off or HCE is unsupported).
3. Assign roles:
   - **Phone A:** Open the **Card** tab. Confirm it displays `HCE ready to tap` and a 4-byte random mock token.
   - **Phone B:** Open the **Gate** tab. Confirm it displays `IsoDep reader armed` (`FLAG_READER_SKIP_NDEF_CHECK`).
4. **Test valid Entry:** On Gate (Phone B), pick `PY01 Kwasa Damansara` and select **Entry Gate**. Hold the backs of both phones steady together.
   - Expected: Both phones show **OPEN**, Entry, `RM0.00`, balance `RM20.00`.
5. **Test 3-second repeat read guard:** Tap again immediately within 3 seconds.
   - Expected: Gate ignores the tap and displays `Ignored repeat read (3s guard)`.
6. **Test Double Entry:** Wait >3 seconds and tap again while still on **Entry Gate**.
   - Expected: Both phones show **CLOSED** (`Double entry rejected`).
7. **Test valid Exit across a code gap:** Switch Gate to **Exit Gate**, pick `PY03 Kampung Selamat`, wait >3 seconds, and tap.
   - Expected: **OPEN**, 1 stop travelled, demo fare **`RM1.35`**, new balance **`RM18.65`**.
8. **Test Exit without Entry:** Wait >3 seconds and tap again on **Exit Gate**.
   - Expected: **CLOSED** (`Exit without entry rejected`).
9. **Test Insufficient Balance (`< RM5.00`):** On Gate's Room Ledger row for the Card's token, tap **Test RM3.50**, switch Gate to **Entry Gate**, and tap.
   - Expected: **CLOSED** (`Insufficient balance`, min RM5.00).
10. **Test mid-exchange removal:** Pull phones apart quickly during a tap.
    - Expected: Card/Gate displays the mid-exchange link-loss warning and logs the event in **APDU Log**.
11. **Inspect frames:** Open the **APDU Log** tab on either phone to inspect `SELECT AID` / `SET_GATE_RESULT` hex bytes and status words.

---

## Running Unit Tests

```bash
./gradlew :app:testDebugUnitTest
```

Tests cover:
- `ApduProtocolTest`: `SELECT` with/without `Le`, unknown AID/INS/CLA, truncated APDUs, `SET_GATE_RESULT` round-trip
- `FareCalculatorTest`: Base fare, code gaps (`PY01`→`PY03`, `PY24`→`PY27`), RM6.00 cap, reverse direction, RM formatting
- `GateRuleEngineTest`: RM20.00 start, RM5.00 entry min, double entry, exit without entry, insufficient exit balance, 3s repeat read guard
- `StationDataTest`: Exact 36 entries, unique codes, exact order, forbidden gap codes absent, search filtering

---

## Release APK & GitHub Actions CI/CD

### Prebuilt APK
- `release/py-tap-phone-v1.0-debug.apk` — ready-to-install debug APK for testing on two NFC phones
- `release/SHA256SUMS.txt` — SHA-256 checksum for verifying the APK

### Workflows (`.github/workflows/`)
- **`android-ci.yml`** (CI): Runs on pushes and pull requests to `main`/`master` (and manual trigger). Sets up JDK 21, generates a temporary `debug.keystore` if missing, runs `:app:testDebugUnitTest`, builds `:app:assembleDebug`, stages the APK and checksum in `release/`, and uploads them as workflow artifacts.
- **`android-release.yml`** (CD): Runs on version tags (`v*`) or manual trigger. Runs unit tests, builds the debug APK, optionally builds a signed release APK if repository secrets are set, generates `SHA256SUMS.txt`, and publishes a **GitHub Release** with attached APK(s).

### Optional Signed Release Secrets
Add these under **Settings → Secrets and variables → Actions** to enable signed release APKs in CD:
- `KEYSTORE_BASE64` — Base64-encoded upload keystore (`.jks`, alias `upload`)
- `STORE_PASSWORD` — Keystore password
- `KEY_PASSWORD` — Key password

If those secrets are omitted, CD still publishes the release cleanly with the debug APK.
