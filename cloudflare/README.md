# My AI Agent Cloudflare Worker

## API-free Android Local Mode\n\nThe Android app now defaults to `Local Brain (API ছাড়া)`. In this mode chat fallback, personal memory, text-file analysis, user-selected code workspace, local reminders, accessibility commands, and design-document templates run on-device without Gemini/OpenAI/other provider API keys. The Cloudflare Worker is not called by the Android chat path while Local Mode is selected.\n\nThe local brain is deterministic retrieval and rule-based handling, not a hosted or on-device large language model. It does not provide ChatGPT-level open-ended reasoning. Image/PDF understanding still needs a separately installed on-device OCR/vision model; generated images and live web search are not available offline.\n\n## Runtime routes

- `GET /health` — backend and configured-provider health.
- `GET /models` — configured AI provider catalog.
- `GET /agents` — specialist agent names.
- `GET /capabilities` — honest feature availability flags.
- `POST /chat` — chat using Gemini (default) or a selected provider.
- `POST /image` — image generation through OpenAI Images.
- `POST /search` — web search through Brave Search.

## Worker secrets

Add secrets in Cloudflare Dashboard → Workers & Pages → my-ai-agent-api → Settings → Variables and Secrets.

Required for current default chat:
- `GEMINI_API_KEY`

Optional chat providers:
- `OPENAI_API_KEY` (default model: `gpt-4.1-mini`; optional `OPENAI_MODEL`)
- `ANTHROPIC_API_KEY` (default model: `claude-3-7-sonnet-latest`; optional `ANTHROPIC_MODEL`)
- `DEEPSEEK_API_KEY` (default model: `deepseek-chat`; optional `DEEPSEEK_MODEL`)
- `GROQ_API_KEY` (default model: `llama-3.3-70b-versatile`; optional `GROQ_MODEL`)
- `OPENROUTER_API_KEY` (default model: `openai/gpt-4.1-mini`; optional `OPENROUTER_MODEL`)

Optional specialist services:
- `OPENAI_API_KEY` also enables `POST /image` (default image model: `gpt-image-1`; optional `OPENAI_IMAGE_MODEL`).
- `BRAVE_SEARCH_API_KEY` enables `POST /search`.

Do not put provider secrets in the Android app or Git repository. Store them only as Cloudflare Worker secrets.

## API examples

Chat with a selected provider:
```json
{ "message": "Explain this Kotlin error", "provider": "deepseek", "history": [] }
```

Generate an image:
```json
{ "prompt": "A clean futuristic teal and navy personal AI assistant app icon" }
```

Search the web:
```json
{ "query": "Latest Android AccessibilityService documentation" }
```

## Current limitations

- The Android app has basic app launching for supported installed apps. Universal touch/swipe/accessibility control is not implemented.
- Image generation and web search require the optional secrets above.
- Provider APIs incur their own usage charges and rate limits.
- The Worker source changes must be deployed to Cloudflare before the app can use the new routes.
- Voice uses the Android speech recognizer and Text-to-Speech engine; availability and offline behavior depend on the device.\n- Automated Node tests cover Worker intent planning. Android Kotlin compilation is checked by a separate GitHub Actions workflow; no APK is assembled by that workflow.
