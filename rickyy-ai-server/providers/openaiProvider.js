const OpenAI = require("openai");

const client = new OpenAI({
    apiKey: process.env.OPENAI_API_KEY
});

async function askOpenAI(question) {
    if (!process.env.OPENAI_API_KEY) {
        throw new Error("OPENAI_API_KEY is missing in .env");
    }

    const response = await client.responses.create({
        model: process.env.OPENAI_MODEL || "gpt-5.5",

        instructions: `
You are Rickyy AI, a friendly Android voice assistant.

Rules:
- Reply naturally and clearly.
- Understand Telugu, English and Telugu written using English letters.
- Keep voice responses short unless the user asks for details.
- Never claim that a phone action was completed unless the Android app confirms it.
- Do not use markdown tables.
        `.trim(),

        input: question
    });

    const answer = response.output_text?.trim();

    if (!answer) {
        throw new Error("OpenAI returned an empty response");
    }

    return answer;
}


async function classifyOpenAI(command) {
    if (!process.env.OPENAI_API_KEY) throw new Error("OPENAI_API_KEY is missing in .env");
    const response = await client.responses.create({
        model: process.env.OPENAI_MODEL || "gpt-5.5",
        instructions: `You are Rickyy AI's Android command classifier. Understand English, Telugu, and Telugu written in English letters. Return ONLY valid JSON, no markdown. Allowed actions: OPEN_APP, CALL_CONTACT, SEND_SMS, SEND_WHATSAPP, END_CALL, HOME, FLASHLIGHT_ON, FLASHLIGHT_OFF, CAMERA, SELFIE, GALLERY, SETTINGS, WIFI_SETTINGS, BLUETOOTH_SETTINGS, PLAY_MUSIC, SET_VOLUME, OPEN_PLAY_STORE, NONE. JSON fields: action, target, message, volume, answer. For OPEN_APP target is app name. For CALL_CONTACT target is contact. For SEND_SMS/SEND_WHATSAPP target is contact and message is exact message. For PLAY_MUSIC target is song/search. For SET_VOLUME volume is 0-100. For NONE, answer is a short natural answer. Never invent a contact or app name.`,
        input: command
    });
    return response.output_text?.trim();
}

module.exports = {
    askOpenAI,
    classifyOpenAI
};