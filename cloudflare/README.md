# My AI Agent Cloudflare Worker

## Runtime routes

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
- Voice wake-word service and Android runtime behavior still require real-device testing.
