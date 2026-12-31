# Consuming the Hub SDK (`hub-sdk`)

An extension needs one dependency at compile time:

```kotlin
compileOnly("com.github.NotBlack777.Icy-Companion-App:hub-sdk:v1.6.0")
```

`compileOnly` is required: the classes already exist inside Hub's process and plugins resolve them
from Hub's class loader at runtime. Packaging them into the plugin creates duplicate classes.

The same applies to the Kotlin runtime: Hub already ships it, and `kotlin.*` resolves through Hub's
class loader. A plugin does not need it packaged, and this repository's two sample extensions
exclude it from their runtime classpath — that alone takes a debug APK from ~900 KB to ~30 KB. If
your plugin is built from the templates here, you get the exclusion for free; with your own build
script add:

```kotlin
configurations.matching { it.name.endsWith("RuntimeClasspath") }.configureEach {
    exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib")
}
```

The coordinate is `com.github.<owner>:<repo>:<tag>` with the module after the repository name
(`hub-sdk`). The last segment is the **git tag as written**, `v1.0.0` in this repository. JitPack
also tolerates `1.0.0` for a `v1.0.0` tag, but matching the tag exactly is the value that always
resolves.

## The blocker: the repository is private

JitPack fetches the repository anonymously from GitHub. For a private repository it gets a 401 and
the build fails, so `https://jitpack.io/com/github/NotBlack777/Icy-Companion-App/hub-sdk/v1.0.0/`
does not resolve for anybody. Only the two options below fix that; neither can be done from code.

## Option A (recommended): make the repository public

1. On the phone, in the GitHub mobile site: open the repository → **Settings** → scroll to
   **Danger Zone** → **Change repository visibility** → **Change to public** → type the repository
   name to confirm.
2. Open `https://jitpack.io/#NotBlack777/Icy-Companion-App` and press **Get it** on the latest
   release (or wait for the first extension build to trigger it).
3. Confirm the module resolves: open
   `https://jitpack.io/com/github/NotBlack777/Icy-Companion-App/hub-sdk/v1.0.0/` — a `200` with a
   file listing means the SDK is consumable.

After that the template and every extension build against the SDK with no token. This is the only
option that keeps "copy the template, push a tag" working, which is the whole point of the
extension flow. It also makes the SDK's `javadoc`/sources jar downloadable by anyone.

I have not flipped the visibility setting, and this repository cannot do it: it is a GitHub
account-level setting that only you can change.

## Option B: keep the repository private and publish to GitHub Packages

GitHub Packages can serve a private Maven repository to anyone who has a token with `read:packages`
on this repository. Every extension author then needs their own token, so this only makes sense for
you and people you explicitly invite.

1. Add the publishing repository to `hub-sdk/build.gradle.kts`:

   ```kotlin
   publishing {
       repositories {
           maven {
               name = "GitHubPackages"
               url = uri("https://maven.pkg.github.com/notblack777/Icy-Companion-App")
               credentials {
                   username = System.getenv("GITHUB_ACTOR")
                   password = System.getenv("GITHUB_TOKEN")
               }
           }
       }
   }
   ```

2. Add a workflow step (or run it locally) with a token that has `write:packages`:

   ```bash
   ./gradlew :hub-sdk:publishAllPublicationsToGitHubPackagesRepository
   ```

3. In the extension project, point Gradle at the repository and authenticate:

   ```kotlin
   // settings.gradle.kts
   dependencyResolutionManagement {
       repositories {
           google()
           mavenCentral()
           maven {
               url = uri("https://maven.pkg.github.com/notblack777/Icy-Companion-App")
               credentials {
                   username = System.getenv("GITHUB_ACTOR")
                   password = System.getenv("GITHUB_TOKEN") // read:packages
               }
           }
       }
   }

   // gradle.properties (never commit a token)
   // gpr.user / gpr.key come from the environment in CI
   ```

4. Point the plugin at the published coordinate. GitHub Packages serves the same
   `groupId:artifactId:version` the module publishes, so `template-extension/gradle.properties`
   becomes:

   ```properties
   hubSdk=dev.hub.sdk:hub-sdk:1.0.0
   ```

   The JitPack coordinate (`com.github.…`) does not resolve for these artifacts; every extension
   using Option B needs this line plus the credentials above.

This works, but it moves the "just copy the template" step behind a token for every author, and
`compileOnly` dependencies are not transitive for consumers unless the same coordinates are
declared by hand. Prefer Option A.

## Option C: keep it private and use JitPack's authorized access

JitPack can build a private repository if you authorize it, and the artifacts then stay private:
only people with access to the Git repository can download them.

1. Open `https://jitpack.io/private` on the phone and press **Authorize** (this grants the JitPack
   GitHub App access; an organization may have to approve it). Each person who needs the artifact
   gets their own token the same way.
2. Put the token in `$HOME/.gradle/gradle.properties` — never in the project:

   ```properties
   authToken=AUTHENTICATION_TOKEN
   ```

3. Use the token as the *username* in the extension's repositories:

   ```kotlin
   // settings.gradle.kts
   maven {
       url = uri("https://jitpack.io")
       credentials { username = providers.gradleProperty("authToken").get() }
   }
   ```

With that, the ordinary JitPack coordinate resolves for authorized people. A `401` means no token
was supplied, `403` means the token cannot see the repository.

### Sharing the SDK publicly while the source stays private

JitPack can also publish the built artifacts publicly for a private repository, without exposing
the source. Use that if you want `com.github.NotBlack777.Icy-Companion-App:hub-sdk:v1.0.0` to work
for extension authors who have no GitHub access and no token: enable the sharing option for the
artifact on JitPack, keep the repository private, and authors consume it exactly like Option A —
no credentials in their build. Until that is enabled, a private repository means every consumer
needs the Option C token.

## Build configuration on JitPack

`jitpack.yml` at the repository root pins the toolchain JitPack uses: JDK 21, the
`android-37.0` platform and `build-tools;36.0.0` (AGP 8.13 targets `compileSdk 37`), and the
`install:` command that publishes only `hub-sdk`:

```bash
./gradlew :hub-sdk:publishToMavenLocal -x lint -x test
```

JitPack builds a tag the first time somebody requests it, so the very first CI run of a new
extension can fail while JitPack is still compiling. Re-run it. `jitpack.yml` is read from the
tagged commit: after changing it, push a **new** tag, because JitPack keys builds by tag.

## Troubleshooting

| Symptom | Cause |
| --- | --- |
| `401` from `jitpack.io/...` | Repository is private and JitPack is not authorized (Option A or B). |
| `Could not find com.github.…:hub-sdk:v1.0.0` | Tag missing on GitHub, tag name differs from the coordinate, or JitPack's first build is still running. |
| `Unsupported class file major version` / AGP/SDK errors | `jitpack.yml` missing or not on the tagged commit; retag after adding it. |
| `Duplicate class dev.hub.sdk.…` in a plugin | The SDK was declared with `implementation` instead of `compileOnly`. |


## Author kit (SDK 1.1.0)

- **SDK version:** 1.1.0, API level 1. `HubSdk.VERSION` is compared with a plugin's
  `minHubVersion`, so a plugin that needs `ctx.theme` can set `"minHubVersion": "1.1.0"`.
  Extensions built against API level 1 keep loading unchanged.
- **Start from the template:** `template-extension/` is a GitHub template. Tap **Use this
  template** on its repository page (the README has the link).
- **Check before tagging:** `template-extension/scripts/check-extension.py` repeats Hub's
  manifest rules and verifies `extension.sig` when you pass the APK and signature. Copy it into
  your extension's `scripts/` folder.
- **One SDK source:** the root `hub-sdk/` is the source of truth. The eight Store extensions
  carry a local copy under `extensions/<name>/hub-sdk/`. Run
  `python3 scripts/sync_extension_sdk.py` after changing SDK files and commit the copies.
  A local copy is why those extensions build without JitPack.
- **Shared release pipeline:** extension repositories call
  `NotBlack777/Icy-Companion-App/.github/workflows/extension-release.yml@v1.6.0` with
  `extension: <folder>` and `hub_ref: v1.6.0`. See `docs/RELEASING.md`.
