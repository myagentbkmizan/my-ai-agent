# Muntasir (মুনতাসীর)

Bengali-first Android personal AI assistant with a Cloudflare Worker backend.

## Core connection
- Worker: `my-ai-agent-api`
- URL: `https://my-ai-agent-api.asifkhanmubin70.workers.dev`
- Default chat provider: Google Gemini
- Required Worker secret for real AI chat: `GEMINI_API_KEY`
- App startup checks `GET /health` and displays whether Gemini is configured.
- Provider selection is saved; Local Brain is an explicit offline fallback, not the default.

## Worker routes
- `GET /health` — separate readiness flags for Gemini, image generation, and web search.
- `GET /models`, `GET /agents`, `GET /capabilities`
- `POST /chat` — Gemini or another configured provider.
- `POST /image` — OpenAI image generation.
- `POST /search` — Brave search, summarized by Gemini when configured.

## Required/optional Cloudflare secrets
Add secrets in Cloudflare Dashboard → Workers & Pages → `my-ai-agent-api` → Settings → Variables and Secrets.
- `GEMINI_API_KEY` — required for real AI chat, image/PDF understanding, and AI search summaries.
- `BRAVE_SEARCH_API_KEY` — required for live web search.
- `OPENAI_API_KEY` — required for image generation.
- Optional chat providers: `DEEPSEEK_API_KEY`, `GROQ_API_KEY`, `OPENROUTER_API_KEY`, `ANTHROPIC_API_KEY`.

Never put provider keys in Android source code or GitHub.

## Deploy the Worker
The Worker uses multiple source modules (`src/index.js`, `src/brain.js`, and `src/providers.js`). Deploy the complete `cloudflare/` project using Wrangler from that directory, or deploy all modules through Cloudflare's multi-file editor. Deploying only `index.js` without its imported modules will fail.
```sh
cd cloudflare
npx wrangler login
npx wrangler deploy
```
After deployment, test `/health`. The response should report `geminiConfigured: true`, `imageConfigured: true`, and `searchConfigured: true` only when the respective secrets exist.

## Android file uploads
- Select up to 30 files, with a combined local selection limit of 100 MB.
- Images are resized and JPEG-compressed before model upload.
- A single AI request currently sends at most 7 MB of compressed image/PDF content; text files are extracted and added to the prompt.
- Local Brain supports rule-based offline replies and saved personal memory. It is not a ChatGPT-level offline language model.

## Build policy
The automatic Android workflow performs Kotlin compilation only; it does not assemble or publish an APK. APK creation is a separate, explicit step.
