// My AI Agent: first-party Hybrid Personal Brain core.
// Deterministic planning and safe tool routing live here; language models are optional adapters.
const RULES = [
  { id: "greeting", test: /^(হ্যালো|হাই|hello|hi|আসসালামু আলাইকুম|সালাম)[!।\s]*$/i, agent: "coordinator", goal: "greeting" },
  { id: "phone_open", test: /((প্লে স্টোর|play store|ক্রোম|chrome|ইউটিউব|youtube|সেটিংস|settings).*?(খোলো|খুলে দাও|ওপেন করো|চালু করো|ঢুকো|open|launch))|((খোলো|খুলে দাও|ওপেন করো|চালু করো|open|launch).*?(প্লে স্টোর|play store|ক্রোম|chrome|ইউটিউব|youtube|সেটিংস|settings))/i, agent: "phone", goal: "open_app" },
  { id: "image_generation", test: /(ছবি|ইমেজ|image|ডিজাইন|পোস্টার).*(তৈরি|আঁক|generate|বানাও)|(তৈরি|আঁক|generate|বানাও).*(ছবি|ইমেজ|image|ডিজাইন|পোস্টার)/i, agent: "image", goal: "image_generation" },
  { id: "file", test: /(ফাইল|পিডিএফ|pdf|ডকুমেন্ট|এক্সেল|word|excel)/i, agent: "file", goal: "file_help" },
  { id: "web", test: /(ইন্টারনেট|ওয়েব|ওয়েব|সার্চ|খুঁজে দাও|browser|website)/i, agent: "browser", goal: "web_research" },
  { id: "automation", test: /(রিমাইন্ডার|মনে করিয়ে|মনে করিয়ে|প্রতিদিন|অটোমেশন|automation|schedule)/i, agent: "workflow", goal: "automation" },
  { id: "coding", test: /(কোড|প্রোগ্রাম|অ্যাপ তৈরি|বাগ|সমস্যা ঠিক|github|cloudflare|apk)/i, agent: "developer", goal: "development" }
];

export function analyzeIntent(message = "") {
  const text = String(message).trim();
  for (const rule of RULES) if (rule.test.test(text)) return { intent: rule.id, agent: rule.agent, goal: rule.goal, confidence: 0.9 };
  return { intent: "general", agent: "coordinator", goal: "answer_or_clarify", confidence: 0.45 };
}

export function buildPlan(message = "") {
  const analysis = analyzeIntent(message);
  const steps = [];
  if (analysis.goal === "greeting") steps.push({ id: "respond", action: "local_response", status: "ready" });
  else if (analysis.goal === "open_app") {
    const s = String(message).toLowerCase();
    const app = /প্লে স্টোর|play store/.test(s) ? "com.android.vending"
      : /ক্রোম|chrome/.test(s) ? "com.android.chrome"
      : /ইউটিউব|youtube/.test(s) ? "com.google.android.youtube"
      : "android.settings.SETTINGS";
    steps.push({ id: "launch", action: "android_launch_app", target: app, requiresUserApproval: false, status: "awaiting_device_tool" });
  } else if (analysis.goal === "file_help") steps.push({ id: "inspect_file", action: "analyze_attachment", status: "requires_attachment_or_model" });
  else if (analysis.goal === "web_research") steps.push({ id: "research", action: "web_search", status: "requires_browser_tool" });
  else if (analysis.goal === "automation") steps.push({ id: "schedule", action: "create_reminder", status: "requires_schedule_details_and_permission" });
  else if (analysis.goal === "development") steps.push({ id: "inspect", action: "inspect_project", status: "requires_repository_tool" });
  else steps.push({ id: "understand", action: "clarify_or_generate_answer", status: "requires_language_model_or_clarification" });
  return { brain: "my-ai-hybrid-v1", analysis, steps };
}

export function localReply(message = "") {
  const plan = buildPlan(message);
  if (plan.analysis.goal === "greeting") return "হ্যাঁ, আমি আছি। বলো, কী করতে হবে?";
  if (plan.analysis.goal === "open_app") {
    const step = plan.steps[0];
    return "তোমার নির্দেশ বুঝেছি। " + step.target + " অ্যাপ খোলার পরিকল্পনা তৈরি হয়েছে। ফোনে বাস্তবে খুলতে Android App Control/Accessibility সংযোগ সক্রিয় থাকতে হবে।";
  }
  if (plan.analysis.goal === "image_generation") return "ছবি তৈরির অনুরোধ বুঝেছি। বাস্তবে ছবি রেন্ডার করতে Cloudflare Worker-এ OpenAI Image API Key এবং /image সংযোগ প্রয়োজন।";
  if (plan.analysis.goal === "file_help") return "ফাইল নিয়ে কাজ করতে ফাইলটি 📎 দিয়ে সংযুক্ত করো এবং কী জানতে চাও বলো। ফাইল বিশ্লেষণের জন্য ভাষা মডেল সংযোগ লাগতে পারে।";
  if (plan.analysis.goal === "web_research") return "ওয়েবে খোঁজার কাজ বুঝেছি। বাস্তব ওয়েব অনুসন্ধানের জন্য Browser/Web Search টুল সংযুক্ত করতে হবে।";
  if (plan.analysis.goal === "automation") return "অটোমেশনের অনুরোধ বুঝেছি। সময় ও কাজের বিবরণ দিলে পরিকল্পনা করা যাবে; রিমাইন্ডার চালাতে Android/Automation অনুমতি প্রয়োজন।";
  if (plan.analysis.goal === "development") return "ডেভেলপমেন্টের কাজ বুঝেছি। সংশ্লিষ্ট কোড বা Repository পরীক্ষা করে ধাপে ধাপে পরিবর্তনের পরিকল্পনা তৈরি করতে পারি।";
  return "আমি My AI Agent-এর নিজস্ব Brain দিয়ে তোমার নির্দেশ গ্রহণ করেছি। এই কাজের জন্য ভাষা মডেল সংযোগ প্রয়োজন, অথবা নির্দেশটি আরেকটু নির্দিষ্ট করে বলো।";
}
