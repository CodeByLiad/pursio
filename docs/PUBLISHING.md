# Publishing Pursio

State on 17 December 2026: a signed 0.1.0 APK exists and the store listing files are ready. **Nothing has been submitted to any store.** The repository is private, and both stores below need a public repository, so making it public is the maintainer's decision.

## What is ready

- Signed release APK (`pursio-<version>-<abi>.apk`, one per chip type, SHA-256 in `SHA256SUMS`), built with `./gradlew :app:assembleRelease` and `keystore.properties`.
- Store listing: `fastlane/metadata/android/en-US/` (title, short and full description, changelog, icon, 8 screenshots). F-Droid and IzzyOnDroid read this folder.
- Licence: GPLv3. No Google Play Services, Firebase, analytics or ad SDKs.
- Draft F-Droid recipe: `docs/store/com.jinatra.pursio.yml`.

## Signing key

The release key was generated on the maintainer's computer and lives outside the repository (`keystore.properties` and the `.jks` are git-ignored). **Back both up somewhere safe.** If the key is lost, installed copies can never be updated by a new build signed with a different key. Never commit them.

F-Droid builds from source and signs with its own key unless the build is reproducible and you ask for your key to be used. A user cannot update from the GitHub APK to the F-Droid build or back, because the signatures differ. Say so in the release notes.

## Before the first submission (maintainer)

1. Decide to make the GitHub repository public.
2. Check the name "Pursio" against app stores and trademarks.
3. Add real donation links (the Support screen says they are coming).
4. Tag the release: `git tag v0.1.0 && git push origin v0.1.0`.

## F-Droid

1. Fork `gitlab.com/fdroid/fdroiddata`.
2. Add `metadata/com.jinatra.pursio.yml` from `docs/store/com.jinatra.pursio.yml`.
3. Run `fdroid lint` and `fdroid build com.jinatra.pursio` locally if possible, then open a merge request.
4. Expect review questions. Known points to be ready for:
   - SQLCipher (`net.zetetic:sqlcipher-android`) ships prebuilt native libraries from Maven Central. F-Droid may ask for it to be built from source. This is the likeliest blocker.
   - The app can read SMS and notifications (user opt-in) and calls a user-configured AI service. Describe both in the merge request; neither is on by default.

## IzzyOnDroid

Needs a public repository with a signed APK attached to a GitHub release. Open an inclusion request in the IzzyOnDroid repository (`gitlab.com/IzzyOnDroid/repo`) with the repository link. It uses the signed APK as released, so updates from GitHub and IzzyOnDroid are compatible.

## Other FOSS options

Obtainium (users add the GitHub repository directly) needs nothing from us except public releases with an APK attached.
