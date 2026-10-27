# Art-route history and current authorization

## User-authorized replacement route — 2026-10-26 21:25 UTC

The user explicitly reported switching the dedicated Codex art tab from 6.1 sol to **6 sol** and authorized continuing with that model. Live pane inspection confirmed `GPT-6-Sol medium` in the same dedicated tab. This supersedes the previous 6.1-only model requirement; it does **not** authorize any further model/provider/account substitution.

Art work has been asked to resume on this route. Actual generated-image production, asset processing and real-client visual review remain unverified at this checkpoint. A selected model/UI label is not generation or visual acceptance. The historical failed route below remains preserved.

## Historical blocked 6.1-sol request

Observed 2026-10-26 20:57:40 UTC, Herdr session bettercontent, asset tab w1:tV / pane w1:p1P, named agent spicy-art.

Required model: `gpt-6.1-sol` (user's 6.1sol in Codex). The local models cache advertises this slug; that did not prove request entitlement.

First launch `codex --model gpt-6.1-sol --no-alt-screen` failed before a request because the shared server's feature settings were incompatible. No shared server was restarted. A dedicated launch used:

```
codex --model gpt-6.1-sol --no-daemon --no-alt-screen -C /home/dev/mod_source/better-spicy-farmers
```

That session displayed the selected model and accepted the explicitly scoped art prompt. The first actual model request failed:

```
HTTP 400 invalid_request_error / model_not_found
The 'gpt-6.1-sol' model is not supported when using Codex with a ChatGPT account.
```

No generated image was produced. No other model/provider/account or programmatic-art substitute was selected. No credentials were copied and no account/purchase/configuration change was made. At that checkpoint, code/behavioral work could continue, but generated assets and real visual acceptance were BLOCKED until the route worked or the user explicitly changed the requirement. The user subsequently authorized 6 sol, as recorded above.

Do not infer image-generation capability or visual acceptance from cached model metadata, authored models, missing-texture rendering, or source tests.
