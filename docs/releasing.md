# Publishing a Zephyr release

This is the release process for Zephyr. Several signing identifiers below still contain the
upstream AETHER name because they are inherited build configuration; keep them unchanged unless
the application ID, signing key and update path are migrated together.

## The signing key

The existing PKCS12 keystore (RSA 4096, alias `aether`, valid 10,000 days) lives outside the repo,
in `%USERPROFILE%\\.aether-release\\`, with its passwords in `keystore.properties` beside it.
A copy of that file sits in the project root, which git ignores. `app/build.gradle.kts` reads it,
or the legacy `AETHER_KEYSTORE_FILE`, `AETHER_KEYSTORE_PASSWORD`, `AETHER_KEY_ALIAS` and
`AETHER_KEY_PASSWORD` environment variables. Without either source, the release APK is built
unsigned.

**Back the keystore up** (a password manager and an offline copy). Every Zephyr update must be
signed with the same key as the installed Zephyr build. An APK signed with a different key cannot
update that installation. Do not rename the legacy keystore alias, file path or environment
variables as part of a branding-only change.

## Steps

1. Raise `versionName` and `versionCode` as `major * 1,000,000 + minor * 1,000 + patch`.
2. Add the release to `CHANGELOG.md`, and write its notes in `docs/releases/v<versionName>.md`.
3. Run `./gradlew :app:assembleRelease`. Verify the APK with
   `apksigner verify --print-certs` and compare its signing-certificate SHA-256 with the
   previously published Zephyr APK before publishing. Release builds aren't shrunk, so they run
   the same code as the debug build tested on a phone. To try one beside the installed app without
   uninstalling it, add `-Paether.applicationIdSuffix=.rc`; this property name is retained for
   compatibility.
4. Publish a GitHub Release tagged `v<versionName>`, with the APK attached and the notes from step 2
   followed by the APK's size and SHA-256. Name the APK with a `Zephyr` prefix (for example,
   `Zephyr.v1.2.3.apk`). The in-app updater prefers a Zephyr-named APK; if none exists, it accepts
   only a release with exactly one APK. Never commit APKs.

## Website

The `site/` content and Vercel configuration were inherited from the upstream project and still
refer to its original deployment. They are not a Zephyr release-download destination. Do not
advertise that deployment as Zephyr's official website until the site content and Vercel project
have been migrated and verified.
