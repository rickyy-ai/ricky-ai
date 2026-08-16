const { askOpenAI } = require("../providers/openaiProvider");
const { askGemini } = require("../providers/geminiProvider");

function isOpenAIQuotaError(error) {
    const message = String(error?.message || "").toLowerCase();

    return (
        error?.status === 429 ||
        message.includes("quota") ||
        message.includes("billing") ||
        message.includes("rate limit")
    );
}

async function askAI(question) {
    try {
        console.log("Trying OpenAI...");

        const answer = await askOpenAI(question);

        return {
            provider: "openai",
            answer
        };

    } catch (openAIError) {
        console.error("OpenAI failed:", openAIError.message);

        if (isOpenAIQuotaError(openAIError)) {
            console.log("OpenAI quota unavailable. Trying Gemini...");
        } else {
            console.log("OpenAI error. Trying Gemini fallback...");
        }

        try {
            const answer = await askGemini(question);

            return {
                provider: "gemini",
                answer
            };

        } catch (geminiError) {
            console.error("Gemini failed:", geminiError.message);

            throw new Error(
                `All AI providers failed. OpenAI: ${openAIError.message}. Gemini: ${geminiError.message}`
            );
        }
    }
}

module.exports = {
    askAI
};