import express from "express";
import OpenAI from "openai";
const app=express(); app.use(express.json({limit:"1mb"}));
const ai=process.env.OPENAI_API_KEY?new OpenAI({apiKey:process.env.OPENAI_API_KEY}):null;
app.get("/health",(_req,res)=>res.json({ok:true,aiConfigured:Boolean(ai)}));
app.post("/chat",async(req,res)=>{
 try{
  if(!ai)return res.status(503).json({error:"সার্ভারে OPENAI_API_KEY সেট করা নেই।"});
  const message=String(req.body?.message??"").trim();
  if(!message)return res.status(400).json({error:"বার্তা লিখুন।"});
  const out=await ai.responses.create({model:process.env.OPENAI_MODEL||"gpt-4.1-mini",instructions:"You are My AI Agent, a Bengali-first personal assistant. Reply in the user's language. Be clear about capabilities. Never claim an action was completed unless a connected, authorized tool actually completed it. Ask for confirmation before consequential actions. Do not facilitate gambling or real-money game automation.",input:message});
  res.json({reply:out.output_text||"উত্তর পাওয়া যায়নি।"});
 }catch(e){console.error(e);res.status(500).json({error:"AI অনুরোধ সম্পন্ন হয়নি।"});}
});
const port=process.env.PORT||3000;app.listen(port,()=>console.log("AI backend listening on "+port));
