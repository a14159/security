# Code Review: Remaining Issues

This report documents the remaining potential bugs, performance issues, simplifications, and testing gaps identified in `invoker-security.

---

## 1. Potential Bugs

### High Severity

#### 1.1 Embedded `'='`, invalid lengths, unpadded input handling, and non-zero pad bits in `AbstractBase32.decode`
- **Location:** `src/main/java/is/fm/util/AbstractBase32.java` (lines 88–115)
- **Details:**
  - Counts only *trailing* `'='` for `paddingCount`, then `break`s on the *first* `'='` encountered.
  - Example: `decode("MY=INVALID!!!")` computes `paddingCount = 0`, allocates `byte[8]`, decodes `'f'`, stops at `'='`, ignores `"INVALID!!!"`, and returns `['f', 0, 0, 0, 0, 0, 0, 0]`. `decode("=MY=====")` returns `[0]`.
  - Invalid Base32 unpadded lengths (`unpaddedLen % 8` in `{1, 3, 6}`, e.g. `decode("A")`) silently return truncated bytes instead of throwing `IllegalArgumentException`.
  - Invalid padding counts (e.g. `"MY="` or `"MY======="`) and non-zero trailing pad bits (e.g. `"MZ======"`, violating RFC 4648 §3.5) are silently accepted.
  - Cross-encoder inconsistency: on `omitPadding().decode(padded)`, `Base32` and `Base32Hex` silently strip trailing `'='`, whereas `Base64.decode` throws `IllegalArgumentException`.
- **Recommendation:** Validate unpadded length (`% 8` must be in `{0, 2, 4, 5, 7}`), validate padding structure (when padded, total length must be a multiple of 8 and `'='` may only appear as trailing padding; standardize whether `!padding` rejects or strips `'='` consistently with `Base64`), and reject non-zero leftover bits.

#### 1.2 Unsafe / invalid URL characters not escaped in `EscaperURLPath`
- **Location:** `src/main/java/is/fm/util/EscaperURLPath.java` (lines 8–18)
- **Details:** `SPECIAL_CHARS = " %$&+,/:;=?@<>#%"` uses a denylist (with `'%'` listed twice) that misses:
  - Control characters `0x00`–`0x1F` and `0x7F` (`\r`, `\n`, `\t`, `\0`, etc.), which can create invalid URIs or allow CRLF injection.
  - Illegal URI ASCII characters: `"`, `\`, `[`, `]`, `{`, `}`, `|`, `^`, `` ` `` — e.g. JSON/array values like `["BTCUSDT"]` pass through unescaped and fail `URI.create(...)`.
- **Recommendation:** Switch from a denylist to an allowlist (RFC 3986 `unreserved`: `A-Z`, `a-z`, `0-9`, `-`, `.`, `_`, `~`, or RFC 3986 `pchar` if matching Guava's `urlPathSegmentEscaper`). Verify downstream exchange signature expectations before changing characters like `! ' ( ) *`.

#### 1.3 Lone surrogates produce invalid UTF-8 in `EscaperURLPath.escape`
- **Location:** `src/main/java/is/fm/util/EscaperURLPath.java` (lines 64–71)
- **Details:** An unpaired high or low surrogate (`0xD800`–`0xDFFF`) falls into `else { appendUtf8(resultStr, ch); }`, emitting an ill-formed 3-byte UTF-8 sequence (`%ED%A0%80`..`%ED%BF%BF`, forbidden by RFC 3629).
- **Recommendation:** Detect `Character.isSurrogate(ch)` in the `else` branch and either throw `IllegalArgumentException` or encode U+FFFD (`%EF%BF%BD`).

#### 1.4 Broken `@Immutable` contract in `ApiKey` and `ApiKey.Builder`
- **Location:** `src/main/java/io/contek/invoker/security/ApiKey.java` (lines 9–20, 55–73)
- **Details:**
  - `ApiKey` wraps `properties` with `Collections.unmodifiableMap(properties)` without copying.
  - Mutating a map passed to `setProperties(...)`, or calling `addProperty(...)` after `build()`, mutates already-built `ApiKey` instances across threads.
  - Passing an unmodifiable map (e.g. `Map.of(...)`) to `setProperties(...)` followed by `addProperty(...)` throws `UnsupportedOperationException`.
  - Passing `null` to `setProperties(null)` causes an NPE inside `Collections.unmodifiableMap`.
- **Recommendation:** Defensively copy in `ApiKey`'s constructor (`Map.copyOf(properties)`) and in `Builder.setProperties` (`this.properties = new HashMap<>(Objects.requireNonNull(properties))`).

### Medium / Subtle

#### 1.5 Missing null checks in `BaseCredentialFactory`
- **Location:** `src/main/java/io/contek/invoker/security/BaseCredentialFactory.java` (lines 13–16)
- **Details:** Unlike `SimpleCredentialFactory.Builder`, the `protected` constructor does not validate `algorithm != null` or `encoding != null`. A `null` `encoding` will only fail lazily when `SimpleCredential.sign(...)` is called.
- **Recommendation:** Add `Objects.requireNonNull` checks for both `algorithm` and `encoding`.

#### 1.6 Potential integer overflow in buffer sizing
- **Locations:**
  - `src/main/java/is/fm/util/EscaperURLPath.java` (line 60): `3 * inputLength / 2` overflows for `inputLength > Integer.MAX_VALUE / 3` and gives capacity `1` when `inputLength == 1` (forcing immediate reallocation on `%XX`).
  - `src/main/java/is/fm/util/AbstractBase32.java` (lines 63–67): `(fullGroups + 1) * 8` and `fullGroups * 8 + (rem * 8 + 4) / 5` overflow `int` for `bytes.length > (Integer.MAX_VALUE / 8) * 5`.
- **Recommendation:** Use overflow-safe sizing (e.g. `inputLength + (inputLength >> 1) + 2` for `EscaperURLPath`; compute output length in `long` with bounds check for `AbstractBase32`).

---

## 2. Performance Issues

#### 2.1 Lock contention in `SimpleCredential.sign`
- **Location:** `src/main/java/io/contek/invoker/security/SimpleCredential.java` (lines 47–54)
- **Details:** `synchronized (mac)` serializes all threads signing requests with the same `SimpleCredential`.
- **Trade-off:** For low-concurrency or virtual-thread workloads (JDK 24+ JEP 491 avoids pinning, whereas `ThreadLocal` bloats memory per virtual thread), `synchronized (mac)` is reasonable. Under high platform-thread contention, a `ThreadLocal<Mac>` lazily initialized via `mac.clone()` avoids contention without recomputing the HMAC key schedule.

---

## 3. Potential Simplifications & API Hygiene

#### 3.1 Re-evaluate `BaseCredentialFactory` and add missing `@Override` annotation
- **Location:** `src/main/java/io/contek/invoker/security/BaseCredentialFactory.java`
- **Details:** `BaseCredentialFactory` is `abstract` with no abstract methods, a `final create(ApiKey)` method, and no getters; subclasses can only hardcode `super(algorithm, encoding)`. Unless downstream exchange connectors subclass it directly, it can be merged into `SimpleCredentialFactory`.
- Add missing `@Override` annotation on `BaseCredentialFactory.create`.

#### 3.2 Annotation, POM, and packaging hygiene
- `src/main/java/io/contek/invoker/security/ICredential.java` is annotated `@Immutable` while `SimpleCredential` is `@ThreadSafe`; align the concurrency contract.
- Add `@ThreadSafe` / `@Immutable` annotations to `Encoder` and `Escaper` (since `SimpleCredential` depends on `Encoder` being thread-safe).
- `pom.xml` (lines 12–14): `<maven.compiler.source>` and `<maven.compiler.target>` are redundant when `<maven.compiler.release>25</maven.compiler.release>` is set.
- Both `invoker-security` and `commons` define classes under `is.fm.util` (split package — only relevant if JPMS modules are adopted later).

#### 3.3 `base64Url()` defaults to padded output, contrary to the common JWT/JWS convention
- **Location:** `src/main/java/is/fm/util/BaseEncoding.java` (line 10)
- **Details:** `BASE64_URL = new Base64(true, true)` keeps `'='` padding. RFC 4648 §5 makes padding optional for base64url, but the conventions that dominate in practice (JWS/JWT per RFC 7515, JWE, PKCE, most token formats) use unpadded base64url. Callers must remember `.omitPadding()`; forgetting it emits `'='` into URLs/query strings, which then needs percent-encoding, and some servers reject padded base64url. The current choice is undocumented and untested.
- **Recommendation:** Make the default deliberate: either switch to `new Base64(true, false)` (a behavioral change for existing callers — call it out in the changelog) or document that `omitPadding()` is required for JWT-style tokens. Pin the chosen behavior with a test (see §4).
