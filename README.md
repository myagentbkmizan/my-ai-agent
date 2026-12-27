# My AI Agent

Bengali-first Android assistant with a Cloudflare Worker + Gemini backend.

## Existing Cloudflare backend
- Worker: `my-ai-agent-api`
- URL: `https://my-ai-agent-api.asifkhanmubin70.workers.dev`
- Secret required in Worker settings: `GEMINI_API_KEY`
- Endpoints: `GET /health`, `GET /agents`, `POST /chat`

## Deploy Worker from this repository
1. Open the existing Worker in Cloudflare Dashboard.
2. Open **Edit code**.
3. Replace the Worker source with `cloudflare/src/index.js`.
4. Click **Deploy**.
5. In Worker **Settings → Variables and Secrets**, verify the secret `GEMINI_API_KEY` exists. Do not paste it into GitHub or Android.
6. Test `https://my-ai-agent-api.asifkhanmubin70.workers.dev/health`. It should return `ok: true` and `aiConfigured: true`.

The existing secret is not modified by deploying code. If it is missing, add it as a Secret in Cloudflare.

## Android app
Open in Android Studio with JDK 17, sync Gradle, and build. The app connects to the Worker URL over HTTPS. Voice input uses Android speech recognition; spoken answers use Android TextToSpeech.

## Agent roles
Coordinator, Phone Assistant, Browser, Voice, and Workflow roles are routed by the Worker. The Android Accessibility service is a separate opt-in capability; browser live automation requires a connected browser tool.

## Limits and safety
The phone agent does not provide unrestricted device control. Cross-app actions require explicit Accessibility permission and user confirmation. Do not automate gambling, betting, or real-money gameplay. Keep provider keys in Cloudflare secrets.
