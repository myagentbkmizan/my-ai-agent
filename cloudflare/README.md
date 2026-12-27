# Muntasir Cloudflare Worker

## Runtime routes
- `GET /health` — backend health and separate Gemini/image/search readiness flags.
- `GET /models` — configured provider catalog.
- `GET /agents` — specialist agent names.
- `GET /capabilities` — feature availability.
- `POST /chat` — Gemini by default, or another selected configured provider.
- `POST /image` — OpenAI image generation.
- `POST /search` — Brave web search with a Gemini-grounded Bengali summary when Gemini is configured.

## Worker secrets
In Cloudflare Dashboard → Workers & Pages → `my-ai-agent-api` → Settings → Variables and Secrets:
- `GEMINI_API_KEY` — real AI chat, image/PDF understanding, and AI search summaries.
- `BRAVE_SEARCH_API_KEY` — live web search.
- `OPENAI_API_KEY` — image generation.
- Optional chat provider keys: `OPENAI_API_KEY`, `DEEPSEEK_API_KEY`, `GROQ_API_KEY`, `OPENROUTER_API_KEY`, `ANTHROPIC_API_KEY`.

Secrets belong only in Cloudflare Worker Secrets, never in Android or Git.

## Deployment
This Worker imports `src/brain.js` and `src/providers.js`; deploy the complete project, not only `index.js`.
```sh
cd cloudflare
npx wrangler login
npx wrangler deploy
```
The repository source is not live until the Worker deployment succeeds. Verify `/health` after deployment.

## File and image limits
Android accepts up to 30 files and 100 MB combined for local selection. Images are downsampled to a maximum 1280px edge and compressed. A model request is limited to 7 MB combined image/PDF content; supported text formats are extracted into the chat prompt.

## Honest limitations
- Local Brain is deterministic memory/rule handling, not a large language model.
- Image generation requires `OPENAI_API_KEY`.
- Live search requires `BRAVE_SEARCH_API_KEY`; AI-generated search summaries additionally require `GEMINI_API_KEY`.
- Android universal app control remains permission-limited and must be tested on the target phone.
