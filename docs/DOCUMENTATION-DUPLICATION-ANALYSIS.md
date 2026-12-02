# Phase 4 — Documentation Duplication Analysis

## Baseline and method

- Audit baseline: commit `c4a558969b03caac80410a3bfc0dcb354a52a3ad`.
- The baseline contains **70 tracked Markdown files under `docs/`**. The
  complete path list and per-document state are in
  [DOCUMENTATION-INVENTORY.md](DOCUMENTATION-INVENTORY.md).
- The baseline includes five Phase 3 working papers:
  [inventory](DOCUMENTATION-INVENTORY.md),
  [consistency](DOCUMENTATION-CONSISTENCY.md),
  [ownership](DOCUMENTATION-OWNERSHIP.md),
  [gap analysis](DOCUMENTATION-GAP-ANALYSIS.md), and
  [restructure plan](DOCUMENTATION-RESTRUCTURE-PLAN.md).
- Reproduce the baseline path set with:

  ```bash
  git ls-tree -r --name-only c4a558969b03caac80410a3bfc0dcb354a52a3ad -- docs \
    | grep -E '\.md$'
  ```

The following standard-library command reproduces the lexical screen. It
removes fenced code and inline-link destinations, normalizes Markdown
punctuation and case, then compares whole-page hashes and exact normalized
paragraphs of at least 180 characters:

```bash
python3 - <<'PY'
import hashlib
import re
import subprocess
from collections import defaultdict

BASELINE = "c4a558969b03caac80410a3bfc0dcb354a52a3ad"
paths = subprocess.check_output(
    ["git", "ls-tree", "-r", "--name-only", BASELINE, "--", "docs"],
    text=True,
).splitlines()
paths = [path for path in paths if path.endswith(".md")]

def normalize(text):
    text = re.sub(r"```.*?```|~~~.*?~~~", " ", text, flags=re.S)
    text = re.sub(r"\]\([^)]*\)", "]", text)
    text = re.sub(r"[#>*`_~|]", " ", text).lower()
    return re.sub(r"[^a-z0-9]+", " ", text).strip()

whole_pages = defaultdict(list)
paragraph_owners = defaultdict(set)
for path in paths:
    text = subprocess.check_output(
        ["git", "show", f"{BASELINE}:{path}"], text=True
    )
    normalized = normalize(text)
    if normalized:
        whole_pages[hashlib.sha256(normalized.encode()).hexdigest()].append(path)
    for paragraph in re.split(r"\n\s*\n", text):
        normalized_paragraph = normalize(paragraph)
        if len(normalized_paragraph) >= 180:
            paragraph_owners[normalized_paragraph].add(path)

exact = [group for group in whole_pages.values() if len(group) > 1]
repeated = [owners for owners in paragraph_owners.values() if len(owners) > 1]
print(f"Markdown files scanned: {len(paths)}")
print(f"Normalized whole-document duplicate groups: {len(exact)}")
print(
    "Repeated normalized paragraphs (>=180 chars, >1 document): "
    f"{len(repeated)}"
)
PY
```

Recorded output:

```text
Markdown files scanned: 70
Normalized whole-document duplicate groups: 0
Repeated normalized paragraphs (>=180 chars, >1 document): 0
```

This is a lexical screen, not a maintained parser, CI check, or semantic
similarity score. It does not decide whether two procedures have the same
intent. Candidate overlaps were classified manually against the
[inventory](DOCUMENTATION-INVENTORY.md) and
[ownership map](DOCUMENTATION-OWNERSHIP.md); the detailed decisions follow.

## Findings

### DPA-001 — External-user module setup is repeated in two tutorials

- **Documents:** [tutorial/identity-management.md](tutorial/identity-management.md)
  (“Check the module settings” and “Check which routes remain”);
  [tutorial/runtime-module-selection.md](tutorial/runtime-module-selection.md)
  (“External IdP with JAVARA user administration” and “Restart and check routes”).
- **Type:** Partial duplication; the shared setup is intentional, but the
  snippets can drift.
- **Evidence:** Both tutorials set `auth-api: false`,
  `resource-server: true`, and `identity-management: true`, and describe the
  built-in login route returning `404` and user reads requiring an accepted
  token. The runtime-module tutorial additionally sets
  `rate-limiting: false`; the identity-management tutorial does not state that
  setting. The runtime modules guide says authentication rate limiting is
  inactive when `auth-api` is off. Source conditions on
  [`AuthRateLimitInterceptor`](../src/main/java/com/elsyah/tech/javara/middleware/interceptor/AuthRateLimitInterceptor.java)
  and [`AuthRateLimiter`](../src/main/java/com/elsyah/tech/javara/middleware/ratelimit/AuthRateLimiter.java)
  require both `rate-limiting=true` and `auth-api=true`. Thus the explicit
  `false` is optional in this profile, not a requirement; no behavior
  discrepancy was found. The identity-management tutorial links to the
  external IdP tutorial for provider setup.
- **Canonical owner currently recorded:** [guide/runtime-modules.md](guide/runtime-modules.md)
  owns module compatibility; [guide/external-idp-integration.md](guide/external-idp-integration.md)
  owns provider configuration and behavior. The tutorials own their respective
  workflows, per [DOCUMENTATION-OWNERSHIP.md](DOCUMENTATION-OWNERSHIP.md).
- **Impact/severity:** **P3** — the current difference is an optional,
  explicit setting and does not change auth rate limiting while `auth-api` is
  off. Future profile changes could still create confusing drift.
- **Recommendation:** Keep both workflows for now. Do not require the two
  tutorials to set `rate-limiting` identically solely for this profile. If
  consolidation is approved, make the runtime-module tutorial the shared
  profile reference and have the focused identity-management tutorial link to
  it while retaining its route/permission checks. Do not infer that either
  tutorial was executed in this audit.
- **Confidence:** 10/10 that `rate-limiting: false` is optional for the
  built-in auth limiter when `auth-api` is off; 9/10 for the future drift risk.

### DPA-002 — User tenancy guidance and security model explain adjacent concepts

- **Documents:** [guide/tenancy-and-roles.md](guide/tenancy-and-roles.md),
  especially “Organization mode and roles”; and
  [security/assessment/tenant-model.md](security/assessment/tenant-model.md),
  especially “Decision and runtime status” and “Tenant selection and
  authorization”.
- **Type:** Conceptual overlap and intentional reference, not an exact or
  competing explanation.
- **Evidence:** Both explain `SINGLE`/`SHARED`, the default mode, tenant
  context, and why `X-Tenant-Key` selects a tenant but does not grant
  authorization. The user guide explains operational behavior; the assessment
  record ties the model to security evidence and explicitly limits isolation
  claims.
- **Canonical owner currently recorded:** The guide owns user-facing tenancy
  behavior and roles; the assessment document owns the security model and
  assurance boundary. This split is explicit in
  [DOCUMENTATION-OWNERSHIP.md](DOCUMENTATION-OWNERSHIP.md).
- **Impact/severity:** **P3** — intentional repetition supports different
  readers; its main risk is future wording drift.
- **Recommendation:** Preserve both roles. Future changes should update the
  behavior owner and cross-check the assessment summary, without making either
  page claim the other's purpose.
- **Confidence:** 9/10. The cited scope and ownership split are explicit.

### DPA-003 — ASVS status rollups are repeated across assessment pages

- **Documents:** [security/assessment/README.md](security/assessment/README.md),
  [security/assessment/scope.md](security/assessment/scope.md),
  [security/asvs-matrix.md](security/asvs-matrix.md), and
  [security/assessment/authentication-session-review.md](security/assessment/authentication-session-review.md).
- **Type:** Partial duplication; intentional status summaries, with a related
  discrepancy recorded as [CON-001](DOCUMENTATION-CONTRADICTION-ANALYSIS.md).
- **Evidence:** The pages repeat the same rollup, `4 Fail`, `17 Pending`, and
  `324 Not assessed`. The scope says the ASVS matrix is authoritative
  per requirement, while the README and review serve as navigation and
  chapter-level context.
- **Canonical owner currently recorded:** The matrix owns per-requirement
  disposition; the other pages are summaries or scope/history records.
- **Impact/severity:** **P2** — duplicated security status is easy to leave
  inconsistent and may confuse an assessor.
- **Recommendation:** Retain short status summaries for their audiences, but
  derive them from the matrix and reconcile them together when the assessor
  approves a disposition change. See [CON-001](DOCUMENTATION-CONTRADICTION-ANALYSIS.md).
- **Confidence:** 10/10. The same rollup is present on all four cited pages.

### DPA-004 — Feature identifiers recur across Phase 3 crosswalks

- **Documents:** [FEATURE-CATALOG.md](FEATURE-CATALOG.md),
  [DOCUMENTATION-INVENTORY.md](DOCUMENTATION-INVENTORY.md),
  [DOCUMENTATION-GAP-ANALYSIS.md](DOCUMENTATION-GAP-ANALYSIS.md), and
  [DOCUMENTATION-OWNERSHIP.md](DOCUMENTATION-OWNERSHIP.md).
- **Type:** Intentional reference / repeated identifiers, not duplicated
  feature narratives.
- **Evidence:** The same 31 feature IDs recur so readers can connect source
  mappings to document inventory, gaps, and canonical subtopic owners. The
  tables answer different questions; the overlap is mainly IDs and links.
- **Canonical owner currently recorded:** The Feature Catalog owns feature
  IDs and source/test mappings; the inventory owns document state, the gap
  analysis owns missing documentation, and the ownership map owns topic
  assignments.
- **Impact/severity:** **P3** — maintaining several crosswalks creates a
  possibility of link or ID drift, but no conflicting IDs were found in this
  baseline review.
- **Recommendation:** Keep these distinct responsibilities. Use the catalog
  as the ID authority and update the other maps only for their own purpose;
  do not merge them solely because they share IDs.
- **Confidence:** 9/10. These scopes are stated in the documents and the
  ownership map.

## Classification summary

| Class | Result at baseline |
|---|---|
| Exact duplication | No normalized whole-page duplicate found. |
| Partial duplication | Tutorial configuration and repeated assessment rollups; DPA-001 and DPA-003. |
| Conceptual duplication | Tenancy guide and security model; DPA-002, with distinct owners. |
| Intentional reference | Assessment summaries, feature-ID crosswalks, indexes, and guide/tutorial pairs where the content has a different reader task; DPA-003 and DPA-004. |

This analysis makes no recommendation to delete, merge, move, or rewrite a
document. Any action remains approval-gated.
