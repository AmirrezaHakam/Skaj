# Contributing to Skaj

## Start with the problem

Use a bug report for reproducible failures or a feature request for a proposed change. For vulnerabilities, follow the [security policy](SECURITY.md).

1. Follow the [setup guide](README.md#setup) and reproduce the behavior with demo data.
2. Create a branch for one change. For non-trivial work, copy the [spec template](SPECS/000-template.md) to the next numbered file in `SPECS/`. Define the goal, permitted files and acceptance tests.
3. For changes touching more than three files, share the file list, plan and verification steps for approval before editing. Get explicit approval for protected paths listed in [AGENTS.md](AGENTS.md).
4. Cover the expected behavior, invalid inputs and offline or failure cases. Keep existing tests and assertions intact.

## Verify the change

Run the [Gradle checks](README.md#verification) from the repository root. For UI changes, check Persian right-to-left layout on a phone and a wide screen in both themes. Use fictional staff and schedules for screenshots.

Review the staged diff with `git diff --cached --check` and `git diff --cached`. Remove unrelated formatting, generated output and sensitive data.

## Open a pull request

Link the issue or spec, explain the user-visible result and list the commands you ran. Identify any checks you could not run. For changes to stored data, describe upgrade behavior and recovery after a failed write.
