# CLAUDE.md

Project-specific instructions for Claude Code when working in this repository.

## PR descriptions: "Test Plan" vs "Quality Checks"

These are two distinct sections. Do not conflate them, and do not label the
second one "Test Plan":

- **Test Plan** — a human-facing section describing how a person would
  manually exercise the new/changed behavior on a deployed instance of the
  app: what page/URL to go to, what to click, what input to enter, and what
  result to expect. Written for a human reviewer who wants to try the change
  themselves, with no knowledge of the implementation. Numbered steps or a
  checklist, not a description of automated tests.

- **Quality Checks** — the list of automated steps taken to ensure
  correctness: new/updated unit and integration tests, coverage percentages
  (Jacoco), mutation testing scores (Pitest/Stryker), lint/format checks,
  `mvn verify` results, etc. This is developer-facing QA record-keeping. Use
  this exact heading — not "Test Plan" — for this content.

Every PR description should include a **Test Plan** section with real manual
testing steps whenever the change has any user-visible or clickable surface.
The **Quality Checks** section is additive, not a substitute for it.

## Issues and pull requests in chat: always clickable links

In chat sessions, every reference to an issue or a pull request must be a
clickable Markdown link to it, always: in summaries, lists, tables and
questions alike. In a chat window, unlike on GitHub, a bare `#407` is not a
link, so do not write one.

- Issue: `[#403](https://github.com/ucsb-cs156/proj-happycows/issues/403)`
- Pull request: `[#407](https://github.com/ucsb-cs156/proj-happycows/pull/407)`
- Ranges: link both ends, as in `[#388](…/issues/388)–[#404](…/issues/404)`,
  with the full URLs.
- Another repository (for example a student team's repo): name the
  repository in the link text, as in
  `[f26-15 #53](https://github.com/ucsb-cs156-f26/proj-happycows-f26-15/pull/53)`.

Use `/issues/N` for an issue and `/pull/N` for a pull request; check which
one a number is (for example with `gh issue view N` or `gh pr view N`) if
unsure.

This rule is for chat. In text posted on GitHub (issue bodies, PR
descriptions, comments), GitHub already turns `#407` into a link, so a bare
number is fine there.
