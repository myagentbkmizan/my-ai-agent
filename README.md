# My AI Agent

Bengali-first Android assistant built with Kotlin and Jetpack Compose.

## Included
- Android chat interface in Bengali.
- Voice input using Android speech recognition (microphone permission is requested).
- Text-to-speech response playback.
- HTTPS connection from Android app to the Node.js AI backend.
- Backend chat endpoint using the OpenAI Responses API.
- Server-side API key configuration example.
- Agent architecture and safety roadmap in `docs/AGENT_ROADMAP.md`.

## Run the backend
1. Use Node.js 20+.
2. In `backend/`, run `npm install`.
3. Configure `OPENAI_API_KEY` in your hosting provider's server environment.
4. Run `npm start`.
5. Deploy with HTTPS and test `/health` and `/chat`.

## Run Android
Open the repository in Android Studio with JDK 17, sync Gradle, and build the app. In the app, enter your deployed backend HTTPS URL.

## Not yet implemented
Universal cross-app control, Accessibility service, browser automation, background task execution, and specialized agent tools are not implemented. The roadmap describes planned modules, not working features.

## Safety
The user must opt in to Android Accessibility permissions. Ask for confirmation before consequential actions. Do not automate gambling, betting, or real-money gameplay. Keep API keys server-side.
