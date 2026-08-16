const { GoogleGenAI } = require("@google/genai");

const ai = new GoogleGenAI({
    apiKey: process.env.GEMINI_API_KEY
});

async function askGemini(question) {
    if (!process.env.GEMINI_API_KEY) {
        throw new Error("GEMINI_API_KEY is missing in .env");
    }

    const prompt = `
You are Rickyy AI, a friendly Android voice assistant.

Rules:
- Understand Telugu, English and Telugu written using English letters.
- Reply naturally and clearly.
- Keep voice responses short unless the user asks for details.
- Do not use markdown tables.
- Never claim a mobile action was completed unless Android confirms it.

User question:
${question}
    `.trim();

    const interaction = await ai.interactions.create({
        model: process.env.GEMINI_MODEL || "gemini-3-flash-preview",
        input: prompt,
        generation_config: {
            thinking_level: "low"
        }
    });

    const answer = interaction.output_text?.trim();

    if (!answer) {
        throw new Error("Gemini returned an empty response");
    }

    return answer;
}


async function classifyGemini(command) {
    if (!process.env.GEMINI_API_KEY) throw new Error("GEMINI_API_KEY is missing in .env");
    const prompt = `You are Rickyy AI's Android command classifier. Understand English, Telugu, and Telugu written in English letters. Return ONLY valid JSON, no markdown. Allowed actions: OPEN_APP, CALL_CONTACT, SEND_SMS, SEND_WHATSAPP, END_CALL, HOME, FLASHLIGHT_ON, FLASHLIGHT_OFF, CAMERA, SELFIE, GALLERY, SETTINGS, WIFI_SETTINGS, BLUETOOTH_SETTINGS, PLAY_MUSIC, SET_VOLUME, OPEN_PLAY_STORE, NONE. JSON fields: action, target, message, volume, answer. For OPEN_APP target is app name. For CALL_CONTACT target is contact. For SEND_SMS/SEND_WHATSAPP target is contact and message is exact message. For PLAY_MUSIC target is song/search. For SET_VOLUME volume is 0-100. For NONE, answer is a short natural answer. Never invent a contact or app name.\n\nUser command:\n${command}`;
    const interaction = await ai.interactions.create({
        model: process.env.GEMINI_MODEL || "gemini-3-flash-preview",
        input: prompt,
        generation_config: { thinking_level: "low" }
    });
    return interaction.output_text?.trim();
}

module.exports = {
    askGemini,
    classifyGemini
};