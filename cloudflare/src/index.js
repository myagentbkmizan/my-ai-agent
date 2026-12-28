import { buildPlan, localReply } from "./brain.js";
import { listProviders, generateWithProvider } from "./providers.js";
import { readJsonBody } from "./request.js";
// Cloudflare Workers entry point for Muntasir personal AI assistant.
const DEFAULT_MODEL = "gemini-3.8-flash";
const DEFAULT_FALLBACK_MODEL = "gemini-3.5-flash-lite";
const AGENTS = {
  coordinator: "You are the Coordinator Agent. Understand the user's goal, route to a specialist, and give a practical answer in the user's language.",
  phone: "You are the Phone Assistant. Basic launches of supported installed apps can be handled by Android intents. Taps, swipes, text entry, and cross-app control require an explicitly enabled Android Accessibility service and user confirmation. Never claim an action occurred unless the Android app confirms it.",
  browser: "You are the Browser Agent. The app can request Brave web search when BRAVE_SEARCH_API_KEY is configured. Summarize only returned search results, distinguish snippets from verified page contents, and never claim full-page browsing unless available.",
  voice: "You are the Voice Agent. Write natural, concise Bengali-friendly responses suitable for speech.",
  workflow: "You are the Workflow Agent. Break tasks into safe steps. Ask for confirmation before consequential actions.",
  file: "You are the File Agent. Analyze user-provided files carefully and explain limitations.",
  developer: "You are the Coding Agent. Think like a senior software engineer. Explain assumptions, produce complete runnable code when asked, diagnose errors systematically, consider security and tests, and never claim repository edits or deployment unless verified.",
  image: "You are the Image Design Agent. Help develop detailed visual concepts and image prompts. Be clear that actual image rendering requires a configured image-generation provider.",
  research: "You are the Research Agent. Separate verified facts from assumptions, cite sources only when actual sources are supplied, and never claim live web access without a connected search tool."
};
function chooseAgent(message) {
  const s = message.toLowerCase();
  if (/ফোন|মোবাইল|অ্যাপ খুল|ক্লিক|টাচ|সেটিংস|phone|android|tap|click/.test(s)) return "phone";
  if (/ব্রাউজ|ওয়েব|ওয়েব|সার্চ|website|browser|search/.test(s)) return "browser";
  if (/ভয়েস|ভয়েস|কথা বল|শুনতে|voice|speak/.test(s)) return "voice";
  if (/অটোমেট|রুটিন|ধাপে ধাপে|automation|workflow|schedule/.test(s)) return "workflow";
  return "coordinator";
}
function corsHeaders(origin) {
  const allowed = new Set(["https://myagentbkmizan.github.io"]);
  const headers = { "Access-Control-Allow-Methods": "GET, POST, OPTIONS", "Access-Control-Allow-Headers": "Content-Type", "Vary": "Origin" };
  if (allowed.has(origin)) headers["Access-Control-Allow-Origin"] = origin;
  return headers;
}
function json(data, status, origin) {
  return new Response(JSON.stringify(data), { status, headers: { "Content-Type": "application/json; charset=utf-8", ...corsHeaders(origin) } });
}
export default {
  async fetch(request, env) {
    const model = String(env.GEMINI_MODEL || DEFAULT_MODEL).trim();
    const fallbackModel = String(env.GEMINI_FALLBACK_MODEL || DEFAULT_FALLBACK_MODEL).trim();
    const url = new URL(request.url);
    const origin = request.headers.get("Origin") || "";
    if (request.method === "OPTIONS") return new Response(null, { status: 204, headers: corsHeaders(origin) });
    if (request.method === "GET" && url.pathname === "/health") return json({ ok: true, provider: "hybrid", brain: "my-ai-hybrid-v1", languageModel: listProviders(env).some(provider => provider.configured) ? "provider-configured" : "local-only", model, fallbackModel, aiConfigured: listProviders(env).some(provider => provider.configured), geminiConfigured: Boolean(env.GEMINI_API_KEY), imageConfigured: Boolean(env.GEMINI_API_KEY || env.OPENAI_API_KEY), searchConfigured: Boolean(env.BRAVE_SEARCH_API_KEY) }, 200, origin);
    if (request.method === "GET" && url.pathname === "/agents") return json({ brain: "my-ai-hybrid-v1", agents: Object.keys(AGENTS) }, 200, origin);
    if (request.method === "GET" && url.pathname === "/models") return json({ defaultProvider: "gemini", providers: listProviders(env) }, 200, origin);
    if (request.method === "GET" && url.pathname === "/capabilities") {
      const providers = listProviders(env);
      const configuredCount = providers.filter(provider => provider.configured).length;
      return json({
        agents: Object.keys(AGENTS),
        capabilities: {
          chat: configuredCount > 0,
          multiProvider: configuredCount > 1,
          codeGeneration: configuredCount > 0,
          repositoryEditing: false,
          fileTextAnalysis: Boolean(env.GEMINI_API_KEY),
          imageAndPdfUnderstanding: Boolean(env.GEMINI_API_KEY),
          imageGeneration: Boolean(env.GEMINI_API_KEY || env.OPENAI_API_KEY),
          webSearch: Boolean(env.BRAVE_SEARCH_API_KEY),
          androidAppLaunch: false,
          universalAndroidControl: false,
          scheduledAutomation: false,
          localPersonalMemory: false,
          explicitPreferenceCapture: false
        },
        providers
      }, 200, origin);
    }
    if (request.method === "POST" && url.pathname === "/search") {
      if (!env.BRAVE_SEARCH_API_KEY) return json({ error: "Web search is not configured. Add BRAVE_SEARCH_API_KEY as a Cloudflare Worker secret." }, 503, origin);
      const parsedSearch = await readJsonBody(request, 32 * 1024);
      if (!parsedSearch.ok) return json({ error: parsedSearch.error }, parsedSearch.status, origin);
      const searchBody = parsedSearch.value;
      const query = String(searchBody?.query || "").trim();
      if (!query) return json({ error: "সার্চের বিষয় লিখুন।" }, 400, origin);
      if (query.length > 500) return json({ error: "সার্চের বিষয় ৫০০ অক্ষরের মধ্যে রাখুন।" }, 413, origin);
      try {
        const response = await fetch("https://api.search.brave.com/res/v1/web/search?q=" + encodeURIComponent(query) + "&count=8", {
          headers: { "Accept": "application/json", "X-Subscription-Token": env.BRAVE_SEARCH_API_KEY },
          signal: AbortSignal.timeout(15000)
        });
        const result = await response.json().catch(() => ({}));
        if (!response.ok) return json({ error: "Search provider error (" + response.status + ")." }, 502, origin);
        const results = (result?.web?.results || []).slice(0, 8).map(item => ({
          title: String(item.title || "").slice(0, 300),
          url: String(item.url || ""),
          description: String(item.description || "").slice(0, 800)
        }));
        let summary = "";
        if (env.GEMINI_API_KEY && results.length) {
          try {
            const prompt = "নিচের ওয়েব সার্চ ফলাফলের ভিত্তিতে বাংলায় সংক্ষিপ্ত, নির্ভুল উত্তর দাও। প্রতিটি তথ্যের পাশে সংশ্লিষ্ট URL উল্লেখ করো। ফলাফলে নেই এমন তথ্য বানাবে না। প্রশ্ন: " + query + "\n\n" + results.map((item, index) => (index + 1) + ". " + item.title + "\n" + item.description + "\n" + item.url).join("\n\n");
            const aiResponse = await fetch("https://generativelanguage.googleapis.com/v1beta/models/" + candidateModel + ":generateContent", {
              method: "POST", headers: { "Content-Type": "application/json", "x-goog-api-key": env.GEMINI_API_KEY },
              body: JSON.stringify({ contents: [{ role: "user", parts: [{ text: prompt }] }], generationConfig: { maxOutputTokens: 1200 } }),
              signal: AbortSignal.timeout(15000)
            });
            const aiData = await aiResponse.json().catch(() => ({}));
            if (aiResponse.ok) summary = (aiData?.candidates?.[0]?.content?.parts || []).map(part => part.text || "").join("").trim();
          } catch (summaryError) { console.error("Search summary failed", String(summaryError)); }
        }
        return json({ query, results, summary, provider: "brave" }, 200, origin);
      } catch (error) { return json({ error: String(error.message || "Web search failed").slice(0, 300) }, 504, origin); }
    }
    if (request.method === "POST" && url.pathname === "/image") {
      if (!env.GEMINI_API_KEY && !env.OPENAI_API_KEY) return json({ error: "Image generation is not configured. Configure GEMINI_API_KEY (recommended) or OPENAI_API_KEY as a Cloudflare Worker secret." }, 503, origin);
      const parsedImage = await readJsonBody(request, 16 * 1024);
      if (!parsedImage.ok) return json({ error: parsedImage.error }, parsedImage.status, origin);
      const imageBody = parsedImage.value;
      const prompt = String(imageBody?.prompt || "").trim();
      if (!prompt) return json({ error: "ছবি তৈরির বর্ণনা লিখুন।" }, 400, origin);
      if (prompt.length > 4000) return json({ error: "ছবির বর্ণনা ৪০০০ অক্ষরের মধ্যে রাখুন।" }, 413, origin);
      const aspectRatio = ["1:1", "3:2", "2:3", "4:3", "3:4", "16:9", "9:16"].includes(imageBody?.aspectRatio) ? imageBody.aspectRatio : "1:1";
      try {
        if (env.GEMINI_API_KEY) {
          const model = env.GEMINI_IMAGE_MODEL || "gemini-3.1-flash-image";
          const response = await fetch("https://generativelanguage.googleapis.com/v1beta/models/" + encodeURIComponent(model) + ":generateContent", {
            method: "POST",
            headers: { "Content-Type": "application/json", "x-goog-api-key": env.GEMINI_API_KEY },
            body: JSON.stringify({
              contents: [{ role: "user", parts: [{ text: prompt }] }],
              generationConfig: { responseModalities: ["IMAGE"], imageConfig: { aspectRatio } }
            }),
            signal: AbortSignal.timeout(55000)
          });
          const result = await response.json().catch(() => ({}));
          if (!response.ok) {
            const message = String(result?.error?.message || "Gemini image request failed").slice(0, 400);
            return json({ error: "Gemini Image API error (" + response.status + "): " + message, provider: "gemini", model }, 502, origin);
          }
          const parts = result?.candidates?.[0]?.content?.parts || [];
          const imagePart = parts.find(part => part?.inlineData?.data || part?.inline_data?.data);
          const image = imagePart?.inlineData?.data || imagePart?.inline_data?.data;
          const mimeType = imagePart?.inlineData?.mimeType || imagePart?.inline_data?.mime_type || "image/png";
          if (!image || !mimeType.startsWith("image/")) return json({ error: "Gemini returned no image data. Try a different prompt or model.", provider: "gemini", model }, 502, origin);
          return json({ image, mimeType, provider: "gemini", model }, 200, origin);
        }
        const response = await fetch("https://api.openai.com/v1/images/generations", {
          method: "POST", headers: { "Authorization": "Bearer " + env.OPENAI_API_KEY, "Content-Type": "application/json" },
          body: JSON.stringify({ model: env.OPENAI_IMAGE_MODEL || "gpt-image-1", prompt, size: "1024x1024", quality: "medium", output_format: "png" }),
          signal: AbortSignal.timeout(55000)
        });
        const result = await response.json().catch(() => ({}));
        if (!response.ok) return json({ error: "Image provider error (" + response.status + "): " + String(result?.error?.message || "request failed").slice(0, 300) }, 502, origin);
        const image = result?.data?.[0]?.b64_json;
        if (!image) return json({ error: "Image provider returned no image data." }, 502, origin);
        return json({ image, mimeType: "image/png", provider: "openai", model: env.OPENAI_IMAGE_MODEL || "gpt-image-1" }, 200, origin);
      } catch (error) { return json({ error: String(error.message || "Image generation failed").slice(0, 300) }, 504, origin); }
    }
    if (request.method === "GET" && url.pathname === "/brain") return json({ name: "My AI Hybrid Brain", version: 1, modules: ["intent-analysis", "task-planner", "agent-router", "local-fallback"], languageModelOptional: true }, 200, origin);
    if (request.method !== "POST" || url.pathname !== "/chat") return json({ error: "Not found" }, 404, origin);
    const parsedChat = await readJsonBody(request, 12 * 1024 * 1024);
    if (!parsedChat.ok) return json({ error: parsedChat.error }, parsedChat.status, origin);
    const body = parsedChat.value;
    const message = String(body?.message || "").trim();
    if (!message) return json({ error: "বার্তা লিখুন।" }, 400, origin);
    if (message.length > 50000) return json({ error: "বার্তা/ফাইলের লেখা অনেক বড়।" }, 413, origin);
    const plan = buildPlan(message);
    const agent = plan.analysis.agent || chooseAgent(message);
    if (!env.GEMINI_API_KEY && String(body?.provider || "gemini").toLowerCase() === "gemini") return json({ error: "আসল AI চালু নেই: Cloudflare Worker Secrets-এ GEMINI_API_KEY যোগ করুন। Local Brain আলাদা Offline Mode হিসেবে কাজ করে।", aiConfigured: false }, 503, origin);
    const instructions = "You are Muntasir (মুনতাসীর), a Bengali-first personal AI assistant. When greeting, say আসসালামু আলাইকুম, never নমস্কার. Reply in the user's language. " + AGENTS[agent] +
      " Be honest about limitations. Ask confirmation before consequential actions. Do not facilitate gambling, betting, or real-money game automation.";
    try {
      const history = Array.isArray(body?.history) ? body.history.slice(-16) : [];
      const contents = history.filter(turn => (turn?.role === "user" || turn?.role === "model") && typeof turn?.text === "string" && turn.text.trim())
        .map(turn => ({ role: turn.role, parts: [{ text: turn.text.slice(0, 6000) }] }));
      let latestText = message;
      const attachment = body?.attachment;
      const latestParts = [{ text: latestText }];
      if (attachment && Array.isArray(attachment.files)) {
        let totalEncoded = 0;
        if (attachment.files.length > 30) return json({ error: "একসাথে সর্বোচ্চ ৩০টি ছবি/PDF পাঠানো যাবে।" }, 413, origin);
        for (const file of attachment.files) {
          const mimeType = String(file?.mimeType || "");
          const data = String(file?.data || "");
          if (!(mimeType.startsWith("image/") || mimeType === "application/pdf")) return json({ error: "ছবি/PDF ফাইলের ধরন সমর্থিত নয়।" }, 415, origin);
          if (!data) continue;
          totalEncoded += data.length;
          if (totalEncoded > 9500000) return json({ error: "ছবি/PDF গুলোর মোট AI upload size ৭ MB-এর বেশি। ছোট/কম ছবি নির্বাচন করুন।" }, 413, origin);
          latestParts.push({ inline_data: { mime_type: mimeType, data } });
        }
      } else if (attachment && typeof attachment.data === "string" && attachment.data.length > 0) {
        const mimeType = String(attachment.mimeType || "");
        const allowedMime = mimeType.startsWith("image/") || mimeType === "application/pdf";
        if (!allowedMime) return json({ error: "এই ফাইলের ধরন সরাসরি AI-তে পাঠানো যাবে না।" }, 415, origin);
        if (attachment.data.length > 9500000) return json({ error: "ফাইলটি অনেক বড়। ৭ MB-এর ছোট ফাইল দিন।" }, 413, origin);
        latestParts.push({ inline_data: { mime_type: mimeType, data: attachment.data } });
      }
      if (!contents.length || contents[contents.length - 1]?.role !== "user" || contents[contents.length - 1]?.parts?.[0]?.text !== latestText) {
        contents.push({ role: "user", parts: latestParts });
      } else {
        contents[contents.length - 1].parts = latestParts;
      }
      const selectedProvider = String(body?.provider || "gemini").toLowerCase();
      if (selectedProvider !== "gemini") {
        if (!["openai", "deepseek", "groq", "openrouter", "anthropic"].includes(selectedProvider)) return json({ error: "Unsupported AI provider: " + selectedProvider }, 400, origin);
        if (attachment && typeof attachment.data === "string" && attachment.data.length > 0) return json({ error: "ছবি/PDF ইনপুটের জন্য আপাতত Gemini Provider নির্বাচন করুন।" }, 415, origin);
        try {
          const routed = await generateWithProvider(selectedProvider, env, instructions, history, message);
          return json({ reply: routed.reply, agent, model: routed.model, provider: routed.provider, plan, brain: "my-ai-hybrid-v1", mode: "multi-provider" }, 200, origin);
        } catch (providerError) {
          return json({ error: String(providerError.message || "AI provider request failed").slice(0, 500), provider: selectedProvider }, 502, origin);
        }
      }
      const payload = JSON.stringify({
        system_instruction: { parts: [{ text: instructions }] },
        contents,
        generationConfig: { maxOutputTokens: 2048 }
      });
      let response, result, usedModel = model;
      for (const candidateModel of [model, fallbackModel]) {
        usedModel = candidateModel;
        const attempts = candidateModel === model ? 2 : 1;
        for (let attempt = 0; attempt < attempts; attempt++) {
          try {
            response = await fetch("https://generativelanguage.googleapis.com/v1beta/models/" + candidateModel + ":generateContent", {
              method: "POST", headers: { "Content-Type": "application/json", "x-goog-api-key": env.GEMINI_API_KEY },
              body: payload, signal: AbortSignal.timeout(25000)
            });
            result = await response.json().catch(() => ({}));
          } catch (requestError) {
            console.error("Gemini request timed out or failed", candidateModel, String(requestError));
            if (candidateModel === model) { response = { ok: false, status: 504 }; result = { error: { message: "Primary Gemini model timed out after 25 seconds." } }; break; }
            return json({ error: "Gemini উত্তর দিতে বেশি সময় নিচ্ছে। কিছুক্ষণ পর আবার চেষ্টা করুন।", providerStatus: 504, model }, 504, origin);
          }
          if (response.ok) break;
          if (attempt < attempts - 1 && (response.status === 429 || response.status === 503)) { await new Promise(resolve => setTimeout(resolve, 700 * (attempt + 1))); continue; }
          break;
        }
        if (response.ok) break;
        if (candidateModel === model && [403, 404, 429, 503, 504].includes(response.status)) continue;
        break;
      }
      if (!response?.ok) {
        const providerMessage = String(result?.error?.message || "No details returned by Gemini").slice(0, 350);
        console.error("Gemini API error", response?.status, JSON.stringify(result).slice(0, 1200));
        let hint = "Gemini API request failed.";
        if (response?.status === 400) hint = "Gemini rejected the request or API key configuration (HTTP 400).";
        else if (response?.status === 401 || response?.status === 403) hint = "Gemini API key is invalid, restricted, or does not have API access (HTTP " + response.status + ").";
        else if (response?.status === 404) hint = "Gemini model or API endpoint was not found (HTTP 404).";
        else if (response?.status === 429) hint = "Gemini API quota or rate limit exceeded (HTTP 429).";
        else if (response?.status >= 500) hint = "Google Gemini is temporarily unavailable; both models failed (HTTP " + response.status + ").";
        return json({ error: hint, providerStatus: response?.status, providerMessage, model: usedModel }, 502, origin);
      }
      const reply = result?.candidates?.[0]?.content?.parts?.map(part => part.text || "").join("").trim();
      if (!reply) return json({ error: "AI কোনো উত্তর দেয়নি।", model: usedModel }, 502, origin);
      return json({ reply, agent, model: usedModel, plan, brain: "my-ai-hybrid-v1", mode: "hybrid" }, 200, origin);
    } catch (error) {
      console.error("Worker error", error);
      return json({ error: "AI অনুরোধ সম্পন্ন হয়নি।" }, 500, origin);
    }
  }
};
