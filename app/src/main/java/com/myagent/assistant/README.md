# Android app

Bengali chat UI with Android speech recognition, TextToSpeech, and HTTPS calls to the existing Cloudflare Worker.

Default backend: `https://my-ai-agent-api.asifkhanmubin70.workers.dev`

The Worker must expose `POST /chat` and return JSON with a `reply` string. Configure the Gemini key only as the Cloudflare Worker secret `GEMINI_API_KEY`.
