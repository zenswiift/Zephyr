# Publishing a Zephyr release

This is the release process for Zephyr, an independent app (`app.zephyr`) based on AETHER. It is
a different app from AETHER, with its own signing key. AETHER's private release key belongs to its
author and is not used here.

## Beta and stable releases

- **Beta** (`v0.1.0-beta.1`): push a tag like that, with notes in `docs/releases/<tag>.md`. The
  `prerelease.yml` workflow builds a release APK signed with the public test key in `debug.keystore`
  and publishes a GitHub **pre-release**. Use it for test builds only: anyone can sign an APK with that key.
- **Stable** (`v1.0.0`): needs Zephyr's own private key, kept outside the repo and backed up (a
  password manager and an offline copy). Every update must be signed with the same key as the installed
  build, or Android refuses to install it over the old one. Create it once with `keytool -genkeypair`
  (RSA 4096, alias `zephyr`), then add the secrets below.

### GitHub Actions signing secrets

The tag-triggered release workflow needs these repository Actions secrets:

- `ZEPHYR_KEYSTORE_BASE64`: base64-encoded contents of the PKCS12 keystore.
- `ZEPHYR_KEYSTORE_PASSWORD`: keystore password.
- `ZEPHYR_KEY_ALIAS`: signing key alias.
- `ZEPHYR_KEY_PASSWORD`: key password.
- `ZEPHYR_CERT_SHA256`: expected signing-certificate SHA-256 fingerprint (hex, colons optional).

Add them under **Settings → Secrets and variables → Actions**. Encode your keystore
locally (for example, `base64 -w 0 path/to/keystore.p12` on Linux). Obtain the fingerprint with
`keytool -list -v -keystore path/to/keystore.p12 -alias zephyr` and copy its SHA-256 value into
`ZEPHYR_CERT_SHA256`. Never paste the keystore, private key, or passwords into chat, issues,
commits, or workflow logs. The workflow writes the keystore only into the runner's temporary
directory, runs unit tests and lint, verifies the APK certificate against `ZEPHYR_CERT_SHA256`,
and publishes only after a version tag is pushed. If a secret is missing or the certificate
differs, it stops without publishing.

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
