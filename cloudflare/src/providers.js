// Provider adapters for My AI Agent. Secrets are configured only in Cloudflare Worker settings.
const OPENAI_COMPAT = {
  openai: { key: "OPENAI_API_KEY", url: "https://api.openai.com/v1/chat/completions", model: "gpt-4.1-mini", envModel: "OPENAI_MODEL" },
  deepseek: { key: "DEEPSEEK_API_KEY", url: "https://api.deepseek.com/chat/completions", model: "deepseek-chat", envModel: "DEEPSEEK_MODEL" },
  groq: { key: "GROQ_API_KEY", url: "https://api.groq.com/openai/v1/chat/completions", model: "llama-3.3-70b-versatile", envModel: "GROQ_MODEL" },
  openrouter: { key: "OPENROUTER_API_KEY", url: "https://openrouter.ai/api/v1/chat/completions", model: "openai/gpt-4.1-mini", envModel: "OPENROUTER_MODEL" }
};

export function listProviders(env) {
  return [
    { id: "gemini", label: "Google Gemini", configured: Boolean(env.GEMINI_API_KEY), multimodal: true },
    ...Object.entries(OPENAI_COMPAT).map(([id, item]) => ({ id, label: id[0].toUpperCase() + id.slice(1), configured: Boolean(env[item.key]), multimodal: false })),
    { id: "anthropic", label: "Anthropic Claude", configured: Boolean(env.ANTHROPIC_API_KEY), multimodal: false }
  ];
}

export async function generateWithProvider(provider, env, instructions, history, message) {
  const messages = [
    { role: "system", content: instructions },
    ...history.filter(x => (x?.role === "user" || x?.role === "model" || x?.role === "assistant") && typeof x?.text === "string")
      .slice(-16).map(x => ({ role: x.role === "model" ? "assistant" : x.role, content: x.text.slice(0, 6000) })),
    { role: "user", content: message }
  ];
  let response, data, model;
  if (OPENAI_COMPAT[provider]) {
    const config = OPENAI_COMPAT[provider];
    const key = env[config.key];
    if (!key) throw new Error("Provider " + provider + " is not configured. Add " + config.key + " in Cloudflare Worker secrets.");
    model = env[config.envModel] || config.model;
    response = await fetch(config.url, {
      method: "POST",
      headers: { "Authorization": "Bearer " + key, "Content-Type": "application/json" },
      body: JSON.stringify({ model, messages, temperature: 0.4, max_tokens: 2048 }),
      signal: AbortSignal.timeout(25000)
    });
    data = await response.json().catch(() => ({}));
    if (!response.ok) throw new Error(provider + " API error (" + response.status + "): " + String(data?.error?.message || "request failed").slice(0, 250));
    const reply = data?.choices?.[0]?.message?.content;
    if (typeof reply !== "string" || !reply.trim()) throw new Error(provider + " returned an empty response.");
    return { reply: reply.trim(), provider, model };
  }
  if (provider === "anthropic") {
    if (!env.ANTHROPIC_API_KEY) throw new Error("Claude is not configured. Add ANTHROPIC_API_KEY in Cloudflare Worker secrets.");
    model = env.ANTHROPIC_MODEL || "claude-3-7-sonnet-latest";
    response = await fetch("https://api.anthropic.com/v1/messages", {
      method: "POST",
      headers: { "x-api-key": env.ANTHROPIC_API_KEY, "anthropic-version": "2023-06-01", "content-type": "application/json" },
      body: JSON.stringify({ model, system: instructions, messages: messages.filter(x => x.role !== "system"), max_tokens: 2048 }),
      signal: AbortSignal.timeout(25000)
    });
    data = await response.json().catch(() => ({}));
    if (!response.ok) throw new Error("Claude API error (" + response.status + "): " + String(data?.error?.message || "request failed").slice(0, 250));
    const reply = (data?.content || []).filter(x => x.type === "text").map(x => x.text).join("\n").trim();
    if (!reply) throw new Error("Claude returned an empty response.");
    return { reply, provider, model };
  }
  throw new Error("Unsupported AI provider: " + provider);
}
