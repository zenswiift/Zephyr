# Publishing a Zephyr release

This is the release process for Zephyr. Several signing identifiers below still contain the
upstream AETHER name because they are inherited build configuration; keep them unchanged unless
the application ID, signing key and update path are migrated together.

## The signing key

The existing PKCS12 keystore (RSA 4096, alias `aether`, valid 10,000 days) lives outside the repo,
in `%USERPROFILE%\.aether-release\`, with its passwords in `keystore.properties` beside it.
A copy of that file sits in the project root, which git ignores. `app/build.gradle.kts` reads it,
or the legacy `AETHER_KEYSTORE_FILE`, `AETHER_KEYSTORE_PASSWORD`, `AETHER_KEY_ALIAS` and
`AETHER_KEY_PASSWORD` environment variables. Without either source, the release APK is built
unsigned.

**Back the keystore up** (a password manager and an offline copy). Every Zephyr update must be
signed with the same key as the installed Zephyr build. An APK signed with a different key cannot
update that installation. Do not rename the legacy keystore alias, file path or environment
variables as part of a branding-only change.

### GitHub Actions signing secrets

The tag-triggered release workflow needs these repository Actions secrets:

- `ZEPHYR_KEYSTORE_BASE64`: base64-encoded contents of the existing PKCS12 keystore.
- `ZEPHYR_KEYSTORE_PASSWORD`: keystore password.
- `ZEPHYR_KEY_ALIAS`: signing key alias.
- `ZEPHYR_KEY_PASSWORD`: key password.
- `ZEPHYR_CERT_SHA256`: expected signing-certificate SHA-256 fingerprint (hex, colons optional).

Add them under **Settings → Secrets and variables → Actions**. Encode the existing keystore
locally (for example, `base64 -w 0 path/to/keystore.p12` on Linux). Obtain the fingerprint with
`keytool -list -v -keystore path/to/keystore.p12 -alias aether` and copy its SHA-256 value into
`ZEPHYR_CERT_SHA256`. Never paste the keystore, private key, or passwords into chat, issues,
commits, or workflow logs. The workflow writes the keystore only into the runner's temporary
directory, runs unit tests and lint, verifies the APK certificate against `ZEPHYR_CERT_SHA256`,
and publishes only after a version tag is pushed. If a secret is missing or the certificate
differs, it stops without publishing.
private key, or passwords into chat, issues, commits, or workflow logs. The workflow writes the
keystore only into the runner's temporary directory, verifies the resulting APK signature, and
publishes only after a version tag is pushed. If a secret is missing, it stops before building.

## Steps

1. Raise `versionName` and `versionCode` as `major * 1,000,000 + minor * 1,000 + patch`.
2. Add the release to `CHANGELOG.md`, and write its notes in `docs/releases/v<versionName>.md`.
3. Run `./gradlew :app:assembleRelease`. Verify the APK with
   `apksigner verify --print-certs` and compare its signing-certificate SHA-256 with the
   previously published Zephyr APK before publishing. Release builds aren't shrunk, so they run
   the same code as the debug build tested on a phone. To try one beside the installed app without
   uninstalling it, add `-Paether.applicationIdSuffix=.rc`; this property name is retained for
   compatibility.
4. Confirm device QA in [device-qa.md](device-qa.md), then push a Git tag `v<versionName>`.
   The release workflow requires matching notes at `docs/releases/v<versionName>.md`, builds and
   verifies the signed APK, computes SHA-256, and creates a GitHub Release with the APK and checksum.
   The in-app updater prefers a Zephyr-named APK; if none exists, it accepts only a release with
   exactly one APK. Never commit APKs.

## Website

The `site/` content and Vercel configuration were inherited from the upstream project and still
refer to its original deployment. They are not a Zephyr release-download destination. Do not
advertise that deployment as Zephyr's official website until the site content and Vercel project
have been migrated and verified.
