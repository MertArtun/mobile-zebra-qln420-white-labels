# GitHub push → Ollama → Linear

This workflow analyzes commits locally with Ollama, matches their individual work items to existing FMN issues, and creates assigned Done issues for additional completed work. A commit can contain BOTH existing-task work and new work; a matching issue never suppresses analysis of the rest of the commit.

## Current rollout

Rollout covers all 24 FmnaShip repositories present on 2026-09-08. Each repository has a dedicated runner on Ibrahim's computer registered with only the `linear-ollama` label. The backend pilot created FMN-14 from commit c984465 and verified its author and Done state. Workflows are installed on each repository's default branch. Newly created repositories require the same setup.

## Required setup

- A Windows GitHub self-hosted runner on the computer running Ollama, labeled only `linear-ollama` (register with `--no-default-labels` so deployment jobs cannot land here), with Node.js 20+ and local model `qwen3.5:35b` at `http://127.0.0.1:11434`.
- Repository secret `LINEAR_API_KEY`, limited to FMN team with Read and Create issues permissions. This secret has been configured for the pilot repository. No OpenAI API key is used.
- Optional repository variable `OLLAMA_MODEL` to select another installed local model.
- Authors first resolve through Linear's `User.gitHubUserId`, compared with the actual GitHub commit author's stable ID. Existing personal GitHub connections in Linear therefore work without duplicating them in every repository. The users query reads this field on each run.
- Optional `LINEAR_AUTHOR_MAP` JSON remains a fallback for accounts without a Linear connection, for example `[{"login":"verified-github-user","linearId":"linear-user-uuid"}]`. The legacy unlinked raw author name `ibrahim` still resolves to the unique active Linear name `ibrahim malgir`. The verified secondary GitHub account `ibrahimmalgir` also resolves to that user (whose personal Linear connection is `FmnaShip`, checked 2026-09-14). Explicit fallback entries take precedence over the secondary alias.
- Unknown, inactive or ambiguous identities fail visibly. Attribution never uses the person who pushed or committed someone else's work, or an unverified similar name.

GitHub runner registration requires repository administrator permission. The deployment runner is on another environment; the dedicated runner runs under Ibrahim's Windows login and starts automatically at sign-in. This is a user startup task, not a Windows service. The computer and Ollama must be running, and the Windows user must be logged in. Do not expose Ollama to the internet.

## Validation and enabling

1. Register the correctly labeled runner from the repository's runner settings using an administrator account. Run it as a Windows service or automatic startup task.
2. Place `sync.mjs` and tests under `.github/linear-sync/`; place workflow at `.github/workflows/linear-sync.yml` on the default branch after tests pass.
3. Use Run workflow with explicit before/after SHA and `dry_run=true`; the after SHA must be reachable from the default branch. Check classifications against the actual diff.
4. Repeat that range with `dry_run=false` to create verified assigned Done issues. Check actual issue URL, author, status and source evidence.
5. FmnaShip is a user account, so repository-level runners are registered separately. The local fleet supervisor starts them automatically at Windows sign-in.

## Behavior and limits

- No daily schedule. Push starts GitHub Actions automatically; queueing/model inference adds delay, not a fixed 18:00 run. Only default-branch work can become Done.
- GitHub does not start push workflows for `[skip ci]` and similar skip directives. Manual Run workflow with the omitted range is available. Jobs also do not retroactively process pre-installation pushes unless explicitly dispatched.
- Up to 100 pending runs queue per repo (`queue: max`); GitHub cancels runs beyond that platform limit. Canceled/failed runs need replay.
- Local plans persist at `%USERPROFILE%\.fmna-linear-sync` (override with `LINEAR_SYNC_DATA`), before any Linear write. Reruns reuse the same plan, source/evidence-based IDs and previously created Linear items. Preserve this directory. A successful mutation with a lost response is recovered from Linear on retry.
- Incomplete patches, uncertain completion or missing identities produce a failed run with a readable summary rather than invented Done tasks. Unrelated items successfully created before a later error remain and are deduplicated on replay.
- AI classification is not proof of deployment or test success. A confidence threshold is a conservative heuristic, not a guarantee. Output descriptions explicitly distinguish classification from verified execution.
- Existing tasks are matched and reported; this version does not rewrite or close existing tasks. Native Linear issue links/status automation remains separate. Extra work becomes new tasks.
- Semantic matching considers existing FMN tasks across repos. A Windows mutex serializes complete imports across the local fleet, so each import sees earlier creations and Ollama processes one import at a time. Waiting longer than 35 minutes fails visibly and requires replay. Source-ID dedup remains scoped per repo; semantic matching is model-based and cannot guarantee perfect deduplication.
- Merge commits, bots, empty commits, and the sync's own installation changes are skipped. Changes made only during merge conflict resolution require review.
- Diff/context is sent only to local Ollama; the workflow does not run code from the analyzed patch. No GitHub comments are posted.

## Tests

`node --test .github/linear-sync/*.test.mjs`

Regression cases cover a linked-task-plus-extra-work commit, fabricated evidence, unknown issue IDs, uncertain work, wrong attribution, repeat imports, dry runs and API errors.

## Evidence catalog update (2026-09-08)

The model selects IDs from actual changed diff lines; the importer copies the original path and quotation. Unknown IDs are rejected and exact diff validation still applies. Up to two corrections are allowed. Existing cached plans, author mappings, status rules, and deduplication remain unchanged. Regression checks: `node --test .github/linear-sync/*.test.mjs`.

## Bounded analysis (2026-09-14)

When the combined input exceeds 120,000 characters, `chunked.mjs` separates extraction from matching:

1. Read every patch in bounded file/line fragments; never cut a code line or silently discard patch text. Dense evidence catalogs trigger smaller fragments automatically.
2. Analyze fragments sequentially on local Ollama, then consolidate implementation/tests belonging to the same task. Every draft must be included exactly once. Consolidation cannot upgrade uncertain/in-progress status or confidence; original evidence is validated against the complete commit.
3. Compare the consolidated work against every existing issue, in batches below 100,000 characters. Descriptions are preserved, including completed/archived tasks and tasks in other repos. A match on a later page is retained. Conflicting or uncertain coverage stays review-required.
4. Return and cache the final validated plan only after all stages succeed, then use the existing deduplicated write/dry-run path. A failed matching page never returns a partial plan for creation.

The limits are per request, not a limit on the total workspace task history. Indivisible oversized lines/individual issue descriptions, excessive consolidated evidence, more than 30 distinct tasks, or unresolvable fragment context still require review; limits are not bypassed by truncation. Large analyses take more model calls and remain subject to the workflow's existing 45-minute timeout. Logs identify the current fragment/matching page.

Tests cover lossless same-file splitting, adaptive splitting for dense catalogs, late-page matches plus extra work, interrupted matching, invalid/ambiguous matches, conservative consolidation, Linear account IDs and the verified secondary account. Existing cached plans remain compatible; failed runs must be replayed after deploying this code.
