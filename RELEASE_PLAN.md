# Canover GitHub Release Plan

**Scope:** release Canover (Flagship / normal) and Canover Flex, with source code on GitHub. The repository starts private. It must remain private until the public-release sanity check below passes and the owner explicitly approves publication.

## Release model

- Keep one source repository for both editions. The existing Android project has `flagship` and `flex` product flavors, so one reviewed source commit can produce both builds.
- Publish distinct GitHub releases and tags for each edition, for example `canover-v1.0.0` and `flex-v1.0.0`. Use prerelease suffixes such as `-beta.1` while applicable.
- Preserve the release application IDs: Canover `com.canover.browser`; Flex `com.canover.flex`.
- Attach APKs to GitHub Releases rather than committing binaries to Git. Include SHA-256 checksums, release notes, license notices, and a link to the exact source tag for each APK. GitHub Releases are tag-based and GitHub provides source archives for the tagged revision. [About GitHub Releases](https://docs.github.com/en/repositories/releasing-projects-on-github/about-releases)
- Start with a private GitHub repository for maintainer review and invited testers. Private is a staging phase, not permission to skip the public audit.

## Phase 0 — Decide the release shape before touching GitHub

Complete these decisions in writing first. This phase creates a shared understanding; it does not create or publish a repository.

### Step 0.1 — Name the source of truth

- Use the Canover Android source checkout as the single source of truth for both editions.
- Keep the normal Canover and Flex code in the same repository because the project builds them as `flagship` and `flex` flavors.
- Keep planning/release notes that are intended for users or contributors in the repository. Keep private credentials, internal audit evidence, and unreleased personal notes outside it.
- Record the exact checkout path, current branch, intended release branch, and candidate commit in a private planning record. Do not assume the checkout's current branch is the release branch.

**Checkpoint:** one maintainer confirms which checkout and commit are authoritative. Stop if there are divergent source copies and no one has selected the canonical one.

### Step 0.2 — Confirm edition identities

Before naming tags or release assets, read the current Gradle flavor configuration and verify these expected release application IDs:

| Edition | Flavor | Expected release application ID |
|---|---|---|
| Canover (normal / Flagship) | `flagship` | `com.canover.browser` |
| Canover Flex | `flex` | `com.canover.flex` |

Also record each edition's display name, version name/code, supported Android versions, ABI outputs, signing identity, and edition-specific feature flags from the build being released. These values can change; recheck them for every release.

**Checkpoint:** no tag, release note, or APK filename is approved until its edition and identity are unambiguous.

### Step 0.3 — Agree on version and tag rules

- Use separate tags and release entries, for example `canover-v1.0.0-beta.1` and `flex-v1.0.0-beta.1`.
- Decide whether Canover and Flex versions advance together or independently. Record the decision; do not infer it from whichever build finishes first.
- Define stable, beta, and release-candidate naming before the first tag.
- Treat a published tag as immutable. If a binary needs replacement, create a corrected version/tag and explain the replacement in release notes; do not silently move a tag to different source.
- Confirm the tag will point to exactly the source commit used to create the attached binary.

### Step 0.4 — Assign reviewers and release roles

Name the people responsible for:

1. Source/history and secret review.
2. License, attribution, and asset-rights review.
3. Build, test, package identity, and signature verification.
4. Release notes and support/security contact details.
5. Final public go/no-go approval.

One person may cover multiple roles, but the final public go/no-go must be an explicit recorded decision. Decide who can administer the private staging repository and who can create/publish releases.

### Step 0.5 — Set the stop rule

Write this rule into the private release checklist: **no unresolved audit findings, no missing evidence, or no explicit owner approval means NO-GO.** A schedule or completed build does not override this rule.

## Phase 1 — Prepare the source repository privately

Do these steps in order. The repository remains private through all of the preparation and rehearsal phases.

### Step 1.1 — Capture the local baseline

- Confirm the selected source checkout and record its current commit hash and branch.
- Review the working-tree state. Decide which changes belong in the release candidate; do not accidentally include unrelated, generated, experimental, or unreviewed work.
- Confirm the planned candidate can be reproduced from a clean checkout. Keep local build outputs and developer-specific configuration out of the candidate.
- Record whether the source depends on local Maven artifacts, unpublished dependencies, local patches, or machine-only configuration. Resolve those dependencies or document a reproducible setup before inviting testers.

**Evidence to keep privately:** candidate commit, branch name, build environment/toolchain versions, and a list of known local-only dependencies. Do not place secret values in this record.

### Step 1.2 — Run a pre-upload secret check

Before any push, perform a first-pass scan of the exact refs and files that will go to the private repository. This is an early safeguard; it does not replace Phase 2's complete public audit.

- Check tracked, staged, untracked, and ignored files, including nested repositories, submodules, and large-file storage objects.
- Look specifically for signing material, tokens, service-account files, local properties, `.env` files, browser data, and machine-specific config.
- Review every finding. If a credential is present in a commit, rotate/revoke it and remove it from the private-push history before proceeding. Do not assume private GitHub storage makes an exposed credential safe.

**Checkpoint:** only intentional source, documentation, and distributable assets remain in the proposed private push.

### Step 1.3 — Prepare project-facing documentation

- Replace the generic upstream Firefox README with a Canover README that states this is an independent Android browser project, describes the two editions, and does not imply Mozilla endorsement.
- Add concise build instructions for both flavors, including required SDK/JDK/toolchain setup, dependencies, test commands, and where outputs are produced.
- Add contributor guidance: accepted contribution scope, coding/test expectations, issue/PR process, and how to avoid adding secrets or generated files.
- Add a security contact and a `SECURITY.md` process for reporting vulnerabilities privately. Do not direct security reports to a public issue.
- Document known limitations and supported-device/ABI expectations from actual checks, not assumptions.
- Confirm internal release names, unreleased product plans, and test-only endpoints are not included in public-facing docs.

### Step 1.4 — Complete the initial license and asset inventory

- Keep the upstream Mozilla license files and source-file notices intact.
- Inventory first-party changes, new files, icons, artwork, fonts, screenshots, bundled web content, and binary dependencies.
- Record the source, license, attribution requirement, and redistribution permission for every nontrivial bundled asset/dependency.
- Identify Canover-authored code's intended license. Do not add a blanket root license that conflicts with per-file notices or third-party terms.
- Confirm release APKs provide a clear path to the source and required notices. [MPL-2.0](https://www.mozilla.org/en-US/MPL/2.0/)

**Checkpoint:** no asset or code with unclear ownership/redistribution terms is included in the candidate.

### Step 1.5 — Create the private staging repository

- Create or select one private GitHub repository for the shared source.
- Verify the owner account/organization, repository name, URL, and intended visibility before the first push.
- Grant only the maintainers and testers who need access. Require multi-factor authentication for maintainer accounts and use the smallest suitable write/admin group.
- Set the correct default branch and establish branch protection/rules for the candidate branch. Require review for source and workflow changes where practical.
- Keep Pages, public packages, public discussions, and other public surfaces disabled during staging unless a deliberate private-only need is configured and verified.
- Turn on available private-repository security features, secret scanning/push protection where offered, and dependency alerts. Record any feature that the account plan does not provide.
- Do not add a signing key, API key, or production credential to repository files or to broad-purpose repository variables.

### Step 1.6 — Push the reviewed candidate privately

- Push only the approved branch and required refs. Do not push developer build outputs, scratch branches, temporary tags, or unrelated local refs.
- Verify in GitHub's UI that the repository is private and that only intended people have access.
- Compare the remote commit hash with the approved local candidate.
- Check the repository file browser and recent commit list for accidental credentials, logs, generated outputs, or unrelated work.
- Record the exact GitHub URL and commit hash in the private release record.

**Stop point:** do not change repository visibility or publish a public release during Phase 1.

## Phase 2 — Mandatory public-release sanity check

**This is a hard gate. Do not make the repository public or publish public release assets until every applicable check is complete, reviewed, and recorded as PASS.** Scan both editions and the entire history that would become public. A clean current checkout alone is insufficient.

Run this phase against the exact repository, refs, workflows, and assets intended for public access. If the candidate changes after the scan, re-run the affected checks; if source history, workflows, or release assets change, repeat the full audit.

### Audit sequence

1. Freeze the candidate: record the commit hash, all branches/tags intended to publish, and the expected GitHub release assets.
2. Make a complete inventory of Git content and GitHub-hosted content (source tree, history, LFS/submodules, Actions, releases, and repo surfaces).
3. Run automated secret and sensitive-data scans over the working tree and the entire public-bound history/refs. Store reports privately and redact secret values from the reports.
4. Manually review every finding and all risk areas below. Automated scanners can miss credentials and can flag harmless test values; every hit needs a documented disposition.
5. Fix findings at the source. Revoke/rotate real credentials, remove prohibited files, rewrite every public-bound reference containing the credential, and delete contaminated artifacts/logs where possible.
6. Re-run scans against the post-cleanup candidate and history. Confirm that the findings are resolved and that the source still builds/tests.
7. Ask a second reviewer to examine the audit record and the final candidate independently.
8. Complete the go/no-go record in Section 2.C. Any FAIL, unresolved finding, missing evidence, or missing owner approval stops the release.

### A. Source tree and Git history

- Inventory tracked, untracked, ignored, and staged files. Inspect the exact files that would be pushed and the source archives GitHub will generate.
- Scan every branch, tag, and commit reachable from the proposed public refs for credentials and sensitive information, including deleted files and old revisions. Review scanner findings manually; do not dismiss an unexplained hit as a false positive.
- Search for API keys, access tokens, OAuth/client secrets, signing passwords, private keys/certificates, keystores (`.jks`, `.keystore`, `.p12`, `.pem`), service-account JSON, cookies, authorization headers, and production credentials in code, configs, scripts, test fixtures, logs, and history.
- Check local-only configuration and environment files, including `local.properties`, `.env*`, `mozconfig*`, signing property files, editor settings, and machine-specific absolute paths. Confirm no secret-bearing values were copied into a tracked example or documentation file.
- Check for personal or confidential information: real names/contact details, private device identifiers, customer/user data, internal hostnames/domains/IPs, private repository URLs, unreleased product plans, support conversations, and screenshots or logs containing account or browsing data.
- Check for temporary/build/runtime artifacts: `objdir*`, Gradle `build/` and caches, APK/AAB files accidentally tracked in source, crash dumps, profiles, browser databases/session stores, backups, test output, debug logs, temporary patches, and abandoned exports. Keep only intentional source assets and documentation.
- Confirm the source does not contain proprietary assets, fonts, or bundled third-party components without redistribution rights. Verify required notices and license files are present and point to the correct versions.
- If any credential is found, revoke or rotate it first, remove it from every public-bound history/ref and artifact, then repeat the complete scan. Deleting it from the latest commit is not enough.
- Decide whether the inherited Git history is appropriate to publish. A private-to-public visibility change exposes repository activity and Actions history/logs too. If the full history or logs are not suitable for public access, prepare a separately reviewed public source history/repository rather than flipping the staging repository. [GitHub visibility changes](https://docs.github.com/en/repositories/managing-your-repositorys-settings-and-features/managing-repository-settings/setting-repository-visibility)

#### Detailed source/history review

- Enumerate all refs that will be published. Include the release branch, tags, long-lived maintenance branches, and any branch that might be pushed by a release workflow. Remove abandoned refs only after confirming they are not needed for release/provenance.
- Inspect the set of files Git would push and files included in source archives. Explicitly inspect symlinks, submodule URLs/commits, LFS pointer/object content, generated code, test fixtures, and bundled third-party archives.
- Scan repository history, not just the working tree. A removed key can remain in older commits, tags, merge commits, or a file renamed elsewhere.
- Review commit messages, author/committer metadata, and branch/tag names for personal information or internal references that should not be published.
- Check for private endpoints, internal service names, private Git remotes, test credentials, local usernames/home paths, device serials, email addresses, telemetry/debug endpoints, and unpublished distribution links.
- Review screenshots, screen recordings, crash logs, bug reproductions, exported databases, and test reports manually. Remove account names, browsing history, notification content, identifiers, and location details that are not intended to be public.
- Confirm no signing assets or secrets are present in old release branches, tags, stashes accidentally exported as commits, or Git LFS objects.
- If history must be rewritten, first preserve a private backup; identify every public-bound ref to rewrite; coordinate with maintainers so no stale ref is pushed later; then repeat the full scan on the exact rewritten refs. Rewriting history does not revoke credentials.

#### Credential response procedure

For each suspected or confirmed credential:

1. Determine what service/account it grants access to and whether it was ever pushed or used.
2. Revoke or rotate it immediately. Do this before spending time on history cleanup.
3. Check service audit logs for unexpected use, if the provider offers them.
4. Remove the value from current files, examples, build logs, artifacts, and every public-bound historical revision/ref.
5. Add an appropriate ignore rule or secret-management change so the same class of file/value cannot be accidentally committed again.
6. Re-run the scanner over all public-bound content and manually verify the exact file/history locations are clean.
7. Record the credential type and response without writing the credential value into the audit record.

**No-go:** any live credential, unexplained high-confidence scanner finding, or credential whose owner/rotation status is unknown.

### B. GitHub-hosted content and configuration

- Review Actions workflows, their permissions, referenced actions/dependencies, run logs, caches, artifacts, and any environment variables. Remove old runs/artifacts that contain sensitive data; confirm no secret is echoed in successful or failed jobs.
- Review repository description, topics, website links, branch names, commit messages, issues, pull requests, discussions, wiki, Pages, packages, and release drafts for internal-only information.
- Enable appropriate secret scanning and push protection where available, plus dependency alerts and least-privilege workflow permissions. Treat these controls as ongoing defenses, not a substitute for the history and artifact audit. [GitHub repository security](https://docs.github.com/en/repositories/creating-and-managing-repositories/about-repositories#security-considerations-for-repository-visibility)
- Confirm no private signing material, signing password, API token, debug APK, or test data is attached to a draft or release.

#### GitHub surface-by-surface review

Review the actual settings and content that will become public; do not assume an empty code tree means an empty public footprint.

- **Actions:** inspect workflow source, permissions, pinned dependencies, environments, secrets usage, triggers for forks/PRs, concurrency/cancellation behavior, log redaction, caches, artifacts, and all historical run logs/artifacts that will remain visible.
- **Releases and tags:** inspect draft and published releases, asset names, APK metadata, source links, checksums, release notes, tag targets, and any uploaded diagnostic file. Delete test uploads containing private data.
- **Repository surfaces:** review description, topics, homepage, default branch, branch/tag names, labels, templates, issue/PR content, discussions, wiki, Pages, packages, and security advisories. Disable or clean any surface that is not ready for public use.
- **Access and rules:** verify who has admin/write/triage/read access; review branch/ruleset exceptions; ensure no unexpected deploy key, GitHub App, bot, or outside collaborator can publish.
- **Automation permissions:** give workflows read-only access by default. Grant write/release permissions only to the specific release workflow when needed. Avoid workflows that print the environment or dump secrets on failure.
- **Artifacts:** inspect filenames and binary contents/metadata for accidental test builds, internal identifiers, debug symbols containing secrets, signing material, or user data. Do not place signing keys in build artifacts or cache entries.
- **Security controls:** enable secret scanning, push protection, and dependency/vulnerability alerts where available. Confirm who receives alerts and how they will respond. These are defense-in-depth controls, not proof that the repository is clean. [GitHub repository security](https://docs.github.com/en/repositories/creating-and-managing-repositories/about-repositories#security-considerations-for-repository-visibility)

### C. Written go/no-go record

Record the date, source commit and refs scanned, tools/methods used, findings and their disposition, license/asset review, Actions/artifact review, and reviewer names. The owner must explicitly approve the final public visibility change after reviewing this record. Any unresolved finding means **NO-GO**.

Use this record format and keep it in a private location until it has been checked for sensitive details:

| Field | Required record |
|---|---|
| Candidate | Commit hash, branch, tags, and edition versions |
| Scope | Files, history/refs, LFS/submodules, GitHub surfaces, and release assets scanned |
| Method | Scanner/tool names and versions, scan settings, manual review areas, date |
| Findings | Finding ID/category, disposition, remediation commit/ref, rescan result; never include secret values |
| Licensing | Code, dependencies, artwork/fonts, notices, and source links reviewed |
| Build | Build result, APK identities, signature verification, checksums, and source commit mapping |
| Review | Reviewer names, completion date, unresolved issues (must be none) |
| Decision | Owner's explicit `GO PUBLIC` or `NO-GO`, decision date, approved repository and refs |

The private audit report may itself contain sensitive paths or scanner context. Do not upload it publicly as-is. If a public summary is useful, create a separate sanitized summary.

### D. Required hard-stop conditions

Stop and keep the repository private if any of these conditions occurs:

- A credential is live, unrotated, or still present anywhere in public-bound history/artifacts.
- A scanner reports a high-confidence finding that no reviewer can explain and disposition.
- The owner or permission/license status of an asset or dependency is unclear.
- Public-bound history, workflow logs, or artifacts contain personal or internal information that cannot be safely removed and rechecked.
- The release binary cannot be tied to a source commit, or its package identity/signature/checksum does not match the release record.
- A critical test/build/device check is incomplete or failed without an approved resolution.
- The independent reviewer or owner go/no-go is missing.

## Phase 3 — Private release rehearsal

Build and test privately before creating public tags or making the repository public.

### Step 3.1 — Freeze a private release candidate

- Select a reviewed commit with no unrelated changes.
- Record the commit hash and create a candidate branch or private annotated candidate tag according to the version policy from Phase 0.
- Confirm the working tree used for the build is clean and the toolchain/dependency state is recorded.
- Run the required tests for the shared code and both edition flavors. Save concise pass/fail summaries, not raw logs containing environment details.
- Respect the project's documented disk-space gate for APK builds; recheck free space immediately before starting. Do not attempt a release build if the gate is unmet.
- The existing Flex release checklist specifies at least **45 GiB free** before APK builds. Verify that threshold against the current build documentation each time; if the documented gate is still 45 GiB and the machine has less, stop before invoking the APK build tasks.

#### Example Gradle task sequence

Run from `mobile/android/fenix` on the frozen candidate. Reconfirm task names and the project's current build instructions before each release because Android variants and toolchains can change. Configure `JAVA_HOME` and the Android SDK locally; never commit `local.properties` or put secrets in the command line.

```bash
# Run the Flex-specific unit/UI test package under each edition's debug variant.
./gradlew :app:testFlagshipDebugUnitTest --tests 'org.mozilla.fenix.flex.*' --console=plain
./gradlew :app:testFlexDebugUnitTest --tests 'org.mozilla.fenix.flex.*' --console=plain

# Run release checks for both editions before building APKs.
./gradlew :app:lintVitalReportFlagshipRelease :app:lintVitalReportFlexRelease --console=plain

# Only after the disk-space gate and release candidate checks pass:
./gradlew :app:assembleFlagshipRelease :app:assembleFlexRelease --console=plain
```

Do not interpret a successful test task as proof that both APKs built, installed, or ran. Record unit/UI tests, compilation, APK build, install, launch, and device behavior as separate evidence. If a task is unavailable or fails, stop and resolve the toolchain/configuration issue; do not silently omit the edition.

#### Device test coverage

Use devices that represent the declared support range and screen sizes. The project has previously planned checks on a MatePad running Android 10, BlueStacks/API 33, and an HONOR phone running Android 14; recheck the current support target and device availability before relying on these. Do not put device serial numbers, account names, or private device identifiers in the public release record.

| Coverage | Canover normal | Canover Flex |
|---|---|---|
| Tablet / large screen | Install, cold start, browser tab/address/navigation, orientation/resize, update path | Install, cold start, create/select workspaces, selected-workspace new tab/address navigation, split/resize/swap/close, relaunch/restore |
| Emulator / second Android version | Install, cold start, core page navigation, package/version check | Install, split pane smoke test, workspace selection, package/version check |
| Phone / narrow screen | Install, responsive normal browsing, rotation, system Back | Install, verify narrow-window pane collapse and workspace access; confirm no data loss |
| Side-by-side install | Confirm normal app ID/data remain independent | Confirm Flex app ID/data remain independent from normal Canover |

For each device run, record model/OS (no serial), build hash, APK hash, test date, exact flow, result, and relevant sanitized logs. Restore any temporary test settings/data after the check.

### Step 3.2 — Build Canover (Flagship) from the frozen candidate

1. Start from the recorded commit and the documented clean build procedure.
2. Build only the intended release variant/ABI outputs.
3. Save the build result and environment versions.
4. Verify the package ID is `com.canover.browser`; verify the display label and version name/code match the release record.
5. Verify the APK signature and record its certificate fingerprint. Keep the keystore and private signing material out of the repository and report.
6. Calculate SHA-256 for every APK and match it against the asset manifest.
7. Install on the representative supported devices; cold-launch; exercise browser start, new tab, page navigation, app update/install path, and normal browsing essentials.
8. Confirm no Flex-only workspace UI/identity has leaked into the normal edition, and confirm app data/package identity is the intended Canover one.

**Checkpoint:** Flagship build, identity, signature, checksum, and smoke tests all pass before proceeding to Flex.

### Step 3.3 — Build Canover Flex from the same frozen candidate

1. Use the same source commit and documented toolchain as the Flagship build.
2. Build the intended Flex release variant/ABI outputs.
3. Verify the package ID is `com.canover.flex`; verify display label and version name/code match the Flex release record.
4. Verify signature and record the certificate fingerprint; never include key material in evidence.
5. Calculate SHA-256 for every APK and confirm asset-manifest entries.
6. Install and launch Flex on representative tablet and emulator/device configurations. Exercise workspace creation/selection, new tabs in the selected workspace, split panes, rotation/resize if supported, and relaunch/restore.
7. Check app-lock/private-mode behavior and backup/privacy boundaries that are part of the intended release scope.
8. Confirm normal Canover and Flex can be installed side by side and that their IDs/data remain independent.

**Checkpoint:** Flex build, identity, signature, checksum, and smoke tests all pass before a rehearsal release is drafted.

### Step 3.4 — Preserve source-to-binary provenance

- Record the exact commit hash used for each APK. If both binaries came from the same commit, say so; if not, explain and obtain approval for the split.
- Record APK filename, edition, version, ABI, package ID, version code, SHA-256, and signing certificate fingerprint in an asset manifest.
- Record required source archive/tag URL and license-notice location for each binary.
- Produce a dependency/license inventory or SBOM using the project's available task/tool. Review it for unexpected/private dependencies and include the appropriate public form with the release.
- Confirm private build logs and SBOM reports contain no tokens, local paths, or secret environment values before attaching any summary.

#### Release asset naming and contents

Use names that make edition, version, ABI, and build type obvious. Confirm the actual ABI string from the APK; do not rename an APK to imply an ABI it does not contain.

| Asset | Example pattern | Required check |
|---|---|---|
| Canover APK | `Canover-<version>-<abi>-release.apk` | Flagship package ID, release signature, recorded hash |
| Flex APK | `Canover-Flex-<version>-<abi>-release.apk` | Flex package ID, release signature, recorded hash |
| Checksums | `SHA256SUMS.txt` | Contains an entry for every attached binary; independently recomputed |
| Dependency/license inventory | `THIRD_PARTY_NOTICES` or approved SBOM format | Sanitized, complete for the binary, contains no local path/secret |
| Release notes | GitHub release description | Edition-specific, links to exact tag/source and license notices |

Do not attach debug APKs, unsigned APKs, intermediate `.aab`/mapping files, signing files, keystores, test logs, crash dumps, or raw scanner reports. Attach another artifact only when it has a documented user need, license review, and privacy/security review.

### Step 3.5 — Create private release drafts and test them

- Create separate private draft releases and tags for Canover and Flex. Do not make either a public release yet.
- Attach only the signed release APKs, checksum file, sanitized dependency/license inventory, and edition-specific release notes.
- In the notes, include exact version, supported Android/ABI details, install/update guidance, known limitations, source tag/commit, license notices, and security contact.
- Ask invited testers to verify the draft page, asset labels, download, checksum, installation, launch, and edition identity. Avoid asking them to publish screenshots/logs that reveal personal data.
- Collect issues privately, fix release blockers, then create a new candidate commit/build/tag as needed. Never replace a tested APK under a tag without repeating the verification.

### Step 3.6 — Rehearsal exit review

Review all evidence from both edition builds and tester checks. Proceed only if both release packets are complete, no blocker remains, and Phase 2's audit still applies to the exact candidate. A source change, workflow change, new artifact, or tag change invalidates the affected evidence and requires rerunning the relevant steps.

## Phase 4 — Public launch

This is the only phase that changes visibility or makes binary downloads public. It requires a final fresh audit and explicit owner approval.

### Step 4.1 — Public preflight (same day as launch)

- Recheck current visibility and access list; ensure the repository is still private before the final review.
- Confirm the approved public-bound branches/tags exactly match the audit record. Check that no new commits, workflows, refs, or release assets were added after the audit.
- Re-scan the exact public-bound source/history and all release assets. Re-review Actions runs/logs/artifacts that will be visible.
- Verify the release pages contain only approved assets and sanitized notes. Compare APK hashes with the signed-off asset manifest.
- Confirm README, license/notice files, build docs, security contact, and source links are present and public-ready.
- Confirm the private go/no-go record has no secret values. Keep internal detailed reports private; prepare only a sanitized public report if desired.

**Checkpoint:** reviewer signs the audit record for the exact commit, refs, workflows, and files about to be made public. Any change after sign-off returns the candidate to the appropriate audit step.

### Step 4.2 — Obtain and record final approval

- Present the owner with the audit result, remaining known issues, source commit, both APK hashes/signatures, device-test summary, and exact visibility/release actions planned.
- Record an explicit `GO PUBLIC` decision for the named repository, refs, and two edition releases.
- If approval is absent, ambiguous, or applies to a different candidate, stop. Do not infer approval from prior private testing or from the original request to make a plan.

### Step 4.3 — Publish source, then binaries

1. Change visibility only for the approved repository/source history. If the staging history is not approved for public access, leave it private and publish the audited public source repository instead.
2. Verify the repository is publicly viewable and that no unintended branch, tag, issue, workflow artifact, or private content became visible.
3. Verify README, license, build instructions, source archive links, and security-reporting instructions render correctly.
4. Publish the Canover release with its tag and approved APK/checksum/notes.
5. Verify that release, tag target, APK hash, signature, and source link.
6. Publish the Flex release with its tag and approved APK/checksum/notes.
7. Verify that release, tag target, APK hash, signature, and source link.
8. Confirm both editions are clearly named and users can identify the correct package before downloading.

### Step 4.4 — Public post-launch verification

- Open the public repository and both release pages in a signed-out/private browser session.
- Download each asset from the public release page; compare SHA-256 against the release record.
- Download each GitHub-generated source archive. Confirm the tag/commit is the intended source and that required license files are present.
- Verify the public source instructions describe a reproducible build path and do not depend on unshared local files or private repositories.
- Install each downloaded APK on the smoke-test device(s), verify package identity and launch, and confirm there is no accidental cross-edition installation confusion.
- Recheck issue/security contact links and confirm security reports can be submitted privately.
- Record URLs, date, result, and any unexpected public content. If a secret or sensitive artifact is discovered, use the incident procedure in Phase 5 immediately.

## Phase 5 — Ongoing releases and incident response

### For each subsequent release

1. Start a new release record; identify edition(s), version(s), candidate commit, and intended tag(s).
2. Review changes since the prior release, including dependencies, permissions, telemetry/privacy behavior, bundled assets, and security-sensitive code.
3. Run tests and release builds for each edition being published. Do not assume a shared source change affects both flavors identically.
4. Recheck package ID, version, ABI, signature, and checksum for every APK.
5. Scan new commits, generated artifacts, and release notes for secrets/sensitive data; ensure protected branches and workflow permissions remain correct.
6. Attach source links to the exact edition tag and preserve required license notices.
7. Publish only after the change-specific checks and final release approval are recorded.
8. After publication, download and verify every public asset and archive as in Step 4.4.

### If a credential or sensitive file is exposed

1. Revoke/rotate the credential immediately and assess its scope and use. Do not wait for history cleanup.
2. Restrict or remove affected public releases/artifacts and repository access while containing the incident, as appropriate.
3. Review service logs for misuse and determine whether users, maintainers, or third parties may be affected.
4. Remove the secret from every relevant branch/tag/history/artifact. Coordinate rewritten history and require maintainers to discard stale clones/refs before they push again.
5. Re-run full scans and independently verify the cleanup. History rewriting cannot retract copies, forks, caches, screenshots, or downloads already made.
6. Publish a clear, sanitized security notice if users are affected. Do not disclose the credential or unnecessary personal details.
7. Record the incident and prevention change privately; return to public release only after a new owner go/no-go.

- Keep public issue reporting and security contact information current. Publish security fixes with a matching source tag and notes for affected versions.

## First-release checklist

### Before private upload

- [ ] Canonical source checkout and candidate commit selected
- [ ] Edition IDs, version strategy, tag syntax, roles, and stop rule recorded
- [ ] Pre-upload scan covers the exact refs/files to push
- [ ] No credentials or sensitive local config are in the proposed private push
- [ ] License, attribution, and asset inventory started
- [ ] Private repository owner, name, visibility, and access list verified

### Private repository readiness

- [ ] Repository is private and access is limited to intended maintainers/testers
- [ ] Branch protection, review rules, and available security features configured
- [ ] Canover-specific README, build instructions, contribution notes, and SECURITY.md ready
- [ ] No signing key, API key, or production credential stored in Git
- [ ] Remote commit hash matches approved local candidate
- [ ] Private staging repository browser/file list reviewed

### Public sanity audit

- [ ] Exact public-bound branches, tags, commit, submodules, and LFS objects recorded
- [ ] Tracked/untracked/ignored files inventoried
- [ ] Whole-history credential scan completed and independently reviewed
- [ ] Sensitive personal/internal information review completed
- [ ] Temporary/build/runtime artifact review completed
- [ ] Actions workflows, all relevant logs/artifacts/caches, and permissions reviewed
- [ ] Releases, tags, issues, PRs, discussions, wiki, Pages, packages, and metadata reviewed
- [ ] Licensing, attribution, trademark wording, and asset redistribution review passed
- [ ] All findings remediated, credentials rotated where needed, and full scans rerun
- [ ] Inherited history decision recorded; selected public history passed review
- [ ] No unresolved findings or missing evidence
- [ ] Second reviewer completed review and dated the result

### Per-edition release readiness

- [ ] Flagship tests/build/lint completed and evidence recorded
- [ ] Flex tests/build/lint completed and evidence recorded
- [ ] Canover package ID/version/display/ABI verified
- [ ] Flex package ID/version/display/ABI verified
- [ ] Both APK signatures verified and certificate fingerprints recorded
- [ ] SHA-256 checksums calculated and independently checked
- [ ] APK-to-source commit/tag mapping recorded
- [ ] License notices and dependency/SBOM summary prepared
- [ ] Device checks completed for both editions
- [ ] Side-by-side install and data isolation checked
- [ ] Private draft releases and invited tester review completed
- [ ] Release notes and asset names distinguish Canover from Flex clearly

### Public launch gate and verification

- [ ] Same-day scan covers the exact final source, refs, workflow logs, and assets
- [ ] APK hashes match the signed-off asset manifest
- [ ] Written owner `GO PUBLIC` approval names the repository, refs, and both releases
- [ ] Public visibility changed only after approval
- [ ] Public source archive for each edition tag downloads and contains required notices
- [ ] Public Canover and Flex release pages/assets download successfully
- [ ] Downloaded APK checksums match; both install and launch
- [ ] Public README/build/security instructions and contact links work
- [ ] Post-publication verification is recorded; unexpected exposure triggers incident response

## Release record template

Copy this template for each candidate. Keep the detailed record private until it has been sanitized.

```text
Release cycle:
Candidate commit:
Candidate branch:
Canover version / tag / package ID:
Flex version / tag / package ID:
Target repository and visibility:
Reviewer(s):

Source and history audit: PASS / FAIL / NOT RUN
  Refs scanned:
  Secret scan method/version:
  Manual sensitive-data review:
  Findings and sanitized disposition IDs:
  LFS/submodules/artifacts reviewed:

GitHub content audit: PASS / FAIL / NOT RUN
  Actions workflows/logs/artifacts reviewed:
  Repository surfaces reviewed:
  Access/rules/security controls reviewed:

Licensing and assets: PASS / FAIL / NOT RUN
  Source notices and third-party license inventory:
  Artwork/font/brand redistribution review:

Canover build and verification: PASS / FAIL / NOT RUN
  APK filenames / ABI / package / version:
  SHA-256:
  Signature fingerprint:
  Tests and device checks:

Flex build and verification: PASS / FAIL / NOT RUN
  APK filenames / ABI / package / version:
  SHA-256:
  Signature fingerprint:
  Tests and device checks:

Open findings: NONE / list sanitized finding IDs
Second reviewer and date:
Owner decision: NO-GO / GO PUBLIC
Approved repository, refs, and assets:
Decision date:
Post-public verification date and results:
```
